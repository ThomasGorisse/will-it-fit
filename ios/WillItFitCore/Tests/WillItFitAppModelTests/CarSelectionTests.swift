import XCTest
import WillItFitCore
@testable import WillItFitAppModel

final class CarSelectionTests: XCTestCase {
  func testPickingCarFillsEveryFigureAndSwitchingPresetClearsCatalogue() throws {
    let car = try XCTUnwrap(CarCatalogue.search("golf 2015").first)
    var check = CheckViewModel()
    check.selectCar(car)
    XCTAssertEqual(check.boot, car.boot)
    XCTAssertEqual(check.boot.openingWidthCm, 101.9)
    XCTAssertEqual(check.boot.openingHeightCm, 69.9)
    XCTAssertEqual(check.boot.lengthCm, 74.5)
    XCTAssertEqual(check.boot.widthCm, 101.3)
    XCTAssertEqual(check.boot.seatsDownLengthCm, 151)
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
  }
}
