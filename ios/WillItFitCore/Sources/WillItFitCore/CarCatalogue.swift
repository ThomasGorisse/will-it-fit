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
  public static func search(_ query: String) -> [CatalogueCar] {
    let tokens = normalize(query).split(separator: " ").map(String.init)
    guard !tokens.isEmpty else { return cars }
    return cars.compactMap { car -> (CatalogueCar, Int)? in
      let text = normalize(car.make + " " + car.model + " " + car.id)
      let compact = text.replacingOccurrences(of: " ", with: "")
      let years = car.years.split(whereSeparator: { !$0.isNumber }).compactMap { Int($0) }
      var score = 0
      for token in tokens {
        if token.count == 4, let year = Int(token), year >= 1900,
          !normalize(car.model).split(separator: " ").contains(Substring(token)) {
          guard let first = years.first, let last = years.last, (first...last).contains(year) else { return nil }
          score += 10
        } else {
          let alias = ["vw": "volkswagen", "chevy": "chevrolet", "merc": "mercedes", "beemer": "bmw"][token] ?? token
          guard compact.contains(alias) else { return nil }
          score += text.split(separator: " ").contains(Substring(alias)) ? 5 : 1
        }
      }
      return (car, score)
    }.sorted {
      // Equal matches: the model with the fewest extra words first ("golf" → Golf before Golf Estate).
      if $0.1 != $1.1 { return $0.1 > $1.1 }
      let words = (normalize($0.0.model).split(separator: " ").count, normalize($1.0.model).split(separator: " ").count)
      return words.0 == words.1 ? $0.0.id < $1.0.id : words.0 < words.1
    }.map(\.0)
  }
  private static func normalize(_ value: String) -> String {
    value.replacingOccurrences(of: "-", with: "").folding(options: [.diacriticInsensitive, .caseInsensitive], locale: Locale(identifier: "en_US_POSIX"))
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
