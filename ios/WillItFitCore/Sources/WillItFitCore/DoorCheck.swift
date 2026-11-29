extension Door {
  public var isValid: Bool { validLengths([widthCm, heightCm]) }
  public static let typical = Door(widthCm: 78, heightCm: 200)
  public static let typicalInch = Door(
    widthCm: 30 * LengthUnit.cmPerInch, heightCm: 80 * LengthUnit.cmPerInch)
  public static func typicalFor(_ unit: LengthUnit) -> Self {
    unit == .inch ? typicalInch : typical
  }
}
extension Carry {
  public var across: Side { [.width, .depth, .height, .depth, .width, .height][ordinal] }
  public var up: Side { [.height, .height, .width, .width, .depth, .depth][ordinal] }
  public var along: Side { [.depth, .width, .depth, .height, .height, .width][ordinal] }
  public var isUpright: Bool { up == .height }
  internal var ordinal: Int { Self.allCases.firstIndex(of: self)! }
}
extension DoorVerdict {
  public static let tightCm: Float = 2
  public var isTight: Bool { fits && marginCm < Self.tightCm }
}

// Retains Kotlin's unguarded door/hall input behavior; callers may inspect isValid.
public func checkDoor(_ obj: Dimensions, _ door: Door) -> DoorVerdict {
  func margin(_ c: Carry) -> Float {
    kotlinMin(door.widthCm - obj.side(c.across), door.heightCm - obj.side(c.up))
  }
  let fitting = Carry.allCases.filter { margin($0) >= 0 }
  let best = (fitting.isEmpty ? Carry.allCases : fitting).sorted {
    if !fitting.isEmpty && $0.isUpright != $1.isUpright { return $0.isUpright }
    if kotlinCompare(margin($0), margin($1)) != 0 {
      return kotlinCompare(margin($0), margin($1)) > 0
    }
    return $0.ordinal < $1.ordinal
  }.first!
  return DoorVerdict(fits: !fitting.isEmpty, carry: best, marginCm: margin(best))
}
