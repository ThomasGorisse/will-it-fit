import Foundation

/// Only the editor can explain a fit that depends on taking the legs off.
/// The checklist and older apps always see the full standing height in `dims`.
public struct SavedLegs: Codable, Equatable, Sendable {
  public let cm: Float
  public let guessed: Bool
  public init?(_ cm: Float, guessed: Bool, for dims: Dimensions) {
    guard dims.mayHaveLegs, dims.withoutLegs(cm).legsOffCm > 0 else { return nil }
    self.cm = cm
    self.guessed = guessed
  }
}

public struct Thing: Codable, Equatable, Sendable {
  public var name: String
  public var dims: Dimensions
  public let legs: SavedLegs?
  public init(name: String, dims: Dimensions, legs: SavedLegs? = nil) {
    self.name = name
    self.dims = dims.standing()
    self.legs = SavedLegs(legs?.cm ?? dims.legsOffCm, guessed: legs?.guessed ?? dims.legsGuessed, for: self.dims)
  }

  public init(from decoder: Decoder) throws {
    let fields = try decoder.container(keyedBy: CodingKeys.self)
    self.init(name: try fields.decode(String.self, forKey: .name),
      dims: try fields.decode(Dimensions.self, forKey: .dims),
      legs: try? fields.decode(SavedLegs.self, forKey: .legs))
  }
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
    var entry = thing
    entry.name = name
    entry.dims.source = .typed
    if let i = result.firstIndex(where: { same($0.name, name) }) { result[i] = entry }
    else if result.count < limit { result.append(entry) }
    return result
  }
  public static func contains(_ things: [Thing], name: String, dims: Dimensions, legs: SavedLegs? = nil) -> Bool {
    keptThing(things, name: name, dims: dims, legs: legs) != nil
  }
  /// Return the actual saved name, including any suffix, for this way of carrying the object.
  public static func keptThing(_ things: [Thing], name: String, dims: Dimensions, legs: SavedLegs? = nil) -> Thing? {
    let name = cleanName(name)
    let candidate = Thing(name: name, dims: dims, legs: legs)
    guard candidate.dims.isValid, !name.isEmpty else { return nil }
    return things.first {
      named(cleanName($0.name), name) && $0.legs == candidate.legs && $0.dims.widthCm == candidate.dims.widthCm
        && $0.dims.depthCm == candidate.dims.depthCm && $0.dims.heightCm == candidate.dims.heightCm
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
  public static func keep(_ things: [Thing], name: String, dims: Dimensions, legs: SavedLegs? = nil) -> [Thing]? {
    let base = cleanName(name)
    guard dims.isValid, dims.standing().isValid, !base.isEmpty else { return nil }
    if contains(things, name: base, dims: dims, legs: legs) { return things }
    guard things.count < max else { return nil }
    return add(things, Thing(name: suggestedName(things, name: base), dims: dims, legs: legs))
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
  public static func alreadyKept(_ things: [Thing], typedName: String, defaultName: String, dims: Dimensions?,
    legs: SavedLegs? = nil) -> Bool {
    guard let dims, cleanName(typedName).isEmpty else { return false }
    return contains(things, name: defaultName, dims: dims, legs: legs)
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
    return things.map { $0.name == oldName ? Thing(name: cleanName(name), dims: $0.dims, legs: $0.legs) : $0 }
  }
  public static func remove(_ things: [Thing], name: String) -> [Thing] { things.filter { $0.name != name } }
  public static func encode(_ things: [Thing]) -> String {
    let allowed = CharacterSet.alphanumerics.union(CharacterSet(charactersIn: "-._*"))
    return things.map { thing in
      let name = thing.name.addingPercentEncoding(withAllowedCharacters: allowed) ?? ""
      let d = thing.dims
      let sides = "\(d.widthCm),\(d.depthCm),\(d.heightCm)" + (d.presetId.map { ",\($0)" } ?? "")
      let line = "\(name)|\(sides)"
      guard let legs = thing.legs else { return line }
      // Old readers skip lines without a bar. Bind the extra line to this exact object.
      return line + "\nlegs:\(name):\(sides):\(legs.cm):\(legs.guessed ? "guess" : "measured")"
    }.joined(separator: "\n")
  }
  public static func decode(_ stored: String?) -> [Thing] {
    var things: [Thing] = []
    let lines = (stored ?? "").components(separatedBy: .newlines)
    for (index, line) in lines.enumerated() {
      let parts = line.components(separatedBy: "|")
      guard parts.count == 2, let name = parts[0].replacingOccurrences(of: "+", with: " ").removingPercentEncoding else { continue }
      let sides = parts[1].components(separatedBy: ",")
      guard (3...4).contains(sides.count), let w = Float(sides[0]), let d = Float(sides[1]), let h = Float(sides[2]) else { continue }
      let preset = sides.count == 4 && Preset.byId(sides[3]) != nil ? sides[3] : nil
      let dims = Dimensions(widthCm: w, depthCm: d, heightCm: h, presetId: preset)
      var legs: SavedLegs?
      if index + 1 < lines.count {
        let fields = lines[index + 1].components(separatedBy: ":")
        if fields.count == 5, fields[0] == "legs", fields[1] == parts[0], fields[2] == parts[1],
          let cm = Float(fields[3]), fields[4] == "guess" || fields[4] == "measured" {
          legs = SavedLegs(cm, guessed: fields[4] == "guess", for: dims)
        }
      }
      // Migration can merge two saved lists past the limit for new objects.
      things = adding(Thing(name: name, dims: dims, legs: legs), to: things, limit: .max)
    }
    return things
  }
}
