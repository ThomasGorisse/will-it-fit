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
  private let measuredEntry: Set<Space>?

  public init(home: Home, unit: LengthUnit, current: Dimensions, includesCar: Bool, measured: Set<Space>) {
    self.home = home
    self.unit = unit
    self.current = current
    self.includesCar = includesCar
    self.measuredEntry = measured.intersection([.door, .hall])
    self.typicalEntry = !measured.isSuperset(of: [.door, .hall])
  }

  public static func typical(unit: LengthUnit = .defaultFor(.current)) -> Self {
    Self(home: Home(door: .typicalFor(unit), hall: .typicalFor(unit), boot: .estate), unit: unit,
         current: Preset.sofa3.dimensionsIn(unit), includesCar: false, measured: [])
  }

  public var measuredSpaces: [Space] {
    // Older snapshots only recorded whether both entry spaces had been measured.
    var spaces = measuredEntry ?? (typicalEntry ? [] : [.door, .hall])
    if home.lift != nil { spaces.insert(.lift) }
    if home.stairs != nil { spaces.insert(.stairs) }
    return Space.allCases.filter(spaces.contains)
  }

  /// Older snapshots did not record which sides of the hallway had been given.
  public var missingHall: [HallField] {
    measuredSpaces.contains(.hall) ? home.missingHall ?? home.hall.usualSides : []
  }

  public func verdict(for dims: Dimensions) -> HomeVerdict {
    var home = home
    home.missingHall = missingHall
    return homeVerdict(movingDay(dims, home), bootTyped: includesCar,
      typical: Set([Space.door, .hall]).subtracting(measuredSpaces))
  }
}

/// One coordinated read/modify/write for both processes, including name collisions and the last free slot.
public struct SharedHomeFile: Sendable {
  public static let group = "group.com.gorisse.thomas.willitfit"
  private let file: URL
  private let write: @Sendable (Data, URL) throws -> Void

  public init(directory: URL) {
    self.init(directory: directory) { try $0.write(to: $1, options: .atomic) }
  }
  init(directory: URL, write: @escaping @Sendable (Data, URL) throws -> Void) {
    file = directory.appendingPathComponent("MovingDay.plist")
    self.write = write
  }
  public static var appGroup: Self? {
    FileManager.default.containerURL(forSecurityApplicationGroupIdentifier: group).map(Self.init(directory:))
  }

  public struct Contents: Codable, Equatable {
    private let formatVersion = 1
    public private(set) var hasMigratedThings = false
    public private(set) var home: ListingHome?
    public var things: [Thing] = []
    private enum CodingKeys: CodingKey { case formatVersion, hasMigratedThings, things, home }
    private enum LegacyKeys: CodingKey { case earlyKeeps }
    fileprivate init() {}

    public init(from decoder: Decoder) throws {
      let fields = try decoder.container(keyedBy: CodingKeys.self)
      things = try fields.decode([Thing].self, forKey: .things)
      // The unversioned file first acquired a home key when the host migrated its list.
      hasMigratedThings = try fields.decodeIfPresent(Bool.self, forKey: .hasMigratedThings) ?? fields.contains(.home)
      if !fields.contains(.formatVersion) || (try? fields.decode(Int.self, forKey: .formatVersion)) == formatVersion {
        home = try? fields.decode(ListingHome.self, forKey: .home)
      }
      let legacy = try decoder.container(keyedBy: LegacyKeys.self)
      if let queued = try legacy.decodeIfPresent([Thing].self, forKey: .earlyKeeps) { mergeKeeps(queued) }
    }

    public mutating func migrateThings(legacy: @autoclosure () -> [Thing]) {
      guard !hasMigratedThings else { return }
      let legacyThings = legacy()
      if !legacyThings.isEmpty {
        let keptBeforeMigration = things
        things = legacyThings
        mergeKeeps(keptBeforeMigration)
      }
      hasMigratedThings = true
    }

    public mutating func publish(_ snapshot: ListingHome, legacy: @autoclosure () -> [Thing]) {
      migrateThings(legacy: legacy())
      home = snapshot
    }

    // Both lists are already saved. Capacity only limits the next new Keep.
    fileprivate mutating func mergeKeeps(_ kept: [Thing]) {
      for thing in kept where !MyThings.contains(things, name: thing.name, dims: thing.dims, legs: thing.legs) {
        let name = MyThings.suggestedName(things, name: thing.name)
        things.append(Thing(name: name, dims: thing.dims, legs: thing.legs))
      }
    }
  }

  private func load(_ url: URL) throws -> Contents {
    do { return try PropertyListDecoder().decode(Contents.self, from: Data(contentsOf: url)) }
    catch let error as CocoaError where error.code == .fileReadNoSuchFile {
      // Only a missing plist in an existing App Group represents an empty list.
      let directory = try url.deletingLastPathComponent().resourceValues(forKeys: [.isDirectoryKey])
      guard directory.isDirectory == true else { throw error }
      return Contents()
    }
  }

  /// Throws `EWOULDBLOCK` when the other process still holds the file after `patience` seconds: this
  /// runs on the main thread, and an endless wait at launch left the app on its white launch screen.
  @discardableResult public func update(repairWith legacy: [Thing]? = nil, patience: TimeInterval = 1,
    _ change: (inout Contents) -> Void) throws -> Contents {
    // Lock a stable sibling: an atomic plist replacement changes the inode of the data file.
    let fd = open(file.appendingPathExtension("lock").path, O_CREAT | O_RDWR | O_CLOEXEC, 0o600)
    guard fd >= 0 else { throw POSIXError(POSIXErrorCode(rawValue: errno) ?? .EIO) }
    defer { close(fd) }
    let deadline = DispatchTime.now() + patience
    while flock(fd, LOCK_EX | LOCK_NB) != 0 {
      let reason = errno
      if reason == EINTR { continue }
      guard reason == EWOULDBLOCK, DispatchTime.now() < deadline else {
        throw POSIXError(POSIXErrorCode(rawValue: reason) ?? .EIO)
      }
      usleep(10_000)
    }
    let saved: Contents
    let repaired: Bool
    do {
      saved = try read()
      repaired = false
    } catch {
      guard let legacy else { throw error }
      // Only the host has the private list. Read failures still propagate; recover decoding failures
      // under the same lock as ordinary writes, retaining every individually readable keep.
      let data = try Data(contentsOf: file)
      let fields = (try? PropertyListSerialization.propertyList(from: data, format: nil)) as? [String: Any]
      func keeps(_ key: String) -> [Thing] {
        (fields?[key] as? [Any] ?? []).compactMap { value in
          guard let encoded = try? PropertyListSerialization.data(fromPropertyList: value, format: .binary, options: 0) else { return nil }
          return try? PropertyListDecoder().decode(Thing.self, from: encoded)
        }
      }
      var recovered = Contents()
      recovered.things = keeps("things")
      let completeList = (fields?["things"] as? [Any]).map { $0.count == recovered.things.count } ?? false
      let migrated = fields?["hasMigratedThings"] as? Bool ?? (fields?["home"] != nil)
      recovered.mergeKeeps(keeps("earlyKeeps"))
      recovered.migrateThings(legacy: completeList && migrated ? [] : legacy)
      saved = recovered
      repaired = true
    }
    var contents = saved
    change(&contents)
    if repaired || contents != saved { try write(PropertyListEncoder().encode(contents), file) }
    return contents
  }

  public func read() throws -> Contents { try load(file) }
}
