import SwiftUI
import WillItFitAppModel

// .ref-uiux.md §2.4. Small text and CTA fills use accent-fill for AA contrast.
enum Ink {
  static let background = adaptive(0xF4F3EF, 0x111214)
  static let foreground = adaptive(0x141517, 0xF2F1ED)
  static let muted = adaptive(0x55585F, 0x9FA3AB)
  // brand-wif of the hub (design/DESIGN.md), the app icon's colour: white on it 5.0:1, night ink 6.4:1.
  static let accent = adaptive(0xC64220, 0xE5714F)
  static let action = adaptive(0xC64220, 0xE5714F)
  static let onAction = adaptive(0xFFFFFF, 0x140900)
  static let stage = adaptive(0xE9E6DE, 0x15171A)
  static let surface = adaptive(0xEDEBE5, 0x1A1B1E)
  static func verdict(_ tone: VerdictTone) -> Color {
    switch tone {
    case .fits: return adaptive(0x059669, 0x34D399)
    case .tight, .checkEntry: return adaptive(0xB45309, 0xFBBF24)
    case .fails: return adaptive(0xB91C1C, 0xF87171)
    }
  }
  static func ui(_ hex: UInt32) -> UIColor {
    UIColor(red: Double((hex >> 16) & 255) / 255, green: Double((hex >> 8) & 255) / 255,
            blue: Double(hex & 255) / 255, alpha: 1)
  }
  static func adaptive(_ light: UInt32, _ dark: UInt32) -> Color {
    Color(uiColor: UIColor { $0.userInterfaceStyle == .dark ? ui(dark) : ui(light) })
  }
}
struct PrimaryAction: ButtonStyle {
  func makeBody(configuration: Configuration) -> some View {
    configuration.label.font(.headline).frame(maxWidth: .infinity).padding(.vertical, 17)
      .background(Ink.action, in: RoundedRectangle(cornerRadius: 12))
      .foregroundStyle(Ink.onAction).opacity(configuration.isPressed ? 0.75 : 1)
  }
}
struct Page<Content: View>: View {
  @ViewBuilder var content: Content
  var body: some View {
    ScrollView {
      VStack(alignment: .leading, spacing: 28) { content }
        .frame(maxWidth: 640, alignment: .leading).padding(24).frame(maxWidth: .infinity)
    }
    .background(Ink.background).foregroundStyle(Ink.foreground)
    .scrollDismissesKeyboard(.interactively)
    .toolbar {
      ToolbarItemGroup(placement: .keyboard) {
        Spacer()
        Button("Done") {
          UIApplication.shared.sendAction(#selector(UIResponder.resignFirstResponder), to: nil, from: nil, for: nil)
        }
      }
    }
  }
}
struct Eyebrow: View {
  let text: LocalizedStringKey
  var body: some View {
    Text(text).textCase(.uppercase).font(.caption.weight(.semibold)).tracking(2).foregroundStyle(Ink.muted)
  }
}
