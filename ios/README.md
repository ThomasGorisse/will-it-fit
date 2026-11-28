# Will It Fit iOS

Sprint 1 supplies [`WillItFitCore`](WillItFitCore), a standalone Swift package with
Swift tools 5.9, iOS 17 / macOS 14 minimums, and no external dependencies. It imports
only Foundation; the tests use XCTest. It can be consumed by a future app as a
local package. There is no iOS app or Xcode project in this sprint.

The package ports all 12 Kotlin files in `app/src/main/java/com/gorisse/thomas/willitfit/fit/`:

- Dimensions, cm/inch parsing and formatting, provenance and preset matching.
- Door, right-angle hallway, lift cabin and car boot checks, including floor
  diagonals and optional rear-seat folding.
- All 11 object presets and all 25 boot profiles: 20 named vehicles plus 5 generic
  shapes. Source URLs and per-field estimate flags are retained.
- Moving-day checks and stable ordering, shared links, boot-share captions,
  six-language listing-size parsing and pure two-point tape/projection math.
- `Codable`, `Equatable`, `Sendable` value models. Dimensions are centimetres stored
  as `Float`; tape points are metres. `Dimensions.toSize()` returns a pure `Size3D`
  in metres with X = width, Y = height, Z = depth, replacing SceneView's math type.

The algorithms retain Android's bounds (1–1000 cm), tight threshold (<2 cm),
orientation preferences, search resolution and rounding. The fit model remains a
rectangular approximation: the hallway assumes a level carry, the lift tests a
static placement after the door, and the boot uses a conservative entry corridor.
Callers should validate door/hall inputs with `isValid`, as Android does.

## Use and verify

```swift
import WillItFitCore

let object = Preset.sofa3.dimensions
let boot = BootPreset.estate.boot
let verdict = checkCarBoot(object, boot)
let recommendedSpace = boot.forVerdict(verdict)
```

From the repository root, after checking that at least 6 GiB remain free:

```sh
df -h /
cd ios/WillItFitCore
/usr/bin/lockf -k /tmp/mac-build.lock swift test
```

This environment rejects SwiftPM's nested sandbox before compiling the manifest
(`sandbox-exec: sandbox_apply: Operation not permitted`). Validation here uses
`/usr/bin/lockf -k /tmp/mac-build.lock swift test --disable-sandbox` inside the
session's existing filesystem sandbox. This is a SwiftPM-only macOS test run;
no simulator, device, Gradle or `xcodebuild` command is involved.

The suite contains 113 one-for-one Android cases, with their original expected
values and tolerances, plus 3 Swift-specific checks for Kotlin rounding/Float
ordering and the dependency-free size/Codable adapters. See
[`PARITY.md`](WillItFitCore/PARITY.md) and the sprint's
[`IOS_SPRINT1.md`](../IOS_SPRINT1.md) for coverage and execution results.

## Later sprints

The local planning reference's §3 describes a wider MVP. The current sprint is
limited to the reusable core above; the remaining work is:

1. SwiftUI shell: size entry in cm/inches, 11 presets, navigation and local package
   integration; assets and localization belong to the app sprint.
2. AR placement at true scale, contact shadows, dimensions, photos and supported
   LiDAR occlusion. Add RoomPlan door scanning with a two-point ARKit tape fallback
   on unsupported devices or when the scan cannot produce a usable door.
3. Interactive door/hall/lift simulations and the boot simulator with the 20
   named vehicles (and generic shapes), carrying orientation and folding advice.
   Add a share card (PNG/PDF), shared-link intake and the listing Share Extension.
4. StoreKit 2 **Move & Buy Pass**: €3.99 for 7 days and €9.99 lifetime, with the
   full route, LiDAR tools and HD export. The 7-day product type (non-renewing
   subscription versus consumable with entitlement expiry) remains an app-level
   decision. Then app/store localization, preview video, web banner and launch.

No purchase code, preferences, assets, UI, AR sessions or store configuration are
part of this package. These prices are the requested planning targets.

## Open rendering decision

The reference proposes SceneViewSwift, but SceneView's `DEPRECATION.md` explicitly
identifies **4.68.0 as its last release**, with no new releases or issue/PR triage.
The notice was read in the local sibling `sceneview` checkout; upstream reference:
[SceneView deprecation notice](https://github.com/sceneview/sceneview/blob/main/DEPRECATION.md).
It also says published tags remain installable and the Apache 2.0 sources remain
available to fork/vendor. This contradicts the reference's assumption of an
actively maintained Swift SDK.

| Option | Benefits | Costs and risks |
| --- | --- | --- |
| Pin SceneViewSwift exactly to 4.68.0 | Reuse its existing placement, shadows, capture and glTF loading abstractions; potentially less initial integration work. | End-of-life dependency; the app owns future OS/toolchain fixes and may need to fork/vendor it. RoomPlan still needs app integration. |
| Plain RealityKit / ARKit (+ RoomPlan) | Direct platform integration, no end-of-life SceneViewSwift layer, native access to scanning and reconstruction. | More placement/capture/shadow glue to implement and verify; plan a USDZ asset pipeline or a separate glTF solution. |

**No option is selected.** Sprint 1 has no rendering dependency, so either option
can use the same core. Device verification belongs to those later app sprints.
