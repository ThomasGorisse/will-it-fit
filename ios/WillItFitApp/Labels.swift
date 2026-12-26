import Foundation
import WillItFitCore
import WillItFitAppModel

// The core packages keep their English titles (tests read them); the app shows them through the
// string catalog, so French and later languages come from Localizable.xcstrings.
private func tr(_ english: String) -> String { NSLocalizedString(english, comment: "") }

/// A width and a height with the unit once, "80 × 204 cm", as for a doorway or a flight of stairs.
func formatWidthHeight(_ widthCm: Float, _ heightCm: Float, _ unit: LengthUnit) -> String {
  "\(formatNumber(widthCm, unit)) × \(formatLength(heightCm, unit))"
}

extension Preset { var label: String { tr(title) } }
extension Space { var label: String { tr(title) } }
extension MeasureField { var label: String { tr(title) } }

extension BootPreset {
  var provenance: String {
    switch self {
    case .f150: return String(localized: "Published Ford bed dimensions · opening estimated. Below bed rails, tailgate closed; check load restraint and weight limits.")
    case .van6m3: return String(localized: "Published Renault dimensions · opening height estimated. Check your own van.")
    default: return String(localized: "Measured by the Research Institute for Disabled Consumers (RiDC) · interior height estimated. Check your own car.")
    }
  }
}

extension BootMeasure {
  var label: String {
    switch self {
    case .openingWidth: return String(localized: "Opening width")
    case .openingHeight: return String(localized: "Opening height")
    case .length: return String(localized: "Inside length")
    case .width: return String(localized: "Inside width")
    case .height: return String(localized: "Inside height")
    case .seatsDownLength: return String(localized: "Length with seats down")
    }
  }
}

extension LiftField {
  var verificationLabel: String {
    let field = MeasureField(rawValue: rawValue)!
    return String(localized: "Elevator: measure \(field.label)")
  }
}

extension HallField {
  var label: String { MeasureField(rawValue: rawValue)!.label }
  var verificationLabel: String { "\(Space.hall.label) · \(label) ?" }
}

extension Pass {
  /// The side to give before this space has an answer.
  var verificationLabel: String? { missing?.verificationLabel ?? missingHall?.verificationLabel }
}
