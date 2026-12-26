import XCTest
@testable import WillItFitCore

final class MyThingsTests: XCTestCase {
  let sofa = Dimensions(widthCm: 220, depthCm: 95, heightCm: 85, presetId: "sofa3")
  let box = Dimensions(widthCm: 20, depthCm: 30, heightCm: 40)
  func testLegsRoundTripWithoutShorteningTheLegacyObject() throws {
    struct Legacy: Codable { let name: String; let dims: Dimensions }
    let legs = try XCTUnwrap(SavedLegs(12.34567, guessed: true, for: sofa))
    let saved = MyThings.rename([Thing(name: "Old", dims: sofa, legs: legs)], oldName: "Old", name: "Sofa")
    let line = "Sofa|220.0,95.0,85.0,sofa3"
    let text = MyThings.encode(saved)
    XCTAssertEqual(text, line + "\nlegs:Sofa:220.0,95.0,85.0,sofa3:12.34567:guess")
    XCTAssertEqual(MyThings.decode(text), saved)
    XCTAssertEqual(MyThings.decode(line), [Thing(name: "Sofa", dims: sofa)])
    let data = try PropertyListEncoder().encode(saved)
    XCTAssertEqual(try PropertyListDecoder().decode([Thing].self, from: data), saved)
    let old = try PropertyListDecoder().decode([Legacy].self, from: data)
    XCTAssertEqual(old.first?.dims, sofa)
    let legacyData = try PropertyListEncoder().encode(old)
    XCTAssertEqual(try PropertyListDecoder().decode([Thing].self, from: legacyData), MyThings.decode(line))
  }

  func testBadOrDetachedLegsLeaveTheWholeObject() {
    for record in ["5:unknown", "nan:measured", "26:guess", "-1:guess", "5", "10:measured"] {
      let text = "Box|20,30,10\nlegs:Box:20,30,10:\(record)\nOther|20,30,40"
      let saved = MyThings.decode(text)
      XCTAssertEqual(saved.map(\.dims.heightCm), [10, 40])
      XCTAssertTrue(saved.allSatisfy { $0.legs == nil })
    }
    XCTAssertNil(MyThings.decode("Box|20,30,40\nlegs:Other:20,30,40:12:measured").first?.legs)
    XCTAssertNil(MyThings.decode("Box|20,30,40\nlegs:Box:20,30,50:12:measured").first?.legs)
  }

