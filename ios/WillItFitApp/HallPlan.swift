import SwiftUI
import WillItFitCore
import WillItFitAppModel

/// The hallway seen from above, as on Android: an L-shaped corridor, the object's footprint
/// turned at the angle the core found, the path it takes and both widths.
struct HallPlan: View {
  let object: Dimensions
  let hall: Hall
  let verdict: HallVerdict
  let unit: LengthUnit
  @Environment(\.colorScheme) private var scheme
  var body: some View {
    Canvas { context, size in
      let dark = scheme == .dark
      let wallFill = Ink.adaptiveResolved(0xF4F3EF, 0x1F2023, dark)
      let floorFill = Ink.adaptiveResolved(0xD6D2C9, 0x2E3035, dark)
      let line = Ink.adaptiveResolved(0x8A8D94, 0x5D6068, dark)
      let ink = Ink.adaptiveResolved(0x141517, 0xF2F1ED, dark)
      let objectFill = verdict.fits ? Ink.adaptiveResolved(0x55585F, 0x8E929A, dark) : Ink.adaptiveResolved(0xB91C1C, 0xF87171, dark)
      context.fill(Path(CGRect(origin: .zero, size: size)), with: .color(wallFill))
      let a = CGFloat(hall.widthCm), b = CGFloat(hall.turnWidthCm)
      let across = CGFloat(object.side(verdict.carry.across)), along = CGFloat(object.side(verdict.carry.along))
      // Legs long enough to show the object before and after the corner.
      let leg = max(a, b) + along * 0.9
      let margin: CGFloat = 20
      let scale = min((size.width - 2 * margin) / leg, (size.height - 2 * margin) / leg)
      let origin = CGPoint(x: margin, y: margin)
      func pt(_ x: CGFloat, _ y: CGFloat) -> CGPoint { CGPoint(x: origin.x + x * scale, y: origin.y + y * scale) }
      // Corridor: vertical leg (width a) from the bottom, turning right into the horizontal leg (width b).
      var corridor = Path()
      corridor.move(to: pt(0, 0)); corridor.addLine(to: pt(leg, 0)); corridor.addLine(to: pt(leg, b))
      corridor.addLine(to: pt(a, b)); corridor.addLine(to: pt(a, leg)); corridor.addLine(to: pt(0, leg))
      corridor.closeSubpath()
      context.fill(corridor, with: .color(floorFill))
      // Floorboards along each leg.
      var boards = Path()
      var y: CGFloat = 0
      while y < b { boards.move(to: pt(a, y)); boards.addLine(to: pt(leg, y)); y += 14 }
      var x: CGFloat = 0
      while x < a { boards.move(to: pt(x, b)); boards.addLine(to: pt(x, leg)); x += 14 }
      context.stroke(boards, with: .color(line.opacity(0.35)), lineWidth: 0.6)
      context.stroke(corridor, with: .color(line), lineWidth: 3)
      // The path around the corner.
      var route = Path()
      route.move(to: pt(a / 2, leg))
      route.addLine(to: pt(a / 2, b / 2 + a / 2))
      route.addQuadCurve(to: pt(a / 2 + b / 2, b / 2), control: pt(a / 2, b / 2))
      route.addLine(to: pt(leg - 12, b / 2))
      context.stroke(route, with: .color(ink.opacity(0.45)), style: StrokeStyle(lineWidth: 2, dash: [7, 6]))
      // The object at the turn, at the core's angle.
      // Turned by the core's angle from the first leg toward the second, its inner long edge
      // against the inner corner: what is left toward the outer walls is the margin.
      let theta = Angle.degrees(Double(verdict.angleDeg))
      let t = CGFloat(theta.radians)
      let inward = CGPoint(x: cos(t), y: sin(t))
      let center = pt(a - inward.x * (across / 2 + 1), b - inward.y * (across / 2 + 1))
      var footprint = Path(CGRect(x: -across * scale / 2, y: -along * scale / 2, width: across * scale, height: along * scale))
      footprint = footprint.applying(CGAffineTransform(rotationAngle: CGFloat(theta.radians)))
        .applying(CGAffineTransform(translationX: center.x, y: center.y))
      context.fill(footprint, with: .color(objectFill.opacity(0.92)))
      context.stroke(footprint, with: .color(wallFill), lineWidth: 1.5)
      // Widths, dashed across each leg.
      let dash = StrokeStyle(lineWidth: 1.4, dash: [6, 5])
      var w1 = Path(); w1.move(to: pt(0, leg - 8)); w1.addLine(to: pt(a, leg - 8))
      var w2 = Path(); w2.move(to: pt(leg - 8, 0)); w2.addLine(to: pt(leg - 8, b))
      context.stroke(w1, with: .color(ink.opacity(0.7)), style: dash)
      context.stroke(w2, with: .color(ink.opacity(0.7)), style: dash)
      let font = Font.system(size: 15, weight: .medium).monospacedDigit()
      context.draw(Text(formatLength(hall.widthCm, unit)).font(font).foregroundStyle(ink),
                   at: pt(a / 2, leg - 8), anchor: .bottom)
      context.draw(Text(formatLength(hall.turnWidthCm, unit)).font(font).foregroundStyle(ink),
                   at: CGPoint(x: pt(leg - 8, b / 2).x - 6, y: pt(leg - 8, b / 2).y), anchor: .trailing)
    }
    .accessibilityLabel("Hallway plan: the object turning the corner, \(verdict.fits ? "it makes the turn" : "it does not make the turn").")
  }
}

extension Ink {
  static func adaptiveResolved(_ light: UInt32, _ dark: UInt32, _ isDark: Bool) -> Color {
    Color(uiColor: ui(isDark ? dark : light))
  }
}
