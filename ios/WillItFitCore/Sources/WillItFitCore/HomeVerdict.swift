public struct HomeVerdict {
  public let passes: [(Space, Pass)]
  /// Spaces nobody measured, tried at their usual size.
  public let typical: Set<Space>
  /// A certain blockage takes priority over an unverified lift entrance anywhere on the route, and a
  /// measured space over a typical one.
  public var blockedAt: (Space, Pass)? {
    let blocked = passes.filter { !$0.1.fits && !$0.1.needsCheck }
    return blocked.first { !typical.contains($0.0) } ?? blocked.first
  }
  /// The answer rests on sizes nobody gave: neither a yes nor a no.
  public var isExample: Bool {
    if let blockedAt { return typical.contains(blockedAt.0) }
    return toVerify == nil && passes.contains { typical.contains($0.0) }
  }
  public var needsEntryCheck: Bool { blockedAt == nil && passes.contains { $0.1.needsEntryCheck } }
  public var toVerify: (Space, Pass)? { blockedAt == nil ? passes.first { $0.1.needsCheck } : nil }
  public var tight: Bool { blockedAt == nil && toVerify == nil && passes.contains { $0.1.isTight } }
  public var worst: Space {
    blockedAt?.0 ?? toVerify?.0
      ?? passes.filter { $0.1.isTight }.min { $0.1.marginCm < $1.1.marginCm }?.0 ?? .door
  }
}
public func homeVerdict(_ row: MovingDayRow, bootTyped: Bool, typical: Set<Space> = []) -> HomeVerdict {
  var passes: [(Space, Pass)] = [(.door, row.door)]
  if let stairs = row.stairs { passes.append((.stairs, stairs)) }
  if let lift = row.lift { passes.append((.lift, lift)) }
  passes.append((.hall, row.hall))
  if bootTyped { passes.append((.boot, row.boot)) }
  return HomeVerdict(passes: passes, typical: typical)
}

public func movingDayChecklist(_ rows: [(Thing, MovingDayRow)], unit: LengthUnit,
  door: String, turn: String, car: String, bootTyped: Bool, lift: String = "Elevator",
  stairs: String = "Stairs", seatsDown: String = " · rear seats down", typical: Set<Space> = []) -> String {
  func answer(_ name: String, _ pass: Pass, measured: Bool = true) -> String {
    if pass.needsCheck || !measured { return "\(name) ?" }
    return "\(name) \(pass.fits ? "✓" : "✗") \(formatSignedMargin(pass.marginCm, unit))"
      + (pass.rearSeatsDown ? seatsDown : "")
  }
  return rows.map { thing, row in
    var answers = [answer(door, row.door, measured: !typical.contains(.door)),
      answer(turn, row.hall, measured: !typical.contains(.hall))]
    if let l = row.lift { answers.append(answer(lift, l)) }
    if let pass = row.stairs { answers.append(answer(stairs, pass)) }
    if bootTyped { answers.append(answer(car, row.boot)) }
    return "\(thing.name) — \(formatDimensions(thing.dims, unit)) · " + answers.joined(separator: " · ")
  }.joined(separator: "\n") + "\n\nhttps://thomasgorisse.github.io/willitfit/"
}
