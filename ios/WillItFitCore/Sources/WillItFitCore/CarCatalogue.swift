import Foundation

/// Offline measurements. Loading is deferred until the first catalogue lookup.
public enum CarCatalogue {
  public static let cars: [CatalogueCar] = {
    let url = Bundle.main.url(forResource: "cars", withExtension: "json")
      ?? Bundle.module.url(forResource: "cars", withExtension: "json")
    guard let url, let data = try? Data(contentsOf: url),
      let catalogue = try? JSONDecoder().decode(Payload.self, from: data) else {
      assertionFailure("Missing or invalid bundled car catalogue")
      return []
    }
    return catalogue.cars
  }()
  private struct Payload: Decodable { let cars: [CatalogueCar] }
  public static func car(_ id: String?) -> CatalogueCar? {
    guard let id else { return nil }
    return cars.first { $0.id == id }
  }
  /// Normalised words of every car, built once: search runs on every keystroke over more than 1,000 cars.
  private struct SearchKey {
    let car: CatalogueCar
    let words: [Substring]
    let compact: String
    let years: [Int]
  }
  private static let searchKeys: [SearchKey] = cars.map { car in
    let text = normalize(car.make + " " + car.model)
    return SearchKey(car: car, words: text.split(separator: " "), compact: text.replacingOccurrences(of: " ", with: ""),
      years: car.years.split(whereSeparator: { !$0.isNumber }).compactMap { Int($0) })
  }
  public static func search(_ query: String) -> [CatalogueCar] {
    let aliases = ["vw": "volkswagen", "chevy": "chevrolet", "merc": "mercedes", "beemer": "bmw", "bimmer": "bmw"]
    // Keep compact queries like CR-V equivalent to CRV, but count all make and model words in ties.
    let text = normalize(query.replacingOccurrences(of: "-", with: ""))
    let tokens = text.split(separator: " ").map { raw -> (String, ClosedRange<Int>?) in
      let token = aliases[String(raw)] ?? String(raw)
      guard token.count <= 4, let n = Int(token) else { return (token, nil) }
      let scale = [1000, 100, 10, 1][token.count - 1]
      return (token, (n * scale)...((n + 1) * scale - 1))
    }
    guard !tokens.isEmpty else { return cars }
    func matches(allowTypo: Bool) -> [(SearchKey, Int)] {
      searchKeys.compactMap { key in
        var score = 0
        var usedYear = false
        var usedTypo = false
        for (token, range) in tokens {
          if key.words.contains(Substring(token)) {
            score += range != nil && token.count == 4 ? 32 : 10
          } else if key.words.contains(where: { $0.hasPrefix(token) }) {
            score += 6
          } else if key.compact.contains(token) {
            score += 3
          } else if !usedYear, let range, let first = key.years.first, let last = key.years.last,
            range.lowerBound <= last, range.upperBound >= first {
            usedYear = true
            score += token.count == 4 ? 8 : 4
          } else if allowTypo, !usedTypo, token.count >= 4, token.allSatisfy(\.isLetter),
            key.words.contains(where: { oneEditAway(token, $0) }) {
            usedTypo = true
            score += 1
          } else { return nil }
        }
        return (key, score)
      }
    }
    let strict = matches(allowTypo: false)
    return (strict.isEmpty ? matches(allowTypo: true) : strict).sorted {
      // Match Android: fewer extra words first, then the displayed title including years.
      if $0.1 != $1.1 { return $0.1 > $1.1 }
      let words = ($0.0.words.count, $1.0.words.count)
      return words.0 == words.1 ? $0.0.car.title < $1.0.car.title : words.0 < words.1
    }.map(\.0.car)
  }
  private static func oneEditAway(_ token: String, _ word: Substring) -> Bool {
    guard abs(token.count - word.count) <= 1 else { return false }
    let prefix = zip(token, word).prefix { $0 == $1 }.count
    let a = token.dropFirst(prefix), b = word.dropFirst(prefix)
    if a.count != b.count { return a.dropFirst(a.count > b.count ? 1 : 0) == b.dropFirst(b.count > a.count ? 1 : 0) }
    return a.dropFirst() == b.dropFirst() ||
      (a.prefix(2).elementsEqual(b.prefix(2).reversed()) && a.dropFirst(2) == b.dropFirst(2))
  }

  private static func normalize(_ value: String) -> String {
    value.folding(options: [.diacriticInsensitive, .caseInsensitive], locale: Locale(identifier: "en_US_POSIX"))
      .components(separatedBy: CharacterSet.alphanumerics.inverted).filter { !$0.isEmpty }.joined(separator: " ")
  }
}

public struct CatalogueCar: Decodable, Equatable, Identifiable, Sendable {
  public struct Figure: Decodable, Equatable, Sendable {
    public let cm: Float
    public let estimated: Bool
    public let source: String
    public let url: String
  }
  public let id: String
  public let make: String
  public let model: String
  public let years: String
  public let dims: [String: Figure]
  public var title: String { "\(make) \(model) · \(years)" }
  private func figure(_ measure: BootMeasure) -> Figure? {
    let key: String
    switch measure {
    case .openingWidth: key = "openingWidth"
    case .openingHeight: key = "openingHeight"
    case .length: key = "floorLengthSeatsUp"
    case .width: key = "floorWidth"
    case .height: key = "height"
    case .seatsDownLength: key = "floorLengthSeatsDown"
    }
    return dims[key]
  }
  public var estimated: Set<BootMeasure> {
    Set(BootMeasure.allCases.filter { figure($0)?.estimated ?? true })
  }
  public var boot: Boot {
    let fallback = BootPreset.compact.boot
    func n(_ measure: BootMeasure, _ typical: Float) -> Float { figure(measure)?.cm ?? typical }
    return Boot(openingWidthCm: n(.openingWidth, fallback.openingWidthCm),
      openingHeightCm: n(.openingHeight, fallback.openingHeightCm), lengthCm: n(.length, fallback.lengthCm),
      widthCm: n(.width, fallback.widthCm), heightCm: n(.height, fallback.heightCm),
      seatsDownLengthCm: figure(.seatsDownLength)?.cm ?? fallback.seatsDownLengthCm)
  }
  public var sources: [Figure] {
    var seen = Set<String>()
    return BootMeasure.allCases.compactMap { figure($0) }.filter { seen.insert($0.url).inserted }
  }
}
