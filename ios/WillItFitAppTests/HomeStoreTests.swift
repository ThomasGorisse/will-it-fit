import XCTest
@testable import WillItFit
import WillItFitAppModel
import WillItFitCore

@MainActor final class HomeStoreTests: XCTestCase {
  func testQuickSaveShowsTheNameThatReopensTheSameSofa() throws {
    let suite = "QuickSave-\(UUID().uuidString)"
    let defaults = try XCTUnwrap(UserDefaults(suiteName: suite))
    defer { defaults.removePersistentDomain(forName: suite) }
    let state = AppState(defaults: defaults)
    state.setUnit(.cm)
    state.open(.sofa3)
    state.check.edit(.doorWidth, text: "78")
    state.check.takeLegsOff()
    state.check.stepLegs(1)
    XCTAssertEqual(state.check.verdict?.marginCm, 6)
    XCTAssertTrue(state.keepCurrent(typedName: "Salon"))
    state.check.putLegsBack()
    XCTAssertTrue(state.keepCurrent())
    XCTAssertEqual(state.check.name, "Salon (2)")
    let displayed = try XCTUnwrap(state.home.things.first { $0.name == state.check.name })
    state.open(displayed, in: .door)
    XCTAssertEqual(state.check.verdict?.marginCm, -7)

    // Saving the same variant again must find it even when it is no longer last.
    XCTAssertTrue(state.home.keep(name: "Other", dims: Preset.washer.dimensions))
    state.open(try XCTUnwrap(state.home.things.first), in: .door)
    XCTAssertEqual(state.check.verdict?.marginCm, 6)
    state.check.putLegsBack()
    XCTAssertTrue(state.keepCurrent())
    XCTAssertEqual(state.check.name, "Salon (2)")
    XCTAssertEqual(state.home.things.count, 3)
  }

  func testKeepingTheCurrentSofaLocksItsSizesBeforeReopening() throws {
    let suite = "KeepCurrent-\(UUID().uuidString)"
    let defaults = try XCTUnwrap(UserDefaults(suiteName: suite))
    defer { defaults.removePersistentDomain(forName: suite) }
    let state = AppState(defaults: defaults)
    state.setUnit(.cm)
    state.open(.sofa3)
    state.check.edit(.doorWidth, text: "71,5")
    state.check.edit(.doorHeight, text: "200")
    state.check.takeLegsOff()
    state.check.stepLegs(-3)
    XCTAssertEqual(state.check.verdict?.marginCm, -0.5)
    XCTAssertTrue(state.keepCurrent())
    let saved = try XCTUnwrap(state.home.things.first)
    state.setUnit(.inch)
    XCTAssertEqual(state.check.object, saved.dims)
    XCTAssertEqual(state.check.savedLegs, saved.legs)
    XCTAssertEqual(state.check.carriedObject?.heightCm, 72)
    XCTAssertEqual(state.check.verdict?.marginCm, -0.5)

    state.setUnit(.cm)
    state.open(.sofa3)
    XCTAssertFalse(state.keepCurrent(typedName: saved.name))
    XCTAssertEqual(state.check.preset, .sofa3)
    state.check.takeLegsOff()
    XCTAssertTrue(state.keepCurrent(typedName: "Living room"))
    state.setUnit(.inch)
    XCTAssertEqual(state.check.name, "Living room")
    XCTAssertEqual(state.check.object, saved.dims)
    XCTAssertEqual(state.check.savedLegs, state.home.things.last?.legs)
    XCTAssertTrue(state.check.legsTypical)
  }

  func testPastingTheDisplayedDoorAndHallCountsAsMeasuringThem() throws {
    let suite = "TypedExamples-\(UUID().uuidString)"
    let defaults = try XCTUnwrap(UserDefaults(suiteName: suite))
    defer { defaults.removePersistentDomain(forName: suite) }
    let state = AppState(defaults: defaults)
    state.setUnit(.inch)
    state.check.edit(.doorWidth, text: "30.0")
    state.check.edit(.doorHeight, text: "80.0")
    state.check.edit(.hallWidth, text: "36.0")
    let cube = Dimensions(widthCm: 77, depthCm: 77, heightCm: 77)
    XCTAssertTrue(state.home.keep(name: "Cube", dims: cube))
    state.open(try XCTUnwrap(state.home.things.first), in: .door)
    XCTAssertNil(state.exampleTitle)
    XCTAssertEqual(state.check.verdict?.tone, .fails)
    state.setUnit(.cm)
    XCTAssertEqual(state.check.verdict?.tone, .fails)
    for home in [state, AppState(defaults: defaults)] {
      XCTAssertEqual(home.home.measured, [.door, .hall])
      XCTAssertEqual(home.check.door, .typicalInch)
      XCTAssertEqual(home.check.hall, .typicalInch)
    }
  }

