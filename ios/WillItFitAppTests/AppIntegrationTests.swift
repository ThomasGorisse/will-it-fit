import XCTest
import UIKit
@testable import WillItFit
import WillItFitCore
import WillItFitAppModel

@MainActor final class AppIntegrationTests: XCTestCase {
  func testCompiledEnglishCataloguesAndSharedChecklistRespectTheRegion() throws {
    let app = Bundle.main
    for preference in ["en", "en-US", "en-GB", "en-AU", "en-NZ", "en-IE", "en-IN"] {
      let language = try XCTUnwrap(Bundle.preferredLocalizations(from: app.localizations,
        forPreferences: [preference]).first)
      let british = !["en", "en-US"].contains(preference)
      XCTAssertEqual(language, british ? preference : "en")
      let path = try XCTUnwrap(app.path(forResource: language, ofType: "lproj"))
      let bundle = try XCTUnwrap(Bundle(path: path))
      func localized(_ key: String) -> String {
        bundle.localizedString(forKey: key, value: nil, table: nil)
      }
      XCTAssertEqual(localized(Space.boot.title), british ? "Car boot" : "Car trunk")
      XCTAssertEqual(localized(Space.lift.title), british ? "Lift" : "Elevator")
      XCTAssertEqual(localized("Centimeters"), british ? "Centimetres" : "Centimeters")
      XCTAssertEqual(localized("Check the elevator entrance."),
        british ? "Check the lift entrance." : "Check the elevator entrance.")
      let pass = Pass(fits: true, isTight: false, marginCm: 20)
      let row = MovingDayRow(door: pass, hall: pass, boot: pass, lift: pass)
      let text = movingDayChecklist([(Thing(name: "Box", dims: Preset.sofa3.dimensions), row)],
        unit: .cm, door: "Door", turn: "Hallway", car: localized(Space.boot.title),
        bootTyped: true, lift: localized(Space.lift.title))
      XCTAssertTrue(text.contains(british ? "Lift ✓" : "Elevator ✓"))
      XCTAssertTrue(text.contains(british ? "Car boot ✓" : "Car trunk ✓"))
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
    state.check.setCm(.hallHeight, 250, measured: true)
    XCTAssertEqual(state.check.inputs[.hallWidth]?.cm, 85)
    XCTAssertEqual(AppState(defaults: defaults).check.inputs[.hallWidth]?.cm, 110)
    state.path = []
    XCTAssertEqual(state.check.inputs, original.inputs)
    state.check.setCm(.hallWidth, 115)
    XCTAssertEqual(AppState(defaults: defaults).check.inputs[.hallWidth]?.cm, 115)
  }

  func testDoorMeasurementFromEitherLinkStaysInTheWorkingCopy() throws {
    let suite = "LinkedDoor-\(UUID().uuidString)"
    let defaults = try XCTUnwrap(UserDefaults(suiteName: suite))
    defer { defaults.removePersistentDomain(forName: suite) }
    let state = AppState(defaults: defaults)
    state.setUnit(.cm)
    state.check.setCm(.doorWidth, 70)
    for link in [SharedCheck.linkBase + "#o=80x80x80&door=90x210",
                 "https://thomasgorisse.github.io/willitfit/?o=80x80x80&name=Cube"] {
      state.receive(try XCTUnwrap(URL(string: link)))
      let width: Float = link.contains("/check/") ? 90 : 70
      state.check.setCm(.doorHeight, 205, measured: true)
      XCTAssertEqual(state.check.inputs[.doorWidth]?.cm, width)
      XCTAssertEqual(state.check.inputs[.doorHeight]?.cm, 205)
      state.path = []
      for home in [state, AppState(defaults: defaults)] {
        XCTAssertEqual(home.check.inputs[.doorWidth]?.cm, 70)
        XCTAssertEqual(home.check.inputs[.doorHeight]?.cm, 200)
      }
    }
  }

  func testSecondImportStartsFromSavedHomeInCurrentUnit() throws {
    let suite = "ConsecutiveLinks-\(UUID().uuidString)"
    let defaults = try XCTUnwrap(UserDefaults(suiteName: suite))
    defer { defaults.removePersistentDomain(forName: suite) }
    let state = AppState(defaults: defaults)
    state.check.setCm(.doorWidth, 70)
    state.receive(try XCTUnwrap(URL(string: SharedCheck.linkBase + "#o=80x80x80&door=90x210")))
    XCTAssertEqual(state.check.verdict?.marginCm, 10)
    state.setUnit(.inch)
    state.receive(try XCTUnwrap(URL(string: SharedCheck.linkBase + "#o=80x80x80&hall=100x100x240")))
    state.check.space = .door
    XCTAssertEqual(state.check.unit, .inch)
    XCTAssertEqual(state.check.inputs[.doorWidth]?.cm, 70)
    XCTAssertEqual(state.check.verdict?.marginCm, -10)
  }

  func testCardWithoutALinkSharesOnlyTheRenderedImage() {
    let image = UIImage()
    let answer = FitAnswer(tone: .fits, headline: "", detail: "", stage: nil, hall: nil)
    let card = ShareImage.card(image: image, answer: answer, unit: .cm)
    XCTAssertEqual(card.activityItems.count, 1)
    XCTAssertTrue((card.activityItems.first as? UIImage) === image)
  }

  func testExampleCardReopensWithOnlyTheObjectForEveryExampleSpace() throws {
    let suite = "ExampleCard-\(UUID().uuidString)"
    let defaults = try XCTUnwrap(UserDefaults(suiteName: suite))
    defer { defaults.removePersistentDomain(forName: suite) }
    let sender = AppState(defaults: defaults)
    sender.setUnit(.inch)
    sender.open(.sofa3)
    let object = try XCTUnwrap(sender.check.object)
    for space in [Space.door, .hall, .lift, .stairs] {
      sender.check.space = space
      let isExample = sender.exampleTitle != nil
      XCTAssertTrue(isExample)
      let answer = try XCTUnwrap(sender.check.answer(isExample: isExample))
      let card = ShareImage.card(image: UIImage(), answer: answer, unit: .inch, isExample: isExample)
      let url = try XCTUnwrap(card.activityItems.last as? URL)
      XCTAssertEqual(url.absoluteString, SharedCheck(dims: object, unit: .inch).link())
      let receiver = AppState(defaults: defaults)
      receiver.receive(url)
      XCTAssertTrue(receiver.check.needsSpaceChoice)
      receiver.check.space = space
      XCTAssertNotNil(receiver.exampleTitle)
    }
  }

  func testCardAttachmentReopensThePicturedDoorCheck() throws {
    let suite = "CardLink-\(UUID().uuidString)"
    let defaults = try XCTUnwrap(UserDefaults(suiteName: suite))
    defer { defaults.removePersistentDomain(forName: suite) }
    let receiver = AppState(defaults: defaults)
    receiver.check.setCm(.doorWidth, 90)
    var sender = CheckViewModel()
    for field in MeasureField.object { sender.edit(field, text: "80") }
    sender.setCm(.doorWidth, 75)
    let answer = try XCTUnwrap(sender.answer())
    let card = ShareImage.card(image: UIImage(), answer: answer, unit: sender.unit)
    let url = try XCTUnwrap(card.activityItems.last as? URL)
    XCTAssertEqual(url.absoluteString, SharedCheck.linkBase + "#o=80x80x80&door=75x200")
    receiver.receive(url)
    XCTAssertEqual(receiver.path, [.check])
    XCTAssertEqual(receiver.check.space, .door)
    XCTAssertEqual(receiver.check.answer()?.tone, answer.tone)
    XCTAssertEqual(receiver.check.verdict?.marginCm, -5)
  }

  func testSpaceChoiceUsesTheImportedObjectNameInFrench() throws {
    let resources = try XCTUnwrap(Bundle.main.url(forResource: "fr", withExtension: "lproj"))
    let french = try XCTUnwrap(Bundle(url: resources))
    var check = CheckViewModel()
    let shared = try XCTUnwrap(SharedCheck.parse("o=70x70x70"))
    check.importCheck(shared, bundle: french)
    XCTAssertTrue(check.needsSpaceChoice)
    XCTAssertEqual(check.name, "Objet partagé")
  }

  func testIncomingStairsShowTheSenderFlightAndShareItsCanonicalDimensions() throws {
    let suite = "StairsLink-\(UUID().uuidString)"
    let defaults = try XCTUnwrap(UserDefaults(suiteName: suite))
    defer { defaults.removePersistentDomain(forName: suite) }
    let state = AppState(defaults: defaults)
    state.setUnit(.cm)
    state.receive(try XCTUnwrap(URL(string: SharedCheck.linkBase + "#o=70x70x70&stairs=65x200x18x25x0")))
    XCTAssertEqual(state.path, [.check])
    XCTAssertEqual(state.check.object?.widthCm, 70)
    XCTAssertEqual(state.check.checkTitle, Space.stairs.label)
    XCTAssertEqual(state.check.verdict?.marginCm, -5)
    let answer = try XCTUnwrap(state.check.answer())
    XCTAssertEqual(answer.tone, .fails)
    XCTAssertNil(state.exampleTitle)
    let card = ShareImage.card(image: UIImage(), answer: answer, unit: .cm)
    XCTAssertEqual(card.url?.absoluteString, SharedCheck.linkBase + "#o=70x70x70&stairs=65x200x18x25x0")
    state.check.space = .door
    XCTAssertEqual(state.check.checkTitle, Space.door.label)
    XCTAssertEqual(state.check.verdict?.marginCm, 8)
    XCTAssertEqual(state.check.answer()?.tone, .fits)
  }

  func testTypicalCarsAreSaidInWordsNotInCode() {
    XCTAssertEqual(BootPreset.allCases.filter { $0.label.contains("_") || $0.label == $0.rawValue.capitalized && $0.generic }, [])
    XCTAssertEqual(BootPreset.genericEstate.label, String(localized: "Station wagon"))
    XCTAssertEqual(BootPreset.clio.label, "Renault Clio")
  }

  func testAndroidFordLinkShowsItsProfileOnlyForMatchingDimensions() throws {
    let suite = "VehicleLink-\(UUID().uuidString)"
    let defaults = try XCTUnwrap(UserDefaults(suiteName: suite))
    defer { defaults.removePersistentDomain(forName: suite) }
    let state = AppState(defaults: defaults)
    let link = SharedCheck.linkBase + "#o=54.38x54.38x54.38&boot=128.524x54.356x170.434x128.524x54.356&bootId=f150"
    state.receive(try XCTUnwrap(URL(string: link)))
    XCTAssertEqual(state.check.carLabel, "Ford F-150")
    XCTAssertNil(state.check.importedBoot)
    XCTAssertNotNil(state.check.car?.sourceUrl)
    XCTAssertEqual(try XCTUnwrap(state.check.verdict).marginCm, -0.024, accuracy: 0.00001)
    let card = ShareImage.card(image: UIImage(), answer: try XCTUnwrap(state.check.answer()),
      unit: .cm, bootPreset: state.check.car)
    XCTAssertEqual((card.activityItems.last as? URL)?.absoluteString, link)
    state.receive(try XCTUnwrap(URL(string: link.replacingOccurrences(of: "54.356&", with: "55&"))))
    XCTAssertEqual(state.check.carLabel, String(localized: "Car trunk"))
    XCTAssertEqual(state.check.importedBoot?.heightCm, 55)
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
