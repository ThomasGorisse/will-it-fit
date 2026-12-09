import Foundation
import XCTest

@testable import WillItFitCore

final class MovingDayTest: XCTestCase {
  private let home = Home(door: O(80, 204), hall: H(90, 90, 240), boot: .estate)

  // Kotlin: onlyMeasuredStairsCountAndTheirOwnCheckDeterminesTheResult
  func testOnlyMeasuredStairsCountAndTheirOwnCheckDeterminesTheResult() throws {
    let obj = D(60, 60, 85)
    let unmeasured = movingDay(obj, home)
    XCTAssertNil(unmeasured.stairs)
    let stairs = edit(Stairs.typical) { $0.widthCm = 50 }
    let blocked = movingDay(obj, edit(home) { $0.stairs = stairs })
    XCTAssertFalse(blocked.getsIn)
    XCTAssertEqual(try XCTUnwrap(blocked.stairs).marginCm, checkStairs(obj, stairs).marginCm, accuracy: 0.001)
    let tight = edit(unmeasured) { $0.stairs = Pass(fits: true, isTight: true, marginCm: 1) }
    let rows = [("clear", unmeasured), ("tight", tight), ("blocked", blocked)]
    XCTAssertEqual(orderMovingDay(rows, bootTyped: false).map(\.0), ["blocked", "tight", "clear"])
  }

  // Kotlin: onlyMeasuredLiftCountsForGettingInAndOrdering
  func testOnlyMeasuredLiftCountsForGettingInAndOrdering() {
    let obj = D(60, 60, 85)
    let measured = edit(home) { $0.lift = L(50, 200, 100, 125, 210) }
    let unmeasured = movingDay(obj, home)
    let blocked = movingDay(obj, measured)
    XCTAssertTrue(unmeasured.getsIn)
    XCTAssertNil(unmeasured.lift)
    XCTAssertFalse(blocked.getsIn)
    eq(
      ["blocked", "clear"],
      orderMovingDay([("clear", unmeasured), ("blocked", blocked)], bootTyped: false).map(\.0))
    let tight = edit(unmeasured) { $0.lift = Pass(fits: true, isTight: true, marginCm: 1) }
    eq(
      ["tight", "clear"],
      orderMovingDay([("clear", unmeasured), ("tight", tight)], bootTyped: false).map(\.0))
  }

  // Kotlin: eachSpaceGetsTheAnswerOfItsOwnCheck
  func testEachSpaceGetsTheAnswerOfItsOwnCheck() {
    let sofa = D(220, 95, 85)
    let row = movingDay(sofa, home)
    eq(checkDoor(sofa, home.door).fits, row.door.fits)
    eq(checkHall(sofa, home.hall).marginCm, row.hall.marginCm, 0.001)
    eq(checkCarBoot(sofa, home.boot).fits, row.boot.fits)
  }

  func testFoldedSeatsGiveTheSameAnswerAsTheBootScreen() {
    let boot = BootPreset.estate.boot
    let obj = D(160, 40, 50)
    XCTAssertFalse(checkBoot(obj, boot).fits)
    let expected = checkCarBoot(obj, boot)
    let measured = edit(home) { $0.boot = boot }
    let pass = movingDay(obj, measured).boot
    XCTAssertTrue(expected.fits)
    XCTAssertEqual(expected.fits, pass.fits)
    XCTAssertEqual(expected.isTight, pass.isTight)
    XCTAssertEqual(expected.marginCm, pass.marginCm, accuracy: 0.001)
    XCTAssertTrue(pass.rearSeatsDown)
    XCTAssertFalse(movingDay(D(40, 30, 20), measured).boot.rearSeatsDown)
  }

  // Kotlin: aWasherGetsInAndIntoTheCar
  func testAWasherGetsInAndIntoTheCar() {
    let row = movingDay(D(60, 60, 85), home)
    XCTAssertTrue(row.getsIn)
    XCTAssertTrue(row.boot.fits)
  }

  // Kotlin: aWardrobeTallerThanTheCeilingDoesNotGetIn
  func testAWardrobeTallerThanTheCeilingDoesNotGetIn() {
    XCTAssertFalse(movingDay(D(100, 250, 260), home).getsIn)
  }

  // Kotlin: blockedThenTightThenTheRestKeepInsertionOrderWithinEachGroup
  func testBlockedThenTightThenTheRestKeepInsertionOrderWithinEachGroup() {
    let clear = Pass(fits: true, isTight: false, marginCm: 4)
    let tight = Pass(fits: true, isTight: true, marginCm: 1)
    let blocked = Pass(fits: false, isTight: false, marginCm: -12)
    let rows = [
      ("Clear first", MovingDayRow(door: clear, hall: clear, boot: clear)),
      ("Tight car", MovingDayRow(door: clear, hall: clear, boot: tight)),
      ("Blocked turn", MovingDayRow(door: clear, hall: blocked, boot: tight)),
      ("Car only blocked", MovingDayRow(door: clear, hall: clear, boot: blocked)),
      ("Blocked door", MovingDayRow(door: blocked, hall: clear, boot: clear)),
      ("Tight door", MovingDayRow(door: tight, hall: clear, boot: clear)),
      ("Tight turn", MovingDayRow(door: clear, hall: tight, boot: clear)),
    ]
    eq(
      [
        "Blocked turn", "Blocked door", "Tight car", "Tight door", "Tight turn", "Clear first",
        "Car only blocked",
      ], orderMovingDay(rows, bootTyped: true).map(\.0))
    eq(
      [
        "Blocked turn", "Blocked door", "Tight door", "Tight turn", "Clear first", "Tight car",
        "Car only blocked",
      ], orderMovingDay(rows, bootTyped: false).map(\.0))
    let empty: [(String, MovingDayRow)] = []
    XCTAssertTrue(orderMovingDay(empty, bootTyped: false).isEmpty)
  }

}
