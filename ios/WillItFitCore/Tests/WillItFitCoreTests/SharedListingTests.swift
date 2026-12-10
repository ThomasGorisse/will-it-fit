import XCTest
@testable import WillItFitCore

final class SharedListingTests: XCTestCase {
  private func read(_ parts: String...) -> SharedListing {
    SharedListing.read(parts, unit: .cm)
  }

  // Kotlin: launcher and empty or unsupported intents do nothing
  func testEmptyShareHasNoSizes() {
    XCTAssertEqual(read(), .manualEntry(name: "", sizes: nil))
    XCTAssertEqual(read(" \n "), .manualEntry(name: "", sizes: nil))
  }

  // Kotlin: share combines subject and CharSequence text while selection uses selected text
  func testSharedTitleAndSizesAnswerTheSavedHome() throws {
    guard case let .item(item) = read("Sofa", "200 x 90 x 85 cm") else { return XCTFail("Missing listing") }
    XCTAssertEqual(item, SellerItem(dimensions: D(200, 90, 85), name: "Sofa"))
    let home = Home(door: O(75, 204), hall: .typical, boot: .estate)
    let verdict = homeVerdict(movingDay(item.dimensions, home), bootTyped: false)
    XCTAssertEqual(verdict.passes.map(\.0), [.door, .hall])
    XCTAssertEqual(verdict.blockedAt?.0, .door)
    XCTAssertEqual(verdict.blockedAt?.1.marginCm, -10)
    XCTAssertEqual(read("Sofa", "https://example.com/item/42"), .manualEntry(name: "Sofa", sizes: nil))
    XCTAssertEqual(read("200 x 90 x 85 cm"), .item(SellerItem(dimensions: item.dimensions, name: "")))
  }

  // Kotlin: opening sharing and selecting our link keep the door and physical clearance
  func testEmbeddedCheckKeepsItsOwnSpaceAndClearance() throws {
    let url = SharedCheck.linkBase + "#o=76.2x76.2x76.2&door=78.74x203.2&u=in"
    for parts in [[url], ["Door", url], ["See (\(url)).", "40 x 50 x 60 cm"]] {
      guard case let .check(check) = SharedListing.read(parts, unit: .cm) else { return XCTFail() }
      let clearance = checkDoor(check.dims, try XCTUnwrap(check.door)).marginCm
      XCTAssertEqual(LengthUnit.inch.fromCm(clearance), 1, accuracy: 0.00001)
    }
  }

  // Kotlin: iOS door card attachment opens with the pictured deficit
  func testIncomingDoorCard() throws {
    guard case let .check(check) = read(SharedCheck.linkBase + "#o=80x80x80&door=75x200") else { return XCTFail() }
    XCTAssertEqual(checkDoor(check.dims, try XCTUnwrap(check.door)).marginCm, -5)
  }

  // Kotlin: links keep the named space in both fragment and query forms
  func testSharedSpaceLinks() {
    for (space, payload) in [(Space.door, "door=80x204"), (.boot, "boot=100x80x150x120x100"),
      (.hall, "hall=100x120x240"), (.lift, "lift=80x200x120x150x220"), (.stairs, "stairs=100x220x18x28x0")] {
      for separator in ["#", "?"] {
        guard case let .check(check) = read(SharedCheck.linkBase + separator + "o=200x90x85&" + payload) else { return XCTFail() }
        XCTAssertEqual(check.space, space)
      }
    }
    guard case let .check(check) = read(SharedCheck.linkBase + "#o=200x90x85") else { return XCTFail() }
    XCTAssertNil(check.space)
  }

  // Kotlin: unrelated malformed and invalid links are ignored
  func testOrdinaryURLsAndInvalidCheckLinks() {
    for url in ["https://example.com/item/42", "%%%", SharedCheck.linkBase, SharedCheck.linkBase + "#o=0x90x85"] {
      if case .check = read(url) { XCTFail(url) }
    }
    XCTAssertEqual(read("https://example.com/item/42"), .manualEntry(name: "", sizes: nil))
  }

  // Kotlin: fragment takes precedence over query and valid links take precedence over notes
  func testValidFragmentWins() {
    guard case let .check(check) = read(SharedCheck.linkBase + "?o=100x80x60#o=200x90x85&door=80x204") else { return XCTFail() }
    XCTAssertEqual(check.dims.widthCm, 200)
    XCTAssertEqual(check.space, .door)
  }

  // Kotlin: theSofaSharedBecomesItsNameWithoutTheShopOrTheLink
  func testShopAndLinkAreRemovedFromName() {
    XCTAssertEqual(SharedListing.listingName("KIVIK 3-seat sofa, Tibbleby beige/grey - IKEA\nhttps://example.com/42"),
                   "KIVIK 3-seat sofa, Tibbleby beige/grey")
    XCTAssertEqual(SharedListing.listingName("https://example.fr/p/42\nCanapé d'angle Oslo | Maison"), "Canapé d'angle Oslo")
    XCTAssertEqual(SharedListing.listingName("Sofa - three seats, grey velvet"), "Sofa - three seats, grey velvet")
  }

  // Kotlin: aSelectionOfSizesAloneHasNoName
  func testSizeLinesHaveNoName() {
    for text in ["220 x 95 x 85 cm", "W 220 cm, D 95 cm, H 85 cm", "https://example.com/sofa",
                 "Width: 220 cm, Depth: 95 cm, Height: 85 cm", "Largeur 220 cm × profondeur 95 cm × hauteur 85 cm"] {
      XCTAssertNil(SharedListing.listingName(text))
    }
  }

  func testPartialSizesAndOfflineSellerURL() {
    XCTAssertEqual(read("Width 70 cm"),
      .manualEntry(name: "", sizes: TextSizes(widthCm: 70, depthCm: nil, heightCm: nil)))
    XCTAssertEqual(read("https://thomasgorisse.github.io/willitfit/?o=60x60x85&name=Washer"),
                   .item(SellerItem(dimensions: D(60, 60, 85), name: "Washer")))
  }

  func testTitlesFromSharedTextAreSanitisedBeforeManualEntryOrItemDisplay() {
    let title = "Oak\u{202e}" + String(repeating: "a", count: 60)
    let clean = "Oak" + String(repeating: "a", count: 57)
    let item = SellerItem(dimensions: D(80, 70, 60), name: clean)
    XCTAssertEqual(read(title), .manualEntry(name: clean, sizes: nil))
    XCTAssertEqual(read(title, "80 x 70 x 60 cm"), .item(item))
    XCTAssertEqual(read(title, "https://thomasgorisse.github.io/willitfit/?o=80x70x60"), .item(item))
  }
}
