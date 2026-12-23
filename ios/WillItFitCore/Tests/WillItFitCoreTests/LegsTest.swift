import Foundation
import XCTest
@testable import WillItFitCore

final class LegsTest: XCTestCase {
  private let sofa = Preset.sofa3.dimensions

  private func through(_ door: Door) -> (Dimensions) -> Bool {
    { checkDoor($0, door).fits }
  }

  func testTypicalDoor() throws {
    XCTAssertEqual(checkDoor(sofa, .typical).marginCm, -7, accuracy: 0.001)
    XCTAssertEqual(try XCTUnwrap(sofa.legsToRemove(fits: through(.typical))), 7, accuracy: 0.001)
    let carried = checkDoor(sofa.withoutLegs(Legs.typicalCm), .typical)
    XCTAssertTrue(carried.fits)
    XCTAssertEqual(carried.marginCm, 5, accuracy: 0.001)
  }

  func testLeastLegHeight() {
    for width in 60...90 {
      let door = Door(widthCm: Float(width), heightCm: 200)
      guard let needed = sofa.legsToRemove(fits: through(door)) else { continue }
      XCTAssertTrue(checkDoor(sofa.withoutLegs(needed), door).fits)
      if needed > 1 { XCTAssertFalse(checkDoor(sofa.withoutLegs(needed - 1), door).fits) }
    }
  }

  func testNoOffer() {
    XCTAssertNil(sofa.legsToRemove(fits: through(Door(widthCm: 90, heightCm: 200))))
    XCTAssertNil(sofa.legsToRemove(fits: through(Door(widthCm: 50, heightCm: 200))))
    XCTAssertNil(Preset.washer.dimensions.legsToRemove(fits: through(Door(widthCm: 55, heightCm: 200))))
    let box = Dimensions(widthCm: 120, depthCm: 100, heightCm: 100)
    XCTAssertNil(box.legsToRemove(fits: through(Door(widthCm: 70, heightCm: 90))))
  }

  func testWholeInches() throws {
    let inches = Preset.sofa3.dimensionsIn(.inch)
    let needed = try XCTUnwrap(inches.legsToRemove(unit: .inch, fits: through(.typicalInch)))
    XCTAssertEqual(LengthUnit.inch.fromCm(needed), 3, accuracy: 0.001)
    XCTAssertEqual(LengthUnit.inch.fromCm(Legs.typicalCm(.inch)), 5, accuracy: 0.001)
    XCTAssertEqual(Legs.typicalCm(.cm), 12)
  }

  func testTakingOffAndPuttingBack() {
    let off = sofa.withoutLegs(12)
    XCTAssertEqual(off.heightCm, 73)
    XCTAssertEqual(off.presetId, "sofa3")
    XCTAssertEqual(off.shape, .sofa)
    XCTAssertEqual(off.withoutLegs(5).heightCm, 80)
    XCTAssertEqual(off.standing(), sofa)
    XCTAssertEqual(sofa.withoutLegs(0), sofa)
    XCTAssertEqual(sofa.withoutLegs(40), sofa)
  }

  func testLinkAndOlderReader() throws {
    let sent = SharedCheck(dims: sofa.withoutLegs(12), space: .door, door: .typical)
    XCTAssertEqual(sent.query(), "o=220x95x73&p=sofa3&legs=12&door=78x200")
    let read = try XCTUnwrap(SharedCheck.parse(sent.query()))
    XCTAssertEqual(read.dims.legsOffCm, 12)
    XCTAssertEqual(read.dims.heightCm, 73)
    XCTAssertEqual(read.dims.presetId, "sofa3")
    XCTAssertEqual(read.dims.standing().heightCm, 85)
    let older = try XCTUnwrap(SharedCheck.parse("o=220x95x73&door=78x200"))
    XCTAssertEqual(checkDoor(read.dims, try XCTUnwrap(read.door)),
      checkDoor(older.dims, try XCTUnwrap(older.door)))
  }

  func testGuessedLegsStayAGuessInTheLink() throws {
    let sent = SharedCheck(dims: sofa.withoutLegs(12, guessed: true), space: .door, door: .typical)
    XCTAssertEqual(sent.query(), "o=220x95x73&p=sofa3&legs=12&legsGuess=1&door=78x200")
    XCTAssertTrue(try XCTUnwrap(SharedCheck.parse(sent.query())).dims.legsGuessed)
    XCTAssertFalse(try XCTUnwrap(SharedCheck.parse("o=220x95x73&legs=12&door=78x200")).dims.legsGuessed)
    XCTAssertFalse(try XCTUnwrap(SharedCheck.parse("o=220x95x73&legsGuess=1&door=78x200")).dims.legsGuessed)
    XCTAssertEqual(sent.dims.standing(), sofa)
  }

  func testImpossibleLegs() throws {
    for legs in ["0", "26", "-3", "x", ""] {
      let read = try XCTUnwrap(SharedCheck.parse("o=220x95x73&legs=\(legs)&door=78x200"))
      XCTAssertEqual(read.dims.legsOffCm, 0)
      XCTAssertEqual(read.dims.heightCm, 73)
    }
  }

  func testFractionalLegs() throws {
    let sent = SharedCheck(dims: sofa.withoutLegs(4.5 * LengthUnit.cmPerInch),
      space: .door, door: .typicalInch, unit: .inch)
    let read = try XCTUnwrap(SharedCheck.parse(sent.query()))
    XCTAssertEqual(read.dims.legsOffCm, sent.dims.legsOffCm, accuracy: 0.001)
    XCTAssertEqual(read.dims.presetId, "sofa3")
    let precise = SharedCheck(dims: sofa.withoutLegs(12.34567))
    XCTAssertTrue(precise.query().contains("legs:"))
    XCTAssertEqual(try XCTUnwrap(SharedCheck.parse(precise.query())).dims, {
      var dims = precise.dims
      dims.source = .typed
      return dims
    }())
  }

  func testSavedThingStandsAndOldDataDecodes() throws {
    let thing = Thing(name: "Sofa", dims: sofa.withoutLegs(12))
    XCTAssertEqual(thing.dims, sofa)
    let data = try JSONEncoder().encode(thing.dims)
    XCTAssertFalse(String(decoding: data, as: UTF8.self).contains("legsOffCm"))
    XCTAssertEqual(try JSONDecoder().decode(Dimensions.self, from: data), sofa)
  }
}
