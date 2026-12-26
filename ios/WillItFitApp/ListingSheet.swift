import SwiftUI
import WillItFitCore
import WillItFitAppModel

struct ThingHeading<Accessory: View>: View {
  let name: String
  let dimensions: Dimensions?
  let unit: LengthUnit
  @ViewBuilder var accessory: Accessory
  var body: some View {
    VStack(alignment: .leading, spacing: 6) {
      HStack {
        Text(verbatim: name).font(.headline)
        Spacer()
        accessory
      }
      if let dimensions {
        Text(formatDimensions(dimensions, unit)).font(.subheadline).foregroundStyle(Ink.muted)
      }
    }
  }
}

struct ListingHeading: View {
  let name: String
  let dimensions: Dimensions?
  let unit: LengthUnit

  var body: some View {
    VStack(alignment: .leading, spacing: 6) {
      Eyebrow(text: "From the listing you shared")
      ThingHeading(name: name, dimensions: dimensions, unit: unit) { EmptyView() }
    }
  }
}

struct AnswerView<Content: View>: View {
  let headline: String
  let tone: VerdictTone
  /// Sizes nobody gave are named first, without the colour of a yes or a no.
  var exampleTitle: String? = nil
  @ViewBuilder var content: Content
  var body: some View {
    VStack(alignment: .leading, spacing: 8) {
      HStack(alignment: .firstTextBaseline, spacing: 12) {
        Image(systemName: exampleTitle == nil ? tone.symbol : "ruler")
          .font(.title.weight(.medium)).foregroundStyle(exampleTitle == nil ? Ink.verdict(tone) : Ink.muted)
        Text(verbatim: exampleTitle ?? headline).font(.title2.weight(.semibold)).accessibilityIdentifier("verdict")
      }
      if exampleTitle != nil { Text(verbatim: headline) }
      content
    }
  }
}

struct ListingSheet: View {
  let item: SellerItem
  let home: ListingHome
  let things: [Thing]
  let keep: ((String) -> Void)?
  var see: ((Space) -> Void)?
  var showsHeading = true

  var body: some View {
    let title = item.listingTitle
    let verdict = home.verdict(for: item.dimensions)
    let kept = MyThings.contains(things, name: title, dims: item.dimensions)
    let canKeep = keep != nil && !kept && things.count < MyThings.max
    if showsHeading {
      ListingHeading(name: title, dimensions: item.dimensions, unit: home.unit)
    }
    AnswerView(headline: headline(verdict), tone: tone(verdict), exampleTitle: verdict.exampleTitle) {
      ForEach(verdict.passes, id: \.0) { space, pass in
        let seats = pass.rearSeatsDown ? " · " + String(localized: "Fits with rear seats down") : ""
        Label {
          Text(verbatim: pass.needsCheck ? description(space, pass) :
            space.label + " " + formatSignedMargin(pass.marginCm, home.unit, over: !pass.fits) + seats)
        } icon: {
          let tone: VerdictTone = pass.needsCheck ? .checkEntry : !pass.fits ? .fails : pass.isTight ? .tight : .fits
          let typical = verdict.typical.contains(space)
          Image(systemName: typical ? "ruler" : tone.symbol).foregroundStyle(typical ? Ink.muted : Ink.verdict(tone))
        }.font(.subheadline).monospacedDigit()
          .accessibilityLabel(Text(verbatim: description(space, pass) + seats))
      }
    }
    if home.typicalEntry {
      Text("Door and hallway at typical sizes until you measure yours in My home.").font(.footnote).foregroundStyle(Ink.muted)
    }
    VStack(spacing: 8) {
      if let see {
        Button("See it in 3D: \(verdict.worst.label)") { see(verdict.worst) }.buttonStyle(PrimaryAction())
      }
      Button(kept ? String(localized: "Kept in My home") : String(localized: "Keep for moving day")) { keep?(title) }
        #if SHARE_EXTENSION
        .buttonStyle(PrimaryAction()).opacity(canKeep ? 1 : 0.45)
        #else
        .buttonStyle(SecondaryAction())
        #endif
        .disabled(!canKeep)
    }
  }

  private func headline(_ verdict: HomeVerdict) -> String {
    if let (space, pass) = verdict.blockedAt {
      return description(space, pass)
    }
    if let (space, pass) = verdict.toVerify { return description(space, pass) }
    return verdict.tight ? String(localized: "It gets in, but only just") : String(localized: "It gets in")
  }

  private func description(_ space: Space, _ pass: Pass) -> String {
    if let missing = pass.missing { return missing.verificationLabel }
    if pass.needsEntryCheck { return String(localized: "Check the elevator entrance") }
    let margin = formatMargin(pass.marginCm, home.unit)
    if !pass.fits { return String(localized: "\(space.label): blocked, \(margin) too big") }
    if pass.isTight { return String(localized: "\(space.label): just, \(margin) to spare") }
    return String(localized: "\(space.label): goes through, \(margin) to spare")
  }

  private func tone(_ verdict: HomeVerdict) -> VerdictTone {
    if verdict.blockedAt != nil { return .fails }
    if verdict.toVerify != nil { return .checkEntry }
    return verdict.tight ? .tight : .fits
  }
}