  func testAHallwayWithOnlyItsWidthTypedIsNotAnAnswerForASofa() throws {
    let suite = "HallSides-\(UUID().uuidString)"
    let defaults = try XCTUnwrap(UserDefaults(suiteName: suite))
    defer { defaults.removePersistentDomain(forName: suite) }
    let state = AppState(defaults: defaults)
    state.setUnit(.cm)
    state.open(.sofa3)
    state.check.space = .hall
    state.check.edit(.hallWidth, text: "100")
    XCTAssertTrue(state.home.keep(name: "Sofa", dims: Preset.sofa3.dimensions))
    func asks(_ state: AppState) -> Bool? { state.home.rows(for: state.check).first?.1.hall.needsCheck }
    for home in [state, AppState(defaults: defaults)] {
      home.check.space = .hall
      XCTAssertEqual(home.exampleTitle, "Example · Width after turn")
      XCTAssertEqual(asks(home), true)
    }
    // Typing the usual size confirms it. The sofa stands on its end, so the ceiling counts too.
    state.check.edit(.hallTurn, text: "90")
    XCTAssertEqual(state.exampleTitle, "Example · Ceiling height")
    state.check.edit(.hallHeight, text: "240")
    for home in [state, AppState(defaults: defaults)] {
      home.check.space = .hall
      XCTAssertNil(home.exampleTitle)
      XCTAssertEqual(asks(home), false)
      XCTAssertNotEqual(home.check.answer()?.tone, .fails)
    }
    // The turn is into an ordinary room, through its door.
    state.check.edit(.hallTurn, text: "83")
    XCTAssertNil(state.exampleTitle)
    XCTAssertEqual(state.check.answer()?.tone, .fails)
  }

  func testAReceivedHallwayIsWhollyGivenAndAnObjectAloneIsNot() throws {
    let suite = "ReceivedHall-\(UUID().uuidString)"
    let defaults = try XCTUnwrap(UserDefaults(suiteName: suite))
    defer { defaults.removePersistentDomain(forName: suite) }
    let state = AppState(defaults: defaults)
    state.setUnit(.cm)
    let sofa = "220x95x85"
    state.receive(try XCTUnwrap(URL(string: SharedCheck.linkBase + "#o=\(sofa)&hall=100x90x240")))
    XCTAssertNil(state.exampleTitle)
    state.receive(try XCTUnwrap(URL(string: SharedCheck.linkBase + "#o=\(sofa)")))
    state.check.space = .hall
    state.check.edit(.hallWidth, text: "100")
    XCTAssertEqual(state.exampleTitle, "Example · Width after turn")
    state.path = []
    XCTAssertTrue(state.home.measured.isEmpty)
  }

  func testReopenedLegEstimateKeepsTheDoorAndCannotPromiseAFitWithFoldedSeats() throws {
    let suite = "SavedLegs-\(UUID().uuidString)"
    let defaults = try XCTUnwrap(UserDefaults(suiteName: suite))
    defer { defaults.removePersistentDomain(forName: suite) }
    let state = AppState(defaults: defaults)
    state.setUnit(.cm)
    state.selectCar(.estate)
    state.check.select(.sofa2)
    state.check.edit(.objectHeight, text: "77")
    state.check.edit(.doorWidth, text: "72,51")
    state.check.takeLegsOff()
    XCTAssertTrue(state.home.keep(name: "Sofa", dims: try XCTUnwrap(state.check.object), legs: state.check.savedLegs))

    let restored = AppState(defaults: defaults)
    let (thing, row) = try XCTUnwrap(restored.home.rows(for: restored.check).first)
    XCTAssertFalse(row.door.fits)
    XCTAssertFalse(row.boot.fits)
    restored.open(thing, in: .boot)
    XCTAssertEqual(restored.check.door, state.check.door)
    XCTAssertTrue(restored.check.legsEstimated)
    XCTAssertEqual(restored.check.answer()?.tone, .tight)
  }

