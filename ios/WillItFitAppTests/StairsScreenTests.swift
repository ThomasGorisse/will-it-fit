import XCTest
@testable import WillItFit
import WillItFitCore
import WillItFitAppModel

@MainActor final class StairsScreenTests: XCTestCase {
  func testConfirmingAValueSavesTheFlightAndInvalidDraftsNeverOverwriteIt() throws {
    for unit in LengthUnit.allCases {
      let suite = "StairsScreen-\(UUID().uuidString)"
      let defaults = try XCTUnwrap(UserDefaults(suiteName: suite))
      defer { defaults.removePersistentDomain(forName: suite) }
      let state = AppState(defaults: defaults)
      state.setUnit(unit)
      state.check.space = .stairs
      XCTAssertNotNil(state.exampleTitle)
      state.check.edit(.stairsWidth, text: try XCTUnwrap(state.check.inputs[.stairsWidth]?.text))
      XCTAssertNil(state.exampleTitle)
      state.check.edit(.stairsRise, text: "10 cm")
      state.check.edit(.stairsGoing, text: "15 cm")
      state.check.edit(.stairsRise, text: "")
      state.check.setStairsTurn(true)
      state.check.edit(.stairsHeadroom, text: "195 cm")
      XCTAssertNil(state.check.answer())

      let restored = AppState(defaults: defaults)
      XCTAssertEqual(restored.check.space, .stairs)
      XCTAssertEqual(restored.check.unit, unit)
      XCTAssertEqual(restored.check.restoredStairs.stairs, Stairs(widthCm: Stairs.typicalFor(unit).widthCm,
        headroomCm: 195, riseCm: 10, goingCm: 15, turn: true))
      XCTAssertNil(restored.exampleTitle)
      XCTAssertNotNil(restored.check.answer())
      restored.setUnit(.inch)
      XCTAssertEqual(restored.check.inputs[.stairsRise]?.text, "3.9")
      XCTAssertEqual(restored.check.inputs[.stairsGoing]?.text, "5.9")
      XCTAssertNotNil(restored.check.answer())
    }
  }

  func testRestoringPartialPreferencesUsesCurrentUnitFallbacksUntilEdited() throws {
    let suite = "PartialStairs-\(UUID().uuidString)"
    let defaults = try XCTUnwrap(UserDefaults(suiteName: suite))
    defer { defaults.removePersistentDomain(forName: suite) }
    defaults.set(["width": 65, "headroom": 190, "rise": Float.nan, "turn": true], forKey: "homeStairs")
    let state = AppState(defaults: defaults)
    state.check.space = .stairs
    for unit in LengthUnit.allCases {
      state.setUnit(unit)
      let typical = Stairs.typicalFor(unit)
      let expected = Stairs(widthCm: 65, headroomCm: 190, riseCm: typical.riseCm, goingCm: typical.goingCm, turn: true)
      XCTAssertNil(state.exampleTitle)
      XCTAssertEqual(state.check.restoredStairs.stairs, expected)
      XCTAssertEqual(AppState(defaults: defaults).check.restoredStairs.stairs, expected)
      XCTAssertNil(defaults.dictionary(forKey: "homeStairs")?["going"])
    }
  }

  func testMissesNameTheLimitingDimensionAndFitsUseTheCarryAndMargin() throws {
    for unit in LengthUnit.allCases {
      var m = CheckViewModel(unit: unit)
      m.space = .stairs
      for (field, cm) in zip(MeasureField.object, ["220 cm", "95 cm", "85 cm"]) { m.edit(field, text: cm) }
      m.edit(.stairsWidth, text: "80 cm")
      var answer = try XCTUnwrap(m.answer())
      XCTAssertEqual(answer.headline, "No, it won't go up the stairs")
      XCTAssertEqual(answer.detail, "\(formatMargin(-5, unit)) too wide for the stairs · on its back, turned")
      m.edit(.stairsWidth, text: "86 cm")
      XCTAssertEqual(m.answer()?.headline, "Yes, but the stairs are tight")
      m.edit(.stairsWidth, text: "90 cm")
      XCTAssertEqual(m.answer()?.headline, "Yes, it goes up the stairs")
      XCTAssertEqual(m.answer()?.detail, "\(formatMargin(5, unit)) to spare · on its back, turned")
      m.setStairsTurn(true)
      answer = try XCTUnwrap(m.answer())
      XCTAssertTrue(answer.detail.contains("too tall for the stair ceiling"))
      m.edit(.stairsHeadroom, text: "300 cm")
      XCTAssertTrue(try XCTUnwrap(m.answer()).detail.contains("too long for the landing turn"))
    }
  }

  func testSharedStairEditsStayInTheWorkingCopy() throws {
    let suite = "StairLink-\(UUID().uuidString)"
    let defaults = try XCTUnwrap(UserDefaults(suiteName: suite))
    defer { defaults.removePersistentDomain(forName: suite) }
    let state = AppState(defaults: defaults)
    state.check.edit(.stairsWidth, text: "71.2 cm")
    let original = state.check.restoredStairs
    state.receive(try XCTUnwrap(URL(string: SharedCheck.linkBase + "#o=70x70x70&stairs=65x190x10x15x1")))
    XCTAssertEqual(state.check.space, .stairs)
    state.check.edit(.stairsWidth, text: "84.1 cm")
    state.check.setStairsTurn(false)
    state.setUnit(.inch)
    XCTAssertEqual(state.check.inputs[.stairsRise]?.text, "3.9")
    XCTAssertEqual(state.check.inputs[.stairsWidth]?.cm, 84.1)
    state.path = []
    XCTAssertEqual(state.check.restoredStairs, original)
    XCTAssertEqual(AppState(defaults: defaults).check.restoredStairs, original)
  }
}
