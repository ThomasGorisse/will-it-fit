import XCTest
@testable import WillItFitCore

final class StairsCheckTest: XCTestCase {
  private let sofa = D(220, 95, 85)
  private let straight = edit(Stairs.typical) { $0.widthCm = 90 }

  // Kotlin: pitchAndFlightClearance
  func testPitchAndFlightClearance() {
    eq(35.7539, straight.pitchDeg, 0.001)
    let narrow = checkStairs(sofa, .typical)
    XCTAssertFalse(narrow.fits)
    eq(.width, narrow.limit)
    eq(-5, narrow.marginCm, 0.001)
    let wide = checkStairs(sofa, straight)
    XCTAssertTrue(wide.fits)
    eq(.onItsBackSideways, wide.carry)
    eq(5, wide.marginCm, 0.001)
  }

  // Kotlin: landingUsesHallTurnAndRanksEveryMiss
  func testLandingUsesHallTurnAndRanksEveryMiss() {
    let landing = turn(90, 90, 85)
    eq(84.5584, landing.longestCm, 0.001)
    eq(-135.4416, landing.longestCm - sofa.widthCm, 0.001)
    let withLanding = edit(straight) { $0.turn = true }
    let verdict = checkStairs(sofa, withLanding)
    XCTAssertFalse(verdict.fits)
    eq(.headroom, verdict.limit)
    eq(-57.6931, verdict.marginCm, 0.001)
    eq(45, verdict.turnAngleDeg, 0.001)
    let turnOnly = checkStairs(sofa, edit(withLanding) { $0.headroomCm = 300 })
    XCTAssertFalse(turnOnly.fits)
    eq(.turn, turnOnly.limit)
    eq(-10.4416, turnOnly.marginCm, 0.001)
  }

  // Kotlin: washerPassesTypicalFlightsAndLandingsAndUprightWins
  func testWasherPassesTypicalFlightsAndLandingsAndUprightWins() {
    let washer = D(60, 60, 85)
    for unit in LengthUnit.allCases {
      for turn in [false, true] {
        let stairs = edit(Stairs.typicalFor(unit)) { $0.turn = turn }
        let result = checkStairs(washer, stairs)
        XCTAssertTrue(result.fits)
        XCTAssertTrue(result.carry.isUpright)
      }
    }
  }

  // Kotlin: wardrobeMustBeLaidAndTightMeansLessThanTwoCm
  func testWardrobeMustBeLaidAndTightMeansLessThanTwoCm() {
    let result = checkStairs(D(100, 60, 201), .typical)
    XCTAssertTrue(result.fits)
    XCTAssertFalse(result.carry.isUpright)
    let tight = checkStairs(D(60, 60, 85), edit(Stairs.typical) { $0.widthCm = 61 })
    XCTAssertTrue(tight.isTight)
  }

  // Kotlin: inchExampleRoundTripsInWholeInches
  func testInchExampleRoundTripsInWholeInches() {
    let s = Stairs.typicalFor(.inch)
    eq(["36", "80", "8", "10"], [s.widthCm, s.headroomCm, s.riseCm, s.goingCm].map { formatNumber($0, .inch) })
    XCTAssertTrue(s.isValid)
  }

  // Kotlin: invalidInputNeverFitsOrThrows
  func testInvalidInputNeverFitsOrThrows() {
    let t = Stairs.typical
    let bad = [
      edit(t) { $0.widthCm = .nan }, edit(t) { $0.headroomCm = .infinity },
      edit(t) { $0.widthCm = 0 }, edit(t) { $0.headroomCm = Dimensions.maxCm + 1 },
      edit(t) { $0.riseCm = 9.9 }, edit(t) { $0.riseCm = 30.1 },
      edit(t) { $0.goingCm = 14.9 }, edit(t) { $0.goingCm = 40.1 },
    ]
    for stairs in bad {
      XCTAssertFalse(stairs.isValid)
      XCTAssertFalse(checkStairs(sofa, stairs).fits)
    }
    for (rise, going): (Float, Float) in [(10, 15), (30, 40)] {
      let stairs = edit(t) {
        $0.riseCm = rise
        $0.goingCm = going
      }
      XCTAssertTrue(stairs.isValid)
    }
    XCTAssertFalse(checkStairs(D(.nan, 60, 85), straight).fits)
  }
}
