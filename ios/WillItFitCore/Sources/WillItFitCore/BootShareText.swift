import Foundation

extension BootShareText { public var caption: String { "\(title) · \(clearance) · \(signature)" } }

/// Accepts the source's single-string Java templates (%1$s / %s / %%).
/// Labels stay injected data: this core has no UI strings or Android resource dependency.
public func bootShareText(
  _ car: String, _ verdict: BootVerdict, _ unit: LengthUnit, _ labels: BootShareLabels,
  _ locale: Locale
) -> BootShareText {
  let template: String
  if !verdict.fits {
    template = labels.misses
  } else if verdict.rearSeatsDown && verdict.diagonal {
    template = labels.seatsDownDiagonal
  } else if verdict.rearSeatsDown {
    template = labels.seatsDown
  } else if verdict.diagonal {
    template = labels.diagonal
  } else {
    template = labels.fits
  }
  let formatter = NumberFormatter()
  formatter.locale = locale
  let margin = formatMargin(verdict.marginCm, unit).replacingOccurrences(
    of: ".", with: formatter.decimalSeparator ?? ".")
  return BootShareText(
    title: stringTemplate(template, car),
    clearance: stringTemplate(verdict.fits ? labels.spare : labels.over, margin),
    signature: labels.signature)
}
private func stringTemplate(_ template: String, _ value: String) -> String {
  let chars = Array(template)
  var result = ""
  var i = 0
  while i < chars.count {
    if chars[i] == "%" {
      if i + 3 < chars.count && String(chars[i...i + 3]) == "%1$s" {
        result += value
        i += 4
        continue
      }
      if i + 1 < chars.count && chars[i + 1] == "s" {
        result += value
        i += 2
        continue
      }
      if i + 1 < chars.count && chars[i + 1] == "%" {
        result += "%"
        i += 2
        continue
      }
    }
    result.append(chars[i])
    i += 1
  }
  return result
}
