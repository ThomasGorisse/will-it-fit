import Foundation
import WillItFitCore

/// A door or an opening found by a room scan.
public struct ScannedOpening: Identifiable, Equatable, Sendable {
  public let id: UUID
  public let widthCm: Float
  public let heightCm: Float
  public init(id: UUID = UUID(), widthCm: Float, heightCm: Float) {
    self.id = id; self.widthCm = widthCm; self.heightCm = heightCm
  }
}

extension MeasureField {
  /// The two sides a scanned door or opening may fill. Only a space that is itself an opening has
  /// them (a door, a lift entrance). A hallway is walls and a ceiling: a door found beside it says
  /// nothing about its width, its turn or its height, so it takes none.
  public static func opening(of space: Space) -> (width: MeasureField, height: MeasureField)? {
    switch space {
    case .door: return (.doorWidth, .doorHeight)
    case .lift: return (.liftDoorWidth, .liftDoorHeight)
    case .hall, .boot: return nil
    }
  }
}

extension CheckViewModel {
  /// Applies a scanned opening to the current space. Returns false, and changes nothing, when the
  /// space is not an opening or when a side is unusable.
  @discardableResult public mutating func useOpening(_ opening: ScannedOpening) -> Bool {
    guard let fields = MeasureField.opening(of: space),
      usableTapeCm(opening.widthCm) != nil, usableTapeCm(opening.heightCm) != nil else { return false }
    setCm(fields.width, opening.widthCm); setCm(fields.height, opening.heightCm)
    return true
  }
}

/// What a camera measurement has produced so far, kept apart from the camera session: losing the
/// camera (lock screen, phone call, app switch) never takes a finished result away. Only
/// `restart()` or a new measurement does.
public struct MeasureProgress: Equatable, Sendable {
  /// False while the camera is lost and the screen offers to resume.
  public private(set) var cameraOn = true
  /// Changes each time a new camera session must start.
  public private(set) var cameraID = UUID()
  public private(set) var finishing = false
  /// A room scan has ended, with or without openings.
  public private(set) var finished = false
  public private(set) var openings: [ScannedOpening] = []
  /// A distance fully measured with the tape, waiting to be applied.
  public private(set) var distanceCm: Float?
  public init() {}

  public mutating func beginFinishing() { if !finished { finishing = true } }
  public mutating func finish(_ openings: [ScannedOpening]) {
    self.openings = openings; finishing = false; finished = true
  }
  public mutating func measured(_ cm: Float?) { distanceCm = cm }
  /// The camera is gone. A finished room scan needs it no more and stays on screen as it is; an
  /// unfinished scan is lost with its session; a measured distance is kept for the return.
  public mutating func interrupt() {
    guard !finished else { return }
    cameraOn = false; finishing = false
  }
  /// Back from an interruption: a new camera session, and whatever was already measured.
  public mutating func resume() {
    guard !cameraOn else { return }
    cameraOn = true; cameraID = UUID()
  }
  /// "Scan again", or another way to measure: everything starts over.
  public mutating func restart() {
    openings = []; distanceCm = nil; finished = false; finishing = false
    cameraOn = true; cameraID = UUID()
  }
}
