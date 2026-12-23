import SwiftUI
import UIKit
import WillItFitCore
import WillItFitAppModel

struct HomeView: View {
  @Environment(AppState.self) private var state
  @State private var customOpen = false
  private let columns = [GridItem(.adaptive(minimum: 150), spacing: 14)]
  var body: some View {
    @Bindable var state = state
    Page {
      Eyebrow(text: "Before you lift")
      VStack(alignment: .leading, spacing: 10) {
        Text("Will it fit?").font(.system(size: 40, weight: .bold)).accessibilityAddTraits(.isHeader)
        Text("Door, Hallway, Stairs, Elevator, Car trunk. Pick the object.")
          .font(.title3).foregroundStyle(Ink.muted)
      }
      NavigationLink(value: Route.myHome) { TextAction(title: "My home") }
        .accessibilityIdentifier("myHome")
      LazyVGrid(columns: columns, spacing: 14) {
        ForEach(Preset.allCases, id: \.self) { preset in
          Button { state.open(preset) } label: { PresetTile(preset: preset, unit: state.check.unit) }
            .buttonStyle(.plain).accessibilityIdentifier("preset_\(preset.id)")
        }
      }
      VStack(alignment: .leading, spacing: 16) {
        Button { withAnimation { customOpen.toggle() } } label: {
          HStack {
            Label("Your own sizes", systemImage: "ruler").font(.headline)
            Spacer()
            Image(systemName: customOpen ? "chevron.up" : "chevron.down").foregroundStyle(Ink.muted)
          }
        }.foregroundStyle(Ink.foreground).accessibilityIdentifier("customToggle")
        if customOpen {
          TextField("Object name", text: Binding(get: { state.check.name }, set: { state.check.name = $0 }))
            .font(.title3).accessibilityIdentifier("objectName")
          UnitPicker()
          ForEach(MeasureField.object, id: \.self) { LengthRow(field: $0, check: $state.check) }
          Button { state.path.append(.check) } label: {
            HStack { Text("Door, Hallway, Stairs, Elevator, Car trunk?"); Spacer(); Image(systemName: "arrow.right") }
          }.buttonStyle(PrimaryAction()).disabled(state.check.object == nil).accessibilityIdentifier("checkFit")
          Text("A rectangular estimate. Measure the narrowest point, packaging included.")
            .font(.footnote).foregroundStyle(Ink.muted)
        }
      }
      .padding(18).background(Ink.surface, in: RoundedRectangle(cornerRadius: 16))
    }
    .navigationTitle("Will It Fit").navigationBarTitleDisplayMode(.inline)
    .toolbar {
      ToolbarItem(placement: .topBarTrailing) {
        Button { state.path.append(.settings) } label: { Image(systemName: "slider.horizontal.3") }
          .accessibilityLabel("Settings")
      }
    }
  }
}

struct PresetTile: View {
  let preset: Preset
  let unit: LengthUnit
  @Environment(\.dynamicTypeSize) private var dynamicTypeSize
  var body: some View {
    VStack(alignment: .leading, spacing: 6) {
      Image("preset_\(preset.id)").resizable().scaledToFit().frame(height: 96).frame(maxWidth: .infinity)
        .accessibilityHidden(true)
      // Both keep their full height: without it, large text cut one of them (two sofas both named "Canapé…").
      Text(preset.label).font(.subheadline.weight(.semibold)).foregroundStyle(Ink.foreground)
        .fixedSize(horizontal: false, vertical: true)
      Text(formatDimensions(preset.dimensions, unit)).font(.caption).monospacedDigit().foregroundStyle(Ink.muted)
        .lineLimit(dynamicTypeSize.isAccessibilitySize ? nil : 1).minimumScaleFactor(0.8)
        .fixedSize(horizontal: false, vertical: true)
    }
    .padding(12).frame(maxWidth: .infinity, alignment: .leading)
    .background(Ink.surface, in: RoundedRectangle(cornerRadius: 16))
    .contentShape(RoundedRectangle(cornerRadius: 16))
  }
}

