import XCTest
@testable import WillItFitCore

final class MyThingsTests: XCTestCase {
  let sofa = Dimensions(widthCm: 220, depthCm: 95, heightCm: 85, presetId: "sofa3")
  let box = Dimensions(widthCm: 20, depthCm: 30, heightCm: 40)
  func testNamesWithSeparatorsSurviveTheRoundTrip() {
    let things = [Thing(name: "Grandma's sofa | big, old\none", dims: sofa), Thing(name: "Frigo + été", dims: box)]
    let back = MyThings.decode(MyThings.encode(things))
    XCTAssertEqual(back.map(\.name), ["Grandma's sofa | big, old one", "Frigo + été"])
    XCTAssertEqual(back[0].dims, sofa)
  }
  func testSameNameReplacesWhateverTheCase() {
    let things = MyThings.add([Thing(name: "Sofa", dims: sofa)], Thing(name: "sofa", dims: box))
    XCTAssertEqual(things, [Thing(name: "sofa", dims: box)])
  }
  func testListingNeverOverwritesAndSameSidesAreAlreadyKept() throws {
    let mine = [Thing(name: "KIVIK sofa", dims: sofa)]
    let kept = try XCTUnwrap(MyThings.keep(mine, name: "kivik sofa", dims: box))
    XCTAssertEqual(kept.map(\.name), ["KIVIK sofa", "kivik sofa (2)"])
    XCTAssertEqual(kept[0].dims, sofa)
    var same = sofa; same.presetId = nil
    XCTAssertEqual(MyThings.keep(mine, name: "KIVIK SOFA", dims: same), mine)
    let third = try XCTUnwrap(MyThings.keep(kept, name: "KIVIK sofa", dims: box))
    XCTAssertEqual(third.last?.name, "KIVIK sofa (3)")
    let long = String(repeating: "A", count: MyThings.maxName)
    let twice = try XCTUnwrap(MyThings.keep([Thing(name: long, dims: sofa)], name: long, dims: box))
    XCTAssertEqual(twice[1].name.count, 40)
    XCTAssertTrue(twice[1].name.hasSuffix(" (2)"))
  }
  func testMaximumAndInvalidSizesAndBlankNames() {
    let full = (1...35).reduce([Thing]()) { MyThings.add($0, Thing(name: "Box \($1)", dims: sofa)) }
    XCTAssertEqual(full.count, 30)
    XCTAssertNil(MyThings.keep(full, name: "New", dims: sofa))
    XCTAssertEqual(MyThings.keep(full, name: "Box 1", dims: sofa), full)
    let invalid = Dimensions(widthCm: 0, depthCm: 10, heightCm: 10)
    XCTAssertNil(MyThings.keep([], name: "Box", dims: invalid))
    XCTAssertEqual(MyThings.add([], Thing(name: "Box", dims: invalid)), [])
    XCTAssertEqual(MyThings.add([], Thing(name: "   ", dims: sofa)), [])
    XCTAssertNil(MyThings.keep([], name: " ", dims: sofa))
  }
  func testDamagedLineKeepsOthers() {
    let stored = MyThings.encode([Thing(name: "A", dims: sofa)]) + "\ngarbage\nB|1,2\n%ZZ|1,2,3\nBad|nan,2,3\n" + MyThings.encode([Thing(name: "C", dims: sofa)])
    XCTAssertEqual(MyThings.decode(stored).map(\.name), ["A", "C"])
    XCTAssertEqual(MyThings.decode(nil), [])
    XCTAssertNil(MyThings.decode("A|20,30,40,unknown").first?.dims.presetId)
  }
  func testRemoveTakesOnlyThatName() {
    XCTAssertEqual(MyThings.remove([Thing(name: "A", dims: sofa), Thing(name: "B", dims: box)], name: "A").map(\.name), ["B"])
  }
  func testRenameKeepsPositionDimensionsAndStorage() {
    let things = [Thing(name: "Sofa", dims: sofa), Thing(name: "Box", dims: box)]
    let renamed = MyThings.rename(things, oldName: "Sofa", name: "  Grandma's   sofa  ")
    XCTAssertEqual(renamed.map(\.name), ["Grandma's sofa", "Box"])
    XCTAssertEqual(renamed[0].dims, sofa)
    XCTAssertEqual(MyThings.decode(MyThings.encode(renamed)), renamed)
  }
  func testRenameRefusesBlankDuplicatesAllowsCaseAndLimitsAfterCleaning() {
    let things = [Thing(name: "Sofa", dims: sofa), Thing(name: "Box", dims: box)]
    for name in [" ", " box "] { XCTAssertEqual(MyThings.rename(things, oldName: "Sofa", name: name), things) }
    XCTAssertEqual(MyThings.rename(things, oldName: "Missing", name: "New"), things)
    XCTAssertEqual(MyThings.rename(things, oldName: "Sofa", name: "SOFA")[0].name, "SOFA")
    XCTAssertFalse(MyThings.canName(things, " sofa "))
    let long = String(repeating: "a", count: 50)
    let renamed = MyThings.rename(things, oldName: "Sofa", name: "  \(long)  ")
    XCTAssertEqual(renamed[0].name.count, 40)
    XCTAssertEqual(renamed[0].name, MyThings.add([], Thing(name: long, dims: sofa))[0].name)
    XCTAssertFalse(MyThings.canName(renamed, long.uppercased()))
  }
}
