import SwiftUI
import StoreKit
import OSLog
import Observation
import WillItFitCore
import WillItFitAppModel

/// What the app does before its first screen, for the log of a launch that stays empty.
let launchLog = Logger(subsystem: "com.gorisse.thomas.willitfit", category: "launch")

@MainActor @Observable final class AppState {
  var check: CheckViewModel {
    didSet {
      guard !switchingUnit else { return }
      if beforeShared == nil {
        home.capture(old: oldValue, new: check)
      } else {
        sharedMeasurements.formUnion(HomeStore.editedSpaces(old: oldValue, new: check))
      }
    }
  }
  private var switchingUnit = false
  /// A shared check is a working copy, including manual/AR edits, never a saved home.
  private var beforeShared: CheckViewModel?
  private var sharedMeasurements: Set<Space> = []
  /// Nobody measured this space: it shows the usual size, which follows the unit.
  private func isTypical(_ space: Space) -> Bool {
    if space == .stairs { return !check.restoredStairs.measured }
    if space == .lift { return !MeasureField.space(.lift).allSatisfy { check.inputs[$0]?.isMeasured == true } }
    return space != .boot && !home.measured.contains(space) && !sharedMeasurements.contains(space)
  }
  var exampleTitle: String? {
    let space = check.space
    guard isTypical(space) else {
      // A measured hallway can still rest on a usual size nobody gave: the one that decides is named.
      guard space == .hall, let object = check.carriedObject, let hall = check.hall else { return nil }
      return hallSideToGive(object, hall, check.missingHall).map { String(localized: "Example · \($0.label)") }
    }
    var description = space.label
    if space == .door, let door = check.door {
      description += " · " + formatWidthHeight(door.widthCm, door.heightCm, check.unit)
    }
    if space == .stairs {
      let flight = check.restoredStairs.stairs
      let size = formatWidthHeight(flight.widthCm, flight.headroomCm, check.unit)
      description = String(localized: "Stairs \(size)")
    }
    return String(localized: "Example · \(description)")
  }
  var home: HomeStore
  private let defaults: UserDefaults
  var path: [Route] = [] {
    didSet {
      if path.isEmpty { endSharedCheck() }
      noteAnswerOrReturn(from: oldValue)
    }
  }
  /// Set back home once `ReviewPolicy` says it is time; `RootView` asks StoreKit and calls `reviewRequested()`.
  private(set) var reviewDue = false
  private var review: ReviewState
  private func noteAnswerOrReturn(from old: [Route]) {
    if path.last == .check && old.last != .check {
      review.answers += 1
      ReviewPolicy.save(review, defaults)
    }
    if path.isEmpty && !old.isEmpty && ReviewPolicy.shouldAsk(review, now: .now) { reviewDue = true }
  }
  func reviewRequested() {
    reviewDue = false
    review = ReviewPolicy.requested(review, now: .now)
    ReviewPolicy.save(review, defaults)
  }
  var listing: SellerItem?
  var linkError: String?
  convenience init() { self.init(defaults: .standard, sharedFile: .appGroup) }
  init(defaults: UserDefaults, sharedFile: SharedHomeFile? = nil) {
    launchLog.notice("state: start, shared folder \(sharedFile == nil ? "none" : "found", privacy: .public)")
    defer { launchLog.notice("state: ready") }
    self.defaults = defaults
    review = ReviewPolicy.load(defaults)
    let home = HomeStore(defaults: defaults, sharedFile: sharedFile)
    self.home = home
    let unit = defaults.string(forKey: "lengthUnit").flatMap(LengthUnit.init(rawValue:))
      ?? LengthUnit.defaultFor(.current)
    var restored = CheckViewModel(unit: unit)
    restored.name = Preset.sofa3.label
    home.restore(&restored)
    check = restored
    home.publish(check)
  }
  func setUnit(_ unit: LengthUnit) {
    var next = check
    let from = next.unit
    next.setUnit(unit)
    // Spaces never measured still show the typical size, which follows the unit (30 × 80 in, not
    // 30.7 × 78.7). It is not a measurement: My home keeps calling them typical.
    for space in [Space.door, .hall, .lift] where isTypical(space) {
      next.followTypical(space, from: from)
    }
    switchingUnit = true
    check = next
    switchingUnit = false
    defaults.set(unit.rawValue, forKey: "lengthUnit")
    publishHome()
  }
  /// The person's own sizes for the share extension, never a shared check's. Costs nothing when they
  /// are already there.
  func publishHome() {
    home.publish(beforeShared.map { original in
      var local = original
      local.setUnit(check.unit)
      return local
    } ?? check)
  }
  func receive(_ url: URL) {
    listing = nil
    if let shared = SharedCheck.parse(url: url) {
      beginSharedCheck(space: shared.space)
      check.importCheck(shared)
      linkError = nil; path = [.check]
      return
    }
    guard let item = SellerItem.parse(url: url) else {
      linkError = String(localized: "This item link is invalid. Use a Will It Fit seller link with W×D×H between 1 and 1000 cm.")
      return
    }
    beginSharedCheck(space: nil)
    check.importItem(item)
    check.name = item.listingTitle
    linkError = nil; path = [.check]
    listing = item
  }
  private func beginSharedCheck(space: Space?) {
    if beforeShared == nil { beforeShared = check }
    var fresh = CheckViewModel(unit: check.unit)
    home.restore(&fresh)
    check = fresh
    sharedMeasurements = space.map { [$0] } ?? []
  }
  private func endSharedCheck() {
    guard var original = beforeShared else { return }
    let from = original.unit
    original.setUnit(check.unit)
    for space in [Space.door, .hall, .lift] where space == .lift || !home.measured.contains(space) {
      original.followTypical(space, from: from)
    }
    check = original // Restore while home capture is still suppressed.
    sharedMeasurements.removeAll()
    beforeShared = nil
  }
  func selectCar(_ profile: BootPreset) {
    check.car = profile
    if beforeShared == nil { home.selectCar(profile); home.publish(check) }
  }
  func selectCar(_ profile: CatalogueCar) {
    check.selectCar(profile)
    if beforeShared == nil { home.selectCar(profile); home.publish(check) }
  }
  /// My home checks an explicit name for collisions. The answer screen can choose a free suffix.
  func keepCurrent(typedName: String? = nil) -> Bool {
    guard let dims = check.object, dims.isValid else { return false }
    let legs = check.savedLegs, defaultName = check.name
    if let typedName {
      guard home.updateThings({ latest in
        let title = MyThings.proposedName(latest, typedName: typedName, defaultName: defaultName)
        guard latest.count < MyThings.max, MyThings.canName(latest, title),
          !MyThings.alreadyKept(latest, typedName: typedName, defaultName: defaultName, dims: dims, legs: legs) else { return nil }
        return MyThings.add(latest, Thing(name: title, dims: dims, legs: legs))
      }) else { return false }
      if let saved = home.things.last { check.name = saved.name }
    } else {
      guard home.keep(name: defaultName, dims: dims, legs: legs),
        let saved = MyThings.keptThing(home.things, name: defaultName, dims: dims, legs: legs) else { return false }
      check.name = saved.name
    }
    check.confirmObject()
    return true
  }
  func open(_ thing: Thing, in space: Space) {
    check.open(thing, in: space)
    path.append(.check)
  }
  func open(_ preset: Preset) {
    check.select(preset)
    check.name = preset.label
    path.append(.check)
  }
}
enum Route: Hashable { case check, measure, place, settings, myHome }

