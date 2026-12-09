import Foundation

private enum Role: Int { case width, depth, height, length }
private enum Token: Equatable {
  /// The second value: what "1.200" or "1,200" is worth if its unit turns out to be millimetres.
  case num(Float, Float?)
  case per(Float)
  case label(Role, Bool)
  case times, other
}
private let cmPerMm: Float = 0.1
/// The most a number before lettered sizes can be and still be how many there are, not a size.
private let maxCount: Float = 10

/// A number in centimetres once its unit is known. "1.200" is 1.2 in metres and twelve hundred in
/// millimetres, where nobody writes thousandths: the unit of a run often comes after its last
/// number ("1.200 x 600 x 750 mm"), so the mark is read here and not with the digits.
private func inCm(_ value: Float, _ thousands: Float?, _ cmPer: Float) -> Float {
  (cmPer == cmPerMm ? thousands ?? value : value) * cmPer
}
private let units: [String: Float] = [
  "cm": 1,
  "cms": 1,
  "centimetre": 1,
  "centimetres": 1,
  "centimeter": 1,
  "centimeters": 1,
  "zentimeter": 1,
  "centimetri": 1,
  "centimetro": 1,
  "centimetros": 1,
  "mm": cmPerMm,
  "millimetre": cmPerMm,
  "millimetres": cmPerMm,
  "millimeter": cmPerMm,
  "millimeters": cmPerMm,
  "millimetri": cmPerMm,
  "milimetros": cmPerMm,
  "m": 100,
  "metre": 100,
  "metres": 100,
  "meter": 100,
  "meters": 100,
  "metri": 100,
  "metro": 100,
  "metros": 100,
  "in": LengthUnit.cmPerInch,
  "inch": LengthUnit.cmPerInch,
  "inches": LengthUnit.cmPerInch,
  "pouce": LengthUnit.cmPerInch,
  "pouces": LengthUnit.cmPerInch,
  "zoll": LengthUnit.cmPerInch,
  "pulgada": LengthUnit.cmPerInch,
  "pulgadas": LengthUnit.cmPerInch,
  "pollici": LengthUnit.cmPerInch,
  "pollice": LengthUnit.cmPerInch,
  "polegada": LengthUnit.cmPerInch,
  "polegadas": LengthUnit.cmPerInch,
  "ft": 30.48,
  "feet": 30.48,
  "foot": 30.48,
]
private let words: [String: Role] = [
  "width": .width,
  "wide": .width,
  "largeur": .width,
  "large": .width,
  "larg": .width,
  "breite": .width,
  "breit": .width,
  "ancho": .width,
  "anchura": .width,
  "larghezza": .width,
  "largh": .width,
  "largura": .width,
  "depth": .depth,
  "deep": .depth,
  "profondeur": .depth,
  "profond": .depth,
  "prof": .depth,
  "tiefe": .depth,
  "tief": .depth,
  "fondo": .depth,
  "profundidad": .depth,
  "profondita": .depth,
  "profundidade": .depth,
  "height": .height,
  "high": .height,
  "tall": .height,
  "hauteur": .height,
  "haut": .height,
  "hohe": .height,
  "hoehe": .height,
  "hoch": .height,
  "alto": .height,
  "altura": .height,
  "altezza": .height,
  "length": .length,
  "long": .length,
  "longueur": .length,
  "lange": .length,
  "laenge": .length,
  "largo": .length,
  "longitud": .length,
  "lunghezza": .length,
  "comprimento": .length,
  "comp": .length,
]
private let letters: [String: Role] = [
  "w": .width, "b": .width, "d": .depth, "p": .depth, "t": .depth, "h": .height, "l": .length,
]

extension TextSizes {
  public var count: Int { [widthCm, depthCm, heightCm].compactMap { $0 }.count }
  public func applyTo(_ dims: Dimensions) -> Dimensions {
    Dimensions(
      widthCm: widthCm ?? dims.widthCm, depthCm: depthCm ?? dims.depthCm,
      heightCm: heightCm ?? dims.heightCm)
  }
}
/// How much of a text is read, in UTF-16 units as on Android: a whole product page and more.
public let maxSizeTextLength = 200_000