  func testPartialLiftRequiresCabinWidthAcrossUnitsAndRelaunch() throws {
    let suite = "PartialLift-\(UUID().uuidString)"
    let defaults = try XCTUnwrap(UserDefaults(suiteName: suite))
    defer { defaults.removePersistentDomain(forName: suite) }
    let state = AppState(defaults: defaults)
    state.setUnit(.cm)
    state.check.space = .lift
    state.check.edit(.liftDoorWidth, text: "150")
    state.check.setCm(.liftDoorHeight, 200, measured: true)
    state.check.setCm(.liftDepth, 200)
    state.check.setCm(.liftHeight, 210)
    XCTAssertNotNil(state.exampleTitle)
    let cube = Dimensions(widthCm: 120, depthCm: 120, heightCm: 120)
    state.check.setCm(.doorWidth, 200)
    state.check.setCm(.hallWidth, 250)
    state.check.setCm(.hallTurn, 250)
    for unit in [LengthUnit.cm, .inch, .cm] {
      let restored = AppState(defaults: defaults)
      restored.setUnit(unit)
      restored.check.space = .lift
      XCTAssertNotNil(restored.exampleTitle)
      let snapshot = restored.home.listingHome(for: restored.check)
      XCTAssertEqual(snapshot.home.missingLift, [.liftWidth])
      XCTAssertEqual(snapshot.verdict(for: cube).toVerify?.1.missing, .liftWidth)
      XCTAssertEqual(movingDay(cube, snapshot.home).lift?.fits, false)
    }
    let restored = AppState(defaults: defaults)
    restored.check.space = .lift
    restored.check.edit(.liftWidth, text: "140")
    XCTAssertNil(restored.exampleTitle)
    XCTAssertTrue(try XCTUnwrap(movingDay(cube, restored.home.home(for: restored.check)).lift).fits)
  }

  func testLegacySavedLiftRemainsFullyMeasured() throws {
    let suite = "LegacyLift-\(UUID().uuidString)"
    let defaults = try XCTUnwrap(UserDefaults(suiteName: suite))
    defer { defaults.removePersistentDomain(forName: suite) }
    defaults.set(try JSONEncoder().encode([
      "liftDoorWidth": Float(150), "liftDoorHeight": 200, "liftWidth": 140,
      "liftDepth": 200, "liftHeight": 210
    ]), forKey: "homeSizes")
    defaults.set([Space.lift.rawValue], forKey: "homeMeasured")
    let state = AppState(defaults: defaults)
    let home = state.home.home(for: state.check)
    XCTAssertEqual(home.missingLift, [])
    XCTAssertTrue(try XCTUnwrap(movingDay(Dimensions(widthCm: 120, depthCm: 120, heightCm: 120), home).lift).fits)
  }

  func testLegacyAndCatalogueCarsSurviveRelaunchAndReplaceEachOther() throws {
    let suite = "CatalogueCar-\(UUID().uuidString)"
    let defaults = try XCTUnwrap(UserDefaults(suiteName: suite))
    defer { defaults.removePersistentDomain(forName: suite) }
    defaults.set("ESTATE", forKey: "homeCar")
    let state = AppState(defaults: defaults)
    XCTAssertEqual(state.home.car, .estate)
    XCTAssertEqual(state.check.boot, BootPreset.estate.boot)
    let car = try XCTUnwrap(CarCatalogue.search("golf 2015").first)
    state.selectCar(car)
    let restored = AppState(defaults: defaults)
    XCTAssertEqual(restored.check.catalogueCarID, car.id)
    XCTAssertEqual(restored.check.boot, car.boot)
    XCTAssertEqual(restored.home.home(for: restored.check).boot, car.boot)
    XCTAssertTrue(restored.home.hasCar)
    XCTAssertTrue(restored.home.bootLabel.contains(car.years))
    restored.selectCar(.clio)
    let legacy = AppState(defaults: defaults)
    XCTAssertEqual(legacy.home.car, .clio)
    XCTAssertNil(legacy.home.catalogueCarID)
    XCTAssertNil(legacy.check.catalogueCarID)
    XCTAssertEqual(legacy.check.boot, BootPreset.clio.boot)
  }

