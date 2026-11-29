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
  var name: String = ""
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
      // Legs long enough to show the object before and after the corner; the second leg runs on
      // to the right edge, so the plan fills the frame.
      let leg = max(a, b) + along * 0.9
      let margin: CGFloat = 18
      var scale = (size.height - 2 * margin) / leg
      var legX = (size.width - 2 * margin) / scale
      if legX < leg { scale = (size.width - 2 * margin) / leg; legX = leg }
      let origin = CGPoint(x: margin, y: margin)
      func pt(_ x: CGFloat, _ y: CGFloat) -> CGPoint { CGPoint(x: origin.x + x * scale, y: origin.y + y * scale) }
      // Corridor: vertical leg (width a) from the bottom, turning right into the horizontal leg (width b).
      var corridor = Path()
      corridor.move(to: pt(0, 0)); corridor.addLine(to: pt(legX, 0)); corridor.addLine(to: pt(legX, b))
      corridor.addLine(to: pt(a, b)); corridor.addLine(to: pt(a, leg)); corridor.addLine(to: pt(0, leg))
      corridor.closeSubpath()
      context.fill(corridor, with: .color(floorFill))
      // Floorboards: the first leg's run through the corner, the second leg's meet them there.
      var boards = Path()
      var y: CGFloat = 0
      while y < b { boards.move(to: pt(a, y)); boards.addLine(to: pt(legX, y)); y += 14 }
      var x: CGFloat = 0
      while x < a { boards.move(to: pt(x, 0)); boards.addLine(to: pt(x, leg)); x += 14 }
      context.stroke(boards, with: .color(line.opacity(0.35)), lineWidth: 0.6)
      context.stroke(corridor, with: .color(line), lineWidth: 3)
      // The path around the corner.
      var route = Path()
      route.move(to: pt(a / 2, leg))
      route.addLine(to: pt(a / 2, b / 2 + a / 2))
      route.addQuadCurve(to: pt(a / 2 + b / 2, b / 2), control: pt(a / 2, b / 2))
      route.addLine(to: pt(legX - 12, b / 2))
      context.stroke(route, with: .color(ink.opacity(0.45)), style: StrokeStyle(lineWidth: 2, dash: [7, 6]))
      // The object at the turn, at the core's angle.
      // Turned by the core's angle from the first leg toward the second, its inner long edge
      // against the inner corner: what is left toward the outer walls is the margin.
      let theta = Angle.degrees(Double(verdict.angleDeg))
      let t = CGFloat(theta.radians)
      let inward = CGPoint(x: cos(t), y: sin(t))
      let center = pt(a - inward.x * (across / 2 + 1), b - inward.y * (across / 2 + 1))
      let place = CGAffineTransform(rotationAngle: CGFloat(theta.radians))
        .concatenating(CGAffineTransform(translationX: center.x, y: center.y))
      let rect = CGRect(x: -across * scale / 2, y: -along * scale / 2, width: across * scale, height: along * scale)
      let footprint = Path(roundedRect: rect, cornerRadius: 4).applying(place)
      context.fill(footprint, with: .color(objectFill.opacity(0.94)))
      context.stroke(Path(roundedRect: rect.insetBy(dx: 4, dy: 4), cornerRadius: 2).applying(place),
        with: .color(wallFill.opacity(0.35)), lineWidth: 1)
      context.stroke(footprint, with: .color(wallFill), lineWidth: 1.5)
      // The object's name along its long side, so the shape is never anonymous.
      if !name.isEmpty {
        var label = context
        label.translateBy(x: center.x, y: center.y)
        // Along the long side, but never upside down: kept within ±90°.
        var turn = Double(verdict.angleDeg) + (along >= across ? 90 : 0)
        while turn > 90 { turn -= 180 }
        while turn <= -90 { turn += 180 }
        label.rotate(by: .degrees(turn))
        label.draw(Text(verbatim: name).font(.system(size: 13, weight: .semibold)).foregroundStyle(wallFill),
          at: .zero, anchor: .center)
      }
      // Widths, dashed across each leg clear of the walls, with end ticks.
      let dash = StrokeStyle(lineWidth: 1.4, dash: [6, 5])
      let inset: CGFloat = 26 / scale
      let w1y = leg - inset, w2x = legX - inset
      var w1 = Path(); w1.move(to: pt(0, w1y)); w1.addLine(to: pt(a, w1y))
      var w2 = Path(); w2.move(to: pt(w2x, 0)); w2.addLine(to: pt(w2x, b))
      context.stroke(w1, with: .color(ink.opacity(0.7)), style: dash)
      context.stroke(w2, with: .color(ink.opacity(0.7)), style: dash)
      var ticks = Path()
      for end in [pt(0, w1y), pt(a, w1y)] { ticks.move(to: CGPoint(x: end.x, y: end.y - 6)); ticks.addLine(to: CGPoint(x: end.x, y: end.y + 6)) }
      for end in [pt(w2x, 0), pt(w2x, b)] { ticks.move(to: CGPoint(x: end.x - 6, y: end.y)); ticks.addLine(to: CGPoint(x: end.x + 6, y: end.y)) }
      context.stroke(ticks, with: .color(ink.opacity(0.7)), lineWidth: 1.6)
      // Each width on its own chip, so the dashed line never runs through the figures.
      let font = Font.system(size: 15, weight: .semibold).monospacedDigit()
      func chip(_ text: String, at point: CGPoint) {
        let resolved = context.resolve(Text(verbatim: text).font(font).foregroundStyle(ink))
        let size = resolved.measure(in: CGSize(width: 200, height: 40))
        let rect = CGRect(x: point.x - size.width / 2 - 7, y: point.y - size.height / 2 - 3,
                          width: size.width + 14, height: size.height + 6)
        context.fill(Path(roundedRect: rect, cornerRadius: 6), with: .color(wallFill))
        context.stroke(Path(roundedRect: rect, cornerRadius: 6), with: .color(line.opacity(0.6)), lineWidth: 1)
        context.draw(resolved, at: point, anchor: .center)
      }
      chip(formatLength(hall.widthCm, unit), at: pt(a / 2, w1y))
      chip(formatLength(hall.turnWidthCm, unit), at: pt(w2x, b / 2))
    }
    .accessibilityLabel("Hallway plan: the object turning the corner, \(verdict.fits ? "it makes the turn" : "it does not make the turn").")
  }
}

extension Ink {
  static func adaptiveResolved(_ light: UInt32, _ dark: UInt32, _ isDark: Bool) -> Color {
    Color(uiColor: ui(isDark ? dark : light))
  }
}
