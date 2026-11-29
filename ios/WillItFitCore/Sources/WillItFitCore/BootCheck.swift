import Foundation

extension Boot {
  public var isValid: Bool {
    validLengths(
      [openingWidthCm, openingHeightCm, lengthCm, widthCm, heightCm]
        + (seatsDownLengthCm.map { [$0] } ?? []))
  }
  public static let estate = Boot(
    openingWidthCm: 108, openingHeightCm: 80, lengthCm: 103, widthCm: 104, heightCm: 68)
  public func forVerdict(_ verdict: BootVerdict) -> Self {
    var b = self
    if verdict.rearSeatsDown, let length = seatsDownLengthCm { b.lengthCm = length }
    return b
  }
}
extension BootVerdict {
  public var isTight: Bool { fits && marginCm < DoorVerdict.tightCm }
  public var diagonal: Bool { angleDeg > 0 && angleDeg < 90 }
}
/// Conservative rectangular entry corridor; straight placements win before floor diagonals.
public func checkBoot(_ obj: Dimensions, _ boot: Boot) -> BootVerdict {
  guard obj.isValid && boot.isValid else {
    return BootVerdict(fits: false, carry: .upright, marginCm: 0, limit: .openingWidth)
  }
  func verdict(_ carry: Carry, _ angle: Float = 0) -> BootVerdict {
    let (across, along) = bootFootprint(obj, carry, angle)
    let up = obj.side(carry.up)
    let gaps: [(BootLimit, Float)] = [
      (.openingWidth, boot.openingWidthCm - across), (.openingHeight, boot.openingHeightCm - up),
      (.length, boot.lengthCm - along), (.width, boot.widthCm - across),
      (.height, boot.heightCm - up),
    ]
    let (limit, margin) = gaps.min { $0.1 < $1.1 }!
    return BootVerdict(
      fits: margin >= 0, carry: carry, marginCm: margin, limit: limit, angleDeg: angle)
  }
  func order(_ a: BootVerdict, _ b: BootVerdict) -> Bool {
    a.marginCm != b.marginCm ? a.marginCm > b.marginCm : a.carry.ordinal < b.carry.ordinal
  }
  let straight = Carry.allCases.map { verdict($0) }.sorted(by: order).first!
  if straight.fits { return straight }
  let diagonal = Carry.allCases.map { carry -> BootVerdict in
    let (_, angle) = liftFloor(
      obj.side(carry.across), obj.side(carry.along), min(boot.widthCm, boot.openingWidthCm),
      boot.lengthCm)
    return verdict(carry, angle)
  }.sorted(by: order).first!
  return diagonal.fits ? diagonal : straight
}
public func checkCarBoot(_ obj: Dimensions, _ boot: Boot) -> BootVerdict {
  let upright = checkBoot(obj, boot)
  guard !upright.fits && obj.isValid && boot.isValid, let length = boot.seatsDownLengthCm,
    length > boot.lengthCm
  else { return upright }
  var extended = boot
  extended.lengthCm = length
  extended.seatsDownLengthCm = nil
  var folded = checkBoot(obj, extended)
  if folded.fits {
    folded.rearSeatsDown = true
    return folded
  }
  return upright
}
public func bootFootprint(_ obj: Dimensions, _ carry: Carry, _ angleDeg: Float) -> (Float, Float) {
  if angleDeg == 0 { return (obj.side(carry.across), obj.side(carry.along)) }
  // Java Math.toRadians computes angle / 180 * PI (different operation order from liftFloor).
  let angle = Double(angleDeg) / 180 * Double.pi
  let c = abs(cos(angle))
  let s = abs(sin(angle))
  return (
    Float(Double(obj.side(carry.across)) * c + Double(obj.side(carry.along)) * s),
    Float(Double(obj.side(carry.across)) * s + Double(obj.side(carry.along)) * c)
  )
}
