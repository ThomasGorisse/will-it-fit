import Foundation
import XCTest

@testable import WillItFitCore

final class BootCheckTest: XCTestCase {

  // Kotlin: a small box fits the example boot
  func testASmallBoxFitsTheExampleBoot() {
    let v = checkBoot(D(50, 40, 30), .estate)
    XCTAssertTrue(v.fits)
    eq(Carry.upright, v.carry)
    eq(38, v.marginCm, 0.001)
    eq(BootLimit.height, v.limit)
    XCTAssertFalse(v.isTight)
  }

  // Kotlin: each deciding side is named on a miss
  func testEachDecidingSideIsNamedOnAMiss() {
    let roomy = B(100, 100, 100, 100, 100)
    let cases: [(Boot, BootLimit)] = [
      (edit(roomy) { $0.openingWidthCm = 56 }, .openingWidth),
      (edit(roomy) { $0.openingHeightCm = 56 }, .openingHeight),
      (edit(roomy) { $0.lengthCm = 56 }, .length), (edit(roomy) { $0.widthCm = 56 }, .width),
      (edit(roomy) { $0.heightCm = 56 }, .height),
    ]
    for (boot, limit) in cases {
      let v = checkBoot(D(60, 60, 60), boot)
      XCTAssertFalse(v.fits)
      eq(limit, v.limit)
      eq(-4, v.marginCm, 0.001)
    }
  }

  // Kotlin: largest margin wins even when upright fits
  func testLargestMarginWinsEvenWhenUprightFits() {
    let v = checkBoot(D(70, 40, 60), B(100, 100, 100, 100, 80))
    XCTAssertTrue(v.fits)
    eq(Carry.onItsBack, v.carry)
    eq(30, v.marginCm, 0.001)
  }

  // Kotlin: equal margins keep the declared order
  func testEqualMarginsKeepTheDeclaredOrder() {
    eq(Carry.upright, checkBoot(D(60, 60, 60), B(100, 100, 100, 100, 100)).carry)
  }

  // Kotlin: a narrower opening still stops a box that fits inside
  func testANarrowerOpeningStillStopsABoxThatFitsInside() {
    let v = checkBoot(D(60, 60, 60), B(58, 80, 103, 104, 68))
    XCTAssertFalse(v.fits)
    eq(BootLimit.openingWidth, v.limit)
    eq(-2, v.marginCm, 0.001)
  }

  // Kotlin: exact fit and under two centimetres are tight
  func testExactFitAndUnderTwoCentimetresAreTight() {
    for gap: Float in [0, 1.9, 2] {
      let v = checkBoot(D(60, 60, 60), B(80, 80, 60 + gap, 80, 80))
      XCTAssertTrue(v.fits)
      eq(gap < 2, v.isTight)
    }
  }

  // Kotlin: all six orientations can be the only fit
  func testAllSixOrientationsCanBeTheOnlyFit() {
    let dims = D(70, 40, 100)
    for carry in Carry.allCases {
      let boot = B(
        dims.side(carry.across), dims.side(carry.up), dims.side(carry.along),
        dims.side(carry.across), dims.side(carry.up))
      let v = checkBoot(dims, boot)
      XCTAssertTrue(v.fits)
      eq(carry, v.carry)
    }
  }

  // Kotlin: invalid boot sides are rejected
  func testInvalidBootSidesAreRejected() {
    XCTAssertTrue(Boot.estate.isValid)
    for bad: Float in [0, -1, 0.9, 1001, .nan, .infinity, -.infinity] {
      XCTAssertFalse(edit(Boot.estate) { $0.openingWidthCm = bad }.isValid)
      XCTAssertFalse(edit(Boot.estate) { $0.openingHeightCm = bad }.isValid)
      XCTAssertFalse(edit(Boot.estate) { $0.lengthCm = bad }.isValid)
      XCTAssertFalse(edit(Boot.estate) { $0.widthCm = bad }.isValid)
      XCTAssertFalse(edit(Boot.estate) { $0.heightCm = bad }.isValid)
    }
  }

}
