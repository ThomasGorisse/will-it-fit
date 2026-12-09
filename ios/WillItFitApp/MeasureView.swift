import SwiftUI
import Observation
import AVFoundation
import ARKit
import RealityKit
import RoomPlan
import WillItFitCore
import WillItFitAppModel

/// The camera permission, asked once and shared by Measure and Place.
enum CameraAccess {
  static func request() async -> Bool {
    let status = AVCaptureDevice.authorizationStatus(for: .video)
    return status == .notDetermined ? await AVCaptureDevice.requestAccess(for: .video) : status == .authorized
  }
}

@MainActor @Observable final class MeasurementController {
  var authorized = AVCaptureDevice.authorizationStatus(for: .video) == .authorized
  var permissionChecked = false
  var useTape = false
  /// The space being measured. A scanned door never fills a hallway; the tape only fills this space.
  var space: Space = .door
  /// What has been measured, kept apart from the camera session.
  var progress = MeasureProgress()
  var target: MeasureField = .doorWidth
  var message = String(localized: "Move slowly. Scan the doorway and the wall around it.")
  @ObservationIgnored weak var roomView: RoomCaptureView?
  @ObservationIgnored weak var tapeView: ARView?
  @ObservationIgnored var clearTapePoints: (() -> Void)?
  static var lidarSupported: Bool {
    #if targetEnvironment(simulator)
    false
    #else
    RoomCaptureSession.isSupported
    #endif
  }
  var offersRoomScan: Bool { MeasureField.offersRoomScan(space, lidar: Self.lidarSupported) }
  var tapeOnly: Bool { MeasureField.tapeOnly(space, lidar: Self.lidarSupported, prefersTape: useTape) }
  func requestCamera() async {
    authorized = await CameraAccess.request()
    permissionChecked = true
    // The system's permission alert interrupts the scene before any camera has started.
    progress.resume()
  }
  func finishRoom() {
    guard !progress.finishing, !progress.finished else { return }
    progress.beginFinishing(); message = String(localized: "Processing openings…")
    roomView?.captureSession.stop()
  }
  /// A new tape measurement: the points and the distance go.
  func resetTape() {
    clearTapePoints?()
    progress.measured(nil); message = String(localized: "Tap two endpoints on the same detected plane.")
  }
  /// Back from an interruption: the camera restarts, a finished measurement stays.
  func resume() {
    progress.resume(); message = startMessage
  }
  func restart() {
    progress.restart(); message = startMessage
  }
  private var startMessage: String {
    tapeOnly ? String(localized: "Tap two points on the same detected plane.") : String(localized: "Scan the doorway and the wall around it.")
  }
}

