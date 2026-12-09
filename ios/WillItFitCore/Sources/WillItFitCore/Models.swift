/// Value types use centimetres and IEEE-754 Float, matching the Kotlin core.
public struct Dimensions: Codable, Equatable, Sendable {
  public var widthCm: Float
  public var depthCm: Float
  public var heightCm: Float
  public var source: DimensionSource
  public var presetId: String?
  public init(
    widthCm: Float, depthCm: Float, heightCm: Float, source: DimensionSource = .typed,
    presetId: String? = nil
  ) {
    self.widthCm = widthCm
    self.depthCm = depthCm
    self.heightCm = heightCm
    self.source = source
    self.presetId = presetId
  }
}

public struct Door: Codable, Equatable, Sendable {
  public var widthCm: Float
  public var heightCm: Float
  public init(widthCm: Float, heightCm: Float) {
    self.widthCm = widthCm
    self.heightCm = heightCm
  }
}

public struct Hall: Codable, Equatable, Sendable {
  public var widthCm: Float
  public var turnWidthCm: Float
  public var ceilingCm: Float
  public init(widthCm: Float, turnWidthCm: Float, ceilingCm: Float) {
    self.widthCm = widthCm
    self.turnWidthCm = turnWidthCm
    self.ceilingCm = ceilingCm
  }
}

public struct Lift: Codable, Equatable, Sendable {
  public var doorWidthCm: Float
  public var doorHeightCm: Float
  public var cabinWidthCm: Float
  public var cabinDepthCm: Float
  public var cabinHeightCm: Float
  public init(
    doorWidthCm: Float, doorHeightCm: Float, cabinWidthCm: Float, cabinDepthCm: Float,
    cabinHeightCm: Float
  ) {
    self.doorWidthCm = doorWidthCm
    self.doorHeightCm = doorHeightCm
    self.cabinWidthCm = cabinWidthCm
    self.cabinDepthCm = cabinDepthCm
    self.cabinHeightCm = cabinHeightCm
  }
}

public struct Boot: Codable, Equatable, Sendable {
  public var openingWidthCm: Float
  public var openingHeightCm: Float
  public var lengthCm: Float
  public var widthCm: Float
  public var heightCm: Float
  public var seatsDownLengthCm: Float?
  public init(
    openingWidthCm: Float, openingHeightCm: Float, lengthCm: Float, widthCm: Float, heightCm: Float,
    seatsDownLengthCm: Float? = nil
  ) {
    self.openingWidthCm = openingWidthCm
    self.openingHeightCm = openingHeightCm
    self.lengthCm = lengthCm
    self.widthCm = widthCm
    self.heightCm = heightCm
    self.seatsDownLengthCm = seatsDownLengthCm
  }
}

public struct DoorVerdict: Codable, Equatable, Sendable {
  public var fits: Bool
  public var carry: Carry
  public var marginCm: Float
  public init(fits: Bool, carry: Carry, marginCm: Float) {
    self.fits = fits
    self.carry = carry
    self.marginCm = marginCm
  }
}

public struct HallVerdict: Codable, Equatable, Sendable {
  public var fits: Bool
  public var carry: Carry
  public var marginCm: Float
  public var limit: HallLimit
  public var angleDeg: Float
  public init(fits: Bool, carry: Carry, marginCm: Float, limit: HallLimit, angleDeg: Float) {
    self.fits = fits
    self.carry = carry
    self.marginCm = marginCm
    self.limit = limit
    self.angleDeg = angleDeg
  }
}

public struct LiftVerdict: Codable, Equatable, Sendable {
  public var fits: Bool
  public var carry: Carry
  public var marginCm: Float
  public var limit: LiftLimit
  public var diagonal: Bool
  public var angleDeg: Float
  public init(
    fits: Bool, carry: Carry, marginCm: Float, limit: LiftLimit, diagonal: Bool, angleDeg: Float = 0
  ) {
    self.fits = fits
    self.carry = carry
    self.marginCm = marginCm
    self.limit = limit
    self.diagonal = diagonal
    self.angleDeg = angleDeg
  }
}

public struct BootVerdict: Codable, Equatable, Sendable {
  public var fits: Bool
  public var carry: Carry
  public var marginCm: Float
  public var limit: BootLimit
  public var angleDeg: Float
  public var rearSeatsDown: Bool
  public init(
    fits: Bool, carry: Carry, marginCm: Float, limit: BootLimit, angleDeg: Float = 0,
    rearSeatsDown: Bool = false
  ) {
    self.fits = fits
    self.carry = carry
    self.marginCm = marginCm
    self.limit = limit
    self.angleDeg = angleDeg
    self.rearSeatsDown = rearSeatsDown
  }
}

