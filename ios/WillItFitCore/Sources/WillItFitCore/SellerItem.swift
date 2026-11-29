import Foundation

/// Seller links use centimetres regardless of the viewer's display unit.
/// Mirrors willitfit/shared-item.js (retrieved 2026-11-29), including first duplicate wins.
public struct SellerItem: Equatable, Sendable {
  public var dimensions: Dimensions
  public var name: String

  public init(dimensions: Dimensions, name: String) {
    self.dimensions = dimensions
    self.name = Self.sanitiseName(name)
  }

  public static func parse(url: URL) -> Self? {
    guard let c = URLComponents(url: url, resolvingAgainstBaseURL: false),
      c.scheme?.lowercased() == "https", c.host?.lowercased() == SharedCheck.host,
      c.user == nil, c.password == nil, c.port == nil,
      c.path == "/willitfit/" || c.path == "/willitfit"
    else { return nil }
    return parse(query: c.percentEncodedQuery ?? "")
  }

  public static func parse(query: String) -> Self? {
    var params: [String: String] = [:]
    let query = query.hasPrefix("?") ? String(query.dropFirst()) : query
    for pair in query.split(separator: "&", omittingEmptySubsequences: true) {
      let parts = pair.split(separator: "=", maxSplits: 1, omittingEmptySubsequences: false)
      let key = formDecode(String(parts[0]))
      if params[key] == nil { params[key] = parts.count == 2 ? formDecode(String(parts[1])) : "" }
    }
    guard let text = params["o"], text.utf16.count <= 23 else { return nil }
    let parts = text.split(separator: "x", omittingEmptySubsequences: false)
    guard parts.count == 3 else { return nil }
    var values: [Float] = []
    for part in parts {
      let s = String(part)
      guard s.utf16.count <= 7,
        s.range(of: #"^(?:[0-9]+(?:\.[0-9]*)?|\.[0-9]+)$"#, options: .regularExpression) != nil,
        let n = Double(s), n.isFinite, n >= 1, n <= 1000 else { return nil }
      values.append(Float(n))
    }
    return Self(dimensions: Dimensions(widthCm: values[0], depthCm: values[1], heightCm: values[2]),
                name: params["name"] ?? "")
  }

  public static func sanitiseName(_ text: String) -> String {
    let clean = text.unicodeScalars.filter { scalar in
      let v = scalar.value
      return !(v <= 0x1f || (0x7f...0x9f).contains(v) || (0x200b...0x200f).contains(v)
        || (0x202a...0x202e).contains(v) || (0x2060...0x206f).contains(v) || v == 0xfeff)
    }
    let trimmed = String(String.UnicodeScalarView(clean)).trimmingCharacters(in: .whitespacesAndNewlines)
    return String(String.UnicodeScalarView(trimmed.unicodeScalars.prefix(60)))
      .trimmingCharacters(in: .whitespacesAndNewlines)
  }

  public var url: URL? {
    guard dimensions.isValid else { return nil }
    var c = URLComponents(string: "https://thomasgorisse.github.io/willitfit/")!
    let numbers = [dimensions.widthCm, dimensions.depthCm, dimensions.heightCm].map { n -> String in
      let rounded = (Double(n) * 10).rounded(.toNearestOrAwayFromZero) / 10
      return rounded == rounded.rounded() ? String(Int(rounded)) : String(rounded)
    }
    c.queryItems = [URLQueryItem(name: "o", value: numbers.joined(separator: "x"))]
    if !name.isEmpty { c.queryItems?.append(URLQueryItem(name: "name", value: name)) }
    // URLSearchParams treats + as space; encode literal plus signs in labels.
    c.percentEncodedQuery = c.percentEncodedQuery?.replacingOccurrences(of: "+", with: "%2B")
    return c.url
  }

  private static func formDecode(_ text: String) -> String {
    let input = Array(text.utf8)
    var output: [UInt8] = []
    var i = 0
    func hex(_ n: UInt8) -> UInt8? {
      switch n { case 48...57: return n - 48; case 65...70: return n - 55
      case 97...102: return n - 87; default: return nil }
    }
    while i < input.count {
      if input[i] == 37, i + 2 < input.count, let a = hex(input[i + 1]), let b = hex(input[i + 2]) {
        output.append(a * 16 + b); i += 3
      } else {
        output.append(input[i] == 43 ? 32 : input[i]); i += 1
      }
    }
    return String(decoding: output, as: UTF8.self)
  }
}
