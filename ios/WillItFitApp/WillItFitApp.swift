import SwiftUI
import Observation
import WillItFitCore
import WillItFitAppModel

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
  private func isExample(_ space: Space) -> Bool {
    if space == .stairs { return !check.restoredStairs.measured }
    return space != .boot && !home.measured.contains(space) && !sharedMeasurements.contains(space)
  }
  var exampleTitle: String? {
    let space = check.space
    guard isExample(space) else { return nil }
    var description = space.label
    if space == .door, let width = check.inputs[.doorWidth]?.cm, let height = check.inputs[.doorHeight]?.cm {
      description += " · \(formatNumber(width, check.unit)) × \(formatLength(height, check.unit))"
    }
    if space == .stairs {
      let flight = check.restoredStairs.stairs
      let size = "\(formatNumber(flight.widthCm, check.unit)) × \(formatLength(flight.headroomCm, check.unit))"
      description = String(localized: "Stairs \(size)")
    }
    return String(localized: "Example · \(description)")
  }
  var home: HomeStore
  private let defaults: UserDefaults
  var path: [Route] = [] {
    didSet { if path.isEmpty { endSharedCheck() } }
  }
  var showPass = false
  var linkError: String?
  init(defaults: UserDefaults = .standard) {
    self.defaults = defaults
    let home = HomeStore(defaults: defaults)
    self.home = home
    let unit = defaults.string(forKey: "lengthUnit").flatMap(LengthUnit.init(rawValue:))
      ?? LengthUnit.defaultFor(.current)
    var restored = CheckViewModel(unit: unit)
    restored.name = Preset.sofa3.label
    home.restore(&restored)
    check = restored
  }
  func setUnit(_ unit: LengthUnit) {
    var next = check
    let from = next.unit
    next.setUnit(unit)
    // Spaces never measured still show the typical size, which follows the unit (30 × 80 in, not
    // 30.7 × 78.7). It is not a measurement: My home keeps calling them typical.
    for space in [Space.door, .hall, .lift] where isExample(space) {
      next.followTypical(space, from: from)
    }
    switchingUnit = true
    check = next
    switchingUnit = false
    defaults.set(unit.rawValue, forKey: "lengthUnit")
  }
  func receive(_ url: URL) {
    if let shared = SharedCheck.parse(url: url) {
      beginSharedCheck(space: shared.space)
      check.importCheck(shared)
      linkError = nil; path = [.check]; showPass = false
      return
    }
    guard let item = SellerItem.parse(url: url) else {
      linkError = String(localized: "This item link is invalid. Use a Will It Fit seller link with W×D×H between 1 and 1000 cm.")
      return
    }
    beginSharedCheck(space: nil)
    check.importItem(item); linkError = nil; path = [.check]; showPass = false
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
    for space in [Space.door, .hall, .lift] where !home.measured.contains(space) {
      original.followTypical(space, from: from)
    }
    check = original // Restore while home capture is still suppressed.
    sharedMeasurements.removeAll()
    beforeShared = nil
  }
  func selectCar(_ profile: BootPreset) {
    check.car = profile
    if beforeShared == nil { home.selectCar(profile) }
  }
  func open(_ preset: Preset) {
    check.select(preset)
    check.name = preset.label
    path.append(.check)
  }
}
enum Route: Hashable { case check, measure, place, settings, myHome }

@main struct WillItFitApp: App {
  @State private var state = AppState()
  @State private var pass = PassStore(observeTransactions: Premium.on)
  @Environment(\.scenePhase) private var scenePhase
  var body: some Scene {
    WindowGroup {
      RootView().environment(state).environment(pass)
        .tint(Ink.foreground)
        .task { if Premium.on { await pass.load() } }
        .onChange(of: scenePhase) { _, phase in
          if phase == .active, Premium.on { Task { await pass.refresh() } }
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
    .sheet(isPresented: $state.showPass) { PassView() }
    .alert("Couldn’t open item", isPresented: Binding(get: { state.linkError != nil }, set: { if !$0 { state.linkError = nil } })) {
      Button("OK") { state.linkError = nil }
    } message: { Text(state.linkError ?? "") }
  }
}
