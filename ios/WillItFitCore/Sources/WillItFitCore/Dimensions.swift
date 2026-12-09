import Foundation

extension Dimensions {
  public static let minCm: Float = 1
  public static let maxCm: Float = 1000
  public var isValid: Bool { validLengths([widthCm, depthCm, heightCm]) }
  public func sortedCm() -> [Float] {
    [widthCm, depthCm, heightCm].sorted { kotlinCompare($0, $1) < 0 }
  }
  public func withWidth(_ cm: Float) -> Self {
    var d = self
    d.widthCm = cm
    d.source = .typed
    return d
  }
  public func withDepth(_ cm: Float) -> Self {
    var d = self
    d.depthCm = cm
    d.source = .typed
    return d
  }
  public func withHeight(_ cm: Float) -> Self {
    var d = self
    d.heightCm = cm
    d.source = .typed
    return d
  }
  public func side(_ side: Side) -> Float {
    switch side {
    case .width: return widthCm
    case .depth: return depthCm
    case .height: return heightCm
    }
  }
  public var shape: Shape { Preset.byId(presetId)?.shape ?? .box }
  public func withMatchingPreset() -> Self {
    guard presetId == nil else { return self }
    for p in Preset.allCases {
      for u in LengthUnit.allCases {
        let d = p.dimensionsIn(u)
        if abs(d.widthCm - widthCm) < 0.05 && abs(d.depthCm - depthCm) < 0.05
          && abs(d.heightCm - heightCm) < 0.05
        {
          return d
        }
      }
    }
    return self
  }
}

func validLengths(_ values: [Float]) -> Bool {
  values.allSatisfy { $0.isFinite && (Dimensions.minCm...Dimensions.maxCm).contains($0) }
}

/// Kotlin Float.roundToInt: ties toward positive infinity, saturating to Int32.
/// Kotlin throws for NaN; Swift exposes the same precondition rather than trapping in Int conversion.
func kotlinRoundToInt(_ value: Float) -> Int {
  precondition(!value.isNaN, "Cannot round NaN value")
  let rounded = floor(Double(value) + 0.5)
  return Int(min(Double(Int32.max), max(Double(Int32.min), rounded)))
}

public enum LengthUnit: String, Codable, CaseIterable, Sendable {
  case cm, inch
  public static let cmPerInch: Float = 2.54
  public var symbol: String { self == .cm ? "cm" : "in" }
  public func toCm(_ value: Float) -> Float { self == .cm ? value : value * Self.cmPerInch }
  public func fromCm(_ cm: Float) -> Float { self == .cm ? cm : cm / Self.cmPerInch }
  public static func defaultFor(_ locale: Locale) -> Self {
    ["US", "LR", "MM"].contains(locale.region?.identifier ?? "") ? .inch : .cm
  }
}

public func parseLength(_ text: String, _ unit: LengthUnit) -> Float? {
  var s = text.trimmingCharacters(in: .whitespacesAndNewlines).lowercased(
    with: Locale(identifier: "en_US_POSIX"))
  let writtenUnit: LengthUnit
  if let suffix = ["cm", "in", "\""].first(where: { s.hasSuffix($0) }) {
    writtenUnit = suffix == "cm" ? .cm : .inch
    s.removeLast(suffix.count)
  } else {
    writtenUnit = unit
  }
  s = s.replacingOccurrences(of: " ", with: "").replacingOccurrences(of: "\u{00a0}", with: "")
    .replacingOccurrences(of: ",", with: ".")
  guard !s.isEmpty, s.filter({ $0 == "." }).count <= 1,
    s.allSatisfy({ $0.isNumber || $0 == "." }), let value = Float(s), value > 0, value.isFinite
  else { return nil }
  return writtenUnit.toCm(value)
}
public func parseUsableLength(_ text: String, _ unit: LengthUnit) -> Float? {
  guard let value = parseLength(text, unit), validLengths([value]) else { return nil }
  return value
}
/// Whole units for display only. Input fields keep their own precision.
public func formatNumber(_ cm: Float, _ unit: LengthUnit) -> String {
  String(kotlinRoundToInt(unit.fromCm(cm)))
}
public func formatFieldNumber(_ cm: Float, _ unit: LengthUnit) -> String {
  if unit == .cm { return String(kotlinRoundToInt(cm)) }
  let tenths = kotlinRoundToInt(unit.fromCm(cm) * 10)
  return tenths % 10 == 0 ? String(tenths / 10) : "\(tenths / 10).\(abs(tenths % 10))"
}
public func formatLength(_ cm: Float, _ unit: LengthUnit) -> String {
  "\(formatNumber(cm, unit)) \(unit.symbol)"
}
/// A margin without its sign. A gap too small for a tenth reads "< 0.1 cm": 0.01 cm is not shown
/// ten times what it is, and "0" is only an exact touch. Spare room or too big is said by the
/// words or the sign around it.
public func formatMargin(_ cm: Float, _ unit: LengthUnit) -> String {
  let tenths = kotlinRoundToInt(abs(unit.fromCm(cm)) * 10)
  if tenths == 0 && cm != 0 { return "< 0.1 \(unit.symbol)" }
  return (1...9).contains(tenths)
    ? "0.\(tenths) \(unit.symbol)" : formatLength(abs(cm), unit)
}
/// A margin with its sign, "+12 cm" or "−0.4 cm", for a list where a mark already says whether it
/// goes through. A gap too small for a tenth has no sign: "✓ < 0.1 cm", never "+< 0.1 cm".
public func formatSignedMargin(_ cm: Float, _ unit: LengthUnit) -> String {
  formatSignedMargin(cm, unit, over: cm < 0)
}
public func formatSignedMargin(_ cm: Float, _ unit: LengthUnit, over: Bool) -> String {
  let margin = formatMargin(cm, unit)
  return margin.hasPrefix("<") ? margin : (over ? "−" : "+") + margin
}
public func formatDimensions(_ d: Dimensions, _ unit: LengthUnit) -> String {
  "\(formatNumber(d.widthCm, unit)) × \(formatNumber(d.depthCm, unit)) × \(formatNumber(d.heightCm, unit)) \(unit.symbol)"
}
extension Preset {
  public func dimensionsIn(_ unit: LengthUnit) -> Dimensions {
    guard unit == .inch else { return dimensions }
    var d = dimensions
    d.widthCm = toWholeInchCm(d.widthCm)
    d.depthCm = toWholeInchCm(d.depthCm)
    d.heightCm = toWholeInchCm(d.heightCm)
    return d
  }
}
public func toWholeInchCm(_ cm: Float) -> Float {
  Float(kotlinRoundToInt(cm / LengthUnit.cmPerInch)) * LengthUnit.cmPerInch
}

extension Dimensions {
  /// The same axis/unit conversion as Dimensions.kt, without importing a renderer.
  public func toSize() -> Size3D { Size3D(x: widthCm / 100, y: heightCm / 100, z: depthCm / 100) }
}
