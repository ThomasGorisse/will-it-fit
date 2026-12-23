import SwiftUI
import WillItFitAppModel

// Brand belongs only to the single primary action. All inherited control tint is neutral.
enum Ink {
  static let background = adaptive(0xF4F3EF, 0x111214)
  static let foreground = adaptive(0x141517, 0xF2F1ED)
  static let muted = adaptive(0x55585F, 0x9FA3AB)
  // brand-wif of the hub (design/DESIGN.md), the app icon's colour: white on it 5.0:1, night ink 6.4:1.
  static let action = adaptive(0xC64220, 0xE5714F)
  static let onAction = adaptive(0xFFFFFF, 0x140900)
  static let surface = adaptive(0xEDEBE5, 0x1A1B1E)
  // The same semantic signal on screen and in the explicitly resolved share image.
  static func verdict(_ tone: VerdictTone, dark: Bool? = nil) -> Color {
    let pair: (UInt32, UInt32)
    switch tone {
    case .fits: pair = (0x059669, 0x34D399)
    case .tight, .checkEntry: pair = (0xB45309, 0xFBBF24)
    case .fails: pair = (0xB91C1C, 0xF87171)
    }
    if let dark { return adaptiveResolved(pair.0, pair.1, dark) }
    return adaptive(pair.0, pair.1)
  }
  // AR tape is a measuring control, not the furniture's material. Reuse neutral text ink.
  static let measurementMarker = UIColor { traits in
    ui(traits.userInterfaceStyle == .dark ? 0xF2F1ED : 0x141517)
  }
  static func ui(_ hex: UInt32) -> UIColor {
    UIColor(red: Double((hex >> 16) & 255) / 255, green: Double((hex >> 8) & 255) / 255,
            blue: Double(hex & 255) / 255, alpha: 1)
  }
  static func adaptive(_ light: UInt32, _ dark: UInt32) -> Color {
    Color(uiColor: UIColor { $0.userInterfaceStyle == .dark ? ui(dark) : ui(light) })
  }
}
/// A text action that stands alone (not inside a sentence): neutral ink, never the brand, and a glyph that says it
/// can be tapped. `external` opens a page outside the app (arrow up-right); otherwise it moves inside the app (chevron).
struct TextAction: View {
  let title: LocalizedStringKey
  var external = false
  var body: some View {
    HStack(spacing: 4) {
      Text(title).multilineTextAlignment(.leading)
      Image(systemName: external ? "arrow.up.right" : "chevron.right")
        .font(.caption.weight(.semibold))
        .accessibilityHidden(true)
    }
    .foregroundStyle(Ink.foreground)
  }
}

struct PrimaryAction: ButtonStyle {
  func makeBody(configuration: Configuration) -> some View {
    configuration.label.font(.headline).frame(maxWidth: .infinity).padding(.vertical, 17)
      .background(Ink.action, in: RoundedRectangle(cornerRadius: 12))
      .foregroundStyle(Ink.onAction).opacity(configuration.isPressed ? 0.75 : 1)
  }
}
/// One neutral secondary style, also over the scene/camera: opaque ink/surface, no outline.
/// Minimum height and wrapping let French and Dynamic Type labels grow vertically.
struct SecondaryAction: ButtonStyle {
  var fullWidth = true
  @Environment(\.isEnabled) private var enabled
  func makeBody(configuration: Configuration) -> some View {
    configuration.label.font(.headline).multilineTextAlignment(.center)
      .fixedSize(horizontal: false, vertical: true)
      .padding(.horizontal, 18).padding(.vertical, 12)
      .frame(maxWidth: fullWidth ? .infinity : nil, minHeight: 44)
      .background(Ink.surface, in: Capsule())
      .foregroundStyle(Ink.foreground)
      .opacity(!enabled ? 0.45 : configuration.isPressed ? 0.75 : 1)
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
    #if !SHARE_EXTENSION
    .keyboardDoneButton()
    #endif
  }
}
#if !SHARE_EXTENSION
extension View {
  /// A Done key above the keyboard: the decimal pad has no return key to dismiss it.
  func keyboardDoneButton() -> some View {
    toolbar {
      ToolbarItemGroup(placement: .keyboard) {
        Spacer()
        Button("Done") {
          UIApplication.shared.sendAction(#selector(UIResponder.resignFirstResponder), to: nil, from: nil, for: nil)
        }
      }
    }
  }
}
#endif
struct Eyebrow: View {
  let text: LocalizedStringKey
  var body: some View {
    Text(text).textCase(.uppercase).font(.caption.weight(.semibold)).tracking(2).foregroundStyle(Ink.muted)
  }
}

extension Ink {
  static func adaptiveResolved(_ light: UInt32, _ dark: UInt32, _ isDark: Bool) -> Color {
    Color(uiColor: ui(isDark ? dark : light))
  }
}
