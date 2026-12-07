import SwiftUI
import Observation
import AVFoundation
import ARKit
import RealityKit
import RoomPlan
import WillItFitCore
import WillItFitAppModel

struct ScannedOpening: Identifiable {
  let id: UUID
  let widthCm: Float
  let heightCm: Float
}
@MainActor @Observable final class MeasurementController {
  var authorized = AVCaptureDevice.authorizationStatus(for: .video) == .authorized
  var permissionChecked = false
  var useTape = false
  var active = true
  var restartID = UUID()
  var finishing = false
  var finished = false
  var openings: [ScannedOpening] = []
  var distanceCm: Float?
  var target: MeasureField = .doorWidth
  var message = String(localized: "Move slowly. Scan the doorway and the wall around it.")
  @ObservationIgnored weak var roomView: RoomCaptureView?
  @ObservationIgnored weak var tapeView: ARView?
  @ObservationIgnored var resetTape: (() -> Void)?
  static var lidarSupported: Bool {
    #if targetEnvironment(simulator)
    false
    #else
    RoomCaptureSession.isSupported
    #endif
  }
  func requestCamera() async {
    let status = AVCaptureDevice.authorizationStatus(for: .video)
    if status == .notDetermined { authorized = await AVCaptureDevice.requestAccess(for: .video) }
    else { authorized = status == .authorized }
    permissionChecked = true
  }
  func finishRoom() {
    guard !finishing else { return }
    finishing = true; message = String(localized: "Processing openings…")
    roomView?.captureSession.stop()
  }
  func restart() {
    openings = []; distanceCm = nil; finished = false; finishing = false
    active = true; restartID = UUID()
    message = useTape || !Self.lidarSupported ? String(localized: "Tap two points on the same detected plane.") : String(localized: "Scan the doorway and the wall around it.")
  }
}

struct MeasureView: View {
  @Environment(AppState.self) private var state
  @Environment(\.scenePhase) private var scenePhase
  @Environment(\.dismiss) private var dismiss
  @State private var capture = MeasurementController()
  var body: some View {
    FeatureGate(feature: state.check.space == .hall ? .hallTape : .doorTape) {
      Page {
        Eyebrow(text: "04 / Measure the opening")
        #if targetEnvironment(simulator)
        Text("A camera needs a real device.").font(.largeTitle.weight(.semibold))
        Text("AR tape needs an iPhone or iPad with a camera and ARKit. Room scanning also needs LiDAR. Enter dimensions manually on this simulator.")
          .foregroundStyle(Ink.muted)
        Button("Back to manual dimensions") { dismiss() }.buttonStyle(PrimaryAction())
        #else
        cameraContent
        #endif
      }
    }
    .navigationTitle("Measure").navigationBarTitleDisplayMode(.inline)
    .task {
      #if !targetEnvironment(simulator)
      await capture.requestCamera()
      #endif
    }
    .onChange(of: scenePhase) { _, phase in
      if phase != .active { capture.active = false }
    }
  }
  #if !targetEnvironment(simulator)
  @ViewBuilder private var cameraContent: some View {
    if !capture.permissionChecked { ProgressView("Checking camera permission…") }
    else if !capture.authorized {
      Text("Allow camera access to measure.").font(.title2)
      Link("Open Settings", destination: URL(string: UIApplication.openSettingsURLString)!).foregroundStyle(Ink.foreground)
      Text("You can still enter dimensions manually.").foregroundStyle(Ink.muted)
    } else if !ARWorldTrackingConfiguration.isSupported {
      Text("AR measurement needs a device with a supported camera.").font(.title2)
      Button("Enter dimensions manually") { dismiss() }.buttonStyle(SecondaryAction())
    } else {
      if MeasurementController.lidarSupported {
        Picker("Measurement method", selection: $capture.useTape) {
          Text("Room scan").tag(false); Text("2-point tape").tag(true)
        }.pickerStyle(.segmented).onChange(of: capture.useTape) { _, _ in capture.restart() }
      } else {
        Text("2-point AR tape").font(.title2)
        Text("No LiDAR required. Move the camera to detect a wall or floor.").foregroundStyle(Ink.muted)
      }
      if !capture.active {
        Text("Camera paused.").font(.title2)
        Button("Resume measurement") { capture.restart() }.buttonStyle(PrimaryAction())
      } else if capture.useTape || !MeasurementController.lidarSupported {
        tapeContent
      } else {
        roomContent
      }
      Text(capture.message).font(.footnote).foregroundStyle(Ink.muted).accessibilityIdentifier("measurementStatus")
      Text("Measure the clear opening, not the frame. Confirm camera estimates with a physical tape before moving.")
        .font(.footnote).foregroundStyle(Ink.muted)
    }
  }
  private var targets: [MeasureField] {
    state.check.space == .hall ? [.hallWidth, .hallTurn, .hallHeight] : [.doorWidth, .doorHeight]
  }
  private var tapeContent: some View {
    VStack(alignment: .leading, spacing: 18) {
      Picker("Measure", selection: $capture.target) {
        ForEach(targets, id: \.self) { Text($0.label).tag($0) }
      }.onAppear { capture.target = targets[0] }
        .onChange(of: capture.target) { _, _ in capture.resetTape?() }
      TapeCamera(controller: capture).id(capture.restartID)
        .frame(height: 360).clipShape(RoundedRectangle(cornerRadius: 12))
      if let cm = capture.distanceCm {
        Text(formatLength(cm, state.check.unit)).font(.largeTitle).monospacedDigit()
        Button("Use for \(capture.target.label.lowercased())") {
          state.check.setCm(capture.target, cm)
          capture.message = String(localized: "Applied to \(capture.target.label.lowercased()). Measure another side or return to Check.")
          capture.resetTape?()
        }.buttonStyle(PrimaryAction())
      }
      Button("Reset points") { capture.resetTape?() }.buttonStyle(SecondaryAction())
      Button("Done — return to Check") { dismiss() }.buttonStyle(SecondaryAction())
    }
  }
  private var roomContent: some View {
    VStack(alignment: .leading, spacing: 18) {
      RoomScanner(controller: capture).id(capture.restartID)
        .frame(height: 360).clipShape(RoundedRectangle(cornerRadius: 12))
      if !capture.finished {
        Button(capture.finishing ? "Processing…" : "Finish scan") { capture.finishRoom() }
          .buttonStyle(PrimaryAction()).disabled(capture.finishing)
      }
      ForEach(Array(capture.openings.enumerated()), id: \.element.id) { index, opening in
        Button("Use opening \(index + 1) · \(formatLength(opening.widthCm, state.check.unit)) × \(formatLength(opening.heightCm, state.check.unit))") {
          if state.check.space == .hall {
            state.check.setCm(.hallWidth, opening.widthCm)
            state.check.setCm(.hallHeight, opening.heightCm)
          } else {
            state.check.setCm(.doorWidth, opening.widthCm)
            state.check.setCm(.doorHeight, opening.heightCm)
          }
          dismiss()
        }.buttonStyle(SecondaryAction())
      }
      if state.check.space == .hall {
        Text("For a hallway, this fills the entrance width and clear height only. Measure the width after the turn separately.")
          .font(.footnote).foregroundStyle(Ink.muted)
      }
      if capture.finished {
        Button("Scan again") { capture.restart() }.buttonStyle(SecondaryAction())
        Button("Use 2-point tape") { capture.useTape = true; capture.restart() }.buttonStyle(SecondaryAction())
      }
    }
  }
  #endif
}