struct UnitPicker: View {
  @Environment(AppState.self) private var state
  var body: some View {
    Picker("Units", selection: Binding(get: { state.check.unit }, set: { state.setUnit($0) })) {
      Text("Centimeters").tag(LengthUnit.cm)
      Text("Inches").tag(LengthUnit.inch)
    }.pickerStyle(.segmented).accessibilityIdentifier("units")
  }
}

/// Android's fit screen: the 3D stage on top, the sheet below with the spaces, the object,
/// the answer and the sizes of the space.
struct CheckView: View {
  @Environment(AppState.self) private var state
  @Environment(\.colorScheme) private var scheme
  @StateObject private var stage = StageHandle()
  @State private var share: ShareImage?
  @State private var sharing = false
  private static let order = Space.allCases
  var body: some View {
    Group {
      if state.check.needsSpaceChoice {
        Page {
          Text(verbatim: state.check.name).font(.title2)
          if let object = state.check.object {
            Text(verbatim: formatDimensions(object, state.check.unit))
          }
          ForEach(Self.order, id: \.self) { space in
            Button(space.label) { state.check.space = space }.buttonStyle(SecondaryAction())
          }
        }
      } else {
        checkContent
      }
    }
    .navigationTitle(state.check.checkTitle).navigationBarTitleDisplayMode(.inline)
  }

  private var checkContent: some View {
    GeometryReader { geo in
      let answer = state.check.answer(isExample: state.exampleTitle != nil)
      let stageHeight = max(260, geo.size.height * 0.42)
      #if DEBUG
      let captureLegs = Demo.arguments["-demo"]?.hasPrefix("legs-") == true
      let visibleStageHeight = captureLegs && geo.size.height < 1000 ? CGFloat(260) : stageHeight
      #else
      let visibleStageHeight = stageHeight
      #endif
      VStack(spacing: 0) {
        if state.check.space != .stairs {
          Group {
            if let hall = answer?.hall {
              HallPlan(object: hall.0, hall: hall.1, verdict: hall.2, unit: state.check.unit, name: state.check.name, isExample: state.exampleTitle != nil)
                .clipShape(RoundedRectangle(cornerRadius: 18, style: .continuous)).padding(.horizontal, 16)
            } else if let content = answer?.stage {
              FitStage(content: content, handle: stage, unit: state.check.unit)
            } else {
              ZStack {
                Ink.stage
                Text("Enter valid sizes to see it in 3D.").foregroundStyle(Ink.muted)
              }
            }
          }
          .frame(height: visibleStageHeight).frame(maxWidth: .infinity).background(Ink.stage)
        }
        sheet(answer)
      }
    }
    .background(Ink.background)
    .toolbar {
      ToolbarItem(placement: .topBarTrailing) {
        Button {
          let check = state.check, appearance = scheme, exampleTitle = state.exampleTitle
          sharing = true
          Task { await makeCard(check: check, scheme: appearance, exampleTitle: exampleTitle) }
        } label: { Image(systemName: "square.and.arrow.up") }
          .accessibilityLabel("Share the answer").disabled(sharing || state.check.answer() == nil)
          .accessibilityIdentifier("shareAnswer")
      }
    }
    .sheet(item: $share) { item in
      ActivitySheet(items: item.activityItems)
    }
    #if DEBUG
    .task {
      guard Demo.card else { return }
      try? await Task.sleep(nanoseconds: 3_000_000_000)
      guard let card = await shareCard(check: state.check, scheme: scheme, exampleTitle: state.exampleTitle), let data = card.image.pngData() else { return }
      let url = FileManager.default.urls(for: .documentDirectory, in: .userDomainMask)[0].appendingPathComponent("card.png")
      try? data.write(to: url)
    }
    #endif
  }

  /// Five spaces do not fit equal segments in every language (French "Ascenseur" sets the width
  /// of all five), so this picker alone sizes its segments by their content.
  private var spacePicker: some View {
    ContentWidthSegments(
      titles: Self.order.map(\.label),
      selection: Binding(
        get: { Self.order.firstIndex(of: state.check.space) ?? 0 },
        set: { state.check.space = Self.order[$0] }),
      identifier: "space")
  }

