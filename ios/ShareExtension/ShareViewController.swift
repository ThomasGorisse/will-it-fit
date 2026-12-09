import SwiftUI
import WillItFitCore
import WillItFitAppModel

@MainActor final class ShareViewController: UIViewController {
  override func viewDidLoad() {
    super.viewDidLoad()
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
  @State private var share: SharedListing?
  @State private var home = ListingHome.typical()
  @State private var things: [Thing] = []

  var body: some View {
    NavigationStack {
      Group {
        switch share {
        case .item(let item):
          ListingSheet(item: item, home: home, things: things, keep: { keep($0, item.dimensions) })
        case .check(let check):
          SharedCheckAnswer(shared: check, home: home)
        case .partial(let dims):
          Page { Text("Sizes from the text: \(formatDimensions(dims, home.unit))") }
        case .noSizes:
          Page { Text("No size found in this text. Type them in, or select just the line with the sizes.") }
        case nil:
          ProgressView()
        }
      }
      .navigationTitle("Will It Fit").navigationBarTitleDisplayMode(.inline)
      .toolbar { Button("Done") { context.completeRequest(returningItems: nil) } }
    }.tint(Ink.foreground)
      .task {
        do {
          guard let file = SharedHomeFile.appGroup else { throw CocoaError(.fileReadNoPermission) }
          let contents = try file.read()
          home = contents.home ?? .typical()
          things = contents.things
          let parts = await ShareInput.parts(from: context.inputItems)
          let snapshot = home
          let parsed = await Task.detached {
            SharedListing.read(parts, unit: snapshot.unit, current: snapshot.current)
          }.value
          if !Task.isCancelled { share = parsed }
        } catch { context.cancelRequest(withError: error) }
      }
  }

  private func keep(_ title: String, _ dims: Dimensions) {
    do {
      guard let file = SharedHomeFile.appGroup else { throw CocoaError(.fileWriteNoPermission) }
      things = try file.update {
        if let updated = MyThings.keep($0.things, name: title, dims: dims) { $0.things = updated }
      }.things
    } catch { context.cancelRequest(withError: error) }
  }
}

/// A check link refers to the sender's pictured space. Object-only checks allow the usual space choice.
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
      } else {
        ForEach(Space.allCases, id: \.self) { space in
          Button(space.label) { selected = space }.buttonStyle(SecondaryAction())
        }
      }
    }
  }
}