#if !targetEnvironment(simulator)
struct RoomScanner: UIViewRepresentable {
  let controller: MeasurementController
  func makeCoordinator() -> Coordinator { Coordinator(controller) }
  func makeUIView(context: Context) -> RoomCaptureView {
    let view = RoomCaptureView(frame: .zero)
    controller.roomView = view
    view.captureSession.delegate = context.coordinator
    view.captureSession.run(configuration: RoomCaptureSession.Configuration())
    return view
  }
  func updateUIView(_ uiView: RoomCaptureView, context: Context) {}
  static func dismantleUIView(_ view: RoomCaptureView, coordinator: Coordinator) {
    coordinator.visible = false
    view.captureSession.delegate = nil
    view.captureSession.stop()
    view.captureSession.arSession.pause()
  }
  final class Coordinator: NSObject, RoomCaptureSessionDelegate {
    let controller: MeasurementController
    var visible = true
    init(_ controller: MeasurementController) { self.controller = controller }
    func captureSession(_ session: RoomCaptureSession, didEndWith data: CapturedRoomData, error: Error?) {
      Task { @MainActor in
        guard visible else { return }
        if let error {
          controller.message = String(localized: "Scan stopped: \(error.localizedDescription). Try the 2-point tape.")
          controller.finishing = false; controller.finished = true
          return
        }
        do {
          let room = try await RoomBuilder(options: [.beautifyObjects]).capturedRoom(from: data)
          guard visible else { return }
          controller.openings = (room.doors + room.openings).compactMap { surface in
            let w = surface.dimensions.x * 100, h = surface.dimensions.y * 100
            guard usableTapeCm(w) != nil, usableTapeCm(h) != nil else { return nil }
            return ScannedOpening(id: surface.identifier, widthCm: w, heightCm: h)
          }.sorted { $0.widthCm < $1.widthCm }
          controller.message = controller.openings.isEmpty
            ? String(localized: "No usable door or opening found. Try a wider scan or use 2-point tape.")
            : String(localized: "Choose the opening you want to check.")
        } catch { controller.message = String(localized: "Couldn’t process the scan. Use 2-point tape. \(error.localizedDescription)") }
        controller.finishing = false; controller.finished = true
      }
    }
  }
}

