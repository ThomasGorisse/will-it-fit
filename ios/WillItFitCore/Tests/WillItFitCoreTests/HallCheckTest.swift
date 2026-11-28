import Foundation
import XCTest

@testable import WillItFitCore

final class HallCheckTest: XCTestCase {
  private let hall90 = H(90, 90, 240)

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