struct MeasureView: View {
  @Environment(AppState.self) private var state
  @Environment(\.scenePhase) private var scenePhase
  @Environment(\.dismiss) private var dismiss
  @State private var capture = MeasurementController()
  var body: some View {
    FeatureGate(feature: state.check.space == .door ? .doorTape : .hallTape) {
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
      capture.space = state.check.space
      #if !targetEnvironment(simulator)
      await capture.requestCamera()
      #endif
    }
    .onChange(of: scenePhase) { _, phase in
      if phase != .active { capture.progress.interrupt() }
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
    } else if targets.isEmpty {
      // Nothing here is measured with the camera (a car boot): no measurement is taken or applied.
      Button("Enter dimensions manually") { dismiss() }.buttonStyle(SecondaryAction())
    } else {
      if capture.offersRoomScan {
        Picker("Measurement method", selection: $capture.useTape) {
          Text("Room scan").tag(false); Text("2-point tape").tag(true)
        }.pickerStyle(.segmented).onChange(of: capture.useTape) { _, _ in capture.restart() }
      } else {
        // A hallway has no opening to scan: the tape measures each of its three sides.
        Text("2-point AR tape").font(.title2)
        if !MeasurementController.lidarSupported {
          Text("No LiDAR required. Move the camera to detect a wall or floor.").foregroundStyle(Ink.muted)
        }
      }
      if !capture.progress.cameraOn {
        Text("Camera paused.").font(.title2)
        // A distance measured before the interruption is still there to apply.
        if capture.tapeOnly { measuredDistance }
        Button("Resume measurement") { capture.resume() }.buttonStyle(PrimaryAction())
      } else if capture.tapeOnly {
        tapeContent
      } else {
        roomContent
      }
      Text(capture.message).font(.footnote).foregroundStyle(Ink.muted).accessibilityIdentifier("measurementStatus")
      Text("Measure the clear opening, not the frame. Confirm camera estimates with a physical tape before moving.")
        .font(.footnote).foregroundStyle(Ink.muted)
    }
  }
  private var targets: [MeasureField] { MeasureField.tape(of: state.check.space) }
  @ViewBuilder private var measuredDistance: some View {
    if let cm = capture.progress.distanceCm, targets.contains(capture.target) {
      Text(formatLength(cm, state.check.unit)).font(.largeTitle).monospacedDigit()
      Button("Use for \(capture.target.label.lowercased())") {
        state.check.setCm(capture.target, cm)
        capture.resetTape()
        capture.message = String(localized: "Applied to \(capture.target.label.lowercased()). Measure another side or return to Check.")
      }.buttonStyle(PrimaryAction())
    }
  }
  private var tapeContent: some View {
    VStack(alignment: .leading, spacing: 18) {
      Picker("Measure", selection: $capture.target) {
        ForEach(targets, id: \.self) { Text($0.label).tag($0) }
      }
        // Coming back from an interruption keeps the side being measured.
        .onAppear { if !targets.contains(capture.target) { capture.target = targets[0] } }
        .onChange(of: capture.target) { _, _ in capture.resetTape() }
      TapeCamera(controller: capture).id(capture.progress.cameraID)
        .frame(height: 360).clipShape(RoundedRectangle(cornerRadius: 12))
      measuredDistance
      Button("Reset points") { capture.resetTape() }.buttonStyle(SecondaryAction())
      Button("Done — return to Check") { dismiss() }.buttonStyle(SecondaryAction())
    }
  }
  private var roomContent: some View {
    VStack(alignment: .leading, spacing: 18) {
      RoomScanner(controller: capture).id(capture.progress.cameraID)
        .frame(height: 360).clipShape(RoundedRectangle(cornerRadius: 12))
      if !capture.progress.finished {
        Button(capture.progress.finishing ? "Processing…" : "Finish scan") { capture.finishRoom() }
          .buttonStyle(PrimaryAction()).disabled(capture.progress.finishing)
      }
      ForEach(Array(capture.progress.openings.enumerated()), id: \.element.id) { index, opening in
        Button("Use opening \(index + 1) · \(formatLength(opening.widthCm, state.check.unit)) × \(formatLength(opening.heightCm, state.check.unit))") {
          // A door or lift entrance takes an opening; a hallway never reaches this list.
          if state.check.useOpening(opening) { dismiss() }
        }.buttonStyle(SecondaryAction())
      }
      if capture.progress.finished {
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
    context.coordinator.scan = controller.progress.cameraID
    view.captureSession.delegate = context.coordinator
    view.captureSession.run(configuration: RoomCaptureSession.Configuration())
    return view
  }
  func updateUIView(_ uiView: RoomCaptureView, context: Context) {}
  static func dismantleUIView(_ view: RoomCaptureView, coordinator: Coordinator) {
    view.captureSession.delegate = nil
    view.captureSession.stop()
    view.captureSession.arSession.pause()
  }
  final class Coordinator: NSObject, RoomCaptureSessionDelegate {
    let controller: MeasurementController
    /// The scan this view runs. Its outcome, found openings or a failure, only ever ends that
    /// scan: `MeasureProgress.finish` refuses it once another scan has started.
    var scan = UUID()
    init(_ controller: MeasurementController) { self.controller = controller }
    func captureSession(_ session: RoomCaptureSession, didEndWith data: CapturedRoomData, error: Error?) {
      Task { @MainActor in
        let scan = self.scan
        if let error {
          if controller.progress.finish([], scan: scan) {
            controller.message = String(localized: "Scan stopped: \(error.localizedDescription). Try the 2-point tape.")
          }
          return
        }
        do {
          let room = try await RoomBuilder(options: [.beautifyObjects]).capturedRoom(from: data)
          // Doors and openings only: they measure an opening, never the hallway around them.
          let openings: [ScannedOpening] = (room.doors + room.openings).compactMap { surface in
            let w = surface.dimensions.x * 100, h = surface.dimensions.y * 100
            guard usableTapeCm(w) != nil, usableTapeCm(h) != nil else { return nil }
            return ScannedOpening(id: surface.identifier, widthCm: w, heightCm: h)
          }.sorted { $0.widthCm < $1.widthCm }
          if controller.progress.finish(openings, scan: scan) {
            controller.message = openings.isEmpty
              ? String(localized: "No usable door or opening found. Try a wider scan or use 2-point tape.")
              : String(localized: "Choose the opening you want to check.")
          }
        } catch {
          if controller.progress.finish([], scan: scan) {
            controller.message = String(localized: "Couldn’t process the scan. Use 2-point tape. \(error.localizedDescription)")
          }
        }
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
    controller.clearTapePoints = { [weak coordinator = context.coordinator] in coordinator?.clearPoints() }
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
    coordinator.controller.clearTapePoints = nil
  }
  final class Coordinator: NSObject, ARSessionDelegate {
    let controller: MeasurementController
    weak var view: ARView?
    var first: (point: SIMD3<Float>, plane: TapePlane)?
    var anchors: [AnchorEntity] = []
    var visible = true
    init(_ controller: MeasurementController) { self.controller = controller }
    /// Forgets the points of this session. A distance already measured belongs to the controller
    /// and outlives the session.
    @MainActor func clearPoints() {
      anchors.forEach { $0.removeFromParent() }; anchors = []; first = nil
    }
    @MainActor @objc func tap(_ gesture: UITapGestureRecognizer) {
      guard let view else { return }
      if controller.progress.distanceCm != nil { controller.resetTape() }
      let hits = view.raycast(from: gesture.location(in: view), allowing: .existingPlaneGeometry, alignment: .any)
      guard let hit = hits.first, let plane = hit.anchor as? ARPlaneAnchor else {
        controller.message = String(localized: "No plane here yet. Move slowly, then tap the wall or floor."); return
      }
      let column = hit.worldTransform.columns.3
      let point = SIMD3<Float>(column.x, column.y, column.z)
      // ARPlaneAnchor's local Y is the surface normal, also for vertical planes.
      let normal = plane.transform.columns.1
      let surface = TapePlane(point: point, normal: [normal.x, normal.y, normal.z])
      if let first, !first.plane.isCoplanar(with: surface) {
        controller.message = String(localized: "Use two points on the same plane. Reset to choose a new surface."); return
      }
      if let first {
        let cm = tapeCm(TapePoint(x: first.point.x, y: first.point.y, z: first.point.z), TapePoint(x: point.x, y: point.y, z: point.z))
        guard let usable = usableTapeCm(cm) else {
          controller.message = String(localized: "Choose endpoints between 1 and 1000 cm apart."); return
        }
        controller.progress.measured(usable)
        controller.message = String(localized: "Check the endpoints, then apply this measurement.")
        let delta = point - first.point
        let line = ModelEntity(mesh: .generateBox(size: [0.004, 0.004, simd_length(delta)]),
          materials: [UnlitMaterial(color: Ink.measurementMarker)])
        let anchor = AnchorEntity(world: (first.point + point) / 2)
        anchor.addChild(line)
        line.orientation = simd_quatf(from: [0, 0, 1], to: simd_normalize(delta))
        view.scene.addAnchor(anchor); anchors.append(anchor)
      } else {
        first = (point, surface)
        controller.message = String(localized: "First point set. Tap the other end on the same plane.")
      }
      let anchor = AnchorEntity(world: point)
      anchor.addChild(ModelEntity(mesh: .generateSphere(radius: 0.009), materials: [UnlitMaterial(color: Ink.measurementMarker)]))
      view.scene.addAnchor(anchor); anchors.append(anchor)
    }
    func session(_ session: ARSession, didFailWithError error: Error) {
      Task { @MainActor in
        guard visible else { return }
        clearPoints(); controller.message = String(localized: "Camera tracking failed. \(error.localizedDescription)")
      }
    }
    func sessionWasInterrupted(_ session: ARSession) {
      Task { @MainActor in
        guard visible else { return }
        clearPoints(); controller.message = String(localized: "Camera interrupted. Return to Check and reopen Measure.")
      }
    }
  }
}
#endif
