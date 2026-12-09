public enum DimensionSource: String, Codable, CaseIterable, Sendable {
  case typed = "TYPED"
  case preset = "PRESET"
}

public enum Side: String, Codable, CaseIterable, Sendable {
  case width = "WIDTH"
  case depth = "DEPTH"
  case height = "HEIGHT"
}

public enum Carry: String, Codable, CaseIterable, Sendable {
  case upright = "UPRIGHT"
  case uprightSideways = "UPRIGHT_SIDEWAYS"
  case onItsSide = "ON_ITS_SIDE"
  case onItsSideSideways = "ON_ITS_SIDE_SIDEWAYS"
  case onItsBack = "ON_ITS_BACK"
  case onItsBackSideways = "ON_ITS_BACK_SIDEWAYS"
}

public enum HallLimit: String, Codable, CaseIterable, Sendable {
  case width = "WIDTH"
  case turn = "TURN"
  case ceiling = "CEILING"
}

public enum StairsLimit: String, Codable, CaseIterable, Sendable {
  case width = "WIDTH"
  case headroom = "HEADROOM"
  case turn = "TURN"
}

public enum LiftLimit: String, Codable, CaseIterable, Sendable {
  case doorWidth = "DOOR_WIDTH"
  case doorHeight = "DOOR_HEIGHT"
  case entry = "ENTRY"
  case cabinFloor = "CABIN_FLOOR"
  case cabinHeight = "CABIN_HEIGHT"
}

public enum BootLimit: String, Codable, CaseIterable, Sendable {
  case openingWidth = "OPENING_WIDTH"
  case openingHeight = "OPENING_HEIGHT"
  case length = "LENGTH"
  case width = "WIDTH"
  case height = "HEIGHT"
}

public enum BootMeasure: String, Codable, CaseIterable, Sendable {
  case openingWidth = "OPENING_WIDTH"
  case openingHeight = "OPENING_HEIGHT"
  case length = "LENGTH"
  case width = "WIDTH"
  case height = "HEIGHT"
  case seatsDownLength = "SEATS_DOWN_LENGTH"
}

public enum Shape: String, Codable, CaseIterable, Sendable {
  case sofa = "SOFA"
  case bed = "BED"
  case wardrobe = "WARDROBE"
  case fridge = "FRIDGE"
  case washer = "WASHER"
  case tv = "TV"
  case bike = "BIKE"
  case stroller = "STROLLER"
  case box = "BOX"
}

public enum Space: String, Codable, CaseIterable, Sendable {
  case door = "door"
  case boot = "boot"
  case hall = "hall"
  case lift = "lift"
  case stairs = "stairs"
}

public enum TapeTarget: String, Codable, CaseIterable, Sendable {
  case width = "WIDTH"
  case depth = "DEPTH"
  case height = "HEIGHT"
  case doorWidth = "DOOR_WIDTH"
  case doorHeight = "DOOR_HEIGHT"
  case bootOpeningWidth = "BOOT_OPENING_WIDTH"
  case bootOpeningHeight = "BOOT_OPENING_HEIGHT"
  case bootLength = "BOOT_LENGTH"
  case bootWidth = "BOOT_WIDTH"
  case bootHeight = "BOOT_HEIGHT"
  case hallWidth = "HALL_WIDTH"
  case hallTurnWidth = "HALL_TURN_WIDTH"
  case hallCeiling = "HALL_CEILING"
  case cabinWidth = "CABIN_WIDTH"
  case cabinDepth = "CABIN_DEPTH"
  case cabinHeight = "CABIN_HEIGHT"
}

public enum TapeSet: String, Codable, CaseIterable, Sendable {
  case object = "OBJECT"
  case door = "DOOR"
  case boot = "BOOT"
  case hall = "HALL"
  case lift = "LIFT"
}
