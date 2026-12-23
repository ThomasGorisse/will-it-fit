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

  func testWhatIsTakenOffKeepsTheRoomOffered() {
    var check = CheckViewModel(unit: .cm)
    check.edit(.objectWidth, text: "100")
    check.edit(.objectDepth, text: "90")
    check.edit(.objectHeight, text: "93")
    check.edit(.doorWidth, text: "80")
    XCTAssertEqual(check.legsNeeded, 13)
    XCTAssertEqual(check.legsWithRoom, 15)
    check.takeLegsOff()
    XCTAssertEqual(check.legsOffCm, 15)
    XCTAssertEqual(check.verdict?.marginCm, 2)
    XCTAssertTrue(check.legsEstimated)
    XCTAssertFalse(check.legsUsual)
  }

  func testUnitSwitchKeepsTheLegsOff() {
    var check = CheckViewModel(unit: .cm)
    check.takeLegsOff()
    check.setUnit(.inch)
    XCTAssertEqual(check.legsOffCm, Legs.typicalCm(.inch))
    XCTAssertTrue(check.legsTypical)
    check.setUnit(.cm)
    XCTAssertEqual(check.legsOffCm, 12)
    check.stepLegs(1)
    check.setUnit(.inch)
    XCTAssertEqual(check.legsOffCm, 13)
    XCTAssertFalse(check.legsTypical)
  }

  func testGuessTravelsWithTheLink() throws {
    var check = CheckViewModel()
    check.takeLegsOff()
    let link = SharedCheck(dims: try XCTUnwrap(check.carriedObject), space: .door, door: .typical).query()
    var received = CheckViewModel()
    received.importCheck(try XCTUnwrap(SharedCheck.parse(link)))
    XCTAssertTrue(received.legsTypical)
    XCTAssertTrue(received.legsEstimated)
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
