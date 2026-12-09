import Foundation
import XCTest

@testable import WillItFitCore

final class DimensionsTest: XCTestCase {

  // Kotlin: parses centimetres with a comma, a point, spaces and a unit
  func testParsesCentimetresWithACommaAPointSpacesAndAUnit() {
    eq(220, parseLength("220", .cm)!, 0.001)
    eq(86.5, parseLength("86,5", .cm)!, 0.001)
    eq(86.5, parseLength(" 86.5 cm ", .cm)!, 0.001)
    eq(1200, parseLength("1 200", .cm)!, 0.001)
  }

  // Kotlin: parses inches into centimetres
  func testParsesInchesIntoCentimetres() {
    eq(254, parseLength("100", .inch)!, 0.01)
    eq(87.63, parseLength("34.5\"", .inch)!, 0.01)
  }

  // Kotlin: written units keep their verdict when the field is reparsed
  func testWrittenUnitsKeepTheirVerdictWhenTheFieldIsReparsed() throws {
    for unit in LengthUnit.allCases {
      let inches = try XCTUnwrap(parseUsableLength("34\"", unit))
      let cm = try XCTUnwrap(parseUsableLength("80 cm", unit))
      eq(86.36, inches, 0.001)
      eq(inches, parseLength("34 in", unit))
      eq(80, cm)
      XCTAssertFalse(checkDoor(D(inches, 110, 120), O(82, 200)).fits)
      XCTAssertTrue(checkDoor(D(cm, 110, 120), O(82, 200)).fits)
    }
  }

  // Kotlin: refuses what is not a positive length
  func testRefusesWhatIsNotAPositiveLength() {
    for text in ["", " ", "abc", "-3", "0", "1.2.3", "12a", ","] {
      XCTAssertNil(parseLength(text, .cm), text)
    }
  }

  // Kotlin: formats whole centimetres and whole inches
  func testFormatsWholeCentimetresAndWholeInches() {
    eq("220 cm", formatLength(219.6, .cm))
    eq("87 in", formatLength(220, .inch))
    eq("35 in", formatLength(88.9, .inch))
    eq("220 × 95 × 85 cm", formatDimensions(Preset.sofa3.dimensions, .cm))
  }

  // Kotlin: a typed value survives a round trip through the text field
  func testATypedValueSurvivesARoundTripThroughTheTextField() {
    for unit in LengthUnit.allCases {
      let cm = parseLength("72", unit)!
      eq("72", formatFieldNumber(cm, unit))
    }
  }

  // Kotlin: a field takes only a length some object or door can have
  func testAFieldTakesOnlyALengthSomeObjectOrDoorCanHave() {
    eq(220, parseUsableLength("220", .cm))
    eq(1, parseUsableLength("1", .cm))
    eq(1000, parseUsableLength("1000", .cm))
    for s in ["0.1", "0,5", "1001", "5000"] { XCTAssertNil(parseUsableLength(s, .cm)) }
    XCTAssertNil(parseUsableLength("400", .inch))
  }

  // Kotlin: a door margin under a centimetre keeps its tenth
  func testADoorMarginUnderACentimetreKeepsItsTenth() {
    eq("0.4 cm", formatMargin(-0.4, .cm))
    eq("0.4 cm", formatMargin(0.4, .cm))
    eq("0.1 cm", formatMargin(0.06, .cm))
    eq("< 0.1 cm", formatMargin(0.04, .cm))
    eq("1 cm", formatMargin(0.96, .cm))
    eq("12 cm", formatMargin(-12.3, .cm))
    eq("0.2 in", formatMargin(0.4, .inch))
    let v = checkDoor(D(78.4, 80, 210), O(78, 200))
    XCTAssertFalse(v.fits)
    eq("0.4 cm", formatMargin(v.marginCm, .cm))
  }

  // Kotlin: every nonzero margin stays visible in centimetres and inches
  func testEveryNonzeroMarginStaysVisibleInCentimetresAndInches() {
    for unit in LengthUnit.allCases {
      eq("0 \(unit.symbol)", formatMargin(0, unit))
      for sign in [Float(-1), Float(1)] {
        // Not "0.1": that would be ten times the gap.
        eq("< 0.1 \(unit.symbol)", formatMargin(unit.toCm(sign * 0.01), unit))
        eq("< 0.1 \(unit.symbol)", formatMargin(unit.toCm(sign * 0.04), unit))
        eq("< 0.1 \(unit.symbol)", formatMargin(sign * Float.leastNonzeroMagnitude, unit))
        eq("0.1 \(unit.symbol)", formatMargin(unit.toCm(sign * 0.06), unit))
        eq("0.1 \(unit.symbol)", formatMargin(unit.toCm(sign * 0.1), unit))
        eq("0.4 \(unit.symbol)", formatMargin(unit.toCm(sign * 0.4), unit))
        eq("0.9 \(unit.symbol)", formatMargin(unit.toCm(sign * 0.9), unit))
        eq("1 \(unit.symbol)", formatMargin(unit.toCm(sign), unit))
        for n in 1...1000 {
          XCTAssertNotEqual(formatMargin(sign * Float(n) / 1000, unit), "0 \(unit.symbol)")
        }
      }
    }
  }

