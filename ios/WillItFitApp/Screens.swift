import SwiftUI
import StoreKit
import WillItFitCore
import WillItFitAppModel

struct HomeView: View {
  @Environment(AppState.self) private var state
  var body: some View {
    Page {
      Eyebrow(text: "Before you lift")
      Text("Know it fits.")
        .font(.system(.largeTitle, design: .default, weight: .semibold))
      Text("Start with the object. We’ll find a way through.").font(.title3).foregroundStyle(Ink.muted)
      VStack(alignment: .leading, spacing: 16) {
        Eyebrow(text: "01 / Your object")
        Picker("Object preset", selection: Binding(get: { state.check.preset?.id ?? "custom" }, set: { id in
          if let preset = Preset.byId(id) { state.check.select(preset) }
          else { state.check.preset = nil; state.check.name = "Custom item" }
        })) {
          Text("Custom dimensions").tag("custom")
          ForEach(Preset.allCases, id: \.self) { Text($0.title).tag($0.id) }
        }.pickerStyle(.menu).labelsHidden().accessibilityLabel("Object preset")
        TextField("Object name", text: Binding(get: { state.check.name }, set: { state.check.name = $0 }))
          .font(.title2).accessibilityIdentifier("objectName")
        UnitPicker()
        ForEach(MeasureField.object, id: \.self) { LengthRow(field: $0) }
      }
      Button { state.path.append(.check) } label: {
        HStack { Text("Check the fit"); Spacer(); Image(systemName: "arrow.right") }
      }.buttonStyle(PrimaryAction()).disabled(state.check.object == nil).accessibilityIdentifier("checkFit")
      Text("A rectangular estimate. Remove packaging and measure the narrowest point.")
        .font(.footnote).foregroundStyle(Ink.muted)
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
        Text(field.title)
        Spacer()
        TextField(field.title, text: Binding(get: { state.check.inputs[field]?.text ?? "" }, set: { state.check.edit(field, text: $0) }))
          .keyboardType(.decimalPad).multilineTextAlignment(.trailing).monospacedDigit()
          .frame(maxWidth: 150).accessibilityIdentifier(field.rawValue)
        Text(state.check.unit.symbol).foregroundStyle(Ink.muted).frame(width: 26, alignment: .trailing)
      }
      if state.check.inputs[field]?.cm == nil {
        Text("Use a dimension equivalent to 1–1000 cm.")
          .font(.caption).foregroundStyle(Ink.verdict(.fails))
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

struct CheckView: View {
  @Environment(AppState.self) private var state
  var body: some View {
    VStack(spacing: 0) {
      Picker("Space", selection: Binding(get: { state.check.space }, set: { state.check.space = $0 })) {
        ForEach([Space.door, .hall, .lift, .boot], id: \.self) { Text($0.title).tag($0) }
      }.pickerStyle(.segmented).padding(.horizontal, 24).padding(.vertical, 12)
      FeatureGate(feature: state.check.space.passFeature) {
        Page {
          Eyebrow(text: "02 / \(state.check.space.title)")
          if let object = state.check.object {
            Text(state.check.name).font(.title2.weight(.medium))
            Text(formatDimensions(object, state.check.unit)).monospacedDigit().foregroundStyle(Ink.muted)
          }
          UnitPicker()
          if state.check.space == .boot { CarPicker() }
          else {
            VStack(spacing: 18) {
              ForEach(MeasureField.space(state.check.space), id: \.self) { LengthRow(field: $0) }
            }
          }
          if let verdict = state.check.verdict { VerdictView(verdict: verdict) }
          else { Text("Complete valid dimensions to see a verdict.").foregroundStyle(Ink.muted) }
          if state.check.space == .boot {
            NavigationLink(value: Route.boot) { Label("Explore in 3D", systemImage: "cube") }
              .buttonStyle(PrimaryAction()).disabled(state.check.object == nil)
          }
          if state.check.space == .door || state.check.space == .hall {
            NavigationLink(value: Route.measure) { Label("Measure with camera", systemImage: "viewfinder") }
          }
          if let url = state.check.sellerURL {
            ShareLink(item: url) { Label("Share object dimensions", systemImage: "square.and.arrow.up") }
          }
          Text("Allow room for hands, handles and packaging. Hallways assume a level carry; lift checks assume an open lobby and a level carry.")
            .font(.footnote).foregroundStyle(Ink.muted)
        }
      }
    }
    .background(Ink.background).navigationTitle("Check").navigationBarTitleDisplayMode(.inline)
  }
}
struct VerdictView: View {
  @Environment(AppState.self) private var state
  let verdict: VerdictPresentation
  var body: some View {
    VStack(alignment: .leading, spacing: 12) {
      Divider().padding(.bottom, 12)
      Text(verdict.headline).font(.system(.largeTitle, weight: .semibold)).foregroundStyle(Ink.verdict(verdict.tone))
        .accessibilityIdentifier("verdict")
      if verdict.tone != .checkEntry {
        Text("\(formatMargin(verdict.marginCm, state.check.unit)) \(verdict.tone == .fails ? "over" : "spare")")
          .font(.title2).monospacedDigit()
      }
      Text(verdict.detail).foregroundStyle(Ink.muted)
    }.accessibilityElement(children: .combine)
  }
}
struct CarPicker: View {
  @Environment(AppState.self) private var state
  var body: some View {
    VStack(alignment: .leading, spacing: 10) {
      Picker("Car", selection: Binding(get: { state.check.car }, set: { state.check.car = $0 })) {
        ForEach(BootPreset.vehicles, id: \.self) { Text($0.title).tag($0) }
      }.pickerStyle(.menu)
      let b = state.check.car.boot
      Text("Opening \(formatLength(b.openingWidthCm, state.check.unit)) × \(formatLength(b.openingHeightCm, state.check.unit))")
        .font(.footnote).foregroundStyle(Ink.muted)
      Text("Catalogue dimensions include estimates. Verify your model year, trim and narrowest opening.")
        .font(.footnote).foregroundStyle(Ink.muted)
      if let source = state.check.car.sourceUrl, let url = URL(string: source) {
        Link("Dimension source", destination: url).font(.footnote)
      }
    }
  }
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
        ForEach(pass.products, id: \.id) { product in
          VStack(alignment: .leading, spacing: 12) {
            Divider()
            Text(product.id == PassProduct.sevenDays ? "7 days" : "Lifetime").font(.title2)
            Text(product.id == PassProduct.sevenDays ? "Seven days from purchase. No automatic renewal." : "One purchase. Yours for good.")
              .font(.subheadline).foregroundStyle(Ink.muted)
            Button("Unlock — \(product.displayPrice)") { Task { await pass.purchase(product) } }
              .buttonStyle(PrimaryAction()).disabled(pass.busy)
          }
        }
        if pass.products.isEmpty {
          Button("Reload passes") { Task { await pass.load() } }.disabled(pass.busy)
        }
        if pass.busy { ProgressView("Contacting the App Store…") }
        if let message = pass.message { Text(message).font(.footnote).accessibilityIdentifier("purchaseStatus") }
        Button("Restore purchases") { Task { await pass.restore() } }.disabled(pass.busy)
        Text("Payment is handled by the App Store. Prices above come from your storefront.").font(.footnote).foregroundStyle(Ink.muted)
        Link("Privacy policy", destination: URL(string: "https://thomasgorisse.github.io/willitfit/privacy/")!)
        Link("Terms of use", destination: URL(string: "https://www.apple.com/legal/internet-services/itunes/dev/stdeula/")!)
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
      Divider()
      Button("Move & Buy Pass") { state.showPass = true }
      Button("Restore purchases") { Task { await pass.restore() } }.disabled(pass.busy)
      if pass.busy { ProgressView() }
      if let message = pass.message { Text(message).font(.footnote) }
      Divider()
      Text("Camera measurements are processed on this device. No account is needed.").foregroundStyle(Ink.muted)
      Link("Privacy policy", destination: URL(string: "https://thomasgorisse.github.io/willitfit/privacy/")!)
      Text("Will It Fit · 0.2.0").font(.footnote).foregroundStyle(Ink.muted)
    }.navigationTitle("Settings").navigationBarTitleDisplayMode(.inline)
  }
}
