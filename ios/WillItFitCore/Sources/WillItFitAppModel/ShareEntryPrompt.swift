import Foundation
import WillItFitCore

private func listingHeadingTitle(_ name: String) -> String {
  name.isEmpty ? String(localized: "Your size") : name
}

extension SellerItem {
  public var listingTitle: String { listingHeadingTitle(name) }
}

public struct ShareEntryPrompt {
  public enum Content: Equatable {
    case noSizesFound
    case needsValidSizes
    case verdict(Dimensions)
  }

  public let headingTitle: String
  public let content: Content

  public init(name: String, sizes: TextSizes?, dimensions: Dimensions?) {
    headingTitle = listingHeadingTitle(name)
    if let dimensions {
      content = .verdict(dimensions)
    } else {
      content = sizes == nil ? .noSizesFound : .needsValidSizes
    }
  }
}
