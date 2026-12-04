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
    guard case .door = answer.stage else { return XCTFail("a door stage") }
    XCTAssertNil(answer.hall)
  }

  func testWardrobeMakesTheTurnWithTheCeilingAsLimit() throws {
    let answer = try XCTUnwrap(model(.wardrobe, .hall).answer())
    XCTAssertEqual(answer.tone, .fits)
    XCTAssertEqual(answer.headline, "Yes, it makes the turn")
    XCTAssertTrue(answer.detail.contains("to spare · ceiling · "), answer.detail)
    XCTAssertNil(answer.stage)
    XCTAssertNotNil(answer.hall)
  }

  func testWardrobeIsTooLongForAnOctaviaBoot() throws {
    let answer = try XCTUnwrap(model(.wardrobe, .boot, car: .octavia).answer())
    XCTAssertEqual(answer.tone, .fails)
    XCTAssertEqual(answer.headline, "No, it won’t fit in the boot")
    XCTAssertTrue(answer.detail.contains("too long for the boot · "), answer.detail)
    guard case .boot = answer.stage else { return XCTFail("a boot stage") }
  }

  func testFridgeRidesTheDefaultLift() throws {
    let answer = try XCTUnwrap(model(.fridge, .lift).answer())
    XCTAssertEqual(answer.tone, .fits)
    XCTAssertEqual(answer.headline, "Yes, it fits in the lift")
    XCTAssertTrue(answer.detail.contains("to spare · "), answer.detail)
    guard case .lift = answer.stage else { return XCTFail("a lift stage") }
  }

  func testNoAnswerWithoutTheSpaceSizes() {
    var vm = model(.wardrobe, .door)
    vm.edit(.doorWidth, text: "")
    XCTAssertNil(vm.answer())
  }

  func testVerdictGlyphsDistinguishSuccessWarningAndFailure() {
    XCTAssertEqual(VerdictTone.fits.symbol, "checkmark.circle")
    XCTAssertEqual(VerdictTone.tight.symbol, "exclamationmark.triangle")
    XCTAssertEqual(VerdictTone.checkEntry.symbol, VerdictTone.tight.symbol)
    XCTAssertEqual(VerdictTone.fails.symbol, "xmark.circle")
  }

  func testEveryCarryHasAPhrase() {
    for carry in Carry.allCases { XCTAssertFalse(carry.phrase.isEmpty) }
  }
}
