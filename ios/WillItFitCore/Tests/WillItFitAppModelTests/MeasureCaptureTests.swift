import XCTest
import WillItFitCore
import WillItFitAppModel

final class MeasureCaptureTests: XCTestCase {
  private let sideDoor = ScannedOpening(widthCm: 80, heightCm: 200)

  func testAScannedDoorNeverReplacesAHallwaySize() {
    var check = CheckViewModel()
    check.space = .hall
    check.setCm(.hallWidth, 110); check.setCm(.hallTurn, 110); check.setCm(.hallHeight, 250)
    for field in MeasureField.object { check.setCm(field, 95) }
    let before = check
    XCTAssertNil(MeasureField.opening(of: .hall))
    XCTAssertFalse(check.useOpening(sideDoor))
    XCTAssertEqual(check.inputs, before.inputs)
    XCTAssertEqual(check.inputs[.hallWidth]?.cm, 110)
    XCTAssertEqual(check.inputs[.hallHeight]?.cm, 250)
    // The audit's case: a 95 cm cube still gets the answer of the real 110 cm hallway.
    XCTAssertEqual(check.verdict, before.verdict)
    XCTAssertEqual(check.verdict?.tone != .fails, true)
  }
  func testAScannedOpeningFillsOnlyTheOpeningOfItsSpace() {
    var door = CheckViewModel()
    let before = door
    XCTAssertTrue(door.useOpening(sideDoor))
    XCTAssertEqual(door.inputs[.doorWidth]?.cm, 80)
    XCTAssertEqual(door.inputs[.doorHeight]?.cm, 200)
    for field in MeasureField.allCases where field != .doorWidth && field != .doorHeight {
      XCTAssertEqual(door.inputs[field], before.inputs[field], field.rawValue)
    }
    var lift = CheckViewModel()
    lift.space = .lift
    let cabin = lift
    XCTAssertTrue(lift.useOpening(ScannedOpening(widthCm: 90, heightCm: 210)))
    XCTAssertEqual(lift.inputs[.liftDoorWidth]?.cm, 90)
    XCTAssertEqual(lift.inputs[.liftDoorHeight]?.cm, 210)
    for field in [MeasureField.liftWidth, .liftDepth, .liftHeight, .doorWidth, .doorHeight, .hallWidth, .hallHeight] {
      XCTAssertEqual(lift.inputs[field], cabin.inputs[field], field.rawValue)
    }
    var boot = CheckViewModel()
    boot.space = .boot
    let car = boot
    XCTAssertFalse(boot.useOpening(sideDoor))
    XCTAssertEqual(boot.inputs, car.inputs)
  }
  func testAnUnusableOpeningChangesNothing() {
    var check = CheckViewModel()
    let before = check
    XCTAssertFalse(check.useOpening(ScannedOpening(widthCm: 80, heightCm: 0)))
    XCTAssertFalse(check.useOpening(ScannedOpening(widthCm: .nan, heightCm: 200)))
    XCTAssertEqual(check.inputs, before.inputs)
  }

  func testAFinishedScanSurvivesAnInterruption() {
    var progress = MeasureProgress()
    progress.beginFinishing()
    XCTAssertTrue(progress.finishing)
    progress.finish([sideDoor])
    let finished = progress
    progress.interrupt()
    // Nothing to resume: the list is still there, the camera is not needed any more.
    XCTAssertEqual(progress, finished)
    XCTAssertTrue(progress.cameraOn)
    progress.resume()
    XCTAssertEqual(progress, finished)
    XCTAssertEqual(progress.openings, [sideDoor])
    progress.restart()
    XCTAssertEqual(progress.openings, [])
    XCTAssertFalse(progress.finished)
    XCTAssertNotEqual(progress.cameraID, finished.cameraID)
  }
  func testAMeasuredDistanceSurvivesAnInterruption() {
    var progress = MeasureProgress()
    progress.measured(83.5)
    let camera = progress.cameraID
    progress.interrupt()
    XCTAssertFalse(progress.cameraOn)
    XCTAssertEqual(progress.distanceCm, 83.5)
    progress.resume()
    XCTAssertTrue(progress.cameraOn)
    XCTAssertEqual(progress.distanceCm, 83.5)
    XCTAssertNotEqual(progress.cameraID, camera)
    progress.restart()
    XCTAssertNil(progress.distanceCm)
  }
  func testAnUnfinishedScanIsLostWithItsCamera() {
    var progress = MeasureProgress()
    progress.beginFinishing()
    progress.interrupt()
    XCTAssertFalse(progress.cameraOn)
    XCTAssertFalse(progress.finishing)
    XCTAssertFalse(progress.finished)
    let camera = progress.cameraID
    progress.resume()
    XCTAssertTrue(progress.cameraOn)
    XCTAssertNotEqual(progress.cameraID, camera)
    // Resuming twice starts one session, not two.
    let resumed = progress
    progress.resume()
    XCTAssertEqual(progress, resumed)
  }
}