/// The part of `text` that is read: whole lines, so that no run of sizes is cut in two. A text
/// that long without a line break is cut at a space, and whatever run the cut falls in is left
/// dangling on a "x": it is not read, rather than read short.
func boundedSizeText(_ text: String) -> String {
  guard text.utf16.count > maxSizeTextLength else { return text }
  var head = Array(text.utf16.prefix(maxSizeTextLength))
  if let line = head.lastIndex(of: 0x0A), line > 0 {
    head.removeSubrange(line...)
  } else {
    if let space = head.lastIndex(of: 0x20), space > 0 { head.removeSubrange(space...) }
    head.append(contentsOf: " x".utf16)
  }
  return String(decoding: head, as: UTF16.self)
}
/// A side outside `Dimensions.minCm...maxCm` is left out and the others stand: a rug is
/// "160 x 230 x 0,5 cm". A side of a run of three that cannot be read at all gives nothing: the
/// two others would sit beside a third left from the object before.
public func sizesFromText(_ text: String, _ defaultUnit: LengthUnit) -> TextSizes? {
  var visits = 0
  return sizesFromText(text, defaultUnit, visits: &visits)
}
/// `visits`: how many times the reading looked at a token, each turn of each loop over the text.
/// The tests hold it to a bound that grows with the text and no faster, without a clock.
func sizesFromText(_ text: String, _ defaultUnit: LengthUnit, visits: inout Int) -> TextSizes? {
  guard let tokens = tokenize(boundedSizeText(text), &visits) else { return nil }
  let runs = chains(tokens, &visits)
  let order = orderHint(tokens, &visits)
  var sides: [Float?] = [nil, nil, nil]
  func put(_ role: Role, _ cm: Float) {
    if validLengths([cm]) && sides[role.rawValue] == nil { sides[role.rawValue] = cm }
  }
  if let three = runs.first(where: { $0.count == 3 }) {
    for (role, item) in assign(three, order) {
      let cm = item.cm(three, defaultUnit)
      // Not a number ("1/0"), or a mark that gives no size as a decimal one or as thousands.
      if !cm.isFinite || (item.thousands != nil && !validLengths([cm])) { return nil }
      put(role, cm)
    }
  } else {
    for (role, measure) in named(tokens, &visits) {
      put(role, inCm(measure.value, measure.thousands, measure.cmPer ?? defaultUnit.toCm(1)))
    }
    if let two = runs.first(where: { $0.count == 2 }) {
      for (role, item) in assign(two, order) { put(role, item.cm(two, defaultUnit)) }
    }
  }
  let found = TextSizes(widthCm: sides[0], depthCm: sides[1], heightCm: sides[2])
  return found.count > 0 ? found : nil
}
private let mixedFraction = try! NSRegularExpression(pattern: #"([0-9]+) ([0-9]+)/([0-9]+)"#)
private let fraction = try! NSRegularExpression(pattern: #"([0-9]+)/([0-9]+)"#)
private let spacedThousands = try! NSRegularExpression(
  pattern: #"([0-9]{1,3}) ([0-9]{3})(?![0-9.,/])"#)
// At most three groups of thousands: a longer list of numbers ("1,200,300,400,…") must not be
// read to its end from each of its numbers.
private let groupedDecimal = try! NSRegularExpression(
  pattern:
    #"([1-9][0-9]{0,2})(?:((?:\.[0-9]{3}){1,3}),|((?:,[0-9]{3}){1,3})\.)([0-9]+)(?![0-9]|[.,][0-9])"#
)
private let metresCm = try! NSRegularExpression(pattern: #"m([0-9]{1,2})(?![0-9.,])"#)

/// The groups of `regex` at `start`, or nil. Only the next characters are looked at, more than
/// any number is long, so that a long text is not copied once for each of its numbers.
private func match(_ regex: NSRegularExpression, _ chars: [Character], _ start: Int) -> [String]? {
  let s = String(chars[start..<min(chars.count, start + 64)])
  guard let m = regex.firstMatch(in: s, options: .anchored, range: NSRange(s.startIndex..., in: s))
  else { return nil }
  return (0..<m.numberOfRanges).map { Range(m.range(at: $0), in: s).map { String(s[$0]) } ?? "" }
}
private func number(_ s: [Character], _ start: Int) -> (Float, Float?, Int) {
  if let m = match(mixedFraction, s, start) {
    return (Float(m[1])! + Float(m[2])! / Float(m[3])!, nil, start + m[0].count)
  }
  if let m = match(fraction, s, start) {
    return (Float(m[1])! / Float(m[2])!, nil, start + m[0].count)
  }
  // "1.200,50" or "1,200.50": thousands and a decimal part, each with its own mark, are one
  // number. Read in two, the "50" would start a run of its own. Not "1 200,50": a space before
  // a decimal number is as often a count before a size ("Lot de 2 152,4 x 213,4 cm").
  if let m = match(groupedDecimal, s, start) {
    let whole = m[1] + (m[2] + m[3]).filter(\.isPlainDigit)
    return (Float("\(whole).\(m[4])") ?? .nan, nil, start + m[0].count)
  }
  if let m = match(spacedThousands, s, start) {
    return (Float(m[1] + m[2])!, nil, start + m[0].count)
  }
  var j = start
  while j < s.count && s[j].isPlainDigit { j += 1 }
  let whole = j - start
  var decimals = 0
  if j + 1 < s.count && (s[j] == "," || s[j] == ".") && s[j + 1].isPlainDigit {
    j += 1
    while j < s.count && s[j].isPlainDigit {
      j += 1
      decimals += 1
    }
  }
  let value = Float(String(s[start..<j]).replacingOccurrences(of: ",", with: ".")) ?? .nan
  // "1.200" or "1,200": one to three digits, a mark, three digits. Not "0.750".
  var thousands: Float?
  if (1...3).contains(whole) && decimals == 3 && s[start] != "0" {
    thousands = Float(String(s[start..<(start + whole)] + s[(j - 3)..<j]))
  }
  return (value, thousands, j)
}
/// Digits of any script and full-width forms as their plain ones: "１２０ｘ６０ｃｍ" and "١٢٠" read
/// like "120x60cm" and "120". Not a compatibility normalisation of the whole text: the "²" of
/// "12m²" is not a digit.
private func plainForms(_ text: String) -> String {
  var out = String.UnicodeScalarView()
  for u in text.unicodeScalars {
    let v = u.value
    if v < 0x80 {
      out.append(u)
    } else if u.properties.generalCategory == .decimalNumber,
      let n = u.properties.numericValue, (0...9).contains(n)
    {
      out.append(Unicode.Scalar(UInt8(0x30 + Int(n))))
    } else if (0xFF01...0xFF5E).contains(v), let plain = Unicode.Scalar(v - 0xFEE0) {
      out.append(plain)  // full-width letters and signs
    } else if v == 0x3000 {
      out.append(" ")  // ideographic space
    } else if v == 0x066B {
      out.append(".")  // Arabic decimal mark
    } else if v == 0x066C {
      out.append(",")  // Arabic thousands mark
    } else {
      out.append(u)
    }
  }
  return String(out)
}
extension Character {
  /// Only these are digits past `plainForms`: what `Float` reads.
  fileprivate var isPlainDigit: Bool { isASCII && isNumber }
}
private func tokenize(_ text: String, _ visits: inout Int) -> [Token]? {
  var s = plainForms(text).decomposedStringWithCanonicalMapping.replacingOccurrences(
    of: #"\p{Mn}+"#, with: "", options: .regularExpression
  ).lowercased()
  for c in ["×", "✕", "✖", "*"] { s = s.replacingOccurrences(of: c, with: "x") }
  for c in ["″", "”", "“", "''"] { s = s.replacingOccurrences(of: c, with: "\"") }
  for c in ["\u{00a0}", "\u{202f}"] { s = s.replacingOccurrences(of: c, with: " ") }
  let chars = Array(s)
  var out: [Token] = []
  var i = 0
  while i < chars.count {
    visits += 1
    let c = chars[i]
    if c.isPlainDigit {
      let (value, thousands, end) = number(chars, i)
      out.append(.num(value, thousands))
      if !(end + 1 < chars.count && chars[end] == "m" && chars[end + 1] == "m"),
        let metres = match(metresCm, chars, end)
      {
        let cmPart = Float(metres[1])! * (metres[1].count == 1 ? 10 : 1)
        out[out.count - 1] = .num(value + cmPart / 100, nil)
        out.append(.per(100))
        i = end + metres[0].count
      } else {
        i = end
      }
    } else if c.isLetter {
      var j = i
      while j < chars.count && chars[j].isLetter { j += 1 }
      word(String(chars[i..<j]), j < chars.count && chars[j].isPlainDigit, &out)
      i = j
    } else if ["'", "’", "′"].contains(c) {
      out.append(.per(30.48))
      i += 1
    } else if c == "\"" {
      out.append(.per(LengthUnit.cmPerInch))
      i += 1
    } else if c.isWhitespace || [":", "=", ".", "(", ")"].contains(c) {
      i += 1
    } else {
      out.append(.other)
      i += 1
    }
  }
  // Fold a compound before either chains or named sides can start at the inch part. Into a new
  // array, read once: taking tokens out of the middle of an array costs its length each time.
  var folded: [Token] = []
  folded.reserveCapacity(out.count)
  var k = 0
  while k < out.count {
    visits += 1
    if case .num(let feet, _) = out[k], token(out, k + 1) == .per(30.48) {
      var next = k + 2
      while token(out, next) == .other {
        next += 1
        visits += 1
      }
      if case .num(let inches, _)? = token(out, next) {
        guard next == k + 2, inches.isFinite, token(out, next + 1) == .per(LengthUnit.cmPerInch)
        else { return nil }
        folded.append(.num(feet * 12 + inches, nil))
        k += 3  // the feet, their mark and the inches; the inch mark stays as the unit
        continue
      }
    }
    folded.append(out[k])
    k += 1
  }
  return folded
}
private func word(_ w: String, _ followedByDigit: Bool, _ out: inout [Token]) {
  if followedByDigit && w.count > 1 && w.hasSuffix("x") {
    let head = String(w.dropLast())
    if units[head] != nil || letters[head] != nil || words[head] != nil {
      word(head, false, &out)
      out.append(.times)
      return
    }
  }
  if ["de", "di", "of", "em"].contains(w) { return }
  let parts = w.components(separatedBy: "x")
  if parts.count >= 2 && parts.allSatisfy({ $0.count == 1 && letters[$0] != nil }) {
    for (i, l) in parts.enumerated() {
      if i > 0 { out.append(.times) }
      out.append(.label(letters[l]!, true))
    }
    return
  }
  if ["x", "by"].contains(w) {
    out.append(.times)
  } else if let v = units[w] {
    out.append(.per(v))
  } else if let r = letters[w] {
    out.append(.label(r, true))
  } else if let r = words[w] {
    out.append(.label(r, false))
  } else {
    out.append(.other)
  }
}
private struct Item {
  let value: Float
  let thousands: Float?
  var cmPer: Float?
  var role: Role?
  /// In the unit written on it, else the one the run ends with, else the app's.
  func cm(_ chain: [Item], _ unit: LengthUnit) -> Float {
    inCm(
      value, thousands, cmPer ?? chain.last(where: { $0.cmPer != nil })?.cmPer ?? unit.toCm(1))
  }
}
private func token(_ tokens: [Token], _ index: Int) -> Token? {
  tokens.indices.contains(index) ? tokens[index] : nil
}
private func item(_ tokens: [Token], _ start: Int) -> (Item, Int)? {
  var k = start
  var role: Role?
  var cmPer: Float?
  if case .label(let r, _)? = token(tokens, k) {
    role = r
    k += 1
  }
  guard case .num(let num, let thousands)? = token(tokens, k) else { return nil }
  k += 1
  if case .per(let v)? = token(tokens, k) {
    cmPer = v
    k += 1
  }
  if case .label(let r, true)? = token(tokens, k), role == nil {
    role = r
    k += 1
    if cmPer == nil, case .per(let v)? = token(tokens, k) {
      cmPer = v
      k += 1
    }
  }
  return (Item(value: num, thousands: thousands, cmPer: cmPer, role: role), k)
}
private func chains(_ tokens: [Token], _ visits: inout Int) -> [[Item]] {
  var found: [[Item]] = []
  var i = 0
  var stripped = -1  // where a run is read again without its leading side letter
  var resumed = -1  // where a run is read again from its first size with a side on it
  while i < tokens.count {
    var chain: [Item] = []
    var starts: [Int] = []
    var j = i
    while true {
      visits += 1
      guard let (m, next) = item(tokens, j) else { break }
      chain.append(m)
      starts.append(j)
      if token(tokens, next) == .times {
        j = next + 1
      } else {
        j = next
        break
      }
    }
    let sided = chain.firstIndex { $0.role != nil } ?? 0
    // A small whole number before sizes that each have a side on them is a count, not a size:
    // "4 x W 45 x D 52 cm" is two sizes, and the height is not given. It is a count only when it
    // has no unit, is 10 at most and smaller than each of those sizes: "120 x l 60 x H 75" is
    // three sizes. The count goes before the run is said to be two or three sizes. Not where the
    // run is read again without its side letter: that first number is a size ("L 120 x l 60 x …").
    var counted = false
    if i != stripped, sided == 1, chain.count >= 3, let first = chain.first {
      counted =
        first.cmPer == nil && first.thousands == nil
        && first.value == first.value.rounded(.down) && first.value <= maxCount
        && chain[1...].allSatisfy({ $0.role != nil && $0.value > first.value })
    }
    let sizes = counted ? Array(chain[sided...]) : chain
    let bare =
      sizes.allSatisfy { $0.cmPer == nil && $0.role == nil } && sizes.contains { $0.value < 10 }
    let complete =
      (i == resumed || token(tokens, i - 1) != .times) && token(tokens, j - 1) != .times
    // A run is never read again from each of its numbers: four numbers are not a triplet, and
    // the time stays linear however long the run. A run that is not taken is read once more,
    // either without the side letter in front of it, which may be the end of a written order
    // ("H x B x T: 83 x …"), or from its first size with a side on it, when all before are plain
    // numbers: a count, as in "4 x B 45 x T 52 x H 90 cm".
    let taken = (2...3).contains(sizes.count) && !bare && complete
    if taken { found.append(sizes) }
    var startsWithLabel = false
    if case .label = tokens[i] { startsWithLabel = true }
    if taken {
      i = j
    } else if chain.count < 2 {
      i += 1
    } else if i == resumed || i == stripped {
      i = j
    } else if startsWithLabel {
      i += 1
      stripped = i
    } else if sided > 0 && chain[..<sided].allSatisfy({ $0.cmPer == nil }) {
      i = starts[sided]
      resumed = i
    } else {
      i = j
    }
  }
  return found
}
private func orderHint(_ tokens: [Token], _ visits: inout Int) -> [Role]? {
  for i in tokens.indices {
    var roles: [Role] = []
    var k = i
    while true {
      visits += 1
      guard case .label(let r, _)? = token(tokens, k) else { break }
      roles.append(r)
      if token(tokens, k + 1) == .times { k += 2 } else { break }
    }
    if roles.count >= 2 { return roles }
  }
  return nil
}
private func resolve(_ roles: [Role?], repeatsDrop: Bool = false) -> [Role?] {
  let hasLength = roles.contains(.length)
  var taken: Set<Role> = []
  return roles.map { r in
    let named: Role? = r == .length ? .width : (r == .width && hasLength ? .depth : r)
    let role: Role?
    if let named, taken.contains(named) && repeatsDrop {
      role = nil
    } else if named == nil || taken.contains(named!) {
      role = [Role.width, .depth, .height].first { !taken.contains($0) }
    } else {
      role = named
    }
    if let role { taken.insert(role) }
    return role
  }
}
private func assign(_ chain: [Item], _ order: [Role]?) -> [(Role, Item)] {
  let roles: [Role?]
  if chain.allSatisfy({ $0.role != nil }) {
    roles = chain.map(\.role)
  } else if let order, order.count == chain.count {
    roles = order.map { $0 }
  } else {
    roles = Array([Role.width, .depth, .height].prefix(chain.count)).map { $0 }
  }
  return zip(resolve(roles), chain).compactMap { role, item in role.map { ($0, item) } }
}
private struct Measure {
  let value: Float
  let thousands: Float?
  let cmPer: Float?
}
private func named(_ tokens: [Token], _ visits: inout Int) -> [(Role, Measure)] {
  var raw: [(Role, Measure)] = []
  for k in tokens.indices {
    visits += 1
    if case .label(let role, let letter) = tokens[k] {
      guard case .num(let num, let thousands)? = token(tokens, k + 1),
        token(tokens, k + 2) != .times
      else { continue }
      var unit: Float?
      if case .per(let v)? = token(tokens, k + 2) { unit = v }
      if unit == nil && !letter { continue }
      raw.append((role, Measure(value: num, thousands: thousands, cmPer: unit)))
      continue
    }
    guard case .num(let num, let thousands) = tokens[k],
      case .per(let unit)? = token(tokens, k + 1),
      case .label(let role, false)? = token(tokens, k + 2)
    else { continue }
    if case .num? = token(tokens, k + 3) { continue }
    raw.append((role, Measure(value: num, thousands: thousands, cmPer: unit)))
  }
  return zip(resolve(raw.map { $0.0 }, repeatsDrop: true), raw.map(\.1)).compactMap { role, m in
    role.map { ($0, m) }
  }
}
