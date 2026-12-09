import Foundation

extension TapeTarget {
  public static let object: [Self] = [.width, .depth, .height]
  public static let door: [Self] = [.doorWidth, .doorHeight]
  public static let boot: [Self] = [
    .bootOpeningWidth, .bootOpeningHeight, .bootLength, .bootWidth, .bootHeight,
  ]
  public static let hall: [Self] = [.hallWidth, .hallTurnWidth, .hallCeiling]
  public static let lift: [Self] = [
    .doorWidth, .doorHeight, .cabinWidth, .cabinDepth, .cabinHeight,
  ]
}
extension TapeSet {
  public var targets: [TapeTarget] {
    switch self {
    case .object: return TapeTarget.object
    case .door: return TapeTarget.door
    case .boot: return TapeTarget.boot
    case .hall: return TapeTarget.hall
    case .lift: return TapeTarget.lift
    }
  }
}
extension Dimensions {
  public func withTape(_ target: TapeTarget, _ cm: Float) -> Self {
    var value = self
    switch target {
    case .width:
      value.widthCm = cm
      value.source = .typed
    case .depth:
      value.depthCm = cm
      value.source = .typed
    case .height:
      value.heightCm = cm
      value.source = .typed
    default: break
    }
    return value
  }
}
extension Door {
  public func withTape(_ target: TapeTarget, _ cm: Float) -> Self {
    guard usableTapeCm(cm) != nil else { return self }
    var value = self
    switch target {
    case .doorWidth: value.widthCm = cm
    case .doorHeight: value.heightCm = cm
    default: break
    }
    return value
  }
}
extension Boot {
  public func withTape(_ target: TapeTarget, _ cm: Float) -> Self {
    guard usableTapeCm(cm) != nil else { return self }
    var value = self
    switch target {
    case .bootOpeningWidth: value.openingWidthCm = cm
    case .bootOpeningHeight: value.openingHeightCm = cm
    case .bootLength: value.lengthCm = cm
    case .bootWidth: value.widthCm = cm
    case .bootHeight: value.heightCm = cm
    default: break
    }
    return value
  }
}
extension Hall {
  public func withTape(_ target: TapeTarget, _ cm: Float) -> Self {
    guard usableTapeCm(cm) != nil else { return self }
    var value = self
    switch target {
    case .hallWidth: value.widthCm = cm
    case .hallTurnWidth: value.turnWidthCm = cm
    case .hallCeiling: value.ceilingCm = cm
    default: break
    }
    return value
  }
}
extension Lift {
  public func withTape(_ target: TapeTarget, _ cm: Float) -> Self {
    guard usableTapeCm(cm) != nil else { return self }
    var value = self
    switch target {
    case .doorWidth: value.doorWidthCm = cm
    case .doorHeight: value.doorHeightCm = cm
    case .cabinWidth: value.cabinWidthCm = cm
    case .cabinDepth: value.cabinDepthCm = cm
    case .cabinHeight: value.cabinHeightCm = cm
    default: break
    }
    return value
  }
}

public func tapeCm(_ a: TapePoint, _ b: TapePoint) -> Float {
  let dx = b.x - a.x
  let dy = b.y - a.y
  let dz = b.z - a.z
  return sqrt(dx * dx + dy * dy + dz * dz) * 100
}

/// A detected surface in world metres. ARKit may merge plane anchors between two taps;
/// coplanarity depends on geometry, not the lifetime of an anchor's identifier.
public struct TapePlane: Equatable, Sendable {
  public let point: SIMD3<Float>
  public let normal: SIMD3<Float>
  public init(point: SIMD3<Float>, normal: SIMD3<Float>) {
    self.point = point; self.normal = normal
  }
  /// Within 2 cm of both planes and 5 degrees of parallel (either normal direction).
  /// Conservative tolerances for AR estimates; nearby parallel walls remain distinct.
  public func isCoplanar(with other: Self) -> Bool {
    func dot(_ a: SIMD3<Float>, _ b: SIMD3<Float>) -> Float { a.x * b.x + a.y * b.y + a.z * b.z }
    let length = sqrt(dot(normal, normal)), otherLength = sqrt(dot(other.normal, other.normal))
    guard length.isFinite, otherLength.isFinite, length > 0.0001, otherLength > 0.0001 else { return false }
    let n = normal / length, m = other.normal / otherLength, delta = other.point - point
    return abs(dot(n, m)) >= cos(5 * Float.pi / 180)
      && abs(dot(delta, n)) <= 0.02 && abs(dot(delta, m)) <= 0.02
  }
}
public func usableTapeCm(_ cm: Float) -> Float? {
  guard validLengths([cm]) else { return nil }
  return Float(kotlinRoundToInt(cm * 10)) / 10
}
/// Column-major projection to pixels from the top left; nil behind the camera.
public func projectToView(_ m: [Float], _ p: TapePoint, _ width: Float, _ height: Float) -> (
  Float, Float
)? {
  precondition(m.count >= 16)
  let cx = m[0] * p.x + m[4] * p.y + m[8] * p.z + m[12]
  let cy = m[1] * p.x + m[5] * p.y + m[9] * p.z + m[13]
  let cw = m[3] * p.x + m[7] * p.y + m[11] * p.z + m[15]
  if cw <= 1e-4 { return nil }
  return ((cx / cw + 1) / 2 * width, (1 - cy / cw) / 2 * height)
}
