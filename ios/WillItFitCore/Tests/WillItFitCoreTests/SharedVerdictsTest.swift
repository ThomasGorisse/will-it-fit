import Foundation
import XCTest

@testable import WillItFitCore

/// testdata/verdicts.txt: thousands of sizes, half of them at the limit, answered by
/// tools/verdicts/oracle.cpp, which shares no line with the app. Read here and by
/// app/src/test/java/com/gorisse/thomas/willitfit/fit/SharedVerdictsTest.kt.
///
/// "It fits" when the oracle says it cannot is a failure: someone would carry a sofa for nothing.
/// The last two columns are the app's own answer, so that Android and iOS give the same one.
/// To record them again after a wanted change: WIF_RECORD=1 swift test --filter SharedVerdicts
final class SharedVerdictsTest: XCTestCase {
  private struct Answer { let fits: Bool, margin: Float, entry: Bool }

  private func answer(_ space: String, _ o: Dimensions, _ k: [Float]) -> Answer {
    switch space {
    case "door":
      let v = checkDoor(o, Door(widthCm: k[0], heightCm: k[1]))
      return Answer(fits: v.fits, margin: v.marginCm, entry: false)
    case "hall":
      let v = checkHall(o, Hall(widthCm: k[0], turnWidthCm: k[1], ceilingCm: k[2]))
      return Answer(fits: v.fits, margin: v.marginCm, entry: false)
    case "stairs":
      let v = checkStairs(o, Stairs(widthCm: k[0], headroomCm: k[1], riseCm: k[2], goingCm: k[3], turn: k[4] != 0))
      return Answer(fits: v.fits, margin: v.marginCm, entry: false)
    case "boot":
      var boot = Boot(openingWidthCm: k[0], openingHeightCm: k[1], lengthCm: k[2], widthCm: k[3], heightCm: k[4])
      boot.seatsDownLengthCm = k[5] > 0 ? k[5] : nil
      let v = checkCarBoot(o, boot)
      return Answer(fits: v.fits, margin: v.marginCm, entry: false)
    default:
      let v = checkLift(o, Lift(doorWidthCm: k[0], doorHeightCm: k[1], cabinWidthCm: k[2], cabinDepthCm: k[3], cabinHeightCm: k[4]))
      return Answer(fits: v.fits, margin: v.marginCm, entry: v.limit == .entry)
    }
  }

  private static let file: URL = {
    if let path = ProcessInfo.processInfo.environment["WIF_VERDICTS"] { return URL(fileURLWithPath: path) }
    var dir = URL(fileURLWithPath: #filePath)
    repeat { dir.deleteLastPathComponent() }
    while !FileManager.default.fileExists(atPath: dir.appendingPathComponent("testdata/verdicts.txt").path) && dir.path != "/"
    return dir.appendingPathComponent("testdata/verdicts.txt")
  }()

  func testTheVerdictNeverPromisesWhatCannotPass() throws {
    let environment = ProcessInfo.processInfo.environment
    let lines = try String(contentsOf: Self.file, encoding: .utf8).split(separator: "\n").map(String.init)
    var wrong: [String] = [], recorded: [String] = [], count: [String: Int] = [:], cautious: [String: Int] = [:]
    for line in lines {
      guard !line.hasPrefix("#") else { recorded.append(line); continue }
      let f = line.split(separator: " ").map(String.init)
      let space = f[0], unit: LengthUnit = f[1] == "in" ? .inch : .cm
      let sizes = space == "door" ? 2 : space == "hall" ? 3 : space == "boot" ? 6 : 5
      func cm(_ i: Int) -> Float { unit.toCm(Float(f[i])!) }
      let object = Dimensions(widthCm: cm(2), depthCm: cm(3), heightCm: cm(4))
      let passage = (0..<sizes).map { space == "stairs" && $0 == 4 ? Float(f[5 + $0])! : cm(5 + $0) }
      let possible = f[5 + sizes], legs = Int(f[6 + sizes])!
      let got = answer(space, object, passage)
      count[space, default: 0] += 1
      func fail(_ why: String) { wrong.append("\(why): \(line) -> \(got)") }

      if got.fits && possible == "0" { fail("says it fits, it cannot") }
      if !got.fits && possible == "1" {
        // A lift is entered by three known manoeuvres: a fourth may exist, the app then asks to check.
        if space == "lift" { cautious[space, default: 0] += 1 } else { fail("says no, it passes") }
      }

      // The number next to the tick or the cross, in both units.
      if got.fits != (got.margin >= 0) && !got.entry { fail("margin against the verdict") }
      for shown in [LengthUnit.cm, .inch] where !got.entry {
        let text = formatSignedMargin(got.margin, shown, over: !got.fits)
        let number = text.dropFirst().split(separator: " ").first.map(String.init) ?? ""
        if !text.hasPrefix("<") && (!text.hasPrefix(got.fits ? "+" : "−") || (Float(number) == 0 && got.margin != 0)) {
          fail("shown as \(text)")
        }
      }

      // Without its legs: never fewer than it takes, and what the button takes off does pass.
      let fits = { (d: Dimensions) in self.answer(space, d, passage).fits }
      if let needed = object.legsToRemove(unit: unit, fits: fits) {
        let units = Int(unit.fromCm(needed).rounded())
        if legs < 0 || units < legs { fail("legs: \(units) offered, \(legs) needed") }
        if !fits(object.withoutLegs(object.legsTakenOff(needed, unit: unit))) { fail("legs: does not pass without them") }
      } else if legs > 0 && !got.fits && space != "lift" { fail("legs: not offered, \(legs) are enough") }

      if environment["WIF_RECORD"] != nil {
        recorded.append((f.prefix(7 + sizes) + [got.fits ? "yes" : "no", String(format: "%.3f", got.margin)]).joined(separator: " "))
      } else if f.count >= 9 + sizes {
        if (f[7 + sizes] == "yes") != got.fits || abs(Float(f[8 + sizes])! - got.margin) > 0.01 { fail("not the recorded answer") }
      }
    }
    if environment["WIF_RECORD"] != nil {
      try (recorded.joined(separator: "\n") + "\n").write(to: Self.file, atomically: true, encoding: .utf8)
    }
    print("SharedVerdictsTest: \(count.sorted { $0.key < $1.key }), more cautious than needed: \(cautious)")
    XCTAssertGreaterThan(count.count, 4)
    XCTAssert(wrong.isEmpty, "\(wrong.count) wrong:\n" + wrong.prefix(25).joined(separator: "\n"))
  }
}
