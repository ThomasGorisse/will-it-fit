import Foundation
import Observation
import WillItFitCore
import WillItFitAppModel

@MainActor @Observable final class HomeStore {
  private let defaults: UserDefaults
  private(set) var things: [Thing]
  private(set) var measured: Set<Space> = []
  private var sizes: [String: Float] = [:]
  private(set) var car: BootPreset?
  init(defaults: UserDefaults = .standard) {
    self.defaults = defaults
    things = MyThings.decode(defaults.string(forKey: "myThings"))
    if let data = defaults.data(forKey: "homeSizes"), let saved = try? JSONDecoder().decode([String: Float].self, from: data) { sizes = saved }
    measured = Set((defaults.stringArray(forKey: "homeMeasured") ?? []).compactMap(Space.init(rawValue:)))
    car = defaults.string(forKey: "homeCar").flatMap(BootPreset.init(rawValue:))
  }
  func restore(_ check: inout CheckViewModel) {
    for (key, cm) in sizes { if let field = MeasureField(rawValue: key) { check.setCm(field, cm) } }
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
  }
  static func editedSpaces(old: CheckViewModel, new: CheckViewModel) -> [Space] {
    [Space.door, .hall, .lift].filter { space in
      let fields = MeasureField.space(space)
      let appliedMeasurement = fields.contains { new.inputs[$0]?.isMeasured == true && old.inputs[$0]?.isMeasured != true }
      return (appliedMeasurement || fields.contains { old.inputs[$0]?.cm != new.inputs[$0]?.cm })
        && fields.allSatisfy { new.inputs[$0]?.cm != nil }
    }
  }
  func capture(old: CheckViewModel, new: CheckViewModel) {
    if old.space != new.space {
      defaults.set(new.space == .stairs, forKey: "stairsSelected")
    }
    if old.stairMeasurements != new.stairMeasurements {
      let saved = new.restoredStairs
      if saved.measured {
        let flight = saved.stairs
        defaults.set(["width": flight.widthCm, "headroom": flight.headroomCm, "rise": flight.riseCm,
          "going": flight.goingCm, "turn": flight.turn] as [String: Any], forKey: "homeStairs")
      }
    }
    for space in Self.editedSpaces(old: old, new: new) {
      measured.insert(space)
      for field in MeasureField.space(space) { sizes[field.rawValue] = new.inputs[field]?.cm }
    }
    defaults.set(try? JSONEncoder().encode(sizes), forKey: "homeSizes")
    defaults.set(measured.map(\.rawValue), forKey: "homeMeasured")
  }
  func selectCar(_ profile: BootPreset) {
    car = profile
    defaults.set(profile.rawValue, forKey: "homeCar")
  }
  var bootLabel: String {
    guard let car else { return Space.boot.label }
    return "\(car.title) · " + String(localized: "Profile estimate")
  }
  func verdict(_ row: MovingDayRow) -> HomeVerdict { homeVerdict(row, bootTyped: car != nil) }
  func rows(for check: CheckViewModel) -> [(Thing, MovingDayRow)] {
    let saved = home(for: check)
    return orderMovingDay(things.map { ($0, movingDay($0.dims, saved)) }, bootTyped: car != nil)
  }
  func checklist(for check: CheckViewModel) -> String {
    movingDayChecklist(rows(for: check), unit: check.unit, door: Space.door.label, turn: Space.hall.label,
      car: bootLabel, bootTyped: car != nil, lift: Space.lift.label, stairs: Space.stairs.label,
      seatsDown: String(localized: " · rear seats down"))
  }
  func replace(_ things: [Thing]) {
    self.things = things
    defaults.set(MyThings.encode(things), forKey: "myThings")
  }
  @discardableResult func keep(name: String, dims: Dimensions) -> Bool {
    guard let kept = MyThings.keep(things, name: name, dims: dims) else { return false }
    replace(kept); return true
  }
  /// Saved valid measurements remain usable while an input is temporarily empty in the editor.
  func home(for check: CheckViewModel) -> Home {
    var saved = CheckViewModel(unit: check.unit)
    restore(&saved)
    let flight = saved.restoredStairs
    func n(_ f: MeasureField) -> Float { saved.inputs[f]!.cm! }
    return Home(door: Door(widthCm: n(.doorWidth), heightCm: n(.doorHeight)),
      hall: Hall(widthCm: n(.hallWidth), turnWidthCm: n(.hallTurn), ceilingCm: n(.hallHeight)),
      boot: (car ?? .estate).boot,
      lift: measured.contains(.lift) ? Lift(doorWidthCm: n(.liftDoorWidth), doorHeightCm: n(.liftDoorHeight),
        cabinWidthCm: n(.liftWidth), cabinDepthCm: n(.liftDepth), cabinHeightCm: n(.liftHeight)) : nil,
      stairs: flight.measured ? flight.stairs : nil)
  }
}
