import Foundation
import XCTest
import WillItFitCore
@testable import WillItFitAppModel

final class SharedHomeFileTests: XCTestCase {
  private func file() throws -> SharedHomeFile {
    let directory = FileManager.default.temporaryDirectory.appendingPathComponent(UUID().uuidString)
    try FileManager.default.createDirectory(at: directory, withIntermediateDirectories: false)
    addTeardownBlock { try FileManager.default.removeItem(at: directory) }
    return SharedHomeFile(directory: directory)
  }

  func testSharedTextUsesBuyersSavedDoorAndCanBeKeptInAnotherProcess() throws {
    let file = try file()
    let home = ListingHome(home: Home(door: Door(widthCm: 75, heightCm: 205), hall: .typical, boot: .estate),
      unit: .inch, current: Preset.sofa3.dimensions, includesCar: false, measured: [.door])
    try file.update { $0.publish(home, legacy: []) }
    let saved = try XCTUnwrap(file.read().home)
    XCTAssertEqual(saved.measuredSpaces, [.door])
    let share = SharedListing.read(["Box", "80 x 80 x 80 cm"], unit: saved.unit)
    guard case let .item(item) = share else { return XCTFail() }
    let verdict = saved.verdict(for: item.dimensions)
    XCTAssertEqual(verdict.worst, .door)
    XCTAssertEqual(verdict.blockedAt?.1.marginCm, -5)
    XCTAssertFalse(verdict.isExample)
    XCTAssertTrue(saved.verdict(for: Preset.washer.dimensions).isExample) // Its hallway is a typical one.
    try file.update { $0.things = MyThings.keep($0.things, name: item.name, dims: item.dimensions)! }
    XCTAssertEqual(try file.read().things, [Thing(name: "Box", dims: item.dimensions)])
  }

  func testUpgradePreservesEarlyShareAndFullLegacyList() throws {
    let file = try file(), dims = Preset.washer.dimensions
    let legacy = (1...MyThings.max).map { Thing(name: "Object \($0)", dims: dims) }
    let box = Thing(name: "Box", dims: dims)
    let collision = Thing(name: legacy[0].name, dims: Preset.sofa3.dimensions)
    try file.update { $0.things = [box, legacy[1], collision] }
    try file.update { $0.publish(.typical(), legacy: legacy) }
    let expected = legacy + [box, Thing(name: "Object 1 (2)", dims: collision.dims)]
    XCTAssertEqual(try file.read().things, expected)
    XCTAssertEqual(MyThings.decode(MyThings.encode(expected)).map(\.name), expected.map(\.name))
    try file.update { contents in
      contents.publish(.typical(), legacy: legacy)
      XCTAssertNil(MyThings.keep(contents.things, name: "Another", dims: dims))
    }
    XCTAssertEqual(try file.read().things, expected)
  }

  func testObjectOnlyChecksOfferOnlyKnownMeasurements() throws {
    XCTAssertTrue(ListingHome.typical().measuredSpaces.isEmpty)
    let home = Home(door: .typical, hall: .typical, boot: .estate, lift: .typical, stairs: .typical)
    let snapshot = ListingHome(home: home, unit: .cm, current: Preset.sofa3.dimensions,
      includesCar: true, measured: [.hall, .lift])
    XCTAssertEqual(snapshot.measuredSpaces, [.hall, .lift, .stairs])

    let data = try PropertyListEncoder().encode(snapshot)
    var legacy = try XCTUnwrap(PropertyListSerialization.propertyList(from: data, format: nil) as? [String: Any])
    legacy.removeValue(forKey: "measuredEntry")
    for typical in [true, false] {
      legacy["typicalEntry"] = typical
      let data = try PropertyListSerialization.data(fromPropertyList: legacy, format: .binary, options: 0)
      let restored = try PropertyListDecoder().decode(ListingHome.self, from: data)
      XCTAssertEqual(restored.measuredSpaces, typical ? [.lift, .stairs] : [.door, .hall, .lift, .stairs])
    }
  }

