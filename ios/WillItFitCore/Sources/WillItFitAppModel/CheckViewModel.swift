import Foundation
import WillItFitCore

public enum MeasureField: String, CaseIterable, Sendable {
  case objectWidth, objectDepth, objectHeight, doorWidth, doorHeight
  case hallWidth, hallTurn, hallHeight
  case liftDoorWidth, liftDoorHeight, liftWidth, liftDepth, liftHeight
  case stairsWidth, stairsHeadroom, stairsRise, stairsGoing
  public var title: String {
    switch self {
    case .objectWidth, .doorWidth, .hallWidth, .stairsWidth: return "Width"
    case .objectDepth: return "Depth"
    case .objectHeight, .doorHeight: return "Height"
    case .hallTurn: return "Width after turn"
    case .hallHeight: return "Ceiling height"
    case .stairsHeadroom: return "Headroom"
    case .stairsRise: return "Step rise"
    case .stairsGoing: return "Step depth"
    case .liftDoorWidth: return "Door width"
    case .liftDoorHeight: return "Door height"
    case .liftWidth: return "Cabin width"
    case .liftDepth: return "Cabin depth"
    case .liftHeight: return "Cabin height"
    }
  }
  public static let object: [Self] = [.objectWidth, .objectDepth, .objectHeight]
  public static func space(_ space: Space) -> [Self] {
    switch space {
    case .door: return [.doorWidth, .doorHeight]
    case .hall: return [.hallWidth, .hallTurn, .hallHeight]
    case .lift: return [.liftDoorWidth, .liftDoorHeight, .liftWidth, .liftDepth, .liftHeight]
    case .stairs: return [.stairsWidth, .stairsHeadroom, .stairsRise, .stairsGoing]
    case .boot: return []
    }
  }
}

public struct LengthInput: Equatable, Sendable {
  public private(set) var text: String
  public private(set) var cm: Float?
  public fileprivate(set) var isMeasured: Bool
  public init(cm: Float, unit: LengthUnit, isMeasured: Bool = false, displayText: String? = nil) {
    self.isMeasured = isMeasured
    self.cm = cm
    self.text = displayText ?? Self.display(cm, unit)
  }
  public mutating func edit(_ text: String, unit: LengthUnit, range: ClosedRange<Float>? = nil, tracksMeasurement: Bool = false) {
    self.text = text
    cm = parseUsableLength(text, unit).flatMap { value in
      range?.contains(value) == false ? nil : value
    }
    isMeasured = tracksMeasurement && cm != nil
  }
  public mutating func displayUnit(_ unit: LengthUnit) {
    if let cm { text = Self.display(cm, unit) }
  }
  private static func display(_ cm: Float, _ unit: LengthUnit) -> String {
    // Display rounding leaves the stored centimetres intact.
    String(format: "%.1f", locale: Locale(identifier: "en_US_POSIX"), unit.fromCm(cm))
      .replacingOccurrences(of: #"\.0$"#, with: "", options: .regularExpression)
  }
}

public enum VerdictTone: Equatable, Sendable { case fits, tight, fails, checkEntry }
public struct VerdictPresentation: Equatable, Sendable {
  public let tone: VerdictTone
  public let marginCm: Float
  public let carry: Carry
  public init(fits: Bool, marginCm: Float, carry: Carry, checkEntry: Bool = false) {
    tone = checkEntry ? .checkEntry : !fits ? .fails : marginCm < DoorVerdict.tightCm ? .tight : .fits
    self.marginCm = marginCm
    self.carry = carry
  }

