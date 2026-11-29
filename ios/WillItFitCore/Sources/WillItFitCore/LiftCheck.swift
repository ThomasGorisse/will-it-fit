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

func liftFloor(_ across: Float, _ along: Float, _ width: Float, _ depth: Float, _ opening: Float = .infinity) -> (Float, Float) {
  func gap(_ deg: Double) -> Float {
    let t = deg * Double.pi / 180
    let c = cos(t), s = sin(t)
    let floor = min(Double(width) - Double(across) * c - Double(along) * s,
                    Double(depth) - Double(across) * s - Double(along) * c)
    if opening == .infinity { return Float(floor) }
    let slit = min(Double(across) / c, Double(across) * c + Double(along) * s)
    return Float(min(floor, Double(opening) - slit))
  }
  let straight = min(width - across, depth - along, opening - across)
  let turned = min(width - along, depth - across, opening - along)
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
/// Mirror the path towards the farther wall so it works for any doorway offset.
private func liftEntry(_ across: Float, _ along: Float, _ lift: Lift) -> (Float, Float) {
  let door = min(lift.doorWidthCm, lift.cabinWidthCm), depth = lift.cabinDepthCm
  let straight = min(door - across, depth - along)
  if straight >= 0 { return (straight, 0) }
  let run = (Double(lift.cabinWidthCm) + Double(door)) / 2
  let sweepGap = Float(run - hypot(Double(across), Double(along)))
  if sweepGap >= 0 && across < min(door, depth) {
    // Bound the interpolation error of the corner constraint between turn() samples.
    let step = Double.pi / 1800
    let padded = Float(Double(across) + Double(door + depth + 2 * along) * step * step / 8).nextUp
    let turnGap = turn(door, depth, padded).longestCm.nextDown - along
    let pivot = min(sweepGap, door - padded, depth - padded, turnGap)
    if pivot >= 0 { return (pivot, 90) }
  }
  let width = Float(run)
  return liftFloor(across, along, Double(width) > run ? width.nextDown : width, depth, door)
}

public func checkLift(_ obj: Dimensions, _ lift: Lift) -> LiftVerdict {
  guard obj.isValid && lift.isValid else {
    return LiftVerdict(
      fits: false, carry: .upright, marginCm: 0, limit: .doorWidth, diagonal: false)
  }
  let all: [(LiftVerdict, Double)] = Carry.allCases.map { carry in
    let across = obj.side(carry.across)
    let up = obj.side(carry.up)
    let along = obj.side(carry.along)
    let (floor, floorAngle) = liftFloor(
      across, along, lift.cabinWidthCm, lift.cabinDepthCm)
    let gaps: [(LiftLimit, Float)] = [
      (.doorWidth, lift.doorWidthCm - across), (.doorHeight, lift.doorHeightCm - up),
      (.cabinHeight, lift.cabinHeightCm - up), (.cabinFloor, floor),
    ]
    let (staticLimit, staticMargin) = gaps.min { $0.1 < $1.1 }!
    let (entry, entryAngle) = staticMargin >= 0 ? liftEntry(across, along, lift) : (staticMargin, floorAngle)
    let limit: LiftLimit = entry < staticMargin ? .entry : staticLimit
    let margin: Float = limit == .entry && entry < 0 ? 0 : min(entry, staticMargin)
    let angle = entry < 0 ? floorAngle : entryAngle
    return (
      LiftVerdict(
        fits: entry >= 0, carry: carry, marginCm: margin, limit: limit,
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
