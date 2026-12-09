import SwiftUI
import ARKit
import RealityKit
import WillItFitCore
import WillItFitAppModel

/// Android's "Try it in your room": the object at its real size on the floor, through the camera.
/// Tap the floor to place it, drag to move it, twist to turn it. Recenter brings it back in front
/// of you; Photo shares the view with the sizes written under it.
struct PlaceView: View {
  @Environment(AppState.self) private var state
  @Environment(\.dismiss) private var dismiss
  @StateObject private var place = PlaceHandle()
  @State private var share: ShareImage?
  var body: some View {
    Group {
      #if targetEnvironment(simulator)
      Page {
        Eyebrow(text: "In your room")
        Text("A camera needs a real device.").font(.largeTitle.weight(.semibold))
        Text("Placing the object in your room uses the camera and ARKit on an iPhone or iPad. The 3D check works here.")
          .foregroundStyle(Ink.muted)
        Button("Back to the check") { dismiss() }.buttonStyle(PrimaryAction())
      }
      #else
      if let object = state.check.object, ARWorldTrackingConfiguration.isSupported {
        if !place.permissionChecked {
          Page { ProgressView("Checking camera permission…") }
        } else if !place.authorized {
          // Same guard as Measure: a refused camera gets a way to Settings, not a black screen.
          Page {
            Text("Allow camera access to measure.").font(.title2)
            Link("Open Settings", destination: URL(string: UIApplication.openSettingsURLString)!).foregroundStyle(Ink.foreground)
            Button("Back to the check") { dismiss() }.buttonStyle(SecondaryAction())
          }
        } else if let failure = place.failure {
          Page {
            Text(verbatim: failure).font(.title2)
            Button("Back to the check") { dismiss() }.buttonStyle(PrimaryAction())
          }
        } else {
          ZStack(alignment: .bottom) {
            PlaceARView(object: object, handle: place).ignoresSafeArea()
            VStack(spacing: 12) {
              Text(place.placed ? "\(state.check.name) · \(formatDimensions(object, state.check.unit))"
                   : String(localized: "Point at the floor, then tap where it goes."))
                .font(.subheadline.weight(.semibold)).monospacedDigit()
                .padding(.horizontal, 14).padding(.vertical, 9)
                .background(Color.black.opacity(0.55), in: Capsule()).foregroundStyle(.white)
              HStack(spacing: 12) {
                Button { place.recenter() } label: { Label("Recenter", systemImage: "scope") }
                  .disabled(!place.placed)
                Button { Task { await photo(object) } } label: { Label("Photo", systemImage: "camera") }
                  .disabled(!place.placed)
              }
              .buttonStyle(SecondaryAction())
            }
            .padding(.bottom, 28)
          }
        }
      } else {
        Page {
          Text("AR isn’t available on this device.").font(.title.weight(.semibold))
          Button("Back to the check") { dismiss() }.buttonStyle(PrimaryAction())
        }
      }
      #endif
    }
    .navigationTitle("In your room").navigationBarTitleDisplayMode(.inline)
    .sheet(item: $share) { item in ActivitySheet(items: [item.image]) }
    .task {
      #if !targetEnvironment(simulator)
      await place.requestCamera()
      #endif
    }
  }

  private func photo(_ object: Dimensions) async {
    guard let image = await place.snapshot() else { return }
    let caption = "\(state.check.name) · \(formatDimensions(object, state.check.unit))"
    let renderer = UIGraphicsImageRenderer(size: image.size)
    let captioned = renderer.image { _ in
      image.draw(at: .zero)
      let band = CGRect(x: 0, y: image.size.height - 120, width: image.size.width, height: 120)
      UIColor(white: 0, alpha: 0.55).setFill(); UIRectFill(band)
      let attrs: [NSAttributedString.Key: Any] = [
        .font: UIFont.systemFont(ofSize: 44, weight: .semibold), .foregroundColor: UIColor.white]
      (caption as NSString).draw(at: CGPoint(x: 40, y: band.minY + 34), withAttributes: attrs)
    }
    share = ShareImage(image: captioned)
  }
}

