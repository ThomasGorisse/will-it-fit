import Foundation
import XCTest
import WillItFitCore
import WillItFitAppModel

final class VocabularyTests: XCTestCase {
  private var ios: URL {
    URL(fileURLWithPath: #filePath).deletingLastPathComponent().deletingLastPathComponent()
      .deletingLastPathComponent().deletingLastPathComponent()
  }
  private func source(_ name: String) throws -> String {
    try String(contentsOf: ios.appendingPathComponent("WillItFitApp/\(name).swift"), encoding: .utf8)
  }
  private func catalogue() throws -> [String: Any] {
    let data = try Data(contentsOf: ios.appendingPathComponent("WillItFitApp/Localizable.xcstrings"))
    return try XCTUnwrap((JSONSerialization.jsonObject(with: data) as? [String: Any])?["strings"] as? [String: Any])
  }
  private func value(_ strings: [String: Any], _ key: String, _ language: String) throws -> String {
    let entry = strings[key] as? [String: Any]
    let translations = entry?["localizations"] as? [String: Any]
    let translation = translations?[language] as? [String: Any]
    return try XCTUnwrap((translation?["stringUnit"] as? [String: Any])?["value"] as? String, "\(language)/\(key)")
  }

  func testCanonicalNamesAndFourPassageHomeCopyInEveryLanguage() throws {
    // iOS checks four spaces (no stairs yet): the home copy names exactly those four.
    let keys = ["Door", "Hallway", "Lift", "Car boot"]
    let names = [
      "en": keys,
      "fr": ["Porte", "Couloir", "Ascenseur", "Coffre"],
      "de": ["Tür", "Flur", "Aufzug", "Kofferraum"],
      "es": ["Puerta", "Pasillo", "Ascensor", "Maletero"],
      "it": ["Porta", "Corridoio", "Ascensore", "Bagagliaio"],
      "pt-BR": ["Porta", "Corredor", "Elevador", "Porta-malas"],
    ]
    let strings = try catalogue()
    for alias in ["Hall", "Boot", "Stairs", "Double bed 140", "Double bed 160"] { XCTAssertNil(strings[alias]) }
    for (language, expected) in names {
      XCTAssertEqual(try keys.map { try value(strings, $0, language) }, expected, language)
      for key in ["Door, Hallway, Lift, Car boot?", "Door, Hallway, Lift, Car boot. Pick the object."] {
        let copy = try value(strings, key, language)
        let list = copy.components(separatedBy: ". ")[0]
          .trimmingCharacters(in: CharacterSet(charactersIn: "¿? \u{00A0}\u{202F}"))
        XCTAssertEqual(list.components(separatedBy: ", "), expected, "\(language)/\(key)")
      }
      for key in ["Double bed", "King bed"] {
        let bed = try value(strings, key, language)
        XCTAssertFalse(bed.contains("140") || bed.contains("160"))
      }
      let explanation = try value(strings, "Measured by the Research Institute for Disabled Consumers (RiDC) · interior height estimated. Check your own car.", language)
      XCTAssertGreaterThan(explanation.count, 100)
    }
    let screen = try source("Screens")
    XCTAssertTrue(screen.contains("Text($0.label).tag($0)"))
    XCTAssertFalse(screen.contains("$0.short"))
    XCTAssertFalse(try source("MeasureView").contains("For a hall,"))
    XCTAssertEqual(Space.hall.title, "Hallway")
    XCTAssertEqual(Preset.bed140.title, "Double bed")
    XCTAssertEqual(Preset.bed160.title, "King bed")
  }

  func testEstimateAppearsOnceOnlyForAGenericSelectionAndRowsCanWrap() throws {
    let screen = try source("Screens")
    let picker = try XCTUnwrap(screen.components(separatedBy: "struct CarPicker: View").last)
      .components(separatedBy: "struct PassView: View")[0]
    let note = "Estimated planning values. Measure your own car to confirm."
    XCTAssertEqual(picker.components(separatedBy: note).count - 1, 1)
    XCTAssertTrue(picker.contains("if state.check.car.generic {\n        Text(\"\(note)\")"))
    let rows = picker.components(separatedBy: "ForEach(BootPreset.vehicles")[1].components(separatedBy: "}.accessibilityIdentifier")[0]
    XCTAssertFalse(rows.contains(note))
    XCTAssertTrue(rows.contains(".multilineTextAlignment(.leading)"))
    XCTAssertTrue(rows.contains(".fixedSize(horizontal: false, vertical: true)"))
    let strings = try catalogue()
    for language in ["en", "fr", "de", "es", "it", "pt-BR"] {
      let translated = try value(strings, note, language)
      let occurrences = strings.values.filter { entry in
        let localizations = (entry as? [String: Any])?["localizations"] as? [String: Any]
        let localized = localizations?[language] as? [String: Any]
        return (localized?["stringUnit"] as? [String: Any])?["value"] as? String == translated
      }
      XCTAssertEqual(occurrences.count, 1, language)
      let hint = try value(strings, "This check uses the full dimensions of your sofa. If you remove its legs, enter the new height and check again.", language)
      XCTAssertFalse(hint.lowercased().contains("tilt"))
    }
  }

  func testDisplayPrecisionNeverRoundsMeasurementsOrHidesAnOversizeMargin() throws {
    XCTAssertEqual(formatDimensions(Preset.sofa3.dimensions, .inch), "87 × 37 × 33 in")
    XCTAssertEqual(formatLength(204, .inch), "80 in")
    XCTAssertEqual(formatMargin(-8, .inch), "3 in")
    XCTAssertEqual(formatMargin(-0.4, .inch), "0.2 in")
    for unit in LengthUnit.allCases {
      XCTAssertEqual(formatMargin(0, unit), "0 \(unit.symbol)")
      for sign in [Float(-1), Float(1)] {
        XCTAssertEqual(formatMargin(unit.toCm(sign * 0.01), unit), "< 0.1 \(unit.symbol)")
        XCTAssertEqual(formatMargin(unit.toCm(sign * 0.06), unit), "0.1 \(unit.symbol)")
        XCTAssertEqual(formatMargin(unit.toCm(sign * 0.4), unit), "0.4 \(unit.symbol)")
        XCTAssertEqual(formatMargin(unit.toCm(sign * 0.9), unit), "0.9 \(unit.symbol)")
        XCTAssertEqual(formatMargin(unit.toCm(sign), unit), "1 \(unit.symbol)")
        for n in 1...1000 { XCTAssertNotEqual(formatMargin(sign * Float(n) / 1000, unit), "0 \(unit.symbol)") }
      }
    }
    var vm = CheckViewModel(unit: .inch)
    vm.edit(.objectWidth, text: "34.5")
    let before = try XCTUnwrap(vm.object)
    let verdict = vm.verdict
    _ = formatDimensions(before, .inch)
    vm.setUnit(.cm)
    vm.setUnit(.inch)
    XCTAssertEqual(vm.object, before)
    XCTAssertEqual(vm.verdict?.marginCm, verdict?.marginCm)
    XCTAssertEqual(vm.inputs[.objectWidth]?.text, "34.5")
    XCTAssertEqual(formatFieldNumber(87.63, .inch), "34.5")
    XCTAssertTrue(try source("FitAnswer").contains("formatMargin(value, u)"))
  }
}
