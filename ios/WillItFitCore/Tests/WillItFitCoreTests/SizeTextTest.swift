import Foundation
import XCTest

@testable import WillItFitCore

final class SizeTextTest: XCTestCase {

  private func assertSides(
    _ w: Float?, _ d: Float?, _ h: Float?, _ text: String, _ unit: LengthUnit = .cm,
    file: StaticString = #filePath, line: UInt = #line
  ) {
    guard let got = sizesFromText(text, unit) else {
      XCTFail("nothing found in: \(text)", file: file, line: line)
      return
    }
    for (want, have) in zip([w, d, h], [got.widthCm, got.depthCm, got.heightCm]) {
      if let want {
        guard let have else {
          XCTFail(text, file: file, line: line)
          continue
        }
        eq(want, have, 0.05, file: file, line: line)
      } else {
        XCTAssertNil(have, text, file: file, line: line)
      }
    }
  }

  // Kotlin: a plain run of three is width, depth, height
  func testAPlainRunOfThreeIsWidthDepthHeight() {
    assertSides(223, 98, 83, "Dimensions : 223 x 98 x 83 cm")
    assertSides(223, 98, 83, "223×98×83cm")
    assertSides(223, 98, 83, "Canapé 3 places, 223 X 98 X 83 cm, très bon état")
    assertSides(223, 98, 83, "2,23 x 0,98 x 0,83 m")
    assertSides(60, 60, 85, "600 x 600 x 850 mm")
  }

  // Kotlin: feet and inches are a single side in a shared listing
  func testFeetAndInchesAreASingleSideInASharedListing() throws {
    for width in ["3'6\"", "3' 6\"", "3’6”", "3′6″", "3 ft 6 in"] {
      let text = "\(width) x 38\" x 40\""
      assertSides(106.68, 96.52, 101.6, text)
      let obj = try XCTUnwrap(sizesFromText(text, .cm)).applyTo(D(1, 1, 1))
      XCTAssertFalse(checkDoor(obj, O(90, 200)).fits)
    }
    assertSides(106.68, nil, nil, "Largeur : 3 ft 6 in")
    assertSides(182.88, 91.44, 60.96, "6' x 3' x 2'")
    XCTAssertNil(sizesFromText("3' 6 x 38\" x 40\"", .cm))
    XCTAssertNil(sizesFromText("3'-6\" x 38\" x 40\"", .cm))
    XCTAssertNil(sizesFromText("3' 1/0\" x 38\" x 40\"", .cm))
    XCTAssertNil(sizesFromText("3 ft six in x 38\" x 40\"", .cm))
  }

  // Kotlin: letters on the numbers say which side is which
  func testLettersOnTheNumbersSayWhichSideIsWhich() {
    assertSides(223, 98, 83, "Dimensions du produit : 98P x 223L x 83H centimètres")
    assertSides(87 * 2.54, 37 * 2.54, 33 * 2.54, "Product Dimensions: 37\"D x 87\"W x 33\"H")
    assertSides(87 * 2.54, 37 * 2.54, 33 * 2.54, "W 87 x D 37 x H 33 in")
    assertSides(223, 98, 83, "L 223 x l 98 x H 83 cm")
    assertSides(223, 98, 83, "B 223 x T 98 x H 83 cm")
  }

  // Kotlin: a written order rearranges a plain run
  func testAWrittenOrderRearrangesAPlainRun() {
    assertSides(223, 98, 83, "Maße (H x B x T): 83 x 223 x 98 cm")
    assertSides(223, 98, 83, "L x P x H : 223 x 98 x 83 cm")
  }

  // Kotlin: sides named one by one, in every language
  func testSidesNamedOneByOneInEveryLanguage() {
    assertSides(223, 98, 83, "Largeur : 223 cm\nProfondeur : 98 cm\nHauteur : 83 cm")
    assertSides(223, 98, 83, "Width: 223 cm Depth: 98 cm Height: 83 cm")
    assertSides(223, 98, 83, "Breite: 223 cm, Tiefe: 98 cm, Höhe: 83 cm")
    assertSides(223, 98, 83, "Ancho: 223 cm · Fondo: 98 cm · Alto: 83 cm")
    assertSides(223, 98, 83, "Larghezza 223 cm, Profondità 98 cm, Altezza 83 cm")
    assertSides(223, 98, 83, "Largura: 223 cm; Profundidade: 98 cm; Altura: 83 cm")
    assertSides(223, 98, 83, "Longueur 223 cm, largeur 98 cm, hauteur 83 cm")
    assertSides(nil, nil, 83, "Il fait 83 cm de haut")
    assertSides(223, nil, 83, "223 cm wide and 83 cm high")
  }

  // Kotlin: a bed's two sizes and its height
  func testABedSTwoSizesAndItsHeight() {
    assertSides(160, 200, 95, "Lit 160 x 200 cm, hauteur 95 cm")
    assertSides(160, 200, nil, "Matelas 160x200")
  }

  // Kotlin: numbers without a unit take the app's unit
  func testNumbersWithoutAUnitTakeTheAppSUnit() {
    assertSides(87 * 2.54, 37 * 2.54, 33 * 2.54, "87 x 37 x 33", .inch)
    assertSides(223, 98, 83, "223 x 98 x 83")
  }

  // Kotlin: text without a size gives nothing
  func testTextWithoutASizeGivesNothing() {
    for s in [
      "Superbe canapé, à venir chercher sur place", "Large 3 seater sofa, 2 cushions",
      "Réfrigérateur 300 L, classe A", "2 x 3 places",
      "https://www.leboncoin.fr/ad/ameublement/2871234567",
    ] { XCTAssertNil(sizesFromText(s, .cm)) }
  }

  // Kotlin: found sides replace only those sides, typed
  func testFoundSidesReplaceOnlyThoseSidesTyped() {
    let start = Preset.sofa3.dimensions
    let got = sizesFromText("hauteur 95 cm", .cm)!.applyTo(start)
    eq(D(start.widthCm, start.depthCm, 95), got)
  }

  // Kotlin: listings found in review read right
  func testListingsFoundInReviewReadRight() {
    assertSides(223, 98, 83, "Width: 223 cm; Depth: 98 cm; Height: 83 cm; Seat depth: 55 cm")
    assertSides(223, 98, 83, "Maße (HxBxT): 83 x 223 x 98 cm")
    assertSides(180, 90, 75, "Dimensions : 1m80 x 90cm x 75cm")
    assertSides(35.5 * 2.54, 24 * 2.54, 72 * 2.54, "35 1/2\"W x 24\"D x 72\"H")
    assertSides(120, 60, 75, "Dimensions: 1 200 x 600 x 750 mm")
    assertSides(120, 60, 75, "Dimensions: 1\u{00a0}200 x 600 x 750 mm")
    assertSides(120, 60, 75, "Breite: 1.200 mm, Tiefe: 600 mm, Höhe: 750 mm")
    assertSides(120.5, nil, nil, "Largeur : 1.205 m")
  }

}