  public init(_ result: some CarryVerdict) {
    self.init(fits: result.fits, marginCm: result.marginCm, carry: result.carry,
      checkEntry: !result.fits && (result as? LiftVerdict)?.limit == .entry)
  }
}

public struct CheckViewModel: Sendable {
  public private(set) var unit: LengthUnit
  public private(set) var inputs: [MeasureField: LengthInput] = [:]
  public private(set) var stairMeasurements = StairMeasurements()
  public var restoredStairs: SavedStairs { stairMeasurements.restored(in: unit) }
  public var name = "3-seat sofa"
  public private(set) var preset: Preset? = .sofa3
  // Saved and shared objects keep their shape but their exact sizes no longer follow the catalogue.
  private var importedPresetId: String?
  public private(set) var needsSpaceChoice = false
  public var space: Space = .door {
    didSet {
      needsSpaceChoice = false
      if oldValue == .stairs, space != .stairs { restoreStairs(stairMeasurements) }
    }
  }
  /// Nil until the person, or the link they opened, names a car: no answer on a car nobody chose.
  public var car: BootPreset? { didSet { importedBoot = nil; catalogueCarID = nil } }
  public private(set) var importedBoot: Boot?
  public private(set) var catalogueCarID: String?
  public var selectedCarPreset: BootPreset? { importedBoot == nil && catalogueCarID == nil ? car : nil }
  public var catalogueCar: CatalogueCar? { CarCatalogue.car(catalogueCarID) }
  public mutating func selectCar(_ profile: CatalogueCar) {
    importedBoot = nil; catalogueCarID = profile.id
  }
  public var boot: Boot? { importedBoot ?? catalogueCar?.boot ?? car?.boot }
  public init(unit: LengthUnit = .cm) {
    self.unit = unit
    for (field, value) in Self.defaults(unit) { inputs[field] = LengthInput(cm: value, unit: unit) }
  }
  public static func listingDraft(unit: LengthUnit, sizes: TextSizes?) -> Self {
    var draft = Self(unit: unit)
    for field in MeasureField.object { draft.edit(field, text: "") }
    if let width = sizes?.widthCm { draft.setCm(.objectWidth, width) }
    if let depth = sizes?.depthCm { draft.setCm(.objectDepth, depth) }
    if let height = sizes?.heightCm { draft.setCm(.objectHeight, height) }
    return draft
  }
  /// What the screen opens on. Where people measure in inches, every side is a whole inch, as on
  /// Android: the three-seat sofa is 87 × 37 × 33 in and the door 30 × 80 in, not 37.4 or 78.7.
  /// Centimetres keep their own typical sizes.
  public static func defaults(_ unit: LengthUnit) -> [MeasureField: Float] {
    let sofa = Preset.sofa3.dimensionsIn(unit)
    let stairs = StairMeasurements().restored(in: unit).stairs
    let door = Door.typicalFor(unit), hall = Hall.typicalFor(unit), lift = Lift.typicalFor(unit)
    return [
      .objectWidth: sofa.widthCm, .objectDepth: sofa.depthCm, .objectHeight: sofa.heightCm,
      .doorWidth: door.widthCm, .doorHeight: door.heightCm,
      .stairsWidth: stairs.widthCm, .stairsHeadroom: stairs.headroomCm, .stairsRise: stairs.riseCm, .stairsGoing: stairs.goingCm,
      .hallWidth: hall.widthCm, .hallTurn: hall.turnWidthCm, .hallHeight: hall.ceilingCm,
      .liftDoorWidth: lift.doorWidthCm, .liftDoorHeight: lift.doorHeightCm,
      .liftWidth: lift.cabinWidthCm, .liftDepth: lift.cabinDepthCm, .liftHeight: lift.cabinHeightCm]
  }
  public mutating func edit(_ field: MeasureField, text: String) {
    let previous = inputs[field]?.cm
    let tracksMeasurement = [Space.door, .hall, .lift].contains { MeasureField.space($0).contains(field) }
    inputs[field]?.edit(text, unit: unit, range: field.stepRange, tracksMeasurement: tracksMeasurement)
    if let cm = inputs[field]?.cm { updateStairDimension(field, cm: cm) }
    if MeasureField.object.contains(field) {
      confirmObject()
      if inputs[field]?.cm != previous { importedPresetId = nil; putLegsBack() }
    }
  }
  /// Saving or confirming a catalogue size fixes its centimetres without rewriting the input text.
  public mutating func confirmObject() {
    guard let preset else { return }
    importedPresetId = preset.id
    self.preset = nil
  }
  public mutating func setCm(_ field: MeasureField, _ cm: Float, measured: Bool = false) {
    guard let rounded = usableTapeCm(cm) else { return }
    let value = measured ? rounded : cm
    guard field.stepRange?.contains(value) != false else { return }
    if MeasureField.object.contains(field) {
      if measured { confirmObject() }
      if inputs[field]?.cm != value { putLegsBack() }
    }
    inputs[field] = LengthInput(cm: value, unit: unit, isMeasured: measured || MeasureField.space(.lift).contains(field))
    updateStairDimension(field, cm: value)
  }
  /// A size given on an earlier launch, or by the sender of a check.
  public mutating func markGiven(_ field: MeasureField) { inputs[field]?.isMeasured = true }
  /// The sides of the hallway still at their usual size, that nobody gave.
  public var missingHall: [HallField] {
    (hall?.usualSides ?? []).filter { side in
      MeasureField(rawValue: side.rawValue).flatMap { inputs[$0] }?.isMeasured != true
    }
  }
  private mutating func updateStairDimension(_ field: MeasureField, cm: Float) {
    guard let dimension = field.stairDimension else { return }
    var flight = restoredStairs.stairs
    flight[keyPath: dimension] = cm
    stairMeasurements.save(flight, in: unit)
  }
  public mutating func setStairsTurn(_ turn: Bool) {
    var flight = restoredStairs.stairs
    flight.turn = turn
    stairMeasurements.save(flight, in: unit)
  }
  public mutating func restoreStairs(_ measurements: StairMeasurements) {
    stairMeasurements = measurements
    let flight = restoredStairs.stairs
    for field in MeasureField.space(.stairs) {
      if let dimension = field.stairDimension {
        let cm = flight[keyPath: dimension]
        inputs[field] = LengthInput(cm: cm, unit: unit, displayText: formatFieldNumber(cm, unit))
      }
    }
  }
  /// Only untouched catalogue sizes follow the unit. Confirmed sizes and legs stay exact.
  public mutating func setUnit(_ unit: LengthUnit) {
    guard unit != self.unit else { return }
    self.unit = unit
    for field in MeasureField.allCases { inputs[field]?.displayUnit(unit) }
    restoreStairs(stairMeasurements)
    if let preset { setObject(preset.dimensionsIn(unit)) }
  }
  /// After a unit switch: a space still on the typical size of `from` takes the typical size of
  /// the current unit. Anything typed or measured, even if equal, is the caller's to protect.
  public mutating func followTypical(_ space: Space, from: LengthUnit) {
    let before = Self.defaults(from), after = Self.defaults(unit)
    let fields = MeasureField.space(space)
    if space == .lift {
      for field in fields where inputs[field]?.isMeasured == false && inputs[field]?.cm == before[field] {
        if let cm = after[field] { inputs[field] = LengthInput(cm: cm, unit: unit) }
      }
      return
    }
    guard fields.allSatisfy({ inputs[$0]?.isMeasured == false && inputs[$0]?.cm == before[$0] }) else { return }
    for field in fields { if let cm = after[field] { inputs[field] = LengthInput(cm: cm, unit: unit) } }
  }
  public mutating func select(_ preset: Preset) {
    importedPresetId = nil
    self.preset = preset; name = preset.title
    setObject(preset.dimensionsIn(unit))
  }
  /// A saved object changes only what is being carried. Leave the passage inputs as typed.
  public mutating func open(_ thing: Thing, in space: Space) {
    preset = nil
    importedPresetId = thing.dims.presetId
    name = thing.name
    setObject(thing.dims)
    legsOffCm = thing.legs?.cm ?? 0
    legsTypical = thing.legs?.guessed ?? false
    self.space = space
  }
  public mutating func importItem(_ item: SellerItem) {
    importedPresetId = nil; importedBoot = nil
    preset = nil; name = item.name.isEmpty ? NSLocalizedString("Shared item", comment: "") : item.name
    setObject(item.dimensions)
    space = .door
  }
  /// The receiver keeps their display unit and the sender's canonical centimetres.
  /// With no supported space, keep the object until the recipient chooses what to check.
  public mutating func importCheck(_ check: SharedCheck, bundle: Bundle = .main) {
    preset = nil; importedPresetId = check.dims.presetId
    if let profile = check.bootPreset, profile.boot == check.boot { car = profile }
    else if let profile = CarCatalogue.car(check.catalogueCarID), profile.boot == check.boot { selectCar(profile) }
    else {
      importedBoot = check.boot
      if importedBoot != nil { catalogueCarID = nil }
    }
    let nameKey = Preset.byId(importedPresetId)?.title ?? "Shared item"
    name = NSLocalizedString(nameKey, bundle: bundle, comment: "")
    setObject(check.dims.standing())
    legsOffCm = check.dims.legsOffCm
    legsTypical = check.dims.legsGuessed
    space = check.space ?? .door
    needsSpaceChoice = check.space == nil
    if let stairs = check.stairs, stairs.isValid {
      var measurements = StairMeasurements()
      measurements.save(stairs, in: unit)
      restoreStairs(measurements)
    }
    if let door = check.door {
      setCm(.doorWidth, door.widthCm); setCm(.doorHeight, door.heightCm)
    }
    if let hall = check.hall {
      setCm(.hallWidth, hall.widthCm); setCm(.hallTurn, hall.turnWidthCm); setCm(.hallHeight, hall.ceilingCm)
      MeasureField.space(.hall).forEach { markGiven($0) }
    }
    if let lift = check.lift {
      setCm(.liftDoorWidth, lift.doorWidthCm); setCm(.liftDoorHeight, lift.doorHeightCm)
      setCm(.liftWidth, lift.cabinWidthCm); setCm(.liftDepth, lift.cabinDepthCm); setCm(.liftHeight, lift.cabinHeightCm)
    }
  }
  private mutating func setObject(_ d: Dimensions) {
    putLegsBack()
    setCm(.objectWidth, d.widthCm); setCm(.objectDepth, d.depthCm); setCm(.objectHeight, d.heightCm)
  }
  public var object: Dimensions? {
    guard let w = inputs[.objectWidth]?.cm, let d = inputs[.objectDepth]?.cm,
      let h = inputs[.objectHeight]?.cm else { return nil }
    return Dimensions(widthCm: w, depthCm: d, heightCm: h, source: preset == nil ? .typed : .preset, presetId: preset?.id ?? importedPresetId)
  }

