import Foundation
import WillItFitCore

/// Raw preferences. Missing or unusable dimensions follow the typical flight for the display unit.
public struct StairMeasurements: Equatable, Sendable {
  private let widthCm: Float?
  private let headroomCm: Float?
  private let riseCm: Float?
  private let goingCm: Float?
  private let turn: Bool

  public init(widthCm: Float? = nil, headroomCm: Float? = nil, riseCm: Float? = nil,
              goingCm: Float? = nil, turn: Bool = false) {
    self.widthCm = widthCm
    self.headroomCm = headroomCm
    self.riseCm = riseCm
    self.goingCm = goingCm
    self.turn = turn
  }

  public func restored(in unit: LengthUnit) -> SavedStairs {
    savedStairs(widthCm: widthCm, headroomCm: headroomCm, riseCm: riseCm, goingCm: goingCm,
      turn: turn, typical: .typicalFor(unit))
  }

  mutating func save(_ flight: Stairs, in unit: LengthUnit) {
    var saved = restored(in: unit)
    saved.save(flight)
    guard saved.measured, saved.stairs == flight else { return }
    self = Self(widthCm: flight.widthCm, headroomCm: flight.headroomCm,
      riseCm: flight.riseCm, goingCm: flight.goingCm, turn: flight.turn)
  }
}

extension MeasureField {
  var stairDimension: WritableKeyPath<Stairs, Float>? {
    switch self {
    case .stairsWidth: return \.widthCm
    case .stairsHeadroom: return \.headroomCm
    case .stairsRise: return \.riseCm
    case .stairsGoing: return \.goingCm
    default: return nil
    }
  }

  var stepRange: ClosedRange<Float>? {
    switch self {
    case .stairsRise: return Stairs.riseRangeCm
    case .stairsGoing: return Stairs.goingRangeCm
    default: return nil
    }
  }

  /// Round inwards so both ends of the displayed range can be typed in this unit.
  public func stepRangeText(in unit: LengthUnit) -> String? {
    guard let range = stepRange else { return nil }
    let scale: Float = unit == .inch ? 10 : 1
    let low = ceil(unit.fromCm(range.lowerBound) * scale - 0.001) / scale
    let high = floor(unit.fromCm(range.upperBound) * scale + 0.001) / scale
    return "\(formatFieldNumber(unit.toCm(low), unit))–\(formatFieldNumber(unit.toCm(high), unit)) \(unit.symbol)"
  }
}
