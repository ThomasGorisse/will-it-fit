import XCTest
import UniformTypeIdentifiers
import WillItFitCore
import WillItFitAppModel
@testable import WillItFit

final class ShareExtensionTests: XCTestCase {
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
    let id = UUID().uuidString
    let defaults = try XCTUnwrap(UserDefaults(suiteName: id))
    let folder = FileManager.default.temporaryDirectory.appendingPathComponent(id)
    try FileManager.default.createDirectory(at: folder, withIntermediateDirectories: false)
    defer { defaults.removePersistentDomain(forName: id); try? FileManager.default.removeItem(at: folder) }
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
}