public struct Turn: Codable, Equatable, Sendable {
  public var longestCm: Float
  public var angleDeg: Float
  public init(longestCm: Float, angleDeg: Float) {
    self.longestCm = longestCm
    self.angleDeg = angleDeg
  }
}

public struct Pass: Codable, Equatable, Sendable {
  public var fits: Bool
  public var isTight: Bool
  public var marginCm: Float
  public var liftLimit: LiftLimit?
  public var rearSeatsDown: Bool
  public init(fits: Bool, isTight: Bool, marginCm: Float, liftLimit: LiftLimit? = nil, rearSeatsDown: Bool = false) {
    self.rearSeatsDown = rearSeatsDown
    self.liftLimit = liftLimit
    self.fits = fits
    self.isTight = isTight
    self.marginCm = marginCm
  }
}

public struct Home: Codable, Equatable, Sendable {
  public var door: Door
  public var hall: Hall
  public var boot: Boot
  public var lift: Lift?
  public init(door: Door, hall: Hall, boot: Boot, lift: Lift? = nil) {
    self.door = door
    self.hall = hall
    self.boot = boot
    self.lift = lift
  }
}

public struct MovingDayRow: Codable, Equatable, Sendable {
  public var door: Pass
  public var hall: Pass
  public var boot: Pass
  public var lift: Pass?
  public init(door: Pass, hall: Pass, boot: Pass, lift: Pass? = nil) {
    self.door = door
    self.hall = hall
    self.boot = boot
    self.lift = lift
  }
}

public struct SharedCheck: Codable, Equatable, Sendable {
  public var dims: Dimensions
  public var space: Space?
  public var door: Door?
  public var boot: Boot?
  public var hall: Hall?
  public var lift: Lift?
  /// Android's stair measurements, retained in the link while iOS has no stair calculator.
  public internal(set) var stairsPayload: String?
  public var unit: LengthUnit
  public init(
    dims: Dimensions, space: Space? = nil, door: Door? = nil, boot: Boot? = nil, hall: Hall? = nil,
    lift: Lift? = nil, unit: LengthUnit = .cm
  ) {
    self.dims = dims
    self.space = space
    self.door = door
    self.boot = boot
    self.hall = hall
    self.lift = lift
    self.unit = unit
  }
}

public struct BootShareLabels: Codable, Equatable, Sendable {
  public var fits: String
  public var misses: String
  public var diagonal: String
  public var seatsDown: String
  public var seatsDownDiagonal: String
  public var spare: String
  public var over: String
  public var signature: String
  public init(
    fits: String, misses: String, diagonal: String, seatsDown: String, seatsDownDiagonal: String,
    spare: String, over: String, signature: String
  ) {
    self.fits = fits
    self.misses = misses
    self.diagonal = diagonal
    self.seatsDown = seatsDown
    self.seatsDownDiagonal = seatsDownDiagonal
    self.spare = spare
    self.over = over
    self.signature = signature
  }
}

public struct BootShareText: Codable, Equatable, Sendable {
  public var title: String
  public var clearance: String
  public var signature: String
  public init(title: String, clearance: String, signature: String) {
    self.title = title
    self.clearance = clearance
    self.signature = signature
  }
}

public struct TextSizes: Codable, Equatable, Sendable {
  public var widthCm: Float?
  public var depthCm: Float?
  public var heightCm: Float?
  public init(widthCm: Float?, depthCm: Float?, heightCm: Float?) {
    self.widthCm = widthCm
    self.depthCm = depthCm
    self.heightCm = heightCm
  }
}

public struct TapePoint: Codable, Equatable, Sendable {
  public var x: Float
  public var y: Float
  public var z: Float
  public init(x: Float, y: Float, z: Float) {
    self.x = x
    self.y = y
    self.z = z
  }
}

/// Dependency-free counterpart of SceneView's Size: X width, Y height, Z depth in metres.
public struct Size3D: Codable, Equatable, Sendable {
  public var x: Float
  public var y: Float
  public var z: Float

  public init(x: Float, y: Float, z: Float) {
    self.x = x
    self.y = y
    self.z = z
  }
}