  func testOnlyGeneratedSuffixesIdentifyAnAlreadyKeptThing() throws {
    for suffix in [" (01)", " (1)", " (32)", " (2)"] {
      let named = "Table" + suffix
      let things = [Thing(name: named, dims: box)]
      let kept = try XCTUnwrap(MyThings.keep(things, name: "Table", dims: box))
      XCTAssertEqual(kept.map(\.name), suffix == " (2)" ? [named] : [named, "Table"])
    }
  }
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
    // The box is already kept as "kivik sofa (2)": keeping it again adds nothing.
    XCTAssertEqual(MyThings.keep(kept, name: "KIVIK sofa", dims: box), kept)
    var other = box; other.widthCm += 1
    let third = try XCTUnwrap(MyThings.keep(kept, name: "KIVIK sofa", dims: other))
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
  func testBlankInputSuggestsAFreeNameWithoutAConflict() {
    let things = [Thing(name: "Sofa", dims: sofa), Thing(name: "Sofa (2)", dims: box)]
    for blank in ["", " ", " \n "] {
      XCTAssertFalse(MyThings.hasNameConflict(things, typedName: blank))
      XCTAssertEqual(MyThings.proposedName(things, typedName: blank, defaultName: " sofa "), "sofa (3)")
    }
    XCTAssertTrue(MyThings.hasNameConflict(things, typedName: " SOFA "))
    XCTAssertEqual(MyThings.proposedName(things, typedName: " SOFA ", defaultName: "Box"), "SOFA")
    XCTAssertFalse(MyThings.hasNameConflict(things, typedName: "New sofa"))
    XCTAssertEqual(MyThings.proposedName(things, typedName: " New   sofa ", defaultName: "Box"), "New sofa")
    let suggested = MyThings.proposedName(things, typedName: "", defaultName: "Sofa")
    let added = MyThings.add(things, Thing(name: suggested, dims: sofa))
    XCTAssertEqual(added.count, 3)
    XCTAssertEqual(added[0], things[0])
    XCTAssertEqual(MyThings.proposedName(added, typedName: "", defaultName: "Sofa"), "Sofa (4)")
  }
  func testSuggestionsCleanAndTruncateBeforeCheckingEverySuffix() {
    let long = String(repeating: "A", count: MyThings.maxName)
    let second = String(long.prefix(36)) + " (2)"
    let things = [Thing(name: long, dims: sofa), Thing(name: second, dims: box)]
    XCTAssertEqual(MyThings.suggestedName(things, name: " \(long) "), String(long.prefix(36)) + " (3)")
    XCTAssertEqual(MyThings.suggestedName([], name: " New   sofa "), "New sofa")
    XCTAssertEqual(MyThings.suggestedName([], name: " "), "")
  }
  func testAlreadyKeptUsesCleanedNameAndExactSidesAfterReload() {
    let things = MyThings.decode(MyThings.encode([Thing(name: " Big   sofa ", dims: sofa)]))
    var sameSides = sofa
    sameSides.presetId = nil
    sameSides.source = .preset
    XCTAssertTrue(MyThings.contains(things, name: " BIG \n SOFA ", dims: sameSides))
    XCTAssertFalse(MyThings.contains(things, name: "Other sofa", dims: sofa))
    for side in 0..<3 {
      var changed = sofa
      if side == 0 { changed.widthCm += 0.01 }
      if side == 1 { changed.depthCm += 0.01 }
      if side == 2 { changed.heightCm += 0.01 }
      XCTAssertFalse(MyThings.contains(things, name: "Big sofa", dims: changed))
    }
    XCTAssertFalse(MyThings.contains([], name: "Big sofa", dims: sofa))
    XCTAssertFalse(MyThings.contains([Thing(name: " ", dims: sofa)], name: " ", dims: sofa))
    let renamed = MyThings.rename(things, oldName: "Big sofa", name: "New sofa")
    XCTAssertFalse(MyThings.contains(renamed, name: "Big sofa", dims: sofa))
    XCTAssertFalse(MyThings.contains(MyThings.remove(things, name: "Big sofa"), name: "Big sofa", dims: sofa))
  }
  func testAThingKeptUnderAFreeNameStaysKept() throws {
    let small = Dimensions(widthCm: 100, depthCm: 50, heightCm: 40)
    let big = Dimensions(widthCm: 220, depthCm: 95, heightCm: 85)
    var things = [Thing(name: "Sofa", dims: small)]
    XCTAssertFalse(MyThings.contains(things, name: "Sofa", dims: big))
    things = try XCTUnwrap(MyThings.keep(things, name: "Sofa", dims: big))
    XCTAssertEqual(things.map(\.name), ["Sofa", "Sofa (2)"])
    XCTAssertTrue(MyThings.contains(things, name: "Sofa", dims: big))
    XCTAssertEqual(MyThings.keep(things, name: "Sofa", dims: big)?.count, 2)
    XCTAssertFalse(MyThings.contains(things, name: "Sofa bed", dims: big))
    XCTAssertFalse(MyThings.contains(things, name: "So", dims: big))
    let long = String(repeating: "x", count: 40)
    var full = [Thing(name: long, dims: small)]
    full = try XCTUnwrap(MyThings.keep(full, name: long, dims: big))
    XCTAssertTrue(MyThings.contains(full, name: long, dims: big))
  }
  func testALongerNameWithTheSameStartIsNotTheKeptThing() throws {
    let base = String(repeating: "A", count: 35)
    let saved = [Thing(name: base + " (2)", dims: sofa)]
    XCTAssertTrue(MyThings.contains(saved, name: base, dims: sofa))
    XCTAssertTrue(MyThings.contains(saved, name: base.lowercased(), dims: sofa))
    XCTAssertFalse(MyThings.contains(saved, name: base + "B", dims: sofa))
    XCTAssertEqual(try XCTUnwrap(MyThings.keep(saved, name: base + "B", dims: sofa)).map(\.name), [base + " (2)", base + "B"])
    // A name shortened for its suffix is still recognised, and only that one.
    for long in [String(repeating: "x", count: MyThings.maxName), String(repeating: "x", count: 34) + " abcde"] {
      var things = [Thing(name: long, dims: box)]
      things = try XCTUnwrap(MyThings.keep(things, name: long, dims: sofa))
      XCTAssertEqual(things.count, 2)
      XCTAssertTrue(things[1].name.hasSuffix(" (2)"))
      XCTAssertTrue(MyThings.contains(things, name: long, dims: sofa))
      XCTAssertEqual(MyThings.keep(things, name: long, dims: sofa), things)
    }
    XCTAssertFalse(MyThings.contains([Thing(name: "Sofa bed (2)", dims: sofa)], name: "Sofa", dims: sofa))
  }
  /// My home, nothing typed: the object on screen is already in the list, so nothing is proposed.
  func testTheObjectOnScreenAlreadyKeptIsNotProposedAgain() {
    let things = [Thing(name: "3-seat sofa", dims: sofa)]
    XCTAssertTrue(MyThings.alreadyKept(things, typedName: " ", defaultName: "3-seat sofa", dims: sofa))
    XCTAssertFalse(MyThings.alreadyKept(things, typedName: "Other", defaultName: "3-seat sofa", dims: sofa))
    XCTAssertFalse(MyThings.alreadyKept(things, typedName: "", defaultName: "3-seat sofa", dims: box))
    XCTAssertFalse(MyThings.alreadyKept(things, typedName: "", defaultName: "3-seat sofa", dims: nil))
    // The name is cleaned before it is compared, on both sides.
    XCTAssertTrue(MyThings.alreadyKept([Thing(name: " 3-seat   sofa ", dims: sofa)], typedName: "", defaultName: " 3-SEAT \n sofa ", dims: sofa))
    // Same name, other sides: not kept yet, so a free name is proposed and Keep adds it once.
    XCTAssertFalse(MyThings.alreadyKept(things, typedName: "", defaultName: "3-seat sofa", dims: box))
    let proposed = MyThings.proposedName(things, typedName: "", defaultName: "3-seat sofa")
    XCTAssertEqual(proposed, "3-seat sofa (2)")
    XCTAssertTrue(MyThings.canName(things, proposed))
    let both = MyThings.add(things, Thing(name: proposed, dims: box))
    XCTAssertEqual(both.map(\.name), ["3-seat sofa", "3-seat sofa (2)"])
    XCTAssertEqual(both[0], things[0])
    // Kept under its free name, the box is now the object already kept: nothing more to add.
    XCTAssertTrue(MyThings.alreadyKept(both, typedName: "", defaultName: "3-seat sofa", dims: box))
    XCTAssertTrue(MyThings.alreadyKept(both, typedName: "", defaultName: "3-seat sofa", dims: sofa))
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
