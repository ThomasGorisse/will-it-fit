import Foundation
import XCTest

@testable import WillItFitCore

final class HallCheckTest: XCTestCase {
  private let hall90 = H(90, 90, 240)

  func testFootprintAtRightAngleAndSolverBoundaryAnglesIsFiniteAndKeepsItsSize() {
    let object = D(1, 10, 1)
    let wideFirst = H(1000, 1, 240), wideSecond = H(1, 1000, 240)
    let low = turn(wideFirst.widthCm, wideFirst.turnWidthCm, 1).angleDeg
    let high = turn(wideSecond.widthCm, wideSecond.turnWidthCm, 1).angleDeg
    eq(0.1, low, 0.001)
    eq(89.9, high, 0.001)
    for (hall, angle) in [(hall90, Float(90)), (hall90, 0), (wideFirst, low), (wideSecond, high)] {
      let verdict = HallVerdict(fits: true, carry: .upright, marginCm: 0, limit: .turn, angleDeg: angle)
      let corners = hallFootprint(object, hall, verdict)
      XCTAssertEqual(corners.count, 4)
      for point in corners { XCTAssertTrue(point.x.isFinite && point.y.isFinite, "\(angle): \(point)") }
      for i in corners.indices {
        let edge = corners[(i + 1) % corners.count] - corners[i]
        eq(i % 2 == 0 ? 10 : 1, sqrt(edge.x * edge.x + edge.y * edge.y), 0.001)
      }
    }
  }

  func testAsymmetricTurnFootprintStaysInsideTheHallway() {
    let object = D(200, 30, 180), hall = H(80, 140, 240)
    let verdict = checkHall(object, hall)
    XCTAssertTrue(verdict.fits)
    eq(52.3, verdict.angleDeg, 0.1)
    let corners = hallFootprint(object, hall, verdict)
    XCTAssertEqual(corners.count, 4)
    // Both the vertices and every edge must stay in the L-shaped floor.
    for i in corners.indices {
      let p = corners[i], q = corners[(i + 1) % corners.count]
      for step in 0...100 {
        let point = p + (q - p) * (Float(step) / 100)
        XCTAssertGreaterThanOrEqual(point.x, -0.001)
        XCTAssertGreaterThanOrEqual(point.y, -0.001)
        XCTAssertTrue(point.x <= hall.widthCm + 0.001 || point.y <= hall.turnWidthCm + 0.001)
      }
    }
    let edge = corners[1] - corners[0]
    eq(object.side(verdict.carry.along), sqrt(edge.x * edge.x + edge.y * edge.y), 0.001)
    let width = corners[2] - corners[1]
    eq(object.side(verdict.carry.across), sqrt(width.x * width.x + width.y * width.y), 0.001)
  }

  // Kotlin: a thin pole around a square corner is the ladder problem
  func testAThinPoleAroundASquareCornerIsTheLadderProblem() {
    let t = turn(100, 100, 0)
    eq(200 * sqrt(Float(2)), t.longestCm, 0.01)
    eq(45, t.angleDeg, 0.1)
  }

  // Kotlin: a thin pole around an uneven corner
  func testAThinPoleAroundAnUnevenCorner() {
    let expected = Float(pow(pow(80.0, 2.0 / 3) + pow(120.0, 2.0 / 3), 1.5))
    eq(expected, turn(80, 120, 0).longestCm, 0.01)
  }

  // Kotlin: the wider the object, the shorter it must be
  func testTheWiderTheObjectTheShorterItMustBe() {
    eq(2 * (90 * sqrt(Float(2)) - 80), turn(90, 90, 80).longestCm, 0.01)
  }

  // Kotlin: too wide for one hallway, it never makes the turn
  func testTooWideForOneHallwayItNeverMakesTheTurn() {
    XCTAssertTrue(turn(90, 70, 80).longestCm < 0)
  }

  // Kotlin: a washing machine makes the turn upright
  func testAWashingMachineMakesTheTurnUpright() {
    let v = checkHall(Preset.washer.dimensions, H(78, 78, 240))
    XCTAssertTrue(v.fits)
    eq(Carry.upright, v.carry)
    eq(HallLimit.width, v.limit)
    eq(18, v.marginCm, 0.01)
    XCTAssertFalse(v.isTight)
  }

  // Kotlin: a two-seat sofa stood on its end makes a 100 cm turn
  func testATwoSeatSofaStoodOnItsEndMakesA100CmTurn() {
    let v = checkHall(Preset.sofa2.dimensions, H(100, 100, 240))
    XCTAssertTrue(v.fits)
    eq(Carry.onItsSide, v.carry)
    eq(15, v.marginCm, 0.01)
  }

  // Kotlin: a three-seat sofa misses a 90 cm turn, even on its end
  func testAThreeSeatSofaMissesA90CmTurnEvenOnItsEnd() {
    let v = checkHall(Preset.sofa3.dimensions, hall90)
    XCTAssertFalse(v.fits)
    eq(Carry.onItsSide, v.carry)
    eq(HallLimit.turn, v.limit)
    eq(2 * (90 * sqrt(Float(2)) - 85) - 95, v.marginCm, 0.01)
  }

  // Kotlin: a wardrobe one centimetre taller than the ceiling is told so
  func testAWardrobeOneCentimetreTallerThanTheCeilingIsToldSo() {
    let v = checkHall(Preset.wardrobe.dimensions, H(90, 90, 200))
    XCTAssertFalse(v.fits)
    eq(Carry.uprightSideways, v.carry)
    eq(HallLimit.ceiling, v.limit)
    eq(-1, v.marginCm, 0.01)
  }

  // Kotlin: too wide for the hallway is said as too wide, not too long
  func testTooWideForTheHallwayIsSaidAsTooWideNotTooLong() {
    let v = checkHall(D(100, 100, 100), hall90)
    XCTAssertFalse(v.fits)
    eq(HallLimit.width, v.limit)
    eq(-10, v.marginCm, 0.01)
  }

  // Kotlin: the typical hallways are valid in both units
  func testTheTypicalHallwaysAreValidInBothUnits() {
    XCTAssertTrue(Hall.typicalFor(.cm).isValid)
    XCTAssertTrue(Hall.typicalFor(.inch).isValid)
    XCTAssertFalse(H(0, 90, 240).isValid)
  }

}
