import Foundation
import XCTest
import WillItFitCore
@testable import WillItFitAppModel

final class SharedHomeFileTests: XCTestCase {
  private func file() throws -> SharedHomeFile {
    let directory = FileManager.default.temporaryDirectory.appendingPathComponent(UUID().uuidString)
    try FileManager.default.createDirectory(at: directory, withIntermediateDirectories: false)
    addTeardownBlock { try FileManager.default.removeItem(at: directory) }
    return SharedHomeFile(directory: directory)
  }

  func testSharedTextUsesBuyersSavedDoorAndCanBeKeptInAnotherProcess() throws {
    let file = try file()
    let home = ListingHome(home: Home(door: Door(widthCm: 75, heightCm: 205), hall: .typical, boot: .estate),
      unit: .inch, current: Preset.sofa3.dimensions, includesCar: false, typicalEntry: false)
    try file.update { $0.publish(home, legacy: []) }
    let saved = try XCTUnwrap(file.read().home)
    let share = SharedListing.read(["Box", "80 x 80 x 80 cm"], unit: saved.unit, current: saved.current)
    guard case let .item(item) = share else { return XCTFail() }
    let verdict = saved.verdict(for: item.dimensions)
    XCTAssertEqual(verdict.worst, .door)
    XCTAssertEqual(verdict.blockedAt?.1.marginCm, -5)
    try file.update { $0.things = MyThings.keep($0.things, name: item.name, dims: item.dimensions)! }
    XCTAssertEqual(try file.read().things, [Thing(name: "Box", dims: item.dimensions)])
  }

  func testUpgradePreservesEarlyShareAndFullLegacyList() throws {
    let file = try file(), dims = Preset.washer.dimensions
    try file.update { $0.things = [Thing(name: "Box", dims: dims)] }
    let legacy = (1...MyThings.max).map { Thing(name: "Object \($0)", dims: dims) }
    try file.update { $0.publish(.typical(), legacy: legacy) }
    XCTAssertEqual(try file.read().things, legacy)
    try file.update { $0.things.removeFirst() }
    XCTAssertEqual(try file.read().things.last?.name, "Box")
    try file.update { $0.publish(.typical(), legacy: legacy) }
    XCTAssertEqual(try file.read().things.count, MyThings.max)
    XCTAssertFalse(try file.read().things.contains(legacy[0]))
  }

  func testConcurrentKeepsRespectNamesAndCapacity() throws {
    let file = try file()
    DispatchQueue.concurrentPerform(iterations: MyThings.max + 4) { i in
      do {
        try file.update {
          let dims = Dimensions(widthCm: Float(i + 1), depthCm: 2, heightCm: 3)
          if let updated = MyThings.keep($0.things, name: "Box", dims: dims) { $0.things = updated }
        }
      } catch { XCTFail(error.localizedDescription) }
    }
    let saved = try file.read().things
    XCTAssertEqual(saved.count, MyThings.max)
    XCTAssertEqual(Set(saved.map(\.name)).count, MyThings.max)
  }
}
