import XCTest
import WillItFitCore
import WillItFitAppModel

final class MeasureCaptureTests: XCTestCase {
  private let sideDoor = ScannedOpening(widthCm: 80, heightCm: 200)

  func testLiftEntranceOffersScanOnLidarAndTapeOnEveryDevice() {
    let opening = MeasureField.opening(of: .lift)
    XCTAssertEqual(opening?.width, .liftDoorWidth)
    XCTAssertEqual(opening?.height, .liftDoorHeight)
    XCTAssertTrue(MeasureField.offersRoomScan(.lift, lidar: true))
    XCTAssertFalse(MeasureField.tapeOnly(.lift, lidar: true, prefersTape: false))
    XCTAssertTrue(MeasureField.tapeOnly(.lift, lidar: true, prefersTape: true))
    XCTAssertFalse(MeasureField.offersRoomScan(.lift, lidar: false))
    XCTAssertTrue(MeasureField.tapeOnly(.lift, lidar: false, prefersTape: false))
  }

  func testEveryLiftTapeTargetAppliesOnlyToItsOwnField() {
    let targets = MeasureField.tape(of: .lift)
    XCTAssertFalse(targets.isEmpty)
    XCTAssertEqual(targets, [.liftDoorWidth, .liftDoorHeight, .liftWidth, .liftDepth, .liftHeight])
    for unit in LengthUnit.allCases {
      for target in targets {
        var check = CheckViewModel(unit: unit)
        check.space = .lift
        let before = check.inputs
        check.setCm(target, 123.4)
        XCTAssertEqual(check.inputs[target]?.cm, 123.4)
        for field in MeasureField.allCases where field != target {
          XCTAssertEqual(check.inputs[field], before[field], field.rawValue)
        }
      }
    }
  }

  func testLiftMeasurementLinkIsOfferedByTheCheckScreenPolicy() {
    XCTAssertTrue(MeasureField.offersMeasurement(.lift))
    XCTAssertTrue(MeasureField.offersMeasurement(.door))
    XCTAssertTrue(MeasureField.offersMeasurement(.hall))
    XCTAssertFalse(MeasureField.offersMeasurement(.boot))
  }