@main struct WillItFitApp: App {
  @Environment(\.scenePhase) private var scenePhase
  @State private var state = AppState()
  var body: some Scene {
    WindowGroup {
      RootView().environment(state)
        .onAppear { launchLog.notice("first screen") }
        // ios/scripts/launches.py reads this: a picture alone cannot tell the app from the home screen.
        .onChange(of: scenePhase, initial: true) { _, phase in
          launchLog.notice("scene: \(phase == .active ? "in front" : "behind", privacy: .public)")
        }
        .tint(Ink.foreground)
        .onChange(of: scenePhase) { _, phase in
          state.publishHome()
          if phase == .active { state.home.refreshThings() }
        }
        .onOpenURL { state.receive($0) }
        #if DEBUG
        .onAppear { Demo.apply(state) }
        #endif
        .onContinueUserActivity(NSUserActivityTypeBrowsingWeb) { activity in
          if let url = activity.webpageURL { state.receive(url) }
        }
    }
  }
}

struct RootView: View {
  @Environment(AppState.self) private var state
  @Environment(\.requestReview) private var requestReview
  /// No prompt in debug builds, UI tests or the App Store screenshot runs: it would cover the screen.
  private var mayPromptForReview: Bool {
    #if DEBUG
    return false
    #else
    return ProcessInfo.processInfo.environment["XCTestConfigurationFilePath"] == nil
    #endif
  }
  var body: some View {
    @Bindable var state = state
    NavigationStack(path: $state.path) {
      HomeView()
        .navigationDestination(for: Route.self) { route in
          switch route {
          case .check: CheckView()
          case .measure: MeasureView()
          case .place: PlaceView()
          case .settings: SettingsView()
          case .myHome: MyHomeView()
          }
        }
    }
    .sheet(isPresented: Binding(get: { state.listing != nil }, set: { if !$0 { state.listing = nil } })) {
      if let item = state.listing {
        NavigationStack {
          Page {
            ListingSheet(item: item, home: state.home.listingHome(for: state.check), things: state.home.things,
              keep: { _ = state.home.keep(name: $0, dims: item.dimensions) },
              see: { state.check.space = $0; state.listing = nil })
          }
          .toolbar { Button("Done") { state.listing = nil } }
        }
      }
    }
    .onChange(of: state.reviewDue) { _, due in
      guard due else { return }
      if mayPromptForReview { requestReview() }
      state.reviewRequested()
    }
    .alert("Couldn’t open item", isPresented: Binding(get: { state.linkError != nil }, set: { if !$0 { state.linkError = nil } })) {
      Button("OK") { state.linkError = nil }
    } message: { Text(state.linkError ?? "") }
  }
}
