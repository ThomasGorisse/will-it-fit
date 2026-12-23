import SwiftUI
import RealityKit
import Combine
import ImageIO
import WillItFitCore
import WillItFitAppModel

extension Ink {
  static let stage = Color(uiColor: UIColor { StagePalette(dark: $0.userInterfaceStyle == .dark).background })
}

/// The 3D stage above the sheet, as on Android: the object at its real size, carried the way the
/// core says, through a doorway, into a car boot or a lift cabin. Drag orbits, pinch zooms,
/// Recenter returns to the framed view.
@MainActor final class StageHandle: ObservableObject {
  weak var view: ARView?
  var recenter: () -> Void = {}
  /// Holds the object in the doorway (or against the frame) for a picture.
  var hold: (Bool) -> Void = { _ in }
  var ready: () async -> Void = {}
  var matches: (StageContent, Bool) -> Bool = { _, _ in false }
  @Published var moved = false
  /// Scene framing can run during updateUIView; publish on the next main-queue turn.
  func setMoved(_ value: Bool) {
    DispatchQueue.main.async { [weak self] in
      guard let self, self.moved != value else { return }
      self.moved = value
    }
  }
  func snapshot(for content: StageContent, dark: Bool) async -> UIImage? {
    await ready()
    guard !Task.isCancelled, let view, matches(content, dark) else { return nil }
    let releaseHold = hold
    releaseHold(true)
    defer { releaseHold(false) }
    try? await Task.sleep(nanoseconds: 120_000_000)
    guard !Task.isCancelled, self.view === view, matches(content, dark) else { return nil }
    let image: UIImage? = await withCheckedContinuation { continuation in
      view.snapshot(saveToHDR: false) { image in
        continuation.resume(returning: image)
      }
    }
    guard !Task.isCancelled, self.view === view, matches(content, dark) else { return nil }
    return image
  }
}

struct FitStage: View {
  let content: StageContent
  @ObservedObject var handle: StageHandle
  var unit: LengthUnit = .cm
  var body: some View {
    ZStack(alignment: .bottomTrailing) {
      StageView(content: content, handle: handle, unit: unit)
        .accessibilityLabel("3D view of the object and the space. Drag to orbit, pinch to zoom.")
      if handle.moved {
        Button { handle.recenter() } label: {
          Label("Recenter", systemImage: "scope")
        }
        .buttonStyle(SecondaryAction(fullWidth: false)).padding(14).accessibilityIdentifier("recenter")
        .transition(.opacity)
      }
    }
    .animation(.easeOut(duration: 0.2), value: handle.moved)
  }
}

private struct StageView: UIViewRepresentable {
  let content: StageContent
  let handle: StageHandle
  let unit: LengthUnit
  @Environment(\.colorScheme) private var colorScheme
  func makeCoordinator() -> StageCoordinator { StageCoordinator(handle: handle) }
  func makeUIView(context: Context) -> ARView {
    let view = ARView(frame: .zero, cameraMode: .nonAR, automaticallyConfigureSession: false)
    view.renderOptions.insert(.disableMotionBlur)
    context.coordinator.attach(view, dark: colorScheme == .dark)
    return view
  }
  func updateUIView(_ view: ARView, context: Context) {
    handle.view = view
    context.coordinator.setUnit(unit)
    context.coordinator.show(content, dark: colorScheme == .dark)
  }
  static func dismantleUIView(_ view: ARView, coordinator: StageCoordinator) { coordinator.detach() }
}

// MARK: - Palette (Android RoomPalette.FitDay / FitNight)

struct StagePalette {
  let dark: Bool
  var wall: UIColor { Ink.ui(dark ? 0x4B4743 : 0xE7E1D6) }
  var floor: UIColor { Ink.ui(dark ? 0x4A4C52 : 0xCFCBC2) }
  var skirting: UIColor { Ink.ui(dark ? 0x6E7178 : 0xF4F3EF) }
  var background: UIColor { Ink.ui(dark ? 0x1C1D20 : 0xE4E0D8) }
  /// The studio sweep under the car and the lift: one matte surface from floor to backdrop.
  var sweep: UIColor { Ink.ui(dark ? 0x34363B : 0xDDD8CE) }
}

/// A PBR material: base colour, roughness and a metallic amount (0…1), as Filament's on Android.
func mat(_ color: UIColor, roughness: Float = 0.9, metallic: Bool = false, metalness: Float? = nil) -> RealityKit.Material {
  var m = PhysicallyBasedMaterial()
  m.baseColor = .init(tint: color)
  m.roughness = .init(floatLiteral: roughness)
  m.metallic = .init(floatLiteral: metalness ?? (metallic ? 0.45 : 0))
  return m
}
/// See-through: glass, the contact shadow.
func clear(_ color: UIColor, opacity: Float) -> RealityKit.Material {
  var m = UnlitMaterial(color: color)
  m.blending = .transparent(opacity: .init(floatLiteral: opacity))
  return m
}

/// The studio light (Poly Haven "Studio Small 08", CC0) as image-based lighting, iOS 18+.
@MainActor enum StudioLight {
  private static var loading: Task<EnvironmentResource?, Never>?
  static func load() async -> EnvironmentResource? {
    if let loading { return await loading.value }
    let task = Task { @MainActor () -> EnvironmentResource? in
      guard #available(iOS 18.0, *),
        let url = Bundle.main.url(forResource: "studio_small_08", withExtension: "hdr") else { return nil }
      // Image I/O also decodes the HDR off the UI thread, before RealityKit's async conversion.
      let image = await Task.detached(priority: .userInitiated) { () -> CGImage? in
        guard let source = CGImageSourceCreateWithURL(url as CFURL, nil) else { return nil }
        return CGImageSourceCreateImageAtIndex(source, 0, [kCGImageSourceShouldCacheImmediately: true] as CFDictionary)
      }.value
      guard let image else { return nil }
      return try? await EnvironmentResource(equirectangular: image, withName: "studio")
    }
    loading = task
    return await task.value
  }
}

/// Adds a box, centred on [position], to [parent].
@discardableResult
func cube(_ parent: Entity, _ size: SIMD3<Float>, _ position: SIMD3<Float>, _ material: RealityKit.Material) -> ModelEntity {
  let entity = ModelEntity(mesh: .generateBox(size: size), materials: [material])
  entity.position = position
  parent.addChild(entity)
  return entity
}

private func deg(_ d: Float) -> Float { d * .pi / 180 }

// MARK: - Furniture

@MainActor enum Furniture {
  private static var cache: [String: Entity] = [:]
  private static var loading: [String: Task<Entity?, Never>] = [:]

