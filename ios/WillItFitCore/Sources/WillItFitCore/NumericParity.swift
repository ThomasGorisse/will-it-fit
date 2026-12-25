import Foundation

/// Kotlin floating-point comparison uses Java's total order: -0 < +0 < ... < NaN.
/// Unlike Swift's `<`, it remains a consistent ordering for unguarded door/hall inputs.
func kotlinCompare<T: FloatingPoint>(_ a: T, _ b: T) -> Int {
  if a < b { return -1 }
  if a > b { return 1 }
  if a.isNaN { return b.isNaN ? 0 : 1 }
  if b.isNaN { return -1 }
  if a == 0 && b == 0 && a.sign != b.sign { return a.sign == .minus ? -1 : 1 }
  return 0
}

/// Kotlin minOf propagates NaN and keeps negative zero.
func kotlinMin(_ a: Float, _ b: Float) -> Float {
  if a.isNaN || b.isNaN { return .nan }
  return kotlinCompare(a, b) <= 0 ? a : b
}