  public var door: Door? {
    guard let width = inputs[.doorWidth]?.cm, let height = inputs[.doorHeight]?.cm else { return nil }
    return Door(widthCm: width, heightCm: height)
  }

  public var hall: Hall? {
    guard let width = inputs[.hallWidth]?.cm, let turn = inputs[.hallTurn]?.cm,
      let ceiling = inputs[.hallHeight]?.cm else { return nil }
    return Hall(widthCm: width, turnWidthCm: turn, ceilingCm: ceiling)
  }

  public var lift: Lift? {
    guard let doorWidth = inputs[.liftDoorWidth]?.cm, let doorHeight = inputs[.liftDoorHeight]?.cm,
      let width = inputs[.liftWidth]?.cm, let depth = inputs[.liftDepth]?.cm,
      let height = inputs[.liftHeight]?.cm else { return nil }
    return Lift(doorWidthCm: doorWidth, doorHeightCm: doorHeight,
      cabinWidthCm: width, cabinDepthCm: depth, cabinHeightCm: height)
  }

  public private(set) var legsOffCm: Float = 0
  public private(set) var legsTypical = false
  public var savedLegs: SavedLegs? { object.flatMap { SavedLegs(legsOffCm, guessed: legsTypical, for: $0) } }
  public var carriedObject: Dimensions? { object?.withoutLegs(legsOffCm, guessed: legsTypical) }
  public var legsNeeded: Float? {
    guard legsOffCm == 0, let object, verdict != nil else { return nil }
    return object.legsToRemove(unit: unit) {
      let tone = verdict(for: $0)?.tone
      return tone == .fits || tone == .tight
    }
  }
  /// What is offered, and then taken off, leaves room to spare: legs that only just do would scrape.
  public var legsWithRoom: Float? {
    guard let needed = legsNeeded, let object else { return nil }
    return object.legsToRemove(unit: unit) { verdict(for: $0)?.tone == .fits } ?? needed
  }
  /// A yes that rests on a typical leg height is not a sure one yet, until it is measured.
  public var legsEstimated: Bool { legsTypical && savedByLegs }
  /// Whether the guessed height is the usual one: a taller guess must not be called typical.
  public var legsUsual: Bool { legsTypical && legsOffCm == Legs.typicalCm(unit) }
  public var legsHeight: String { "\(Legs.shown(legsOffCm, unit, guessed: legsTypical)) \(unit.symbol)" }
  public var savedByLegs: Bool {
    guard legsOffCm > 0, let object, let standing = verdict(for: object) else { return false }
    return standing.tone == .fails || standing.tone == .checkEntry
  }
  public mutating func takeLegsOff() {
    guard let offered = legsWithRoom, let object else { return }
    confirmObject()
    legsOffCm = object.legsTakenOff(offered, unit: unit)
    legsTypical = true
  }
  public mutating func putLegsBack() {
    legsOffCm = 0
    legsTypical = false
  }
  public func steppedLegs(_ by: Int) -> Float? {
    let next = unit.toCm(Float(Legs.shown(legsOffCm, unit, guessed: legsTypical) + by))
    guard Legs.rangeCm.contains(next), let object, object.heightCm - next >= Dimensions.minCm else { return nil }
    return next
  }
  public mutating func stepLegs(_ by: Int) {
    guard let next = steppedLegs(by) else { return }
    legsOffCm = next
    legsTypical = false
  }
  private var stairs: Stairs? {
    guard MeasureField.space(.stairs).allSatisfy({ inputs[$0]?.cm != nil }) else { return nil }
    return restoredStairs.stairs
  }

