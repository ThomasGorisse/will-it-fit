import XCTest
@testable import WillItFitCore

final class HomeVerdictTests: XCTestCase {
  let clear = Pass(fits: true, isTight: false, marginCm: 20)
  func testAnUnverifiedLiftEntranceIsNeitherARefusalNorASuccess() throws {
    let home = Home(door: Door(widthCm: 250, heightCm: 250),
      hall: Hall(widthCm: 250, turnWidthCm: 250, ceilingCm: 250), boot: .estate,
      lift: Lift(doorWidthCm: 82, doorHeightCm: 200, cabinWidthCm: 205, cabinDepthCm: 90, cabinHeightCm: 210))
    let row = movingDay(Dimensions(widthCm: 200, depthCm: 78, heightCm: 190), home)
    let lift = try XCTUnwrap(row.lift)
    XCTAssertFalse(row.getsIn)
    XCTAssertEqual(lift.liftLimit, .entry)
    XCTAssertEqual(lift.marginCm, 0)
    let verdict = homeVerdict(row, bootTyped: false)
    XCTAssertNil(verdict.blockedAt)
    XCTAssertTrue(verdict.needsEntryCheck)
    XCTAssertFalse(verdict.tight)
    XCTAssertEqual(verdict.worst, .lift)
    let things = [(Thing(name: "Box", dims: Dimensions(widthCm: 200, depthCm: 78, heightCm: 190)), row)]
    let text = movingDayChecklist(things, unit: .cm, door: "Door", turn: "Hallway", car: "Car trunk", bootTyped: false)
    XCTAssertTrue(text.contains("Elevator ?"))
    XCTAssertFalse(text.contains("Elevator ✗"))
  }
  // Kotlin: aCertainBlockBeforeOrAfterTheUnverifiedEntranceWins
  func testACertainBlockBeforeOrAfterTheUnverifiedEntranceWins() {
    let uncertain = Pass(fits: false, isTight: false, marginCm: 0, liftLimit: .entry)
    let row = MovingDayRow(door: clear, hall: clear, boot: clear, lift: uncertain)
    let blocked = Pass(fits: false, isTight: false, marginCm: -3)
    var door = row; door.door = blocked
    var stairs = row; stairs.stairs = blocked
    var hall = row; hall.hall = blocked
    var boot = row; boot.boot = blocked
    let cases: [(Space, MovingDayRow)] = [(.door, door), (.stairs, stairs), (.hall, hall), (.boot, boot)]
    for (space, changed) in cases {
      let verdict = homeVerdict(changed, bootTyped: true)
      XCTAssertEqual(verdict.blockedAt?.0, space)
      XCTAssertEqual(verdict.worst, space)
      XCTAssertFalse(verdict.needsEntryCheck)
      XCTAssertFalse(verdict.tight)
    }
    var tightRow = row; tightRow.door = Pass(fits: true, isTight: true, marginCm: 1)
    let tight = homeVerdict(tightRow, bootTyped: false)
    XCTAssertTrue(tight.needsEntryCheck)
    XCTAssertFalse(tight.tight)
    XCTAssertEqual(tight.worst, .lift)
  }
  func testSizesNobodyGaveMakeAnExample() {
    let row = MovingDayRow(door: clear, hall: clear, boot: clear)
    XCTAssertFalse(homeVerdict(row, bootTyped: false).isExample)
    XCTAssertTrue(homeVerdict(row, bootTyped: false, typical: [.hall]).isExample)
    let blocked = Pass(fits: false, isTight: false, marginCm: -3)
    let shut = MovingDayRow(door: blocked, hall: blocked, boot: clear)
    XCTAssertTrue(homeVerdict(shut, bootTyped: false, typical: [.door, .hall]).isExample)
    // A measured space in the way is a real no, whatever the other one is.
    let measuredHall = homeVerdict(shut, bootTyped: false, typical: [.door])
    XCTAssertEqual(measuredHall.blockedAt?.0, .hall)
    XCTAssertFalse(measuredHall.isExample)
  }
  func testOnlyAnUnsuccessfulEntryLimitNeedsChecking() {
    let tight = homeVerdict(MovingDayRow(door: clear, hall: clear, boot: clear,
      lift: Pass(fits: true, isTight: true, marginCm: 0, liftLimit: .entry)), bootTyped: false)
    XCTAssertFalse(tight.needsEntryCheck)
    XCTAssertTrue(tight.tight)
    let blocked = homeVerdict(MovingDayRow(door: clear, hall: clear, boot: clear,
      lift: Pass(fits: false, isTight: false, marginCm: 0, liftLimit: .doorWidth)), bootTyped: false)
    XCTAssertFalse(blocked.needsEntryCheck)
    XCTAssertEqual(blocked.blockedAt?.0, .lift)
  }
  // Kotlin: spacesComeInTheOrderTheyAreMetAndTheCarOnlyOnceMeasured
  func testSpacesFollowEntryOrderAndCarRequiresMeasurement() {
    let row = MovingDayRow(door: clear, hall: clear, boot: clear, lift: clear, stairs: clear)
    XCTAssertEqual(homeVerdict(row, bootTyped: false).passes.map(\.0), [.door, .stairs, .lift, .hall])
    XCTAssertEqual(homeVerdict(row, bootTyped: true).passes.last?.0, .boot)
    XCTAssertEqual(homeVerdict(MovingDayRow(door: clear, hall: clear, boot: clear), bootTyped: false).passes.map(\.0), [.door, .hall])
  }
  // Kotlin: theFirstSpaceThatStopsItIsTheAnswerAndWhereToLook
  func testTheFirstSpaceThatStopsItIsTheAnswerAndWhereToLook() {
    let row = MovingDayRow(door: clear, hall: Pass(fits: false, isTight: false, marginCm: -12),
      boot: clear, stairs: Pass(fits: false, isTight: false, marginCm: -3))
    let verdict = homeVerdict(row, bootTyped: false)
    XCTAssertEqual(verdict.blockedAt?.0, .stairs)
    XCTAssertEqual(verdict.worst, .stairs)
    XCTAssertFalse(verdict.tight)
  }

