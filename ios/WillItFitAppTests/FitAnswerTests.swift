import XCTest
@testable import WillItFit
import WillItFitCore
import WillItFitAppModel

/// The answer the fit screen shows, worded as on Android, and what the stage draws for it.
final class FitAnswerTests: XCTestCase {
  private func model(_ preset: Preset, _ space: Space, car: BootPreset = .estate) -> CheckViewModel {
    var vm = CheckViewModel()
    vm.select(preset)
    vm.space = space
    vm.car = car
    return vm
  }

  func testThreeSeatSofaStopsAtA78cmDoor() throws {
    let answer = try XCTUnwrap(model(.sofa3, .door).answer())
    XCTAssertEqual(answer.tone, .fails)
    XCTAssertEqual(answer.headline, "No, it won’t go through")
    XCTAssertTrue(answer.detail.contains("too big · "), answer.detail)
    let example = try XCTUnwrap(model(.sofa3, .door).answer(isExample: true))
    XCTAssertEqual(example.headline, answer.headline)
    XCTAssertEqual(example.detail, answer.detail)
    guard case let .door(_, _, verdict, miss) = answer.stage,
          case let .door(_, _, exampleVerdict, exampleMiss) = example.stage else { return XCTFail("a door stage") }
    XCTAssertEqual(exampleVerdict, verdict)
    XCTAssertTrue(miss)
    XCTAssertFalse(exampleMiss)
    XCTAssertNil(answer.hall)
  }

  func testWardrobeMakesTheTurnWithTheCeilingAsLimit() throws {
    var vm = model(.wardrobe, .hall)
    vm.setCm(.hallHeight, 225) // The 201 cm wardrobe clears the ceiling by less than the 90 cm hall width.
    let answer = try XCTUnwrap(vm.answer())
    XCTAssertEqual(answer.tone, .fits)
    XCTAssertEqual(answer.headline, "Yes, it makes the turn")
    XCTAssertTrue(answer.detail.contains("to spare · ceiling · "), answer.detail)
    XCTAssertNil(answer.stage)
    XCTAssertNotNil(answer.hall)
  }

  func testWardrobeIsTooLongForAnOctaviaBoot() throws {
    let answer = try XCTUnwrap(model(.wardrobe, .boot, car: .octavia).answer())
    XCTAssertEqual(answer.tone, .fails)
    XCTAssertEqual(answer.headline, "No, it won’t fit in the car trunk")
    XCTAssertTrue(answer.detail.contains("too long for the car trunk · "), answer.detail)
    guard case .boot = answer.stage else { return XCTFail("a boot stage") }
  }

  func testFridgeRidesTheDefaultLift() throws {
    let answer = try XCTUnwrap(model(.fridge, .lift).answer())
    XCTAssertEqual(answer.tone, .fits)
    XCTAssertEqual(answer.headline, "Yes, it fits in the elevator")
    XCTAssertTrue(answer.detail.contains("to spare · "), answer.detail)
    guard case .lift = answer.stage else { return XCTFail("a lift stage") }
  }

  func testClearingAnyRequiredSpaceFieldHidesTheAnswerUntilRestored() {
    for space in Space.allCases {
      for field in MeasureField.space(space) {
        var vm = model(.wardrobe, space)
        let before = vm.answer()
        XCTAssertNotNil(before)
        let original = vm.inputs[field]
        vm.edit(field, text: "")
        XCTAssertNil(vm.answer())
        XCTAssertNil(vm.verdict)
        vm.edit(field, text: original?.text ?? "")
        XCTAssertEqual(vm.answer()?.headline, before?.headline)
        XCTAssertEqual(vm.answer()?.detail, before?.detail)
      }
    }
  }

  func testVerdictGlyphsDistinguishSuccessWarningAndFailure() {
    XCTAssertEqual(VerdictTone.fits.symbol, "checkmark.circle")
    XCTAssertEqual(VerdictTone.tight.symbol, "exclamationmark.triangle")
    XCTAssertEqual(VerdictTone.checkEntry.symbol, VerdictTone.tight.symbol)
    XCTAssertEqual(VerdictTone.fails.symbol, "xmark.circle")
  }

  func testFourMillimetresTooWideNeverReadsZeroCentimetres() throws {
    var vm = CheckViewModel(unit: .cm)
    vm.setCm(.objectWidth, 78.4)
    vm.setCm(.objectDepth, 80)
    vm.setCm(.objectHeight, 210)
    vm.setCm(.doorWidth, 78)
    vm.setCm(.doorHeight, 200)
    let answer = try XCTUnwrap(vm.answer())
    XCTAssertEqual(answer.tone, .fails)
    XCTAssertEqual(answer.headline, "No, it won’t go through")
    XCTAssertTrue(answer.detail.hasPrefix("0.4 cm too big · "), answer.detail)
  }

  func testTinyOversizeDoorShowsLessThanATenthInEitherUnit() throws {
    for unit in LengthUnit.allCases {
      var vm = CheckViewModel(unit: unit)
      for field in MeasureField.object { vm.setCm(field, 80.01) }
      vm.setCm(.doorWidth, 80)
      let answer = try XCTUnwrap(vm.answer())
      XCTAssertEqual(answer.tone, .fails)
      // 0.01 cm over: never "0", and not "0.1", ten times what it is.
      XCTAssertTrue(answer.detail.hasPrefix("< 0.1 \(unit.symbol) too big"), answer.detail)
      XCTAssertEqual(vm.object?.widthCm, 80.01)
    }
  }

  func testEveryCarryHasAPhrase() {
    for carry in Carry.allCases { XCTAssertFalse(carry.phrase.isEmpty) }
  }
}