  public var stairsVerdict: StairsVerdict? {
    guard space == .stairs, !needsSpaceChoice, let object = carriedObject, object.isValid,
      let stairs else { return nil }
    return checkStairs(object, stairs)
  }

  public var verdict: VerdictPresentation? { carriedObject.flatMap(verdict(for:)) }

  private func verdict(for object: Dimensions) -> VerdictPresentation? {
    guard !needsSpaceChoice, object.isValid else { return nil }
    switch space {
    case .door: return door.map { VerdictPresentation(checkDoor(object, $0)) }
    case .hall: return hall.map { VerdictPresentation(checkHall(object, $0)) }
    case .stairs: return stairs.map { VerdictPresentation(checkStairs(object, $0)) }
    case .boot: return boot.map { VerdictPresentation(checkCarBoot(object, $0)) }
    case .lift: return lift.map { VerdictPresentation(checkLift(object, $0)) }
    }
  }
}

extension Preset {
  public var title: String {
    switch self {
    case .sofa2: return "2-seat sofa"; case .sofa3: return "3-seat sofa"
    case .bed140: return "Double bed"; case .bed160: return "King bed"
    case .wardrobe: return "Wardrobe"; case .fridge: return "Fridge"; case .washer: return "Washing machine"
    case .tv55: return "55-inch TV"; case .tv65: return "65-inch TV"; case .bike: return "Bicycle"
    case .stroller: return "Stroller"
    }
  }
}
extension Space {
  public var title: String {
    switch self { case .door: return "Door"; case .hall: return "Hallway"; case .lift: return "Elevator"; case .boot: return "Car trunk"; case .stairs: return "Stairs" }
  }
}
extension BootPreset {
  public static var vehicles: [Self] { allCases.filter { !$0.generic } }
  public var title: String {
    switch self {
    case .estate: return "Peugeot 308 SW"; case .peugeot2008: return "Peugeot 2008"; case .peugeot3008: return "Peugeot 3008"
    case .clio: return "Renault Clio"; case .captur: return "Renault Captur"; case .kangoo: return "Renault Kangoo"
    case .golf: return "Volkswagen Golf"; case .tiguan: return "Volkswagen Tiguan"; case .modelY: return "Tesla Model Y"
    case .model3: return "Tesla Model 3"; case .duster: return "Dacia Duster"; case .yaris: return "Toyota Yaris"
    case .rav4: return "Toyota RAV4"; case .berlingo: return "Citroën Berlingo"; case .x1: return "BMW X1"
    case .octavia: return "Škoda Octavia"; case .crv: return "Honda CR-V"; case .tucson: return "Hyundai Tucson"
    case .f150: return "Ford F-150"; case .van6m3: return "Renault Trafic 6 m³"
    default: return rawValue.capitalized
    }
  }
}
