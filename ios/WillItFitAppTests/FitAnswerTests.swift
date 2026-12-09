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
    XCTAssertEqual(answer.headline, "No, it won’t fit in the car boot")
    XCTAssertTrue(answer.detail.contains("too long for the car boot · "), answer.detail)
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

  func testTinyOversizeDoorShowsAtLeastATenthInEitherUnit() throws {
    for unit in LengthUnit.allCases {
      var vm = CheckViewModel(unit: unit)
      for field in MeasureField.object { vm.setCm(field, 80.01) }
      vm.setCm(.doorWidth, 80)
      let answer = try XCTUnwrap(vm.answer())
      XCTAssertEqual(answer.tone, .fails)
      XCTAssertTrue(answer.detail.hasPrefix("0.1 \(unit.symbol) too big"), answer.detail)
      XCTAssertEqual(vm.object?.widthCm, 80.01)
    }
  }

  func testCardURLPreservesTheCheckedSpaceIncludingImportedBootSizes() throws {
    let cube = Dimensions(widthCm: 80, depthCm: 80, heightCm: 80)
    let checks = [
      SharedCheck(dims: cube, space: .door, door: Door(widthCm: 75, heightCm: 200)),
      SharedCheck(dims: cube, space: .hall, hall: Hall(widthCm: 81, turnWidthCm: 90, ceilingCm: 210)),
      SharedCheck(dims: cube, space: .lift, lift: Lift(doorWidthCm: 79, doorHeightCm: 194,
        cabinWidthCm: 112, cabinDepthCm: 153, cabinHeightCm: 211)),
      SharedCheck(dims: cube, space: .boot, boot: Boot(openingWidthCm: 84, openingHeightCm: 76,
        lengthCm: 144, widthCm: 98, heightCm: 89, seatsDownLengthCm: 177), unit: .inch),
    ]
    for check in checks {
      var sender = CheckViewModel(unit: check.unit)
      sender.importCheck(check)
      let url = try XCTUnwrap(sender.answer()?.shareURL(unit: sender.unit))
      let reopened = try XCTUnwrap(SharedCheck.parse(url: url), url.absoluteString)
      XCTAssertEqual(reopened, check)
    }
  }

  func testEveryCarryHasAPhrase() {
    for carry in Carry.allCases { XCTAssertFalse(carry.phrase.isEmpty) }
  }
}
