import Foundation
import Darwin
import WillItFitCore

/// Only the measurements needed to answer a listing leave the app's private preferences.
public struct ListingHome: Codable, Equatable, Sendable {
  public let home: Home
  public let unit: LengthUnit
  public let current: Dimensions
  public let includesCar: Bool
  public let typicalEntry: Bool

  public init(home: Home, unit: LengthUnit, current: Dimensions, includesCar: Bool, typicalEntry: Bool) {
    self.home = home
    self.unit = unit
    self.current = current
    self.includesCar = includesCar
    self.typicalEntry = typicalEntry
  }

  public static func typical(unit: LengthUnit = .defaultFor(.current)) -> Self {
    Self(home: Home(door: .typicalFor(unit), hall: .typicalFor(unit), boot: .estate), unit: unit,
         current: Preset.sofa3.dimensionsIn(unit), includesCar: false, typicalEntry: true)
  }

  public func verdict(for dims: Dimensions) -> HomeVerdict {
    homeVerdict(movingDay(dims, home), bootTyped: includesCar)
  }
}

/// One coordinated read/modify/write for both processes, including name collisions and the last free slot.
public struct SharedHomeFile: Sendable {
  public static let group = "group.com.gorisse.thomas.willitfit"
  private let file: URL

  public init(directory: URL) { file = directory.appendingPathComponent("MovingDay.plist") }
  public static var appGroup: Self? {
    FileManager.default.containerURL(forSecurityApplicationGroupIdentifier: group).map(Self.init(directory:))
  }

  public struct Contents: Codable, Equatable {
    public private(set) var home: ListingHome?
    public var things: [Thing] = []
    // Shares can arrive before an upgraded app first opens its pre-extension list.
    fileprivate var earlyKeeps: [Thing] = []

    public mutating func publish(_ snapshot: ListingHome, legacy: [Thing]) {
      if home == nil, !legacy.isEmpty {
        earlyKeeps = things
        things = legacy
      }
      home = snapshot
    }

    fileprivate mutating func restoreEarlyKeeps() {
      while let next = earlyKeeps.first, let kept = MyThings.keep(things, name: next.name, dims: next.dims) {
        things = kept
        earlyKeeps.removeFirst()
      }
    }
  }

  private func load(_ url: URL) throws -> Contents {
    do { return try PropertyListDecoder().decode(Contents.self, from: Data(contentsOf: url)) }
    catch let error as CocoaError where error.code == .fileReadNoSuchFile { return Contents() }
  }

  @discardableResult public func update(_ change: (inout Contents) -> Void) throws -> Contents {
    // Lock a stable sibling: an atomic plist replacement changes the inode of the data file.
    let fd = open(file.appendingPathExtension("lock").path, O_CREAT | O_RDWR | O_CLOEXEC, 0o600)
    guard fd >= 0 else { throw POSIXError(POSIXErrorCode(rawValue: errno) ?? .EIO) }
    defer { close(fd) }
    while flock(fd, LOCK_EX) != 0 {
      if errno != EINTR { throw POSIXError(POSIXErrorCode(rawValue: errno) ?? .EIO) }
    }
    let saved = try read()
    var contents = saved
    change(&contents)
    contents.restoreEarlyKeeps()
    if contents != saved { try PropertyListEncoder().encode(contents).write(to: file, options: .atomic) }
    return contents
  }

  public func read() throws -> Contents { try load(file) }
}
