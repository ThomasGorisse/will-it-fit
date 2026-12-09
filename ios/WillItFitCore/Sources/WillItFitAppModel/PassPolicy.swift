import Foundation
import WillItFitCore

public enum PassProduct {
  public static let sevenDays = "wif_pass_7d"
  public static let lifetime = "wif_pass_lifetime"
  public static let ids = [sevenDays, lifetime]
}
public enum PassFeature: CaseIterable, Sendable {
  case door, hall, lift, boot, stairs, roomScan, doorTape, hallTape, share
}

/// Verified StoreKit evidence only; the UI must never create evidence to unlock a purchase.
public struct PurchaseEvidence: Sendable {
  public var productID: String
  public var purchasedAt: Date
  public var revoked: Bool
  public init(productID: String, purchasedAt: Date, revoked: Bool = false) {
    self.productID = productID; self.purchasedAt = purchasedAt; self.revoked = revoked
  }
}
public struct PassEntitlement: Equatable, Sendable {
  public var lifetime: Bool
  public var expiresAt: Date?
  public init(lifetime: Bool = false, expiresAt: Date? = nil) {
    self.lifetime = lifetime; self.expiresAt = expiresAt
  }
  public init(evidence: [PurchaseEvidence]) {
    lifetime = evidence.contains { $0.productID == PassProduct.lifetime && !$0.revoked }
    expiresAt = evidence.filter { $0.productID == PassProduct.sevenDays && !$0.revoked }
      .map { $0.purchasedAt.addingTimeInterval(7 * 24 * 60 * 60) }.max()
  }
  public func isActive(at now: Date) -> Bool { lifetime || (expiresAt.map { now < $0 } ?? false) }
  /// Mirrors Android PremiumPolicy.canUse/canUseTape, with its planned gates enabled for iOS.
  public func allows(_ feature: PassFeature, at now: Date) -> Bool {
    switch feature {
    case .door, .roomScan, .doorTape, .share: return true
    case .hall, .lift, .boot, .stairs, .hallTape: return isActive(at: now)
    }
  }
}
extension Space {
  public var passFeature: PassFeature {
    switch self { case .door: return .door; case .hall: return .hall; case .lift: return .lift; case .boot: return .boot; case .stairs: return .stairs }
  }
}
