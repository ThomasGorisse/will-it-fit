import XCTest
@testable import WillItFit
import WillItFitCore

@MainActor final class HomeStoreTests: XCTestCase {
  func testObjectsAndMeasurementsSurviveRelaunchWithoutOverwriting() throws {
    let suite = "HomeStoreTests-\(UUID().uuidString)"
    let defaults = try XCTUnwrap(UserDefaults(suiteName: suite))
    defer { defaults.removePersistentDomain(forName: suite) }
    let state = AppState(defaults: defaults)
    state.check.setCm(.doorWidth, 72)
    state.check.setCm(.liftWidth, 115)
    let dims = Dimensions(widthCm: 40, depthCm: 30, heightCm: 20)
    XCTAssertTrue(state.home.keep(name: "Box", dims: dims))
    XCTAssertTrue(state.home.keep(name: "box", dims: Dimensions(widthCm: 50, depthCm: 30, heightCm: 20)))
    let restored = AppState(defaults: defaults)
    XCTAssertTrue(MyThings.contains(restored.home.things, name: " BOX ", dims: dims))
    XCTAssertEqual(restored.home.things.map(\.name), ["Box", "box (2)"])
    XCTAssertEqual(restored.check.inputs[.doorWidth]?.cm, 72)
    XCTAssertEqual(restored.home.measured, [.door, .lift])
    XCTAssertEqual(restored.home.home(for: restored.check).lift?.cabinWidthCm, 115)
    restored.check.edit(.doorWidth, text: "")
    XCTAssertEqual(restored.home.home(for: restored.check).door.widthCm, 72)
    restored.home.replace(MyThings.rename(restored.home.things, oldName: "Box", name: "Books"))
    restored.home.replace(MyThings.remove(restored.home.things, name: "box (2)"))
    XCTAssertEqual(HomeStore(defaults: defaults).things.map(\.name), ["Books"])
  }
}
