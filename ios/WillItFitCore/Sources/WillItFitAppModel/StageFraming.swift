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

/// A part of the scene that has to be seen whole.
public struct StageBox: Equatable {
  public var center: SIMD3<Float>
  public var half: SIMD3<Float>
  public init(center: SIMD3<Float>, half: SIMD3<Float>) { self.center = center; self.half = half }
}

/// The nearest camera at the current angle that still shows every one of `boxes` whole, in 88 % of
/// the width and 78 % of the height. Unlike a fit around the centre of one box, it leaves no empty
/// side: seen from an angle, the far end of a box takes less room than its near end.
/// The target is at the depth of the boxes' middle, so an orbit turns around what is on screen.
public func reframeStage(camera: StageCameraPose, boxes: [StageBox], aspect: Float, verticalFov: Float) -> StageCameraPose {
  let ahead = simd_normalize(camera.target - camera.eye)
  let right = simd_normalize(simd_cross(ahead, SIMD3<Float>(0, 1, 0)))
  let up = simd_cross(right, ahead)
  let vertical = tan(verticalFov * .pi / 360)
  let ty = vertical * 0.78, tx = vertical * max(aspect, 0.001) * 0.88
  // On each axis the camera must stay between two lines that meet at the nearest depth allowed.
  var lowX = -Float.infinity, highX = Float.infinity, lowY = -Float.infinity, highY = Float.infinity
  var near = Float.infinity, far = -Float.infinity
  for box in boxes { for sx in [-1, 1] as [Float] { for sy in [-1, 1] as [Float] { for sz in [-1, 1] as [Float] {
    let p = box.center + SIMD3<Float>(sx, sy, sz) * box.half
    let x = simd_dot(p, right), y = simd_dot(p, up), z = simd_dot(p, ahead)
    lowX = max(lowX, x - tx * z); highX = min(highX, x + tx * z)
    lowY = max(lowY, y - ty * z); highY = min(highY, y + ty * z)
    near = min(near, z); far = max(far, z)
  } } } }
  let depth = min((highX - lowX) / (2 * tx), (highY - lowY) / (2 * ty), near - 0.05)
  guard depth.isFinite else { return camera }
  let eye = right * ((lowX + highX) / 2) + up * ((lowY + highY) / 2) + ahead * depth
  return .init(eye: eye, target: eye + ahead * ((near + far) / 2 - depth))
}
