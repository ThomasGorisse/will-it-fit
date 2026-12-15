import Foundation
import XCTest
@testable import WillItFitCore

final class CarSearchTests: XCTestCase {
  func testSharedCatalogueIsBundledWithUniqueIDsAndValidBoots() {
    XCTAssertGreaterThanOrEqual(CarCatalogue.cars.count, 400, "catalogue shrank")
    XCTAssertEqual(Set(CarCatalogue.cars.map(\.id)).count, CarCatalogue.cars.count)
    XCTAssertTrue(CarCatalogue.cars.allSatisfy { $0.boot.isValid && !$0.sources.isEmpty })
  }
  func testAliasesAccentsCaseAndModelPunctuation() {
    XCTAssertEqual(CarCatalogue.search("crv").map(\.id), CarCatalogue.search("CR-V").map(\.id))
    XCTAssertTrue(CarCatalogue.search("crv").allSatisfy { $0.model.contains("CR-V") })
    XCTAssertFalse(CarCatalogue.search("crv").isEmpty)
    XCTAssertEqual(CarCatalogue.search("vw golf").map(\.id), CarCatalogue.search("Volkswagen Golf").map(\.id))
    XCTAssertEqual(CarCatalogue.search("ŠKODA").map(\.id), CarCatalogue.search("skoda").map(\.id))
    XCTAssertFalse(CarCatalogue.search("citroen").isEmpty)
    XCTAssertEqual(CarCatalogue.search("golf 2015").first?.id, "volkswagen-golf-2012")
    XCTAssertEqual(CarCatalogue.search("golf estate 2015").first?.id, "volkswagen-golf-estate-2013")
    XCTAssertFalse(CarCatalogue.search("peugeot 2008").isEmpty)
    XCTAssertFalse(CarCatalogue.search("peugeot 3008").isEmpty)
    XCTAssertTrue(CarCatalogue.search("peugeot 2008 2021").allSatisfy { $0.model.contains("2008") })
    XCTAssertTrue(CarCatalogue.search("golf 1901").isEmpty)
    XCTAssertTrue(CarCatalogue.search("unknown car").isEmpty)
  }
  func testModelNumbersYearPrefixesAndTypos() {
    for (model, generation) in [("2008", 2019), ("3008", 2024), ("5008", 2024)] {
      for query in [model, "peugeot \(model)"] {
        XCTAssertEqual(CarCatalogue.search(query).first?.model, model)
        XCTAssertEqual(CarCatalogue.search(query + " 2025").first?.id, "peugeot-\(model)-\(generation)")
      }
    }
    let query = "golf 2015"
    for end in 1...query.count {
      XCTAssertTrue(CarCatalogue.search(String(query.prefix(end))).contains { $0.id == "volkswagen-golf-2012" })
    }
    XCTAssertEqual(CarCatalogue.search("glof").first?.model, "Golf")
    XCTAssertEqual(CarCatalogue.search("glof 2015").first?.id, "volkswagen-golf-2012")
  }

  func testFourDigitModelsOutrankYearMatchesAndTiesUseTheTitle() {
    // While typing a year after 2008, a Mazda 2 from 2008 also matches both tokens.
    XCTAssertEqual(CarCatalogue.search("2008 2").first?.id, "peugeot-2008-2013")
    XCTAssertEqual(CarCatalogue.search("audi a3 2015").first?.id, "audi-a3-sedan-2013")
  }

