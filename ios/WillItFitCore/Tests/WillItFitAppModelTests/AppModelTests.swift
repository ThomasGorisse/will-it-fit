import Foundation
import XCTest
import WillItFitCore
@testable import WillItFitAppModel

final class AppModelTests: XCTestCase {
  func testInvalidSharedLiftIsDiscardedAsAWholeBeforeImport() throws {
    for unit in LengthUnit.allCases {
      for bad in ["0x205x111x142x223", "82x0x111x142x223", "82x205x0x142x223",
                  "82x205x111x0x223", "82x205x111x142x0", "82x205x111x142x1001",
                  "82xNaNx111x142x223", "82x205x111x142"] {
        var recipient = CheckViewModel(unit: unit)
        for (index, field) in MeasureField.space(.lift).enumerated() {
          recipient.setCm(field, Float(300 + index))
        }
        recipient.space = .lift
        let before = recipient.inputs
        let shared = try XCTUnwrap(SharedCheck.parse("o=60x60x85&lift=\(bad)"))
        XCTAssertNil(shared.space, bad)
        XCTAssertNil(shared.lift, bad)
        recipient.importCheck(shared)
        XCTAssertTrue(recipient.needsSpaceChoice)
        XCTAssertNil(recipient.verdict)
        recipient.space = .door
        XCTAssertEqual(recipient.object, shared.dims)
        for field in MeasureField.allCases where !MeasureField.object.contains(field) {
          XCTAssertEqual(recipient.inputs[field], before[field], "\(bad)/\(field)")
        }
        XCTAssertEqual(recipient.verdict?.marginCm,
          checkDoor(shared.dims, Door(widthCm: before[.doorWidth]!.cm!, heightCm: before[.doorHeight]!.cm!)).marginCm)
      }
    }
  }

