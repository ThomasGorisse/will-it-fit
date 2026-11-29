import Foundation
import WillItFitCore
import WillItFitAppModel

// The core packages keep their English titles (tests read them); the app shows them through the
// string catalog, so French and later languages come from Localizable.xcstrings.
private func tr(_ english: String) -> String { NSLocalizedString(english, comment: "") }

extension Preset { var label: String { tr(title) } }
extension Space { var label: String { tr(title) } }
extension MeasureField { var label: String { tr(title) } }
