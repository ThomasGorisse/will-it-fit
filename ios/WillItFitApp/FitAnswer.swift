import Foundation
import WillItFitCore
import WillItFitAppModel

/// The answer for the space being checked, worded as on Android, with what the stage draws.
struct FitAnswer {
  let tone: VerdictTone
  let headline: String
  let detail: String
  let stage: StageContent?
  let hall: (Dimensions, Hall, HallVerdict)?
}

extension Carry {
  /// Android's carry phrase ("on its side, turned").
  var phrase: String {
    switch self {
    case .upright: return "upright"
    case .uprightSideways: return "upright, turned sideways"
    case .onItsSide: return "on its side"
    case .onItsSideSideways: return "on its side, turned"
    case .onItsBack: return "on its back"
    case .onItsBackSideways: return "on its back, turned"
    }
  }
}

extension CheckViewModel {
  private func cm(_ field: MeasureField) -> Float? { inputs[field]?.cm }

  func answer() -> FitAnswer? {
    guard let object else { return nil }
    let u = unit
    func len(_ value: Float) -> String { formatLength(abs(value), u) }
    func tone(_ fits: Bool, _ margin: Float) -> VerdictTone {
      !fits ? .fails : margin < DoorVerdict.tightCm ? .tight : .fits
    }
    switch space {
    case .door:
      guard let w = cm(.doorWidth), let h = cm(.doorHeight) else { return nil }
      let door = Door(widthCm: w, heightCm: h)
      let v = checkDoor(object, door)
      let t = tone(v.fits, v.marginCm)
      let headline = t == .fits ? "Yes, it goes through" : t == .tight ? "Yes, but it’s tight" : "No, it won’t go through"
      let margin = v.fits ? "\(len(v.marginCm)) to spare" : "\(len(v.marginCm)) too big"
      return FitAnswer(tone: t, headline: headline, detail: "\(margin) · \(v.carry.phrase)",
        stage: .door(object, door, v), hall: nil)
    case .hall:
      guard let w = cm(.hallWidth), let turn = cm(.hallTurn), let ceiling = cm(.hallHeight) else { return nil }
      let hall = Hall(widthCm: w, turnWidthCm: turn, ceilingCm: ceiling)
      let v = checkHall(object, hall)
      let t = tone(v.fits, v.marginCm)
      let headline = t == .fits ? "Yes, it makes the turn" : t == .tight ? "Yes, but the turn is tight" : "No, it won’t make the turn"
      let detail: String
      if v.fits {
        let limit = v.limit == .ceiling ? "ceiling" : v.limit == .turn ? "the turn" : "hallway width"
        detail = "\(len(v.marginCm)) to spare · \(limit) · \(v.carry.phrase)"
      } else {
        switch v.limit {
        case .width: detail = "\(len(v.marginCm)) too wide for the hallway"
        case .turn: detail = "\(len(v.marginCm)) too long to make the turn"
        case .ceiling: detail = "\(len(v.marginCm)) too tall for the ceiling"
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
        return FitAnswer(tone: .checkEntry, headline: "Check the lift entrance",
          detail: "It fits inside the cabin. Check the space to manoeuvre through the door.",
          stage: .lift(object, lift, v), hall: nil)
      }
      let t = tone(v.fits, v.marginCm)
      let headline = t == .fits ? "Yes, it fits in the lift" : t == .tight ? "Yes, but it is a tight fit" : "No, it will not fit in the lift"
      let limit: String
      switch v.limit {
      case .doorWidth: limit = "door width"; case .doorHeight: limit = "door height"
      case .entry: limit = "entrance"
      case .cabinFloor: limit = "cabin floor"; case .cabinHeight: limit = "cabin height"
      }
      let margin = v.fits ? "\(len(v.marginCm)) to spare" : "\(len(v.marginCm)) too big"
      return FitAnswer(tone: t, headline: headline,
        detail: "\(margin) · \(limit) · \(v.carry.phrase)\(v.diagonal ? ", across the floor" : "")",
        stage: .lift(object, lift, v), hall: nil)
    case .boot:
      let boot = car.boot
      let v = checkCarBoot(object, boot)
      let t = tone(v.fits, v.marginCm)
      let headline = t == .fits ? "Yes, it fits in the boot" : t == .tight ? "Yes, but it’s tight in the boot" : "No, it won’t fit in the boot"
      var how = v.carry.phrase
      if v.diagonal { how += ", across the floor" }
      if v.rearSeatsDown { how += " · rear seats down" }
      let detail: String
      if v.fits { detail = "\(len(v.marginCm)) to spare · \(how)" } else {
        switch v.limit {
        case .openingWidth: detail = "\(len(v.marginCm)) too wide for the opening · \(how)"
        case .openingHeight: detail = "\(len(v.marginCm)) too tall for the opening · \(how)"
        case .length: detail = "\(len(v.marginCm)) too long for the boot · \(how)"
        case .width: detail = "\(len(v.marginCm)) too wide for the boot · \(how)"
        case .height: detail = "\(len(v.marginCm)) too tall for the boot · \(how)"
        }
      }
      return FitAnswer(tone: t, headline: headline, detail: detail, stage: .boot(object, boot, v), hall: nil)
    }
  }
}
