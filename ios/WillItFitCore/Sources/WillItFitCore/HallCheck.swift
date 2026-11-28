import Foundation

extension Hall {
  public var isValid: Bool { validLengths([widthCm, turnWidthCm, ceilingCm]) }
  public static let typical = Hall(widthCm: 90, turnWidthCm: 90, ceilingCm: 240)
  public static let typicalInch = Hall(
    widthCm: 36 * LengthUnit.cmPerInch, turnWidthCm: 36 * LengthUnit.cmPerInch,
    ceilingCm: 96 * LengthUnit.cmPerInch)
  public static func typicalFor(_ unit: LengthUnit) -> Self {
    unit == .inch ? typicalInch : typical
  }
}
extension HallVerdict { public var isTight: Bool { fits && marginCm < DoorVerdict.tightCm } }

/// Rectangular object carried level around two hallways continuing beyond the corner.
/// Tenth-degree sweep and strict improvement comparison match Kotlin exactly.
public func turn(_ widthCm: Float, _ turnWidthCm: Float, _ acrossCm: Float) -> Turn {
  if acrossCm > widthCm || acrossCm > turnWidthCm {
    return Turn(longestCm: kotlinMin(widthCm, turnWidthCm) - acrossCm, angleDeg: 45)
  }
  let a = Double(widthCm)
  let b = Double(turnWidthCm)
  let w = Double(acrossCm)
  var best = Double.greatestFiniteMagnitude
  var bestDeg = 45.0
  for i in 1..<900 {
    let deg = Double(i) / 10
    let t = deg * Double.pi / 180
    let s = sin(t)
    let c = cos(t)
    let length = (a * s + b * c - w) / (s * c)
    if length < best {
      best = length
      bestDeg = deg
    }
  }
  return Turn(longestCm: Float(best), angleDeg: Float(bestDeg))
}
public func checkHall(_ obj: Dimensions, _ hall: Hall) -> HallVerdict {
  let narrowest = kotlinMin(hall.widthCm, hall.turnWidthCm)
  let all: [(HallVerdict, Float)] = Carry.allCases.map { carry in
    let across = obj.side(carry.across)
    let along = obj.side(carry.along)
    let widthGap = narrowest - across
    let ceilingGap = hall.ceilingCm - obj.side(carry.up)
    let t = turn(hall.widthCm, hall.turnWidthCm, kotlinMin(across, narrowest))
    let turnGap = t.longestCm - along
    var gaps: [(HallLimit, Float)] = [(.ceiling, ceilingGap), (.width, widthGap)]
    if widthGap >= 0 { gaps.append((.turn, turnGap)) }
    let (limit, margin) = gaps.min { kotlinCompare($0.1, $1.1) < 0 }!
    let missing = Float(
      [widthGap, ceilingGap, turnGap].reduce(0.0) { $0 + Double(kotlinMin($1, 0)) })
    return (
      HallVerdict(
        fits: margin >= 0, carry: carry, marginCm: margin, limit: limit, angleDeg: t.angleDeg),
      missing
    )
  }
  let fitting = all.map(\.0).filter(\.fits)
  if !fitting.isEmpty {
    return fitting.sorted(by: { preferred($0.carry, $0.marginCm, $1.carry, $1.marginCm) }).first!
  }
  return all.sorted {
    kotlinCompare($0.1, $1.1) != 0
      ? kotlinCompare($0.1, $1.1) > 0 : $0.0.carry.ordinal < $1.0.carry.ordinal
  }.first!.0
}
func preferred(_ a: Carry, _ am: Float, _ b: Carry, _ bm: Float) -> Bool {
  if a.isUpright != b.isUpright { return a.isUpright }
  return kotlinCompare(am, bm) != 0 ? kotlinCompare(am, bm) > 0 : a.ordinal < b.ordinal
}
