import Foundation
import XCTest

@testable import WillItFitCore

final class LiftCheckTest: XCTestCase {

  // Kotlin: washerFitsSmallLiftUpright
  func testWasherFitsSmallLiftUpright() {
    let v = checkLift(D(60, 60, 85), .typical)
    XCTAssertTrue(v.fits)
    XCTAssertTrue(v.carry.isUpright)
    XCTAssertFalse(v.diagonal)
    eq(20, v.marginCm, 0.001)
  }

  // Kotlin: longSofaNeedsEnoughHeightToStandOnEnd
  func testLongSofaNeedsEnoughHeightToStandOnEnd() {
    let sofa = D(220, 95, 85)
    let low = L(100, 230, 100, 125, 210)
    XCTAssertFalse(checkLift(sofa, low).fits)
    let high = checkLift(sofa, edit(low) { $0.cabinHeightCm = 230 })
    XCTAssertTrue(high.fits)
    eq(Side.width, high.carry.up)
    XCTAssertFalse(
      checkLift(
        sofa,
        edit(low) {
          $0.doorHeightCm = 210
          $0.cabinHeightCm = 230
        }
      ).fits)
  }

  // Kotlin: longThinObjectOnlyFitsDiagonally
  func testLongThinObjectOnlyFitsDiagonally() {
    let obj = D(140, 10, 200)
    XCTAssertFalse(checkLift(obj, L(20, 210, 110, 110, 210)).fits)
    let v = checkLift(obj, L(110, 210, 110, 110, 210))
    XCTAssertTrue(v.fits)
    XCTAssertTrue(v.diagonal)
    XCTAssertTrue(v.carry.isUpright)
    eq(45, v.angleDeg, 0.01)
    eq(110 - 150 / sqrt(Float(2)), v.marginCm, 0.01)
  }

  // Kotlin: diagonalBoundsMatchTheChosenAngle
  func testDiagonalBoundsMatchTheChosenAngle() {
    let (gap, angle) = liftFloor(12, 145, 100, 125)
    let a = Double(angle) * Double.pi / 180
    XCTAssertTrue(gap >= 0)
    XCTAssertTrue(12 * cos(a) + 145 * sin(a) <= 100.001)
    XCTAssertTrue(12 * sin(a) + 145 * cos(a) <= 125.001)
    XCTAssertTrue(liftFloor(30, 160, 100, 125).0 < 0)
  }

  // Kotlin: cabinPlacementAloneDoesNotProveEntry
  func testCabinPlacementAloneDoesNotProveEntry() {
    let v = checkLift(D(200, 78, 190), L(82, 200, 205, 90, 210))
    XCTAssertFalse(v.fits)
    eq(LiftLimit.entry, v.limit)
    XCTAssertFalse(checkLift(D(200, 78, 190), L(82, 200, 420, 90, 210)).fits)
    XCTAssertFalse(checkLift(D(90, 120, 180), L(100, 200, 125, 100, 210)).fits)
  }

  // Kotlin: pivotHasRoomForTheWholeSweep
  func testPivotHasRoomForTheWholeSweep() {
    let v = checkLift(D(120, 50, 180), L(85, 190, 220, 85, 200))
    XCTAssertTrue(v.fits)
    eq(90, v.angleDeg)
    XCTAssertFalse(v.diagonal)
  }

  // Kotlin: twoMetreSofaCanSlideInDiagonallyOrStraight
  func testTwoMetreSofaCanSlideInDiagonallyOrStraight() {
    let sofa = D(200, 45, 105)
    let lift = L(100, 195, 170, 198, 210)
    let diagonal = checkLift(sofa, lift)
    XCTAssertTrue(diagonal.fits && diagonal.diagonal)
    let straight = checkLift(sofa, edit(lift) { $0.cabinDepthCm = 210 })
    XCTAssertTrue(straight.fits && !straight.diagonal)
  }

  // Kotlin: tallWardrobeCannotClearDoorOrCabin
  func testTallWardrobeCannotClearDoorOrCabin() {
    XCTAssertFalse(checkLift(D(150, 100, 250), .typical).fits)
  }

  // Kotlin: invalidDimensionsAreRejected
  func testInvalidDimensionsAreRejected() {
    for bad: Float in [0, -1, .nan, .infinity, 1001] {
      let t = Lift.typical
      XCTAssertFalse(edit(t) { $0.doorWidthCm = bad }.isValid)
      XCTAssertFalse(edit(t) { $0.doorHeightCm = bad }.isValid)
      XCTAssertFalse(edit(t) { $0.cabinWidthCm = bad }.isValid)
      XCTAssertFalse(edit(t) { $0.cabinDepthCm = bad }.isValid)
      XCTAssertFalse(edit(t) { $0.cabinHeightCm = bad }.isValid)
    }
    _ = checkLift(D(0, 1, 1), .typical)
    XCTAssertFalse(checkLift(D(60, 60, 85), edit(Lift.typical) { $0.doorWidthCm = 0 }).fits)
    XCTAssertFalse(checkLift(D(60, 60, 85), edit(Lift.typical) { $0.cabinDepthCm = .nan }).fits)
  }

  // Kotlin: missesNameTheLimitingSpace
  func testMissesNameTheLimitingSpace() {
    let tall = D(60, 60, 220)
    eq(LiftLimit.cabinHeight, checkLift(tall, L(80, 240, 100, 125, 210)).limit)
    eq(LiftLimit.doorHeight, checkLift(tall, L(80, 210, 100, 125, 240)).limit)
    eq(
      LiftLimit.doorWidth,
      checkLift(D(60, 60, 85), edit(Lift.typical) { $0.doorWidthCm = 50 }).limit)
    eq(
      LiftLimit.cabinFloor,
      checkLift(
        D(90, 150, 200),
        edit(Lift.typical) {
          $0.doorWidthCm = 160
          $0.doorHeightCm = 210
        }
      ).limit)
  }

  // Kotlin: exactStraightClearanceCountsAsATightFit
  func testExactStraightClearanceCountsAsATightFit() {
    let obj = D(60, 80, 100)
    XCTAssertFalse(checkLift(obj, L(60, 100, 80, 60, 100)).fits)
    let v = checkLift(obj, L(60, 100, 60, 80, 100))
    XCTAssertTrue(v.fits)
    XCTAssertTrue(v.isTight)
    eq(0, v.angleDeg, 0)
  }

  // Kotlin: typicalSizesFollowTheUnit
  func testTypicalSizesFollowTheUnit() {
    eq(Lift.typical, Lift.typicalFor(.cm))
    eq(36, Lift.typicalFor(.inch).doorWidthCm / 2.54, 0.001)
    XCTAssertTrue(Lift.typicalInch.isValid)
  }

}
