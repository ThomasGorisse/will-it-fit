import SwiftUI
import UIKit
import WillItFitCore
import WillItFitAppModel

/// The answer as a 9:16 card, as on Android: the 3D view (or the hallway plan), the verdict in its
/// colour, the object and its sizes, the space, and the app's name. Rendered at 1080 × 1920.
struct ShareCard: View {
  let picture: UIImage?
  let answer: FitAnswer
  let objectName: String
  let objectSizes: String
  let space: String
  let dark: Bool
  var body: some View {
    let bg = Ink.adaptiveResolved(0xF4F3EF, 0x111214, dark)
    let fg = Ink.adaptiveResolved(0x141517, 0xF2F1ED, dark)
    let muted = Ink.adaptiveResolved(0x55585F, 0x9FA3AB, dark)
    let verdict: Color = {
      switch answer.tone {
      case .fails: return Ink.adaptiveResolved(0xB91C1C, 0xF87171, dark)
      case .tight, .checkEntry: return Ink.adaptiveResolved(0xB45309, 0xFBBF24, dark)
      case .fits: return Ink.adaptiveResolved(0x059669, 0x34D399, dark)
      }
    }()
    VStack(alignment: .leading, spacing: 0) {
      Group {
        if let picture {
          Image(uiImage: picture).resizable().scaledToFill()
        } else { Rectangle().fill(Ink.adaptiveResolved(0xE9E6DE, 0x15171A, dark)) }
      }
      .frame(width: 1080, height: 1330).clipped()
      VStack(alignment: .leading, spacing: 22) {
        Text(space.uppercased()).font(.system(size: 30, weight: .semibold)).tracking(5).foregroundStyle(muted)
        HStack(alignment: .firstTextBaseline, spacing: 18) {
          Image(systemName: answer.tone.symbol)
            .font(.system(size: 64, weight: .medium)).foregroundStyle(verdict)
          Text(answer.headline).font(.system(size: 72, weight: .bold)).foregroundStyle(fg)
            .lineLimit(2).minimumScaleFactor(0.6)
        }
        Text(answer.detail).font(.system(size: 40, weight: .regular)).foregroundStyle(fg).lineLimit(3)
        Text("\(objectName) · \(objectSizes)").font(.system(size: 36, weight: .medium)).foregroundStyle(muted)
        Spacer(minLength: 0)
        HStack {
          Text("Will It Fit").font(.system(size: 40, weight: .bold)).foregroundStyle(fg)
          Spacer()
          Text("Know before you lift").font(.system(size: 32, weight: .medium)).foregroundStyle(Ink.adaptiveResolved(0xC64220, 0xE5714F, dark))
        }
      }
      .padding(.horizontal, 72).padding(.top, 52).padding(.bottom, 56)
      .frame(width: 1080, height: 590, alignment: .topLeading)
    }
    .frame(width: 1080, height: 1920).background(bg)
  }

  @MainActor static func render(_ card: ShareCard) -> UIImage? {
    let renderer = ImageRenderer(content: card)
    renderer.scale = 1
    return renderer.uiImage
  }
}

struct ShareImage: Identifiable { let id = UUID(); let image: UIImage }

struct ActivitySheet: UIViewControllerRepresentable {
  let items: [Any]
  func makeUIViewController(context: Context) -> UIActivityViewController {
    UIActivityViewController(activityItems: items, applicationActivities: nil)
  }
  func updateUIViewController(_ uiViewController: UIActivityViewController, context: Context) {}
}
