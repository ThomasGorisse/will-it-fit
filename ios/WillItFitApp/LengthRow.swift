import SwiftUI
import WillItFitCore
import WillItFitAppModel

struct LengthRow: View {
  let field: MeasureField
  @Binding var check: CheckViewModel
  var showsEmptyError = true
  var prompt: Text? = nil
  #if SHARE_EXTENSION
  let focus: FocusState<MeasureField?>.Binding
  #endif
  var body: some View {
    VStack(alignment: .leading, spacing: 6) {
      HStack(alignment: .firstTextBaseline) {
        Text(field.label)
        Spacer()
        TextField(field.label, text: Binding(get: { check.inputs[field]?.text ?? "" },
          set: { check.edit(field, text: $0) }), prompt: prompt)
          .keyboardType(.decimalPad).multilineTextAlignment(.trailing).monospacedDigit()
          #if SHARE_EXTENSION
          .focused(focus, equals: field)
          #endif
          .frame(maxWidth: 150).accessibilityIdentifier(field.rawValue)
        Text(check.unit.symbol).foregroundStyle(Ink.muted).frame(width: 26, alignment: .trailing)
      }
      if check.inputs[field]?.cm == nil, showsEmptyError || check.inputs[field]?.text.isEmpty == false {
        Group {
          if let range = field.stepRangeText(in: check.unit) { Text(verbatim: range) }
          else if check.unit == .inch {
            let range = "\(formatFieldNumber(check.unit.toCm(0.5), .inch))–\(formatLength(check.unit.toCm(check.unit.fromCm(Dimensions.maxCm).rounded(.down)), .inch))"
            Text("Use a dimension between \(range).")
          } else { Text("Use a dimension equivalent to 1–1000 cm.") }
        }.font(.caption).foregroundStyle(Ink.verdict(.fails))
      }
      Divider()
    }
  }
}
