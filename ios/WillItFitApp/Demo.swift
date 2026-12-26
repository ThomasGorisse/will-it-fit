import Foundation
import WillItFitCore

#if DEBUG
/// Opens a screen at launch for CI captures: `-demo <space>:<preset>[:<car>]` (space home, door,
/// boot, hall, lift, stairs, listing, settings, measure, place) and `-demoCard 1` to render the share card into Documents/card.png.
/// Debug builds only.
enum Demo {
  static var arguments: [String: String] {
    var out: [String: String] = [:]
    let args = ProcessInfo.processInfo.arguments
    for (i, a) in args.enumerated() where a.hasPrefix("-demo") && i + 1 < args.count { out[a] = args[i + 1] }
    return out
  }
  static var card: Bool { arguments["-demoCard"] == "1" }
  @MainActor static func apply(_ state: AppState) {
    guard let spec = arguments["-demo"] else { return }
    let parts = spec.split(separator: ":").map(String.init)
    if parts.count > 1, let preset = Preset.byId(parts[1]) { state.check.select(preset); state.check.name = preset.label }
    if parts.count > 2, let car = BootPreset(rawValue: parts[2]) { state.check.car = car }
    if parts.count > 2, let car = CarCatalogue.car(parts[2]) { state.check.selectCar(car) }
    switch parts.first {
    case "myhome", "myhome-empty":
      // Isolated capture data; never writes the person's standard defaults.
      let defaults = UserDefaults(suiteName: "my-home-captures")!
      defaults.removePersistentDomain(forName: "my-home-captures")
      state.home = HomeStore(defaults: defaults)
      state.check = .init(unit: .cm)
      defaults.removePersistentDomain(forName: "my-home-captures")
      state.home = HomeStore(defaults: defaults)
      if parts.first == "myhome" {
        state.check.setCm(.doorWidth, 80)
        state.home.updateThings { _ in [
          Thing(name: "Grandma’s sofa", dims: Dimensions(widthCm: 220, depthCm: 95, heightCm: 85)),
          Thing(name: "Moving box", dims: Dimensions(widthCm: 40, depthCm: 30, heightCm: 20)),
          Thing(name: "Bedside table", dims: Dimensions(widthCm: 45, depthCm: 40, heightCm: 55))] }
      }
      state.path = [.myHome]
    case "door": state.check.space = .door; state.path = [.check]
    case "legs-offer", "legs-off":
      state.check.space = .door
      if parts.first == "legs-off" { state.check.takeLegsOff() }
      state.path = [.check]
    case "boot": state.check.space = .boot; state.path = [.check]
    case "hall": state.check.space = .hall; state.path = [.check]
    case "hall-side":
      // Only the width typed, in the working copy of a received object: nothing is saved.
      let object = parts.count > 1 ? Preset.byId(parts[1]) ?? .sofa3 : .sofa3
      if let url = URL(string: SharedCheck(dims: object.dimensions).link()) { state.receive(url) }
      state.check.space = .hall; state.check.setCm(.hallWidth, 100, measured: true)
    case "lift": state.check.space = .lift; state.path = [.check]
    case "stairs":
      // A shared working copy keeps captures independent of the person's measurements and unit.
      let preset = parts.count > 1 ? Preset.byId(parts[1]) ?? .sofa3 : .sofa3
      let check = SharedCheck(dims: preset.dimensions, space: .stairs, stairs: .typical)
      if let url = URL(string: check.link()) { state.receive(url) }
    case "listing":
      if let object = state.check.object, let url = SellerItem(dimensions: object, name: state.check.name).url { state.receive(url) }
    case "settings": state.path = [.settings]
    case "measure": state.path = [.check, .measure]
    case "place": state.path = [.check, .place]
    default: break
    }
  }
}
#endif
