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
              ListingHeading(name: item.name, dimensions: item.dimensions, unit: home.unit)
              listingAnswer(item, home: home)
            }
          case .check(let check):
            SharedCheckAnswer(shared: check, home: home)
          case .manualEntry(let name, let sizes):
            Page {
              let dimensions = draft.object
              let title = SellerItem.sanitiseName(name)
              ListingHeading(name: title, dimensions: dimensions, unit: home.unit)
              if dimensions == nil {
                if sizes == nil {
                  Text("No size found in this text. Type them in, or select just the line with the sizes.")
                } else {
                  Text("Complete valid sizes to see the answer.")
                }
              }
              VStack(spacing: 14) {
                ForEach(MeasureField.object, id: \.self) { field in
                  LengthRow(field: field, check: $draft, showsEmptyError: false,
                    prompt: Text(verbatim: "—"), focus: $focusedField)
                }
              }
              if let dimensions {
                listingAnswer(SellerItem(dimensions: dimensions, name: title), home: home)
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
        let parts = await ShareInput.parts(from: context.inputItems)
        let parsed = await Task.detached {
          SharedListing.read(parts, unit: home.unit)
        }.value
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
    let space = shared.space ?? selected
    if shared.space == nil, let space {
      let saved = home.home
      model.importCheck(SharedCheck(dims: shared.dims, space: space, door: saved.door,
        boot: saved.boot, hall: saved.hall, lift: saved.lift, stairs: saved.stairs))
    } else {
      model.importCheck(shared)
    }
    return Page {
      ThingHeading(name: model.name, dimensions: shared.dims, unit: home.unit) { EmptyView() }
      if let answer = model.answer() {
        AnswerView(headline: answer.headline, tone: answer.tone) {
          Text(verbatim: answer.detail).monospacedDigit()
        }
      } else if home.measuredSpaces.isEmpty {
        Text("Door and hallway at typical sizes until you measure yours in My home.")
          .font(.footnote).foregroundStyle(Ink.muted)
      } else {
        ForEach(home.measuredSpaces, id: \.self) { space in
          Button(space.label) { selected = space }.buttonStyle(SecondaryAction())
        }
      }
    }
  }
}