  /// Shared in-flight requests keep rapid edits from reading the same USDZ more than once.
  static func prepare(_ name: String) async {
    if cache[name] != nil { return }
    if let task = loading[name] { _ = await task.value; return }
    guard let url = Bundle.main.url(forResource: name, withExtension: "usdz") else { return }
    let task = Task { @MainActor () -> Entity? in
      let entity: Entity?
      if #available(iOS 18.0, *) {
        entity = try? await Entity(contentsOf: url)
      } else {
        // The async initializer needs iOS 18; the publisher supports our iOS 17 minimum.
        do {
          var loaded: Entity?
          for try await value in Entity.loadAsync(contentsOf: url).values { loaded = value; break }
          entity = loaded
        } catch { entity = nil }
      }
      if let entity { cache[name] = entity }
      return entity
    }
    loading[name] = task
    _ = await task.value
    loading[name] = nil
  }
  static func prepare(_ dims: Dimensions, miss: Bool = false) async {
    for name in files(dims, miss: miss) { await prepare(name) }
  }
  /// Preparation and scene assembly share the same preferred model and fallback order.
  static func files(_ dims: Dimensions, miss: Bool = false) -> [String] {
    let name = file(dims)
    return miss && (name == "sofa2" || name == "sofa3") ? [name + "_miss", name] : [name]
  }
  static func file(_ dims: Dimensions) -> String {
    switch dims.shape {
    case .sofa: return dims.presetId == Preset.sofa2.id ? "sofa2" : "sofa3"
    case .bed: return "bed"
    case .wardrobe: return "wardrobe"
    case .fridge: return "fridge"
    case .washer: return "washer"
    case .tv: return "tv"
    case .bike: return "bike"
    case .stroller: return "stroller"
    case .box: return "box"
    }
  }
  /// A bundled model (`Models/*.usdz`, converted from the Android GLBs made by
  /// `tools/furniture/make_furniture.py`), or nil.
  static func model(_ name: String) async -> Entity? {
    await prepare(name)
    return cachedModel(name)
  }
  /// Synchronous scene assembly may use this only after awaiting `prepare` for its files.
  static func cachedModel(_ name: String) -> Entity? {
    cache[name]?.clone(recursive: true)
  }

  /// The object, bottom-centre on the origin, front toward +Z, stretched to exactly
  /// width × height × depth.
  static func entity(_ dims: Dimensions, miss: Bool = false) -> Entity {
    let w = dims.widthCm / 100, h = dims.heightCm / 100, d = dims.depthCm / 100
    let holder = Entity()
    holder.name = "stage-object"
    let name = file(dims)
    // The scanned sofas carry their cloth in a texture: a miss loads their crimson bake, so the
    // legs keep their wood or metal. The plain models are recoloured in place.
    let scanned = name == "sofa2" || name == "sofa3"
    if let model = files(dims, miss: miss).lazy.compactMap({ cachedModel($0) }).first {
      if miss && !scanned { paintMiss(model) }
      // The sofas' legs are a mesh of their own (tools/furniture/split_sofa_legs.py): without them
      // the body alone is measured, and stands at the height that is carried.
      if dims.legsOffCm > 0 { legs(of: model)?.removeFromParent() }
      let bounds = model.visualBounds(relativeTo: nil)
      let e = bounds.extents
      if e.x > 0.001, e.y > 0.001, e.z > 0.001 {
        model.scale = [w / e.x, h / e.y, d / e.z]
        let c = bounds.center
        model.position = [-c.x * w / e.x, -bounds.min.y * h / e.y, -c.z * d / e.z]
        holder.addChild(model)
        return holder
      }
    }
    // A plain parcel if a model is ever missing: never an empty floor.
    cube(holder, [w, h, d], [0, h / 2, 0], mat(Ink.ui(0xC8A272), roughness: 0.85))
    return holder
  }
  private static func legs(of model: Entity) -> Entity? {
    model.name == "legs" ? model : model.children.lazy.compactMap { legs(of: $0) }.first
  }
  /// The cloth when the object does not fit, as Android's FurnitureMiss: a cold crimson, a clear
  /// step away from the vermilion cloth (A93C14).
  static func paintMiss(_ entity: Entity) {
    if var model = entity.components[ModelComponent.self] {
      model.materials = model.materials.map { material in
        guard var pbr = material as? PhysicallyBasedMaterial, isCloth(pbr.baseColor.tint) else { return material }
        pbr.baseColor.tint = Ink.ui(0x8E1B34)
        return pbr
      }
      entity.components.set(model)
    }
    for child in entity.children { paintMiss(child) }
  }
  /// The vermilion cloth, in sRGB or linear: red well above green and blue.
  private static func isCloth(_ color: UIColor) -> Bool {
    var r: CGFloat = 0, g: CGFloat = 0, b: CGFloat = 0, a: CGFloat = 0
    color.getRed(&r, green: &g, blue: &b, alpha: &a)
    return r > 0.3 && g < r * 0.5 && b < r * 0.3
  }
  /// Carried as the core says: lifted by half its "up" side, turned about its own centre.
  static func carried(_ dims: Dimensions, _ carry: Carry, yaw: Float = 0, miss: Bool = false) -> Entity {
    let outerYaw = Entity()
    outerYaw.orientation = simd_quatf(angle: deg(yaw), axis: [0, 1, 0])
    let outer = Entity()
    switch carry {
    case .uprightSideways, .onItsSideSideways, .onItsBackSideways:
      outer.orientation = simd_quatf(angle: deg(90), axis: [0, 1, 0])
    default: break
    }
    let inner = Entity()
    switch carry {
    case .onItsSide, .onItsSideSideways: inner.orientation = simd_quatf(angle: deg(90), axis: [0, 0, 1])
    case .onItsBack, .onItsBackSideways: inner.orientation = simd_quatf(angle: deg(-90), axis: [1, 0, 0])
    default: break
    }
    let object = entity(dims, miss: miss)
    object.position = [0, -dims.heightCm / 200, 0]
    inner.addChild(object); outer.addChild(inner); outerYaw.addChild(outer)
    return outerYaw
  }
  /// A soft dark pool where the object meets the floor, so it stands rather than hovers: dense
  /// under the footprint, fading out over 20 cm (a blurred contact shadow, as Filament's on Android).
  @MainActor static func shadow(_ parent: Entity, footprint: SIMD2<Float>, at position: SIMD3<Float>, dark: Bool) {
    let size = footprint + SIMD2<Float>(0.4, 0.4)
    var m = UnlitMaterial(color: .black)
    if let texture = SoftShadow.texture {
      m.blending = .transparent(opacity: .init(scale: dark ? 0.62 : 0.42, texture: .init(texture)))
    } else {
      m.blending = .transparent(opacity: .init(floatLiteral: dark ? 0.3 : 0.18))
    }
    let pool = ModelEntity(mesh: .generatePlane(width: size.x, depth: size.y), materials: [m])
    pool.position = position + [0, 0.004, 0]
    parent.addChild(pool)
  }
}

