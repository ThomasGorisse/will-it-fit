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

  // Kotlin: a thousands mark is read as one once the run is known to be in millimetres
  func testAThousandsMarkIsReadAsOneOnceTheRunIsKnownToBeInMillimetres() {
    assertSides(120, 60, 75, "1.200 × 600 × 750 mm")
    assertSides(120, 60, 75, "Maße: 1.200 x 600 x 750 mm")
    assertSides(120, 60, 75, "1,200 x 600 x 750 mm")
    assertSides(180, 40, 200, "Abmessungen (B x T x H): 1.800 x 400 x 2.000 mm")
    assertSides(160, 90, 75, "Esstisch LxBxH 1.600 x 900 x 750 mm")
    assertSides(120, 60, nil, "Tischplatte 1.200 x 600 mm")
    assertSides(120, 60, 210, "Schrank, Maße: B 1.200 mm x T 600 mm x H 2.100 mm")
    assertSides(120, 60, 75, "1.200mm x 600mm x 750mm")
    assertSides(200, 90, 75, "Länge 2.000 mm, Breite 900 mm, Höhe 750 mm")
    assertSides(60, 56, 202, "600x560x2020 mm")
  }

  // Kotlin: thousands and a decimal part, each with its mark, are one number
  func testThousandsAndADecimalPartEachWithItsMarkAreOneNumber() throws {
    for width in ["1.200,50", "1,200.50"] {
      let text = "\(width) × 600 × 750 mm"
      // Not 5 x 60 x 75 cm, read from the "50" on.
      assertSides(120.05, 60, 75, text)
      let obj = try XCTUnwrap(sizesFromText(text, .cm)).applyTo(D(1, 1, 1))
      eq(120.05, obj.widthCm, 0.001)
      eq(60, obj.depthCm, 0.001)
      eq(75, obj.heightCm, 0.001)
      // The smallest face is 60 cm: it does not go through a 50 cm opening.
      XCTAssertFalse(checkDoor(obj, O(50, 200)).fits)
    }
    assertSides(120.05, 60, 75, "B 1.200,50 mm x T 600 mm x H 750 mm")
    assertSides(120.05, nil, nil, "Breite: 1.200,50 mm")
    assertSides(120.05, nil, nil, "Width: 1,200.50 mm.")
    assertSides(250.05, 120.05, 75, "2.500,50 x 1.200,50 x 750 mm")
  }

  // Kotlin: a number before a decimal size is not its thousands
  func testANumberBeforeADecimalSizeIsNotItsThousands() {
    // A count, then a size: a space does not glue them.
    assertSides(152.4, 213.4, nil, "Lot de 2 152,4 x 213,4 cm")
    assertSides(120.5, 60, nil, "4 120,5 x 60 cm")
    // So a space is not read as a thousands mark before a decimal part, here as before.
    assertSides(20.05, 60, 75, "1 200,50 × 600 × 750 mm")
  }

  // Kotlin: the same mark stays a decimal one in metres, centimetres and inches
  func testTheSameMarkStaysADecimalOneInMetresCentimetresAndInches() {
    assertSides(200, 160, 45, "2.000 x 1.600 x 0.450 m")
    assertSides(120.5, 98, 83, "1.205 x 0.98 x 0.83 m")
    assertSides(120.5, 60.25, 75, "120.500 x 60.250 x 75.000 cm")
    assertSides(47.25 * 2.54, 23.625 * 2.54, 29.5 * 2.54, "47.250\" x 23.625\" x 29.500\"")
    assertSides(223, 98, 83, "2,230 x 0,980 x 0,830 m")
  }

  // Kotlin: a side too thin or too long to be one is left out, the others stand
  func testASideTooThinOrTooLongToBeOneIsLeftOutTheOthersStand() {
    assertSides(160, 230, nil, "Tapis 160 x 230 x 0,5 cm")
    assertSides(120, 60, nil, "Plateau en verre : 120 × 60 × 0,5 cm")
    assertSides(60, 90, nil, "Miroir 600 x 900 x 4 mm")
    assertSides(nil, 60, 75, "0,5 x 60 x 75 cm")
    assertSides(nil, 60, 75, "12000 x 600 x 750 mm")
  }

  // Kotlin: a side that cannot be read gives nothing rather than two sides beside an old one
  func testASideThatCannotBeReadGivesNothingRatherThanTwoSidesBesideAnOldOne() {
    XCTAssertNil(sizesFromText("1/0 x 60 x 75 cm", .cm))
    XCTAssertNil(sizesFromText("0/0 x 60 x 75 cm", .cm))
    XCTAssertNil(sizesFromText("12.000 x 600 x 750 mm", .cm))
  }

  // Kotlin: listings as the big sites write them
  func testListingsAsTheBigSitesWriteThem() {
    assertSides(228, 95, 83, "Largeur: 228 cm\nProfondeur: 95 cm\nHauteur: 83 cm")
    assertSides(
      89.75 * 2.54, 37.375 * 2.54, 32.625 * 2.54,
      "Width: 89 3/4 \" Depth: 37 3/8 \" Height: 32 5/8 \"")
    assertSides(200, 90, 75, "Produktabmessungen \u{200e}90T x 200B x 75H cm")
    assertSides(
      47.2 * 2.54, 23.6 * 2.54, 29.5 * 2.54, "Item Dimensions LxWxH: 47.2 x 23.6 x 29.5 inches")
    assertSides(
      180, 90, 75, "Table en chêne L 180 x l 90 x H 75 cm, à venir chercher sur place")
    assertSides(
      240, 160, 85, "Canapé d'angle, dimensions : longueur 2m40 profondeur 1m60 hauteur 85 cm")
    assertSides(220, 95, 85, "Sofa BxTxH 220x95x85 cm, Nichtraucherhaushalt")
    assertSides(180, 40, 200, "Regal B 180 cm, T 40 cm, H 200 cm, nur Abholung")
  }

  /// How often the reading looks at a token: the same for the same text, on any machine.
  private func visits(_ text: String) -> Int {
    var count = 0
    _ = sizesFromText(text, .cm, visits: &count)
    return count
  }

  // Kotlin: twice the text is read in twice the visits, not four times
  func testTwiceTheTextIsReadInTwiceTheVisitsNotFourTimes() {
    let pieces = ["12 x ", "3'6\" ", "L 12 x ", "1.200 mm x ", "4 x W 45 x ", "1.200,50 x ", "3' , ", "1,200,300,400,",
      "1.200.300.400.",
    ]
    for piece in pieces {
      let n = maxSizeTextLength / piece.utf16.count / 4  // four times is still whole, nothing cut off
      var counts: [Int] = []
      for times in [1, 2, 4] {
        let repeats = n * times
        let count = visits(String(repeating: piece, count: repeats))
        // A few visits for each character, however long the text.
        let bound = 4 * piece.utf16.count * repeats
        XCTAssertGreaterThanOrEqual(count, repeats, piece)
        XCTAssertLessThanOrEqual(count, bound, piece)
        counts.append(count)
      }
      // No clock: the count is exact, and so is its growth, but for the two ends of the text.
      XCTAssertLessThanOrEqual(counts[1], 2 * counts[0] + 16, "\(piece): \(counts)")
      XCTAssertLessThanOrEqual(counts[2], 4 * counts[0] + 16, "\(piece): \(counts)")
    }
  }

  // Kotlin: a long list of grouped numbers is not read to its end from each number
  func testALongListOfGroupedNumbersIsNotReadToItsEndFromEachNumber() {
    // The count does not see what a pattern reads: a wide limit on the clock does. Linear, an
    // unoptimised build takes a couple of seconds here; read again from each of its 50,000
    // numbers, far longer.
    for list in ["1,200,300,400,", "1.200.300.400.", "1 200 300 400 "] {
      let text = String(repeating: list, count: maxSizeTextLength / list.utf16.count)
      let start = Date()
      _ = sizesFromText(text, .cm)
      let seconds = Date().timeIntervalSince(start)
      XCTAssertLessThan(seconds, 10, list)
    }
  }

  // Kotlin: four sizes with a side each are not a triplet made of the last three
  func testFourSizesWithASideEachAreNotATripletMadeOfTheLastThree() {
    assertSides(nil, 40, nil, "L 120 x l 60 x H 75 x P 40 cm")
  }

  // Kotlin: four plain numbers in a run give nothing, as before
  func testFourPlainNumbersInARunGiveNothingAsBefore() {
    XCTAssertNil(sizesFromText("120 x 60 x 75 x 40 cm", .cm))
  }

  // Kotlin: a count before the sizes is not one of them
  func testACountBeforeTheSizesIsNotOneOfThem() {
    assertSides(45, 52, 90, "Stühle 4 x B 45 x T 52 x H 90 cm")
    assertSides(45, 52, 90, "4 x H 90 x B 45 x T 52 cm")
    assertSides(45, 52, 90, "2 Stück, 2 x 45B x 52T x 90H cm")
  }

  // Kotlin: a count before two sizes does not make a third one
  func testACountBeforeTwoSizesDoesNotMakeAThirdOne() throws {
    // Four of them, 45 wide and 52 deep: not 4 x 45 x 52 cm, and no height is given.
    for text in ["4 x W 45 x D 52 cm", "Chairs: 4 x W 45 x D 52 cm", "4 x 45W x 52D cm"] {
      assertSides(45, 52, nil, text)
      let found = try XCTUnwrap(sizesFromText(text, .cm))
      XCTAssertEqual(found.count, 2, text)
      // The height stays what it was: the object is not said to be whole.
      let obj = found.applyTo(D(1, 1, 77))
      eq(45, obj.widthCm, 0.001)
      eq(52, obj.depthCm, 0.001)
      eq(77, obj.heightCm, 0.001)
    }
    for text in ["4 x W 45 x D 52 x H 90 cm", "4 x 45W x 52D x 90H cm"] {
      assertSides(45, 52, 90, text)
      XCTAssertEqual(try XCTUnwrap(sizesFromText(text, .cm)).count, 3, text)
    }
    assertSides(50, 40, 30, "2 x L 50 x l 40 x H 30 cm")
    // Without a side on them, the numbers are still sizes.
    assertSides(40, 45, 52, "40 x 45 x 52 cm")
    // A first size without its letter is a size: too big for a count, or not the smallest.
    assertSides(120, 60, 75, "120 x l 60 x H 75")
    assertSides(200, 90, 85, "200 x P 90 x H 85 cm")
    assertSides(25, 45, 52, "25 x W 45 x D 52 cm")
    // A shelf 18 cm deep keeps its depth: over ten is a size.
    assertSides(18, 80, 30, "18 x L 80 x H 30 cm")
    XCTAssertEqual(sizesFromText("18 x L 80 x H 30 cm", .cm)?.count, 3)
    XCTAssertEqual(sizesFromText("4 x W 45 x D 52", .cm)?.count, 2)
    assertSides(12, 10, 30, "12 x D 10 x H 30 cm")
    assertSides(4.5, 45, 52, "4,5 x W 45 x D 52 cm")
  }

  // Kotlin: a whole page selected still gives its sizes
  func testAWholePageSelectedStillGivesItsSizes() {
    let page = String(repeating: "Lorem ipsum dolor sit amet.\n", count: 5_000)
    assertSides(223, 98, 83, page + "Dimensions du produit : 223 x 98 x 83 cm")
    assertSides(223, 98, 83, "Dimensions du produit : 223 x 98 x 83 cm\n" + page + page)
  }

  // Kotlin: where the reading stops, a run is left out, never read short
  func testWhereTheReadingStopsARunIsLeftOutNeverReadShort() {
    let lines = String(repeating: "Lorem ipsum dolor sit amet.\n", count: 7_000)
    func upTo98(_ before: String) -> String {
      let pad = maxSizeTextLength - before.utf16.count - "223 x 98".utf16.count - 1
      return before + String(repeating: "a", count: pad) + " "
    }
    XCTAssertNil(sizesFromText(upTo98(lines) + "223 x 98 x 83 cm", .cm))
    let flat = String(repeating: "lorem ", count: 30_000)
    XCTAssertNil(sizesFromText(upTo98(flat) + "223 x 98 x 83 cm", .cm))
    XCTAssertNil(sizesFromText(upTo98(flat) + "223 x 98  x 83 cm", .cm))
    XCTAssertNil(sizesFromText(upTo98(flat) + " 223 x 98 x 83 cm", .cm))
  }

  // Kotlin: full-width and other scripts' digits are read like plain ones
  func testFullWidthAndOtherScriptsDigitsAreReadLikePlainOnes() {
    assertSides(120, 60, 75, "１２０ x ６０ x ７５ cm")
    assertSides(120, 60, 75, "サイズ：１２０×６０×７５ｃｍ")
    assertSides(120, 60, 75, "１２０ｘ６０ｘ７５ｃｍ")
    assertSides(120.5, 60, 75, "１２０．５ x ６０ x ７５ cm")
    assertSides(120, 60, 75, "١٢٠ x ٦٠ x ٧٥ cm")
    assertSides(120, 60, 75, "۱۲۰ × ۶۰ × ۷۵ cm")
    assertSides(120, 60, 75, "१२० x ६० x ७५ cm")
    assertSides(120, 60, 75, "Ｗ１２０ × Ｄ６０ × Ｈ７５ cm")
    assertSides(120, 60, 75, "１.２００ × ６００ × ７５０ mm")
  }

  // Kotlin: a superscript is not a digit
  func testASuperscriptIsNotADigit() {
    XCTAssertNil(sizesFromText("Tapis 12m²", .cm))
    XCTAssertNil(sizesFromText("Volume 2 m³, surface 12 m²", .cm))
    // Never a crash on a fraction or a metres-and-centimetres written in another script.
    assertSides(35.5 * 2.54, 24 * 2.54, 72 * 2.54, "３５ １/２\"W x ２４\"D x ７２\"H")
    assertSides(180, 90, 75, "１ｍ８０ x ９０ｃｍ x ７５ｃｍ")
  }

}