@MainActor final class PlaceHandle: ObservableObject {
  weak var view: ARView?
  private(set) var object: ModelEntity?
  private var pendingPlacement: simd_float4x4?
  var anchor: AnchorEntity?
  @Published var placed = false
  @Published var authorized = false
  @Published var permissionChecked = false
  /// Set when the AR session stops for good; the screen says so instead of staying black.
  @Published var failure: String?
  func requestCamera() async {
    authorized = await CameraAccess.request()
    permissionChecked = true
  }
  func failed(_ error: Error) {
    pendingPlacement = nil
    placed = false
    // Access taken away while the screen was open: back to the way to Settings.
    if (error as? ARError)?.code == .cameraUnauthorized { authorized = false }
    else { failure = String(localized: "Camera tracking failed. \(error.localizedDescription)") }
  }
  func place(at transform: simd_float4x4) {
    guard let view else { return }
    guard let object else {
      // The hit already belongs to this AR session. Keep the latest tap while USDZ loads.
      pendingPlacement = transform
      return
    }
    pendingPlacement = nil
    anchor?.removeFromParent()
    let anchor = AnchorEntity(world: transform)
    anchor.addChild(object)
    object.position = .zero
    view.scene.addAnchor(anchor)
    self.anchor = anchor
    placed = true
  }
  func loaded(_ object: ModelEntity) {
    self.object = object
    if let pendingPlacement { place(at: pendingPlacement) }
  }
  func detach() {
    pendingPlacement = nil
    anchor?.removeFromParent(); anchor = nil
    object = nil; view = nil
  }
  func recenter() {
    guard let view, let result = view.raycast(from: CGPoint(x: view.bounds.midX, y: view.bounds.midY),
      allowing: .estimatedPlane, alignment: .horizontal).first else { return }
    place(at: result.worldTransform)
  }
  func snapshot() async -> UIImage? {
    guard let view else { return nil }
    return await withCheckedContinuation { continuation in
      view.snapshot(saveToHDR: false) { continuation.resume(returning: $0) }
    }
  }
}

private struct PlaceARView: UIViewRepresentable {
  let object: Dimensions
  let handle: PlaceHandle
  func makeCoordinator() -> Coordinator { Coordinator(handle: handle) }
  func makeUIView(context: Context) -> ARView {
    let view = ARView(frame: .zero, cameraMode: .ar, automaticallyConfigureSession: false)
    let config = ARWorldTrackingConfiguration()
    config.planeDetection = [.horizontal]
    config.environmentTexturing = .automatic
    if ARWorldTrackingConfiguration.supportsSceneReconstruction(.mesh) {
      config.sceneReconstruction = .mesh
      view.environment.sceneUnderstanding.options.insert(.occlusion)
    }
    view.session.delegate = context.coordinator
    view.session.run(config)
    let coaching = ARCoachingOverlayView()
    coaching.session = view.session
    coaching.goal = .horizontalPlane
    coaching.activatesAutomatically = true
    coaching.translatesAutoresizingMaskIntoConstraints = false
    view.addSubview(coaching)
    NSLayoutConstraint.activate([
      coaching.leadingAnchor.constraint(equalTo: view.leadingAnchor),
      coaching.trailingAnchor.constraint(equalTo: view.trailingAnchor),
      coaching.topAnchor.constraint(equalTo: view.topAnchor),
      coaching.bottomAnchor.constraint(equalTo: view.bottomAnchor)])
    handle.view = view
    // Furniture's shared cache is filled asynchronously for both the stage and AR placement.
    context.coordinator.loading = Task { @MainActor [weak coordinator = context.coordinator, weak view] in
      await Furniture.prepare(object)
      guard !Task.isCancelled, let coordinator, coordinator.visible, let view,
        coordinator.handle.view === view else { return }
      let model = Self.model(object)
      view.installGestures([.translation, .rotation], for: model)
      coordinator.handle.loaded(model)
    }
    view.addGestureRecognizer(UITapGestureRecognizer(target: context.coordinator, action: #selector(Coordinator.tap(_:))))
    return view
  }
  func updateUIView(_ view: ARView, context: Context) {}
  static func dismantleUIView(_ view: ARView, coordinator: Coordinator) {
    coordinator.visible = false
    coordinator.loading?.cancel()
    // A newer Place view may already own the handle: only detach the one this view set up.
    if coordinator.handle.view === view { coordinator.handle.detach() }
    view.session.delegate = nil
    view.session.pause()
  }

  /// The object at its real size, with a collision box for the move and turn gestures.
  @MainActor static func model(_ dims: Dimensions) -> ModelEntity {
    let w = dims.widthCm / 100, h = dims.heightCm / 100, d = dims.depthCm / 100
    let holder = ModelEntity()
    holder.addChild(Furniture.entity(dims))
    holder.collision = CollisionComponent(shapes: [ShapeResource.generateBox(size: [w, h, d]).offsetBy(translation: [0, h / 2, 0])])
    return holder
  }

  final class Coordinator: NSObject, ARSessionDelegate {
    let handle: PlaceHandle
    var loading: Task<Void, Never>?
    var visible = true
    init(handle: PlaceHandle) { self.handle = handle }
    func session(_ session: ARSession, didFailWithError error: Error) {
      Task { @MainActor in
        guard visible else { return }
        handle.failed(error)
      }
    }
    @MainActor @objc func tap(_ g: UITapGestureRecognizer) {
      guard let view = handle.view else { return }
      let point = g.location(in: view)
      // A tap on the object itself belongs to the move gesture.
      if handle.placed, view.entity(at: point) != nil { return }
      guard let result = view.raycast(from: point, allowing: .estimatedPlane, alignment: .horizontal).first else { return }
      handle.place(at: result.worldTransform)
    }
  }
}
