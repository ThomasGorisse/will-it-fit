import Foundation
import XCTest

@testable import WillItFitCore

final class CarBootCheckTest: XCTestCase {

  private let corridor = B(110, 70, 120, 110, 70)
  private let longBox = D(140, 10, 60)
  private func assertInside(
    _ obj: Dimensions, _ boot: Boot, _ v: BootVerdict, file: StaticString = #filePath,
    line: UInt = #line
  ) {
    // Independently project four corners; do not call the production footprint.
    let angle = Double(v.angleDeg) / 180 * Double.pi
    var xs: [Double] = []
    var zs: [Double] = []
    for x in [-0.5, 0.5] {
      for z in [-0.5, 0.5] {
        let across = Double(obj.side(v.carry.across)) * x
        let along = Double(obj.side(v.carry.along)) * z
        xs.append(across * cos(angle) + along * sin(angle))
        zs.append(-across * sin(angle) + along * cos(angle))
      }
    }
    let width = xs.max()! - xs.min()!
    let length = zs.max()! - zs.min()!
    XCTAssertTrue(width <= Double(boot.openingWidthCm) + 0.0001, file: file, line: line)
    XCTAssertTrue(width <= Double(boot.widthCm) + 0.0001, file: file, line: line)
    XCTAssertTrue(length <= Double(boot.lengthCm) + 0.0001, file: file, line: line)
    XCTAssertTrue(obj.side(v.carry.up) <= boot.openingHeightCm, file: file, line: line)
    XCTAssertTrue(obj.side(v.carry.up) <= boot.heightCm, file: file, line: line)
    XCTAssertTrue(v.marginCm >= 0, file: file, line: line)
  }

  // Kotlin: a long narrow object fits diagonally through the opening and on the floor
  func testALongNarrowObjectFitsDiagonallyThroughTheOpeningAndOnTheFloor() {
    let v = checkCarBoot(longBox, corridor)
    XCTAssertTrue(v.fits)
    XCTAssertTrue(v.diagonal)
    XCTAssertFalse(v.rearSeatsDown)
    assertInside(longBox, corridor, v)
  }

  // Kotlin: a floor diagonal cannot bypass a narrow hatch
  func testAFloorDiagonalCannotBypassANarrowHatch() {
    XCTAssertFalse(checkCarBoot(longBox, edit(corridor) { $0.openingWidthCm = 40 }).fits)
  }

  // Kotlin: a floor diagonal cannot bypass opening or interior height
  func testAFloorDiagonalCannotBypassOpeningOrInteriorHeight() {
    let cube = D(60, 60, 60)
    XCTAssertFalse(checkCarBoot(cube, edit(corridor) { $0.openingHeightCm = 59 }).fits)
    XCTAssertFalse(checkCarBoot(cube, edit(corridor) { $0.heightCm = 59 }).fits)
  }

  // Kotlin: straight placements win before diagonals and rear seats stay up
  func testStraightPlacementsWinBeforeDiagonalsAndRearSeatsStayUp() {
    let v = checkCarBoot(D(50, 40, 30), edit(corridor) { $0.seatsDownLengthCm = 180 })
    XCTAssertTrue(v.fits)
    XCTAssertFalse(v.diagonal)
    XCTAssertFalse(v.rearSeatsDown)
    eq(checkBoot(D(50, 40, 30), corridor), v)
  }

  // Kotlin: a diagonal with seats up wins over folding seats
  func testADiagonalWithSeatsUpWinsOverFoldingSeats() {
    let v = checkCarBoot(longBox, edit(corridor) { $0.seatsDownLengthCm = 180 })
    XCTAssertTrue(v.fits)
    XCTAssertTrue(v.diagonal)
    XCTAssertFalse(v.rearSeatsDown)
  }

  // Kotlin: folding seats is recommended only when it makes the object fit
  func testFoldingSeatsIsRecommendedOnlyWhenItMakesTheObjectFit() {
    let boot = BootPreset.estate.boot
    let obj = D(160, 40, 50)
    XCTAssertFalse(checkBoot(obj, boot).fits)
    let v = checkCarBoot(obj, boot)
    XCTAssertTrue(v.fits)
    XCTAssertTrue(v.rearSeatsDown)
    XCTAssertFalse(v.diagonal)
    eq(183.6, boot.forVerdict(v).lengthCm, 0.001)
    assertInside(obj, boot.forVerdict(v), v)
    XCTAssertFalse(checkCarBoot(D(250, 150, 120), boot).fits)
  }

  // Kotlin: folded seats and diagonal can both be required
  func testFoldedSeatsAndDiagonalCanBothBeRequired() {
    let obj = D(205, 10, 60)
    let boot = edit(corridor) {
      $0.lengthCm = 100
      $0.seatsDownLengthCm = 190
    }
    let v = checkCarBoot(obj, boot)
    XCTAssertTrue(v.fits)
    XCTAssertTrue(v.rearSeatsDown)
    XCTAssertTrue(v.diagonal)
    assertInside(obj, boot.forVerdict(v), v)
  }

  // Kotlin: no folded length means no folding recommendation
  func testNoFoldedLengthMeansNoFoldingRecommendation() {
    let boot = edit(BootPreset.estate.boot) { $0.seatsDownLengthCm = nil }
    XCTAssertFalse(checkCarBoot(D(160, 40, 50), boot).fits)
    XCTAssertFalse(
      checkCarBoot(longBox, edit(corridor) { $0.seatsDownLengthCm = 100 }).rearSeatsDown)
  }

  // Kotlin: invalid input never fits and never produces a nonfinite margin
  func testInvalidInputNeverFitsAndNeverProducesANonfiniteMargin() {
    for bad: Float in [0, -1, 0.9, 1001, .nan, .infinity, -.infinity] {
      let boots = [
        edit(corridor) { $0.openingWidthCm = bad }, edit(corridor) { $0.openingHeightCm = bad },
        edit(corridor) { $0.lengthCm = bad }, edit(corridor) { $0.widthCm = bad },
        edit(corridor) { $0.heightCm = bad }, edit(corridor) { $0.seatsDownLengthCm = bad },
      ]
      for boot in boots {
        let v = checkCarBoot(longBox, boot)
        XCTAssertFalse(v.fits)
        XCTAssertTrue(v.marginCm.isFinite)
      }
      for obj in [
        edit(longBox) { $0.widthCm = bad }, edit(longBox) { $0.depthCm = bad },
        edit(longBox) { $0.heightCm = bad },
      ] { XCTAssertFalse(checkCarBoot(obj, corridor).fits) }
    }
  }

  // Kotlin: all catalogue presets have valid sizes and folding only extends the floor
  func testAllCataloguePresetsHaveValidSizesAndFoldingOnlyExtendsTheFloor() {
    eq(25, BootPreset.allCases.count)
    for p in BootPreset.allCases {
      XCTAssertTrue(p.boot.isValid)
      if let down = p.boot.seatsDownLengthCm { XCTAssertTrue(down > p.boot.lengthCm) }
    }
    XCTAssertNil(BootPreset.van.boot.seatsDownLengthCm)
  }

  // Kotlin: every positive result in a size grid clears all five constraints
  func testEveryPositiveResultInASizeGridClearsAllFiveConstraints() {
    for preset in BootPreset.allCases {
      for w: Float in [10, 60, 105, 140, 190, 250] {
        for d: Float in [10, 50, 90] {
          for h: Float in [30, 60, 100, 150] {
            let obj = D(w, d, h)
            let v = checkCarBoot(obj, preset.boot)
            if v.fits { assertInside(obj, preset.boot.forVerdict(v), v) }
          }
        }
      }
    }
  }

}
