import Foundation
import XCTest
@testable import WillItFitAppModel

final class ReviewPolicyTests: XCTestCase {
  let start = Date(timeIntervalSince1970: 1_800_000_000)

  func testFirstAskAfterTheSecondAnswer() {
    XCTAssertFalse(ReviewPolicy.shouldAsk(ReviewState(answers: 0), now: start))
    XCTAssertFalse(ReviewPolicy.shouldAsk(ReviewState(answers: 1), now: start))
    XCTAssertTrue(ReviewPolicy.shouldAsk(ReviewState(answers: 2), now: start))
  }

  func testSecondAskWaitsFiveAnswersAndTwoMonths() {
    let asked = ReviewPolicy.requested(ReviewState(answers: 2), now: start)
    XCTAssertEqual(asked.requests, 1)
    var later = asked
    later.answers = 7
    XCTAssertFalse(ReviewPolicy.shouldAsk(later, now: start.addingTimeInterval(59 * 86_400)), "too soon")
    XCTAssertTrue(ReviewPolicy.shouldAsk(later, now: start.addingTimeInterval(60 * 86_400)))
    later.answers = 6
    XCTAssertFalse(ReviewPolicy.shouldAsk(later, now: start.addingTimeInterval(90 * 86_400)), "too few answers")
  }

  func testNeverMoreThanTwice() {
    var state = ReviewPolicy.requested(ReviewPolicy.requested(ReviewState(answers: 2), now: start), now: start)
    state.answers = 100
    XCTAssertFalse(ReviewPolicy.shouldAsk(state, now: start.addingTimeInterval(400 * 86_400)))
  }

  func testStateSurvivesARelaunch() throws {
    let suite = "ReviewPolicyTests-\(UUID().uuidString)"
    let defaults = try XCTUnwrap(UserDefaults(suiteName: suite))
    defer { defaults.removePersistentDomain(forName: suite) }
    XCTAssertEqual(ReviewPolicy.load(defaults), ReviewState())
    let state = ReviewPolicy.requested(ReviewState(answers: 3), now: start)
    ReviewPolicy.save(state, defaults)
    XCTAssertEqual(ReviewPolicy.load(defaults), state)
  }
}
