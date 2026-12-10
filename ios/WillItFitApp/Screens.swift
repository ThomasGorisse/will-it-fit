import SwiftUI
import UIKit
import StoreKit
import WillItFitCore
import WillItFitAppModel

/// Android 3.1.0+ is free at 100 % (`PremiumPolicy.PREMIUM_ON = false`); iOS mirrors it. The
/// Move & Buy Pass code stays ready behind this switch.
enum Premium { static let on = false }

struct HomeView: View {
  @Environment(AppState.self) private var state
  @State private var customOpen = false
  private let columns = [GridItem(.adaptive(minimum: 150), spacing: 14)]
  var body: some View {
    Page {
      Eyebrow(text: "Before you lift")
      VStack(alignment: .leading, spacing: 10) {
        Text("Will it fit?").font(.system(size: 40, weight: .bold)).accessibilityAddTraits(.isHeader)
        Text("Door, Hallway, Stairs, Lift, Car boot. Pick the object.")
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
          ForEach(MeasureField.object, id: \.self) { LengthRow(field: $0) }
          Button { state.path.append(.check) } label: {
            HStack { Text("Door, Hallway, Stairs, Lift, Car boot?"); Spacer(); Image(systemName: "arrow.right") }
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
  var body: some View {
    VStack(alignment: .leading, spacing: 6) {
      Image("preset_\(preset.id)").resizable().scaledToFit().frame(height: 96).frame(maxWidth: .infinity)
        .accessibilityHidden(true)
      Text(preset.label).font(.subheadline.weight(.semibold)).foregroundStyle(Ink.foreground)
      Text(formatDimensions(preset.dimensions, unit)).font(.caption).monospacedDigit().foregroundStyle(Ink.muted)
        .lineLimit(1).minimumScaleFactor(0.8)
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
      Text("Centimetres").tag(LengthUnit.cm)
      Text("Inches").tag(LengthUnit.inch)
    }.pickerStyle(.segmented).accessibilityIdentifier("units")
  }
}
struct LengthRow: View {
  @Environment(AppState.self) private var state
  let field: MeasureField
  var body: some View {
    VStack(alignment: .leading, spacing: 6) {
      HStack(alignment: .firstTextBaseline) {
        Text(field.label)
        Spacer()
        TextField(field.label, text: Binding(get: { state.check.inputs[field]?.text ?? "" }, set: { state.check.edit(field, text: $0) }))
          .keyboardType(.decimalPad).multilineTextAlignment(.trailing).monospacedDigit()
          .frame(maxWidth: 150).accessibilityIdentifier(field.rawValue)
        Text(state.check.unit.symbol).foregroundStyle(Ink.muted).frame(width: 26, alignment: .trailing)
      }
      if state.check.inputs[field]?.cm == nil {
        Group {
          if let range = field.stepRangeText(in: state.check.unit) { Text(verbatim: range) }
          else { Text("Use a dimension equivalent to 1–1000 cm.") }
        }.font(.caption).foregroundStyle(Ink.verdict(.fails))
      }
      Divider()
    }
  }
}

struct FeatureGate<Content: View>: View {
  @Environment(PassStore.self) private var pass
  @Environment(AppState.self) private var state
  let feature: PassFeature
  @ViewBuilder var content: Content
  var body: some View {
    if !Premium.on { content } else {
      TimelineView(.periodic(from: .now, by: 1)) { timeline in
        if pass.entitlement.allows(feature, at: timeline.date) { content }
        else {
          VStack(alignment: .leading, spacing: 20) {
            Eyebrow(text: "Move & Buy Pass")
            Text("Every tight spot.").font(.largeTitle.weight(.semibold))
            Text("Unlock hallway turns, lifts, car boots and their AR tape. Door checks stay free.")
              .foregroundStyle(Ink.muted)
            Button("Choose a pass") { state.showPass = true }.buttonStyle(PrimaryAction())
          }.padding(24).frame(maxWidth: 640).frame(maxWidth: .infinity, maxHeight: .infinity)
            .background(Ink.background)
        }
      }
    }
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
      VStack(spacing: 0) {
        if state.check.space != .stairs {
          Group {
            if let hall = answer?.hall {
              HallPlan(object: hall.0, hall: hall.1, verdict: hall.2, unit: state.check.unit, name: state.check.name, isExample: state.exampleTitle != nil)
                .clipShape(RoundedRectangle(cornerRadius: 18, style: .continuous)).padding(.horizontal, 16)
            } else if let content = answer?.stage {
              FitStage(content: content, handle: stage)
            } else {
              ZStack {
                Ink.stage
                Text("Enter valid sizes to see it in 3D.").foregroundStyle(Ink.muted)
              }
            }
          }
          .frame(height: stageHeight).frame(maxWidth: .infinity).background(Ink.stage)
        }
        FeatureGate(feature: state.check.space.passFeature) {
          sheet(answer)
        }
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
    ScrollView {
      VStack(alignment: .leading, spacing: 22) {
        ViewThatFits(in: .horizontal) {
          spacePicker
          ScrollView(.horizontal) { spacePicker.fixedSize() }
            .defaultScrollAnchor(UnitPoint(
              x: CGFloat(Self.order.firstIndex(of: state.check.space) ?? 0) / CGFloat(max(Self.order.count - 1, 1)),
              y: 0.5))
        }
        if let object = state.check.object {
          VStack(alignment: .leading, spacing: 6) {
            Text(verbatim: "\(state.check.name) · \(formatDimensions(object, state.check.unit))")
              .monospacedDigit().foregroundStyle(Ink.muted)
            Button { state.path = [] } label: { TextAction(title: "Change object or sizes") }.font(.subheadline.weight(.semibold))
          }
        }
        if let answer { AnswerView(answer: answer, exampleTitle: state.exampleTitle) }
        else if state.check.space == .stairs { Text("Enter the stairs sizes").foregroundStyle(Ink.muted) }
        else { Text("Complete valid sizes to see the answer.").foregroundStyle(Ink.muted) }
        if state.check.space == .door && state.check.object?.shape == .sofa {
          Text("This check uses the full dimensions of your sofa. If you remove its legs, enter the new height and check again.").font(.footnote).foregroundStyle(Ink.muted)
        }
        if state.check.space == .boot { CarPicker() }
        else {
          VStack(spacing: 14) {
            ForEach(MeasureField.space(state.check.space), id: \.self) { LengthRow(field: $0) }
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
    .toolbar {
      ToolbarItemGroup(placement: .keyboard) {
        Spacer()
        Button("Done") {
          UIApplication.shared.sendAction(#selector(UIResponder.resignFirstResponder), to: nil, from: nil, for: nil)
        }
      }
    }
  }

  private var note: String {
    switch state.check.space {
    case .door: return String(localized: "Measure the opening at its narrowest, frame to frame. Allow room for hands and handles.")
    case .hall: return String(localized: "Wall to wall at the narrowest point. Turning through a door? Enter its width as Width after turn. Carried level, without tilting.")
    case .lift: return String(localized: "Door and cabin, inside the rails. Lift checks assume an open lobby and a level carry: the object is not tilted in the doorway.")
    case .stairs: return String(localized: "Straight flights and quarter landings. Spiral stairs aren't covered.")
    case .boot: return String(localized: "Check your model year, trim and the narrowest point of the opening.")
    }
  }

  private var measureLabel: String {
    switch state.check.space {
    case .door: return String(localized: "Measure the door with AR")
    case .lift: return String(localized: "Measure the lift with AR")
    case .stairs: return String(localized: "Measure the stairs")
    case .hall, .boot: return String(localized: "Measure the hallway with AR")
    }
  }

  /// The flight the verdict used, for the share card: stairs have no 3D view or plan to show.
  private func stairsMeasures(_ stairs: Stairs?, _ unit: LengthUnit) -> [(label: String, value: String)] {
    guard let stairs else { return [] }
    // Tenths, as formatMargin writes them: a 17.5 cm step must not read 18 cm on the card.
    func length(_ cm: Float) -> String {
      let tenths = Int((unit.fromCm(cm) * 10).rounded())
      let number = tenths % 10 == 0 ? String(tenths / 10) : "\(tenths / 10).\(tenths % 10)"
      return "\(number) \(unit.symbol)"
    }
    var rows: [(label: String, value: String)] = [
      (MeasureField.stairsWidth.label, length(stairs.widthCm)),
      (MeasureField.stairsHeadroom.label, length(stairs.headroomCm)),
      (MeasureField.stairsRise.label, length(stairs.riseCm)),
      (MeasureField.stairsGoing.label, length(stairs.goingCm)),
    ]
    if stairs.turn { rows.append((String(localized: "Turns on a landing"), "")) }
    return rows
  }

  private func makeCard(check: CheckViewModel, scheme: ColorScheme, exampleTitle: String?) async {
    defer { sharing = false }
    share = await shareCard(check: check, scheme: scheme, exampleTitle: exampleTitle)
  }

  private func shareCard(check: CheckViewModel, scheme: ColorScheme, exampleTitle: String?) async -> ShareImage? {
    guard let answer = check.answer(isExample: exampleTitle != nil), let object = check.object else { return nil }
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
      objectSizes: formatDimensions(object, check.unit)
        + (check.space == .boot ? " · \(check.carLabel)" : ""),
      space: check.space.label, dark: dark, exampleTitle: exampleTitle,
      measures: picture == nil ? stairsMeasures(answer.stairsCheck?.stairs, check.unit) : [])
    guard let image = ShareCard.render(card) else { return nil }
    return ShareImage.card(image: image, answer: answer, unit: check.unit, isExample: exampleTitle != nil,
      bootPreset: check.importedBoot == nil ? check.car : nil)
  }
}

struct AnswerView: View {
  @Environment(AppState.self) private var state
  private var kept: Bool {
    guard let object = state.check.object else { return false }
    return MyThings.contains(state.home.things, name: state.check.name, dims: object)
  }
  @State private var full = false
  let answer: FitAnswer
  let exampleTitle: String?
  var body: some View {
    VStack(alignment: .leading, spacing: 8) {
      HStack(alignment: .firstTextBaseline, spacing: 12) {
        Image(systemName: exampleTitle == nil ? answer.tone.symbol : "ruler")
          .font(.title.weight(.medium)).foregroundStyle(exampleTitle == nil ? Ink.verdict(answer.tone) : Ink.muted)
        Text(verbatim: exampleTitle ?? answer.headline).font(.title2.weight(.semibold)).accessibilityIdentifier("verdict")
      }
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
      Menu {
        ForEach(BootPreset.vehicles, id: \.self) { car in
          Button { state.selectCar(car) } label: {
            if state.check.importedBoot == nil && state.check.car == car {
              Label(car.title, systemImage: "checkmark")
            } else { Text(car.title) }
          }
          .multilineTextAlignment(.leading).fixedSize(horizontal: false, vertical: true)
        }
      } label: {
        HStack(spacing: 6) {
          Text(state.check.carLabel).font(.headline).multilineTextAlignment(.leading)
            .fixedSize(horizontal: false, vertical: true)
          Image(systemName: "chevron.down").font(.footnote.weight(.bold))
        }
      }.accessibilityIdentifier("carPicker")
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
        Text(state.check.car.provenance).font(.footnote).foregroundStyle(Ink.muted)
          .multilineTextAlignment(.leading).fixedSize(horizontal: false, vertical: true)
        if let source = state.check.car.sourceUrl, let url = URL(string: source) {
          Link(destination: url) { TextAction(title: "Where these sizes come from", external: true) }.font(.footnote.weight(.semibold))
        }
      }
      UnitPicker()
    }
  }

  private var estimate: some View {
    Group {
      if state.check.car.generic {
        Text("Estimated planning values. Measure your own car to confirm.").font(.footnote).foregroundStyle(Ink.muted)
      }
    }
  }
}

extension CheckViewModel {
  var carLabel: String { importedBoot == nil ? car.title : String(localized: "Car boot") }
}

struct PassView: View {
  @Environment(PassStore.self) private var pass
  @Environment(\.dismiss) private var dismiss
  var body: some View {
    NavigationStack {
      Page {
        Eyebrow(text: "Move & Buy Pass")
        Text("A little certainty.\nFor the big move.").font(.largeTitle.weight(.semibold))
        Text("Hallway turns. Lift cabins. Twenty car boots in 3D. AR tape for your hallway.")
          .font(.title3).foregroundStyle(Ink.muted)
        Text("Door checks, room scans and sharing stay free.").foregroundStyle(Ink.muted)
        TimelineView(.periodic(from: .now, by: 1)) { context in
          if pass.entitlement.isActive(at: context.date) {
            Text(pass.entitlement.lifetime ? "Lifetime pass active" : "Your 7-day pass is active")
              .font(.headline)
            Button("Continue") { dismiss() }.buttonStyle(PrimaryAction())
          }
        }
        ForEach(Array(pass.products.enumerated()), id: \.element.id) { index, product in
          VStack(alignment: .leading, spacing: 12) {
            Divider()
            Text(product.id == PassProduct.sevenDays ? "7 days" : "Lifetime").font(.title2)
            Text(product.id == PassProduct.sevenDays ? "Seven days from purchase. No automatic renewal." : "One purchase. Yours for good.")
              .font(.subheadline).foregroundStyle(Ink.muted)
            let purchase = Button("Unlock — \(product.displayPrice)") { Task { await pass.purchase(product) } }
            // No new selection: the first existing offer owns the primary action until active.
            if index == 0 && !pass.entitlement.isActive(at: .now) {
              purchase.buttonStyle(PrimaryAction()).disabled(pass.busy)
            } else {
              purchase.buttonStyle(SecondaryAction()).disabled(pass.busy)
            }
          }
        }
        if pass.products.isEmpty {
          Button("Reload passes") { Task { await pass.load() } }.buttonStyle(SecondaryAction()).disabled(pass.busy)
        }
        if pass.busy { ProgressView("Contacting the App Store…") }
        if let message = pass.message { Text(message).font(.footnote).accessibilityIdentifier("purchaseStatus") }
        Button("Restore purchases") { Task { await pass.restore() } }.buttonStyle(SecondaryAction()).disabled(pass.busy)
        Text("Payment is handled by the App Store. Prices above come from your storefront.").font(.footnote).foregroundStyle(Ink.muted)
        Link(destination: URL(string: "https://thomasgorisse.github.io/willitfit/privacy/")!) { TextAction(title: "Privacy policy", external: true) }
        Link(destination: URL(string: "https://www.apple.com/legal/internet-services/itunes/dev/stdeula/")!) { TextAction(title: "Terms of use", external: true) }
      }
      .navigationTitle("Pass").navigationBarTitleDisplayMode(.inline)
      .toolbar { ToolbarItem(placement: .topBarTrailing) { Button("Done") { dismiss() } } }
    }
  }
}
struct SettingsView: View {
  @Environment(AppState.self) private var state
  @Environment(PassStore.self) private var pass
  var body: some View {
    Page {
      Eyebrow(text: "Make it yours")
      Text("Settings").font(.largeTitle.weight(.semibold))
      UnitPicker()
      if Premium.on {
        Divider()
        Button("Move & Buy Pass") { state.showPass = true }.buttonStyle(SecondaryAction())
        Button("Restore purchases") { Task { await pass.restore() } }.buttonStyle(SecondaryAction()).disabled(pass.busy)
        if pass.busy { ProgressView() }
        if let message = pass.message { Text(message).font(.footnote) }
      }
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
