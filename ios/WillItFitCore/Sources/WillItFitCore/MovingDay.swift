extension Pass {
  fileprivate init(_ result: some CarryVerdict, liftLimit: LiftLimit? = nil, rearSeatsDown: Bool = false) {
    self.init(fits: result.fits, isTight: result.isTight, marginCm: result.marginCm,
      liftLimit: liftLimit, rearSeatsDown: rearSeatsDown)
  }

  /// The cabin fits, but the landing manoeuvre has not been established.
  public var needsEntryCheck: Bool { !fits && liftLimit == .entry && missing == nil }
  public var needsCheck: Bool { needsEntryCheck || missing != nil || missingHall != nil }
}
extension MovingDayRow {
  public var getsIn: Bool { door.fits && hall.fits && lift?.fits != false && stairs?.fits != false }
}
public func movingDay(_ obj: Dimensions, _ home: Home) -> MovingDayRow {
  let boot = checkCarBoot(obj, home.boot)
  let liftPass = home.lift.map { lift -> Pass in
    let missing = home.missingLift ?? []
    var largest = lift
    for field in missing { largest[keyPath: field.dimension] = Dimensions.maxCm }
    let result = checkLift(obj, largest)
    if let first = LiftField.allCases.first(where: missing.contains), result.fits || result.limit == .entry {
      return Pass(fits: false, isTight: false, marginCm: 0, missing: first)
    }
    return Pass(result, liftLimit: result.limit)
  }
  return MovingDayRow(
    door: Pass(checkDoor(obj, home.door)),
    hall: hallSideToGive(obj, home.hall, home.missingHall ?? []).map {
      Pass(fits: false, isTight: false, marginCm: 0, missingHall: $0)
    } ?? Pass(checkHall(obj, home.hall)),
    boot: Pass(boot, rearSeatsDown: boot.rearSeatsDown),
    lift: liftPass,
    stairs: home.stairs.map { Pass(checkStairs(obj, $0)) })
}

/// Keep insertion order within each group of blocked, tight or clear items.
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
  return rows.sorted { rank($0.1) < rank($1.1) }
}