  @ViewBuilder private func sheet(_ answer: FitAnswer?) -> some View {
    @Bindable var state = state
    ScrollView {
      VStack(alignment: .leading, spacing: 22) {
        ViewThatFits(in: .horizontal) {
          spacePicker
          ScrollView(.horizontal) { spacePicker.fixedSize() }
            .defaultScrollAnchor(UnitPoint(
              x: CGFloat(Self.order.firstIndex(of: state.check.space) ?? 0) / CGFloat(max(Self.order.count - 1, 1)),
              y: 0.5))
        }
        if let object = state.check.carriedObject {
          VStack(alignment: .leading, spacing: 6) {
            Text(verbatim: "\(state.check.name) · \(formatDimensions(object, state.check.unit))\(state.check.legsNote)")
              .monospacedDigit().foregroundStyle(Ink.muted)
            Button { state.path = [] } label: { TextAction(title: "Change object or sizes") }.font(.subheadline.weight(.semibold))
          }
        }
        if let answer { CheckAnswerView(answer: answer, exampleTitle: state.exampleTitle) }
        else if state.check.space == .stairs { Text("Enter the stairs sizes").foregroundStyle(Ink.muted) }
        else { Text("Complete valid sizes to see the answer.").foregroundStyle(Ink.muted) }
        if state.check.legsOffCm > 0 || state.check.legsNeeded != nil {
          LegsCard()
        }
        if state.check.space == .boot { CarPicker() }
        else {
          VStack(spacing: 14) {
            ForEach(MeasureField.space(state.check.space), id: \.self) { LengthRow(field: $0, check: $state.check) }
          }
          if state.check.space == .stairs {
            Toggle("Turns on a landing", isOn: Binding(get: { state.check.restoredStairs.stairs.turn },
              set: { state.check.setStairsTurn($0) }))
              .accessibilityIdentifier("stairsTurn")
          }
          UnitPicker()
        }
        NavigationLink(value: Route.place) {
          Label("See it in your room with AR", systemImage: "arkit").font(.headline)
        }.buttonStyle(SecondaryAction()).accessibilityIdentifier("placeAR").disabled(state.check.object == nil)
        if MeasureField.offersMeasurement(state.check.space) {
          NavigationLink(value: Route.measure) {
            Label(measureLabel, systemImage: "ruler")
              .font(.headline)
          }.buttonStyle(SecondaryAction()).accessibilityIdentifier("measureAR")
        }
        Text(note).font(.footnote).foregroundStyle(Ink.muted)
      }
      .frame(maxWidth: 640, alignment: .leading).padding(.horizontal, 24).padding(.top, 20).padding(.bottom, 48)
      .frame(maxWidth: .infinity)
    }
    .scrollDismissesKeyboard(.interactively)
    .background(Ink.background).foregroundStyle(Ink.foreground)
    .keyboardDoneButton()
  }

  private var note: String {
    switch state.check.space {
    case .door: return String(localized: "Measure the opening at its narrowest, frame to frame. Allow room for hands and handles.")
    case .hall: return String(localized: "Wall to wall at the narrowest point. Turning through a door? Enter its width as Width after turn. Carried level, without tilting.")
    case .lift: return String(localized: "Door and cabin, inside the rails. Elevator checks assume an open lobby and a level carry: the object is not tilted in the doorway.")
    case .stairs: return String(localized: "Straight flights and quarter landings. Spiral stairs aren't covered.")
    case .boot: return String(localized: "Check your model year, trim and the narrowest point of the opening.")
    }
  }

  private var measureLabel: String {
    switch state.check.space {
    case .door: return String(localized: "Measure the door with AR")
    case .lift: return String(localized: "Measure the elevator with AR")
    case .stairs: return String(localized: "Measure the stairs")
    case .hall, .boot: return String(localized: "Measure the hallway with AR")
    }
  }

  private func makeCard(check: CheckViewModel, scheme: ColorScheme, exampleTitle: String?) async {
    defer { sharing = false }
    share = await shareCard(check: check, scheme: scheme, exampleTitle: exampleTitle)
  }

