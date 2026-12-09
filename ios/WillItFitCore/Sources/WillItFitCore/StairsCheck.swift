import Foundation

extension Stairs {
  public static let riseRangeCm: ClosedRange<Float> = 10...30
  public static let goingRangeCm: ClosedRange<Float> = 15...40

  public var isValid: Bool {
    validLengths([widthCm, headroomCm]) && Self.riseRangeCm.contains(riseCm)
      && Self.goingRangeCm.contains(goingCm)
  }
  public var pitchDeg: Float {
    Float(atan(Double(riseCm / goingCm)) * (180 / Double.pi))
  }
  public static let typical = Stairs(widthCm: 80, headroomCm: 200, riseCm: 18, goingCm: 25, turn: false)
  public static let typicalInch: Stairs = {
    let i = LengthUnit.cmPerInch
    return Stairs(widthCm: 36 * i, headroomCm: 80 * i, riseCm: 8 * i, goingCm: 10 * i, turn: false)
  }()
  public static func typicalFor(_ unit: LengthUnit) -> Self {
    unit == .inch ? typicalInch : typical
  }
}

extension StairsVerdict { public var isTight: Bool { fits && marginCm < DoorVerdict.tightCm } }

/// The object rests on the step noses along the flight and is carried level around a landing.
public func checkStairs(_ obj: Dimensions, _ stairs: Stairs) -> StairsVerdict {
  guard obj.isValid && stairs.isValid else {
    return StairsVerdict(fits: false, carry: .upright, marginCm: 0, limit: .width, pitchDeg: 0, turnAngleDeg: 0)
  }
  let pitch = stairs.pitchDeg
  let clearance = stairs.headroomCm * Float(cos(Double(pitch) * (Double.pi / 180)))
  let headroom = stairs.turn ? min(clearance, stairs.headroomCm) : clearance
  let all: [(verdict: StairsVerdict, missing: Double)] = Carry.allCases.map { carry in
    let across = obj.side(carry.across)
    let widthGap = stairs.widthCm - across
    let headGap = headroom - obj.side(carry.up)
    let landing = stairs.turn ? turn(stairs.widthCm, stairs.widthCm, min(across, stairs.widthCm)) : nil
    let turnGap = landing.map { $0.longestCm - obj.side(carry.along) }

    // A turn deficit ranks a miss even when the object is already too wide to reach the landing.
    var gaps: [(StairsLimit, Float)] = [(.headroom, headGap), (.width, widthGap)]
    if widthGap >= 0, let turnGap { gaps.append((.turn, turnGap)) }
    let (limit, margin) = gaps.min { $0.1 < $1.1 }!
    let missing = Double(min(widthGap, 0)) + Double(min(headGap, 0)) + Double(min(turnGap ?? 0, 0))
    return (StairsVerdict(
      fits: margin >= 0, carry: carry, marginCm: margin, limit: limit,
      pitchDeg: pitch, turnAngleDeg: landing?.angleDeg ?? 0), missing)
  }
  let fitting = all.map(\.verdict).filter(\.fits)
  if let best = fitting.min(by: { preferred($0.carry, $0.marginCm, $1.carry, $1.marginCm) }) {
    return best
  }
  return all.sorted {
    if $0.missing != $1.missing { return $0.missing > $1.missing }
    return $0.verdict.carry.ordinal < $1.verdict.carry.ordinal
  }.first!.verdict
}
