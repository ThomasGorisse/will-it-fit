import Foundation
import Observation
import StoreKit
import WillItFitAppModel

@MainActor @Observable final class PassStore {
  private(set) var products: [Product] = []
  private(set) var entitlement = PassEntitlement()
  private(set) var busy = false
  var message: String?
  @ObservationIgnored private var updates: Task<Void, Never>?

  init(observeTransactions: Bool = true) {
    guard observeTransactions else { return }
    updates = Task { [weak self] in
      for await update in Transaction.updates {
        guard let self, !Task.isCancelled else { return }
        if case .verified(let transaction) = update, PassProduct.ids.contains(transaction.productID) {
          await self.refresh()
          await transaction.finish()
        }
      }
    }
  }
  deinit { updates?.cancel() }

  func load() async {
    await refresh()
    do {
      products = try await Product.products(for: PassProduct.ids).sorted { $0.price < $1.price }
      if products.isEmpty { message = "Passes are unavailable. Try again later. Door checks remain free." }
    } catch { message = "Couldn’t load passes. \(error.localizedDescription)" }
  }
  func refresh() async {
    var evidence: [PurchaseEvidence] = []
    // Non-renewing subscriptions need purchase-history evaluation, with our own seven-day expiry.
    for await result in Transaction.all {
      guard case .verified(let t) = result, PassProduct.ids.contains(t.productID), !t.isUpgraded else { continue }
      evidence.append(PurchaseEvidence(productID: t.productID, purchasedAt: t.purchaseDate,
                                       revoked: t.revocationDate != nil))
    }
    entitlement = PassEntitlement(evidence: evidence)
  }
  func purchase(_ product: Product) async {
    guard !busy else { return }
    busy = true; message = nil
    defer { busy = false }
    do {
      switch try await product.purchase() {
      case .success(let result):
        guard case .verified(let transaction) = result else {
          message = "The purchase could not be verified. Please restore purchases."; return
        }
        await refresh()
        await transaction.finish()
        message = "Your pass is ready."
      case .pending: message = "Purchase awaiting approval. Access will update when approved."
      case .userCancelled: break
      @unknown default: message = "Purchase not completed. Please try again."
      }
    } catch { message = "Purchase failed. \(error.localizedDescription)" }
  }
  func restore() async {
    guard !busy else { return }
    busy = true; message = nil
    defer { busy = false }
    do {
      try await AppStore.sync()
      await refresh()
      message = entitlement.isActive(at: .now) ? "Your pass has been restored." : "No active pass found."
    } catch { message = "Restore failed. \(error.localizedDescription)" }
  }
}
