import Foundation
import WillItFitCore
import WillItFitAppModel

/// What the stage shows: the object, the space it goes into and the core's answer.
enum StageContent: Equatable {
  case door(Dimensions, Door, DoorVerdict, miss: Bool)
  case boot(Dimensions, Boot, BootVerdict)
  case lift(Dimensions, Lift, LiftVerdict, miss: Bool)
}

/// The answer for the space being checked, worded as on Android, with what the stage draws.
struct FitAnswer {
  var tone: VerdictTone
  var headline: String
  let detail: String
  let stage: StageContent?
  let hall: (Dimensions, Hall, HallVerdict)?
  var stairsCheck: SharedCheck? = nil
}

extension VerdictTone {
  /// One glyph per semantic role, shared by the check and share card (including tight fits).
  var symbol: String {
    switch self {
    case .fails: return "xmark.circle"
    case .tight, .checkEntry: return "exclamationmark.triangle"
    case .fits: return "checkmark.circle"
    }
  }
}

extension Carry {
  /// Android's carry phrase ("on its side, turned").
  var phrase: String {
    switch self {
    case .upright: return String(localized: "upright")
    case .uprightSideways: return String(localized: "upright, turned sideways")
    case .onItsSide: return String(localized: "on its side")
    case .onItsSideSideways: return String(localized: "on its side, turned")
    case .onItsBack: return String(localized: "on its back")
    case .onItsBackSideways: return String(localized: "on its back, turned")
    }
  }
}

extension CheckViewModel {
  var checkTitle: String { needsSpaceChoice ? String(localized: "Space") : space.label }

  private func cm(_ field: MeasureField) -> Float? { inputs[field]?.cm }

  func answer(isExample: Bool = false) -> FitAnswer? {
    guard var result = carriedAnswer(isExample: isExample) else { return nil }
    if savedByLegs, result.tone == .fits {
      if case let .boot(_, _, verdict) = result.stage, verdict.rearSeatsDown || verdict.diagonal {
        return result
      }
      result.headline = String(localized: "Yes, without its legs")
      if legsEstimated { result.tone = .tight }
    }
    return result
  }

