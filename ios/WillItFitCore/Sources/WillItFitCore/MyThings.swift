import Foundation

public struct Thing: Codable, Equatable, Sendable {
  public var name: String
  public var dims: Dimensions
  public init(name: String, dims: Dimensions) { self.name = name; self.dims = dims.standing() }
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
    adding(thing, to: things, limit: max)
  }
  private static func adding(_ thing: Thing, to things: [Thing], limit: Int) -> [Thing] {
    let name = cleanName(thing.name)
    guard !name.isEmpty, thing.dims.isValid else { return things }
    var result = things
    var dims = thing.dims.standing(); dims.source = .typed
    let entry = Thing(name: name, dims: dims)
    if let i = result.firstIndex(where: { same($0.name, name) }) { result[i] = entry }
    else if result.count < limit { result.append(entry) }
    return result
  }
  /// Identity for a saved object ignores provenance, but requires all three exact sides.
  public static func contains(_ things: [Thing], name: String, dims: Dimensions) -> Bool {
    let name = cleanName(name)
    return dims.isValid && !name.isEmpty && things.contains {
      named(cleanName($0.name), name) && $0.dims.widthCm == dims.widthCm
        && $0.dims.depthCm == dims.depthCm && $0.dims.heightCm == dims.heightCm
    }
  }
  /// The saved name is this name, or exactly the free name keep() builds from it: the name
  /// shortened to leave room for " (n)", then " (n)". A longer name with the same start is another.
  private static func named(_ saved: String, _ name: String) -> Bool {
    if same(saved, name) { return true }
    guard let r = saved.range(of: #" \(\d+\)$"#, options: .regularExpression) else { return false }
    let tag = String(saved[r])
    guard let n = Int(tag.dropFirst(2).dropLast()), (2...(max + 1)).contains(n),
      tag == " (\(n))" else { return false }
    return same(saved, String(name.prefix(maxName - tag.count)).trimmingCharacters(in: .whitespaces) + tag)
  }
  public static func keep(_ things: [Thing], name: String, dims: Dimensions) -> [Thing]? {
    let base = cleanName(name)
    guard dims.isValid, !base.isEmpty else { return nil }
    if contains(things, name: base, dims: dims) { return things }
    guard things.count < max else { return nil }
    return add(things, Thing(name: suggestedName(things, name: base), dims: dims))
  }
  /// A default name must never replace another thing, even when shortened for a suffix.
  public static func suggestedName(_ things: [Thing], name: String) -> String {
    let base = cleanName(name)
    guard !base.isEmpty else { return "" }
    if canName(things, base) { return base }
    for n in 2...(things.count + 1) {
      let tag = " (\(n))"
      let candidate = String(base.prefix(maxName - tag.count)).trimmingCharacters(in: .whitespaces) + tag
      if canName(things, candidate) { return candidate }
    }
    return ""
  }
  public static func proposedName(_ things: [Thing], typedName: String, defaultName: String) -> String {
    let typed = cleanName(typedName)
    return typed.isEmpty ? suggestedName(things, name: defaultName) : typed
  }
  /// With nothing typed, the object on screen may already be in the list under its default name:
  /// the screen says so and adds nothing.
  public static func alreadyKept(_ things: [Thing], typedName: String, defaultName: String, dims: Dimensions?) -> Bool {
    guard let dims, cleanName(typedName).isEmpty else { return false }
    return contains(things, name: defaultName, dims: dims)
  }
  public static func hasNameConflict(_ things: [Thing], typedName: String) -> Bool {
    !cleanName(typedName).isEmpty && !canName(things, typedName)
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
      let d = $0.dims.standing()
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
      // Migration can merge two saved lists past the limit for new objects.
      let thing = Thing(name: name, dims: Dimensions(widthCm: w, depthCm: d, heightCm: h, presetId: preset))
      things = adding(thing, to: things, limit: .max)
    }
    return things
  }
}
