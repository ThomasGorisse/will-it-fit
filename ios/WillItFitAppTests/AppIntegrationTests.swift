import XCTest
import StoreKit
@testable import WillItFit
import WillItFitCore
import WillItFitAppModel

@MainActor final class AppIntegrationTests: XCTestCase {
  func testSellerLinkOpensCheckWithDimensions() {
    let state = AppState()
    state.receive(URL(string: "https://thomasgorisse.github.io/willitfit/?o=60x60x85&name=Washer")!)
    XCTAssertEqual(state.path, [.check])
    XCTAssertEqual(state.check.name, "Washer")
    XCTAssertEqual(state.check.object?.widthCm, 60)
  }
  func testInvalidLinkDoesNotReplaceCurrentObject() {
    let state = AppState()
    let before = state.check.object
    state.receive(URL(string: "https://thomasgorisse.github.io/willitfit/?o=bad")!)
    XCTAssertEqual(state.check.object, before)
    XCTAssertNotNil(state.linkError)
  }
}
