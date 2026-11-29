import Foundation

extension Lift {
  public var isValid: Bool {
    validLengths([doorWidthCm, doorHeightCm, cabinWidthCm, cabinDepthCm, cabinHeightCm])
  }
  public static let typical = Lift(
    doorWidthCm: 80, doorHeightCm: 200, cabinWidthCm: 100, cabinDepthCm: 125, cabinHeightCm: 210)
  public static let typicalInch: Lift = {
    let i = LengthUnit.cmPerInch
    return Lift(
      doorWidthCm: 36 * i, doorHeightCm: 84 * i, cabinWidthCm: 51 * i, cabinDepthCm: 80 * i,
      cabinHeightCm: 96 * i)
  }()
  public static func typicalFor(_ unit: LengthUnit) -> Self {
    unit == .inch ? typicalInch : typical
  }
}
extension LiftVerdict { public var isTight: Bool { fits && marginCm < DoorVerdict.tightCm } }

func liftFloor(_ across: Float, _ along: Float, _ width: Float, _ depth: Float) -> (Float, Float) {
  func gap(_ deg: Double) -> Float {
    let t = deg * Double.pi / 180
    return Float(
      min(
        Double(width) - Double(across) * cos(t) - Double(along) * sin(t),
        Double(depth) - Double(across) * sin(t) - Double(along) * cos(t)))
  }
  let straight = min(width - across, depth - along)
  let turned = min(width - along, depth - across)
  if max(straight, turned) >= 0 { return straight >= turned ? (straight, 0) : (turned, 90) }
  var bestAngle = 0.0
  var best = straight
  for i in 1...900 {
    let angle = Double(i) / 10
    let margin = gap(angle)
    if margin > best {
      best = margin
      bestAngle = angle
    }
  }
  let start = max(0, bestAngle - 0.1)
  let end = min(90, bestAngle + 0.1)
  for i in 0...200 {
    let angle = start + (end - start) * Double(i) / 200
    let margin = gap(angle)
    if margin > best {
      best = margin
      bestAngle = angle
    }
  }
  return (best, Float(bestAngle))
}
/// Static cabin placement after passing the opening, without simulating the entry manoeuvre.
public func checkLift(_ obj: Dimensions, _ lift: Lift) -> LiftVerdict {
  guard obj.isValid && lift.isValid else {
    return LiftVerdict(
      fits: false, carry: .upright, marginCm: 0, limit: .doorWidth, diagonal: false)
  }
  let all: [(LiftVerdict, Double)] = Carry.allCases.map { carry in
    let across = obj.side(carry.across)
    let up = obj.side(carry.up)
    let (floor, angle) = liftFloor(
      across, obj.side(carry.along), lift.cabinWidthCm, lift.cabinDepthCm)
    let gaps: [(LiftLimit, Float)] = [
      (.doorWidth, lift.doorWidthCm - across), (.doorHeight, lift.doorHeightCm - up),
      (.cabinHeight, lift.cabinHeightCm - up), (.cabinFloor, floor),
    ]
    let (limit, margin) = gaps.min { $0.1 < $1.1 }!
    return (
      LiftVerdict(
        fits: margin >= 0, carry: carry, marginCm: margin, limit: limit,
        diagonal: angle > 0 && angle < 90, angleDeg: angle),
      gaps.reduce(0.0) { $0 + Double(min($1.1, 0)) }
    )
  }
  let fitting = all.map(\.0).filter(\.fits)
  if !fitting.isEmpty {
    return fitting.sorted(by: { preferred($0.carry, $0.marginCm, $1.carry, $1.marginCm) }).first!
  }
  return all.sorted { $0.1 != $1.1 ? $0.1 > $1.1 : $0.0.carry.ordinal < $1.0.carry.ordinal }.first!
    .0
}