  func testOpeningASavedThingIn3DKeepsTheCatalogueCarAndItsVerdict() throws {
    let suite = "SavedThing-\(UUID().uuidString)"
    let defaults = try XCTUnwrap(UserDefaults(suiteName: suite))
    defer { defaults.removePersistentDomain(forName: suite) }
    let state = AppState(defaults: defaults)
    let golf = try XCTUnwrap(CarCatalogue.search("golf 2015").first)
    state.selectCar(golf)
    XCTAssertTrue(state.home.keep(name: "Cube", dims: Dimensions(widthCm: 60, depthCm: 60, heightCm: 60)))
    let (thing, row) = try XCTUnwrap(state.home.rows(for: state.check).first)
    let verdict = state.home.verdict(row)
    XCTAssertEqual(verdict.worst, .boot)
    XCTAssertEqual(row.boot.marginCm, -5.6, accuracy: 0.001)

    state.open(thing, in: verdict.worst)
    XCTAssertEqual(state.check.catalogueCarID, golf.id)
    guard case let .boot(_, boot, result) = state.check.answer()?.stage else { return XCTFail("Expected a car trunk") }
    XCTAssertEqual(boot, golf.boot)
    XCTAssertFalse(result.fits)
    XCTAssertEqual(result.marginCm, row.boot.marginCm)
  }

  func testFirstCheckShowsAnExampleUntilThatSpaceIsEdited() throws {
    let suite = "ExampleCheck-\(UUID().uuidString)"
    let defaults = try XCTUnwrap(UserDefaults(suiteName: suite))
    defer { defaults.removePersistentDomain(forName: suite) }
    let state = AppState(defaults: defaults)
    state.open(.sofa3)
    state.setUnit(.inch)
    XCTAssertEqual(state.exampleTitle, "Example · Door · 30 × 80 in")
    XCTAssertEqual(state.check.answer()?.tone, .fails)
    state.check.edit(.doorWidth, text: "36")
    XCTAssertNil(state.exampleTitle)
    XCTAssertEqual(state.check.answer()?.tone, .fits)
    XCTAssertNil(AppState(defaults: defaults).exampleTitle)
    for space in [Space.hall, .lift] {
      state.check.space = space
      XCTAssertNotNil(state.exampleTitle)
    }
    state.check.space = .boot
    XCTAssertNil(state.exampleTitle)
    XCTAssertNil(state.check.answer())
    state.selectCar(.estate)
    let restored = AppState(defaults: defaults)
    restored.check.space = .boot
    XCTAssertNotNil(restored.check.answer())
  }

  func testReceivedDoorCheckShowsTheSendersVerdictEvenInANewHome() throws {
    let suite = "SharedExampleCheck-\(UUID().uuidString)"
    let defaults = try XCTUnwrap(UserDefaults(suiteName: suite))
    defer { defaults.removePersistentDomain(forName: suite) }
    let state = AppState(defaults: defaults)
    state.receive(try XCTUnwrap(URL(string: SharedCheck.linkBase + "#o=80x80x80&door=90x210")))
    XCTAssertNil(state.exampleTitle)
    state.check.space = .hall
    XCTAssertNotNil(state.exampleTitle)
    state.path = []
    XCTAssertNotNil(state.exampleTitle)
  }

  func testSellerLinkAfterSharedDoorUsesTypicalDoorUntilLocallyMeasured() throws {
    let suite = "SellerExample-\(UUID().uuidString)"
    let defaults = try XCTUnwrap(UserDefaults(suiteName: suite))
    defer { defaults.removePersistentDomain(forName: suite) }
    let state = AppState(defaults: defaults)
    state.receive(try XCTUnwrap(URL(string: SharedCheck.linkBase + "#o=80x80x80&door=90x210")))
    state.receive(try XCTUnwrap(URL(string: "https://thomasgorisse.github.io/willitfit/?o=80x80x80&name=Cube")))
    state.setUnit(.inch)
    XCTAssertNotNil(state.exampleTitle)
    XCTAssertEqual(state.check.inputs[.doorWidth]?.cm, Door.typicalFor(.inch).widthCm)
    state.check.edit(.doorWidth, text: "36")
    XCTAssertNil(state.exampleTitle)
    state.path = []
    XCTAssertNotNil(state.exampleTitle)
    XCTAssertTrue(state.home.measured.isEmpty)
  }

