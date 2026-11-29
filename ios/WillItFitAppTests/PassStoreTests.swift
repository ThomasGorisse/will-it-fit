import XCTest
import StoreKit
import StoreKitTest
@testable import WillItFit
import WillItFitAppModel

@MainActor final class PassStoreTests: XCTestCase {
  /// One session for every test, as in ARMV: a session that goes away resets the test store, and a fresh one does not
  /// answer its first product query at once on the simulator.
  private static var shared: SKTestSession?
  private static var served: Bool?

  private func session() async throws -> SKTestSession {
    if Self.shared == nil {
      let url = try XCTUnwrap(Bundle(for: Self.self).url(forResource: "MoveAndBuy", withExtension: "storekit"))
      Self.shared = try SKTestSession(contentsOf: url)
    }
    let session = try XCTUnwrap(Self.shared)
    session.resetToDefaultState()
    session.clearTransactions()
    session.disableDialogs = true
    if Self.served == nil {
      var ok = false
      for _ in 0..<20 where !ok {
        ok = !((try? await Product.products(for: PassProduct.ids)) ?? []).isEmpty
        if !ok { try await Task.sleep(for: .milliseconds(500)) }
      }
      Self.served = ok
    }
    _ = try XCTUnwrap(Self.served == true ? true : nil, "StoreKit's test store did not serve MoveAndBuy.storekit within 10 s")
    return session
  }
  /// StoreKitTest publishes a purchase or a refund a moment after it returns: refresh until `condition`, five seconds at most.
  private func refresh(_ store: PassStore, until condition: (PassEntitlement) -> Bool) async {
    for _ in 0..<50 {
      await store.refresh()
      if condition(store.entitlement) { return }
      try? await Task.sleep(for: .milliseconds(100))
    }
  }
  func testConfiguredProductTypesAndPrices() async throws {
    let session = try await session()
    defer { session.clearTransactions() }
    let products = try await Product.products(for: PassProduct.ids)
    XCTAssertEqual(products.count, 2)
    let week = try XCTUnwrap(products.first { $0.id == PassProduct.sevenDays })
    let lifetime = try XCTUnwrap(products.first { $0.id == PassProduct.lifetime })
    XCTAssertEqual(week.type, .nonRenewable)
    XCTAssertEqual(lifetime.type, .nonConsumable)
    // `Product.price` comes back truncated (3, 9) from StoreKitTest on the iOS 26 simulator; the shown price is exact.
    XCTAssertTrue(week.displayPrice.contains("3.99") || week.displayPrice.contains("3,99"), week.displayPrice)
    XCTAssertTrue(lifetime.displayPrice.contains("9.99") || lifetime.displayPrice.contains("9,99"), lifetime.displayPrice)
  }
  func testLifetimeHistorySurvivesStoreRecreationAndRefund() async throws {
    let session = try await session()
    defer { session.clearTransactions() }
    let transaction = try await session.buyProduct(identifier: PassProduct.lifetime)
    let store = PassStore()
    await refresh(store) { $0.lifetime }
    XCTAssertTrue(store.entitlement.lifetime)
    let reopenedStore = PassStore()
    await reopenedStore.refresh()
    XCTAssertTrue(reopenedStore.entitlement.isActive(at: .now))
    try session.refundTransaction(identifier: UInt(transaction.id))
    await refresh(reopenedStore) { !$0.isActive(at: .now) }
    XCTAssertFalse(reopenedStore.entitlement.isActive(at: .now))
  }
  func testSevenDayPurchaseUsesPurchaseDateForExpiry() async throws {
    let session = try await session()
    defer { session.clearTransactions() }
    _ = try await session.buyProduct(identifier: PassProduct.sevenDays)
    let store = PassStore()
    await refresh(store) { $0.expiresAt != nil }
    XCTAssertFalse(store.entitlement.lifetime)
    let expiry = try XCTUnwrap(store.entitlement.expiresAt)
    XCTAssertEqual(expiry.timeIntervalSinceNow, 604800, accuracy: 30)
    XCTAssertTrue(store.entitlement.isActive(at: .now))
    XCTAssertFalse(store.entitlement.isActive(at: expiry))
  }
}
