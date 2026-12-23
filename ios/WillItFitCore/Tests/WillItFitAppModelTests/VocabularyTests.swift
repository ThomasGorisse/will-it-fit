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
    let translation = (translations?[language] ?? (language.hasPrefix("en-") ? translations?["en"] : nil)) as? [String: Any]
    return try XCTUnwrap((translation?["stringUnit"] as? [String: Any])?["value"] as? String, "\(language)/\(key)")
  }

  func testCanonicalNamesAndFivePassageHomeCopyInEveryLanguage() throws {
    let keys = ["Door", "Hallway", "Stairs", "Elevator", "Car trunk"]
    let names = [
      "en": keys,
      "en-GB": ["Door", "Hallway", "Stairs", "Lift", "Car boot"],
      "en-AU": ["Door", "Hallway", "Stairs", "Lift", "Car boot"],
      "en-NZ": ["Door", "Hallway", "Stairs", "Lift", "Car boot"],
      "en-IE": ["Door", "Hallway", "Stairs", "Lift", "Car boot"],
      "en-IN": ["Door", "Hallway", "Stairs", "Lift", "Car boot"],
      "fr": ["Porte", "Couloir", "Escalier", "Ascenseur", "Coffre"],
      "de": ["Tür", "Flur", "Treppe", "Aufzug", "Kofferraum"],
      "es": ["Puerta", "Pasillo", "Escalera", "Ascensor", "Maletero"],
      "it": ["Porta", "Corridoio", "Scale", "Ascensore", "Bagagliaio"],
      "pt-BR": ["Porta", "Corredor", "Escada", "Elevador", "Porta-malas"],
    ]
    let strings = try catalogue()
    for alias in ["Hall", "Boot", "Double bed 140", "Double bed 160"] { XCTAssertNil(strings[alias]) }
    for (language, expected) in names {
      XCTAssertEqual(try keys.map { try value(strings, $0, language) }, expected, language)
      for key in ["Door, Hallway, Stairs, Elevator, Car trunk?", "Door, Hallway, Stairs, Elevator, Car trunk. Pick the object."] {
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
    XCTAssertTrue(screen.contains("titles: Self.order.map(\\.label)"))
    XCTAssertFalse(screen.contains("$0.short"))
    XCTAssertFalse(try source("MeasureView").contains("For a hall,"))
    XCTAssertEqual(Space.hall.title, "Hallway")
    XCTAssertEqual(Preset.bed140.title, "Double bed")
    XCTAssertEqual(Preset.bed160.title, "King bed")
  }

  func testEnglishRegionMatchingAndVocabulary() throws {
    let strings = try catalogue()
    let british = ["en-GB", "en-AU", "en-NZ", "en-IE", "en-IN"]
    let available = ["en", "fr", "de", "es", "it", "pt-BR"] + british
    for preference in ["en", "en-US", "en-CA"] + british {
      let language = try XCTUnwrap(Bundle.preferredLocalizations(from: available,
        forPreferences: [preference]).first)
      XCTAssertEqual(language, british.contains(preference) ? preference : "en", preference)
      let isBritish = british.contains(preference)
      for (key, uk) in [("Car trunk", "Car boot"), ("Elevator", "Lift"),
        ("Centimeters", "Centimetres"),
        ("It fits inside the cabin. Check the space to maneuver through the door.",
         "It fits inside the cabin. Check the space to manoeuvre through the door.")] {
        XCTAssertEqual(try value(strings, key, language), isBritish ? uk : key, preference)
      }
      // The verb is the same in both dialects.
      XCTAssertEqual(try value(strings, "Before you lift", language), "Before you lift")
    }
    // Apple's dialect fallback can prefer British English for an unshipped region.
    XCTAssertEqual(Bundle.preferredLocalizations(from: available,
      forPreferences: ["en-SG"]).first, "en-GB")
    XCTAssertEqual(Space.lift.title, "Elevator")
    XCTAssertEqual(Space.boot.title, "Car trunk")
  }

  func testEstimateAppearsOnceOnlyForAGenericSelectionAndRowsCanWrap() throws {
    let screen = try source("Screens")
    let start = try XCTUnwrap(screen.range(of: "struct CarPicker: View"))
    let end = try XCTUnwrap(screen.range(of: "struct SettingsView: View", range: start.upperBound..<screen.endIndex))
    let picker = String(screen[start.upperBound..<end.lowerBound])
    let note = "Estimated planning values. Measure your own car to confirm."
    XCTAssertEqual(picker.components(separatedBy: note).count - 1, 1)
    XCTAssertTrue(picker.contains("else if state.check.car.generic {\n        Text(\"\(note)\")"))
    XCTAssertTrue(picker.contains("if state.check.importedBoot == nil { estimate }"))
    let rowStart = try XCTUnwrap(picker.range(of: "private func catalogueRow("))
    let rowEnd = try XCTUnwrap(picker.range(of: "private var estimate:", range: rowStart.upperBound..<picker.endIndex))
    let rows = String(picker[rowStart.lowerBound..<rowEnd.lowerBound])
    XCTAssertFalse(rows.contains(note))
    XCTAssertTrue(rows.contains(".multilineTextAlignment(.leading)"))
    XCTAssertFalse(rows.contains(".lineLimit(1)"))
    let strings = try catalogue()
    // The check takes the legs off itself: nobody is told to type the new height any more.
    XCTAssertNil(strings["This check uses the full dimensions of your sofa. If you remove its legs, enter the new height and check again."])
    for language in ["en", "fr", "de", "es", "it", "pt-BR"] {
      let translated = try value(strings, note, language)
      let occurrences = strings.values.filter { entry in
        let localizations = (entry as? [String: Any])?["localizations"] as? [String: Any]
        let localized = localizations?[language] as? [String: Any]
        return (localized?["stringUnit"] as? [String: Any])?["value"] as? String == translated
      }
      XCTAssertEqual(occurrences.count, 1, language)
      let hint = try value(strings, "%@ is a typical height: measure yours.", language)
      XCTAssertTrue(hint.contains("%@"), language)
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
