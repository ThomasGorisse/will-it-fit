import XCTest
import WillItFitCore
import WillItFitAppModel

final class LegsStateTests: XCTestCase {
  func testCarriedVerdictAndStandingObject() {
    var check = CheckViewModel()
    XCTAssertEqual(check.legsNeeded, 7)
    XCTAssertEqual(check.legsWithRoom, 9)
    XCTAssertFalse(check.legsEstimated)
    check.takeLegsOff()
    XCTAssertEqual(check.object?.heightCm, 85)
    XCTAssertEqual(check.carriedObject?.heightCm, 73)
    XCTAssertEqual(check.verdict?.marginCm, 5)
    XCTAssertTrue(check.savedByLegs)
    XCTAssertTrue(check.legsTypical)
    XCTAssertTrue(check.legsEstimated)
    check.stepLegs(1)
    XCTAssertEqual(check.legsOffCm, 13)
    XCTAssertFalse(check.legsTypical)
    check.setCm(.doorWidth, 80)
    check.space = .hall
    XCTAssertEqual(check.legsOffCm, 13)
    check.edit(.objectHeight, text: "90")
    XCTAssertEqual(check.legsOffCm, 0)
  }

  func testImportedLegs() throws {
    var check = CheckViewModel()
    check.importCheck(try XCTUnwrap(SharedCheck.parse("o=220x95x73&p=sofa3&legs=12&door=78x200")))
    XCTAssertEqual(check.object?.heightCm, 85)
    XCTAssertEqual(check.carriedObject?.presetId, "sofa3")
    XCTAssertEqual(check.carriedObject?.heightCm, 73)
    XCTAssertFalse(check.legsTypical)
    check.putLegsBack()
    XCTAssertEqual(check.verdict?.marginCm, -7)
    check.takeLegsOff()
    check.select(.sofa2)
    XCTAssertEqual(check.legsOffCm, 0)
  }
}
