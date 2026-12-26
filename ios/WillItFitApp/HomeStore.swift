import Foundation
import Observation
import WillItFitCore
import WillItFitAppModel

@MainActor @Observable final class HomeStore {
  private let defaults: UserDefaults
  private let sharedFile: SharedHomeFile?
  private var lastPublished: ListingHome?
  /// What the person changed while the other process held the shared file: shown at once, saved as
  /// soon as the file is free.
  private var unsaved: [([Thing]) -> [Thing]?] = []
  private var latest: CheckViewModel?
  private var retry: Task<Void, Never>?
  private(set) var things: [Thing] {
    didSet {
      if unsaved.isEmpty, things != legacyThings { defaults.set(MyThings.encode(things), forKey: "myThings") }
    }
  }
  private(set) var measured: Set<Space> = []
  private var sizes: [String: Float] = [:]
  /// The sides of the hallway typed or measured. Up to 3.5.1 one side saved the three.
  private var givenHall: [MeasureField] = []
  private(set) var catalogueCarID: String?
  var catalogueCar: CatalogueCar? { CarCatalogue.car(catalogueCarID) }
  var hasCar: Bool { car != nil || catalogueCar != nil }
  private(set) var car: BootPreset?
  init(defaults: UserDefaults = .standard, sharedFile: SharedHomeFile? = nil) {
    self.sharedFile = sharedFile
    self.defaults = defaults
    things = MyThings.decode(defaults.string(forKey: "myThings"))
    if let data = defaults.data(forKey: "homeSizes"), let saved = try? JSONDecoder().decode([String: Float].self, from: data) { sizes = saved }
    measured = Set((defaults.stringArray(forKey: "homeMeasured") ?? []).compactMap(Space.init(rawValue:)))
    givenHall = (defaults.stringArray(forKey: "homeGivenHall") ?? []).compactMap(MeasureField.init(rawValue:))
    car = defaults.string(forKey: "homeCar").flatMap(BootPreset.init(rawValue:))
    catalogueCarID = defaults.string(forKey: "homeCatalogueCar")
  }
  func restore(_ check: inout CheckViewModel) {
    for (key, cm) in sizes { if let field = MeasureField(rawValue: key) { check.setCm(field, cm) } }
    givenHall.forEach { check.markGiven($0) }
    let raw = defaults.dictionary(forKey: "homeStairs") ?? [:]
    func length(_ key: String) -> Float? {
      guard let cm = raw[key] as? Float else { return nil }
      // NaN compares unequal to itself and would make an unrelated edit rewrite this record.
      return cm.isFinite ? cm : 0
    }
    check.restoreStairs(StairMeasurements(widthCm: length("width"), headroomCm: length("headroom"),
      riseCm: length("rise"), goingCm: length("going"), turn: raw["turn"] as? Bool ?? false))
    if defaults.bool(forKey: "stairsSelected") { check.space = .stairs }
    if let car { check.car = car }
    if let catalogueCar { check.selectCar(catalogueCar) }
  }
  static func editedSpaces(old: CheckViewModel, new: CheckViewModel) -> [Space] {
    [Space.door, .hall, .lift].filter { space in
      let fields = MeasureField.space(space)
      let appliedMeasurement = fields.contains { new.inputs[$0]?.isMeasured == true && old.inputs[$0]?.isMeasured != true }
      if space == .lift {
        return fields.contains { new.inputs[$0]?.isMeasured == true && old.inputs[$0] != new.inputs[$0] }
      }
      return (appliedMeasurement || fields.contains { old.inputs[$0]?.cm != new.inputs[$0]?.cm })
        && fields.allSatisfy { new.inputs[$0]?.cm != nil }
    }
  }
  func capture(old: CheckViewModel, new: CheckViewModel) {
    if old.space != new.space {
      defaults.set(new.space == .stairs, forKey: "stairsSelected")
    }
    let stairsChanged = old.stairMeasurements != new.stairMeasurements
    if stairsChanged {
      let saved = new.restoredStairs
      if saved.measured {
        let flight = saved.stairs
        defaults.set(["width": flight.widthCm, "headroom": flight.headroomCm, "rise": flight.riseCm,
          "going": flight.goingCm, "turn": flight.turn] as [String: Any], forKey: "homeStairs")
      }
    }
    let edited = Self.editedSpaces(old: old, new: new)
    if !edited.isEmpty {
      for space in edited {
        measured.insert(space)
        for field in MeasureField.space(space) {
          if space != .lift || new.inputs[field]?.isMeasured == true { sizes[field.rawValue] = new.inputs[field]?.cm }
        }
      }
      if edited.contains(.hall) {
        givenHall = MeasureField.space(.hall).filter { new.inputs[$0]?.isMeasured == true }
        defaults.set(givenHall.map(\.rawValue), forKey: "homeGivenHall")
      }
      defaults.set(try? JSONEncoder().encode(sizes), forKey: "homeSizes")
      defaults.set(measured.map(\.rawValue), forKey: "homeMeasured")
    }
    if lastPublished == nil || !edited.isEmpty || stairsChanged || old.unit != new.unit || old.object != new.object {
      publish(new)
    }
  }
  func selectCar(_ profile: BootPreset) {
    car = profile
    catalogueCarID = nil
    defaults.removeObject(forKey: "homeCatalogueCar")
    defaults.set(profile.rawValue, forKey: "homeCar")
  }
  func selectCar(_ profile: CatalogueCar) {
    car = nil; catalogueCarID = profile.id
    defaults.removeObject(forKey: "homeCar")
    defaults.set(profile.id, forKey: "homeCatalogueCar")
  }
  var bootLabel: String {
    if let catalogueCar { return catalogueCar.title + " · " + String(localized: "Profile estimate") }
    guard let car else { return Space.boot.label }
    return "\(car.label) · " + String(localized: "Profile estimate")
  }
  /// The way in that nobody measured yet, tried at its usual size.
  var typicalEntry: Set<Space> { Set([Space.door, .hall]).subtracting(measured) }
  func verdict(_ row: MovingDayRow) -> HomeVerdict { homeVerdict(row, bootTyped: hasCar, typical: typicalEntry) }
  func rows(for check: CheckViewModel) -> [(Thing, MovingDayRow)] {
    let saved = home(for: check)
    return orderMovingDay(things.map { ($0, movingDay($0.dims, saved)) }, bootTyped: hasCar)
  }
  func checklist(for check: CheckViewModel) -> String {
    movingDayChecklist(rows(for: check), unit: check.unit, door: Space.door.label, turn: Space.hall.label,
      car: bootLabel, bootTyped: hasCar, lift: Space.lift.label, stairs: Space.stairs.label,
      seatsDown: String(localized: " · rear seats down"), typical: typicalEntry)
  }
  func listingHome(for check: CheckViewModel) -> ListingHome {
    ListingHome(home: home(for: check), unit: check.unit,
      current: check.object ?? Preset.sofa3.dimensionsIn(check.unit), includesCar: hasCar,
      measured: measured)
  }