struct TapeCamera: UIViewRepresentable {
  let controller: MeasurementController
  func makeCoordinator() -> Coordinator { Coordinator(controller) }
  func makeUIView(context: Context) -> ARView {
    let view = ARView(frame: .zero, cameraMode: .ar, automaticallyConfigureSession: false)
    controller.tapeView = view
    context.coordinator.view = view
    controller.resetTape = { [weak coordinator = context.coordinator] in coordinator?.reset() }
    let configuration = ARWorldTrackingConfiguration()
    configuration.planeDetection = [.horizontal, .vertical]
    view.session.delegate = context.coordinator
    view.session.run(configuration)
    view.addGestureRecognizer(UITapGestureRecognizer(target: context.coordinator, action: #selector(Coordinator.tap(_:))))
    let coaching = ARCoachingOverlayView()
    coaching.session = view.session; coaching.goal = .anyPlane
    coaching.activatesAutomatically = true; coaching.translatesAutoresizingMaskIntoConstraints = false
    view.addSubview(coaching)
    NSLayoutConstraint.activate([coaching.leadingAnchor.constraint(equalTo: view.leadingAnchor),
      coaching.trailingAnchor.constraint(equalTo: view.trailingAnchor), coaching.topAnchor.constraint(equalTo: view.topAnchor),
      coaching.bottomAnchor.constraint(equalTo: view.bottomAnchor)])
    controller.message = String(localized: "Move the camera to detect a plane, then tap two endpoints on it.")
    return view
  }
  func updateUIView(_ uiView: ARView, context: Context) {}
  static func dismantleUIView(_ view: ARView, coordinator: Coordinator) {
    coordinator.visible = false
    view.session.delegate = nil
    view.session.pause()
    coordinator.controller.resetTape = nil
  }
  final class Coordinator: NSObject, ARSessionDelegate {
    let controller: MeasurementController
    weak var view: ARView?
    var first: (point: SIMD3<Float>, plane: UUID)?
    var anchors: [AnchorEntity] = []
    var visible = true
    init(_ controller: MeasurementController) { self.controller = controller }
    @MainActor func reset() {
      anchors.forEach { $0.removeFromParent() }; anchors = []; first = nil
      controller.distanceCm = nil; controller.message = String(localized: "Tap two endpoints on the same detected plane.")
    }
    @MainActor @objc func tap(_ gesture: UITapGestureRecognizer) {
      guard let view else { return }
      if controller.distanceCm != nil { reset() }
      let hits = view.raycast(from: gesture.location(in: view), allowing: .existingPlaneGeometry, alignment: .any)
      guard let hit = hits.first, let plane = hit.anchor as? ARPlaneAnchor else {
        controller.message = String(localized: "No plane here yet. Move slowly, then tap the wall or floor."); return
      }
      let column = hit.worldTransform.columns.3
      let point = SIMD3<Float>(column.x, column.y, column.z)
      if let first, first.plane != plane.identifier {
        controller.message = String(localized: "Use two points on the same plane. Reset to choose a new surface."); return
      }
      if let first {
        let cm = tapeCm(TapePoint(x: first.point.x, y: first.point.y, z: first.point.z), TapePoint(x: point.x, y: point.y, z: point.z))
        guard let usable = usableTapeCm(cm) else {
          controller.message = String(localized: "Choose endpoints between 1 and 1000 cm apart."); return
        }
        controller.distanceCm = usable
        controller.message = String(localized: "Check the endpoints, then apply this measurement.")
        let delta = point - first.point
        let line = ModelEntity(mesh: .generateBox(size: [0.004, 0.004, simd_length(delta)]),
          materials: [UnlitMaterial(color: Ink.measurementMarker)])
        let anchor = AnchorEntity(world: (first.point + point) / 2)
        anchor.addChild(line)
        line.orientation = simd_quatf(from: [0, 0, 1], to: simd_normalize(delta))
        view.scene.addAnchor(anchor); anchors.append(anchor)
      } else {
        first = (point, plane.identifier)
        controller.message = String(localized: "First point set. Tap the other end on the same plane.")
      }
      let anchor = AnchorEntity(world: point)
      anchor.addChild(ModelEntity(mesh: .generateSphere(radius: 0.009), materials: [UnlitMaterial(color: Ink.measurementMarker)]))
      view.scene.addAnchor(anchor); anchors.append(anchor)
    }
    func session(_ session: ARSession, didFailWithError error: Error) {
      Task { @MainActor in
        guard visible else { return }
        reset(); controller.message = String(localized: "Camera tracking failed. \(error.localizedDescription)")
      }
    }
    func sessionWasInterrupted(_ session: ARSession) {
      Task { @MainActor in
        guard visible else { return }
        reset(); controller.message = String(localized: "Camera interrupted. Return to Check and reopen Measure.")
      }
    }
  }
}
#endif