  // Kotlin: a hundredth of spare room or of oversize is not shown as a tenth
  func testAHundredthOfSpareRoomOrOfOversizeIsNotShownAsATenth() {
    for unit in LengthUnit.allCases {
      func cube(_ side: Float) -> Dimensions { D(unit.toCm(side), unit.toCm(side), unit.toCm(side)) }
      // An 80 cm door, a 32 in one: just under, just over, and an exact touch.
      let width: Float = unit == .cm ? 80 : 32
      let door = O(unit.toCm(width), unit.toCm(width) * 3)
      let spare = checkDoor(cube(width - 0.01), door)
      XCTAssertTrue(spare.fits)
      XCTAssertGreaterThan(spare.marginCm, 0)
      eq("< 0.1 \(unit.symbol)", formatMargin(spare.marginCm, unit))
      let over = checkDoor(cube(width + 0.01), door)
      XCTAssertFalse(over.fits)
      XCTAssertLessThan(over.marginCm, 0)
      eq("< 0.1 \(unit.symbol)", formatMargin(over.marginCm, unit))
      eq("0 \(unit.symbol)", formatMargin(checkDoor(cube(width), door).marginCm, unit))
    }
  }

  // Kotlin: validity bounds
  func testValidityBounds() {
    XCTAssertTrue(D(60, 60, 85).isValid)
    XCTAssertFalse(D(0, 60, 85).isValid)
    XCTAssertFalse(D(60, 60, 1001).isValid)
    XCTAssertFalse(D(.nan, 60, 85).isValid)
  }

  // Kotlin: editing a preset keeps its silhouette and marks the size as typed
  func testEditingAPresetKeepsItsSilhouetteAndMarksTheSizeAsTyped() {
    let edited = Preset.sofa3.dimensions.withWidth(240)
    eq(Shape.sofa, edited.shape)
    eq(DimensionSource.typed, edited.source)
    eq(Shape.box, D(50, 40, 30).shape)
  }

  // Kotlin: default unit follows the country
  func testDefaultUnitFollowsTheCountry() {
    eq(LengthUnit.inch, LengthUnit.defaultFor(Locale(identifier: "en_US")))
    eq(LengthUnit.cm, LengthUnit.defaultFor(Locale(identifier: "fr_FR")))
    eq(LengthUnit.cm, LengthUnit.defaultFor(Locale(identifier: "en_GB")))
  }

  // Kotlin: every preset is valid and has a unique id
  func testEveryPresetIsValidAndHasAUniqueId() {
    XCTAssertTrue(
      Preset.allCases.allSatisfy { $0.dimensions.isValid && $0.dimensions.presetId == $0.id })
    eq(Preset.allCases.count, Set(Preset.allCases.map(\.id)).count)
  }

  // Kotlin: a saved size equal to a preset becomes that preset again
  func testASavedSizeEqualToAPresetBecomesThatPresetAgain() {
    let saved = D(60, 90, 105)
    eq("stroller", saved.withMatchingPreset().presetId)
    eq(DimensionSource.preset, saved.withMatchingPreset().source)
    XCTAssertNil(D(61, 90, 105).withMatchingPreset().presetId)
    eq("sofa3", D(60, 90, 105, .typed, "sofa3").withMatchingPreset().presetId)
  }

  // Kotlin: typical sizes read in whole inches where people measure in inches
  func testTypicalSizesReadInWholeInchesWherePeopleMeasureInInches() {
    let sofa = Preset.sofa3.dimensionsIn(.inch)
    eq("87 × 37 × 33 in", formatDimensions(sofa, .inch))
    eq(DimensionSource.preset, sofa.source)
    eq("sofa3", sofa.presetId)
    for p in Preset.allCases {
      let d = p.dimensionsIn(.inch)
      for v in [d.widthCm, d.depthCm, d.heightCm] {
        XCTAssertFalse(formatNumber(v, .inch).contains("."), p.id)
      }
    }
    eq(Preset.sofa3.dimensions, Preset.sofa3.dimensionsIn(.cm))
  }

  // Kotlin: a saved size equal to a preset in whole inches becomes that preset again
  func testASavedSizeEqualToAPresetInWholeInchesBecomesThatPresetAgain() {
    let saved = edit(Preset.stroller.dimensionsIn(.inch)) {
      $0.source = .typed
      $0.presetId = nil
    }
    eq("stroller", saved.withMatchingPreset().presetId)
  }

  // Kotlin: the typical door follows the unit
  func testTheTypicalDoorFollowsTheUnit() {
    eq(Door.typical, Door.typicalFor(.cm))
    let us = Door.typicalFor(.inch)
    eq("30", formatNumber(us.widthCm, .inch))
    eq("80", formatNumber(us.heightCm, .inch))
    XCTAssertTrue(us.isValid)
  }

}