  private var legacyThings: [Thing] { MyThings.decode(defaults.string(forKey: "myThings")) }

  /// Never waits for the share extension: this runs before the first screen and on every edit. When
  /// the file is busy it tries again until the extension has the latest measurements.
  func publish(_ check: CheckViewModel) {
    guard let sharedFile else { return }
    latest = check
    let snapshot = listingHome(for: check)
    guard snapshot != lastPublished || !unsaved.isEmpty else { return }
    do {
      let contents = try sharedFile.update(repairWith: legacyThings, patience: 0) {
        $0.publish(snapshot, legacy: legacyThings)
        applyUnsaved(to: &$0)
      }
      saved(contents)
      lastPublished = snapshot
    } catch {
      lastPublished = nil // Retry even if the next edit only changes the name, or when the app comes or goes.
      if Self.isBusy(error) { tryAgain() }
    }
  }

  private static func isBusy(_ error: Error) -> Bool { (error as? POSIXError)?.code == .EAGAIN }
  private func applyUnsaved(to contents: inout SharedHomeFile.Contents) {
    for edit in unsaved { if let updated = edit(contents.things) { contents.things = updated } }
  }
  private func saved(_ contents: SharedHomeFile.Contents) {
    unsaved = []
    things = contents.things
  }
  private func tryAgain() {
    retry?.cancel()
    retry = Task { [weak self] in
      try? await Task.sleep(for: .milliseconds(500))
      guard !Task.isCancelled, let self, let latest = self.latest else { return }
      self.publish(latest)
    }
  }

  func refreshThings() {
    if unsaved.isEmpty, let sharedFile, let contents = try? sharedFile.read(), contents.hasMigratedThings { things = contents.things }
  }

  /// `edit` may run again later, on the list another process left: it must not read the screen.
  @discardableResult func updateThings(_ edit: @escaping ([Thing]) -> [Thing]?) -> Bool {
    if let sharedFile {
      var accepted = false
      do {
        saved(try sharedFile.update(patience: 0.2) { contents in
          contents.migrateThings(legacy: legacyThings)
          applyUnsaved(to: &contents)
          if let updated = edit(contents.things) {
            accepted = true
            contents.things = updated
          }
        })
        return accepted
      } catch {
        guard Self.isBusy(error), let updated = edit(things) else { return false }
        unsaved.append(edit)
        things = updated
        tryAgain()
        return true
      }
    }
    guard let updated = edit(things) else { return false }
    things = updated
    return true
  }
  @discardableResult func keep(name: String, dims: Dimensions, legs: SavedLegs? = nil) -> Bool {
    updateThings { MyThings.keep($0, name: name, dims: dims, legs: legs) }
  }
  /// Saved valid measurements remain usable while an input is temporarily empty in the editor.
  func home(for check: CheckViewModel) -> Home {
    var saved = CheckViewModel(unit: check.unit)
    restore(&saved)
    let flight = saved.restoredStairs
    return Home(
      door: saved.door ?? .typicalFor(check.unit),
      hall: saved.hall ?? .typicalFor(check.unit),
      boot: saved.boot ?? BootPreset.estate.boot,
      lift: measured.contains(.lift) ? saved.lift : nil,
      stairs: flight.measured ? flight.stairs : nil,
      missingLift: measured.contains(.lift) ? LiftField.allCases.filter { field in
        MeasureField(rawValue: field.rawValue).flatMap { saved.inputs[$0] }?.isMeasured != true
      } : nil,
      missingHall: measured.contains(.hall) ? saved.missingHall : nil)
  }
}
