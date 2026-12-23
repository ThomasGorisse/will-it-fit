extension Pass {
  /// The cabin fits, but the landing manoeuvre has not been established.
  public var needsEntryCheck: Bool { !fits && liftLimit == .entry && missing == nil }
  public var needsCheck: Bool { needsEntryCheck || missing != nil }
}
extension MovingDayRow {
  public var getsIn: Bool { door.fits && hall.fits && lift?.fits != false && stairs?.fits != false }
}
public func movingDay(_ obj: Dimensions, _ home: Home) -> MovingDayRow {
  let d = checkDoor(obj, home.door)
  let h = checkHall(obj, home.hall)
  let b = checkCarBoot(obj, home.boot)
  let l = home.lift.map { lift -> Pass in
    let missing = home.missingLift ?? []
    var largest = lift
    for field in missing { largest[keyPath: field.dimension] = Dimensions.maxCm }
    let result = checkLift(obj, largest)
    if let first = LiftField.allCases.first(where: missing.contains), result.fits || result.limit == .entry {
      return Pass(fits: false, isTight: false, marginCm: 0, missing: first)
    }
    return Pass(fits: result.fits, isTight: result.isTight, marginCm: result.marginCm, liftLimit: result.limit)
  }
  let stairs = home.stairs.map { checkStairs(obj, $0) }
  return MovingDayRow(
    door: Pass(fits: d.fits, isTight: d.isTight, marginCm: d.marginCm),
    hall: Pass(fits: h.fits, isTight: h.isTight, marginCm: h.marginCm),
    boot: Pass(fits: b.fits, isTight: b.isTight, marginCm: b.marginCm, rearSeatsDown: b.rearSeatsDown),
    lift: l,
    stairs: stairs.map { Pass(fits: $0.fits, isTight: $0.isTight, marginCm: $0.marginCm) })
}
/// Explicit insertion-index tie break preserves Kotlin's stable grouping.
public func orderMovingDay<T>(_ rows: [(T, MovingDayRow)], bootTyped: Bool) -> [(T, MovingDayRow)] {
  func rank(_ r: MovingDayRow) -> Int {
    if !r.getsIn { return 0 }
    if r.door.isTight || r.hall.isTight || r.lift?.isTight == true
      || r.stairs?.isTight == true || (bootTyped && r.boot.isTight)
    {
      return 1
    }
    return 2
  }
  return rows.enumerated().sorted {
    let a = rank($0.element.1)
    let b = rank($1.element.1)
    return a != b ? a < b : $0.offset < $1.offset
  }.map(\.element)
}
