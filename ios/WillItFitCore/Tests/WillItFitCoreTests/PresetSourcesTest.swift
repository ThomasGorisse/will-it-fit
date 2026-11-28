import Foundation
import XCTest

@testable import WillItFitCore

final class PresetSourcesTest: XCTestCase {

  private func panelWidthCm(_ inches: Float) -> Float {
    inches * LengthUnit.cmPerInch * 16 / sqrt(16 * 16 + 9 * 9)
  }
  private func panelHeightCm(_ inches: Float) -> Float {
    inches * LengthUnit.cmPerInch * 9 / sqrt(16 * 16 + 9 * 9)
  }
  private var sources: [Preset: (ClosedRange<Float>, ClosedRange<Float>, ClosedRange<Float>)] {
    [
      .sofa2: (150...190, 85...95, 80...90), .sofa3: (200...240, 85...95, 80...90),
      .bed140: (140...155, 190...215, 80...110), .bed160: (160...175, 200...225, 80...110),
      .wardrobe: (98...102, 56...62, 199...203), .fridge: (59...61, 60...70, 185...200),
      .washer: (59...61, 55...62, 84...86),
      .tv55: (
        panelWidthCm(55)...(panelWidthCm(55) + 3), 20...30,
        panelHeightCm(55)...(panelHeightCm(55) + 12)
      ),
      .tv65: (
        panelWidthCm(65)...(panelWidthCm(65) + 3), 22...32,
        panelHeightCm(65)...(panelHeightCm(65) + 12)
      ),
      .bike: (175...185, 55...65, 100...110), .stroller: (55...65, 85...95, 100...110),
    ]
  }

  // Kotlin: every built-in object has a source
  func testEveryBuiltInObjectHasASource() {
    eq(Set(Preset.allCases), Set(sources.keys))
  }

  // Kotlin: every side the app shows lies in its source range
  func testEverySideTheAppShowsLiesInItsSourceRange() {
    var outside: [String] = []
    for (preset, ranges) in sources {
      let dims = preset.dimensions
      for (name, cm, range) in [
        ("width", dims.widthCm, ranges.0), ("depth", dims.depthCm, ranges.1),
        ("height", dims.heightCm, ranges.2),
      ] {
        if !range.contains(cm) {
          outside.append("\(preset.id) \(name) \(formatLength(cm, .cm)) not in \(range)")
        }
      }
    }
    XCTAssertTrue(outside.isEmpty, outside.joined(separator: "\n"))
  }

  // Kotlin: the sizes shown in inches stay within half an inch of the centimetres
  func testTheSizesShownInInchesStayWithinHalfAnInchOfTheCentimetres() {
    for p in Preset.allCases {
      let cm = p.dimensions
      let inch = p.dimensionsIn(.inch)
      for (a, b) in [
        (cm.widthCm, inch.widthCm), (cm.depthCm, inch.depthCm), (cm.heightCm, inch.heightCm),
      ] {
        XCTAssertTrue(abs(a - b) <= LengthUnit.cmPerInch / 2 + 0.01, p.id)
      }
    }
  }

  // Kotlin: the TV panels match their diagonals
  func testTheTvPanelsMatchTheirDiagonals() {
    eq(121.8, panelWidthCm(55), 0.1)
    eq(68.5, panelHeightCm(55), 0.1)
    eq(143.9, panelWidthCm(65), 0.1)
    eq(80.9, panelHeightCm(65), 0.1)
  }

}
