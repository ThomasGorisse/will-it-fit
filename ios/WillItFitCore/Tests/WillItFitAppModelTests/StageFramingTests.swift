import XCTest
import simd
@testable import WillItFitAppModel

final class StageFramingTests: XCTestCase {
  let home = StageCameraPose(eye: [2, 3, 8], target: [0, 1, 0])
  func testHitHalvesDistanceAndKeepsNearSideOfSurface() {
    let hit = SIMD3<Float>(0, 2, 1)
    let next = doubleTapFraming(camera: home, home: home, hit: hit, radius: 1, closeUp: false)
    XCTAssertEqual(next.target, hit)
    XCTAssertEqual(simd_distance(next.eye, hit), simd_distance(home.eye, hit) * 0.5, accuracy: 0.0001)
    XCTAssertLessThan(simd_length(simd_cross(next.eye - hit, home.eye - hit)), 0.0001)
  }
  func testSecondTapAndManualZoomReturnToOriginalView() {
    XCTAssertEqual(doubleTapFraming(camera: home, home: home, hit: nil, radius: 1, closeUp: true), home)
    for scale in [Float(0.5), 0.89, 1.11, 2] {
      let camera = StageCameraPose(eye: home.target + (home.eye - home.target) * scale, target: home.target)
      XCTAssertEqual(doubleTapFraming(camera: camera, home: home, hit: nil, radius: 1, closeUp: false), home)
    }
  }
  func testMissTargetsCentreOutsideSphere() {
    let next = doubleTapFraming(camera: home, home: home, hit: nil, radius: 6, closeUp: false)
    XCTAssertEqual(next.target, home.target)
    XCTAssertGreaterThan(simd_distance(next.eye, next.target), 6)
  }
  func testNearbyHitNeverCrossesSurface() {
    let next = doubleTapFraming(camera: home, home: home, hit: home.eye - [0, 0, 0.01], radius: 2, closeUp: false)
    XCTAssertEqual(next.eye, home.eye)
  }
  func testDimensionAndViewportChangesFitAllCornersAtTheUsersAngle() {
    let camera = StageCameraPose(eye: [-4, 3, 5], target: [1, 1, 0])
    let boxes = [StageBox(center: [0, 2, -1], half: [2, 1, 3]), StageBox(center: [1, 0, 0], half: [0.5, 0.5, 4])]
    let back = simd_normalize(camera.eye - camera.target)
    let right = simd_normalize(simd_cross(SIMD3<Float>(0, 1, 0), back))
    let up = simd_cross(back, right)
    for aspect in [Float(0.5), 1.5] {
      let next = reframeStage(camera: camera, boxes: boxes, aspect: aspect, verticalFov: 46)
      XCTAssertLessThan(simd_length(simd_cross(simd_normalize(next.eye - next.target), back)), 0.0001)
      XCTAssertGreaterThan(simd_dot(next.eye - next.target, back), 0)
      for box in boxes { for sx in [-1, 1] as [Float] { for sy in [-1, 1] as [Float] { for sz in [-1, 1] as [Float] {
        let point = box.center + SIMD3<Float>(sx, sy, sz) * box.half - next.eye
        let depth = -simd_dot(point, back)
        XCTAssertLessThanOrEqual(abs(simd_dot(point, right)), depth * tan(46 * .pi / 360) * aspect * 0.88 + 0.0001)
        XCTAssertLessThanOrEqual(abs(simd_dot(point, up)), depth * tan(46 * .pi / 360) * 0.78 + 0.0001)
      } } } }
    }
  }
  func testReturnFromBehindOrbitsOutsideTheObject() {
    let back = StageCameraPose(eye: [0, 0, -4], target: .zero)
    let front = StageCameraPose(eye: [0, 0, 4], target: .zero)
    for i in 0...20 {
      let pose = back.interpolated(to: front, progress: Float(i) / 20)
      XCTAssertEqual(simd_length(pose.eye), 4, accuracy: 0.0001)
    }
  }
  func testEaseHasExactEndpointsAndSmoothProgress() {
    let next = StageCameraPose(eye: [-2, 1, 3], target: [1, 0, 0])
    XCTAssertEqual(home.interpolated(to: next, progress: 0), home)
    XCTAssertEqual(home.interpolated(to: next, progress: 1), next)
    let midpoint = home.interpolated(to: next, progress: 0.5)
    XCTAssertEqual(simd_distance(midpoint.eye, midpoint.target),
                   (simd_distance(home.eye, home.target) + simd_distance(next.eye, next.target)) / 2, accuracy: 0.0001)
    XCTAssertLessThan(simd_distance(home.eye, home.interpolated(to: next, progress: 0.1).eye), simd_distance(home.eye, next.eye) * 0.1)
  }
}
