import XCTest
import WillItFitCore
import WillItFitAppModel

final class LegsStateTests: XCTestCase {
  func testConfirmedCatalogueSofaCannotShrinkIntoTheDoorInInches() {
    var check = CheckViewModel()
    check.takeLegsOff()
    check.stepLegs(1)
    check.edit(.doorWidth, text: "71.5")
    check.confirmObject()
    let before = check.carriedObject
    XCTAssertEqual(check.verdict?.marginCm, -0.5)
    check.setUnit(.inch)
    XCTAssertEqual(check.carriedObject, before)
    XCTAssertEqual(check.verdict?.marginCm, -0.5)
  }

  func testConfirmingASideKeepsTheLegsButPickingAnotherSofaResetsThem() throws {
    var check = CheckViewModel()
    let sofa = try XCTUnwrap(check.object)
    let saved = Thing(name: "Sofa", dims: sofa.withoutLegs(13))
    check.open(saved, in: .door)
    XCTAssertEqual(check.verdict?.marginCm, 6)
    check.edit(.objectWidth, text: "220,0")
    XCTAssertEqual(check.inputs[.objectWidth]?.text, "220,0")
    XCTAssertEqual(check.object?.presetId, sofa.presetId)
    XCTAssertEqual(check.savedLegs, saved.legs)
    XCTAssertEqual(check.verdict?.marginCm, 6)
    check.setCm(.objectHeight, 85, measured: true)
    XCTAssertEqual(check.savedLegs, saved.legs)
    check.open(Thing(name: "Other", dims: sofa), in: .door)
    XCTAssertEqual(check.verdict?.marginCm, -7)
    check.open(saved, in: .door)
    check.select(.sofa3)
    XCTAssertNil(check.savedLegs)
  }

  func testReopeningThingsKeepsTheDoorAndOnlyTheirOwnLegs() throws {
    var check = CheckViewModel()
    check.edit(.doorWidth, text: "78,401")
    check.edit(.doorHeight, text: "203.71 cm")
    let door = check.inputs.filter { MeasureField.space(.door).contains($0.key) }
    let whole = try XCTUnwrap(check.object)
    let standing = [Thing(name: "Sofa", dims: whole)]
    check.takeLegsOff()
    let guessed = try XCTUnwrap(MyThings.keep(standing, name: "Sofa", dims: whole, legs: check.savedLegs))
    check.stepLegs(1)
    let measured = try XCTUnwrap(MyThings.keep(guessed, name: "Sofa", dims: whole, legs: check.savedLegs))
    let saved = MyThings.decode(MyThings.encode(measured))
    XCTAssertEqual(saved.count, 3)
    for (thing, cm) in zip(saved.reversed(), [Float(13), 12, 0]) {
      check.open(thing, in: .door)
      XCTAssertEqual(check.inputs.filter { MeasureField.space(.door).contains($0.key) }, door)
      XCTAssertEqual(check.name, thing.name)
      XCTAssertEqual(check.object?.heightCm, 85)
      XCTAssertEqual(check.legsOffCm, cm)
      XCTAssertEqual(check.legsEstimated, cm == 12)
      XCTAssertEqual(check.carriedObject?.heightCm, 85 - cm)
      XCTAssertEqual(check.verdict?.tone, cm == 0 ? .fails : .fits)
      XCTAssertTrue(MyThings.contains(saved, name: "Sofa", dims: whole, legs: check.savedLegs))
    }
    for thing in saved.suffix(2) {
      let cm = try XCTUnwrap(thing.legs).cm
      check.setUnit(.cm)
      check.edit(.doorWidth, text: "\(85 - cm - 0.001)")
      check.open(thing, in: .door)
      XCTAssertEqual(check.verdict?.tone, .fails)
      check.setUnit(.inch)
      XCTAssertEqual(check.legsOffCm, cm)
      XCTAssertEqual(check.verdict?.tone, .fails)
    }
  }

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

  func testChangingUnitsBeforeSavingKeepsTheSameNoWithEstimatedOrMeasuredLegs() throws {
    for guessed in [true, false] {
      var check = CheckViewModel(unit: .cm)
      check.takeLegsOff()
      if !guessed { check.stepLegs(1) }
      check.edit(.doorWidth, text: "71.5")
      let sofa = try XCTUnwrap(check.object)
      func checkNo() {
        XCTAssertEqual(check.object, sofa)
        XCTAssertEqual(check.legsOffCm, guessed ? 12 : 13)
        XCTAssertEqual(check.legsTypical, guessed)
        XCTAssertEqual(check.verdict?.marginCm, guessed ? -1.5 : -0.5)
        XCTAssertEqual(check.verdict?.tone, .fails)
      }
      checkNo()
      check.setUnit(.inch)
      checkNo()
      let inches = try XCTUnwrap(check.object)
      let saved = try XCTUnwrap(MyThings.keep([], name: "Sofa", dims: inches, legs: check.savedLegs))
      check.setUnit(.cm)
      check.open(try XCTUnwrap(saved.first), in: .door)
      checkNo()
    }
  }

  func testSharedObjectTheSizeOfABedKeepsItsRemovedLegs() throws {
    var check = CheckViewModel()
    check.importCheck(try XCTUnwrap(SharedCheck.parse("o=150x205x76&legs=19&legsGuess=1")))
    check.space = .door
    check.edit(.doorWidth, text: "78")
    XCTAssertEqual(check.verdict?.marginCm, 2)
    let whole = try XCTUnwrap(check.object)
    let saved = try XCTUnwrap(MyThings.keep([], name: "Desk", dims: whole, legs: check.savedLegs))
    check.open(try XCTUnwrap(MyThings.decode(MyThings.encode(saved)).first), in: .door)
    XCTAssertNil(check.object?.presetId)
    XCTAssertEqual(check.legsOffCm, 19)
    XCTAssertTrue(check.legsEstimated)
    XCTAssertEqual(check.verdict?.marginCm, 2)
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

  func testAGuessIsNeverShownShorterThanWhatTheAnswerNeeds() {
    var check = CheckViewModel(unit: .cm)
    check.setCm(.doorWidth, 80)
    check.setCm(.objectWidth, 100); check.setCm(.objectDepth, 100); check.setCm(.objectHeight, 103.2)
    XCTAssertEqual(check.legsNeeded, 24)
    check.takeLegsOff()
    check.setUnit(.inch) // 24 or 25 cm: 9 in would still be a no.
    XCTAssertEqual(check.legsHeight, "10 in")
    for from in [LengthUnit.cm, .inch] { for unit in [LengthUnit.cm, .inch] { for n in 1...25 {
      let cm = from.toCm(Float(n))
      guard Legs.rangeCm.contains(cm) else { continue }
      let shown = Legs.shown(cm, unit, guessed: true)
      XCTAssertGreaterThanOrEqual(unit.toCm(Float(shown)), cm - 0.03)
      if from == unit { XCTAssertEqual(shown, n) }
    } } }
  }
}
