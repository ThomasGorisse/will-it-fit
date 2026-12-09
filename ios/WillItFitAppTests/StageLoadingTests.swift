import XCTest
import RealityKit
import UIKit
@testable import WillItFit
import WillItFitCore

@MainActor final class StageLoadingTests: XCTestCase {
  func testAsyncCacheReturnsIndependentClones() async throws {
    let loaded = await Furniture.model("box") // No caller-side warm-up is required.
    let first = try XCTUnwrap(loaded)
    let next = await Furniture.model("box")
    let second = try XCTUnwrap(next)
    XCTAssertFalse(first === second)
    let original = second.position
    first.position += [1, 2, 3]
    XCTAssertEqual(second.position, original)
    let cached = await Furniture.model("box")
    XCTAssertEqual(try XCTUnwrap(cached).position, original)
  }

  func testPreparationUsesTheSameMissModelsAsSceneAssembly() async throws {
    for preset in [Preset.sofa2, .sofa3] {
      let dims = preset.dimensions
      let name = Furniture.file(dims)
      XCTAssertEqual(Furniture.files(dims, miss: true), [name + "_miss", name])
      await Furniture.prepare(dims, miss: true)
      for file in Furniture.files(dims, miss: true) {
        XCTAssertNotNil(Furniture.cachedModel(file), file)
      }
      XCTAssertEqual(Furniture.entity(dims, miss: true).children.first?.name,
        Furniture.cachedModel(name + "_miss")?.name)
    }
    XCTAssertEqual(Furniture.files(Preset.washer.dimensions, miss: true), ["washer"])
  }

  func testLatestSelectionWinsAndResizeKeepsTheScene() async throws {
    let view = ARView(frame: CGRect(x: 0, y: 0, width: 390, height: 300),
                      cameraMode: .nonAR, automaticallyConfigureSession: false)
    let handle = StageHandle()
    let firstLoad = LoadGate()
    let started = expectation(description: "First load is suspended")
    let returned = expectation(description: "Cancelled first load returns late")
    let door = Door.typical
    let bike = Preset.bike.dimensions, washer = Preset.washer.dimensions
    let first = StageContent.door(bike, door, checkDoor(bike, door), miss: false)
    let coordinator = StageCoordinator(handle: handle, loadScene: { content, dark in
      if content == first { await firstLoad.pause(started: started) }
      await StageCoordinator.prepareScene(content, dark: dark)
      if content == first { returned.fulfill() }
    }, loadLight: { nil })
    coordinator.attach(view, dark: false)
    defer { firstLoad.release(); coordinator.detach() }
    let indicator = try XCTUnwrap(view.subviews.compactMap { $0 as? UIActivityIndicatorView }.first)
    XCTAssertTrue(indicator.isAnimating)
    coordinator.show(first, dark: false)
    await fulfillment(of: [started], timeout: 10)
    XCTAssertTrue(indicator.isAnimating)
    XCTAssertFalse(handle.matches(first, false))
    let staleShare = Task { await handle.snapshot(for: first, dark: false) }
    let latest = StageContent.door(washer, door, checkDoor(washer, door), miss: false)
    coordinator.show(latest, dark: false)
    await coordinator.waitForScene()
    XCTAssertEqual(view.scene.anchors.count, 1)
    // The offscreen view has assembled its entities but has not drawn a frame yet.
    coordinator.show(latest, dark: false)
    XCTAssertTrue(indicator.isAnimating)
    coordinator.sceneDidUpdate(1.0 / 60)
    XCTAssertTrue(indicator.isAnimating)
    coordinator.sceneDidUpdate(1.0 / 60)
    XCTAssertFalse(indicator.isAnimating)
    XCTAssertTrue(indicator.isHidden)
    let anchor = try XCTUnwrap(view.scene.anchors.first)
    let object = try XCTUnwrap(anchor.findEntity(named: "stage-object"))
    let size = object.visualBounds(relativeTo: object).extents
    XCTAssertEqual(size.x, washer.widthCm / 100, accuracy: 0.001)
    XCTAssertEqual(size.y, washer.heightCm / 100, accuracy: 0.001)
    XCTAssertEqual(size.z, washer.depthCm / 100, accuracy: 0.001)
    // The old load deliberately ignores cancellation and arrives after the new scene.
    firstLoad.release()
    await fulfillment(of: [returned], timeout: 30)
    await coordinator.waitForScene()
    XCTAssertTrue(view.scene.anchors.first === anchor)
    XCTAssertTrue(handle.matches(latest, false))
    XCTAssertFalse(handle.matches(first, false))
    let rejected = await staleShare.value
    XCTAssertNil(rejected)
    view.frame.size.width = 700
    coordinator.show(latest, dark: false)
    await coordinator.waitForScene()
    XCTAssertTrue(view.scene.anchors.first === anchor)
    let edit = doorContent(.sofa2)
    coordinator.show(edit, dark: false)
    XCTAssertFalse(indicator.isAnimating)
    await coordinator.waitForScene()
    XCTAssertTrue(handle.matches(edit, false))
    XCTAssertFalse(indicator.isAnimating)
  }

