import SwiftUI
import WillItFitCore
import WillItFitAppModel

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
                  if state.check.selectedCarPreset == car {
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
      estimate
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

  @ViewBuilder private var estimate: some View {
    if let car = state.check.catalogueCar {
      ForEach(BootMeasure.allCases.filter { car.estimated.contains($0) }, id: \.self) { measure in
        Text("\(measure.label): estimated").font(.footnote).foregroundStyle(Ink.muted)
      }
    } else if state.check.selectedCarPreset?.generic == true {
      Text("Estimated planning values. Measure your own car to confirm.").font(.footnote).foregroundStyle(Ink.muted)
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
