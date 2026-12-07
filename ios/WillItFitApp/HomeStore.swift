import Foundation
import Observation
import WillItFitCore
import WillItFitAppModel

@MainActor @Observable final class HomeStore {
  private let defaults: UserDefaults
  private(set) var things: [Thing]
  private(set) var measured: Set<Space> = []
  private var sizes: [String: Float] = [:]
  private var car: BootPreset?
  init(defaults: UserDefaults = .standard) {
    self.defaults = defaults
    things = MyThings.decode(defaults.string(forKey: "myThings"))
    if let data = defaults.data(forKey: "homeSizes"), let saved = try? JSONDecoder().decode([String: Float].self, from: data) { sizes = saved }
    measured = Set((defaults.stringArray(forKey: "homeMeasured") ?? []).compactMap(Space.init(rawValue:)))
    car = defaults.string(forKey: "homeCar").flatMap(BootPreset.init(rawValue:))
  }
  func restore(_ check: inout CheckViewModel) {
    for (key, cm) in sizes { if let field = MeasureField(rawValue: key) { check.setCm(field, cm) } }
    if let car { check.car = car }
  }
  func capture(old: CheckViewModel, new: CheckViewModel) {
    for space in [Space.door, .hall, .lift] {
      let fields = MeasureField.space(space)
      if fields.contains(where: { old.inputs[$0]?.cm != new.inputs[$0]?.cm }),
        fields.allSatisfy({ new.inputs[$0]?.cm != nil }) {
        measured.insert(space)
        for field in fields { sizes[field.rawValue] = new.inputs[field]?.cm }
      }
    }
    // iOS currently offers published car profiles, not a measured boot editor.
    if old.car != new.car { car = new.car; defaults.set(new.car.rawValue, forKey: "homeCar") }
    defaults.set(try? JSONEncoder().encode(sizes), forKey: "homeSizes")
    defaults.set(measured.map(\.rawValue), forKey: "homeMeasured")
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
    func n(_ f: MeasureField) -> Float { saved.inputs[f]!.cm! }
    return Home(door: Door(widthCm: n(.doorWidth), heightCm: n(.doorHeight)),
      hall: Hall(widthCm: n(.hallWidth), turnWidthCm: n(.hallTurn), ceilingCm: n(.hallHeight)),
      boot: (car ?? check.car).boot,
      lift: measured.contains(.lift) ? Lift(doorWidthCm: n(.liftDoorWidth), doorHeightCm: n(.liftDoorHeight),
        cabinWidthCm: n(.liftWidth), cabinDepthCm: n(.liftDepth), cabinHeightCm: n(.liftHeight)) : nil)
  }
}
