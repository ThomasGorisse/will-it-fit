import SwiftUI
import WillItFitCore
import WillItFitAppModel

struct MyHomeView: View {
  @Environment(AppState.self) private var state
  @State private var name = ""
  @State private var editing: String?
  @State private var renamed = ""
  @State private var sharing = false
  private var rows: [(Thing, MovingDayRow)] {
    state.home.rows(for: state.check)
  }
  /// With nothing typed, the object on screen may already be in the list: say so, add nothing.
  private var alreadyKept: Bool {
    MyThings.alreadyKept(state.home.things, typedName: name, defaultName: state.check.name,
      dims: state.check.object, legs: state.check.savedLegs)
  }
  private var proposedName: String {
    alreadyKept ? MyThings.cleanName(state.check.name)
      : MyThings.proposedName(state.home.things, typedName: name, defaultName: state.check.name)
  }
  private var canAdd: Bool {
    !alreadyKept && state.home.things.count < MyThings.max && state.check.object?.isValid == true
      && MyThings.canName(state.home.things, proposedName)
  }
  private var checklist: String {
    state.home.checklist(for: state.check)
  }
  var body: some View {
    Page {
      spaces
      movingDayList
      addThing
    }
    .onAppear { state.home.refreshThings() }
    .navigationTitle("My home").navigationBarTitleDisplayMode(.inline)
    .toolbar {
      if !state.home.things.isEmpty {
        ToolbarItem(placement: .topBarTrailing) {
          Button { sharing = true } label: { Image(systemName: "square.and.arrow.up") }
            .accessibilityLabel("Share moving day").accessibilityIdentifier("shareMovingDay")
        }
      }
    }
    .sheet(isPresented: $sharing) { ActivitySheet(items: [checklist]) }
    .alert("Rename or delete", isPresented: Binding(get: { editing != nil }, set: { if !$0 { editing = nil } })) {
      TextField("Object name", text: $renamed)
      Button("Rename") {
        if let editing { state.home.updateThings { [renamed] in MyThings.rename($0, oldName: editing, name: renamed) } }
        editing = nil
      }.disabled(!MyThings.canName(state.home.things, renamed, exceptName: editing))
      Button("Delete", role: .destructive) {
        if let editing { state.home.updateThings { MyThings.remove($0, name: editing) } }
        editing = nil
      }
      Button("Cancel", role: .cancel) { editing = nil }
    } message: {
      if !MyThings.cleanName(renamed).isEmpty && !MyThings.canName(state.home.things, renamed, exceptName: editing) {
        Text("You already have a thing with this name.")
      }
    }
    #if DEBUG
    .onAppear { if Demo.arguments["-demoShare"] == "1" { sharing = true } }
    #endif
  }
  private var spaces: some View {
    VStack(alignment: .leading, spacing: 12) {
      Eyebrow(text: "Your spaces")
      ForEach([Space.door, .hall, .lift, .boot, .stairs], id: \.self) { space in
        Button {
          state.check.space = space; state.path.append(.check)
        } label: {
          HStack {
            VStack(alignment: .leading, spacing: 4) {
              Text(space.label).font(.headline)
              Text(sizes(space)).font(.subheadline).monospacedDigit()
              if space == .boot, state.home.hasCar {
                Text(state.home.bootLabel).font(.caption).foregroundStyle(Ink.muted)
              } else if space == .lift, let missing = state.home.home(for: state.check).missingLift?.first {
                Text(missing.verificationLabel).font(.caption).foregroundStyle(Ink.muted)
              } else if space == .hall, let missing = state.home.home(for: state.check).missingHall?.first(where: { $0 != .hallHeight }) {
                // The line above gives the width and the turn, not the ceiling.
                Text(verbatim: missing.label + " ?").font(.caption).foregroundStyle(Ink.muted)
              } else if space == .stairs ? !state.check.restoredStairs.measured : !state.home.measured.contains(space) {
                Text("Typical, not measured").font(.caption).foregroundStyle(Ink.muted)
              }
            }
            Spacer()
            Image(systemName: "chevron.right").font(.caption)
          }.foregroundStyle(Ink.foreground).padding(.vertical, 4)
        }.buttonStyle(.plain)
      }
    }
  }
  private var movingDayList: some View {
    let rows = self.rows
    return VStack(alignment: .leading, spacing: 16) {
      Eyebrow(text: "Moving day")
      if rows.isEmpty {
        Text("Name your things once: on moving day, each one gets its answer for the door, the hallway, the elevator, the stairs and the car trunk.")
          .foregroundStyle(Ink.muted).accessibilityIdentifier("emptyHome")
      } else {
        if state.home.typicalEntry.isEmpty {
          Text("Into your home: \(rows.filter { $0.1.getsIn }.count) of \(rows.count)").font(.headline)
        } else {
          Text("Door and hallway at typical sizes until you measure yours in My home.").foregroundStyle(Ink.muted)
        }
        ForEach(rows, id: \.0.name) { thing, row in
          let verdict = state.home.verdict(row)
          VStack(alignment: .leading, spacing: 6) {
            Button { editing = thing.name; renamed = thing.name } label: {
              ThingHeading(name: thing.name, dimensions: thing.dims, unit: state.check.unit) {
                Image(systemName: "pencil").accessibilityLabel("Rename or delete")
              }
            }.buttonStyle(.plain)
            let result = answer(verdict)
            if let example = verdict.exampleTitle {
              Label(example, systemImage: "ruler").foregroundStyle(Ink.muted)
              Text(verbatim: result.text)
            } else {
              Label(result.text, systemImage: result.symbol).foregroundStyle(Ink.verdict(result.tone))
            }
            Button { state.open(thing, in: verdict.worst) } label: {
              TextAction(title: "See it in 3D: \(verdict.worst.label)")
            }
          }.foregroundStyle(Ink.foreground).padding(16)
            .frame(maxWidth: .infinity, alignment: .leading)
            .background(Ink.surface, in: RoundedRectangle(cornerRadius: 16))
        }
      }
    }
  }
  private func answer(_ verdict: HomeVerdict) -> (text: String, symbol: String, tone: VerdictTone) {
    if let blocked = verdict.blockedAt {
      let place = blocked.0 == .boot ? state.home.bootLabel : blocked.0.label
      return (String(localized: "Blocked at \(place)"), "xmark.circle", .fails)
    }
    if let pass = verdict.toVerify?.1 {
      return (pass.verificationLabel ?? String(localized: "Check the elevator entrance."),
        "questionmark.circle", .checkEntry)
    }
    return verdict.tight ? (String(localized: "A tight fit."), "exclamationmark.circle", .tight)
      : (String(localized: "It fits."), "checkmark.circle", .fits)
  }
  private var addThing: some View {
    VStack(alignment: .leading, spacing: 12) {
      if let object = state.check.object {
        Text("Keep this object (\(formatDimensions(object, state.check.unit))) for moving day").font(.subheadline)
      }
      TextField("Object name", text: $name, prompt: Text(verbatim: proposedName)).textFieldStyle(.roundedBorder).accessibilityIdentifier("thingName")
      if MyThings.hasNameConflict(state.home.things, typedName: name) {
        Text("You already have a thing with this name.").font(.footnote)
      } else if alreadyKept {
        Text("Kept for moving day").font(.footnote).accessibilityIdentifier("thingKept")
      }
      if state.home.things.count >= MyThings.max { Text("Your list is full (30 objects).").font(.footnote) }
      Button("Keep") {
        if canAdd, state.keepCurrent(typedName: name) { name = "" }
      }.buttonStyle(PrimaryAction()).disabled(!canAdd).accessibilityIdentifier("addThing")
      Text("On this device only.").font(.footnote).foregroundStyle(Ink.muted)
    }
  }
  private func sizes(_ space: Space) -> String {
    let home = state.home.home(for: state.check), u = state.check.unit
    switch space {
    case .door: return formatWidthHeight(home.door.widthCm, home.door.heightCm, u)
    case .hall: return String(localized: "\(formatLength(home.hall.widthCm, u)) wide, \(formatLength(home.hall.turnWidthCm, u)) after the turn")
    case .stairs:
      let flight = state.check.restoredStairs.stairs
      return formatWidthHeight(flight.widthCm, flight.headroomCm, u)
    case .lift:
      let fields: [MeasureField] = [.liftWidth, .liftDepth, .liftHeight]
      return fields.compactMap { state.check.inputs[$0]?.cm }.map { formatNumber($0, u) }.joined(separator: " × ") + " \(u.symbol)"
    case .boot: return String(localized: "Opening \(formatNumber(home.boot.openingWidthCm, u)) × \(formatLength(home.boot.openingHeightCm, u))")
    }
  }
}
