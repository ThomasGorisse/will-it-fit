import Foundation

private enum Role: Int { case width, depth, height, length }
private enum Token: Equatable {
  case num(Float)
  case per(Float)
  case label(Role, Bool)
  case times, other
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
  "mm": 0.1,
  "millimetre": 0.1,
  "millimetres": 0.1,
  "millimeter": 0.1,
  "millimeters": 0.1,
  "millimetri": 0.1,
  "milimetros": 0.1,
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
public func sizesFromText(_ text: String, _ defaultUnit: LengthUnit) -> TextSizes? {
  guard let tokens = tokenize(text) else { return nil }
  let runs = chains(tokens)
  let order = orderHint(tokens)
  var sides: [Float?] = [nil, nil, nil]
  func put(_ role: Role, _ cm: Float) {
    if validLengths([cm]) && sides[role.rawValue] == nil { sides[role.rawValue] = cm }
  }
  if let three = runs.first(where: { $0.count == 3 }) {
    for (role, item) in assign(three, order) { put(role, item.cm(three, defaultUnit)) }
  } else {
    for (role, measure) in named(tokens) {
      put(role, measure.value * (measure.cmPer ?? defaultUnit.toCm(1)))
    }
    if let two = runs.first(where: { $0.count == 2 }) {
      for (role, item) in assign(two, order) { put(role, item.cm(two, defaultUnit)) }
    }
  }
  let found = TextSizes(widthCm: sides[0], depthCm: sides[1], heightCm: sides[2])
  return found.count > 0 ? found : nil
}
private func match(_ pattern: String, _ chars: [Character], _ start: Int) -> [String]? {
  let s = String(chars.dropFirst(start))
  let regex = try! NSRegularExpression(pattern: pattern)
  guard let m = regex.firstMatch(in: s, options: .anchored, range: NSRange(s.startIndex..., in: s))
  else { return nil }
  return (0..<m.numberOfRanges).map { Range(m.range(at: $0), in: s).map { String(s[$0]) } ?? "" }
}
private func number(_ s: [Character], _ start: Int) -> (Float, Int) {
  if let m = match(#"(\d+) (\d+)/(\d+)"#, s, start) {
    return (Float(m[1])! + Float(m[2])! / Float(m[3])!, start + m[0].count)
  }
  if let m = match(#"(\d+)/(\d+)"#, s, start) {
    return (Float(m[1])! / Float(m[2])!, start + m[0].count)
  }
  if let m = match(#"(\d{1,3}) (\d{3})(?![\d.,/])"#, s, start) {
    return (Float(m[1] + m[2])!, start + m[0].count)
  }
  if let m = match(#"(\d{1,3})[.,](\d{3}) ?mm\b"#, s, start) {
    return (Float(m[1] + m[2])!, start + m[1].count + 4)
  }
  var j = start
  while j < s.count && s[j].isNumber { j += 1 }
  if j + 1 < s.count && (s[j] == "," || s[j] == ".") && s[j + 1].isNumber {
    j += 1
    while j < s.count && s[j].isNumber { j += 1 }
  }
  return (Float(String(s[start..<j]).replacingOccurrences(of: ",", with: ".")) ?? .nan, j)
}
private func tokenize(_ text: String) -> [Token]? {
  var s = text.decomposedStringWithCanonicalMapping.replacingOccurrences(
    of: #"\p{Mn}+"#, with: "", options: .regularExpression
  ).lowercased()
  for c in ["×", "✕", "✖", "*"] { s = s.replacingOccurrences(of: c, with: "x") }
  for c in ["″", "”", "“", "''"] { s = s.replacingOccurrences(of: c, with: "\"") }
  for c in ["\u{00a0}", "\u{202f}"] { s = s.replacingOccurrences(of: c, with: " ") }
  let chars = Array(s)
  var out: [Token] = []
  var i = 0
  while i < chars.count {
    let c = chars[i]
    if c.isNumber {
      let (value, end) = number(chars, i)
      out.append(.num(value))
      if let metres = match(#"m(\d{1,2})(?![\d.,])"#, chars, end),
        !String(chars.dropFirst(end)).hasPrefix("mm")
      {
        let cmPart = Float(metres[1])! * (metres[1].count == 1 ? 10 : 1)
        out[out.count - 1] = .num(value + cmPart / 100)
        out.append(.per(100))
        i = end + metres[0].count
      } else {
        i = end
      }
    } else if c.isLetter {
      var j = i
      while j < chars.count && chars[j].isLetter { j += 1 }
      word(String(chars[i..<j]), j < chars.count && chars[j].isNumber, &out)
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
  // Fold a compound before either chains or named sides can start at the inch part.
  var k = 0
  while k + 2 < out.count {
    if case .num(let feet) = out[k], out[k + 1] == .per(30.48) {
      var next = k + 2
      while token(out, next) == .other { next += 1 }
      if case .num(let inches)? = token(out, next) {
        guard next == k + 2, inches.isFinite, token(out, next + 1) == .per(LengthUnit.cmPerInch)
        else { return nil }
        out[k] = .num(feet * 12 + inches)
        out.removeSubrange((k + 1)...(k + 2))
      }
    }
    k += 1
  }
  return out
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
  var cmPer: Float?
  var role: Role?
  func cm(_ chain: [Item], _ unit: LengthUnit) -> Float {
    value * (cmPer ?? chain.last(where: { $0.cmPer != nil })?.cmPer ?? unit.toCm(1))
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
  guard case .num(let num)? = token(tokens, k) else { return nil }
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
  return (Item(value: num, cmPer: cmPer, role: role), k)
}
private func chains(_ tokens: [Token]) -> [[Item]] {
  var found: [[Item]] = []
  var i = 0
  while i < tokens.count {
    var chain: [Item] = []
    var j = i
    while let (m, next) = item(tokens, j) {
      chain.append(m)
      if token(tokens, next) == .times {
        j = next + 1
      } else {
        j = next
        break
      }
    }
    let bare =
      chain.allSatisfy { $0.cmPer == nil && $0.role == nil } && chain.contains { $0.value < 10 }
    let complete = token(tokens, i - 1) != .times && token(tokens, j - 1) != .times
    if (2...3).contains(chain.count) && !bare && complete {
      found.append(chain)
      i = j
    } else {
      i += 1
    }
  }
  return found
}
private func orderHint(_ tokens: [Token]) -> [Role]? {
  for i in tokens.indices {
    var roles: [Role] = []
    var k = i
    while case .label(let r, _)? = token(tokens, k) {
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
  let cmPer: Float?
}
private func named(_ tokens: [Token]) -> [(Role, Measure)] {
  var raw: [(Role, Measure)] = []
  for k in tokens.indices {
    if case .label(let role, let letter) = tokens[k] {
      guard case .num(let num)? = token(tokens, k + 1), token(tokens, k + 2) != .times else {
        continue
      }
      var unit: Float?
      if case .per(let v)? = token(tokens, k + 2) { unit = v }
      if unit == nil && !letter { continue }
      raw.append((role, Measure(value: num, cmPer: unit)))
      continue
    }
    guard case .num(let num) = tokens[k], case .per(let unit)? = token(tokens, k + 1),
      case .label(let role, false)? = token(tokens, k + 2)
    else { continue }
    if case .num? = token(tokens, k + 3) { continue }
    raw.append((role, Measure(value: num, cmPer: unit)))
  }
  return zip(resolve(raw.map { $0.0 }, repeatsDrop: true), raw.map(\.1)).compactMap { role, m in
    role.map { ($0, m) }
  }
}
