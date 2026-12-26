import XCTest
import WillItFitCore
@testable import WillItFitAppModel

final class CarSelectionTests: XCTestCase {
  func testACarNobodyChoseGetsNoAnswer() {
    var check = CheckViewModel()
    check.space = .boot
    XCTAssertNil(check.verdict)
    check.car = .estate
    XCTAssertNotNil(check.verdict)
  }

  func testPickingCarFillsEveryFigureAndSwitchingPresetClearsCatalogue() throws {
    let car = try XCTUnwrap(CarCatalogue.search("golf 2015").first)
    var check = CheckViewModel()
    check.car = .city
    XCTAssertEqual(check.selectedCarPreset, .city)
    check.selectCar(car)
    XCTAssertNil(check.selectedCarPreset)
    XCTAssertEqual(check.boot, car.boot)
    XCTAssertEqual(check.boot?.openingWidthCm, 101.9)
    XCTAssertEqual(check.boot?.openingHeightCm, 54.4)
    XCTAssertEqual(check.boot?.lengthCm, 74.5)
    XCTAssertEqual(check.boot?.widthCm, 101.3)
    XCTAssertEqual(check.boot?.seatsDownLengthCm, 151)
    XCTAssertTrue(car.estimated.contains(.height))
    XCTAssertEqual(check.catalogueCar?.estimated, car.estimated)
    let shared = SharedCheck(dims: Dimensions(widthCm: 40, depthCm: 50, heightCm: 60),
      space: .boot, boot: car.boot, catalogueCarID: car.id)
    check.car = .city
    check.importCheck(try XCTUnwrap(SharedCheck.parse(shared.query())))
    XCTAssertEqual(check.catalogueCarID, car.id)
    XCTAssertNil(check.importedBoot)
    XCTAssertEqual(check.boot, car.boot)
    check.car = .golf
    XCTAssertNil(check.catalogueCarID)
    XCTAssertEqual(check.boot, BootPreset.golf.boot)
    XCTAssertEqual(check.selectedCarPreset, .golf)
  }

  func testImportedMeasurementsReplaceTheCatalogueCarWithoutSelectingAPreset() throws {
    var check = CheckViewModel()
    check.selectCar(try XCTUnwrap(CarCatalogue.search("golf 2015").first))
    let boot = Boot(openingWidthCm: 103, openingHeightCm: 78, lengthCm: 95, widthCm: 100, heightCm: 65)
    check.importCheck(SharedCheck(dims: Preset.sofa3.dimensions, space: .boot, boot: boot))
    XCTAssertEqual(check.boot, boot)
    XCTAssertNil(check.selectedCarPreset)
    XCTAssertNil(check.catalogueCar)
  }
}