  func testTitleAndURLCanBeCompletedInTheSavedUnitAndKept() throws {
    let file = try file()
    let home = ListingHome.typical(unit: .inch)
    XCTAssertNil(try file.read().home)
    try file.update { $0.publish(home, legacy: []) }
    let parts = ["Armchair", "https://example.com/item/42"]
    let shared = SharedListing.read(parts, unit: home.unit)
    guard case .manualEntry(let name, let sizes) = shared else { return XCTFail("Expected manual entry") }
    var draft = CheckViewModel.listingDraft(unit: home.unit, sizes: sizes)
    XCTAssertTrue(MeasureField.object.allSatisfy { draft.inputs[$0]?.text == "" })
    draft.edit(.objectWidth, text: "20")
    draft.edit(.objectDepth, text: "16")
    XCTAssertNil(draft.object)
    draft.edit(.objectHeight, text: "0")
    XCTAssertNil(draft.object)
    draft.edit(.objectHeight, text: "24")
    let item = SellerItem(dimensions: try XCTUnwrap(draft.object), name: name)
    let parsed = SharedListing.read([name, "20 x 16 x 24 in"], unit: home.unit)
    XCTAssertEqual(parsed, .item(item))
    try file.update { contents in
      if let kept = MyThings.keep(contents.things, name: item.name, dims: item.dimensions) { contents.things = kept }
    }
    XCTAssertEqual(try file.read().things, [Thing(name: "Armchair", dims: item.dimensions)])
  }

  func testSharedBedNeedsAValidHeightForItsHomeVerdict() throws {
    let home = ListingHome.typical(unit: .cm)
    let share = SharedListing.read(["Lit 140x190", "https://www.leboncoin.fr/ad/ameublement/12345"], unit: home.unit)
    guard case .manualEntry(let name, let sizes) = share else { return XCTFail("Expected manual entry") }
    var draft = CheckViewModel.listingDraft(unit: home.unit, sizes: sizes)
    XCTAssertEqual(draft.inputs[.objectWidth]?.text, "140")
    XCTAssertEqual(draft.inputs[.objectDepth]?.text, "190")
    XCTAssertEqual(draft.inputs[.objectHeight]?.text, "")
    XCTAssertNil(draft.object)
    draft.edit(.objectHeight, text: "0")
    XCTAssertNil(draft.object)

    draft.edit(.objectHeight, text: "90")
    let dimensions = try XCTUnwrap(draft.object)
    XCTAssertEqual(dimensions, Dimensions(widthCm: 140, depthCm: 190, heightCm: 90))
    let verdict = home.verdict(for: dimensions)
    XCTAssertEqual(verdict.blockedAt?.0, .door)
    XCTAssertEqual(verdict.blockedAt?.1.marginCm, -12)
    XCTAssertEqual(MyThings.keep([], name: name, dims: dimensions), [Thing(name: "Lit 140x190", dims: dimensions)])
  }

  func testSharedSofaPrefillsOnlyItsWidthInTheSavedUnit() {
    let share = SharedListing.read(["Canapé largeur 200 cm"], unit: .inch)
    guard case .manualEntry(_, let sizes) = share else { return XCTFail("Expected manual entry") }
    let draft = CheckViewModel.listingDraft(unit: .inch, sizes: sizes)
    XCTAssertEqual(draft.inputs[.objectWidth]?.text, "78.7")
    XCTAssertEqual(draft.inputs[.objectWidth]?.cm, 200)
    XCTAssertEqual(draft.inputs[.objectDepth]?.text, "")
    XCTAssertEqual(draft.inputs[.objectHeight]?.text, "")
    XCTAssertNil(draft.object)
  }

  func testPreviouslyQueuedKeepsAreVisibleAsSoonAsTheFileIsRead() throws {
    let dims = Preset.washer.dimensions
    let full = (1...MyThings.max).map { Thing(name: "Object \($0)", dims: dims) }
    let queued = [Thing(name: "Box", dims: dims)]
    let data = try PropertyListEncoder().encode(["things": full, "earlyKeeps": queued])
    let contents = try PropertyListDecoder().decode(SharedHomeFile.Contents.self, from: data)
    XCTAssertEqual(contents.things, full + queued)
  }

