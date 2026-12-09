import XCTest
import UIKit
import StoreKit
@testable import WillItFit
import WillItFitCore
import WillItFitAppModel

@MainActor final class AppIntegrationTests: XCTestCase {
  func testCardAttachmentReopensTheCheckedDoor() throws {
    var sender = CheckViewModel(unit: .cm)
    sender.name = "Cube"
    for field in MeasureField.object { sender.edit(field, text: "80") }
    sender.setCm(.doorWidth, 75)
    sender.setCm(.doorHeight, 200)
    let answer = try XCTUnwrap(sender.answer())
    guard case let .door(object, _, verdict) = answer.stage else { return XCTFail("Expected door card") }
    XCTAssertEqual(verdict.marginCm, -5)

    let card = ShareCard(picture: nil, answer: answer, objectName: sender.name,
      objectSizes: formatDimensions(object, sender.unit), space: sender.space.label, dark: false)
    let items = try XCTUnwrap(ShareCard.render(card, unit: sender.unit)).activityItems
    XCTAssertTrue(items.contains { $0 is UIImage })
    let url = try XCTUnwrap(items.compactMap { $0 as? URL }.first)
    let fixture = try XCTUnwrap(Bundle(for: Self.self).url(forResource: "ios-door-card-url", withExtension: "txt"))
    XCTAssertEqual(url.absoluteString, try String(contentsOf: fixture, encoding: .utf8).trimmingCharacters(in: .newlines))

    let suite = "CardLinkTests-\(UUID().uuidString)"
    let defaults = try XCTUnwrap(UserDefaults(suiteName: suite))
    defer { defaults.removePersistentDomain(forName: suite) }
    let recipient = AppState(defaults: defaults)
    recipient.check.setCm(.doorWidth, 90)
    recipient.receive(url)
    XCTAssertEqual(recipient.path, [.check])
    guard case let .door(_, _, reopened) = recipient.check.answer()?.stage else { return XCTFail("Expected door check") }
    XCTAssertEqual(reopened.marginCm, -5)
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