  func testSharedChecksImportEverySupportedSpaceAndKeepCanonicalSizes() throws {
    for unit in LengthUnit.allCases {
      for query in ["o=60x60x85&door=82x205", "o=60x60x85&hall=80x140x240",
                    "o=60x60x85&lift=82x205x110x140x220",
                    "o=160x40x50&boot=108x80x103x104x68&bootDown=180"] {
        let shared = try XCTUnwrap(SharedCheck.parse(query))
        var model = CheckViewModel(unit: unit)
        model.importCheck(shared)
        XCTAssertEqual(model.space, shared.space)
        XCTAssertEqual(model.unit, unit)
        XCTAssertEqual(model.object, shared.dims)
        if let door = shared.door {
          XCTAssertEqual(model.inputs[.doorWidth]?.cm, door.widthCm)
          XCTAssertEqual(model.inputs[.doorHeight]?.cm, door.heightCm)
          XCTAssertEqual(model.verdict?.marginCm, checkDoor(shared.dims, door).marginCm)
        }
        if let hall = shared.hall {
          XCTAssertEqual(model.inputs[.hallWidth]?.cm, hall.widthCm)
          XCTAssertEqual(model.inputs[.hallTurn]?.cm, hall.turnWidthCm)
          XCTAssertEqual(model.inputs[.hallHeight]?.cm, hall.ceilingCm)
          XCTAssertEqual(model.verdict?.marginCm, checkHall(shared.dims, hall).marginCm)
        }
        if let lift = shared.lift {
          XCTAssertEqual(model.inputs[.liftDoorWidth]?.cm, lift.doorWidthCm)
          XCTAssertEqual(model.inputs[.liftDoorHeight]?.cm, lift.doorHeightCm)
          XCTAssertEqual(model.inputs[.liftWidth]?.cm, lift.cabinWidthCm)
          XCTAssertEqual(model.inputs[.liftDepth]?.cm, lift.cabinDepthCm)
          XCTAssertEqual(model.inputs[.liftHeight]?.cm, lift.cabinHeightCm)
          XCTAssertEqual(model.verdict?.marginCm, checkLift(shared.dims, lift).marginCm)
        }
        if let boot = shared.boot {
          XCTAssertEqual(model.boot, boot)
          XCTAssertEqual(model.verdict?.marginCm, checkCarBoot(shared.dims, boot).marginCm)
          model.car = .clio
          XCTAssertNil(model.importedBoot)
          XCTAssertEqual(model.boot, BootPreset.clio.boot)
        }
      }
    }
    var model = CheckViewModel()
    let shared = try XCTUnwrap(SharedCheck.parse("o=221x94x83.8&p=sofa3&hall=91.4x91.4x243.8&u=in"))
    model.importCheck(shared)
    XCTAssertNil(model.preset)
    XCTAssertEqual(model.object, shared.dims)
    model.setUnit(.inch); model.setUnit(.cm)
    XCTAssertEqual(model.object, shared.dims)
    XCTAssertEqual(model.inputs[.hallWidth]?.cm, 91.4)
  }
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
    model.setCm(.liftDoorHeight, 200)
    model.setCm(.liftWidth, 205)
    model.setCm(.liftDepth, 90)
    model.setCm(.liftHeight, 220)
    XCTAssertEqual(model.verdict?.tone, .checkEntry)
    model.setUnit(.cm)
    XCTAssertEqual(model.inputs[.objectWidth]?.text, "200")
    XCTAssertEqual(model.verdict?.tone, .checkEntry)
  }
  func testInitialHallAndCabinMatchAndroidInBothUnits() {
    for unit in LengthUnit.allCases {
      var model = CheckViewModel(unit: unit)
      let hall: [Float] = unit == .cm ? [90, 90, 240] : [36, 36, 96]
      let lift: [Float] = unit == .cm ? [80, 200, 100, 125, 210] : [36, 84, 51, 80, 96]
      for (space, sizes) in [(Space.hall, hall), (.lift, lift)] {
        for (field, size) in zip(MeasureField.space(space), sizes) {
          XCTAssertEqual(model.inputs[field]?.cm, unit.toCm(size))
        }
      }
      model.space = .hall
      for field in MeasureField.object { model.setCm(field, 92) }
      XCTAssertEqual(model.verdict?.marginCm, unit.toCm(hall[0]) - 92)
    }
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
      case .hall: expected = checkHall(object, .typical).marginCm
      case .lift: expected = checkLift(object, .typical).marginCm
      case .stairs: expected = checkStairs(object, .typical).marginCm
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
  func testInchesOpenOnWholeInchesLikeAndroid() {
    let model = CheckViewModel(unit: .inch)
    let shown = MeasureField.allCases.compactMap { model.inputs[$0]?.text }
    XCTAssertFalse(shown.isEmpty)
    for text in shown { XCTAssertFalse(text.contains("."), text) }
    XCTAssertEqual(formatDimensions(model.object!, .inch), "87 × 37 × 33 in")
    XCTAssertEqual(model.inputs[.doorWidth]?.text, "30")
    XCTAssertEqual(model.inputs[.doorHeight]?.text, "80")
  }
  func testSwitchingUnitsMovesOnlyTheCatalogueItemAndUntouchedTypicals() throws {
    var model = CheckViewModel()
    model.edit(.doorWidth, text: "95")
    model.setUnit(.inch)
    XCTAssertEqual(model.inputs[.doorWidth]?.text, "37.4")
    XCTAssertEqual(model.inputs[.doorHeight]?.text, "78.7")
    XCTAssertEqual(formatDimensions(model.object!, .inch), "87 × 37 × 33 in")
    model.followTypical(.door, from: .cm)
    XCTAssertEqual(try XCTUnwrap(model.inputs[.doorWidth]?.cm), 95)
    model.followTypical(.hall, from: .cm)
    XCTAssertEqual(model.inputs[.hallWidth]?.text, "36")
    model.setUnit(.cm)
    model.followTypical(.hall, from: .inch)
    XCTAssertEqual(model.inputs[.hallWidth]?.text, "90")
    XCTAssertEqual(model.inputs[.objectDepth]?.text, "95")
    XCTAssertEqual(try XCTUnwrap(model.inputs[.doorWidth]?.cm), 95)
  }
  func testAPresetPickedInInchesIsWholeInches() {
    var model = CheckViewModel(unit: .inch)
    for p in Preset.allCases {
      model.select(p)
      for f in MeasureField.object { XCTAssertFalse(model.inputs[f]!.text.contains("."), p.id) }
    }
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
