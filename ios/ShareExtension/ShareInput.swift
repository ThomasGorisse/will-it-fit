import Foundation
import UniformTypeIdentifiers
import WillItFitCore

/// Read only what the host supplies. Different representations of one attachment may carry
/// complementary text and a seller/check URL. Neither the URL nor its metadata is fetched.
enum ShareInput {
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
        // Request the advertised identifier itself. A provider vending utf8-plain-text
        // need not vend its parent plain-text identifier.
        for type in [UTType.plainText, .url] where remaining > 0 {
          for id in provider.registeredTypeIdentifiers where accepts(id, as: type) {
            let value = try? await provider.loadItem(forTypeIdentifier: id, options: nil)
            var text = value.flatMap { string(from: $0, identifier: id, budget: remaining) }
            if text == nil, type == .plainText {
              text = await fileText(from: provider, identifier: id, budget: remaining)
            }
            guard let text, !text.isEmpty else { continue }
            if type == .url, !["https", "http"].contains(URL(string: text)?.scheme?.lowercased()) { continue }
            append(text)
            break
          }
        }
      }
    }
    return parts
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
      return String(decoding: data.prefix(4 * budget), as: UTF8.self)
    default: return nil
    }
  }
}
