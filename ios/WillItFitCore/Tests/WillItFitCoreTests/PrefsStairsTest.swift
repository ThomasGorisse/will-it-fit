import XCTest
@testable import WillItFitCore

final class PrefsStairsTest: XCTestCase {
  private let cube = D(70, 70, 70)
  private let narrow = edit(Stairs.typical) { $0.widthCm = 65 }

  // Kotlin: aStepThatCannotBeNeverReplacesTheMeasuredStairs
  func testAStepThatCannotBeNeverReplacesTheMeasuredStairs() {
    var saved = savedStairs(typical: .typical)
    saved.save(narrow)
    saved.save(edit(narrow) { $0.riseCm = 9 })
    eq(narrow, saved.stairs)
    XCTAssertTrue(saved.measured)
    XCTAssertFalse(checkStairs(cube, saved.stairs).fits)
    XCTAssertTrue(checkStairs(cube, .typical).fits)
  }

  // Kotlin: aStepDepthOutOfRangeIsNotSavedEither
  func testAStepDepthOutOfRangeIsNotSavedEither() {
    var saved = savedStairs(typical: .typical)
    saved.save(narrow)
    saved.save(edit(narrow) { $0.goingCm = 45 })
    eq(narrow, saved.stairs)
  }

  // Kotlin: stairsSavedInvalidByAnOlderVersionKeepTheirMeasuredWidth
  func testStairsSavedInvalidByAnOlderVersionKeepTheirMeasuredWidth() {
    let saved = savedStairs(widthCm: 65, headroomCm: 190, riseCm: 9, goingCm: 25, turn: true, typical: .typical)
    eq(Stairs(widthCm: 65, headroomCm: 190, riseCm: Stairs.typical.riseCm, goingCm: 25, turn: true), saved.stairs)
    XCTAssertFalse(checkStairs(cube, saved.stairs).fits)
    XCTAssertTrue(saved.measured)
  }

  // Kotlin: savedStairsWhoseWidthCannotBeAreNotMeasured
  func testSavedStairsWhoseWidthCannotBeAreNotMeasured() {
    let saved = savedStairs(widthCm: 0, headroomCm: 190, riseCm: 18, goingCm: 25, typical: .typical)
    eq(Stairs(widthCm: Stairs.typical.widthCm, headroomCm: 190, riseCm: 18, goingCm: 25, turn: false), saved.stairs)
    XCTAssertFalse(saved.measured)
  }

  // Kotlin: noStairsSavedAreTheTypicalOnesUnmeasured
  func testNoStairsSavedAreTheTypicalOnesUnmeasured() {
    let fresh = savedStairs(typical: .typical)
    eq(.typical, fresh.stairs)
    XCTAssertFalse(fresh.measured)
  }

  // Kotlin: validStairsAreSavedAndMeasured
  func testValidStairsAreSavedAndMeasured() {
    let stairs = Stairs(widthCm: 72, headroomCm: 195, riseCm: 17, goingCm: 28, turn: true)
    var saved = savedStairs(typical: .typical)
    saved.save(stairs)
    eq(stairs, saved.stairs)
    XCTAssertTrue(saved.measured)
  }
}
