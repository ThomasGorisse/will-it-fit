extension Carry {
  private var axes: (across: Side, up: Side, along: Side) {
    switch self {
    case .upright: (.width, .height, .depth)
    case .uprightSideways: (.depth, .height, .width)
    case .onItsSide: (.height, .width, .depth)
    case .onItsSideSideways: (.depth, .width, .height)
    case .onItsBack: (.width, .depth, .height)
    case .onItsBackSideways: (.height, .depth, .width)
    }
  }

  public var across: Side { axes.across }
  public var up: Side { axes.up }
  public var along: Side { axes.along }
  public var isUpright: Bool { up == .height }
}

public protocol CarryVerdict {
  var fits: Bool { get }
  var carry: Carry { get }
  var marginCm: Float { get }
}

extension CarryVerdict {
  public var isTight: Bool { fits && marginCm < DoorVerdict.tightCm }
}

/// Prefer upright fits, then clearance. Each passage scores its own misses.
/// Taking the first maximum keeps the declared carry order on ties.
func bestIndoorCarry<V: CarryVerdict, Score: FloatingPoint>(
  _ evaluate: (Carry) -> (verdict: V, missScore: Score)
) -> V {
  Carry.allCases.map(evaluate).max { left, right in
    let a = left.verdict, b = right.verdict
    if a.fits != b.fits { return b.fits }
    if !a.fits { return kotlinCompare(left.missScore, right.missScore) < 0 }
    if a.carry.isUpright != b.carry.isUpright { return b.carry.isUpright }
    return kotlinCompare(a.marginCm, b.marginCm) < 0
  }!.verdict
}
