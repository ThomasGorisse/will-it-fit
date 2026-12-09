import Foundation
import XCTest

@testable import WillItFitCore

final class TapeTest: XCTestCase {

  func testTapePlanesSurviveMergedAnchorsButRejectDifferentSurfaces() {
    let floor = TapePlane(point: [0, 0, 0], normal: [0, 1, 0])
    // Different anchor, translated along the floor; flipped/scaled normals are equivalent.
    XCTAssertTrue(floor.isCoplanar(with: TapePlane(point: [2, 0, 3], normal: [0, -2, 0])))
    XCTAssertTrue(floor.isCoplanar(with: TapePlane(point: [0, 0.01, 0], normal: [0, 1, 0])))
    XCTAssertFalse(floor.isCoplanar(with: TapePlane(point: [0, 0.03, 0], normal: [0, 1, 0])))
    XCTAssertFalse(floor.isCoplanar(with: TapePlane(point: [0, 0, 0], normal: [1, 0, 0])))
    let wall = TapePlane(point: [1, 0, 0], normal: [1, 0, 0])
    XCTAssertTrue(wall.isCoplanar(with: TapePlane(point: [1, 2, 3], normal: [-1, 0, 0])))
    XCTAssertFalse(wall.isCoplanar(with: TapePlane(point: [1.1, 2, 3], normal: [1, 0, 0])))
    let angle = 6 * Float.pi / 180
    XCTAssertFalse(floor.isCoplanar(with: TapePlane(point: .zero, normal: [sin(angle), cos(angle), 0])))
    // Non-finite points/normals must not bypass the surface guard.
    XCTAssertFalse(floor.isCoplanar(with: TapePlane(point: [.nan, 0, 0], normal: [0, 1, 0])))
    XCTAssertFalse(floor.isCoplanar(with: TapePlane(point: .zero, normal: .zero)))
  }

  // Kotlin: lengthIsTheStraightDistanceInCentimetres
  func testLengthIsTheStraightDistanceInCentimetres() {
    eq(50, tapeCm(P(0, 0, 0), P(0.3, 0, 0.4)), 1e-3)
    eq(200, tapeCm(P(1, 0, -2), P(1, 2, -2)), 1e-3)
  }

  // Kotlin: samePointOrAbsurdLengthIsNotUsable
  func testSamePointOrAbsurdLengthIsNotUsable() {
    XCTAssertNil(usableTapeCm(0.4))
    XCTAssertNil(usableTapeCm(1200))
    XCTAssertNil(usableTapeCm(.nan))
    eq(182.4, usableTapeCm(182.43)!, 1e-4)
  }

  // Kotlin: aMeasureGoesToTheSideItNames
  func testAMeasureGoesToTheSideItNames() {
    let d = D(200, 90, 85, .preset, "sofa3")
    let w = d.withTape(.width, 182)
    eq(182, w.widthCm)
    eq(DimensionSource.typed, w.source)
    eq(77, d.withTape(.height, 77).heightCm)
    eq(d, d.withTape(.doorWidth, 70))
    let door = O(78, 200)
    eq(O(81, 200), door.withTape(.doorWidth, 81))
    eq(O(78, 204), door.withTape(.doorHeight, 204))
    eq(door, door.withTape(.depth, 10))
  }

  // Kotlin: bootMeasurementsChangeOnlyTheirOwnField
  func testBootMeasurementsChangeOnlyTheirOwnField() {
    let boot = B(101, 82, 153, 114, 95)
    let expected: [(TapeTarget, Boot)] = [
      (.bootOpeningWidth, edit(boot) { $0.openingWidthCm = 123.4 }),
      (.bootOpeningHeight, edit(boot) { $0.openingHeightCm = 123.4 }),
      (.bootLength, edit(boot) { $0.lengthCm = 123.4 }),
      (.bootWidth, edit(boot) { $0.widthCm = 123.4 }),
      (.bootHeight, edit(boot) { $0.heightCm = 123.4 }),
    ]
    for target in TapeTarget.allCases {
      eq(expected.first { $0.0 == target }?.1 ?? boot, boot.withTape(target, 123.4))
    }
    eq(expected.map(\.0), TapeTarget.boot)
  }