  func testSearchStaysFastWhileTypingOverTheWholeCatalogue() {
    // One search per keystroke, as Find your car does. Android froze up to 1.35 s per key with
    // 1,121 cars when every keystroke re-normalised every car; iOS had the same shape.
    let typed = ["subaru outback 2012", "golf estate 2015", "peugeot 308 sw", "vw caddy maxi"]
    _ = CarCatalogue.search("warm up")
    let start = Date()
    var slowest = 0.0
    for text in typed {
      for end in 1...text.count {
        let keyStart = Date()
        _ = CarCatalogue.search(String(text.prefix(end)))
        slowest = max(slowest, Date().timeIntervalSince(keyStart))
      }
    }
    let total = Date().timeIntervalSince(start)
    print("CarSearch typing: \(typed.map(\.count).reduce(0, +)) searches, total \(Int(total * 1000)) ms, slowest key \(Int(slowest * 1000)) ms")
    XCTAssertLessThan(total, 1.5)
    XCTAssertLessThan(slowest, 0.1)
  }
  func testMissingAndEstimatedFiguresKeepTheirStatus() throws {
    let car = try JSONDecoder().decode(CatalogueCar.self, from: Data("""
      {"id":"test","make":"Test","model":"Car","years":"2010–2020","dims":{
        "openingWidth":{"cm":123,"estimated":false,"source":"Measured","url":"https://example.com"},
        "floorWidth":{"cm":111,"estimated":true,"source":"Estimate","url":"https://example.com"}}}
      """.utf8))
    XCTAssertEqual(car.boot.openingWidthCm, 123)
    XCTAssertEqual(car.boot.widthCm, 111)
    XCTAssertEqual(car.boot.heightCm, BootPreset.compact.boot.heightCm)
    XCTAssertEqual(car.boot.lengthCm, BootPreset.compact.boot.lengthCm)
    XCTAssertEqual(car.boot.seatsDownLengthCm, BootPreset.compact.boot.seatsDownLengthCm)
    XCTAssertEqual(car.estimated, Set(BootMeasure.allCases).subtracting([.openingWidth]))
    XCTAssertEqual(car.sources.count, 1)
  }
  func testEmptySearchAndMissingFiguresAreSafe() throws {
    for query in ["", "   \n", "---"] {
      XCTAssertEqual(CarCatalogue.search(query), CarCatalogue.cars)
    }
    XCTAssertTrue(CarCatalogue.search("no matching vehicle anywhere").isEmpty)
    let car = try JSONDecoder().decode(CatalogueCar.self, from: Data("""
      {"id":"empty","make":"Test","model":"Car","years":"","dims":{}}
      """.utf8))
    XCTAssertEqual(car.boot, BootPreset.compact.boot)
    XCTAssertTrue(car.boot.isValid)
    XCTAssertEqual(car.estimated, Set(BootMeasure.allCases))
    XCTAssertTrue(car.sources.isEmpty)
  }
  func testCatalogueAndLegacyShareIDsRoundTrip() throws {
    let object = Dimensions(widthCm: 40, depthCm: 50, heightCm: 60)
    for car in CarCatalogue.cars {
      let shared = SharedCheck(dims: object, space: .boot, boot: car.boot, catalogueCarID: car.id)
      XCTAssertTrue(shared.query().contains("bootId=" + car.id))
      XCTAssertEqual(SharedCheck.parse(shared.query())?.catalogueCarID, car.id)
      XCTAssertEqual(SharedCheck.parse(shared.query())?.boot, car.boot)
    }
    XCTAssertEqual(BootPreset.allCases.map(\.linkID), [
      "city", "compact", "generic_estate", "suv", "van", "estate", "peugeot_2008", "peugeot_3008",
      "clio", "captur", "kangoo", "golf", "tiguan", "model_y", "model_3", "duster", "yaris", "rav4",
      "berlingo", "x1", "octavia", "crv", "tucson", "f150", "van_6m3",
    ])
    for preset in BootPreset.allCases {
      XCTAssertEqual(BootPreset(rawValue: preset.rawValue), preset)
      let shared = SharedCheck(dims: object, space: .boot, boot: preset.boot, bootPreset: preset)
      XCTAssertTrue(shared.query().contains("bootId=" + preset.linkID))
      XCTAssertEqual(SharedCheck.parse(shared.query())?.bootPreset, preset)
    }
    let car = try XCTUnwrap(CarCatalogue.search("golf 2015").first)
    let wrong = SharedCheck(dims: object, space: .boot, boot: BootPreset.city.boot, catalogueCarID: car.id)
    XCTAssertFalse(wrong.query().contains("bootId="))
  }
}