  func testApplyingTheTypicalOpeningKeepsItsMeasuredSizeInInchesAndAfterRelaunch() throws {
    let suite = "MeasuredTypical-\(UUID().uuidString)"
    let defaults = try XCTUnwrap(UserDefaults(suiteName: suite))
    defer { defaults.removePersistentDomain(forName: suite) }
    let state = AppState(defaults: defaults)
    state.setUnit(.cm)
    XCTAssertNotNil(state.exampleTitle)
    XCTAssertTrue(state.check.useOpening(ScannedOpening(widthCm: 78, heightCm: 200)))
    state.setUnit(.inch)
    for home in [state, AppState(defaults: defaults)] {
      XCTAssertNil(home.exampleTitle)
      XCTAssertTrue(home.home.measured.contains(.door))
      XCTAssertEqual(home.check.inputs[.doorWidth]?.cm, 78)
      XCTAssertEqual(home.check.inputs[.doorHeight]?.cm, 200)
      for field in MeasureField.object { home.check.setCm(field, 77) }
      XCTAssertEqual(home.check.verdict?.marginCm, 1)
    }
  }

  func testTypicalMeasuredDoorSurvivesRelaunchBeforeSwitchingToInches() throws {
    let suite = "RelaunchedMeasuredDoor-\(UUID().uuidString)"
    let defaults = try XCTUnwrap(UserDefaults(suiteName: suite))
    defer { defaults.removePersistentDomain(forName: suite) }
    let state = AppState(defaults: defaults)
    state.setUnit(.cm)
    let door = Door.typicalFor(.cm)
    XCTAssertTrue(state.check.useOpening(ScannedOpening(widthCm: door.widthCm, heightCm: door.heightCm)))

    let restored = AppState(defaults: defaults)
    XCTAssertEqual(restored.home.measured, [.door])
    restored.setUnit(.inch)
    XCTAssertEqual(restored.check.inputs[.doorWidth]?.cm, door.widthCm)
    XCTAssertEqual(restored.check.inputs[.doorHeight]?.cm, door.heightCm)
    for field in MeasureField.object { restored.check.setCm(field, 77) }
    XCTAssertEqual(restored.check.verdict?.marginCm, 1)
  }

  func testRoomScanAndTapeStoreTheSameMillimetreAndVerdict() throws {
    let meters: Float = 0.8004
    let opening = try XCTUnwrap(ScannedOpening(id: UUID(), widthMeters: meters, heightMeters: 2))
    let distance = tapeCm(TapePoint(x: 0, y: 0, z: 0), TapePoint(x: meters, y: 0, z: 0))
    for unit in LengthUnit.allCases {
      for scan in [true, false] {
        let suite = "ARPrecision-\(UUID().uuidString)"
        let defaults = try XCTUnwrap(UserDefaults(suiteName: suite))
        defer { defaults.removePersistentDomain(forName: suite) }
        let state = AppState(defaults: defaults)
        state.setUnit(unit)
        if scan { XCTAssertTrue(state.check.useOpening(opening)) }
        else { state.check.setCm(.doorWidth, distance, measured: true) }
        XCTAssertEqual(state.check.inputs[.doorWidth]?.cm, 80)
        let restored = AppState(defaults: defaults)
        XCTAssertEqual(restored.check.inputs[.doorWidth]?.cm, 80)
        for field in MeasureField.object { restored.check.setCm(field, 80.02) }
        XCTAssertEqual(restored.check.verdict?.tone, .fails)
        XCTAssertEqual(try XCTUnwrap(restored.check.verdict).marginCm, -0.02, accuracy: 0.00001)
      }
    }
  }

