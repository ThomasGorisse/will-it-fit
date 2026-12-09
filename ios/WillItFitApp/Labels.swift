import Foundation
import WillItFitCore
import WillItFitAppModel

// The core packages keep their English titles (tests read them); the app shows them through the
// string catalog, so French and later languages come from Localizable.xcstrings.
private func tr(_ english: String) -> String { NSLocalizedString(english, comment: "") }

extension SellerItem { var listingTitle: String { name.isEmpty ? String(localized: "Your size") : name } }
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