  func testSofaIsBlockedAtTheSixtyCentimetreStairsWhenTheDoorAndHallFit() {
    let sofa = D(220, 95, 85)
    var home = Home(door: O(120, 200), hall: H(250, 250, 240), boot: .estate)
    XCTAssertTrue(movingDay(sofa, home).getsIn)
    home.stairs = edit(Stairs.typical) { $0.widthCm = 60 }
    let row = movingDay(sofa, home)
    XCTAssertFalse(row.getsIn)
    let block = homeVerdict(row, bootTyped: false).blockedAt
    XCTAssertEqual(block?.0, .stairs)
    XCTAssertEqual(block?.1.marginCm, -25)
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
  func testFoldedSeatsStayInTheLocalizedChecklist() {
    let row = MovingDayRow(door: clear, hall: clear,
      boot: Pass(fits: true, isTight: false, marginCm: 3, rearSeatsDown: true))
    let things = [(Thing(name: "Box", dims: Dimensions(widthCm: 160, depthCm: 40, heightCm: 50)), row)]
    let text = movingDayChecklist(things, unit: .cm, door: "Porte", turn: "Couloir", car: "Coffre",
      bootTyped: true, seatsDown: " · sièges arrière rabattus")
    XCTAssertTrue(text.contains("Coffre ✓ +3 cm · sièges arrière rabattus"))
    XCTAssertFalse(movingDayChecklist(things, unit: .cm, door: "Door", turn: "Hallway", car: "Car trunk",
      bootTyped: false).contains("rear seats"))
  }
  func testAHundredthOfMarginReadsUnderATenthInTheShare() {
    for unit in LengthUnit.allCases {
      let under = "< 0.1 \(unit.symbol)"
      let row = MovingDayRow(
        door: Pass(fits: true, isTight: true, marginCm: unit.toCm(0.01)),
        hall: Pass(fits: false, isTight: false, marginCm: unit.toCm(-0.01)), boot: clear)
      let things = [(Thing(name: "Box", dims: Dimensions(widthCm: 40, depthCm: 30, heightCm: 20)), row)]
      let text = movingDayChecklist(things, unit: unit, door: "Porte", turn: "Couloir", car: "Coffre",
        bootTyped: true)
      XCTAssertTrue(text.contains("Porte ✓ \(under) · Couloir ✗ \(under) · Coffre ✓ +"), text)
      XCTAssertFalse(text.contains("+<") || text.contains("−<"), text)
    }
    XCTAssertEqual(formatSignedMargin(12, .cm), "+12 cm")
    XCTAssertEqual(formatSignedMargin(-0.4, .cm), "−0.4 cm")
    XCTAssertEqual(formatSignedMargin(0, .cm), "+0 cm")
    XCTAssertEqual(formatSignedMargin(-0.01, .inch), "< 0.1 in")
    XCTAssertEqual(formatSignedMargin(12, .cm, over: true), "−12 cm")
    XCTAssertEqual(formatSignedMargin(-0.4, .cm, over: false), "+0.4 cm")
    XCTAssertEqual(formatSignedMargin(0.01, .inch, over: true), "< 0.1 in")
  }
  func testChecklistNamesSizesSignsLinkAndOptionalCar() {
    let row = MovingDayRow(door: Pass(fits: true, isTight: false, marginCm: 4), hall: Pass(fits: false, isTight: false, marginCm: -12), boot: Pass(fits: true, isTight: false, marginCm: 3))
    let things = [(Thing(name: "Grandma's sofa", dims: Dimensions(widthCm: 220, depthCm: 95, heightCm: 85)), row)]
    XCTAssertEqual(movingDayChecklist(things, unit: .cm, door: "Door", turn: "Hallway", car: "Car trunk", bootTyped: true), "Grandma's sofa — 220 × 95 × 85 cm · Door ✓ +4 cm · Hallway ✗ −12 cm · Car trunk ✓ +3 cm\n\nhttps://thomasgorisse.github.io/willitfit/")
    XCTAssertFalse(movingDayChecklist(things, unit: .cm, door: "Door", turn: "Hallway", car: "Car trunk", bootTyped: false).contains("Car trunk"))
  }
  // Kotlin: measuredStairsAppearInThePersonsUnitAndLocale
  func testMeasuredStairsAppearInThePersonsUnitAndLocale() {
    let thing = Thing(name: "Box", dims: D(40, 30, 20))
    let row = MovingDayRow(door: Pass(fits: true, isTight: false, marginCm: 4),
      hall: Pass(fits: false, isTight: false, marginCm: -12), boot: Pass(fits: true, isTight: false, marginCm: 3))
    let measured = edit(row) { $0.stairs = Pass(fits: false, isTight: false, marginCm: -5.08) }
    func checklist(_ row: MovingDayRow, _ unit: LengthUnit) -> String {
      movingDayChecklist([(thing, row)], unit: unit, door: "Porte", turn: "Couloir", car: "Coffre",
        bootTyped: false, stairs: "Escalier")
    }
    XCTAssertTrue(checklist(measured, .inch).contains("Escalier ✗ −2 in"))
    XCTAssertFalse(checklist(row, .cm).contains("Escalier"))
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