  // Kotlin: hallwayMeasurementsChangeOnlyTheirOwnField
  func testHallwayMeasurementsChangeOnlyTheirOwnField() {
    let hall = H(101, 112, 243)
    let expected: [(TapeTarget, Hall)] = [
      (.hallWidth, edit(hall) { $0.widthCm = 123.4 }),
      (.hallTurnWidth, edit(hall) { $0.turnWidthCm = 123.4 }),
      (.hallCeiling, edit(hall) { $0.ceilingCm = 123.4 }),
    ]
    for target in TapeTarget.allCases {
      eq(expected.first { $0.0 == target }?.1 ?? hall, hall.withTape(target, 123.4))
    }
    eq(expected.map(\.0), TapeTarget.hall)
  }

  // Kotlin: liftMeasurementsChangeOnlyTheirOwnField
  func testLiftMeasurementsChangeOnlyTheirOwnField() {
    let lift = L(81, 202, 113, 144, 235)
    let expected: [(TapeTarget, Lift)] = [
      (.doorWidth, edit(lift) { $0.doorWidthCm = 123.4 }),
      (.doorHeight, edit(lift) { $0.doorHeightCm = 123.4 }),
      (.cabinWidth, edit(lift) { $0.cabinWidthCm = 123.4 }),
      (.cabinDepth, edit(lift) { $0.cabinDepthCm = 123.4 }),
      (.cabinHeight, edit(lift) { $0.cabinHeightCm = 123.4 }),
    ]
    for target in TapeTarget.allCases {
      eq(expected.first { $0.0 == target }?.1 ?? lift, lift.withTape(target, 123.4))
    }
    eq(expected.map(\.0), TapeTarget.lift)
  }

  // Kotlin: invalidMeasurementsLeaveEverySpaceUntouched
  func testInvalidMeasurementsLeaveEverySpaceUntouched() {
    let door = Door.typical
    let boot = Boot.estate
    let hall = Hall.typicalFor(.cm)
    let lift = Lift.typicalFor(.cm)
    for cm: Float in [0, -1, 0.9, 1000.1, .nan, .infinity, -.infinity] {
      for target in TapeTarget.allCases {
        eq(door, door.withTape(target, cm))
        eq(boot, boot.withTape(target, cm))
        eq(hall, hall.withTape(target, cm))
        eq(lift, lift.withTape(target, cm))
      }
    }
  }

  // Kotlin: fieldRangeBoundariesAreAcceptedForEverySpaceTarget
  func testFieldRangeBoundariesAreAcceptedForEverySpaceTarget() {
    for cm in [Dimensions.minCm, Dimensions.maxCm] {
      for target in TapeTarget.door {
        eq(
          cm,
          target == .doorWidth
            ? Door.typical.withTape(target, cm).widthCm : Door.typical.withTape(target, cm).heightCm
        )
      }
      let boot = Boot.estate
      let hall = Hall.typicalFor(.cm)
      let lift = Lift.typicalFor(.cm)
      for target in TapeTarget.boot {
        let measured = boot.withTape(target, cm)
        XCTAssertTrue(measured.isValid)
        XCTAssertNotEqual(boot, measured)
      }
      for target in TapeTarget.hall {
        let measured = hall.withTape(target, cm)
        XCTAssertTrue(measured.isValid)
        XCTAssertNotEqual(hall, measured)
      }
      for target in TapeTarget.lift {
        let measured = lift.withTape(target, cm)
        XCTAssertTrue(measured.isValid)
        XCTAssertNotEqual(lift, measured)
      }
    }
  }

  // Kotlin: projectionLandsOnTheViewAndNotBehindIt
  func testProjectionLandsOnTheViewAndNotBehindIt() {
    var m = [Float](repeating: 0, count: 16)
    m[0] = 1
    m[5] = 1
    m[10] = -1
    m[11] = -1
    m[14] = -0.1
    let mid = projectToView(m, P(0, 0, -1), 1000, 2000)!
    eq(500, mid.0, 1e-3)
    eq(1000, mid.1, 1e-3)
    let ur = projectToView(m, P(0.5, 0.5, -1), 1000, 2000)!
    eq(750, ur.0, 1e-3)
    eq(500, ur.1, 1e-3)
    XCTAssertNil(projectToView(m, P(0, 0, 1), 1000, 2000))
  }

}
