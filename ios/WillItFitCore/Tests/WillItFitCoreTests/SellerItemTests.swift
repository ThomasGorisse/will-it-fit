import Foundation
import XCTest
@testable import WillItFitCore

final class SellerItemTests: XCTestCase {
  func testSellerURLAndFormDecoding() throws {
    let item = try XCTUnwrap(SellerItem.parse(url: URL(string: "https://thomasgorisse.github.io/willitfit/?o=170x90x85&name=Oak+%26+steel%2B")!))
    XCTAssertEqual(item.name, "Oak & steel+")
    XCTAssertEqual(item.dimensions, Dimensions(widthCm: 170, depthCm: 90, heightCm: 85))
  }
  func testFirstDuplicateWinsLikeURLSearchParams() {
    XCTAssertEqual(SellerItem.parse(query: "o=1x2x3&o=4x5x6&name=first&name=second")?.name, "first")
    XCTAssertEqual(SellerItem.parse(query: "o=1x2x3&o=4x5x6")?.dimensions.widthCm, 1)
    XCTAssertNil(SellerItem.parse(query: "o=bad&o=4x5x6"))
    XCTAssertNotNil(SellerItem.parse(query: "%6f=1x2x3"))
  }
  func testCompleteDecimalAndBounds() {
    for value in ["1x2x1000", "01x2.x003", "0000001x0000002x0000003"] {
      XCTAssertNotNil(SellerItem.parse(query: "o=\(value)"), value)
    }
    for value in ["0x2x3", "1000.01x2x3", "1x2x3junk", "1e2x2x3", "+1x2x3", "1X2X3",
                  "1x2", "1x2x3x4", "NaNx2x3", "infx2x3", "1,5x2x3", "1..x2x3", "１x2x3",
                  "00000001x2x3", ".999999x2x3", "1x x3"] {
      XCTAssertNil(SellerItem.parse(query: "o=\(value)"), value)
    }
  }
  func testNameControlsAndCodePointLimit() {
    let raw = " \u{0000}Oak\u{0085}\u{200b}\u{202e}\u{2066}\u{feff} chair \n"
    XCTAssertEqual(SellerItem.sanitiseName(raw), "Oak chair")
    XCTAssertEqual(SellerItem.sanitiseName(String(repeating: "😀", count: 61)).unicodeScalars.count, 60)
    XCTAssertEqual(SellerItem.sanitiseName(String(repeating: "e\u{301}", count: 31)).unicodeScalars.count, 60)
    XCTAssertEqual(SellerItem.parse(query: "o=1x2x3&name=%ZZ+")?.name, "%ZZ")
    XCTAssertEqual(SellerItem.parse(query: "o=1x2x3&name=%FF")?.name, "�")
  }
  func testHostSchemeAndPathRestrictions() {
    for text in ["http://thomasgorisse.github.io/willitfit/?o=1x2x3", "https://evil.example/willitfit/?o=1x2x3",
                 "https://thomasgorisse.github.io/other/?o=1x2x3", "https://user@thomasgorisse.github.io/willitfit/?o=1x2x3",
                 "https://thomasgorisse.github.io:444/willitfit/?o=1x2x3"] {
      XCTAssertNil(SellerItem.parse(url: URL(string: text)!))
    }
  }
  func testExportRoundTripAndAlwaysCm() throws {
    let item = SellerItem(dimensions: Dimensions(widthCm: 10.14, depthCm: 25.4, heightCm: 1000), name: "C++ & oak")
    let url = try XCTUnwrap(item.url)
    let parsed = try XCTUnwrap(SellerItem.parse(url: url))
    XCTAssertEqual(parsed.name, item.name)
    XCTAssertEqual(parsed.dimensions.widthCm, 10.1)
    XCTAssertEqual(parsed.dimensions.depthCm, 25.4)
    XCTAssertEqual(parsed.dimensions.heightCm, 1000)
  }
}
