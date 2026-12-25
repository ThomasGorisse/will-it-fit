extension Door {
  public var isValid: Bool { validLengths([widthCm, heightCm]) }
  public static let typical = Door(widthCm: 78, heightCm: 200)
  public static let typicalInch = Door(
    widthCm: 30 * LengthUnit.cmPerInch, heightCm: 80 * LengthUnit.cmPerInch)
  public static func typicalFor(_ unit: LengthUnit) -> Self {
    unit == .inch ? typicalInch : typical
  }
}

extension DoorVerdict {
  public static let tightCm: Float = 2
}

public func checkDoor(_ obj: Dimensions, _ door: Door) -> DoorVerdict {
  bestIndoorCarry { carry in
    let margin = kotlinMin(door.widthCm - obj.side(carry.across), door.heightCm - obj.side(carry.up))
    return (DoorVerdict(fits: margin >= 0, carry: carry, marginCm: margin), margin)
  }
}