  private func shareCard(check: CheckViewModel, scheme: ColorScheme, exampleTitle: String?) async -> ShareImage? {
    guard let answer = check.answer(isExample: exampleTitle != nil), let object = check.carriedObject else { return nil }
    let dark = scheme == .dark
    var picture: UIImage?
    if let hall = answer.hall {
      let plan = HallPlan(object: hall.0, hall: hall.1, verdict: hall.2, unit: check.unit, name: check.name, isExample: exampleTitle != nil)
        .padding(40).frame(width: 1080, height: 1330).background(Ink.adaptiveResolved(0xF4F3EF, 0x1F2023, dark))
        .environment(\.colorScheme, scheme)
      let r = ImageRenderer(content: plan); r.scale = 1
      picture = r.uiImage
    } else if let content = answer.stage {
      guard let image = await stage.snapshot(for: content, dark: dark),
        state.check.answer(isExample: state.exampleTitle != nil)?.stage == content else { return nil }
      picture = image
    }
    let card = ShareCard(picture: picture, answer: answer, objectName: check.name,
      objectSizes: formatDimensions(object, check.unit) + check.legsNote
        + (check.space == .boot ? " · \(check.carLabel)" : ""),
      space: check.space.label, dark: dark, exampleTitle: exampleTitle)
    guard let image = ShareCard.render(card) else { return nil }
    return ShareImage.card(image: image, answer: answer, unit: check.unit, isExample: exampleTitle != nil,
      bootPreset: check.importedBoot == nil && check.catalogueCarID == nil ? check.car : nil,
      catalogueCarID: check.catalogueCarID)
  }
}

struct CheckAnswerView: View {
  @Environment(AppState.self) private var state
  private var kept: Bool {
    guard let object = state.check.object else { return false }
    return MyThings.contains(state.home.things, name: state.check.name, dims: object)
  }
  @State private var full = false
  let answer: FitAnswer
  let exampleTitle: String?
  var body: some View {
    AnswerView(headline: exampleTitle ?? answer.headline, tone: answer.tone, isExample: exampleTitle != nil) {
      if exampleTitle != nil { Text(verbatim: answer.headline) }
      Text(verbatim: answer.detail).font(.body).monospacedDigit()
      if exampleTitle != nil {
        Text("Enter your own measurements in the fields below.").foregroundStyle(Ink.muted)
      }
      Button {
        if let object = state.check.object {
          full = !state.home.keep(name: state.check.name, dims: object)
        }
      } label: { TextAction(title: kept ? "Kept for moving day" : "Keep for moving day") }
        .accessibilityIdentifier("keepForMovingDay")
        .disabled(state.check.object?.isValid != true || MyThings.cleanName(state.check.name).isEmpty)
        .onChange(of: state.check.object) { _, _ in full = false }
        .onChange(of: state.check.name) { _, _ in full = false }
      if full { Text("Your list is full (30 objects).").font(.footnote) }
    }
  }
}

struct CarPicker: View {
  @Environment(AppState.self) private var state
  var body: some View {
    VStack(alignment: .leading, spacing: 10) {
      TextField("Find your car", text: $query)
        .textFieldStyle(.roundedBorder)
        .autocorrectionDisabled()
        .accessibilityIdentifier("carSearch")
      ScrollView {
        LazyVStack(alignment: .leading, spacing: 10) {
          if query.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty {
            if let saved = state.home.catalogueCar { catalogueRow(saved) }
            ForEach(presets, id: \.self) { car in
              Button { state.selectCar(car) } label: {
                HStack {
                  Text(verbatim: car.label)
                  Spacer()
                  if state.check.importedBoot == nil && state.check.catalogueCarID == nil && state.check.car == car {
                    Image(systemName: "checkmark")
                  }
                }
              }
            }
          } else {
            let results = CarCatalogue.search(query)
            ForEach(results) { car in catalogueRow(car) }
            if results.isEmpty { Text("No cars found").foregroundStyle(Ink.muted) }
          }
        }.padding(.vertical, 4)
      }.frame(maxHeight: 230).accessibilityIdentifier("carPicker")
      Text(state.check.carLabel).font(.headline)
      if state.check.importedBoot == nil { estimate }
      let b = state.check.boot
      let u = state.check.unit
      Text("Opening \(formatLength(b.openingWidthCm, u)) × \(formatLength(b.openingHeightCm, u))")
        .monospacedDigit()
      Text(verbatim: String(localized: "Inside \(formatLength(b.lengthCm, u)) long × \(formatLength(b.widthCm, u)) wide × \(formatLength(b.heightCm, u)) high")
           + (b.seatsDownLengthCm.map { String(localized: " · \(formatLength($0, u)) seats down") } ?? ""))
        .monospacedDigit().foregroundStyle(Ink.muted)
      // The source, read as text and aligned like the rest; the link stays short.
      if state.check.importedBoot == nil {
        if let car = state.check.catalogueCar {
          ForEach(car.sources, id: \.url) { source in
            if let url = URL(string: source.url) {
              Link(source.source, destination: url).font(.footnote)
            }
          }
        } else {
          Text(state.check.car.provenance).font(.footnote).foregroundStyle(Ink.muted)
            .multilineTextAlignment(.leading).fixedSize(horizontal: false, vertical: true)
          if let source = state.check.car.sourceUrl, let url = URL(string: source) {
            Link(destination: url) { TextAction(title: "Where these sizes come from", external: true) }.font(.footnote.weight(.semibold))
          }
        }
      }
      UnitPicker()
    }.onAppear {
      #if DEBUG
      if let search = Demo.arguments["-demoSearch"] { query = search }
      #endif
    }
  }

