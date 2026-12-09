import XCTest
import WillItFitCore
import WillItFitAppModel

final class StairFieldsTests: XCTestCase {
  func testFieldsAcceptOnlyUsableLengthsAndStepRangesInBothUnits() {
    for unit in LengthUnit.allCases {
      var m = CheckViewModel(unit: unit)
      m.space = .stairs
      XCTAssertEqual(MeasureField.space(.stairs), [.stairsWidth, .stairsHeadroom, .stairsRise, .stairsGoing])
      for (field, low, high): (MeasureField, Int, Int) in [
        (.stairsWidth, 1, 1000), (.stairsHeadroom, 1, 1000), (.stairsRise, 10, 30), (.stairsGoing, 15, 40)
      ] {
        for bound in [low, high] {
          m.edit(field, text: "\(bound) cm")
          XCTAssertEqual(m.inputs[field]?.cm, Float(bound))
          XCTAssertNotNil(m.stairsVerdict)
        }
        let saved = m.restoredStairs
        for bad in ["", "NaN", "1.2.3", "\(low - 1) cm", "\(high + 1) cm"] {
          m.edit(field, text: bad)
          XCTAssertEqual(m.inputs[field]?.text, bad)
          XCTAssertNil(m.inputs[field]?.cm)
          XCTAssertNil(m.verdict)
          XCTAssertEqual(m.restoredStairs, saved)
        }
        m.edit(field, text: "\(low) cm")
      }
      m.edit(.stairsRise, text: unit == .cm ? "12,7" : "5")
      XCTAssertEqual(m.inputs[.stairsRise]?.cm, 12.7)
      XCTAssertEqual(MeasureField.stairsRise.stepRangeText(in: unit), unit == .cm ? "10–30 cm" : "4–11.8 in")
      XCTAssertEqual(MeasureField.stairsGoing.stepRangeText(in: unit), unit == .cm ? "15–40 cm" : "6–15.7 in")
      XCTAssertEqual(MeasureField.tape(of: .stairs), [.stairsWidth, .stairsHeadroom])
      XCTAssertNil(MeasureField.opening(of: .stairs))
    }
  }

  // Android StairFieldsTest: rounded display values are never reparsed as keyboard input.
  func testMinimumStepsStayValidWhenShownInInchesAndRestored() {
    var m = CheckViewModel()
    m.space = .stairs
    for field in MeasureField.object { m.edit(field, text: "40") }
    m.edit(.stairsRise, text: "10")
    m.edit(.stairsGoing, text: "15")
    m.setUnit(.inch)
    for restored in [false, true] {
      if restored { m.restoreStairs(m.stairMeasurements) }
      XCTAssertEqual(m.inputs[.stairsRise]?.text, "3.9")
      XCTAssertEqual(m.inputs[.stairsGoing]?.text, "5.9")
      XCTAssertEqual(m.inputs[.stairsRise]?.cm, 10)
      XCTAssertEqual(m.inputs[.stairsGoing]?.cm, 15)
      XCTAssertEqual(m.verdict?.tone, .fits)
    }
    m.edit(.stairsGoing, text: "5.9")
    XCTAssertNil(m.verdict)
    m.setStairsTurn(true)
    XCTAssertEqual(m.restoredStairs.stairs.goingCm, 15)
    XCTAssertTrue(m.restoredStairs.stairs.turn)
    XCTAssertNil(m.verdict)
    m.space = .door
    m.space = .stairs
    XCTAssertEqual(m.verdict?.tone, .fits)
  }

  func testFlightAndLandingVerdictsUseTheActiveObjectInBothUnits() throws {
    for unit in LengthUnit.allCases {
      var m = CheckViewModel(unit: unit)
      m.space = .stairs
      for (field, cm) in zip(MeasureField.object, [Float(220), 95, 85]) { m.setCm(field, cm) }
      m.setCm(.stairsWidth, 90)
      m.setCm(.stairsHeadroom, 300)
      for turn in [false, true] {
        m.setStairsTurn(turn)
        let expected = checkStairs(try XCTUnwrap(m.object), m.restoredStairs.stairs)
        XCTAssertEqual(m.stairsVerdict, expected)
        XCTAssertEqual(m.verdict?.tone, turn ? .fails : .fits)
        XCTAssertEqual(m.verdict?.marginCm, expected.marginCm)
        XCTAssertEqual(m.verdict?.carry, expected.carry)
        XCTAssertEqual(expected.limit, turn ? .turn : .width)
      }
      m.edit(.objectHeight, text: "")
      XCTAssertNil(m.stairsVerdict)
    }
  }
}
