import Foundation
import XCTest

@testable import WillItFitCore

final class BootCatalogueTest: XCTestCase {

  // Kotlin: requestedVehiclesAndFiveGenericShapesRemainAvailable
  func testRequestedVehiclesAndFiveGenericShapesRemainAvailable() {
    let generic = Set(BootPreset.allCases.filter(\.generic))
    eq(Set([BootPreset.city, .compact, .genericEstate, .suv, .van]), generic)
    eq(20, BootPreset.allCases.filter { !$0.generic }.count)
    for p in generic { eq(Set(BootMeasure.allCases), p.estimated) }
  }

  // Kotlin: namedProfilesAlwaysExposeAReferenceAndIdentifyUnpublishedDimensions
  func testNamedProfilesAlwaysExposeAReferenceAndIdentifyUnpublishedDimensions() {
    for p in BootPreset.allCases.filter({ !$0.generic }) {
      XCTAssertTrue(p.sourceUrl!.hasPrefix("https://"))
      XCTAssertFalse(p.estimated.isEmpty)
      if p.sourceUrl!.contains("ridc.org.uk") { eq(Set([BootMeasure.height]), p.estimated) }
    }
  }

  // Kotlin: original308RidcMeasurementsAndEstimatedHeightArePreservedExactly
  func testOriginal308RidcMeasurementsAndEstimatedHeightArePreservedExactly() {
    eq(B(107.4, 72.9, 105.5, 104.3, 68, 183.6), BootPreset.estate.boot)
    eq(Set([BootMeasure.height]), BootPreset.estate.estimated)
  }

  // Kotlin: pickupUsesTheSpecifiedShortBedBelowRailsWithNoFoldedSeatExtension
  func testPickupUsesTheSpecifiedShortBedBelowRailsWithNoFoldedSeatExtension() {
    let bed = BootPreset.f150.boot
    eq(67.1 * LengthUnit.cmPerInch, bed.lengthCm, 0.0001)
    eq(50.6 * LengthUnit.cmPerInch, bed.widthCm, 0.0001)
    eq(21.4 * LengthUnit.cmPerInch, bed.heightCm, 0.0001)
    XCTAssertNil(bed.seatsDownLengthCm)
    eq(Set([BootMeasure.openingWidth, .openingHeight]), BootPreset.f150.estimated)
    XCTAssertNil(BootPreset.van6m3.boot.seatsDownLengthCm)
  }

}
