import Foundation
import XCTest

@testable import WillItFitCore

final class DoorCheckTest: XCTestCase {

  private let door = O(78, 200)
  private func permutations(_ s: [Float]) -> [(Float, Float, Float)] {
    [
      (s[0], s[1], s[2]), (s[0], s[2], s[1]), (s[1], s[0], s[2]),
      (s[1], s[2], s[0]), (s[2], s[0], s[1]), (s[2], s[1], s[0]),
    ]
  }

  // Kotlin: a washing machine goes through upright, facing the door
  func testAWashingMachineGoesThroughUprightFacingTheDoor() {
    let v = checkDoor(D(60, 60, 85), door)
    XCTAssertTrue(v.fits)
    eq(Carry.upright, v.carry)
    eq(18, v.marginCm, 0.001)
    XCTAssertFalse(v.isTight)
  }

  // Kotlin: a wide object turns sideways before it is laid down
  func testAWideObjectTurnsSidewaysBeforeItIsLaidDown() {
    let v = checkDoor(Preset.wardrobe.dimensions, O(78, 204))
    XCTAssertTrue(v.fits)
    eq(Carry.uprightSideways, v.carry)
    eq(3, v.marginCm, 0.001)
  }

  // Kotlin: a wardrobe one centimetre taller than the door goes through lying down
  func testAWardrobeOneCentimetreTallerThanTheDoorGoesThroughLyingDown() {
    let v = checkDoor(Preset.wardrobe.dimensions, door)
    XCTAssertTrue(v.fits)
    eq(Carry.onItsSideSideways, v.carry)
    eq(18, v.marginCm, 0.001)
  }

  // Kotlin: too tall to stand, it passes on its back
  func testTooTallToStandItPassesOnItsBack() {
    let v = checkDoor(D(70, 60, 210), door)
    XCTAssertTrue(v.fits)
    XCTAssertFalse(v.carry.isUpright)
    XCTAssertTrue(v.marginCm >= 0)
  }

  // Kotlin: upright wins over a larger margin lying down
  func testUprightWinsOverALargerMarginLyingDown() {
    let v = checkDoor(D(77, 40, 199), door)
    eq(Carry.upright, v.carry)
    eq(1, v.marginCm, 0.001)
    XCTAssertTrue(v.isTight)
  }

  // Kotlin: an exact fit fits, and is tight
  func testAnExactFitFitsAndIsTight() {
    let v = checkDoor(D(78, 50, 200), door)
    XCTAssertTrue(v.fits)
    eq(0, v.marginCm, 0.001)
    XCTAssertTrue(v.isTight)
  }

  // Kotlin: one millimetre too wide on every side does not fit
  func testOneMillimetreTooWideOnEverySideDoesNotFit() {
    let v = checkDoor(D(78.1, 78.1, 200.1), door)
    XCTAssertFalse(v.fits)
    eq(-0.1, v.marginCm, 0.01)
  }

  // Kotlin: a three-seat sofa does not go straight through a standard door
  func testAThreeSeatSofaDoesNotGoStraightThroughAStandardDoor() {
    let v = checkDoor(Preset.sofa3.dimensions, door)
    XCTAssertFalse(v.fits)
    eq(Carry.onItsBackSideways, v.carry)
    eq(-7, v.marginCm, 0.001)
  }

  // Kotlin: a wider door lets the same sofa through on its back
  func testAWiderDoorLetsTheSameSofaThroughOnItsBack() {
    let v = checkDoor(Preset.sofa3.dimensions, O(90, 204))
    XCTAssertTrue(v.fits)
    eq(Carry.onItsBackSideways, v.carry)
    eq(5, v.marginCm, 0.001)
  }

  // Kotlin: whether it fits never depends on which side is called width
  func testWhetherItFitsNeverDependsOnWhichSideIsCalledWidth() {
    for (w, d, h) in permutations([60, 90, 120]) { XCTAssertTrue(checkDoor(D(w, d, h), door).fits) }
    for (w, d, h) in permutations([80, 90, 120]) {
      XCTAssertFalse(checkDoor(D(w, d, h), door).fits)
    }
  }

  // Kotlin: every carry uses the three sides once
  func testEveryCarryUsesTheThreeSidesOnce() {
    for c in Carry.allCases {
      eq(Set([Side.width, .depth, .height]), Set([c.across, c.up, c.along]))
    }
    eq(6, Set(Carry.allCases.map { "\($0.across)\($0.up)\($0.along)" }).count)
  }

}
