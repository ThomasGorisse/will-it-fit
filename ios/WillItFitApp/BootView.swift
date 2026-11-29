import SwiftUI
import RealityKit
import WillItFitCore
import WillItFitAppModel

struct BootView: View {
  @Environment(AppState.self) private var state
  @State private var snapshot = BootSnapshot()
  @State private var share: ShareImage?
  @State private var status: String?
  var body: some View {
    FeatureGate(feature: .boot) {
      Page {
        Eyebrow(text: "03 / A different perspective")
        CarPicker()
        if let object = state.check.object {
          BootScene(object: object, car: state.check.car, snapshot: snapshot)
            .frame(height: 340).clipShape(RoundedRectangle(cornerRadius: 12))
            .accessibilityLabel("3D boot with object in its recommended orientation. Drag to orbit, pinch to zoom.")
          Text("Drag to orbit · Pinch to zoom").font(.caption).foregroundStyle(Ink.muted)
          let v = checkCarBoot(object, state.check.car.boot)
          VerdictView(verdict: VerdictPresentation(fits: v.fits, marginCm: v.marginCm, carry: v.carry,
            detail: v.carry.title + (v.rearSeatsDown ? " · Rear seats folded" : "") + (v.diagonal ? " · Floor diagonal" : "")))
          HStack(spacing: 28) {
            Button { capture(save: true) } label: { Label("Save", systemImage: "arrow.down.to.line") }
            Button { capture(save: false) } label: { Label("Share", systemImage: "square.and.arrow.up") }
          }
          if let status { Text(status).font(.footnote) }
          Text("Vermilion is your object; graphite is the boot. Rectangular approximation, positioned using the core’s best carry and floor angle. Check the opening, wheel arches and trim in person.")
            .font(.footnote).foregroundStyle(Ink.muted)
        }
      }
    }
    .navigationTitle("3D Boot").navigationBarTitleDisplayMode(.inline)
    .sheet(item: $share) { item in
      ActivitySheet(items: [item.image] + (state.check.sellerURL.map { [$0 as Any] } ?? []))
    }
  }
  private func capture(save: Bool) {
    snapshot.view?.snapshot(saveToHDR: false) { image in
      Task { @MainActor in
        guard let image else { status = "Couldn’t capture this view. Try again."; return }
        if save {
          do {
            let directory = FileManager.default.urls(for: .documentDirectory, in: .userDomainMask)[0]
            let url = directory.appendingPathComponent("Will-It-Fit-\(UUID().uuidString).png")
            guard let data = image.pngData() else { return }
            try data.write(to: url)
            status = "Saved in Files → Will It Fit."
          } catch { status = "Couldn’t save. \(error.localizedDescription)" }
        } else { share = ShareImage(image: image) }
      }
    }
  }
}
private struct ShareImage: Identifiable { let id = UUID(); let image: UIImage }
private struct ActivitySheet: UIViewControllerRepresentable {
  let items: [Any]
  func makeUIViewController(context: Context) -> UIActivityViewController {
    UIActivityViewController(activityItems: items, applicationActivities: nil)
  }
  func updateUIViewController(_ uiViewController: UIActivityViewController, context: Context) {}
}
@MainActor final class BootSnapshot { weak var view: ARView? }

