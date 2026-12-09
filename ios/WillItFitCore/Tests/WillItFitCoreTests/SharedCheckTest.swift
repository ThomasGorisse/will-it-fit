import Foundation
import XCTest

@testable import WillItFitCore

final class SharedCheckTest: XCTestCase {
  private let sofa = Preset.sofa3.dimensions

  func testAndroid360And361URLsUseTheSameParameterParser() throws {
    // Literal Android wire formats: legacy boot links and the optional folded-seat extension.
    let washer = D(60, 60, 85, .typed, "washer")
    let folded = Boot(openingWidthCm: 108, openingHeightCm: 80, lengthCm: 103,
      widthCm: 104, heightCm: 68, seatsDownLengthCm: 180)
    let cases: [(String, SharedCheck)] = [
      ("o=220x95x85&p=sofa3&door=80x204",
        SharedCheck(dims: D(220, 95, 85, .typed, "sofa3"), space: .door, door: O(80, 204))),
      ("o=160x40x50&boot=108x80x103x104x68",
        SharedCheck(dims: D(160, 40, 50), space: .boot, boot: .estate)),
      ("o=160x40x50&boot=108x80x103x104x68&bootDown=180",
        SharedCheck(dims: D(160, 40, 50), space: .boot, boot: folded)),
      ("o=221x94x83.8&p=sofa3&hall=91.4x91.4x243.8&u=in",
        SharedCheck(dims: D(221, 94, 83.8, .typed, "sofa3"), space: .hall,
          hall: Hall(widthCm: 91.4, turnWidthCm: 91.4, ceilingCm: 243.8), unit: .inch)),
      ("o=60x60x85&lift=80x200x100x125x210", SharedCheck(dims: washer, space: .lift, lift: .typical)),
      ("o=60x60x85&lift=0x200x100x125x210", SharedCheck(dims: washer)),
      ("o=220x95x85&door=80", SharedCheck(dims: D(220, 95, 85, .typed, "sofa3"))),
      ("o=1x2x3&o=4x5x6&door=80x204", SharedCheck(dims: D(4, 5, 6), space: .door, door: O(80, 204))),
      ("utm_source=share&o=60%78%36%30x85&door=80x204", SharedCheck(dims: washer, space: .door, door: O(80, 204))),
      ("o=60x60x85&stairs=80x200x18x25x0", SharedCheck(dims: washer, space: .stairs, stairs: .typical)),
    ]
    for (query, expected) in cases {
      for path in ["/willitfit/check", "/willitfit/check/"] {
        for separator in ["#", "?"] {
          let url = try XCTUnwrap(URL(string: "https://\(SharedCheck.host)\(path)\(separator)\(query)"))
          let parsed = try XCTUnwrap(SharedCheck.parse(url: url))
          XCTAssertEqual(parsed, expected, url.absoluteString)
          if let boot = parsed.boot {
            let verdict = checkCarBoot(parsed.dims, boot)
            XCTAssertEqual(verdict.fits, expected.boot?.seatsDownLengthCm == 180)
            XCTAssertEqual(verdict.rearSeatsDown, verdict.fits)
          }
        }
      }
    }
  }

  func testAndroidURLsRejectInvalidObjectsAndUnrelatedOrigins() throws {
    for query in ["", "utm_source=share", "o=220x95", "o=0x95x85", "o=220x95x9999",
                  "o=-1x2x3", "o=1e3x2x3", "o=NaNx2x3", "o=" + String(repeating: "1", count: 600)] {
      XCTAssertNil(SharedCheck.parse(url: try XCTUnwrap(URL(string: SharedCheck.linkBase + "#" + query))))
    }
    for base in ["http://thomasgorisse.github.io/willitfit/check/",
                 "https://evil.example/willitfit/check/", "https://thomasgorisse.github.io/other/",
                 "https://user@thomasgorisse.github.io/willitfit/check/",
                 "https://thomasgorisse.github.io:444/willitfit/check/"] {
      XCTAssertNil(SharedCheck.parse(url: try XCTUnwrap(URL(string: base + "#o=1x2x3"))))
    }
    // Android prefers the fragment over the query, even when the fragment is invalid.
    XCTAssertNil(SharedCheck.parse(url: try XCTUnwrap(URL(string: SharedCheck.linkBase + "?o=1x2x3#o=bad"))))
  }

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

  func testExactContactAndInchLinksMatchAndroid() throws {
    let legacy = "o=80x80x80&door=80x200"
    let androidContactLinks: [(Float, String)] = [
      (79.9996, "o=80x80x80&door=80x200&exact=o:79.9996x79.9996x79.9996"),
      (80, legacy),
      (80.0004, "o=80x80x80&door=80x200&exact=o:80.0004x80.0004x80.0004"),
    ]
    for (size, android) in androidContactLinks {
      let check = SharedCheck(dims: D(size, size, size), space: .door, door: O(80, 200))
      XCTAssertEqual(check.query(), android)
      let received = try XCTUnwrap(SharedCheck.parse(android))
      XCTAssertEqual(received.dims, check.dims)
      XCTAssertEqual(checkDoor(received.dims, try XCTUnwrap(received.door)).marginCm, 80 - size)
    }
    for width in [LengthUnit.inch.toCm(33.5), 85.090004] {
      let check = SharedCheck(dims: D(width, width, width), space: .door, door: O(width, 200), unit: .inch)
      let received = try XCTUnwrap(SharedCheck.parse(check.query()))
      XCTAssertEqual(received, check)
      XCTAssertEqual(checkDoor(received.dims, try XCTUnwrap(received.door)).marginCm, 0)
    }
    let inchLink = "o=85.09x85.09x85.09&door=85.09x200&exact=o:85.090004x85.090004x85.090004~door:85.090004x200.0&u=in"
    let inchCheck = SharedCheck(dims: D(85.090004, 85.090004, 85.090004), space: .door,
      door: O(85.090004, 200), unit: .inch)
    XCTAssertEqual(inchCheck.query(), inchLink)
    XCTAssertEqual(SharedCheck.parse(inchLink), inchCheck)
    for bad in ["o:90x90x90", "door:NaNx200", "o:80x80", "unknown:80", "o:80x80x80~o:80x80x80",
                "o:80.0004x80x80~bootDown:180", "o:80.0004x80x80~", "o:0x80x80"] {
      XCTAssertEqual(SharedCheck.parse(legacy + "&exact=" + bad), SharedCheck.parse(legacy))
    }
  }

  func testInchesKeepTheirCanonicalSizes() {
    let check = SharedCheck(
      dims: Preset.sofa3.dimensionsIn(.inch), space: .hall, hall: .typicalInch, unit: .inch)
    XCTAssertTrue(check.query().hasPrefix("o=220.98x93.98x83.82&p=sofa3&hall=91.44x91.44x243.84"))
    let back = SharedCheck.parse(check.query())!
    eq("sofa3", back.dims.presetId)
    eq(DimensionSource.typed, back.dims.source)
    eq(check.dims.widthCm, back.dims.widthCm)
    eq(check.dims.heightCm, back.dims.heightCm)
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
