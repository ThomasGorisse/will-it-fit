/// The restored dimensions and whether the flight counts as measured.
public struct SavedStairs: Equatable, Sendable {
  public private(set) var stairs: Stairs
  public private(set) var measured: Bool

  /// A half-entered step leaves the last saved flight intact.
  public mutating func save(_ value: Stairs) {
    guard value.isValid else { return }
    stairs = value
    measured = true
  }
}

/// Restore each field independently so a bad legacy step cannot widen a measured flight.
public func savedStairs(
  widthCm: Float? = nil, headroomCm: Float? = nil, riseCm: Float? = nil, goingCm: Float? = nil,
  turn: Bool = false, typical: Stairs
) -> SavedStairs {
  guard let widthCm else { return SavedStairs(stairs: typical, measured: false) }
  let headroom = headroomCm ?? typical.headroomCm
  let rise = riseCm ?? typical.riseCm
  let going = goingCm ?? typical.goingCm
  let validWidth = validLengths([widthCm])
  let validHeadroom = validLengths([headroom])
  let stairs = Stairs(
    widthCm: validWidth ? widthCm : typical.widthCm,
    headroomCm: validHeadroom ? headroom : typical.headroomCm,
    riseCm: Stairs.riseRangeCm.contains(rise) ? rise : typical.riseCm,
    goingCm: Stairs.goingRangeCm.contains(going) ? going : typical.goingCm,
    turn: turn)
  return SavedStairs(stairs: stairs, measured: validWidth && validHeadroom)
}