  @State private var query = ""
  private var presets: [BootPreset] {
    let saved = state.home.car.map { [$0] } ?? []
    return saved + BootPreset.allCases.filter { !saved.contains($0) }
  }
  private func catalogueRow(_ car: CatalogueCar) -> some View {
    VStack(alignment: .leading, spacing: 4) {
      Button { state.selectCar(car) } label: {
        HStack {
          Text(car.title).multilineTextAlignment(.leading)
          Spacer()
          if state.check.catalogueCarID == car.id { Image(systemName: "checkmark") }
        }
      }
      ForEach(car.sources, id: \.url) { source in
        if let url = URL(string: source.url) { Link(source.source, destination: url).font(.caption) }
      }
    }
  }

  private var estimate: some View {
    Group {
      if let car = state.check.catalogueCar {
        ForEach(BootMeasure.allCases.filter { car.estimated.contains($0) }, id: \.self) { measure in
          Text("\(measure.label): estimated").font(.footnote).foregroundStyle(Ink.muted)
        }
      } else if state.check.car.generic {
        Text("Estimated planning values. Measure your own car to confirm.").font(.footnote).foregroundStyle(Ink.muted)
      }
    }
  }
}

extension BootPreset {
  /// A model keeps its name; a typical car is said in the person's language.
  var label: String {
    switch self {
    case .city: String(localized: "City car")
    case .compact: String(localized: "Compact hatchback")
    case .genericEstate: String(localized: "Station wagon")
    case .suv: String(localized: "SUV")
    case .van: String(localized: "Cargo van")
    default: title
    }
  }
}

extension CheckViewModel {
  var carLabel: String { importedBoot == nil ? (catalogueCar?.title ?? car.label) : String(localized: "Car trunk") }
}

struct SettingsView: View {
  var body: some View {
    Page {
      Eyebrow(text: "Make it yours")
      Text("Settings").font(.largeTitle.weight(.semibold))
      UnitPicker()
      Divider()
      Text("Free, offline, no account and no ads. Camera measurements stay on this device.").foregroundStyle(Ink.muted)
      Link(destination: URL(string: "https://thomasgorisse.github.io/willitfit/privacy/")!) { TextAction(title: "Privacy policy", external: true) }
      Text("3D models: sofas by Amazon.com (Amazon Berkeley Objects) and Filipe Soares, bicycle by TheDrone, CC BY 4.0. Studio light: Poly Haven, CC0.")
        .font(.footnote).foregroundStyle(Ink.muted)
      Text("Will It Fit · \(Bundle.main.object(forInfoDictionaryKey: "CFBundleShortVersionString") as? String ?? "")")
        .font(.footnote).foregroundStyle(Ink.muted)
    }.navigationTitle("Settings").navigationBarTitleDisplayMode(.inline)
  }
}

/// The system segmented control, with segment widths apportioned by content.
private struct ContentWidthSegments: UIViewRepresentable {
  let titles: [String]
  @Binding var selection: Int
  let identifier: String

