public enum Preset: String, Codable, CaseIterable, Sendable {
  case sofa2 = "sofa2"
  case sofa3 = "sofa3"
  case bed140 = "bed140"
  case bed160 = "bed160"
  case wardrobe = "wardrobe"
  case fridge = "fridge"
  case washer = "washer"
  case tv55 = "tv55"
  case tv65 = "tv65"
  case bike = "bike"
  case stroller = "stroller"
  public var id: String { rawValue }
  public static let `default` = Preset.sofa3
  public static func byId(_ id: String?) -> Preset? { id.flatMap(Self.init(rawValue:)) }
  public var shape: Shape {
    switch self {
    case .sofa2: return .sofa
    case .sofa3: return .sofa
    case .bed140: return .bed
    case .bed160: return .bed
    case .wardrobe: return .wardrobe
    case .fridge: return .fridge
    case .washer: return .washer
    case .tv55: return .tv
    case .tv65: return .tv
    case .bike: return .bike
    case .stroller: return .stroller
    }
  }
  public var dimensions: Dimensions {
    switch self {
    case .sofa2:
      return Dimensions(widthCm: 170, depthCm: 90, heightCm: 85, source: .preset, presetId: "sofa2")
    case .sofa3:
      return Dimensions(widthCm: 220, depthCm: 95, heightCm: 85, source: .preset, presetId: "sofa3")
    case .bed140:
      return Dimensions(
        widthCm: 150, depthCm: 205, heightCm: 95, source: .preset, presetId: "bed140")
    case .bed160:
      return Dimensions(
        widthCm: 170, depthCm: 215, heightCm: 95, source: .preset, presetId: "bed160")
    case .wardrobe:
      return Dimensions(
        widthCm: 100, depthCm: 60, heightCm: 201, source: .preset, presetId: "wardrobe")
    case .fridge:
      return Dimensions(
        widthCm: 60, depthCm: 66, heightCm: 186, source: .preset, presetId: "fridge")
    case .washer:
      return Dimensions(widthCm: 60, depthCm: 60, heightCm: 85, source: .preset, presetId: "washer")
    case .tv55:
      return Dimensions(widthCm: 123, depthCm: 25, heightCm: 77, source: .preset, presetId: "tv55")
    case .tv65:
      return Dimensions(widthCm: 145, depthCm: 29, heightCm: 90, source: .preset, presetId: "tv65")
    case .bike:
      return Dimensions(widthCm: 178, depthCm: 60, heightCm: 105, source: .preset, presetId: "bike")
    case .stroller:
      return Dimensions(
        widthCm: 60, depthCm: 90, heightCm: 105, source: .preset, presetId: "stroller")
    }
  }
}
