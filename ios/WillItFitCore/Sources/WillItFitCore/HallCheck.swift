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

/// Four corners in centimetres, y down: outer walls x = 0 and y = 0, inner corner
/// (widthCm, turnWidthCm). Matches Android's hallPlan and the constraints of `turn`.
public func hallFootprint(_ dims: Dimensions, _ hall: Hall, _ verdict: HallVerdict) -> [SIMD2<Float>] {
  let across = dims.side(verdict.carry.across), along = dims.side(verdict.carry.along)
  let a = hall.widthCm, b = hall.turnWidthCm
  if (!verdict.fits && verdict.limit == .width) || across > min(a, b) {
    let left = (a - across) / 2, top = b + 6
    return [[left, top], [left + across, top], [left + across, top + along], [left, top + along]]
  }
  // Derive in y-up coordinates, then flip into the plan. The outer long edge fits
  // between the outer walls; the inner long edge touches the inner corner.
  // Double precision keeps the solver's 0.1° / 89.9° boundary angles stable.
  let t = Double(verdict.angleDeg) * .pi / 180
  let s = sin(t), c = cos(t)
  if abs(c) < 0.000001 {
    // At 90° there is no unique wall intersection to divide by. Show the object
    // aligned in the incoming leg, keeping its true footprint and orientation.
    let left = (a - across) / 2
    return [[left, b + along], [left, b], [left + across, b], [left + across, b + along]]
  }
  let room = Double(turn(a, b, across).longestCm)
  let start = SIMD2<Double>(0, -(Double(a) * s - Double(across)) / c)
  let u = SIMD2<Double>(c, s), n = SIMD2<Double>(s, -c)
  let p0 = start + u * ((room - Double(along)) / 2), p1 = p0 + u * Double(along)
  return [p0, p1, p1 + n * Double(across), p0 + n * Double(across)]
    .map { [Float($0.x), Float(Double(b) - $0.y)] }
}