  func makeUIView(context: Context) -> UISegmentedControl {
    let control = UISegmentedControl(items: titles)
    control.apportionsSegmentWidthsByContent = true
    control.accessibilityIdentifier = identifier
    control.setContentHuggingPriority(.defaultLow, for: .horizontal)
    control.addTarget(context.coordinator, action: #selector(Coordinator.changed(_:)), for: .valueChanged)
    return control
  }

  func updateUIView(_ control: UISegmentedControl, context: Context) {
    context.coordinator.selection = $selection
    for (index, title) in titles.enumerated() where control.titleForSegment(at: index) != title {
      control.setTitle(title, forSegmentAt: index)
    }
    if control.selectedSegmentIndex != selection { control.selectedSegmentIndex = selection }
  }

  func makeCoordinator() -> Coordinator { Coordinator(selection: $selection) }

  final class Coordinator: NSObject {
    var selection: Binding<Int>
    init(selection: Binding<Int>) { self.selection = selection }
    @objc func changed(_ control: UISegmentedControl) { selection.wrappedValue = control.selectedSegmentIndex }
  }
}

extension CheckViewModel {
  var legsNote: String {
    guard legsOffCm > 0 else { return "" }
    let height = (legsTypical ? "≈\u{00A0}" : "") + legsHeight
    return " · " + String(localized: "without its legs (\(height))")
  }
}

private struct LegsCard: View {
  @Environment(AppState.self) private var state
  @Environment(\.dynamicTypeSize) private var dynamicTypeSize

  private var stepper: some View {
    HStack(spacing: 0) {
      Button { state.check.stepLegs(-1) } label: {
        Image(systemName: "minus").frame(minWidth: 44, minHeight: 44)
      }
      .accessibilityLabel("Shorter legs")
      .disabled(state.check.steppedLegs(-1) == nil)
      Text(verbatim: state.check.legsHeight)
        .monospacedDigit()
      Button { state.check.stepLegs(1) } label: {
        Image(systemName: "plus").frame(minWidth: 44, minHeight: 44)
      }
      .accessibilityLabel("Taller legs")
      .disabled(state.check.steppedLegs(1) == nil)
    }
    .buttonStyle(.borderless)
    .background(Ink.background, in: Capsule())
  }

  var body: some View {
    let typical = state.check.legsOffCm > 0 && state.check.legsTypical
    VStack(alignment: .leading, spacing: 10) {
      if state.check.legsOffCm > 0 {
        if dynamicTypeSize.isAccessibilitySize {
          VStack(alignment: .leading) { Text("Leg height").font(.headline); stepper }
        } else {
          ViewThatFits(in: .horizontal) {
            HStack { Text("Leg height").font(.headline); Spacer(); stepper }
            VStack(alignment: .leading) { Text("Leg height").font(.headline); stepper }
          }
        }
        if typical {
          let height = state.check.legsHeight
          if state.check.legsUsual {
            Text("\(height) is a typical height: measure yours.").font(.footnote)
          } else if state.check.legsEstimated, let tone = state.check.verdict?.tone, tone == .fits || tone == .tight {
            Text("If they are \(height) or taller, the answer is yes.").font(.footnote)
          }
        }
        Button { state.check.putLegsBack() } label: { TextAction(title: "Put its legs back") }
          .frame(minHeight: 44)
      } else if let needed = state.check.legsWithRoom {
        let height = formatLength(needed, state.check.unit)
        Text("Do its legs come off?").font(.headline)
        Text("If they are \(height) or taller, the answer is yes.").foregroundStyle(Ink.muted)
        Button("Check without its legs") { state.check.takeLegsOff() }
          .buttonStyle(PrimaryAction()).accessibilityIdentifier("legs_off")
      }
    }
    .frame(maxWidth: .infinity, alignment: .leading)
    .padding(16)
    .background(typical ? Ink.adaptive(0xFFF0D5, 0x392A13) : Ink.surface, in: RoundedRectangle(cornerRadius: 12))
    .overlay {
      if typical {
        RoundedRectangle(cornerRadius: 12).strokeBorder(Ink.verdict(.tight), lineWidth: 1)
      }
    }
  }
}
