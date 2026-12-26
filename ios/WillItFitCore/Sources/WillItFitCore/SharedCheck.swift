import Foundation

extension Space { public var key: String { rawValue } }
extension SharedCheck {
  public static let host = "thomasgorisse.github.io"
  public static let path = "/willitfit/check/"
  public static let linkBase = "https://\(host)\(path)"
  public func query() -> String {
    var fields: [String] = [], exact: [String] = []
    func addSizes(_ key: String, _ sizes: [Float]) {
      let rounded = Self.join(sizes)
      fields.append(key + "=" + rounded)
      if Self.numbers(rounded, sizes.count) != sizes {
        exact.append(key + ":" + sizes.map { String($0) }.joined(separator: "x"))
      }
    }
    addSizes("o", [dims.widthCm, dims.depthCm, dims.heightCm])
    if let id = dims.presetId { fields.append("p=" + id) }
    if dims.legsOffCm > 0 {
      addSizes("legs", [dims.legsOffCm])
      if dims.legsGuessed { fields.append("legsGuess=1") }
    }
    switch space {
    case .door:
      if let d = door { addSizes("door", [d.widthCm, d.heightCm]) }
    case .boot:
      if let b = boot {
        addSizes("boot", [b.openingWidthCm, b.openingHeightCm, b.lengthCm, b.widthCm, b.heightCm])
        if let down = b.seatsDownLengthCm { addSizes("bootDown", [down]) }
        if let car = CarCatalogue.car(catalogueCarID), car.boot == b { fields.append("bootId=" + car.id) }
        else if let bootPreset, bootPreset.boot == b { fields.append("bootId=" + bootPreset.linkID) }
      }
    case .hall:
      if let h = hall { addSizes("hall", [h.widthCm, h.turnWidthCm, h.ceilingCm]) }
    case .lift:
      if let l = lift {
        addSizes("lift", [l.doorWidthCm, l.doorHeightCm, l.cabinWidthCm, l.cabinDepthCm, l.cabinHeightCm])
      }
    case .stairs:
      if let s = stairs { addSizes("stairs", [s.widthCm, s.headroomCm, s.riseCm, s.goingCm, s.turn ? 1 : 0]) }
    case nil: break
    }
    if !exact.isEmpty { fields.append("exact=" + exact.joined(separator: "~")) }
    if unit == .inch { fields.append("u=in") }
    return fields.joined(separator: "&")
  }
  public func link() -> String { "\(Self.linkBase)#\(query())" }
  /// Android shares a fragment, and also accepts a query (older links/install referrers).
  /// Keep URL validation at the boundary, separate from the shared parameter parser.
  public static func parse(url: URL) -> Self? {
    guard let c = URLComponents(url: url, resolvingAgainstBaseURL: false),
      c.scheme?.lowercased() == "https", c.host?.lowercased() == host,
      c.user == nil, c.password == nil, c.port == nil,
      c.path == path || c.path == String(path.dropLast()) else { return nil }
    return parse(c.percentEncodedFragment ?? c.percentEncodedQuery)
  }
  public static func parse(_ query: String?) -> Self? {
    guard var query, !query.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty,
      query.utf16.count <= 512
    else { return nil }
    if query.hasPrefix("#") { query.removeFirst() }
    if query.hasPrefix("?") { query.removeFirst() }
    var params: [String: String] = [:]
    for pair in query.split(separator: "&", omittingEmptySubsequences: false) {
      guard let i = pair.firstIndex(of: "="), i > pair.startIndex else { continue }
      let value = String(pair[pair.index(after: i)...]).replacingOccurrences(of: "+", with: " ")
      guard let decoded = value.removingPercentEncoding else { continue }
      params[String(pair[..<i])] = decoded  // Last duplicate wins, as Kotlin toMap().
    }
    let exact = exactFields(params)
    params.merge(exact) { _, precise in precise }
    guard let o = numbers(params["o"], 3) else { return nil }
    var dims = Dimensions(widthCm: o[0], depthCm: o[1], heightCm: o[2])
    guard dims.isValid else { return nil }
    if let legs = numbers(params["legs"], 1)?.first,
      Legs.rangeCm.contains(legs), dims.heightCm + legs <= Dimensions.maxCm {
      dims.legsOffCm = legs
      dims.legsGuessed = params["legsGuess"] == "1"
    }
    let standing = dims.standing()
    let preset = Preset.byId(params["p"])
    let isPreset =
      preset.map { p in
        LengthUnit.allCases.contains { u in
          let d = p.dimensionsIn(u)
          return abs(d.widthCm - dims.widthCm) < 0.06 && abs(d.depthCm - dims.depthCm) < 0.06
            && abs(d.heightCm - standing.heightCm) < 0.06
        }
      } ?? false
    if isPreset {
      dims.presetId = preset?.id
    } else {
      // A size match cannot turn an object with removable legs into a bed, for example.
      let match = standing.withMatchingPreset()
      if dims.legsOffCm == 0 || match.mayHaveLegs { dims.presetId = match.presetId }
    }
    let unit: LengthUnit = params["u"] == "in" ? .inch : .cm
    if let v = numbers(params["door"], 2) {
      let d = Door(widthCm: v[0], heightCm: v[1])
      if d.isValid { return Self(dims: dims, space: .door, door: d, unit: unit) }
    }
    if let v = numbers(params["boot"], 5) {
      let down = numbers(params["bootDown"], 1)?.first.flatMap { validLengths([$0]) ? $0 : nil }
      let b = Boot(
        openingWidthCm: v[0], openingHeightCm: v[1], lengthCm: v[2], widthCm: v[3], heightCm: v[4],
        seatsDownLengthCm: down)
      if b.isValid {
        let preset = BootPreset.allCases.first { $0.linkID == params["bootId"] && $0.boot == b }
        return Self(dims: dims, space: .boot, boot: b, unit: unit, bootPreset: preset,
          catalogueCarID: CarCatalogue.car(params["bootId"]).flatMap { $0.boot == b ? $0.id : nil })
      }
    }
    if let v = numbers(params["hall"], 3) {
      let h = Hall(widthCm: v[0], turnWidthCm: v[1], ceilingCm: v[2])
      if h.isValid { return Self(dims: dims, space: .hall, hall: h, unit: unit) }
    }
    if let v = numbers(params["lift"], 5) {
      let l = Lift(
        doorWidthCm: v[0], doorHeightCm: v[1], cabinWidthCm: v[2], cabinDepthCm: v[3],
        cabinHeightCm: v[4])
      if l.isValid { return Self(dims: dims, space: .lift, lift: l, unit: unit) }
    }
    if let v = numbers(params["stairs"], 5), v[4] == 0 || v[4] == 1 {
      let stairs = Stairs(widthCm: v[0], headroomCm: v[1], riseCm: v[2], goingCm: v[3], turn: v[4] == 1)
      if stairs.isValid { return Self(dims: dims, space: .stairs, stairs: stairs, unit: unit) }
    }
    return Self(dims: dims, unit: unit)
  }
  /// Android accepts the extension atomically, and only for matching legacy fields.
  private static func exactFields(_ params: [String: String]) -> [String: String] {
    guard let payload = params["exact"] else { return [:] }
    let counts = ["o": 3, "legs": 1, "door": 2, "boot": 5, "bootDown": 1, "hall": 3, "lift": 5, "stairs": 5]
    var exact: [String: String] = [:]
    for group in payload.components(separatedBy: "~") {
      guard let colon = group.firstIndex(of: ":") else { return [:] }
      let key = String(group[..<colon]), value = String(group[group.index(after: colon)...])
      guard let count = counts[key], exact[key] == nil, let sizes = numbers(value, count) else { return [:] }
      if key == "stairs" {
        guard validLengths(Array(sizes.prefix(4))), Stairs.riseRangeCm.contains(sizes[2]),
          Stairs.goingRangeCm.contains(sizes[3]), sizes[4] == 0 || sizes[4] == 1 else { return [:] }
      } else if !validLengths(sizes) { return [:] }
      guard join(sizes) == params[key] else { return [:] }
      exact[key] = value
    }
    return exact
  }
  private static func numbers(_ text: String?, _ count: Int) -> [Float]? {
    guard let text else { return nil }
    let parts = text.split(separator: "x", omittingEmptySubsequences: false)
    guard parts.count == count else { return nil }
    var values: [Float] = []
    for part in parts {
      guard !part.isEmpty, part.utf16.count <= 16, part.allSatisfy({ $0.isNumber || $0 == "." }),
        let value = Float(String(part)), value.isFinite
      else { return nil }
      values.append(value)
    }
    return values
  }
  private static func join(_ cm: [Float]) -> String {
    cm.map {
      // Java Formatter rounds decimal ties away from zero.
      let rounded = (Double($0) * 1000).rounded() / 1000
      return String(format: "%.3f", locale: Locale(identifier: "en_US_POSIX"), rounded)
        .replacingOccurrences(of: #"\.?0+$"#, with: "", options: .regularExpression)
    }.joined(separator: "x")
  }
}
