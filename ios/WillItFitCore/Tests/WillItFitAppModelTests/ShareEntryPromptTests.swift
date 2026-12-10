import XCTest
import WillItFitCore
@testable import WillItFitAppModel

final class ShareEntryPromptTests: XCTestCase {
  func testNoSizesAsksForManualEntry() {
    let prompt = ShareEntryPrompt(name: "Box", sizes: nil, dimensions: nil)
    XCTAssertEqual(prompt.headingTitle, "Box")
    XCTAssertEqual(prompt.content, .noSizesFound)
  }

  func testPartialSizesAskForValidSizes() {
    let sizes = TextSizes(widthCm: 80, depthCm: 70, heightCm: nil)
    let prompt = ShareEntryPrompt(name: "Box", sizes: sizes, dimensions: nil)
    XCTAssertEqual(prompt.headingTitle, "Box")
    XCTAssertEqual(prompt.content, .needsValidSizes)
  }

  func testCompletingTheLastFieldKeepsTheTitleAndShowsTheVerdict() {
    let sizes = TextSizes(widthCm: 80, depthCm: 70, heightCm: nil)
    var draft = CheckViewModel.listingDraft(unit: .cm, sizes: sizes)
    draft.edit(.objectHeight, text: "9")
    let prompt = ShareEntryPrompt(name: "Box", sizes: sizes, dimensions: draft.object)
    XCTAssertEqual(prompt.headingTitle, "Box")
    XCTAssertEqual(prompt.content, .verdict(Dimensions(widthCm: 80, depthCm: 70, heightCm: 9)))
  }

  func testUntitledSharesUseTheLocalizedFallbackForItemAndManualEntry() {
    let fallback = String(localized: "Your size")
    guard case .item(let item) = SharedListing.read(["80 x 70 x 60 cm"], unit: .cm),
      case .manualEntry(let name, let sizes) = SharedListing.read(["Width 80 cm"], unit: .cm)
    else { return XCTFail("Expected an item and a partial manual entry") }
    XCTAssertEqual(item.listingTitle, fallback)
    XCTAssertEqual(ShareEntryPrompt(name: name, sizes: sizes, dimensions: nil).headingTitle, fallback)
  }
}
