import Foundation
import UniformTypeIdentifiers
import WillItFitCore

/// Read only what the host supplies. Different representations of one attachment may carry
/// complementary text and a seller/check URL. Neither the URL nor its metadata is fetched.
enum ShareInput {
  static func listing(from items: [Any], unit: LengthUnit) async -> SharedListing {
    // Safari's page result takes precedence over its title/text/URL representations.
    // Keep the title outside the size parser: a model number must not beat a selection.
    for case let item as NSExtensionItem in items {
      for provider in item.attachments ?? [] where provider.hasItemConformingToTypeIdentifier(UTType.propertyList.identifier) {
        guard let value = try? await provider.loadItem(forTypeIdentifier: UTType.propertyList.identifier, options: nil),
          let envelope = value as? [String: Any],
          let page = envelope[NSExtensionJavaScriptPreprocessingResultsKey] as? [String: Any],
          ["title", "url", "selection", "text"].contains(where: { page[$0] is String }) else { continue }
        let selection = (page["selection"] as? String)?.trimmingCharacters(in: .whitespacesAndNewlines) ?? ""
        let text = selection.isEmpty ? (page["text"] as? String ?? "") : selection
        // The extra unit lets boundedSizeText detect a truncation and drop the final
        // incomplete line/run instead of turning a cut number into a smaller size.
        var parts = [String(decoding: text.utf16.prefix(maxSizeTextLength + 1), as: UTF16.self)]
        if let url = page["url"] as? String, isWebScheme(URL(string: url)?.scheme) { parts.append(url) }
        let parsed = SharedListing.read(parts, unit: unit)
        let name = SellerItem.sanitiseName(page["title"] as? String ?? "")
        guard !name.isEmpty else { return parsed }
        switch parsed {
        case .item(var item):
          item.name = name
          return .item(item)
        case .manualEntry(_, let sizes): return .manualEntry(name: name, sizes: sizes)
        case .check: return parsed
        }
      }
    }
    return SharedListing.read(await parts(from: items), unit: unit)
  }

  static func parts(from items: [Any]) async -> [String] {
    var parts: [String] = []
    var remaining = maxSizeTextLength + 1
    func append(_ value: String?) {
      guard let value, !value.isEmpty, remaining > 0 else { return }
      let part = String(decoding: value.utf16.prefix(remaining), as: UTF16.self)
      guard !parts.contains(part) else { return }
      parts.append(part)
      remaining -= part.utf16.count + 1
    }
    for case let item as NSExtensionItem in items {
      append(item.attributedTitle?.string)
      append(item.attributedContentText?.string)
      for provider in item.attachments ?? [] where remaining > 0 {
        for type in [UTType.plainText, .url] where remaining > 0 {
          if type == .url, provider.canLoadObject(ofClass: NSURL.self),
             let url = await webURLString(from: provider) {
            append(url)
            continue
          }
          // Request the advertised identifier itself. A provider vending utf8-plain-text
          // need not vend its parent plain-text identifier.
          for id in provider.registeredTypeIdentifiers where accepts(id, as: type) {
            let value = try? await provider.loadItem(forTypeIdentifier: id, options: nil)
            var text = value.flatMap { string(from: $0, identifier: id, budget: remaining) }
            if text == nil, type == .plainText {
              text = await fileText(from: provider, identifier: id, budget: remaining)
            }
            guard let text, !text.isEmpty else { continue }
            if type == .url, !isWebScheme(URL(string: text)?.scheme) { continue }
            append(text)
            break
          }
        }
      }
    }
    return parts
  }

  private static func webURLString(from provider: NSItemProvider) async -> String? {
    await withCheckedContinuation { continuation in
      provider.loadObject(ofClass: NSURL.self) { object, _ in
        // A plist-backed provider can vend an uninitialized NSURL. Its Core Foundation
        // scheme is nil, while reading absoluteString raises an Objective-C exception.
        guard let url = object as? NSURL, isWebScheme(CFURLCopyScheme(url as CFURL) as String?) else {
          continuation.resume(returning: nil)
          return
        }
        continuation.resume(returning: url.absoluteString)
      }
    }
  }

  private static func isWebScheme(_ scheme: String?) -> Bool {
    ["http", "https"].contains(scheme?.lowercased())
  }

  private static func accepts(_ id: String, as type: UTType) -> Bool {
    if type == .plainText, [UTType.text, .utf8PlainText, .utf16PlainText, .utf16ExternalPlainText]
        .contains(where: { $0.identifier == id }) { return true }
    return id == type.identifier || (id != UTType.fileURL.identifier && UTType(id)?.conforms(to: type) == true)
  }

  // Some hosts register a temporary file as their plain-text representation. Read only the
  // provider's coordinated copy, while its callback still owns it, up to the parser's budget.
  private static func fileText(from provider: NSItemProvider, identifier: String, budget: Int) async -> String? {
    await withCheckedContinuation { continuation in
      provider.loadFileRepresentation(forTypeIdentifier: identifier) { url, _ in
        guard let url, url.isFileURL, let handle = try? FileHandle(forReadingFrom: url) else {
          continuation.resume(returning: nil)
          return
        }
        defer { try? handle.close() }
        let data = try? handle.read(upToCount: 4 * budget)
        continuation.resume(returning: data.flatMap { string(from: $0 as NSData, identifier: identifier, budget: budget) })
      }
    }
  }

  private static func string(from value: NSSecureCoding, identifier: String, budget: Int) -> String? {
    switch value {
    case let string as String: return string
    case let url as URL where !url.isFileURL: return url.absoluteString
    case let text as NSAttributedString: return text.string
    case let data as Data:
      if identifier == UTType.utf16PlainText.identifier || identifier == UTType.utf16ExternalPlainText.identifier {
        let encoding: String.Encoding = identifier == UTType.utf16PlainText.identifier ? .utf16LittleEndian : .utf16
        return String(data: data.prefix(2 * budget), encoding: encoding)
      }
      let bytes = data.prefix(4 * budget)
      if accepts(identifier, as: .url) {
        if let url = URL(dataRepresentation: bytes, relativeTo: nil), isWebScheme(url.scheme) {
          return url.absoluteString
        }
        let decoder = PropertyListDecoder()
        if let url = try? decoder.decode(URL.self, from: bytes) { return url.absoluteString }
        if let text = try? decoder.decode(String.self, from: bytes) { return text }
      }
      return String(decoding: bytes, as: UTF8.self)
    default: return nil
    }
  }
}
