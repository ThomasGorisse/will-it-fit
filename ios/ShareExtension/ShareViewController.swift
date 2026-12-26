import SwiftUI
import WillItFitCore
import WillItFitAppModel

@MainActor final class ShareViewController: UIViewController {
  override func viewDidLoad() {
    super.viewDidLoad()
    isModalInPresentation = true
    guard let context = extensionContext else { return }
    let root = ShareView(context: context)
    let host = UIHostingController(rootView: root)
    addChild(host)
    host.view.frame = view.bounds
    host.view.autoresizingMask = [.flexibleWidth, .flexibleHeight]
    view.addSubview(host.view)
    host.didMove(toParent: self)
  }
}

private struct ShareView: View {
  let context: NSExtensionContext
  @State private var draft = CheckViewModel()
  @FocusState private var focusedField: MeasureField?
  @State private var share: SharedListing?
  @State private var contents: SharedHomeFile.Contents?
  @State private var writableFile: SharedHomeFile?
  @State private var isLoading = true

  var body: some View {
    NavigationStack {
      Group {
        if let home = contents?.home, let share {
          switch share {
          case .item(let item):
            Page {
              ListingHeading(name: item.listingTitle, dimensions: item.dimensions, unit: home.unit)
              listingAnswer(item, home: home)
            }
          case .check(let check):
            SharedCheckAnswer(shared: check, home: home)
          case .manualEntry(let name, let sizes):
            Page {
              let prompt = ShareEntryPrompt(name: name, sizes: sizes, dimensions: draft.object)
              ListingHeading(name: prompt.headingTitle, dimensions: nil, unit: home.unit)
              VStack(spacing: 14) {
                ForEach(MeasureField.object, id: \.self) { field in
                  LengthRow(field: field, check: $draft, showsEmptyError: false,
                    prompt: Text(verbatim: "—"), focus: $focusedField)
                }
              }
              switch prompt.content {
              case .noSizesFound:
                Text("No size found in this text. Type them in, or select just the line with the sizes.")
              case .needsValidSizes:
                Text("Complete valid sizes to see the answer.")
              case .verdict(let dimensions):
                listingAnswer(SellerItem(dimensions: dimensions, name: name), home: home)
              }
            }
            .toolbar {
              ToolbarItemGroup(placement: .keyboard) {
                Spacer()
                Button("Done") { focusedField = nil }
              }
            }
          }
        } else if isLoading {
          ProgressView()
        } else {
          ContentUnavailableView("Open Will It Fit once, then share this item again.", systemImage: "house")
            .background(Ink.background)
        }
      }
      .navigationTitle("Will It Fit").navigationBarTitleDisplayMode(.inline)
      .toolbar { Button("Close") { context.completeRequest(returningItems: nil) } }
    }.tint(Ink.foreground)
      .task {
        defer { isLoading = false }
        let file = SharedHomeFile.appGroup
        contents = try? file?.read()
        guard let home = contents?.home else { return }
        writableFile = file
        let parsed = await ShareInput.listing(from: context.inputItems, unit: home.unit)
        guard !Task.isCancelled else { return }
        if case .manualEntry(_, let sizes) = parsed {
          draft = .listingDraft(unit: home.unit, sizes: sizes)
        }
        share = parsed
      }
  }

  private func listingAnswer(_ item: SellerItem, home: ListingHome) -> some View {
    ListingSheet(item: item, home: home, things: contents?.things ?? [],
      keep: writableFile.map { file in { title in keep(title, item.dimensions, in: file) } },
      showsHeading: false)
  }

  private func keep(_ title: String, _ dims: Dimensions, in file: SharedHomeFile) {
    do {
      contents = try file.update {
        if let updated = MyThings.keep($0.things, name: title, dims: dims) { $0.things = updated }
      }
    } catch {
      contents = try? file.read()
      writableFile = nil
    }
  }
}

/// A check uses the sender's pictured space or one measured by the recipient.
private struct SharedCheckAnswer: View {
  let shared: SharedCheck
  let home: ListingHome
  @State private var selected: Space?
  var body: some View {
    var model = CheckViewModel(unit: home.unit)
    // Nothing measured yet: the door at its typical size, as the note under the answer says.
    let typical = shared.space == nil && home.measuredSpaces.isEmpty
    let space = shared.space ?? selected ?? (typical ? .door : nil)
    if shared.space == nil, let space {
      let saved = home.home
      model.importCheck(SharedCheck(dims: shared.dims, space: space, door: saved.door,
        boot: saved.boot, hall: saved.hall, lift: saved.lift, stairs: saved.stairs))
    } else {
      model.importCheck(shared)
    }
    // A hallway measured in part: the side its answer still rests on.
    let side = shared.space == nil && space == .hall ? hallSideToGive(shared.dims, home.home.hall, home.missingHall) : nil
    let example = typical ? Space.door.label : side?.label
    return Page {
      ThingHeading(name: model.name, dimensions: shared.dims, unit: home.unit) { EmptyView() }
      if let answer = model.answer(isExample: example != nil) {
        AnswerView(headline: answer.headline, tone: answer.tone,
          exampleTitle: example.map { String(localized: "Example · \($0)") }) {
          Text(verbatim: answer.detail).monospacedDigit()
        }
      }
      if typical {
        Text("Door and hallway at typical sizes until you measure yours in My home.")
          .font(.footnote).foregroundStyle(Ink.muted)
      } else if shared.space == nil {
        // The other measured spaces stay one tap away from the answer.
        ForEach(home.measuredSpaces.filter { $0 != space }, id: \.self) { other in
          Button(other.label) { selected = other }.buttonStyle(SecondaryAction())
        }
      }
    }
  }
}