/// A rounded-rectangle falloff, white in the middle and black at the edge, for the contact shadow.
@MainActor enum SoftShadow {
  static let texture: TextureResource? = {
    let n = 128
    // RGBA with every channel the same, whichever channel the opacity map reads.
    var pixels = [UInt8](repeating: 0, count: n * n * 4)
    for y in 0..<n { for x in 0..<n {
      let u = abs((Float(x) + 0.5) / Float(n) * 2 - 1), v = abs((Float(y) + 0.5) / Float(n) * 2 - 1)
      let dx = max(0, (u - 0.62) / 0.38), dy = max(0, (v - 0.62) / 0.38)
      let d = min(1, (dx * dx + dy * dy).squareRoot())
      let s = 1 - d * d * (3 - 2 * d)
      let value = UInt8(255 * s * s)
      for c in 0..<4 { pixels[(y * n + x) * 4 + c] = value }
    } }
    guard let provider = CGDataProvider(data: Data(pixels) as CFData),
      let image = CGImage(width: n, height: n, bitsPerComponent: 8, bitsPerPixel: 32, bytesPerRow: n * 4,
        space: CGColorSpaceCreateDeviceRGB(), bitmapInfo: CGBitmapInfo(rawValue: CGImageAlphaInfo.premultipliedLast.rawValue),
        provider: provider, decode: nil, shouldInterpolate: true, intent: .defaultIntent) else { return nil }
    return try? TextureResource.generate(from: image, options: .init(semantic: .raw))
  }()
}

/// A photo studio sweep: a floor that curves up into a backdrop, with no horizon line. The floor
/// runs from z = front to z = back at height y, then bends up with the given radius.
func sweep(_ parent: Entity, y: Float, front: Float, back: Float, radius: Float, material: RealityKit.Material) {
  let width: Float = 120, height: Float = 60
  var profile: [(SIMD2<Float>, SIMD2<Float>)] = [([y, front], [1, 0]), ([y, back], [1, 0])]
  for i in 1...12 {
    let a = Float(i) / 12 * .pi / 2
    profile.append(([y + radius - radius * cos(a), back - radius * sin(a)], [cos(a), sin(a)]))
  }
  profile.append(([y + radius + height, back - radius], [0, 1]))
  var positions: [SIMD3<Float>] = [], normals: [SIMD3<Float>] = [], indices: [UInt32] = []
  for (p, n) in profile {
    positions += [[-width / 2, p.x, p.y], [width / 2, p.x, p.y]]
    normals += [[0, n.x, n.y], [0, n.x, n.y]]
  }
  for i in 0..<UInt32(profile.count - 1) {
    let a = 2 * i, b = a + 1, c = a + 2, d = a + 3
    indices += [a, b, c, b, d, c]
  }
  var descriptor = MeshDescriptor(name: "sweep")
  descriptor.positions = MeshBuffers.Positions(positions)
  descriptor.normals = MeshBuffers.Normals(normals)
  descriptor.primitives = .triangles(indices)
  guard let mesh = try? MeshResource.generate(from: [descriptor]) else { return }
  parent.addChild(ModelEntity(mesh: mesh, materials: [material]))
}

/// A wheel: tyre and rim, axle along X. Cylinders need iOS 18; before that, a rounded block.
func wheel(_ parent: Entity, radius: Float, width: Float, at position: SIMD3<Float>, tyre: RealityKit.Material, rim: RealityKit.Material, side: Float) {
  let holder = Entity()
  holder.position = position
  holder.orientation = simd_quatf(angle: .pi / 2, axis: [0, 0, 1])
  parent.addChild(holder)
  if #available(iOS 18.0, *) {
    holder.addChild(ModelEntity(mesh: .generateCylinder(height: width, radius: radius), materials: [tyre]))
    let hub = ModelEntity(mesh: .generateCylinder(height: 0.012, radius: radius * 0.62), materials: [rim])
    // The cylinder's axis is local Y, which the quarter turn sends to world -X.
    hub.position = [0, -side * (width / 2 + 0.002), 0]
    holder.addChild(hub)
  } else {
    holder.addChild(ModelEntity(mesh: .generateBox(size: [width, radius * 2, radius * 2], cornerRadius: radius * 0.9), materials: [tyre]))
  }
}

// Observes fingers without preventing orbit, pinch or double tap recognition.
private final class StageTouchObserver: UIGestureRecognizer {
  override func canPrevent(_ preventedGestureRecognizer: UIGestureRecognizer) -> Bool { false }
  override func canBePrevented(by preventingGestureRecognizer: UIGestureRecognizer) -> Bool { false }
  override func touchesBegan(_ touches: Set<UITouch>, with event: UIEvent) {
    state = state == .possible ? .began : .changed
  }
  override func touchesMoved(_ touches: Set<UITouch>, with event: UIEvent) { state = .changed }
  override func touchesEnded(_ touches: Set<UITouch>, with event: UIEvent) {
    if event.allTouches?.allSatisfy({ $0.phase == .ended || $0.phase == .cancelled }) != false { state = .ended }
  }
  override func touchesCancelled(_ touches: Set<UITouch>, with event: UIEvent) { state = .cancelled }
}

// MARK: - Coordinator

@MainActor final class StageCoordinator: NSObject {
  let handle: StageHandle
  private let loadScene: @MainActor (StageContent, Bool) async -> Void
  private let loadLight: @MainActor () async -> EnvironmentResource?
  weak var view: ARView?
  private var camera = PerspectiveCamera()
  private var unit: LengthUnit = .cm
  private var marginTag: Entity?
  private var marginValue: Float = 0

  func setUnit(_ value: LengthUnit) {
    guard unit != value else { return }
    unit = value
    updateMarginTag()
  }

  private func updateMarginTag() {
    guard let tag = marginTag else { return }
    for child in Array(tag.children) { child.removeFromParent() }
    cube(tag, [0.46, 0.17, 0.003], .zero, UnlitMaterial(color: Ink.ui(0x171411)))
    let mesh = MeshResource.generateText(formatSignedMargin(marginValue, unit),
      extrusionDepth: 0.001, font: .systemFont(ofSize: 0.10, weight: .semibold),
      containerFrame: .zero, alignment: .center, lineBreakMode: .byClipping)
    let text = ModelEntity(mesh: mesh, materials: [UnlitMaterial(color: .white)])
    let bounds = text.visualBounds(relativeTo: nil)
    let scale = min(1, 0.42 / max(bounds.extents.x, 0.001))
    text.scale = SIMD3<Float>(repeating: scale)
    text.position = [-bounds.center.x * scale, -bounds.center.y * scale, 0.004]
    tag.addChild(text)
  }
  private var homeYaw: Float = 0, homePitch: Float = 0, homeDistance: Float = 4
  private var yaw: Float = 0, pitch: Float = 0, distance: Float = 4
  private var target = SIMD3<Float>(0, 0.5, 0)
  private var shown: StageContent?
  private var shownDark: Bool?
  private var hasUpdatedWithScene = false
  private let loadingIndicator = UIActivityIndicatorView(style: .medium)
  private var sceneTask: Task<Void, Never>?
  private var lightTask: Task<Void, Never>?
  private var hasStudioLight = false
  private var defaultLightExponent: Float = 0
  private var revision = 0
  private var pendingContent: StageContent?
  private var pendingDark: Bool?
  private var sceneBounds: (center: SIMD3<Float>, half: SIMD3<Float>)?
  private var update: Cancellable?
  private var mover: Entity?
  private var path: (start: Float, end: Float, fits: Bool, contact: Float)?
  private var clock: TimeInterval = 0
  private var holding = false
  private var lastSize: CGSize = .zero
  private var requested: (StageContent, Bool)?
  private var homeTarget = SIMD3<Float>(0, 0.5, 0)
  private var radius: Float = 1
  private weak var focusObject: Entity?
  private var activeGestures = Set<ObjectIdentifier>()
  private var pendingFrame: (center: SIMD3<Float>, half: SIMD3<Float>)?
  private var pendingRecenter = false
  private var closeUp = false
  private var pendingDoubleTap = false
  private var tappedPoint: SIMD3<Float>?
  private var hasFrame = false
  private var flight: (start: StageCameraPose, end: StageCameraPose, elapsed: Float)?
  private var pose: StageCameraPose {
    let offset = SIMD3<Float>(sin(yaw) * cos(pitch), sin(pitch), cos(yaw) * cos(pitch)) * distance
    return .init(eye: target + offset, target: target)
  }
  private var homePose: StageCameraPose {
    let offset = SIMD3<Float>(sin(homeYaw) * cos(homePitch), sin(homePitch), cos(homeYaw) * cos(homePitch)) * homeDistance
    return .init(eye: homeTarget + offset, target: homeTarget)
  }

