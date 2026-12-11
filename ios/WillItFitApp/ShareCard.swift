import SwiftUI
import UIKit
import WillItFitCore
import WillItFitAppModel

/// The answer as a 9:16 card, as on Android: the 3D view (or the hallway plan, or the stairs' section and measures), the
/// verdict in its colour, the object and its sizes, the space, and the app's name. Rendered at 1080 × 1920.
struct ShareCard: View {
  let picture: UIImage?
  let answer: FitAnswer
  let objectName: String
  let objectSizes: String
  let space: String
  let dark: Bool
  let exampleTitle: String?
  var body: some View {
    let bg = Ink.adaptiveResolved(0xF4F3EF, 0x111214, dark)
    let fg = Ink.adaptiveResolved(0x141517, 0xF2F1ED, dark)
    let muted = Ink.adaptiveResolved(0x55585F, 0x9FA3AB, dark)
    let panel = Ink.adaptiveResolved(0xE9E6DE, 0x15171A, dark)
    let verdict = exampleTitle == nil ? Ink.verdict(answer.tone, dark: dark) : muted
    VStack(alignment: .leading, spacing: 0) {
      Group {
        if let picture {
          Image(uiImage: picture).resizable().scaledToFill()
        } else if let check = answer.stairsCheck, let stairs = check.stairs {
          // Stairs have no 3D view or plan: a flight in section, then the four measures the verdict used.
          stairsPanel(stairs, check.unit, fg: fg, muted: muted).background(panel)
        } else { Rectangle().fill(panel) }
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

  private func stairsPanel(_ stairs: Stairs, _ unit: LengthUnit, fg: Color, muted: Color) -> some View {
    let tile = Ink.adaptiveResolved(0xF4F3EF, 0x1C1F24, dark)
    // Tenths, unlike formatLength: a 17.5 cm step must not read 18 cm on the card.
    func length(_ cm: Float) -> String {
      let tenths = Int((unit.fromCm(cm) * 10).rounded())
      let number = tenths % 10 == 0 ? String(tenths / 10) : "\(tenths / 10).\(tenths % 10)"
      return "\(number) \(unit.symbol)"
    }
    func measure(_ field: MeasureField, _ cm: Float) -> some View {
      VStack(alignment: .leading, spacing: 10) {
        Text(field.label).font(.system(size: 36, weight: .medium)).foregroundStyle(muted)
          .lineLimit(1).minimumScaleFactor(0.7)
        Text(length(cm)).font(.system(size: 76, weight: .bold)).monospacedDigit().foregroundStyle(fg)
          .lineLimit(1).minimumScaleFactor(0.6)
      }
      .padding(.horizontal, 40).frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .leading)
      .background(tile, in: RoundedRectangle(cornerRadius: 24))
    }
    return VStack(spacing: 28) {
      StairsSection(ink: fg, muted: muted).frame(height: 520).padding(.bottom, 12)
      Grid(horizontalSpacing: 28, verticalSpacing: 28) {
        GridRow { measure(.stairsWidth, stairs.widthCm); measure(.stairsHeadroom, stairs.headroomCm) }
        GridRow { measure(.stairsRise, stairs.riseCm); measure(.stairsGoing, stairs.goingCm) }
      }
      .frame(height: 508)
      if stairs.turn {
        Label("Turns on a landing", systemImage: "arrow.turn.up.right")
          .font(.system(size: 34, weight: .semibold)).foregroundStyle(fg)
          .frame(maxWidth: .infinity).padding(.vertical, 22)
          .background(tile, in: Capsule())
      }
    }
    .padding(.horizontal, 72).frame(maxWidth: .infinity, maxHeight: .infinity)
  }

  @MainActor static func render(_ card: ShareCard) -> UIImage? {
    let renderer = ImageRenderer(content: card)
    renderer.scale = 1
    return renderer.uiImage
  }
}

/// A straight flight in section, as on an architect's drawing: four steps, the ceiling parallel above,
/// the headroom as a vertical arrow, and one rise and one going marked. Schematic, not to the measures' scale.
private struct StairsSection: View {
  let ink: Color
  let muted: Color
  var body: some View {
    Canvas { context, size in
      let going: CGFloat = 140, rise: CGFloat = 85, lead: CGFloat = 110, landing: CGFloat = 150, headroom: CGFloat = 170
      let steps = 4
      let width = lead + CGFloat(steps) * going + landing
      // The ceiling runs half a going past the first and last noses, so it peaks above the top step.
      let height = rise * (CGFloat(steps) + 0.5) + headroom
      let s = min((size.width - 40) / width, (size.height - 40) / height)
      let left = (size.width - width * s) / 2, base = (size.height + height * s) / 2
      func pt(_ x: CGFloat, _ y: CGFloat) -> CGPoint { CGPoint(x: left + x * s, y: base - y * s) }
      // Height of the line through the step noses; the ceiling follows it `headroom` above.
      func pitch(_ x: CGFloat) -> CGFloat { rise + (x - lead) * rise / going }
      let solid = StrokeStyle(lineWidth: 4, lineCap: .round, lineJoin: .round)
      // Floor, four steps, landing.
      var flight = Path()
      flight.move(to: pt(0, 0))
      for i in 0..<steps {
        let x = lead + CGFloat(i) * going, y = CGFloat(i) * rise
        flight.addLine(to: pt(x, y)); flight.addLine(to: pt(x, y + rise))
      }
      flight.addLine(to: pt(width, CGFloat(steps) * rise))
      context.stroke(flight, with: .color(ink.opacity(0.75)), style: solid)
      let from = lead - going / 2, to = lead + (CGFloat(steps) - 0.5) * going
      var ceiling = Path()
      ceiling.move(to: pt(from, pitch(from) + headroom)); ceiling.addLine(to: pt(to, pitch(to) + headroom))
      context.stroke(ceiling, with: .color(ink.opacity(0.75)), style: solid)
      // Headroom: from the third step's nose straight up to the ceiling, an arrowhead at each end.
      let nose = lead + 2 * going
      let bottom = pt(nose, pitch(nose)), top = pt(nose, pitch(nose) + headroom)
      let head: CGFloat = 22, gap: CGFloat = 8
      var shaft = Path()
      shaft.move(to: CGPoint(x: bottom.x, y: bottom.y - gap - head)); shaft.addLine(to: CGPoint(x: top.x, y: top.y + gap + head))
      context.stroke(shaft, with: .color(ink), style: StrokeStyle(lineWidth: 3, lineCap: .round))
      var heads = Path()
      for (tip, dir) in [(CGPoint(x: top.x, y: top.y + gap), CGFloat(1)), (CGPoint(x: bottom.x, y: bottom.y - gap), CGFloat(-1))] {
        heads.move(to: tip)
        heads.addLine(to: CGPoint(x: tip.x - head / 2, y: tip.y + dir * head))
        heads.addLine(to: CGPoint(x: tip.x + head / 2, y: tip.y + dir * head))
        heads.closeSubpath()
      }
      context.fill(heads, with: .color(ink))
      // Rise beside the first riser, going above the first tread, as dimension lines: an extension line off the
      // first nose, and slashed ends where they meet the floor and the next riser.
      let riseX = lead - 40, goingY = rise + 40
      var marks = Path()
      marks.move(to: pt(lead - 10, rise)); marks.addLine(to: pt(riseX - 14, rise))
      marks.move(to: pt(lead, rise + 10)); marks.addLine(to: pt(lead, goingY + 14))
      marks.move(to: pt(riseX, 0)); marks.addLine(to: pt(riseX, rise))
      marks.move(to: pt(lead, goingY)); marks.addLine(to: pt(lead + going, goingY))
      for end in [pt(riseX, 0), pt(riseX, rise), pt(lead, goingY), pt(lead + going, goingY)] {
        marks.move(to: CGPoint(x: end.x - 8, y: end.y + 8)); marks.addLine(to: CGPoint(x: end.x + 8, y: end.y - 8))
      }
      context.stroke(marks, with: .color(muted), style: StrokeStyle(lineWidth: 2.5, lineCap: .round))
    }
    .accessibilityHidden(true)
  }
}

struct ShareImage: Identifiable {
  let id = UUID()
  let image: UIImage
  var activityItems: [Any] { [image] + (url.map { [$0 as Any] } ?? []) }

  static func card(image: UIImage, answer: FitAnswer, unit: LengthUnit, isExample: Bool = false, bootPreset: BootPreset? = nil, catalogueCarID: String? = nil) -> Self {
    let check: SharedCheck
    switch answer.stage {
    case let .door(object, door, _, _): check = SharedCheck(dims: object, space: .door, door: door, unit: unit)
    case let .lift(object, lift, _, _): check = SharedCheck(dims: object, space: .lift, lift: lift, unit: unit)
    case let .boot(object, boot, _): check = SharedCheck(dims: object, space: .boot, boot: boot, unit: unit, bootPreset: bootPreset, catalogueCarID: catalogueCarID)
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
