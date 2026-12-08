import Foundation
import XCTest
import WillItFitCore
@testable import WillItFitAppModel

final class AppModelTests: XCTestCase {
  func testVerdictMappingAndTightBoundary() {
    XCTAssertEqual(VerdictPresentation(fits: true, marginCm: 2, carry: .upright, detail: "").tone, .fits)
    XCTAssertEqual(VerdictPresentation(fits: true, marginCm: 0, carry: .upright, detail: "").tone, .tight)
    XCTAssertEqual(VerdictPresentation(fits: false, marginCm: -1, carry: .upright, detail: "").tone, .fails)
  }
  func testLiftEntryHeadlineSurvivesAUnitSwitch() {
    var model = CheckViewModel(unit: .inch)
    model.space = .lift
    model.edit(.objectWidth, text: "200 cm")
    model.setCm(.objectDepth, 78)
    model.setCm(.objectHeight, 190)
    model.setCm(.liftDoorWidth, 82)
    model.setCm(.liftWidth, 205)
    model.setCm(.liftDepth, 90)
    XCTAssertEqual(model.verdict?.tone, .checkEntry)
    model.setUnit(.cm)
    XCTAssertEqual(model.inputs[.objectWidth]?.text, "200")
    XCTAssertEqual(model.verdict?.tone, .checkEntry)
  }
  func testEverySpaceUsesCoreVerdict() throws {
    var model = CheckViewModel()
    model.select(.washer)
    let object = try XCTUnwrap(model.object)
    for space in Space.allCases {
      model.space = space
      let actual = try XCTUnwrap(model.verdict)
      let expected: Float
      switch space {
      case .door: expected = checkDoor(object, .typical).marginCm
      case .hall: expected = checkHall(object, Hall(widthCm: 100, turnWidthCm: 100, ceilingCm: 240)).marginCm
      case .lift: expected = checkLift(object, Lift(doorWidthCm: 80, doorHeightCm: 200, cabinWidthCm: 110, cabinDepthCm: 140, cabinHeightCm: 220)).marginCm
      case .boot: expected = checkCarBoot(object, BootPreset.estate.boot).marginCm
      }
      XCTAssertEqual(actual.marginCm, expected, space.title)
    }
  }
  func testUnitToggleNeverRoundsCanonicalMeasurements() throws {
    var model = CheckViewModel()
    model.edit(.objectWidth, text: "170.123")
    let before = model.object
    for _ in 0..<100 { model.setUnit(.inch); model.setUnit(.cm) }
    XCTAssertEqual(model.object, before)
    model.setUnit(.inch)
    model.edit(.objectWidth, text: "10")
    XCTAssertEqual(try XCTUnwrap(model.object).widthCm, 25.4, accuracy: 0.0001)
  }
  func testGeneratedInchFieldsAreWholeWithoutRoundingCentimetres() {
    let examples: [(Float, String)] = [(95, "37"), (200, "79"), (2.54, "1")]
    for (cm, text) in examples {
      let input = LengthInput(cm: cm, unit: .inch)
      XCTAssertEqual(input.text, text)
      XCTAssertEqual(input.cm, cm)
    }
    var input = LengthInput(cm: 95.3, unit: .cm)
    XCTAssertEqual(input.text, "95.3")
    for _ in 0..<100 {
      input.displayUnit(.inch)
      XCTAssertEqual(input.text, "38")
      input.displayUnit(.cm)
    }
    XCTAssertEqual(input.cm, 95.3)
  }
  func testTypedFractionalInchesStayExactlyAsEntered() throws {
    var input = LengthInput(cm: 95, unit: .inch)
    input.edit("37.4", unit: .inch)
    XCTAssertEqual(input.text, "37.4")
    XCTAssertEqual(try XCTUnwrap(input.cm), 37.4 * 2.54, accuracy: 0.0001)
    input.displayUnit(.cm)
    input.displayUnit(.inch)
    XCTAssertEqual(input.text, "37.4")
    input.edit("37,4", unit: .inch)
    XCTAssertEqual(input.text, "37,4")
    XCTAssertEqual(try XCTUnwrap(input.cm), 37.4 * 2.54, accuracy: 0.0001)
    input.displayUnit(.cm)
    input.displayUnit(.inch)
    XCTAssertEqual(input.text, "37,4")
    input.edit("", unit: .inch)
    input.displayUnit(.cm)
    XCTAssertEqual(input.text, "")
    XCTAssertNil(input.cm)
  }
  func testInvalidInputSuppressesVerdictAndSurvivesUnitChange() {
    var model = CheckViewModel()
    model.edit(.doorWidth, text: "")
    XCTAssertNil(model.verdict)
    model.setUnit(.inch)
    XCTAssertNil(model.verdict)
    model.edit(.doorWidth, text: "30")
    XCTAssertNotNil(model.verdict)
    model.edit(.objectWidth, text: "1001")
    XCTAssertNil(model.object)
    XCTAssertNil(model.verdict)
  }
  func testPresetImportAndMeasuredValues() throws {
    var model = CheckViewModel()
    model.select(.washer)
    XCTAssertEqual(model.object?.widthCm, 60)
    model.importItem(SellerItem(dimensions: Dimensions(widthCm: 20, depthCm: 30, heightCm: 40), name: "Desk"))
    XCTAssertEqual(model.name, "Desk")
    XCTAssertNil(model.preset)
    model.setCm(.doorWidth, 91.2)
    XCTAssertEqual(model.inputs[.doorWidth]?.cm, 91.2)
    model.setCm(.doorWidth, .nan)
    XCTAssertEqual(model.inputs[.doorWidth]?.cm, 91.2)
    XCTAssertEqual(SellerItem.parse(url: try XCTUnwrap(model.sellerURL))?.name, "Desk")
  }
  func testTwentyNamedCars() {
    XCTAssertEqual(BootPreset.vehicles.count, 20)
    XCTAssertEqual(Set(BootPreset.vehicles.map(\.title)).count, 20)
  }
  func testFreeAndPaidGatesMirrorAndroidPolicy() {
    let free = PassEntitlement()
    let now = Date(timeIntervalSince1970: 1000)
    for feature in [PassFeature.door, .doorTape, .roomScan, .share] { XCTAssertTrue(free.allows(feature, at: now)) }
    for feature in [PassFeature.hall, .lift, .boot, .hallTape] { XCTAssertFalse(free.allows(feature, at: now)) }
    let paid = PassEntitlement(lifetime: true)
    for feature in PassFeature.allCases { XCTAssertTrue(paid.allows(feature, at: now)) }
  }
  func testSevenDayExpiryAndRefunds() {
    let start = Date(timeIntervalSince1970: 1000)
    let pass = PassEntitlement(evidence: [PurchaseEvidence(productID: PassProduct.sevenDays, purchasedAt: start)])
    XCTAssertTrue(pass.isActive(at: start.addingTimeInterval(604799)))
    XCTAssertFalse(pass.isActive(at: start.addingTimeInterval(604800)))
    let refunded = PassEntitlement(evidence: [PurchaseEvidence(productID: PassProduct.lifetime, purchasedAt: start, revoked: true)])
    XCTAssertFalse(refunded.isActive(at: start))
    let lifetime = PassEntitlement(evidence: [PurchaseEvidence(productID: PassProduct.lifetime, purchasedAt: start)])
    XCTAssertTrue(lifetime.isActive(at: start.addingTimeInterval(999999999)))
    let unknown = PassEntitlement(evidence: [PurchaseEvidence(productID: "unrelated", purchasedAt: start)])
    XCTAssertFalse(unknown.isActive(at: start))
  }
  func testRepurchaseExtendsPassWithoutStacking() {
    let start = Date(timeIntervalSince1970: 1000)
    let pass = PassEntitlement(evidence: [
      PurchaseEvidence(productID: PassProduct.sevenDays, purchasedAt: start),
      PurchaseEvidence(productID: PassProduct.sevenDays, purchasedAt: start.addingTimeInterval(300000))])
    XCTAssertEqual(pass.expiresAt, start.addingTimeInterval(904800))
  }
}