  func testOnlyAnAvailableContainerCanStartWithAnEmptyList() throws {
    let folder = FileManager.default.temporaryDirectory.appendingPathComponent(UUID().uuidString)
    let file = SharedHomeFile(directory: folder)
    XCTAssertThrowsError(try file.read())

    try FileManager.default.createDirectory(at: folder, withIntermediateDirectories: false)
    defer { try? FileManager.default.removeItem(at: folder) }
    XCTAssertTrue(try file.read().things.isEmpty)
    let url = folder.appendingPathComponent("MovingDay.plist")
    let unreadable = Data([0xff])
    try unreadable.write(to: url)
    XCTAssertThrowsError(try file.read())
    XCTAssertThrowsError(try file.update { $0.publish(.typical(), legacy: []) })
    XCTAssertEqual(try Data(contentsOf: url), unreadable)
  }

  func testPartialLiftSnapshotAndLegacySnapshotHaveDifferentVerdicts() throws {
    let file = try file()
    var home = Home(door: Door(widthCm: 200, heightCm: 210),
      hall: Hall(widthCm: 250, turnWidthCm: 250, ceilingCm: 250), boot: .estate,
      lift: Lift(doorWidthCm: 150, doorHeightCm: 200, cabinWidthCm: 140, cabinDepthCm: 200, cabinHeightCm: 210),
      missingLift: [.liftWidth])
    let cube = Dimensions(widthCm: 120, depthCm: 120, heightCm: 120)
    func snapshot(_ home: Home) -> ListingHome {
      ListingHome(home: home, unit: .cm, current: cube, includesCar: false, measured: [.door, .hall, .lift])
    }
    try file.update { $0.publish(snapshot(home), legacy: []) }
    let partial = try XCTUnwrap(file.read().home)
    XCTAssertEqual(partial.verdict(for: cube).toVerify?.1.missing, .liftWidth)
    XCTAssertNil(partial.verdict(for: cube).blockedAt)
    home.lift?.doorWidthCm = 100
    XCTAssertEqual(snapshot(home).verdict(for: cube).blockedAt?.0, .lift)
    home.lift?.doorWidthCm = 150
    home.missingLift = nil // Older encoded snapshots had no provenance key.
    try file.update { $0.publish(snapshot(home), legacy: []) }
    let legacy = try XCTUnwrap(file.read().home)
    XCTAssertNil(legacy.verdict(for: cube).toVerify)
    XCTAssertNil(legacy.verdict(for: cube).blockedAt)
  }

  func testAHallwayOfWhichOnlyTheWidthIsKnownAsksForTheTurnInAListing() {
    let sofa = Preset.sofa3.dimensions
    func hall(_ missing: [HallField]?, measured: Set<Space> = [.door, .hall]) -> HomeVerdict {
      ListingHome(home: Home(door: Door(widthCm: 200, heightCm: 230),
        hall: Hall(widthCm: 100, turnWidthCm: 90, ceilingCm: 240), boot: .estate, missingHall: missing),
        unit: .cm, current: sofa, includesCar: false, measured: measured).verdict(for: sofa)
    }
    XCTAssertEqual(hall([.hallTurn, .hallHeight]).toVerify?.1.missingHall, .hallTurn)
    // Written before the sides were recorded: a usual size may never have been given.
    XCTAssertEqual(hall(nil).toVerify?.1.missingHall, .hallTurn)
    XCTAssertNil(hall([]).toVerify)
    XCTAssertNil(hall([]).blockedAt)
    // Never measured at all: the whole hallway stays an example.
    XCTAssertTrue(hall(nil, measured: [.door]).isExample)
    XCTAssertNil(hallSideToGive(Preset.washer.dimensions, Hall(widthCm: 100, turnWidthCm: 90, ceilingCm: 240),
      [.hallTurn, .hallHeight]))
  }

