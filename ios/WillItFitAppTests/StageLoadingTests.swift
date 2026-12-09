import XCTest
import RealityKit
@testable import WillItFit
import WillItFitCore

@MainActor final class StageLoadingTests: XCTestCase {
  func testAsyncCacheReturnsIndependentClones() async throws {
    await Furniture.prepare("box")
    let first = try XCTUnwrap(Furniture.model("box"))
    let second = try XCTUnwrap(Furniture.model("box"))
    XCTAssertFalse(first === second)
    let original = second.position
    first.position += [1, 2, 3]
    XCTAssertEqual(second.position, original)
    XCTAssertEqual(try XCTUnwrap(Furniture.model("box")).position, original)
  }

  func testLatestSelectionWinsAndResizeKeepsTheScene() async throws {
    let view = ARView(frame: CGRect(x: 0, y: 0, width: 390, height: 300),
                      cameraMode: .nonAR, automaticallyConfigureSession: false)
    let coordinator = StageCoordinator(handle: StageHandle())
    coordinator.attach(view)
    defer { coordinator.detach() }
    let door = Door.typical
    let bike = Preset.bike.dimensions, washer = Preset.washer.dimensions
    coordinator.show(.door(bike, door, checkDoor(bike, door)), dark: false)
    await Task.yield() // Let the first asynchronous request start before changing the selection.
    let latest = StageContent.door(washer, door, checkDoor(washer, door))
    coordinator.show(latest, dark: false)
    await coordinator.waitForScene()
    XCTAssertEqual(view.scene.anchors.count, 1)
    let anchor = try XCTUnwrap(view.scene.anchors.first)
    let object = try XCTUnwrap(anchor.findEntity(named: "stage-object"))
    let size = object.visualBounds(relativeTo: object).extents
    XCTAssertEqual(size.x, washer.widthCm / 100, accuracy: 0.001)
    XCTAssertEqual(size.y, washer.heightCm / 100, accuracy: 0.001)
    XCTAssertEqual(size.z, washer.depthCm / 100, accuracy: 0.001)
    view.frame.size.width = 700
    coordinator.show(latest, dark: false)
    await coordinator.waitForScene()
    XCTAssertTrue(view.scene.anchors.first === anchor)
  }
}