  func testOnlyExplicitCarSelectionsCountInHomeAndItsChecklist() throws {
    let suite = "HomeVehicle-\(UUID().uuidString)"
    let defaults = try XCTUnwrap(UserDefaults(suiteName: suite))
    defer { defaults.removePersistentDomain(forName: suite) }
    let state = AppState(defaults: defaults)
    state.setUnit(.cm)
    let cube = Dimensions(widthCm: 70, depthCm: 70, heightCm: 70)
    for field in [MeasureField.doorWidth, .hallWidth, .hallTurn] { state.check.setCm(field, 200) }
    XCTAssertTrue(state.home.keep(name: "Cube", dims: cube))
    XCTAssertNil(state.home.car)
    XCTAssertFalse(state.home.checklist(for: state.check).contains(String(localized: "Profile estimate")))
    state.selectCar(.estate) // Explicitly choosing the initial example counts too.
    XCTAssertEqual(AppState(defaults: defaults).home.car, .estate)
    state.selectCar(.clio)
    let restored = AppState(defaults: defaults)
    restored.check.space = .boot
    for field in MeasureField.object { restored.check.setCm(field, 70) }
    XCTAssertEqual(restored.check.verdict?.marginCm, -10)
    let row = try XCTUnwrap(restored.home.rows(for: restored.check).first).1
    let blocked = try XCTUnwrap(restored.home.verdict(row).blockedAt)
    XCTAssertEqual(blocked.0, .boot)
    XCTAssertEqual(blocked.1.marginCm, -10)
    let label = "Renault Clio · " + String(localized: "Profile estimate")
    XCTAssertEqual(restored.home.bootLabel, label)
    XCTAssertTrue(restored.home.checklist(for: restored.check).contains(label + " ✗ −10 cm"))
    restored.receive(try XCTUnwrap(URL(string: SharedCheck.linkBase + "#o=70x70x70&door=80x200")))
    restored.selectCar(.golf)
    XCTAssertEqual(AppState(defaults: defaults).home.car, .clio)
  }

  func testMovingDayGivesNoAnswerForADoorNobodyMeasured() throws {
    let suite = "MovingDayTypical-\(UUID().uuidString)"
    let defaults = try XCTUnwrap(UserDefaults(suiteName: suite))
    defer { defaults.removePersistentDomain(forName: suite) }
    let state = AppState(defaults: defaults)
    state.setUnit(.cm)
    XCTAssertTrue(state.home.keep(name: "Washer", dims: Preset.washer.dimensions))
    var sent: String { state.home.checklist(for: state.check) }
    XCTAssertFalse(sent.contains("✓"), sent)
    state.check.edit(.doorWidth, text: "90")
    XCTAssertTrue(sent.contains(Space.door.label + " ✓"), sent)
    XCTAssertTrue(sent.contains(Space.hall.label + " ?"), sent)
  }

  func testMovingDayUsesTheSavedStairsForTheKeptSofa() throws {
    let suite = "MovingDayStairs-\(UUID().uuidString)"
    let defaults = try XCTUnwrap(UserDefaults(suiteName: suite))
    defer { defaults.removePersistentDomain(forName: suite) }
    let state = AppState(defaults: defaults)
    state.setUnit(.cm)
    state.check.setCm(.doorWidth, 120)
    for field in [MeasureField.hallWidth, .hallTurn] { state.check.setCm(field, 250) }
    XCTAssertTrue(state.home.keep(name: "Sofa", dims: Dimensions(widthCm: 220, depthCm: 95, heightCm: 85)))
    state.check.space = .stairs
    let unmeasured = try XCTUnwrap(state.home.rows(for: state.check).first).1
    XCTAssertNil(unmeasured.stairs)
    XCTAssertTrue(unmeasured.getsIn)

    state.check.edit(.stairsWidth, text: "60 cm")
    let restored = AppState(defaults: defaults)
    let row = try XCTUnwrap(restored.home.rows(for: restored.check).first).1
    XCTAssertFalse(row.getsIn)
    XCTAssertEqual(restored.home.verdict(row).blockedAt?.0, .stairs)
    XCTAssertTrue(restored.home.checklist(for: restored.check).contains(Space.stairs.label + " ✗ −25 cm"))
  }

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
    restored.home.updateThings { MyThings.rename($0, oldName: "Box", name: "Books") }
    restored.home.updateThings { MyThings.remove($0, name: "box (2)") }
    XCTAssertEqual(HomeStore(defaults: defaults).things.map(\.name), ["Books"])
  }
}
