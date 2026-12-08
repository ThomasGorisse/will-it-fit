import XCTest
@testable import WillItFitCore

final class HomeVerdictTests: XCTestCase {
  let clear = Pass(fits: true, isTight: false, marginCm: 20)
  func testSpacesFollowEntryOrderAndCarRequiresMeasurement() {
    let row = MovingDayRow(door: clear, hall: clear, boot: clear, lift: clear)
    XCTAssertEqual(homeVerdict(row, bootTyped: false).passes.map(\.0), [.door, .lift, .hall])
    XCTAssertEqual(homeVerdict(row, bootTyped: true).passes.last?.0, .boot)
    XCTAssertEqual(homeVerdict(MovingDayRow(door: clear, hall: clear, boot: clear), bootTyped: false).passes.map(\.0), [.door, .hall])
  }
  func testFirstBlockWinsAndTightestOnlyWhenAllFit() {
    let fail = Pass(fits: false, isTight: false, marginCm: -12)
    let row = MovingDayRow(door: clear, hall: fail, boot: clear, lift: fail)
    let verdict = homeVerdict(row, bootTyped: false)
    XCTAssertEqual(verdict.blockedAt?.0, .lift)
    XCTAssertEqual(verdict.worst, .lift)
    XCTAssertFalse(verdict.tight)
    let tight = homeVerdict(MovingDayRow(door: Pass(fits: true, isTight: true, marginCm: 4), hall: Pass(fits: true, isTight: true, marginCm: 1.5), boot: clear), bootTyped: false)
    XCTAssertNil(tight.blockedAt)
    XCTAssertTrue(tight.tight)
    XCTAssertEqual(tight.worst, .hall)
    XCTAssertEqual(homeVerdict(MovingDayRow(door: clear, hall: clear, boot: clear), bootTyped: false).worst, .door)
  }
  func testChecklistNamesSizesSignsLinkAndOptionalCar() {
    let row = MovingDayRow(door: Pass(fits: true, isTight: false, marginCm: 4), hall: Pass(fits: false, isTight: false, marginCm: -12), boot: Pass(fits: true, isTight: false, marginCm: 3))
    let things = [(Thing(name: "Grandma's sofa", dims: Dimensions(widthCm: 220, depthCm: 95, heightCm: 85)), row)]
    XCTAssertEqual(movingDayChecklist(things, unit: .cm, door: "Door", turn: "Hallway", car: "Car boot", bootTyped: true), "Grandma's sofa — 220 × 95 × 85 cm · Door ✓ +4 cm · Hallway ✗ −12 cm · Car boot ✓ +3 cm\n\nhttps://thomasgorisse.github.io/willitfit/")
    XCTAssertFalse(movingDayChecklist(things, unit: .cm, door: "Door", turn: "Hallway", car: "Car boot", bootTyped: false).contains("Car boot"))
  }
  func testChecklistLocalizedInchesLiftAndUncertainEntry() {
    var row = MovingDayRow(door: Pass(fits: true, isTight: false, marginCm: 5.08), hall: Pass(fits: false, isTight: false, marginCm: -2.54), boot: Pass(fits: true, isTight: true, marginCm: 0), lift: Pass(fits: false, isTight: false, marginCm: -5.08))
    let thing = Thing(name: "Carton", dims: Dimensions(widthCm: 25.4, depthCm: 50.8, heightCm: 76.2))
    func text() -> String { movingDayChecklist([(thing, row)], unit: .inch, door: "Porte", turn: "Couloir", car: "Coffre", bootTyped: true, lift: "Ascenseur") }
    XCTAssertTrue(text().hasPrefix("Carton — 10 × 20 × 30 in · Porte ✓ +2 in · Couloir ✗ −1 in · Ascenseur ✗ −2 in · Coffre ✓ +0 in"))
    row.lift?.liftLimit = .entry
    XCTAssertTrue(text().contains("Ascenseur ?"))
    row.lift = nil
    XCTAssertFalse(text().contains("Ascenseur"))
  }
}