  init(handle: StageHandle,
       loadScene: @escaping @MainActor (StageContent, Bool) async -> Void = { content, dark in
         await StageCoordinator.prepareScene(content, dark: dark)
       },
       loadLight: @escaping @MainActor () async -> EnvironmentResource? = { await StudioLight.load() }) {
    self.handle = handle
    self.loadScene = loadScene
    self.loadLight = loadLight
  }

  static func prepareScene(_ content: StageContent, dark: Bool) async {
    switch content {
    case let .door(dims, _, _, miss):
      await Furniture.prepare(dims, miss: miss)
      await Furniture.prepare(dark ? "floor_night" : "floor")
    case let .boot(dims, _, verdict): await Furniture.prepare(dims, miss: !verdict.fits)
    case let .lift(dims, _, _, miss): await Furniture.prepare(dims, miss: miss)
    }
  }

  func attach(_ view: ARView, dark: Bool) {
    self.view = view
    view.environment.background = .color(StagePalette(dark: dark).background)
    loadingIndicator.isUserInteractionEnabled = false
    loadingIndicator.isAccessibilityElement = true
    loadingIndicator.accessibilityLabel = String(localized: "Loading 3D view")
    loadingIndicator.translatesAutoresizingMaskIntoConstraints = false
    view.addSubview(loadingIndicator)
    NSLayoutConstraint.activate([
      loadingIndicator.centerXAnchor.constraint(equalTo: view.centerXAnchor),
      loadingIndicator.centerYAnchor.constraint(equalTo: view.centerYAnchor)
    ])
    hasUpdatedWithScene = false
    loadingIndicator.startAnimating()
    hasStudioLight = false
    defaultLightExponent = view.environment.lighting.intensityExponent
    lightTask = Task { [weak self, weak view, loadLight] in
      let studio = await loadLight()
      guard !Task.isCancelled, let self, let view, self.view === view else { return }
      // iOS 17 keeps RealityKit's existing environment and exposure.
      if let studio { view.environment.lighting.resource = studio }
      self.hasStudioLight = studio != nil
      self.updateLighting()
    }
    handle.view = view
    handle.recenter = { [weak self] in self?.recenter() }
    handle.hold = { [weak self] in self?.holding = $0; self?.tick(0) }
    handle.ready = { [weak self] in await self?.waitForScene() }
    handle.matches = { [weak self] content, dark in
      guard let self, let view = self.view else { return false }
      return view.bounds.width > 0 && view.bounds.height > 0 && self.sceneTask == nil
        && self.requested?.0 == content && self.requested?.1 == dark
        && self.shown == content && self.shownDark == dark
    }
    let touch = StageTouchObserver(target: self, action: #selector(observeTouch(_:)))
    touch.cancelsTouchesInView = false
    view.addGestureRecognizer(touch)
    let pan = UIPanGestureRecognizer(target: self, action: #selector(pan(_:)))
    let pinch = UIPinchGestureRecognizer(target: self, action: #selector(pinch(_:)))
    let doubleTap = UITapGestureRecognizer(target: self, action: #selector(doubleTap(_:)))
    doubleTap.numberOfTapsRequired = 2
    doubleTap.require(toFail: pan)
    doubleTap.require(toFail: pinch)
    view.addGestureRecognizer(pan); view.addGestureRecognizer(pinch); view.addGestureRecognizer(doubleTap)
    update = view.scene.subscribe(to: SceneEvents.Update.self) { [weak self] event in
      MainActor.assumeIsolated { self?.sceneDidUpdate(event.deltaTime) }
    }
  }
  func detach() {
    update?.cancel(); update = nil
    cancelScene()
    lightTask?.cancel(); lightTask = nil
    requested = nil; shown = nil; shownDark = nil
    sceneBounds = nil; pendingFrame = nil
    // SwiftUI can build the next stage before dismantling this one: only clear our own view.
    if let view, handle.view === view { handle.view = nil }
    view = nil
  }

  /// A share waits for the selected scene rather than photographing the previous dimensions.
  func waitForScene() async {
    await lightTask?.value
    while let task = sceneTask {
      let request = revision
      await task.value
      finishScene(request)
    }
  }

  private func updateLighting() {
    view?.environment.lighting.intensityExponent = hasStudioLight
      ? (shownDark == true ? -0.6 : 0.2) : defaultLightExponent
  }

  private func finishScene(_ request: Int) {
    // An obsolete task must not clear the state belonging to its replacement.
    guard revision == request else { return }
    sceneTask = nil; pendingContent = nil; pendingDark = nil
  }

  private func cancelScene() {
    sceneTask?.cancel()
    revision += 1
    finishScene(revision)
  }

  func show(_ content: StageContent, dark: Bool) {
    if requested?.1 != dark {
      view?.environment.background = .color(StagePalette(dark: dark).background)
    }
    requested = (content, dark)
    guard let view, view.bounds.width > 0, view.bounds.height > 0 else {
      cancelScene()
      return
    }
    if shown == content && shownDark == dark {
      // Cancel an obsolete pending edit even if the user has returned to the shown sizes.
      cancelScene()
      if view.bounds.size != lastSize {
        lastSize = view.bounds.size
        pendingFrame = sceneBounds // tick reframes without rebuilding any entities.
      }
      return
    }
    guard pendingContent != content || pendingDark != dark else { return }
    cancelScene()
    let request = revision
    pendingContent = content; pendingDark = dark
    sceneTask = Task { [weak self] in
      defer { self?.finishScene(request) }
      // Coalesce typing; the first scene starts loading immediately.
      if self?.shown != nil { try? await Task.sleep(nanoseconds: 120_000_000) }
      guard !Task.isCancelled, let loadScene = self?.loadScene else { return }
      await loadScene(content, dark)
      // A late USDZ must never replace a newer selection or a dismissed stage.
      guard !Task.isCancelled, let self, self.revision == request,
        self.requested?.0 == content, self.requested?.1 == dark else { return }
      self.render(content, dark: dark)
    }
  }

  private func render(_ content: StageContent, dark: Bool) {
    guard let view, view.bounds.width > 0, view.bounds.height > 0 else { return }
    let reframe = shown != content || view.bounds.size != lastSize
    shown = content; shownDark = dark; lastSize = view.bounds.size
    view.scene.anchors.removeAll()
    let palette = StagePalette(dark: dark)
    updateLighting()
    let anchor = AnchorEntity(world: .zero)
    let bounds: (center: SIMD3<Float>, half: SIMD3<Float>)
    mover = nil; path = nil; marginTag = nil
    switch content {
    case let .door(dims, door, verdict, miss): bounds = buildDoor(anchor, dims, door, verdict, palette, miss: miss)
    case let .boot(dims, boot, verdict): bounds = buildBoot(anchor, dims, boot, verdict, palette)
    case let .lift(dims, lift, verdict, miss): bounds = buildLift(anchor, dims, lift, verdict, palette, miss: miss)
    }
    // A low sun from the front right that throws the object's shadow on the floor; warm at night.
    let sun = DirectionalLight()
    sun.light.intensity = dark ? 1400 : 3200
    sun.light.color = dark ? UIColor(red: 1, green: 0.86, blue: 0.7, alpha: 1) : .white
    sun.shadow = DirectionalLightComponent.Shadow(maximumDistance: 12, depthBias: 2)
    sun.look(at: .zero, from: [3.3, 4.2, 2.7], relativeTo: nil)
    anchor.addChild(sun)
    let fill = DirectionalLight()
    fill.light.intensity = dark ? 300 : 900
    fill.look(at: .zero, from: [-3, 2, 4], relativeTo: nil)
    anchor.addChild(fill)
    camera = PerspectiveCamera()
    camera.camera.fieldOfViewInDegrees = Self.verticalFov
    anchor.addChild(camera)
    view.scene.addAnchor(anchor)
    func prepareHits(_ entity: Entity) {
      if entity.name == "stage-object" { focusObject = entity }
      else { for child in entity.children { prepareHits(child) } }
    }
    prepareHits(anchor)
    anchor.generateCollisionShapes(recursive: true)
    sceneBounds = bounds
    if reframe { pendingFrame = bounds; flushCameraRequests() }
    applyCamera()
  }

  func sceneDidUpdate(_ dt: TimeInterval) {
    // RealityKit updates before drawing. Allow a full frame with the first anchor installed.
    if shown != nil && loadingIndicator.isAnimating {
      if hasUpdatedWithScene { loadingIndicator.stopAnimating() }
      hasUpdatedWithScene = true
    }
    tick(dt)
  }

  // Android's DEFAULT_FOCAL_LENGTH_MM = 28 on a 24 mm-high frame.
  static let verticalFov: Float = 2 * atan(12 / 28) * 180 / .pi
  /// Front-right and above, a three-quarter view down into the space (Android VIEW_DIRECTION).
  static let viewDirection = simd_normalize(SIMD3<Float>(-0.42, -0.42, -0.8))

  private func frame(_ b: (center: SIMD3<Float>, half: SIMD3<Float>)) {
    homeTarget = b.center
    radius = simd_length(b.half)
    let dir = Self.viewDirection
    homeYaw = atan2(-dir.x, -dir.z)
    homePitch = asin(-dir.y)
    let size = view?.bounds.size ?? CGSize(width: 390, height: 360)
    let aspect = Float(max(size.width, 1) / max(size.height, 1))
    let vHalf = Self.verticalFov * .pi / 360
    let hHalf = atan(tan(vHalf) * aspect)
    // Fit every corner of the box inside 88 % of the width and 78 % of the height.
    let back = -dir
    let right = simd_normalize(simd_cross([0, 1, 0], back))
    let up = simd_cross(back, right)
    var needed: Float = 0.5
    for sx in [-1, 1] as [Float] { for sy in [-1, 1] as [Float] { for sz in [-1, 1] as [Float] {
      let p = SIMD3<Float>(sx, sy, sz) * b.half
      let x = abs(simd_dot(p, right)), y = abs(simd_dot(p, up)), z = simd_dot(p, back)
      needed = max(needed, x / (tan(hHalf) * 0.88) + z, y / (tan(vHalf) * 0.78) + z)
    } } }
    homeDistance = needed
    closeUp = false
    if !hasFrame {
      hasFrame = true
      setPose(homePose)
    } else {
      move(to: reframeStage(camera: pose, centre: b.center, half: b.half,
                            aspect: aspect, verticalFov: Self.verticalFov))
    }
  }
  func recenter() {
    pendingRecenter = true
    flushCameraRequests()
  }
  private func flushCameraRequests() {
    guard activeGestures.isEmpty else { return }
    if let bounds = pendingFrame { pendingFrame = nil; frame(bounds) }
    if pendingDoubleTap {
      pendingDoubleTap = false
      let objectBounds = focusObject?.visualBounds(relativeTo: nil)
      let next = doubleTapFraming(camera: pose, home: homePose, hit: tappedPoint,
                                 radius: objectBounds.map { simd_length($0.extents) / 2 } ?? radius,
                                 closeUp: closeUp, centre: objectBounds?.center)
      closeUp = next != homePose
      move(to: next)
    }
    if pendingRecenter {
      pendingRecenter = false; closeUp = false
      move(to: homePose)
    }
  }
  private func setPose(_ p: StageCameraPose) {
    target = p.target
    let away = p.eye - p.target
    distance = max(0.001, simd_length(away))
    yaw = atan2(away.x, away.z)
    pitch = asin(min(1, max(-1, away.y / distance)))
  }
  private func move(to destination: StageCameraPose) {
    if UIAccessibility.isReduceMotionEnabled {
      flight = nil
      setPose(destination)
      handle.setMoved(destination != homePose)
      applyCamera()
    } else {
      // Keep Recenter available if a touch interrupts the flight before it reaches home.
      handle.setMoved(true)
      flight = (pose, destination, 0)
    }
  }
  private func track(_ gesture: UIGestureRecognizer) {
    let id = ObjectIdentifier(gesture)
    if gesture.state == .began { flight = nil; activeGestures.insert(id) }
    if gesture.state == .ended || gesture.state == .cancelled || gesture.state == .failed {
      activeGestures.remove(id)
    }
  }
  @objc private func observeTouch(_ g: UIGestureRecognizer) { track(g) }
  @objc private func doubleTap(_ g: UITapGestureRecognizer) {
    guard g.state == .ended, let view else { return }
    let hit = view.hitTest(g.location(in: view), query: .nearest, mask: .all).first
    var entity = hit?.entity
    while let current = entity, current.name != "stage-object" { entity = current.parent }
    tappedPoint = entity == nil ? nil : hit?.position
    pendingDoubleTap = true
    flushCameraRequests()
  }
  private func applyCamera() {
    let offset = SIMD3<Float>(sin(yaw) * cos(pitch), sin(pitch), cos(yaw) * cos(pitch)) * distance
    camera.look(at: target, from: target + offset, relativeTo: nil)
    marginTag?.orientation = camera.orientation
  }
  @objc private func pan(_ g: UIPanGestureRecognizer) {
    track(g)
    let t = g.translation(in: g.view)
    yaw -= Float(t.x) * 0.008
    pitch = min(1.35, max(0.04, pitch + Float(t.y) * 0.006))
    g.setTranslation(.zero, in: g.view)
    handle.setMoved(true)
    applyCamera()
  }
  @objc private func pinch(_ g: UIPinchGestureRecognizer) {
    track(g)
    distance = min(homeDistance * 3, max(homeDistance * 0.35, distance / Float(g.scale)))
    g.scale = 1
    handle.setMoved(true)
    applyCamera()
  }

  // The door loop, as on Android: wait, carry to the doorway, a beat framed by it, through,
  // back. A miss stops against the frame.
  private func tick(_ dt: TimeInterval) {
    if let (content, dark) = requested, view?.bounds.size != lastSize { show(content, dark: dark) }
    flushCameraRequests()
    if var animation = flight, activeGestures.isEmpty {
      animation.elapsed += Float(dt)
      let t = UIAccessibility.isReduceMotionEnabled ? 1 : min(1, animation.elapsed / 0.45)
      setPose(animation.start.interpolated(to: animation.end, progress: t))
      flight = t >= 1 ? nil : animation
      if t >= 1 { handle.setMoved(animation.end != homePose) }
      applyCamera()
    }
    guard let mover, let path else { return }
    clock = (clock + dt).truncatingRemainder(dividingBy: 5.6)
    let t = Float(clock)
    func ease(_ x: Float) -> Float { x * x * (3 - 2 * x) }
    func seg(_ a: Float, _ b: Float) -> Float { ease(min(1, max(0, (t - a) / (b - a)))) }
    var progress: Float
    if path.fits {
      if t < 0.7 { progress = 0 } else if t < 2.1 { progress = 0.5 * seg(0.7, 2.1) }
      else if t < 3.1 { progress = 0.5 } else if t < 4.2 { progress = 0.5 + 0.5 * seg(3.1, 4.2) }
      else if t < 4.8 { progress = 1 } else { progress = 1 - seg(4.8, 5.6) }
    } else {
      if t < 0.7 { progress = 0 } else if t < 3.0 { progress = seg(0.7, 3.0) }
      else if t < 4.3 { progress = 1 } else { progress = 1 - seg(4.3, 5.6) }
    }
    if holding { progress = path.fits ? 0.5 : 1 }
    let z = path.fits ? path.start + (path.end - path.start) * progress
      : path.start + (path.contact - path.start) * progress
    mover.position.z = z
  }

  // MARK: Door

  private static let wallT: Float = 0.12
  private static let startGap: Float = 0.55

  private func buildDoor(_ root: Entity, _ dims: Dimensions, _ door: Door, _ v: DoorVerdict,
                         _ p: StagePalette, miss: Bool) -> (center: SIMD3<Float>, half: SIMD3<Float>) {
    let across = dims.side(v.carry.across) / 100, up = dims.side(v.carry.up) / 100
    let along = dims.side(v.carry.along) / 100
    let dw = door.widthCm / 100, dh = door.heightCm / 100
    let t = Self.wallT
    let wall = mat(p.wall, roughness: 0.95), floor = mat(p.floor, roughness: 0.6)
    let frame = mat(Ink.ui(0xF4F1EC), roughness: 0.45), skirting = mat(p.skirting, roughness: 0.6)
    let leaf = mat(Ink.ui(0xEDE8E0), roughness: 0.5), brass = mat(Ink.ui(0xB89A62), roughness: 0.35, metallic: true)
    let oak = mat(Ink.ui(0xD3AE80), roughness: 0.55)
    cube(root, [60, 0.04, 60], [0, -0.021, 0], floor)
    if let parquet = Furniture.cachedModel(p.dark ? "floor_night" : "floor") {
      parquet.position = [0, 0.001, 1.2]
      root.addChild(parquet)
      // Nine tiles reach both edges even on an iPad's wide stage; every extra copy costs the
      // first, cold build of the scene (39 of them kept the first screen blank past 7 s in CI).
      for i in -3...1 { for j in 0...1 where !(i == 0 && j == 0) {
        let copy = parquet.clone(recursive: true)
        copy.position = [Float(i) * 6.5, 0.001, 1.2 + Float(j) * 6]
        root.addChild(copy)
      } }
    }
    let wallW: Float = 44, wallH = max(4.5, dh + 0.4), half = dw / 2
    cube(root, [wallW, wallH, t], [0, wallH / 2, -3.6], wall)
    let sideW = wallW / 2 - half
    cube(root, [sideW, wallH, t], [-(half + sideW / 2), wallH / 2, 0], wall)
    cube(root, [sideW, wallH, t], [half + sideW / 2, wallH / 2, 0], wall)
    cube(root, [dw, wallH - dh, t], [0, dh + (wallH - dh) / 2, 0], wall)
    cube(root, [60, 12, t], [0, wallH + 6, 0], wall)
    let cw: Float = 0.07
    for face in [1, -1] as [Float] {
      let z = face * (t / 2 + 0.009)
      cube(root, [cw, dh + cw, 0.018], [-half - cw / 2, (dh + cw) / 2, z], frame)
      cube(root, [cw, dh + cw, 0.018], [half + cw / 2, (dh + cw) / 2, z], frame)
      cube(root, [dw + 2 * cw, cw, 0.018], [0, dh + cw / 2, z], frame)
      let run = wallW / 2 - half - cw
      cube(root, [run, 0.08, 0.014], [-(half + cw + run / 2), 0.04, face * (t / 2 + 0.007)], skirting)
      cube(root, [run, 0.08, 0.014], [half + cw + run / 2, 0.04, face * (t / 2 + 0.007)], skirting)
    }
    cube(root, [0.002, dh, t], [-half + 0.001, dh / 2, 0], frame)
    cube(root, [0.002, dh, t], [half - 0.001, dh / 2, 0], frame)
    cube(root, [dw, 0.002, t], [0, dh - 0.001, 0], frame)
    cube(root, [dw, 0.003, t + 0.02], [0, 0.0015, 0], oak)
    // The door, hinged on the left jamb at the far face, open past square into the next room.
    let hinge = Entity()
    hinge.position = [-half - 0.005, 0, -t / 2]
    hinge.orientation = simd_quatf(angle: deg(105), axis: [0, 1, 0])
    root.addChild(hinge)
    let leafW = dw - 0.02
    cube(hinge, [leafW, dh - 0.01, 0.04], [leafW / 2, (dh - 0.01) / 2, -0.02], leaf)
    for z in [0.012, -0.052] as [Float] {
      // A lever handle on each face (a rounded bar: cylinders need iOS 18).
      let handle = ModelEntity(mesh: .generateBox(size: [0.13, 0.018, 0.018], cornerRadius: 0.009), materials: [brass])
      handle.position = [leafW - 0.07, 1.02, z]
      hinge.addChild(handle)
    }
    cube(root, [0.08, 0.08, 0.01], [half + cw + 0.16, 1.1, t / 2 + 0.005], frame)
    // The limiting clearance, at the same scale as the opening.
    let widthLimit = door.widthCm - dims.side(v.carry.across) <= door.heightCm - dims.side(v.carry.up)
    let gap = max(abs(v.marginCm) / 100, 0.004)
    let color = v.isTight ? Ink.ui(0xB45309) : v.fits ? Ink.ui(0x059669) : Ink.ui(0xB91C1C)
    let band = clear(color, opacity: 0.45), edge = UnlitMaterial(color: color)
    let bandZ = t / 2 + 0.024
    if widthLimit {
      let from = v.fits ? half - gap : half
      cube(root, [gap, dh, 0.002], [from + gap / 2, dh / 2, bandZ], band)
      for x in [from, from + gap] {
        cube(root, [0.006, dh, 0.004], [x, dh / 2, bandZ], edge)
      }
    } else {
      let from = v.fits ? dh - gap : dh
      cube(root, [dw, gap, 0.002], [0, from + gap / 2, bandZ], band)
      for y in [from, from + gap] {
        cube(root, [dw, 0.006, 0.004], [0, y, bandZ], edge)
      }
    }
    let tag = Entity()
    // By the band, above a low object; over the lintel when a tall one would go through it.
    let overLintel = !widthLimit || up > dh * 0.72
    tag.position = overLintel ? [0, dh + 0.18, bandZ + 0.03] : [half, dh * 0.82, bandZ + 0.25]
    root.addChild(tag)
    marginTag = tag
    marginValue = v.marginCm
    updateMarginTag()

    // The object, carried along the path.
    let mover = Entity()
    Furniture.shadow(mover, footprint: [across, along], at: .zero, dark: p.dark)
    let object = Furniture.carried(dims, v.carry, miss: miss)
    object.position = [0, up / 2, 0]
    mover.addChild(object)
    root.addChild(mover)
    let start = along / 2 + Self.startGap
    path = (start, -(along / 2 + 0.5), v.fits, t / 2 + along / 2 + 0.005)
    let sideX = widthLimit ? (across - dw) / 2 + (v.fits ? 0.002 : 0) : 0
    mover.position = [sideX, 0, start]
    self.mover = mover
    clock = 0
    let halfW = max(dw / 2 + 0.06, across / 2 + abs(sideX)), top = max(dh + (overLintel ? 0.3 : 0.06), up)
    let back = -(t / 2 + 0.015), front = along + Self.startGap
    return ([0, top / 2, (front + back) / 2], [halfW, top / 2, (front - back) / 2])
  }

  // MARK: Boot

  private func buildBoot(_ root: Entity, _ dims: Dimensions, _ bootIn: Boot, _ v: BootVerdict,
                         _ p: StagePalette) -> (center: SIMD3<Float>, half: SIMD3<Float>) {
    let boot = bootIn.forVerdict(v)
    let w = boot.widthCm / 100, h = boot.heightCm / 100, l = boot.lengthCm / 100
    let ow = boot.openingWidthCm / 100, oh = boot.openingHeightCm / 100
    let fp = bootFootprint(dims, v.carry, v.angleDeg)
    let across = fp.0 / 100, up = dims.side(v.carry.up) / 100, along = fp.1 / 100
    let interiorW = max(w + 0.24, ow), bodyW = max(interiorW + 0.12, ow + 0.24)
    let trimH = min(h, oh) * 0.65, archH = min(0.24, trimH * 0.7)
    let seatH = max(h, oh), hatchLength = oh * 0.9
    let top = max(seatH + 0.18, oh + 0.14 + hatchLength * 0.42, up) + 0.06
    let bottom: Float = -0.44
    let halfW = max(bodyW, across) / 2 + 0.06
    let outsideZ = 0.4 + along / 2
    let front = max(hatchLength, v.fits ? 0.24 : outsideZ + along / 2)
    let rear = l + seatH * (v.rearSeatsDown ? 1 : 0.18) + 0.12
    let d = p.dark
    let carpet = mat(Ink.ui(d ? 0x46423E : 0x625D57), roughness: 1)
    let trim = mat(Ink.ui(d ? 0x403E3B : 0x4C4A47), roughness: 0.85)
    let seats = mat(Ink.ui(d ? 0x363431 : 0x44413E), roughness: 1)
    let body = mat(Ink.ui(d ? 0x9AA1A6 : 0xB9C0C5), roughness: 0.35, metalness: 0.35)
    let seal = mat(Ink.ui(d ? 0x191B1D : 0x2D3032), roughness: 0.95)
    let studio = mat(p.sweep, roughness: 1)
    let glass = clear(Ink.ui(d ? 0x2E3E45 : 0x4E6670), opacity: 0.45)
    cube(root, [interiorW, 0.04, l], [0, -0.02, -l / 2], carpet)
    sweep(root, y: bottom, front: 60, back: -rear - 2.5, radius: 2.2, material: studio)
    Furniture.shadow(root, footprint: [bodyW + 0.1, rear + 0.3], at: [0, bottom, (0.25 - rear) / 2], dark: d)
    cube(root, [bodyW, 0.4, l + 0.18], [0, -0.24, -l / 2 + 0.05], body)
    cube(root, [bodyW, 0.08, 0.24], [0, -0.08, 0.08], body)
    cube(root, [ow, 0.025, 0.18], [0, -0.0125, 0.055], trim)
    let archW = (interiorW - w) / 2, pillarW = (bodyW - ow) / 2
    for s in [-1, 1] as [Float] {
      cube(root, [0.06, trimH, l], [s * (interiorW + 0.06) / 2, trimH / 2, -l / 2], trim)
      if archW > 0.001 {
        cube(root, [archW, archH, l * 0.55], [s * (w + archW) / 2, archH / 2, -l * 0.55], carpet)
        cube(root, [archW * 0.75, 0.025, l * 0.43], [s * (interiorW / 2 - archW * 0.375), archH + 0.0125, -l * 0.55], trim)
      }
      cube(root, [pillarW, oh + 0.08, 0.12], [s * (ow + pillarW) / 2, (oh + 0.08) / 2, -0.035], body)
      cube(root, [0.018, oh, 0.025], [s * (ow / 2 + 0.009), oh / 2, 0.035], seal)
      cube(root, [0.07, 0.035, l], [s * (interiorW / 2 + 0.01), trimH, -l / 2], body)
      cube(root, [0.018, 0.018, l], [s * (interiorW / 2 - 0.009), h + 0.009, -l / 2], trim)
    }
    cube(root, [ow, 0.08, 0.12], [0, oh + 0.04, -0.035], body)
    // What makes it read as a car from behind: rear wheels, a bumper, tail lights.
    let tyre = mat(Ink.ui(0x17181A), roughness: 0.9), rim = mat(Ink.ui(0xC9CCD0), roughness: 0.3, metalness: 0.9)
    let bumper = mat(Ink.ui(d ? 0x24262A : 0x2E3135), roughness: 0.7)
    var lamp = PhysicallyBasedMaterial()
    lamp.baseColor = .init(tint: Ink.ui(0xB3121B)); lamp.roughness = 0.25
    lamp.emissiveColor = .init(color: Ink.ui(0xE0222C)); lamp.emissiveIntensity = d ? 1.2 : 0.5
    for s in [-1, 1] as [Float] {
      wheel(root, radius: 0.31, width: 0.21, at: [s * (bodyW / 2 - 0.04), bottom + 0.31, -0.42], tyre: tyre, rim: rim, side: s)
      cube(root, [0.05, max(0.14, oh * 0.32), 0.03], [s * (bodyW / 2 - 0.035), oh * 0.55, 0.035], lamp)
    }
    cube(root, [bodyW + 0.04, 0.17, 0.12], [0, bottom + 0.2, 0.16], bumper)
    cube(root, [ow, 0.018, 0.025], [0, oh + 0.009, 0.035], seal)
    // Raised tailgate: hinge above the opening, frame and translucent glass toward the viewer.
    let hatch = Entity()
    hatch.position = [0, oh + 0.1, -0.035]
    hatch.orientation = simd_quatf(angle: deg(-25), axis: [1, 0, 0])
    root.addChild(hatch)
    for s in [-1, 1] as [Float] { cube(hatch, [0.055, 0.035, hatchLength], [s * (ow + 0.055) / 2, 0, hatchLength / 2], body) }
    for z in [0, hatchLength] { cube(hatch, [ow + 0.11, 0.04, 0.055], [0, 0, z], body) }
    cube(hatch, [ow, 0.012, hatchLength * 0.75], [0, 0, hatchLength * 0.48], glass)
    // Split seat backs and headrests close the far end; folded flat when the verdict needs them.
    let seatPivot = Entity()
    seatPivot.position = [0, 0, -l - 0.05]
    seatPivot.orientation = simd_quatf(angle: deg(v.rearSeatsDown ? -85 : -10), axis: [1, 0, 0])
    root.addChild(seatPivot)
    for s in [-1, 1] as [Float] {
      cube(seatPivot, [interiorW / 2 - 0.012, seatH, 0.08], [s * interiorW / 4, seatH / 2, 0], seats)
      cube(seatPivot, [interiorW * 0.22, 0.14, 0.09], [s * interiorW / 4, seatH + 0.06, -0.015], seats)
    }
    cube(root, [interiorW, 0.018, 0.025], [0, h + 0.009, -l * 0.12], trim)
    cube(root, [interiorW, 0.018, 0.025], [0, h + 0.009, -l + 0.0125], trim)
    // Inside when it fits; otherwise waiting on the ground behind the car, the way it would go in.
    let object = Furniture.carried(dims, v.carry, yaw: v.angleDeg, miss: !v.fits)
    object.position = v.fits ? [0, up / 2, -l / 2] : [0, bottom + up / 2, outsideZ]
    root.addChild(object)
    Furniture.shadow(root, footprint: [across, along], at: [0, v.fits ? 0 : bottom, v.fits ? -l / 2 : outsideZ], dark: p.dark)
    return ([0, (top + bottom) / 2, (front - rear) / 2], [halfW, (top - bottom) / 2, (front + rear) / 2 + 0.06])
  }

  // MARK: Lift

  private func buildLift(_ root: Entity, _ dims: Dimensions, _ lift: Lift, _ v: LiftVerdict,
                         _ p: StagePalette, miss: Bool) -> (center: SIMD3<Float>, half: SIMD3<Float>) {
    let w = lift.cabinWidthCm / 100, d = lift.cabinDepthCm / 100, h = lift.cabinHeightCm / 100
    let ow = lift.doorWidthCm / 100, oh = lift.doorHeightCm / 100
    let up = dims.side(v.carry.up) / 100, across = dims.side(v.carry.across) / 100
    let along = dims.side(v.carry.along) / 100
    let a = v.angleDeg * .pi / 180
    let fw = across * cos(a) + along * sin(a), fd = across * sin(a) + along * cos(a)
    let outsideZ = fd / 2 + 0.08
    let front: Float = v.fits ? 0.1 : fd + 0.08
    // Brushed stainless: metal enough to take the studio light, rough enough not to mirror it.
    let steel = mat(Ink.ui(p.dark ? 0xB4B7BB : 0xC9CCCF), roughness: 0.32, metalness: 0.9)
    let panel = mat(Ink.ui(0x1E2023), roughness: 0.4)
    let button = mat(Ink.ui(0xD8DADC), roughness: 0.3, metalness: 0.8)
    sweep(root, y: -0.04, front: 60, back: -d - 1.6, radius: 1.6, material: mat(p.sweep, roughness: 1))
    cube(root, [w, 0.04, d], [0, -0.02, -d / 2], mat(Ink.ui(p.dark ? 0x2E2F33 : 0x6F6B64), roughness: 0.85))
    cube(root, [w + 0.08, h, 0.04], [0, h / 2, -d - 0.02], steel)
    // A handrail across the back wall and the button panel by the door, at hand height.
    cube(root, [w * 0.8, 0.035, 0.035], [0, 0.92, -d + 0.05], steel)
    cube(root, [0.012, 0.42, 0.11], [w / 2 - 0.006, 1.15, -0.16], panel)
    for row in 0..<4 { for col in 0..<2 {
      cube(root, [0.01, 0.028, 0.028], [w / 2 - 0.014, 1.04 + Float(row) * 0.07, -0.19 + Float(col) * 0.06], button)
    } }
    for s in [-1, 1] as [Float] {
      cube(root, [0.04, h, d], [s * (w / 2 + 0.02), h / 2, -d / 2], steel)
      // The landing doors, slid open beside the opening, in their frame.
      cube(root, [ow / 2, oh, 0.05], [s * ow * 0.75, oh / 2, 0.03], steel)
      cube(root, [0.1, oh + 0.1, 0.08], [s * (ow / 2 + 0.05), (oh + 0.1) / 2, 0.075], panel)
    }
    cube(root, [ow + 0.2, 0.1, 0.08], [0, oh + 0.05, 0.075], panel)
    let object = Furniture.carried(dims, v.carry, yaw: v.angleDeg, miss: miss)
    object.position = v.fits ? [0, up / 2, -d / 2] : [0, up / 2 - 0.04, outsideZ]
    root.addChild(object)
    Furniture.shadow(root, footprint: [fw, fd], at: [0, v.fits ? 0 : -0.04, v.fits ? -d / 2 : outsideZ], dark: p.dark)
    let halfW = max(w / 2 + 0.1, fw / 2 + 0.05, ow * 1.0)
    let top = max(h, up) + 0.1
    return ([0, top / 2, (front - d) / 2], [halfW, top / 2, (front + d) / 2 + 0.05])
  }
}
