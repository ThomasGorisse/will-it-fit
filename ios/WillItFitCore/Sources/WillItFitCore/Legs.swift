public enum Legs {
  public static let typicalCm: Float = 12
  /// The whole number shown for `cm` of legs. A guess is the least that makes the answer a yes: it is
  /// never rounded down, or 24 cm would read "9 in or taller" when 9 in are not enough.
  public static func shown(_ cm: Float, _ unit: LengthUnit, guessed: Bool) -> Int {
    guessed ? Int((unit.fromCm(cm) - 0.01).rounded(.up)) : kotlinRoundToInt(unit.fromCm(cm))
  }

  public static let rangeCm: ClosedRange<Float> = 1...25

  public static func typicalCm(_ unit: LengthUnit) -> Float {
    unit == .cm ? typicalCm : unit.toCm(unit.fromCm(typicalCm).rounded(.toNearestOrEven))
  }
}

extension Dimensions {
  public var mayHaveLegs: Bool { shape == .sofa || shape == .box }

  public func standing() -> Self {
    var whole = self
    whole.heightCm += legsOffCm
    whole.legsOffCm = 0
    whole.legsGuessed = false
    return whole
  }

  public func withoutLegs(_ cm: Float, guessed: Bool = false) -> Self {
    var whole = standing()
    guard Legs.rangeCm.contains(cm), whole.heightCm - cm >= Self.minCm else { return whole }
    whole.heightCm -= cm
    whole.legsOffCm = cm
    whole.legsGuessed = guessed
    return whole
  }

  /// The legs taken off when the person accepts an offer made for `offered`: the usual height when it
  /// does at least as well, else the one offered, so that the answer is never worse than what was said.
  public func legsTakenOff(_ offered: Float, unit: LengthUnit) -> Float {
    // A low object may not be able to lose the typical height.
    let typical = Legs.typicalCm(unit)
    return withoutLegs(typical).legsOffCm > 0 ? max(offered, typical) : offered
  }

  public func legsToRemove(unit: LengthUnit = .cm, fits: (Dimensions) -> Bool) -> Float? {
    let whole = standing()
    guard whole.isValid, whole.mayHaveLegs, !fits(whole) else { return nil }
    let tallest = whole.withoutLegs(min(Legs.rangeCm.upperBound, whole.heightCm - Self.minCm))
    guard tallest.legsOffCm > 0, fits(tallest) else { return nil }
    let step = unit.toCm(1)
    for count in 1...Int(Legs.rangeCm.upperBound / step) {
      let cm = Float(count) * step
      if Legs.rangeCm.contains(cm), whole.heightCm - cm >= Self.minCm, fits(whole.withoutLegs(cm)) {
        return cm
      }
    }
    return nil
  }
}