  private func carriedAnswer(isExample: Bool) -> FitAnswer? {
    guard !needsSpaceChoice, let object = carriedObject else { return nil }
    let u = unit
    func len(_ value: Float) -> String { formatMargin(value, u) }
    func tone(_ fits: Bool, _ margin: Float) -> VerdictTone {
      !fits ? .fails : margin < DoorVerdict.tightCm ? .tight : .fits
    }
    switch space {
    case .door:
      guard let w = cm(.doorWidth), let h = cm(.doorHeight) else { return nil }
      let door = Door(widthCm: w, heightCm: h)
      let v = checkDoor(object, door)
      let t = tone(v.fits, v.marginCm)
      let headline = t == .fits ? String(localized: "Yes, it goes through") : t == .tight ? String(localized: "Yes, but it’s tight") : String(localized: "No, it won’t go through")
      let margin = v.fits ? String(localized: "\(len(v.marginCm)) to spare") : String(localized: "\(len(v.marginCm)) too big")
      return FitAnswer(tone: t, headline: headline, detail: "\(margin) · \(v.carry.phrase)",
        stage: .door(object, door, v, miss: !isExample && !v.fits), hall: nil)
    case .stairs:
      guard let v = stairsVerdict else { return nil }
      let headline = !v.fits ? String(localized: "No, it won't go up the stairs")
        : v.isTight ? String(localized: "Yes, but the stairs are tight") : String(localized: "Yes, it goes up the stairs")
      let margin: String
      if v.fits { margin = String(localized: "\(len(v.marginCm)) to spare") }
      else {
        switch v.limit {
        case .width: margin = String(localized: "\(len(v.marginCm)) too wide for the stairs")
        case .headroom: margin = String(localized: "\(len(v.marginCm)) too tall for the stair ceiling")
        case .turn: margin = String(localized: "\(len(v.marginCm)) too long for the landing turn")
        }
      }
      let how = v.carry == .upright ? String(localized: "upright, facing ahead") : v.carry.phrase
      return FitAnswer(tone: tone(v.fits, v.marginCm), headline: headline, detail: "\(margin) · \(how)",
        stage: nil, hall: nil, stairsCheck: SharedCheck(dims: object, space: .stairs, stairs: restoredStairs.stairs, unit: unit))
    case .hall:
      guard let w = cm(.hallWidth), let turn = cm(.hallTurn), let ceiling = cm(.hallHeight) else { return nil }
      let hall = Hall(widthCm: w, turnWidthCm: turn, ceilingCm: ceiling)
      let v = checkHall(object, hall)
      let t = tone(v.fits, v.marginCm)
      let headline = t == .fits ? String(localized: "Yes, it makes the turn") : t == .tight ? String(localized: "Yes, but the turn is tight") : String(localized: "No, it won’t make the turn")
      let detail: String
      if v.fits {
        let limit = v.limit == .ceiling ? String(localized: "ceiling") : v.limit == .turn ? String(localized: "the turn") : String(localized: "hallway width")
        detail = String(localized: "\(len(v.marginCm)) to spare · \(limit) · \(v.carry.phrase)")
      } else {
        switch v.limit {
        case .width: detail = String(localized: "\(len(v.marginCm)) too wide for the hallway")
        case .turn: detail = String(localized: "\(len(v.marginCm)) too long to make the turn")
        case .ceiling: detail = String(localized: "\(len(v.marginCm)) too tall for the ceiling")
        }
      }
      return FitAnswer(tone: t, headline: headline, detail: detail, stage: nil, hall: (object, hall, v))
    case .lift:
      guard let dw = cm(.liftDoorWidth), let dh = cm(.liftDoorHeight), let w = cm(.liftWidth),
        let d = cm(.liftDepth), let h = cm(.liftHeight) else { return nil }
      let lift = Lift(doorWidthCm: dw, doorHeightCm: dh, cabinWidthCm: w, cabinDepthCm: d, cabinHeightCm: h)
      let v = checkLift(object, lift)
      // The core's third answer: it fits in the cabin, but the turn in through the door depends
      // on the landing. Neither yes nor no, and no margin.
      if !v.fits && v.limit == .entry {
        return FitAnswer(tone: .checkEntry, headline: String(localized: "Check the elevator entrance"),
          detail: String(localized: "It fits inside the cabin. Check the space to maneuver through the door."),
          stage: .lift(object, lift, v, miss: !isExample && !v.fits), hall: nil)
      }
      let t = tone(v.fits, v.marginCm)
      let headline = t == .fits ? String(localized: "Yes, it fits in the elevator") : t == .tight ? String(localized: "Yes, but it is a tight fit") : String(localized: "No, it will not fit in the elevator")
      let limit: String
      switch v.limit {
      case .doorWidth: limit = String(localized: "door width"); case .doorHeight: limit = String(localized: "door height")
      case .entry: limit = String(localized: "entrance")
      case .cabinFloor: limit = String(localized: "cabin floor"); case .cabinHeight: limit = String(localized: "cabin height")
      }
      let margin = v.fits ? String(localized: "\(len(v.marginCm)) to spare") : String(localized: "\(len(v.marginCm)) too big")
      return FitAnswer(tone: t, headline: headline,
        detail: "\(margin) · \(limit) · \(v.carry.phrase)\(v.diagonal ? String(localized: ", across the floor") : "")",
        stage: .lift(object, lift, v, miss: !isExample && !v.fits), hall: nil)
    case .boot:
      let boot = self.boot
      let v = checkCarBoot(object, boot)
      let t = tone(v.fits, v.marginCm)
      let headline: String
      if v.fits && v.rearSeatsDown {
        headline = String(localized: "Fits with rear seats down")
      } else if v.fits && v.diagonal {
        headline = String(localized: "Fits diagonally")
      } else {
        headline = t == .fits ? String(localized: "Yes, it fits in the car trunk") : t == .tight ? String(localized: "Yes, but it’s tight in the car trunk") : String(localized: "No, it won’t fit in the car trunk")
      }
      var how = v.carry.phrase
      if v.diagonal { how += String(localized: ", across the floor") }
      if v.rearSeatsDown { how += String(localized: " · rear seats down") }
      let detail: String
      if v.fits { detail = String(localized: "\(len(v.marginCm)) to spare · \(how)") } else {
        switch v.limit {
        case .openingWidth: detail = String(localized: "\(len(v.marginCm)) too wide for the opening · \(how)")
        case .openingHeight: detail = String(localized: "\(len(v.marginCm)) too tall for the opening · \(how)")
        case .length: detail = String(localized: "\(len(v.marginCm)) too long for the car trunk · \(how)")
        case .width: detail = String(localized: "\(len(v.marginCm)) too wide for the car trunk · \(how)")
        case .height: detail = String(localized: "\(len(v.marginCm)) too tall for the car trunk · \(how)")
        }
      }
      return FitAnswer(tone: t, headline: headline, detail: detail, stage: .boot(object, boot, v), hall: nil)
    }
  }
}
