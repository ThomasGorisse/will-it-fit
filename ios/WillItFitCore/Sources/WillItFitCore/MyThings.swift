import Foundation

public struct Thing: Equatable, Sendable {
  public var name: String
  public var dims: Dimensions
  public init(name: String, dims: Dimensions) { self.name = name; self.dims = dims }
}

/// The person's moving-day list. No network or account is involved.
public enum MyThings {
  public static let max = 30
  public static let maxName = 40
  public static func cleanName(_ name: String) -> String {
    String(name.trimmingCharacters(in: .whitespacesAndNewlines)
      .replacingOccurrences(of: #"\s+"#, with: " ", options: .regularExpression).prefix(maxName))
  }
  private static func same(_ a: String, _ b: String) -> Bool { a.caseInsensitiveCompare(b) == .orderedSame }
  public static func add(_ things: [Thing], _ thing: Thing) -> [Thing] {
    let name = cleanName(thing.name)
    guard !name.isEmpty, thing.dims.isValid else { return things }
    var result = things
    var dims = thing.dims; dims.source = .typed
    let entry = Thing(name: name, dims: dims)
    if let i = result.firstIndex(where: { same($0.name, name) }) { result[i] = entry }
    else if result.count < max { result.append(entry) }
    return result
  }
  public static func keep(_ things: [Thing], name: String, dims: Dimensions) -> [Thing]? {
    let base = cleanName(name)
    guard dims.isValid, !base.isEmpty else { return nil }
    if let old = things.first(where: { same($0.name, base) }),
      old.dims.widthCm == dims.widthCm, old.dims.depthCm == dims.depthCm,
      old.dims.heightCm == dims.heightCm { return things }
    guard things.count < max else { return nil }
    var free = base
    for n in 2...(max + 1) {
      if canName(things, free) { break }
      let tag = " (\(n))"
      free = String(base.prefix(maxName - tag.count)).trimmingCharacters(in: .whitespaces) + tag
    }
    return add(things, Thing(name: free, dims: dims))
  }
  public static func canName(_ things: [Thing], _ name: String, exceptName: String? = nil) -> Bool {
    let name = cleanName(name)
    return !name.isEmpty && !things.contains { $0.name != exceptName && same($0.name, name) }
  }
  public static func rename(_ things: [Thing], oldName: String, name: String) -> [Thing] {
    guard canName(things, name, exceptName: oldName) else { return things }
    return things.map { $0.name == oldName ? Thing(name: cleanName(name), dims: $0.dims) : $0 }
  }
  public static func remove(_ things: [Thing], name: String) -> [Thing] { things.filter { $0.name != name } }
  public static func encode(_ things: [Thing]) -> String {
    let allowed = CharacterSet.alphanumerics.union(CharacterSet(charactersIn: "-._*"))
    return things.map {
      let name = $0.name.addingPercentEncoding(withAllowedCharacters: allowed) ?? ""
      let d = $0.dims
      return name + "|\(d.widthCm),\(d.depthCm),\(d.heightCm)" + (d.presetId.map { ",\($0)" } ?? "")
    }.joined(separator: "\n")
  }
  public static func decode(_ stored: String?) -> [Thing] {
    var things: [Thing] = []
    for line in (stored ?? "").components(separatedBy: .newlines) {
      let parts = line.components(separatedBy: "|")
      guard parts.count == 2, let name = parts[0].replacingOccurrences(of: "+", with: " ").removingPercentEncoding else { continue }
      let sides = parts[1].components(separatedBy: ",")
      guard (3...4).contains(sides.count), let w = Float(sides[0]), let d = Float(sides[1]), let h = Float(sides[2]) else { continue }
      let preset = sides.count == 4 && Preset.byId(sides[3]) != nil ? sides[3] : nil
      things = add(things, Thing(name: name, dims: Dimensions(widthCm: w, depthCm: d, heightCm: h, presetId: preset)))
    }
    return things
  }
}
