import XCTest
import StoreKit
@testable import WillItFit
import WillItFitCore
import WillItFitAppModel

@MainActor final class AppIntegrationTests: XCTestCase {
  func testTapingOnlyTheHeightOfAReceivedDoorLeavesMyHomeIntactAfterClosingAndRestarting() throws {
    let suite = "SharedDoorTests-\(UUID().uuidString)"
    let defaults = try XCTUnwrap(UserDefaults(suiteName: suite))
    defer { defaults.removePersistentDomain(forName: suite) }
    let state = AppState(defaults: defaults)
    state.check.setCm(.doorWidth, 70)
    state.check.setCm(.doorHeight, 200)
    state.receive(try XCTUnwrap(URL(string: SharedCheck.linkBase + "#o=80x80x80&door=90x210")))
    let cube = try XCTUnwrap(state.check.object)
    state.path.append(.measure)
    state.check.setCm(.doorHeight, 205)
    state.path.removeLast()
    XCTAssertEqual(state.path, [.check])
    XCTAssertEqual(state.check.inputs[.doorWidth]?.cm, 90)
    XCTAssertEqual(state.check.inputs[.doorHeight]?.cm, 205)
    XCTAssertEqual(state.check.verdict?.marginCm, 10)

    state.path = []
    for app in [state, AppState(defaults: try XCTUnwrap(UserDefaults(suiteName: suite)))] {
      app.path.append(.myHome)
      let door = app.home.home(for: app.check).door
      XCTAssertEqual(door, Door(widthCm: 70, heightCm: 200))
      XCTAssertEqual(checkDoor(cube, door).marginCm, -10)
      XCTAssertEqual(app.check.inputs[.doorWidth]?.cm, 70)
      XCTAssertEqual(app.check.inputs[.doorHeight]?.cm, 200)
    }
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
