import XCTest
import RealityKit
import simd
@testable import WillItFit

@MainActor final class PlaceLoadingTests: XCTestCase {
  func testLatestTapBeforeLoadingPlacesTheObjectOnceItArrives() throws {
    let view = ARView(frame: .zero, cameraMode: .nonAR, automaticallyConfigureSession: false)
    let handle = PlaceHandle()
    handle.view = view
    defer { handle.detach() }
    var first = matrix_identity_float4x4
    first.columns.3 = [1, 0, -2, 1]
    var latest = first
    latest.columns.3 = [3, 0, -4, 1]
    handle.place(at: first)
    handle.place(at: latest)
    XCTAssertFalse(handle.placed)
    XCTAssertTrue(view.scene.anchors.isEmpty)
    let object = ModelEntity()
    handle.loaded(object)
    XCTAssertTrue(handle.placed)
    XCTAssertEqual(view.scene.anchors.count, 1)
    let anchor = try XCTUnwrap(handle.anchor)
    guard case let .world(transform) = anchor.anchoring.target else {
      return XCTFail("The queued tap must create a world anchor")
    }
    XCTAssertEqual(transform.columns.3, latest.columns.3)
    XCTAssertTrue(object.parent === anchor)
  }

  func testDismissalDiscardsATapWaitingForTheModel() {
    let view = ARView(frame: .zero, cameraMode: .nonAR, automaticallyConfigureSession: false)
    let handle = PlaceHandle()
    handle.view = view
    handle.place(at: matrix_identity_float4x4)
    handle.detach()
    handle.view = view
    handle.loaded(ModelEntity())
    XCTAssertFalse(handle.placed)
    XCTAssertTrue(view.scene.anchors.isEmpty)
    handle.detach()
  }
}
