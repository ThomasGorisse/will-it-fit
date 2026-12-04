import Foundation
import WillItFitCore

#if DEBUG
/// Opens a screen at launch for CI captures: `-demo <space>:<preset>[:<car>]` (space home, door,
/// boot, hall, lift, settings, measure, place) and `-demoCard 1` to render the share card into Documents/card.png.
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
    switch parts.first {
    case "door": state.check.space = .door; state.path = [.check]
    case "boot": state.check.space = .boot; state.path = [.check]
    case "hall": state.check.space = .hall; state.path = [.check]
    case "lift": state.check.space = .lift; state.path = [.check]
    case "settings": state.path = [.settings]
    case "measure": state.path = [.check, .measure]
    case "place": state.path = [.check, .place]
    default: break
    }
  }
}
#endif
