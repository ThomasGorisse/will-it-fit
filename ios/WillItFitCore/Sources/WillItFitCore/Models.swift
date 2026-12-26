/// Value types use centimetres and IEEE-754 Float, matching the Kotlin core.
public struct Dimensions: Codable, Equatable, Sendable {
  public var widthCm: Float
  public var depthCm: Float
  public var heightCm: Float
  public var source: DimensionSource
  public var presetId: String?
  public var legsOffCm: Float
  /// `legsOffCm` is only a typical height that nobody measured: the answer stays a cautious one.
  public var legsGuessed: Bool
  // Saved things use this wire format independently of the rebuildable home snapshot.
  private enum CodingKeys: CodingKey { case widthCm, depthCm, heightCm, source, presetId, legsOffCm, legsGuessed }
  public init(from decoder: Decoder) throws {
    let fields = try decoder.container(keyedBy: CodingKeys.self)
    self.init(widthCm: try fields.decode(Float.self, forKey: .widthCm),
      depthCm: try fields.decode(Float.self, forKey: .depthCm),
      heightCm: try fields.decode(Float.self, forKey: .heightCm),
      source: try fields.decode(DimensionSource.self, forKey: .source),
      presetId: try fields.decodeIfPresent(String.self, forKey: .presetId),
      legsOffCm: try fields.decodeIfPresent(Float.self, forKey: .legsOffCm) ?? 0,
      legsGuessed: try fields.decodeIfPresent(Bool.self, forKey: .legsGuessed) ?? false)
  }
  public func encode(to encoder: Encoder) throws {
    var fields = encoder.container(keyedBy: CodingKeys.self)
    try fields.encode(widthCm, forKey: .widthCm)
    try fields.encode(depthCm, forKey: .depthCm)
    try fields.encode(heightCm, forKey: .heightCm)
    try fields.encode(source, forKey: .source)
    try fields.encodeIfPresent(presetId, forKey: .presetId)
    if legsOffCm > 0 { try fields.encode(legsOffCm, forKey: .legsOffCm) }
    if legsGuessed { try fields.encode(true, forKey: .legsGuessed) }
  }
  public init(
    widthCm: Float, depthCm: Float, heightCm: Float, source: DimensionSource = .typed,
    presetId: String? = nil, legsOffCm: Float = 0, legsGuessed: Bool = false
  ) {
    self.widthCm = widthCm
    self.depthCm = depthCm
    self.heightCm = heightCm
    self.source = source
    self.presetId = presetId
    self.legsOffCm = legsOffCm
    self.legsGuessed = legsGuessed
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

/// Clear width and vertical headroom from a step nose, with the rise and going of one step.
/// A turn denotes a quarter landing between two equal-width flights.
public struct Stairs: Codable, Equatable, Sendable {
  public var widthCm: Float
  public var headroomCm: Float
  public var riseCm: Float
  public var goingCm: Float
  public var turn: Bool
  public init(widthCm: Float, headroomCm: Float, riseCm: Float, goingCm: Float, turn: Bool) {
    self.widthCm = widthCm
    self.headroomCm = headroomCm
    self.riseCm = riseCm
    self.goingCm = goingCm
    self.turn = turn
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

public struct DoorVerdict: CarryVerdict, Codable, Equatable, Sendable {
  public var fits: Bool
  public var carry: Carry
  public var marginCm: Float
  public init(fits: Bool, carry: Carry, marginCm: Float) {
    self.fits = fits
    self.carry = carry
    self.marginCm = marginCm
  }
}

public struct HallVerdict: CarryVerdict, Codable, Equatable, Sendable {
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

public struct StairsVerdict: CarryVerdict, Codable, Equatable, Sendable {
  public var fits: Bool
  public var carry: Carry
  public var marginCm: Float
  public var limit: StairsLimit
  public var pitchDeg: Float
  public var turnAngleDeg: Float
  public init(
    fits: Bool, carry: Carry, marginCm: Float, limit: StairsLimit, pitchDeg: Float, turnAngleDeg: Float
  ) {
    self.fits = fits
    self.carry = carry
    self.marginCm = marginCm
    self.limit = limit
    self.pitchDeg = pitchDeg
    self.turnAngleDeg = turnAngleDeg
  }
}

public struct LiftVerdict: CarryVerdict, Codable, Equatable, Sendable {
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

public struct BootVerdict: CarryVerdict, Codable, Equatable, Sendable {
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

public enum LiftField: String, Codable, CaseIterable, Sendable {
  case liftDoorWidth, liftDoorHeight, liftWidth, liftDepth, liftHeight

  var dimension: WritableKeyPath<Lift, Float> {
    switch self {
    case .liftDoorWidth: return \.doorWidthCm
    case .liftDoorHeight: return \.doorHeightCm
    case .liftWidth: return \.cabinWidthCm
    case .liftDepth: return \.cabinDepthCm
    case .liftHeight: return \.cabinHeightCm
    }
  }
}

public enum HallField: String, Codable, CaseIterable, Sendable {
  case hallWidth, hallTurn, hallHeight

  var dimension: WritableKeyPath<Hall, Float> {
    switch self {
    case .hallWidth: return \.widthCm
    case .hallTurn: return \.turnWidthCm
    case .hallHeight: return \.ceilingCm
    }
  }
}

public struct Pass: Codable, Equatable, Sendable {
  public var fits: Bool
  public var isTight: Bool
  public var marginCm: Float
  public var liftLimit: LiftLimit?
  public var missing: LiftField?
  public var missingHall: HallField?
  public var rearSeatsDown: Bool
  public init(fits: Bool, isTight: Bool, marginCm: Float, liftLimit: LiftLimit? = nil, rearSeatsDown: Bool = false,
    missing: LiftField? = nil, missingHall: HallField? = nil) {
    self.missing = missing
    self.missingHall = missingHall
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
  public var stairs: Stairs?
  public var missingLift: [LiftField]?
  public var missingHall: [HallField]?
  public init(door: Door, hall: Hall, boot: Boot, lift: Lift? = nil, stairs: Stairs? = nil,
    missingLift: [LiftField]? = nil, missingHall: [HallField]? = nil) {
    self.door = door
    self.hall = hall
    self.boot = boot
    self.lift = lift
    self.stairs = stairs
    self.missingLift = missingLift
    self.missingHall = missingHall
  }
}

public struct MovingDayRow: Codable, Equatable, Sendable {
  public var door: Pass
  public var hall: Pass
  public var boot: Pass
  public var lift: Pass?
  public var stairs: Pass?
  public init(door: Pass, hall: Pass, boot: Pass, lift: Pass? = nil, stairs: Pass? = nil) {
    self.door = door
    self.hall = hall
    self.boot = boot
    self.lift = lift
    self.stairs = stairs
  }
}

public struct SharedCheck: Codable, Equatable, Sendable {
  public var dims: Dimensions
  public var space: Space?
  public var door: Door?
  public var boot: Boot?
  public var hall: Hall?
  public var lift: Lift?
  public var stairs: Stairs?
  public var unit: LengthUnit
  public var bootPreset: BootPreset?
  public var catalogueCarID: String?
  public init(
    dims: Dimensions, space: Space? = nil, door: Door? = nil, boot: Boot? = nil, hall: Hall? = nil,
    lift: Lift? = nil, stairs: Stairs? = nil, unit: LengthUnit = .cm, bootPreset: BootPreset? = nil, catalogueCarID: String? = nil
  ) {
    self.dims = dims
    self.space = space
    self.door = door
    self.boot = boot
    self.hall = hall
    self.lift = lift
    self.stairs = stairs
    self.unit = unit
    self.bootPreset = bootPreset
    self.catalogueCarID = catalogueCarID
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
