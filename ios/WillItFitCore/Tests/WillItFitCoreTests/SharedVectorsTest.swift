import Foundation
import XCTest

@testable import WillItFitCore

/// The vectors in testdata/ at the root of the repository, read here and by
/// app/src/test/java/com/gorisse/thomas/willitfit/fit/SharedVectorsTest.kt: the same inputs must
/// give the same answers on iOS and on Android. A change to one platform that the other does not
/// make fails one of the two.
final class SharedVectorsTest: XCTestCase {

  private struct Vectors<Case: Decodable>: Decodable {
    let toleranceCm: Float
    let cases: [Case]
  }

  private struct Sides: Decodable {
    let widthCm: Float?
    let depthCm: Float?
    let heightCm: Float?
  }

  private struct SizeTextCase: Decodable {
    let text: String
    let unit: String
    let expected: Sides?
  }

  private struct DoorCase: Decodable {
    struct Expected: Decodable {
      let fits: Bool
      let carry: Carry
      let marginCm: Float
      let isTight: Bool
    }
    let object: Sides
    let door: Sides
    let expected: Expected
  }

  private struct StairsCase: Decodable {
    struct Flight: Decodable {
      let widthCm: Float
      let headroomCm: Float
      let riseCm: Float
      let goingCm: Float
      let turn: Bool
    }
    struct Expected: Decodable {
      let fits: Bool
      let carry: Carry
      let marginCm: Float
      let limit: StairsLimit
      let isTight: Bool
    }
    let name: String
    let object: Sides
    let stairs: Flight
    let expected: Expected
  }

  /// testdata/`name`, found from this source file up to the root of the repository.
  private func vectors<Case: Decodable>(_ name: String, as _: Case.Type) throws -> Vectors<Case> {
    var dir = URL(fileURLWithPath: #filePath).deletingLastPathComponent()
    var file = dir.appendingPathComponent("testdata/\(name)")
    while !FileManager.default.fileExists(atPath: file.path) {
      let parent = dir.deletingLastPathComponent()
      if parent.path == dir.path {
        throw NSError(
          domain: "SharedVectorsTest", code: 1,
          userInfo: [NSLocalizedDescriptionKey: "testdata/\(name) not found above \(#filePath)"])
      }
      dir = parent
      file = dir.appendingPathComponent("testdata/\(name)")
    }
    return try JSONDecoder().decode(Vectors<Case>.self, from: Data(contentsOf: file))
  }

  func testSizeTextVectors() throws {
    let file = try vectors("size-text.json", as: SizeTextCase.self)
    XCTAssertFalse(file.cases.isEmpty)
    for c in file.cases {
      let got = sizesFromText(c.text, c.unit == "in" ? .inch : .cm)
      guard let expected = c.expected else {
        XCTAssertNil(got, "nothing in: \(c.text)")
        continue
      }
      guard let got else {
        XCTFail("sides in: \(c.text)")
        continue
      }
      for (key, want, have) in [
        ("widthCm", expected.widthCm, got.widthCm), ("depthCm", expected.depthCm, got.depthCm),
        ("heightCm", expected.heightCm, got.heightCm),
      ] {
        if let want {
          XCTAssertEqual(want, have ?? .nan, accuracy: file.toleranceCm, "\(key) of: \(c.text)")
        } else {
          XCTAssertNil(have, "\(key) of: \(c.text)")
        }
      }
    }
    print("SharedVectorsTest: \(file.cases.count) size-text vectors")
  }

  func testDoorVectors() throws {
    let file = try vectors("door.json", as: DoorCase.self)
    XCTAssertFalse(file.cases.isEmpty)
    for c in file.cases {
      let obj = Dimensions(
        widthCm: c.object.widthCm!, depthCm: c.object.depthCm!, heightCm: c.object.heightCm!)
      let v = checkDoor(obj, Door(widthCm: c.door.widthCm!, heightCm: c.door.heightCm!))
      let name = "\(c.object) through \(c.door)"
      XCTAssertEqual(c.expected.fits, v.fits, "fits: \(name)")
      XCTAssertEqual(c.expected.carry, v.carry, "carry: \(name)")
      XCTAssertEqual(c.expected.marginCm, v.marginCm, accuracy: file.toleranceCm, "margin: \(name)")
      XCTAssertEqual(c.expected.isTight, v.isTight, "tight: \(name)")
    }
    print("SharedVectorsTest: \(file.cases.count) door vectors")
  }

  func testStairsVectors() throws {
    let file = try vectors("stairs.json", as: StairsCase.self)
    XCTAssertFalse(file.cases.isEmpty)
    for c in file.cases {
      let obj = Dimensions(
        widthCm: c.object.widthCm!, depthCm: c.object.depthCm!, heightCm: c.object.heightCm!)
      let s = c.stairs
      let v = checkStairs(
        obj, Stairs(widthCm: s.widthCm, headroomCm: s.headroomCm, riseCm: s.riseCm, goingCm: s.goingCm, turn: s.turn))
      XCTAssertEqual(c.expected.fits, v.fits, "fits: \(c.name)")
      XCTAssertEqual(c.expected.carry, v.carry, "carry: \(c.name)")
      XCTAssertEqual(c.expected.marginCm, v.marginCm, accuracy: file.toleranceCm, "margin: \(c.name)")
      XCTAssertEqual(c.expected.limit, v.limit, "limit: \(c.name)")
      XCTAssertEqual(c.expected.isTight, v.isTight, "tight: \(c.name)")
    }
    print("SharedVectorsTest: \(file.cases.count) stairs vectors")
  }
}
