import Foundation
import XCTest

@testable import WillItFitCore

// Short constructors and assertions keep the one-for-one source cases easy to compare.
func D(_ w: Float, _ d: Float, _ h: Float, _ source: DimensionSource = .typed, _ id: String? = nil)
  -> Dimensions
{
  Dimensions(widthCm: w, depthCm: d, heightCm: h, source: source, presetId: id)
}
func B(_ ow: Float, _ oh: Float, _ l: Float, _ w: Float, _ h: Float, _ down: Float? = nil) -> Boot {
  Boot(
    openingWidthCm: ow, openingHeightCm: oh, lengthCm: l, widthCm: w, heightCm: h,
    seatsDownLengthCm: down)
}
func H(_ w: Float, _ t: Float, _ c: Float) -> Hall {
  Hall(widthCm: w, turnWidthCm: t, ceilingCm: c)
}
func L(_ dw: Float, _ dh: Float, _ w: Float, _ d: Float, _ h: Float) -> Lift {
  Lift(doorWidthCm: dw, doorHeightCm: dh, cabinWidthCm: w, cabinDepthCm: d, cabinHeightCm: h)
}
func O(_ w: Float, _ h: Float) -> Door { Door(widthCm: w, heightCm: h) }
func P(_ x: Float, _ y: Float, _ z: Float) -> TapePoint { TapePoint(x: x, y: y, z: z) }
func edit<T>(_ value: T, _ body: (inout T) -> Void) -> T {
  var copy = value
  body(&copy)
  return copy
}
func eq<T: Equatable>(
  _ expected: T, _ actual: T, file: StaticString = #filePath, line: UInt = #line
) {
  XCTAssertEqual(expected, actual, file: file, line: line)
}
func eq(
  _ expected: Float, _ actual: Float, _ accuracy: Float, file: StaticString = #filePath,
  line: UInt = #line
) {
  XCTAssertEqual(expected, actual, accuracy: accuracy, file: file, line: line)
}
