import Foundation
import XCTest

@testable import WillItFitCore

final class BootShareTextTest: XCTestCase {

  private let straight = BootVerdict(fits: true, carry: .upright, marginCm: 14, limit: .width)
  private let car = "Peugeot 308 SW"
  private func text(_ verdict: BootVerdict, _ unit: LengthUnit = .cm) -> BootShareText {
    bootShareText(car, verdict, unit, shareLabels["values"]!, Locale(identifier: "en"))
  }

  // Kotlin: straightFitCaptionNamesTheCarAndClearance
  func testStraightFitCaptionNamesTheCarAndClearance() {
    eq("Fits in Peugeot 308 SW · 14 cm to spare · Checked with Will It Fit", text(straight).caption)
  }

  // Kotlin: missUsesAbsoluteExcessAndNeverClaimsSpareRoomOrFolding
  func testMissUsesAbsoluteExcessAndNeverClaimsSpareRoomOrFolding() {
    let result = text(
      edit(straight) {
        $0.fits = false
        $0.marginCm = -14
        $0.angleDeg = 25
        $0.rearSeatsDown = true
      })
    eq("Does not fit in Peugeot 308 SW · 14 cm too big · Checked with Will It Fit", result.caption)
  }

  // Kotlin: diagonalAndFoldedConditionsSurviveIndividuallyAndTogether
  func testDiagonalAndFoldedConditionsSurviveIndividuallyAndTogether() {
    eq("Fits diagonally in Peugeot 308 SW", text(edit(straight) { $0.angleDeg = 25 }).title)
    eq(
      "Fits in Peugeot 308 SW with rear seats down",
      text(edit(straight) { $0.rearSeatsDown = true }).title)
    eq(
      "Fits diagonally in Peugeot 308 SW with rear seats down",
      text(
        edit(straight) {
          $0.angleDeg = 25
          $0.rearSeatsDown = true
        }
      ).title)
  }

  // Kotlin: zeroClearanceAndInchesUseTheExistingMarginPrecision
  func testZeroClearanceAndInchesUseTheExistingMarginPrecision() {
    eq("0 cm to spare", text(edit(straight) { $0.marginCm = 0 }).clearance)
    eq("2 in to spare", text(edit(straight) { $0.marginCm = 5.08 }, .inch).clearance)
    eq(
      "0.4 cm too big",
      text(
        edit(straight) {
          $0.fits = false
          $0.marginCm = -0.4
        }
      ).clearance)
  }

  // Kotlin: localizedDecimalAndNonEnglishTemplatesAreUsed
  func testLocalizedDecimalAndNonEnglishTemplatesAreUsed() {
    let result = bootShareText(
      car, edit(straight) { $0.marginCm = 0.4 }, .cm, shareLabels["values-fr"]!,
      Locale(identifier: "fr"))
    eq("Rentre dans Peugeot 308 SW · 0,4 cm de marge · Vérifié avec Will It Fit", result.caption)
  }

  // Kotlin: everyShippedLocaleFormatsEveryOutcomeWithoutUnresolvedArguments
  func testEveryShippedLocaleFormatsEveryOutcomeWithoutUnresolvedArguments() {
    let locales = [
      "values": "en", "values-de": "de", "values-es": "es", "values-fr": "fr", "values-it": "it",
      "values-pt-rBR": "pt-BR",
    ]
    let outcomes = [
      straight,
      edit(straight) {
        $0.fits = false
        $0.marginCm = -7
      }, edit(straight) { $0.angleDeg = 25 }, edit(straight) { $0.rearSeatsDown = true },
      edit(straight) {
        $0.rearSeatsDown = true
        $0.angleDeg = 25
      },
    ]
    for (folder, tag) in locales {
      for verdict in outcomes {
        let result = bootShareText(car, verdict, .cm, shareLabels[folder]!, Locale(identifier: tag))
        XCTAssertTrue(result.title.contains(car))
        XCTAssertFalse(result.caption.contains("%1$s"))
        if folder != "values" { XCTAssertFalse(result.caption.contains("Checked with")) }
      }
    }
  }

}
