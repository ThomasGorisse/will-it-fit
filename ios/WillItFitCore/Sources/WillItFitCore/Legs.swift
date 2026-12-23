public enum Legs {
  public static let typicalCm: Float = 12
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
