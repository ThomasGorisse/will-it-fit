import Foundation
import XCTest

@testable import WillItFitCore

final class SharedCheckTest: XCTestCase {
  private let sofa = Preset.sofa3.dimensions

  // Kotlin: bootFoldedLengthRoundTripsWithoutChangingOldLinks
  func testBootFoldedLengthRoundTripsWithoutChangingOldLinks() {
    let check = SharedCheck(dims: D(160, 40, 50), space: .boot, boot: BootPreset.estate.boot)
    let parsed = SharedCheck.parse(check.query())!
    eq(check, parsed)
    XCTAssertTrue(checkCarBoot(parsed.dims, parsed.boot!).rearSeatsDown)
    for bad in ["NaN", "0", "1001", "180x190", "-5"] {
      let legacy = SharedCheck.parse("o=160x40x50&boot=108x80x103x104x68&bootDown=\(bad)")!
      eq(Boot.estate, legacy.boot)
    }
    XCTAssertNil(SharedCheck.parse("o=160x40x50&boot=108x80x103x104x68")!.boot!.seatsDownLengthCm)
  }

  // Kotlin: liftLinkRoundTripsAndRejectsInvalidCabins
  func testLiftLinkRoundTripsAndRejectsInvalidCabins() {
    let check = SharedCheck(dims: D(60, 60, 85), space: .lift, lift: .typical, unit: .inch)
    XCTAssertTrue(check.query().contains("lift=80x200x100x125x210"))
    let parsed = SharedCheck.parse(check.query())!
    eq(Space.lift, parsed.space)
    eq(Lift.typical, parsed.lift)
    eq(LengthUnit.inch, parsed.unit)
    for bad in ["0x200x100x125x210", "80x200x100x125", "80xNaNx100x125x210", "80x200x100x125x1001"]
    { XCTAssertNil(SharedCheck.parse("o=60x60x85&lift=\(bad)")!.lift) }
  }

  // Kotlin: doorRoundTrips
  func testDoorRoundTrips() {
    let check = SharedCheck(dims: sofa, space: .door, door: O(80, 204))
    eq("o=220x95x85&p=sofa3&door=80x204", check.query())
    let back = SharedCheck.parse(check.query())!
    eq(edit(check) { $0.dims.source = .typed }, back)
    eq(back.query(), check.query())
  }

  // Kotlin: linkIsOnTheSite
  func testLinkIsOnTheSite() {
    eq(
      "https://thomasgorisse.github.io/willitfit/check/#o=220x95x85&p=sofa3&door=80x204",
      SharedCheck(dims: sofa, space: .door, door: O(80, 204)).link())
  }

  // Kotlin: bootAndHallRoundTrip
  func testBootAndHallRoundTrip() {
    let boot = SharedCheck(dims: D(61, 59, 85), space: .boot, boot: .estate)
    eq("o=61x59x85&boot=108x80x103x104x68", boot.query())
    eq(boot, SharedCheck.parse(boot.query()))
    let hall = SharedCheck(dims: D(200, 90, 80), space: .hall, hall: .typical)
    eq(hall, SharedCheck.parse("#" + hall.query()))
  }

  // Kotlin: inchesTravelToTheTenth
  func testInchesTravelToTheTenth() {
    let check = SharedCheck(
      dims: Preset.sofa3.dimensionsIn(.inch), space: .hall, hall: .typicalInch, unit: .inch)
    eq("o=221x94x83.8&p=sofa3&hall=91.4x91.4x243.8&u=in", check.query())
    let back = SharedCheck.parse(check.query())!
    eq("sofa3", back.dims.presetId)
    eq(DimensionSource.typed, back.dims.source)
    eq(221, back.dims.widthCm)
    eq(83.8, back.dims.heightCm)
    eq(LengthUnit.inch, back.unit)
    eq(36, LengthUnit.inch.fromCm(back.hall!.widthCm), 0.05)
  }

  // Kotlin: typedSizesKeepNoPresetName
  func testTypedSizesKeepNoPresetName() {
    let back = SharedCheck.parse("o=200x90x80&p=sofa3&door=80x204")!
    XCTAssertNil(back.dims.presetId)
    eq(DimensionSource.typed, back.dims.source)
  }

  // Kotlin: presetSizesSentWithoutNameKeepTheirSizes
  func testPresetSizesSentWithoutNameKeepTheirSizes() {
    let back = SharedCheck.parse("o=60x60x85&boot=108x80x103x104x68")!
    eq("washer", back.dims.presetId)
    eq(DimensionSource.typed, back.dims.source)
    eq(60, back.dims.widthCm)
  }

  // Kotlin: readsPlayReferrerNextToUtm
  func testReadsPlayReferrerNextToUtm() {
    let back = SharedCheck.parse("utm_source=share&o=220x95x85&door=80x204")!
    eq(Space.door, back.space)
    eq(80, back.door!.widthCm)
  }

  // Kotlin: objectAloneStillOpens
  func testObjectAloneStillOpens() {
    let back = SharedCheck.parse("o=220x95x85&door=80")!
    XCTAssertNil(back.space)
    eq(220, back.dims.widthCm)
  }

  // Kotlin: refusesWhatIsNotACheck
  func testRefusesWhatIsNotACheck() {
    let invalid: [String?] = [
      nil, "", "utm_source=share", "o=220x95", "o=0x95x85", "o=220x95x9999", "o=-1x2x3",
      "o=1e3x2x3", "o=NaNx2x3", "o=%ZZ", "o=" + String(repeating: "1", count: 600),
    ]
    for q in invalid { XCTAssertNil(SharedCheck.parse(q), q ?? "nil") }
  }

}
