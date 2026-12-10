import SwiftUI
import UIKit
import WillItFitCore
import WillItFitAppModel

/// The answer as a 9:16 card, as on Android: the 3D view (or the hallway plan, or the stairs' measures), the verdict in its
/// colour, the object and its sizes, the space, and the app's name. Rendered at 1080 × 1920.
struct ShareCard: View {
  let picture: UIImage?
  let answer: FitAnswer
  let objectName: String
  let objectSizes: String
  let space: String
  let dark: Bool
  let exampleTitle: String?
  /// Measured sizes shown in place of the picture when a space has no view to render (stairs).
  var measures: [(label: String, value: String)] = []
  var body: some View {
    let bg = Ink.adaptiveResolved(0xF4F3EF, 0x111214, dark)
    let fg = Ink.adaptiveResolved(0x141517, 0xF2F1ED, dark)
    let muted = Ink.adaptiveResolved(0x55585F, 0x9FA3AB, dark)
    let verdict = exampleTitle == nil ? Ink.verdict(answer.tone, dark: dark) : muted
    VStack(alignment: .leading, spacing: 0) {
      Group {
        if let picture {
          Image(uiImage: picture).resizable().scaledToFill()
        } else if !measures.isEmpty {
          VStack(alignment: .leading, spacing: 44) {
            ForEach(Array(measures.enumerated()), id: \.offset) { _, measure in
              VStack(alignment: .leading, spacing: 8) {
                Text(measure.label).font(.system(size: 40, weight: .medium)).foregroundStyle(muted)
                if !measure.value.isEmpty {
                  Text(measure.value).font(.system(size: 88, weight: .bold)).monospacedDigit().foregroundStyle(fg)
                }
              }
            }
          }
          .padding(.horizontal, 72).frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .leading)
          .background(Ink.adaptiveResolved(0xE9E6DE, 0x15171A, dark))
        } else { Rectangle().fill(Ink.adaptiveResolved(0xE9E6DE, 0x15171A, dark)) }
      }
      .frame(width: 1080, height: 1330).clipped()
      VStack(alignment: .leading, spacing: 22) {
        Text((exampleTitle ?? space).uppercased()).font(.system(size: 30, weight: .semibold)).tracking(5).foregroundStyle(muted)
        HStack(alignment: .firstTextBaseline, spacing: 18) {
          Image(systemName: exampleTitle == nil ? answer.tone.symbol : "ruler")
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
          Text("Know before you lift").font(.system(size: 32, weight: .medium)).foregroundStyle(muted)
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

struct ShareImage: Identifiable {
  let id = UUID()
  let image: UIImage
  var activityItems: [Any] { [image] + (url.map { [$0 as Any] } ?? []) }

  static func card(image: UIImage, answer: FitAnswer, unit: LengthUnit, isExample: Bool = false, bootPreset: BootPreset? = nil) -> Self {
    let check: SharedCheck
    switch answer.stage {
    case let .door(object, door, _, _): check = SharedCheck(dims: object, space: .door, door: door, unit: unit)
    case let .lift(object, lift, _, _): check = SharedCheck(dims: object, space: .lift, lift: lift, unit: unit)
    case let .boot(object, boot, _): check = SharedCheck(dims: object, space: .boot, boot: boot, unit: unit, bootPreset: bootPreset)
    case nil:
      if let stairs = answer.stairsCheck { check = stairs }
      else if let (object, hall, _) = answer.hall { check = SharedCheck(dims: object, space: .hall, hall: hall, unit: unit) }
      else { return Self(image: image) }
    }
    let attachment = isExample ? SharedCheck(dims: check.dims, unit: unit) : check
    return Self(image: image, url: URL(string: attachment.link()))
  }
  var url: URL? = nil
}

struct ActivitySheet: UIViewControllerRepresentable {
  let items: [Any]
  func makeUIViewController(context: Context) -> UIActivityViewController {
    UIActivityViewController(activityItems: items, applicationActivities: nil)
  }
  func updateUIViewController(_ uiViewController: UIActivityViewController, context: Context) {}
}