  func testZeroSizeInvalidatesPendingLoadAndReturningToItsContentLoadsAgain() async throws {
    let view = makeView(), handle = StageHandle(), gate = LoadGate()
    let started = expectation(description: "First load started")
    let returned = expectation(description: "First load returned")
    var calls = 0
    let coordinator = StageCoordinator(handle: handle, loadScene: { content, dark in
      calls += 1
      let first = calls == 1
      if first { await gate.pause(started: started) }
      await StageCoordinator.prepareScene(content, dark: dark)
      if first { returned.fulfill() }
    }, loadLight: { nil })
    coordinator.attach(view, dark: false)
    defer { gate.release(); coordinator.detach() }
    let first = doorContent(.bike)
    coordinator.show(first, dark: false)
    await fulfillment(of: [started], timeout: 10)
    view.frame.size = .zero
    coordinator.show(doorContent(.washer), dark: false)
    gate.release()
    await fulfillment(of: [returned], timeout: 10)
    await coordinator.waitForScene() // Must not spin on the completed obsolete task.
    XCTAssertTrue(view.scene.anchors.isEmpty)
    view.frame.size = CGSize(width: 390, height: 300)
    coordinator.show(first, dark: false)
    await coordinator.waitForScene()
    XCTAssertGreaterThanOrEqual(calls, 2)
    XCTAssertTrue(handle.matches(first, false))
    XCTAssertEqual(view.scene.anchors.count, 1)
  }

  func testDetachInvalidatesPendingLoadBeforeReattachingTheSameContent() async throws {
    let view = makeView(), handle = StageHandle(), gate = LoadGate()
    let started = expectation(description: "Load before dismissal started")
    let returned = expectation(description: "Dismissed load returned")
    var calls = 0
    let coordinator = StageCoordinator(handle: handle, loadScene: { content, dark in
      calls += 1
      let first = calls == 1
      if first { await gate.pause(started: started) }
      await StageCoordinator.prepareScene(content, dark: dark)
      if first { returned.fulfill() }
    }, loadLight: { nil })
    coordinator.attach(view, dark: false)
    defer { gate.release(); coordinator.detach() }
    let content = doorContent(.washer)
    coordinator.show(content, dark: false)
    await fulfillment(of: [started], timeout: 10)
    coordinator.detach()
    gate.release()
    await fulfillment(of: [returned], timeout: 10)
    await coordinator.waitForScene()
    XCTAssertNil(handle.view)
    XCTAssertFalse(handle.matches(content, false))
    XCTAssertTrue(view.scene.anchors.isEmpty)
    let nextView = makeView()
    coordinator.attach(nextView, dark: false)
    coordinator.show(content, dark: false)
    await coordinator.waitForScene()
    XCTAssertTrue(handle.matches(content, false))
    XCTAssertEqual(nextView.scene.anchors.count, 1)
    XCTAssertTrue(view.scene.anchors.isEmpty)
  }

  func testReadyWaitsForLightingAndMissingStudioPreservesDefaultExposure() async {
    let view = makeView(), handle = StageHandle(), gate = LoadGate()
    view.environment.lighting.intensityExponent = 0.7
    let started = expectation(description: "Lighting load started")
    let waiting = expectation(description: "Ready was called")
    let coordinator = StageCoordinator(handle: handle, loadLight: {
      await gate.pause(started: started); return nil // iOS 17 / missing HDR resource.
    })
    coordinator.attach(view, dark: true)
    defer { gate.release(); coordinator.detach() }
    coordinator.show(doorContent(.washer), dark: true)
    var ready = false
    let waiter = Task { waiting.fulfill(); await handle.ready(); ready = true }
    await fulfillment(of: [started, waiting], timeout: 10)
    XCTAssertFalse(ready)
    gate.release()
    await waiter.value
    XCTAssertTrue(ready)
    XCTAssertEqual(view.environment.lighting.intensityExponent, 0.7)
  }

  private func makeView() -> ARView {
    ARView(frame: CGRect(x: 0, y: 0, width: 390, height: 300),
           cameraMode: .nonAR, automaticallyConfigureSession: false)
  }

  private func doorContent(_ preset: Preset) -> StageContent {
    let dims = preset.dimensions, door = Door.typical
    return .door(dims, door, checkDoor(dims, door), miss: false)
  }
}

/// A real suspension controlled by the test, including when its loading task is cancelled.
@MainActor private final class LoadGate {
  private var continuation: CheckedContinuation<Void, Never>?
  func pause(started: XCTestExpectation) async {
    await withCheckedContinuation {
      continuation = $0
      started.fulfill()
    }
  }
  func release() { continuation?.resume(); continuation = nil }
}