struct BootScene: UIViewRepresentable {
  let object: Dimensions
  let car: BootPreset
  let snapshot: BootSnapshot
  @Environment(\.colorScheme) private var colorScheme
  func makeCoordinator() -> Coordinator { Coordinator() }
  func makeUIView(context: Context) -> ARView {
    let view = ARView(frame: .zero, cameraMode: .nonAR, automaticallyConfigureSession: false)
    snapshot.view = view
    context.coordinator.view = view
    let pan = UIPanGestureRecognizer(target: context.coordinator, action: #selector(Coordinator.pan(_:)))
    let pinch = UIPinchGestureRecognizer(target: context.coordinator, action: #selector(Coordinator.pinch(_:)))
    view.addGestureRecognizer(pan); view.addGestureRecognizer(pinch)
    return view
  }
  func updateUIView(_ view: ARView, context: Context) {
    snapshot.view = view
    context.coordinator.render(object: object, car: car, dark: colorScheme == .dark)
  }
  final class Coordinator: NSObject {
    weak var view: ARView?
    var camera = PerspectiveCamera()
    var yaw: Float = 0.6
    var elevation: Float = 0.42
    var distance: Float = 3.6
    var center = SIMD3<Float>(0, 0.4, 0)
    var lastObject: Dimensions?
    var lastCar: BootPreset?
    var lastDark: Bool?
    func render(object: Dimensions, car: BootPreset, dark: Bool) {
      guard let view, lastObject != object || lastCar != car || lastDark != dark else { return }
      lastObject = object; lastCar = car; lastDark = dark
      view.scene.anchors.removeAll()
      view.environment.background = .color(Ink.ui(dark ? 0x15171A : 0xE9E6DE))
      let anchor = AnchorEntity(world: .zero)
      let verdict = checkCarBoot(object, car.boot)
      let boot = car.boot.forVerdict(verdict)
      let w = boot.widthCm / 100, h = boot.heightCm / 100, l = boot.lengthCm / 100
      center = [0, h * 0.45, 0]
      distance = max(2.2, max(l, w) * 2.2)
      let graphite = Ink.ui(dark ? 0x9FA3AB : 0x55585F)
      func box(_ size: SIMD3<Float>, _ position: SIMD3<Float>, _ color: UIColor) -> ModelEntity {
        let entity = ModelEntity(mesh: .generateBox(size: size), materials: [SimpleMaterial(color: color, roughness: 0.85, isMetallic: false)])
        entity.position = position
        anchor.addChild(entity)
        return entity
      }
      _ = box([w, 0.012, l], [0, -0.012, 0], graphite.withAlphaComponent(0.4))
      // Architectural outline: eight corners with open walls so the load remains visible.
      for x in [-w / 2, w / 2] {
        for z in [-l / 2, l / 2] { _ = box([0.012, h, 0.012], [x, h / 2, z], graphite) }
        _ = box([0.012, 0.012, l], [x, h, 0], graphite)
      }
      for z in [-l / 2, l / 2] { _ = box([w, 0.012, 0.012], [0, h, z], graphite) }
      let ow = boot.openingWidthCm / 100, oh = boot.openingHeightCm / 100
      for x in [-ow / 2, ow / 2] { _ = box([0.02, oh, 0.02], [x, oh / 2, l / 2 + 0.015], graphite) }
      _ = box([ow, 0.02, 0.02], [0, oh, l / 2 + 0.015], graphite)
      let across = object.side(verdict.carry.across) / 100
      let up = object.side(verdict.carry.up) / 100
      let along = object.side(verdict.carry.along) / 100
      let load = box([across, up, along], [0, up / 2, 0], Ink.ui(dark ? 0xF97316 : 0xEA580C))
      load.orientation = simd_quatf(angle: -verdict.angleDeg * .pi / 180, axis: [0, 1, 0])
      let light = DirectionalLight()
      light.light.intensity = 2000
      light.look(at: .zero, from: [2, 4, 3], relativeTo: nil)
      anchor.addChild(light)
      camera = PerspectiveCamera()
      camera.camera.fieldOfViewInDegrees = 45
      anchor.addChild(camera)
      view.scene.addAnchor(anchor)
      updateCamera()
    }
    func updateCamera() {
      let position = center + SIMD3<Float>(distance * cos(elevation) * sin(yaw), distance * sin(elevation), distance * cos(elevation) * cos(yaw))
      camera.look(at: center, from: position, relativeTo: nil)
    }
    @objc func pan(_ gesture: UIPanGestureRecognizer) {
      let delta = gesture.translation(in: gesture.view)
      yaw -= Float(delta.x) * 0.009
      elevation = min(1.3, max(0.05, elevation + Float(delta.y) * 0.006))
      gesture.setTranslation(.zero, in: gesture.view)
      updateCamera()
    }
    @objc func pinch(_ gesture: UIPinchGestureRecognizer) {
      distance = min(12, max(0.8, distance / Float(gesture.scale)))
      gesture.scale = 1
      updateCamera()
    }
  }
}