  func testHostRepairsPartiallyUnreadableListAndRetainsReadableKeeps() throws {
    let folder = FileManager.default.temporaryDirectory.appendingPathComponent(UUID().uuidString)
    try FileManager.default.createDirectory(at: folder, withIntermediateDirectories: false)
    defer { try? FileManager.default.removeItem(at: folder) }
    let file = SharedHomeFile(directory: folder)
    let saved = Thing(name: "Box", dims: Preset.washer.dimensions)
    let queued = Thing(name: "Sofa", dims: Preset.sofa3.dimensions)
    let legacy = Thing(name: "Bed", dims: Preset.bed140.dimensions)
    func encoded(_ thing: Thing) throws -> Any {
      try PropertyListSerialization.propertyList(from: PropertyListEncoder().encode(thing), format: nil)
    }
    let plist: [String: Any] = [
      "things": [try encoded(saved), "damaged"],
      "earlyKeeps": [try encoded(queued)],
      "hasMigratedThings": true,
      "home": ["unit": "unknown"]
    ]
    let data = try PropertyListSerialization.data(fromPropertyList: plist, format: .binary, options: 0)
    try data.write(to: folder.appendingPathComponent("MovingDay.plist"))
    XCTAssertThrowsError(try file.read())
    try file.update(repairWith: [legacy]) { $0.publish(.typical(), legacy: [legacy]) }
    let restored = try file.read()
    XCTAssertEqual(restored.home, .typical())
    XCTAssertEqual(restored.things, [legacy, saved, queued])
    XCTAssertTrue(restored.hasMigratedThings)
  }

  func testConcurrentKeepsRespectNamesAndCapacity() throws {
    let file = try file()
    DispatchQueue.concurrentPerform(iterations: MyThings.max + 4) { i in
      do {
        try file.update {
          let dims = Dimensions(widthCm: Float(i + 1), depthCm: 2, heightCm: 3)
          if let updated = MyThings.keep($0.things, name: "Box", dims: dims) { $0.things = updated }
        }
      } catch { XCTFail(error.localizedDescription) }
    }
    let saved = try file.read().things
    XCTAssertEqual(saved.count, MyThings.max)
    XCTAssertEqual(Set(saved.map(\.name)).count, MyThings.max)
  }

  func testUnreadableHomeCanBeRebuiltWithoutReimportingTheLegacyList() throws {
    let saved = Thing(name: "Box", dims: Preset.washer.dimensions)
    let old = Thing(name: "Removed", dims: Preset.sofa3.dimensions)
    let encoded = try PropertyListEncoder().encode([saved])
    let list = try PropertyListSerialization.propertyList(from: encoded, format: nil)
    // The unversioned file, the current file with a damaged snapshot, and a future format.
    for version in [nil, 1, 2] as [Int?] {
      var plist: [String: Any] = ["things": list, "home": ["unit": "unknown"]]
      if let version {
        plist["formatVersion"] = version
        plist["hasMigratedThings"] = true
      }
      if version == 2 {
        let validHome = try PropertyListEncoder().encode(ListingHome.typical())
        plist["home"] = try PropertyListSerialization.propertyList(from: validHome, format: nil)
      }
      let data = try PropertyListSerialization.data(fromPropertyList: plist, format: .binary, options: 0)
      var contents = try PropertyListDecoder().decode(SharedHomeFile.Contents.self, from: data)
      XCTAssertNil(contents.home)
      XCTAssertEqual(contents.things, [saved])
      contents.publish(.typical(), legacy: [old])
      let repaired = try PropertyListEncoder().encode(contents)
      let fields = try XCTUnwrap(PropertyListSerialization.propertyList(from: repaired, format: nil) as? [String: Any])
      XCTAssertEqual(fields["formatVersion"] as? Int, 1)
      let restored = try PropertyListDecoder().decode(SharedHomeFile.Contents.self, from: repaired)
      XCTAssertEqual(restored.home, .typical())
      XCTAssertEqual(restored.things, [saved])
    }
  }
}
