import Foundation
import XCTest

@testable import WillItFitCore

/// Supplemental tests for differences between Kotlin/JVM and Swift standard libraries.
/// These supplement the one-for-one Android cases.
final class SwiftParityTest: XCTestCase {
  func testKotlinRoundingTiesAndInt32Saturation() {
    eq(1, kotlinRoundToInt(0.5))
    eq(0, kotlinRoundToInt(-0.5))
    eq(-1, kotlinRoundToInt(-1.5))
    eq(2, kotlinRoundToInt(1.5))
    eq(Int(Int32.max), kotlinRoundToInt(.infinity))
    eq(Int(Int32.min), kotlinRoundToInt(-.infinity))
    eq(0, kotlinRoundToInt(Float(0.5).nextDown))
  }

  func testKotlinFloatOrderingAndNaNMinimum() {
    eq(-1, kotlinCompare(-0.0, 0.0))
    eq(1, kotlinCompare(Float.nan, .infinity))
    eq(0, kotlinCompare(Float.nan, -.nan))
    XCTAssertTrue(kotlinMin(1, .nan).isNaN)
    XCTAssertTrue(kotlinMin(.nan, 1).isNaN)
    eq(FloatingPointSign.minus, kotlinMin(0, -0.0).sign)
    let sorted = D(.nan, 60, 85).sortedCm()
    eq([Float(60), 85], Array(sorted.prefix(2)))
    XCTAssertTrue(sorted[2].isNaN)
    // Kotlin leaves door validation to its caller: one finite orientation still fits.
    let v = checkDoor(D(.nan, 60, 85), O(78, 200))
    XCTAssertTrue(v.fits)
    eq(Carry.uprightSideways, v.carry)
    eq(18, v.marginCm)
  }

  func testPrimeSymbolsAndExplicitUnitsReachTheLiftVerdict() throws {
    let shared = try XCTUnwrap(sizesFromText("3′6″ x 38″ x 40″", .cm)).applyTo(D(1, 1, 1))
    let typed = try XCTUnwrap(parseLength("42 in", .cm))
    eq(typed, shared.widthCm)
    let lift = L(90, 200, 110, 110, 210)
    XCTAssertFalse(checkLift(shared, lift).fits)
  }

  func testStandaloneSizeAxesAndCodableData() throws {
    eq(Size3D(x: 2.2, y: 0.85, z: 0.95), D(220, 95, 85).toSize())
    let original = SharedCheck(
      dims: Preset.sofa3.dimensions, space: .boot, boot: BootPreset.estate.boot, unit: .inch)
    let bytes = try JSONEncoder().encode(original)
    eq(original, try JSONDecoder().decode(SharedCheck.self, from: bytes))
    for preset in BootPreset.allCases {
      eq(preset, try JSONDecoder().decode(BootPreset.self, from: JSONEncoder().encode(preset)))
    }
  }
}
