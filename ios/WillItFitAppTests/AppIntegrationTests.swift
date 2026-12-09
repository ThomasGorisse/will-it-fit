import XCTest
import StoreKit
@testable import WillItFit
import WillItFitCore
import WillItFitAppModel

@MainActor final class AppIntegrationTests: XCTestCase {
  func testSharedStairsShowNoDoorAnswerUntilDoorIsChosen() throws {
    let suite = "SharedStairsTests-\(UUID().uuidString)"
    let defaults = try XCTUnwrap(UserDefaults(suiteName: suite))
    defer { defaults.removePersistentDomain(forName: suite) }
    let state = AppState(defaults: defaults)
    state.setUnit(.cm)
    state.receive(try XCTUnwrap(URL(string: SharedCheck.linkBase + "#o=70x70x70&stairs=65x200x18x25x0")))

    XCTAssertEqual(state.path, [.check])
    XCTAssertEqual(state.check.checkTitle, String(localized: "Stairs still need checking"))
    XCTAssertNil(state.check.answer()?.headline)
    state.check.space = .door
    XCTAssertEqual(state.check.checkTitle, Space.door.label)
    XCTAssertEqual(state.check.answer()?.headline, String(localized: "Yes, it goes through"))
    XCTAssertEqual(state.check.verdict?.marginCm, 8)
  }

  func testAndroidCheckAndAREditsDoNotOverwriteTheSavedHome() throws {
    let suite = "SharedCheckTests-\(UUID().uuidString)"
    let defaults = try XCTUnwrap(UserDefaults(suiteName: suite))
    defer { defaults.removePersistentDomain(forName: suite) }
    let state = AppState(defaults: defaults)
    state.setUnit(.cm) // The typed "85" below is in centimetres, whatever the simulator's locale.
    state.check.setCm(.hallWidth, 110)
    let original = state.check
    state.receive(try XCTUnwrap(URL(string: SharedCheck.linkBase + "#o=200x30x180&hall=80x140x240")))
    XCTAssertEqual(state.path, [.check])
    XCTAssertEqual(state.check.space, .hall)
    XCTAssertEqual(state.check.inputs[.hallWidth]?.cm, 80)
    state.check.edit(.hallWidth, text: "85")
    state.check.setCm(.hallHeight, 250) // Same route as the AR tape.
    XCTAssertEqual(state.check.inputs[.hallWidth]?.cm, 85)
    XCTAssertEqual(AppState(defaults: defaults).check.inputs[.hallWidth]?.cm, 110)
    state.path = []
    XCTAssertEqual(state.check.inputs, original.inputs)
    state.check.setCm(.hallWidth, 115)
    XCTAssertEqual(AppState(defaults: defaults).check.inputs[.hallWidth]?.cm, 115)
  }

  func testSharedLiftScanAndUnitChangesStayInTheWorkingCopy() throws {
    let suite = "SharedLiftTests-\(UUID().uuidString)"
    let defaults = try XCTUnwrap(UserDefaults(suiteName: suite))
    defer { defaults.removePersistentDomain(forName: suite) }
    let state = AppState(defaults: defaults)
    state.check.setCm(.liftWidth, 120)
    state.receive(try XCTUnwrap(URL(string: SharedCheck.linkBase + "#o=60x60x85&lift=80x200x100x125x210")))
    XCTAssertTrue(state.check.useOpening(ScannedOpening(widthCm: 90, heightCm: 215)))
    XCTAssertEqual(state.check.inputs[.liftWidth]?.cm, 100)
    state.setUnit(.inch); state.setUnit(.cm)
    XCTAssertEqual(state.check.inputs[.liftDoorWidth]?.cm, 90)
    XCTAssertEqual(AppState(defaults: defaults).check.inputs[.liftWidth]?.cm, 120)
    XCTAssertNil(state.linkError)
  }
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
