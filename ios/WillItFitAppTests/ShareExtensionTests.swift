import XCTest
import UniformTypeIdentifiers
import os
import WillItFitCore
@testable import WillItFitAppModel
@testable import WillItFit

final class ShareExtensionTests: XCTestCase {
  private func temporaryStorage() throws -> (UserDefaults, URL) {
    let id = UUID().uuidString
    let defaults = try XCTUnwrap(UserDefaults(suiteName: id))
    let folder = FileManager.default.temporaryDirectory.appendingPathComponent(id)
    try FileManager.default.createDirectory(at: folder, withIntermediateDirectories: false)
    addTeardownBlock {
      UserDefaults(suiteName: id)?.removePersistentDomain(forName: id)
      try FileManager.default.removeItem(at: folder)
    }
    return (defaults, folder)
  }

  func testProviderTitleTextAndWebURLReachListingReader() async throws {
    let item = NSExtensionItem()
    item.attributedTitle = NSAttributedString(string: "Chair")
    item.attachments = [
      NSItemProvider(object: "40 x 50 x 60 cm" as NSString),
      NSItemProvider(object: try XCTUnwrap(NSURL(string: "https://example.com/42")))
    ]
    let parts = await ShareInput.parts(from: [item])
    XCTAssertEqual(parts, ["Chair", "40 x 50 x 60 cm", "https://example.com/42"])
    XCTAssertEqual(SharedListing.read(parts, unit: .cm, current: Preset.sofa3.dimensions),
      .item(SellerItem(dimensions: Dimensions(widthCm: 40, depthCm: 50, heightCm: 60), name: "Chair")))

    let file = FileManager.default.temporaryDirectory.appendingPathComponent(UUID().uuidString)
    try "80 x 70 x 60 cm".write(to: file, atomically: true, encoding: .utf8)
    defer { try? FileManager.default.removeItem(at: file) }
    let attachment = NSItemProvider()
    attachment.registerFileRepresentation(forTypeIdentifier: UTType.utf8PlainText.identifier,
      fileOptions: [], visibility: .all) { completion in
      completion(file, false, nil)
      return nil
    }
    item.attachments = [attachment]
    let fileParts = await ShareInput.parts(from: [item])
    XCTAssertEqual(fileParts, ["Chair", "80 x 70 x 60 cm"])
  }

  @MainActor func testHostMigratesHomeAndSeesExtensionKeepsOnResume() throws {
    let (defaults, folder) = try temporaryStorage()
    let old = AppState(defaults: defaults)
    old.setUnit(.cm)
    old.check.edit(.doorWidth, text: "75")
    XCTAssertTrue(old.home.keep(name: "Box", dims: Preset.washer.dimensions))
    let file = SharedHomeFile(directory: folder)
    let app = AppState(defaults: defaults, sharedFile: file)
    let contents = try file.read()
    XCTAssertEqual(contents.home?.home.door.widthCm, 75)
    XCTAssertEqual(contents.things.map(\.name), ["Box"])
    let dims = Dimensions(widthCm: 80, depthCm: 80, heightCm: 80)
    try file.update { $0.things = MyThings.keep($0.things, name: "Box", dims: dims)! }
    app.home.refreshThings()
    XCTAssertEqual(app.home.things.map(\.name), ["Box", "Box (2)"])
    XCTAssertEqual(HomeStore(defaults: defaults).things, app.home.things)
    app.open(try XCTUnwrap(app.home.things.last), in: .door)
    XCTAssertEqual(app.check.name, "Box (2)")
    XCTAssertEqual(app.check.verdict?.marginCm, -5)
    let link = try XCTUnwrap(SellerItem(dimensions: dims, name: "Box").url)
    app.receive(link)
    XCTAssertEqual(app.listing, SellerItem(dimensions: dims, name: "Box"))
    XCTAssertEqual(app.home.listingHome(for: app.check).verdict(for: dims).worst, .door)
    app.receive(try XCTUnwrap(SellerItem(dimensions: dims, name: "").url))
    XCTAssertEqual(app.check.name, app.listing?.listingTitle)
    app.receive(try XCTUnwrap(URL(string: SharedCheck.linkBase + "#o=80x80x80&door=90x210")))
    XCTAssertNil(app.listing)
    XCTAssertEqual(try file.read().home?.home.door.widthCm, 75)
  }

  @MainActor func testListEditRetriesMigrationAfterTheFirstPublishFails() throws {
    let (defaults, folder) = try temporaryStorage()
    let legacy = MyThings.encode([Thing(name: "Box", dims: Preset.washer.dimensions)])
    defaults.set(legacy, forKey: "myThings")
    let early = Thing(name: "Shared", dims: Preset.sofa3.dimensions)
    try SharedHomeFile(directory: folder).update { $0.things = [early] }
    let attempts = OSAllocatedUnfairLock(initialState: 0)
    let file = SharedHomeFile(directory: folder) { data, url in
      let attempt = attempts.withLock { count in count += 1; return count }
      guard attempt > 1 else { throw CocoaError(.fileWriteOutOfSpace) }
      try data.write(to: url, options: .atomic)
    }
    let app = AppState(defaults: defaults, sharedFile: file)
    XCTAssertEqual(attempts.withLock { $0 }, 1)
    XCTAssertEqual(defaults.string(forKey: "myThings"), legacy)
    XCTAssertFalse(try file.read().hasMigratedThings)

    // The retry must read the persisted list even if the host's in-memory copy is stale.
    let updated = MyThings.decode(legacy) + [Thing(name: "Chair", dims: Preset.sofa2.dimensions)]
    defaults.set(MyThings.encode(updated), forKey: "myThings")
    XCTAssertTrue(app.home.updateThings { MyThings.rename($0, oldName: "Box", name: "Books") })
    XCTAssertEqual(try file.read().things.map(\.name), ["Books", "Chair", "Shared"])
    XCTAssertEqual(HomeStore(defaults: defaults).things.map(\.name), ["Books", "Chair", "Shared"])
    app.home.publish(app.check)
    XCTAssertNotNil(try file.read().home)
    let relaunched = AppState(defaults: defaults, sharedFile: file)
    XCTAssertEqual(relaunched.home.things.map(\.name), ["Books", "Chair", "Shared"])
  }

  @MainActor func testOnlyChangesToTheListingSnapshotWriteTheSharedFile() throws {
    let (defaults, folder) = try temporaryStorage()
    let writes = OSAllocatedUnfairLock(initialState: 0)
    let file = SharedHomeFile(directory: folder) { data, url in
      try data.write(to: url, options: .atomic)
      writes.withLock { $0 += 1 }
    }
    let app = AppState(defaults: defaults, sharedFile: file)
    app.check.name = "C"
    app.check.name = "Ch"
    app.check.space = .hall
    app.check.edit(.doorWidth, text: "")
    XCTAssertNil(defaults.data(forKey: "homeSizes"))
    XCTAssertEqual(writes.withLock { $0 }, 1)

    app.check.edit(.doorWidth, text: "75 cm")
    app.check.edit(.doorWidth, text: "75.00 cm")
    XCTAssertEqual(try file.read().home?.home.door.widthCm, 75)
    XCTAssertEqual(writes.withLock { $0 }, 2)

    app.check.edit(.objectHeight, text: "121 cm")
    XCTAssertEqual(try file.read().home?.current.heightCm, 121)
    XCTAssertEqual(writes.withLock { $0 }, 3)
  }
}
