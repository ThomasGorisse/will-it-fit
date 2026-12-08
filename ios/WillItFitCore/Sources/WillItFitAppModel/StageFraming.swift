import Foundation
import simd

public struct StageCameraPose: Equatable {
  public var eye: SIMD3<Float>
  public var target: SIMD3<Float>
  public init(eye: SIMD3<Float>, target: SIMD3<Float>) { self.eye = eye; self.target = target }

  public func interpolated(to other: Self, progress: Float) -> Self {
    let t = min(1, max(0, progress))
    if t == 0 { return self }
    if t == 1 { return other }
    let ease = t * t * (3 - 2 * t)
    let a = eye - target, b = other.eye - other.target
    let ra = max(0.001, simd_length(a)), rb = max(0.001, simd_length(b))
    let ya = atan2(a.x, a.z), yb = atan2(b.x, b.z)
    let yaw = ya + atan2(sin(yb - ya), cos(yb - ya)) * ease
    let pa = asin(min(1, max(-1, a.y / ra)))
    let pitch = pa + (asin(min(1, max(-1, b.y / rb))) - pa) * ease
    let radius = ra + (rb - ra) * ease
    let centre = target + (other.target - target) * ease
    let offset = SIMD3<Float>(sin(yaw) * cos(pitch), sin(pitch), cos(yaw) * cos(pitch)) * radius
    return .init(eye: centre + offset, target: centre)
  }
}

/// The hit is the first surface along the viewing ray; the camera stays on its near side.
public func doubleTapFraming(camera: StageCameraPose, home: StageCameraPose,
                             hit: SIMD3<Float>?, radius: Float, closeUp: Bool, centre: SIMD3<Float>? = nil) -> StageCameraPose {
  let homeDistance = simd_distance(home.eye, home.target)
  if closeUp || abs(simd_distance(camera.eye, camera.target) - homeDistance) > homeDistance * 0.1 { return home }
  let target = hit ?? centre ?? home.target
  let away = camera.eye - target
  let distance = simd_length(away)
  guard distance > 0.001 else { return home }
  let floor = radius * (hit == nil ? 1.01 : 0.3)
  let close = min(distance, max(distance * 0.5, floor))
  return .init(eye: target + away * (close / distance), target: target)
}

/// Fits every corner at the user's current angle, without changing that angle.
public func reframeStage(camera: StageCameraPose, centre: SIMD3<Float>, half: SIMD3<Float>,
                         aspect: Float, verticalFov: Float) -> StageCameraPose {
  let back = simd_normalize(camera.eye - camera.target)
  let right = simd_normalize(simd_cross(SIMD3<Float>(0, 1, 0), back))
  let up = simd_cross(back, right)
  let vertical = tan(verticalFov * .pi / 360)
  let horizontal = vertical * max(aspect, 0.001)
  var distance: Float = 0.5
  for sx in [-1, 1] as [Float] { for sy in [-1, 1] as [Float] { for sz in [-1, 1] as [Float] {
    let p = SIMD3<Float>(sx, sy, sz) * half
    distance = max(distance, abs(simd_dot(p, right)) / (horizontal * 0.88) + simd_dot(p, back),
                   abs(simd_dot(p, up)) / (vertical * 0.78) + simd_dot(p, back))
  } } }
  return .init(eye: centre + back * distance, target: centre)
}
