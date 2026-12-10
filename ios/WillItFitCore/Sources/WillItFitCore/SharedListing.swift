import Foundation

/// Local content from the share sheet. A check carries the sender's space, a listing uses the buyer's home.
public enum SharedListing: Equatable, Sendable {
  case item(SellerItem)
  case check(SharedCheck)
  case manualEntry(name: String, sizes: TextSizes?)

  public static func read(_ parts: [String], unit: LengthUnit) -> Self {
    // Use the size reader's own line-safe budget for title extraction and URL scanning as well.
    let text = boundedSizeText(parts.joined(separator: "\n"))
    var seller: SellerItem?
    for word in text.split(whereSeparator: \.isWhitespace) {
      let token = word.trimmingCharacters(in: CharacterSet(charactersIn: "()<>[]\".,;"))
      guard token.hasPrefix("https://\(SharedCheck.host)/"), let url = URL(string: token) else { continue }
      if let check = SharedCheck.parse(url: url) { return .check(check) }
      if seller == nil { seller = SellerItem.parse(url: url) }
    }
    lazy var name = SellerItem.sanitiseName(listingName(text) ?? "")
    if var seller {
      if seller.name.isEmpty { seller.name = name }
      return .item(seller)
    }
    let sizes = sizesFromText(text, unit)
    guard let width = sizes?.widthCm, let depth = sizes?.depthCm, let height = sizes?.heightCm else {
      return .manualEntry(name: name, sizes: sizes)
    }
    let dimensions = Dimensions(widthCm: width, depthCm: depth, heightCm: height)
    return .item(SellerItem(dimensions: dimensions, name: name))
  }

  private static let sizeWords = #"(?i)\b(cm|mm|m|in|inch|inches|ft|x|w|d|h|l|p|b|t|a|width|depth|height|length|size|sizes|dimensions|largeur|profondeur|hauteur|longueur|taille|breite|tiefe|höhe|länge|maße|abmessungen|ancho|fondo|alto|largo|profundidad|altura|medidas|larghezza|profondità|altezza|lunghezza|misure|dimensioni|largura|profundidade|comprimento)\b"#

  static func listingName(_ text: String) -> String? {
    for line in text.split(whereSeparator: \.isNewline) {
      var title = line.trimmingCharacters(in: .whitespacesAndNewlines)
      guard !title.contains("://"), !title.hasPrefix("www."),
        title.replacingOccurrences(of: sizeWords, with: "", options: .regularExpression)
          .lazy.filter(\.isLetter).prefix(3).count == 3 else { continue }
      let separator = [" | ", " - "].compactMap { title.range(of: $0, options: .backwards) }
        .max { $0.lowerBound < $1.lowerBound }
      if let separator, title[..<separator.lowerBound].utf16.count >= 3 {
        let shop = title[separator.upperBound...]
        if (1...20).contains(shop.utf16.count), !shop.contains(",") {
          title = String(title[..<separator.lowerBound])
        }
      }
      while let last = title.last, last.isWhitespace || ",;:-|".contains(last) { title.removeLast() }
      return title.isEmpty ? nil : title
    }
    return nil
  }
}