  func testAScannedDoorNeverReplacesAHallwaySize() throws {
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
    let verdict = try XCTUnwrap(check.verdict)
    XCTAssertEqual(verdict, before.verdict)
    XCTAssertNotEqual(verdict.tone, .fails)
    // What the defect did: the door's 80 × 200 written into the hallway refuses the same cube.
    check.setCm(.hallWidth, sideDoor.widthCm); check.setCm(.hallHeight, sideDoor.heightCm)
    XCTAssertEqual(try XCTUnwrap(check.verdict).tone, .fails)
  }
  /// The path the screen takes: a hallway never shows the room scan, whatever the device.
  func testAHallwayIsMeasuredWithTheTapeOnly() {
    for lidar in [true, false] {
      XCTAssertFalse(MeasureField.offersRoomScan(.hall, lidar: lidar))
      for prefersTape in [true, false] {
        XCTAssertTrue(MeasureField.tapeOnly(.hall, lidar: lidar, prefersTape: prefersTape))
      }
    }
    XCTAssertTrue(MeasureField.offersRoomScan(.door, lidar: true))
    XCTAssertFalse(MeasureField.tapeOnly(.door, lidar: true, prefersTape: false))
    XCTAssertTrue(MeasureField.tapeOnly(.door, lidar: true, prefersTape: true))
    XCTAssertFalse(MeasureField.offersRoomScan(.door, lidar: false))
    XCTAssertTrue(MeasureField.tapeOnly(.door, lidar: false, prefersTape: false))
  }
  /// The tape fills the sides of the space being checked and no other: a lift never measures
  /// into the door, a car boot measures nothing.
  func testTheTapeOnlyFillsTheSpaceBeingChecked() {
    XCTAssertEqual(MeasureField.tape(of: .door), [.doorWidth, .doorHeight])
    XCTAssertEqual(MeasureField.tape(of: .hall), [.hallWidth, .hallTurn, .hallHeight])
    XCTAssertEqual(MeasureField.tape(of: .lift), [.liftDoorWidth, .liftDoorHeight, .liftWidth, .liftDepth, .liftHeight])
    XCTAssertEqual(MeasureField.tape(of: .boot), [])
    for space in [Space.door, .hall, .lift, .boot] {
      let others = [Space.door, .hall, .lift].filter { $0 != space }.flatMap { MeasureField.space($0) }
      let tape = MeasureField.tape(of: space)
      XCTAssertTrue(tape.allSatisfy { !others.contains($0) && !MeasureField.object.contains($0) }, "\(space)")
      if let opening = MeasureField.opening(of: space) {
        XCTAssertTrue(tape.contains(opening.width) && tape.contains(opening.height), "\(space)")
      }
    }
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
    XCTAssertTrue(progress.finish([sideDoor], scan: progress.cameraID))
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
  func testAScanStillInProgressIsLostWithItsCamera() {
    var progress = MeasureProgress()
    let scan = progress.cameraID
    progress.interrupt()
    XCTAssertFalse(progress.cameraOn)
    // Its session is gone: "Finish scan" does nothing, and a late outcome is refused.
    progress.beginFinishing()
    XCTAssertFalse(progress.finishing)
    XCTAssertFalse(progress.finish([sideDoor], scan: scan))
    XCTAssertFalse(progress.finished)
    progress.resume()
    XCTAssertTrue(progress.cameraOn)
    XCTAssertNotEqual(progress.cameraID, scan)
    // Resuming twice starts one session, not two.
    let resumed = progress
    progress.resume()
    XCTAssertEqual(progress, resumed)
  }
  /// "Finish scan", then the lock screen or a call during "Processing…": the scan goes on to
  /// its result, and the list is on screen at the return, with no camera to resume.
  func testAScanBeingProcessedGoesOnThroughAnInterruption() {
    var progress = MeasureProgress()
    let scan = progress.cameraID
    progress.beginFinishing()
    progress.interrupt()
    XCTAssertTrue(progress.finishing)
    XCTAssertTrue(progress.cameraOn)
    XCTAssertEqual(progress.cameraID, scan)
    XCTAssertTrue(progress.finish([sideDoor], scan: scan))
    XCTAssertTrue(progress.finished)
    XCTAssertFalse(progress.finishing)
    XCTAssertTrue(progress.cameraOn)
    XCTAssertEqual(progress.openings, [sideDoor])
    progress.resume()
    XCTAssertEqual(progress.openings, [sideDoor])
    XCTAssertEqual(progress.cameraID, scan)
  }
  /// An old scan that ends, well or badly, after a new one has started never ends the new one.
  func testTheOutcomeOfAnAbandonedScanNeverEndsTheNextOne() {
    var progress = MeasureProgress()
    let old = progress.cameraID
    progress.beginFinishing()
    progress.restart()
    let fresh = progress
    XCTAssertNotEqual(fresh.cameraID, old)
    // The old processing fails: no empty list, no "finished" on the new scan.
    XCTAssertFalse(progress.finish([], scan: old))
    XCTAssertEqual(progress, fresh)
    // Or it succeeds late: its openings are not the new scan's.
    XCTAssertFalse(progress.finish([sideDoor], scan: old))
    XCTAssertEqual(progress, fresh)
    progress.beginFinishing()
    XCTAssertFalse(progress.finish([sideDoor], scan: old))
    XCTAssertTrue(progress.finishing)
    XCTAssertTrue(progress.finish([sideDoor], scan: progress.cameraID))
    XCTAssertEqual(progress.openings, [sideDoor])
    // A second outcome for a scan already finished changes nothing.
    XCTAssertFalse(progress.finish([], scan: progress.cameraID))
    XCTAssertEqual(progress.openings, [sideDoor])
  }
}
