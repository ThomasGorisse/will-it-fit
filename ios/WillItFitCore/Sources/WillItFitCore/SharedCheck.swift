import Foundation

extension Space { public var key: String { rawValue } }
extension SharedCheck {
  public static let host = "thomasgorisse.github.io"
  public static let path = "/willitfit/check/"
  public static let linkBase = "https://\(host)\(path)"
  public func query() -> String {
    var fields = ["o=" + Self.join([dims.widthCm, dims.depthCm, dims.heightCm])]
    if let id = dims.presetId { fields.append("p=" + id) }
    switch space {
    case .door:
      if let d = door { fields.append("door=" + Self.join([d.widthCm, d.heightCm])) }
    case .boot:
      if let b = boot {
        fields.append(
          "boot="
            + Self.join([b.openingWidthCm, b.openingHeightCm, b.lengthCm, b.widthCm, b.heightCm]))
        if let down = b.seatsDownLengthCm { fields.append("bootDown=" + Self.join([down])) }
      }
    case .hall:
      if let h = hall {
        fields.append("hall=" + Self.join([h.widthCm, h.turnWidthCm, h.ceilingCm]))
      }
    case .lift:
      if let l = lift {
        fields.append(
          "lift="
            + Self.join([
              l.doorWidthCm, l.doorHeightCm, l.cabinWidthCm, l.cabinDepthCm, l.cabinHeightCm,
            ]))
      }
    case nil:
      if let stairsPayload { fields.append("stairs=" + stairsPayload) }
    }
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
    guard let o = numbers(params["o"], 3) else { return nil }
    var dims = Dimensions(widthCm: o[0], depthCm: o[1], heightCm: o[2])
    guard dims.isValid else { return nil }
    let preset = Preset.byId(params["p"])
    let isPreset =
      preset.map { p in
        LengthUnit.allCases.contains { u in
          let d = p.dimensionsIn(u)
          return abs(d.widthCm - dims.widthCm) < 0.06 && abs(d.depthCm - dims.depthCm) < 0.06
            && abs(d.heightCm - dims.heightCm) < 0.06
        }
      } ?? false
    dims.presetId = isPreset ? preset?.id : dims.withMatchingPreset().presetId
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
      if b.isValid { return Self(dims: dims, space: .boot, boot: b, unit: unit) }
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
    var check = Self(dims: dims, unit: unit)
    // Android sends the flight width, headroom, step rise, step going and a landing-turn flag.
    if let stairs = params["stairs"], let v = numbers(stairs, 5),
      validLengths([v[0], v[1]]), (10...30).contains(v[2]), (15...40).contains(v[3]),
      v[4] == 0 || v[4] == 1 {
      check.stairsPayload = stairs
    }
    return check
  }
  private static func numbers(_ text: String?, _ count: Int) -> [Float]? {
    guard let text else { return nil }
    let parts = text.split(separator: "x", omittingEmptySubsequences: false)
    guard parts.count == count else { return nil }
    var values: [Float] = []
    for part in parts {
      guard !part.isEmpty, part.utf16.count <= 7, part.allSatisfy({ $0.isNumber || $0 == "." }),
        let value = Float(String(part)), value.isFinite
      else { return nil }
      values.append(value)
    }
    return values
  }
  private static func join(_ cm: [Float]) -> String {
    cm.map {
      let tenths = kotlinRoundToInt($0 * 10)
      return tenths % 10 == 0 ? String(tenths / 10) : "\(tenths / 10).\(tenths % 10)"
    }.joined(separator: "x")
  }
}
