# Will It Fit iOS

Native SwiftUI shell, iOS 17+, using RealityKit, ARKit and RoomPlan. The app consumes
the local `WillItFitCore` package; there are no external dependencies or SceneViewSwift.
Bundle ID: `com.gorisse.thomas.willitfit`. Display name: **Will It Fit**.

## Build and test

`project.yml` is the source of truth. The generated `.xcodeproj` is ignored: local
builds and CI must run XcodeGen first. `WillItFitApp/Info.plist` and the commented
associated-domains entitlement are retained as reviewable app configuration.

Ready PRs run `verdict` on Linux. It checks Swift syntax and runs the portable package
tests when the package, shared catalogue or test vectors change. The [nightly run](../.github/workflows/nightly.yml)
on `main` uses Xcode for the full suite, including App Groups, localization and camera
framing. Run [App Store screenshots](../.github/workflows/ios.yml) manually for the pictures of a specific revision.
To run the package locally, use `cd ios/WillItFitCore && swift test`.

## TestFlight and App Store

Run [TestFlight](../.github/workflows/app-store.yml) from `main` with the full
`source_sha` of a commit on that branch. It validates the listing, signs and checks
one archive, then uploads it to App Store Connect for TestFlight processing.
It does not submit for review. The version comes from `MARKETING_VERSION` in
`project.yml`. The build number follows the local script's Paris timestamp.

Restrict the `testflight` environment to `main`, without required reviewers.
Use these environment secrets.

| Secret | Value |
| --- | --- |
| `IOS_BUILD_CERTIFICATE_BASE64` | Base64 of the Apple Distribution .p12 with its private key |
| `IOS_BUILD_CERTIFICATE_PASSWORD` | Password for the .p12 |
| `IOS_PROVISIONING_PROFILE_BASE64` | Base64 of the App Store profile for `com.gorisse.thomas.willitfit` |
| `IOS_SHARE_PROVISIONING_PROFILE_BASE64` | Base64 of the App Store profile for `com.gorisse.thomas.willitfit.ShareExtension` |
| `APP_STORE_CONNECT_KEY_ID` | Key ID for an App Store Connect team key with upload access |
| `APP_STORE_CONNECT_ISSUER_ID` | Issuer ID for the key |
| `APP_STORE_CONNECT_API_KEY` | Complete .p8 text, including line breaks |

Both profiles must include the distribution certificate and the shared App Group
`group.com.gorisse.thomas.willitfit`. The local `ios/scripts/testflight.sh` still uses
automatic signing. See the [listing checklist](../store/appstore/ASC_CHECKLIST.md).

That manual run publishes `appstore-screenshots` with seven shots for each of en-US/fr-FR on
`iphone-6.9` (1320 × 2868) and `ipad-13` (2064 × 2752), light theme, status bar 9:41.
`ios/scripts/appstore-screenshots.py` refuses to boot simulators outside GitHub Actions
and rejects missing or incorrectly sized PNGs. The Release archive also validates
compiled camera localizations, privacy resources and optional AR installation.

## App flow and files

- `WillItFitApp/WillItFitApp.swift`: app state, navigation, unit persistence,
  `onOpenURL` and browsing-web activity intake.
- `Screens.swift`, `Theme.swift`: Home (preset tiles with the Android thumbnails, or your own sizes) →
  Check (Door / Boot / Hall / Lift / Stairs) and Settings. Editorial rows, no card dashboard. Light/dark hex tokens;
  emerald is reserved for FITS. Text/CTA fills use the icon's
  colour: `#C64220` by day, `#E5714F` at night.
- `FitStage.swift`: the Android fit screen's 3D stage in RealityKit. Door: a real doorway in a
  wall on oak parquet, the object carried through on the Android loop (or stopped against the frame).
  Boot: the car body, open tailgate, seats (folded when the verdict needs them) and the object inside,
  or on the ground behind the car when it does not fit. Lift: cabin and landing doors. Drag orbits,
  pinch zooms, Recenter returns to the framed view.
- `Models/*.usdz`: the Android furniture (`app/src/main/assets/models/*.glb`, our own procedural
  geometry from `tools/furniture/make_furniture.py`) converted with Blender, metres, Y up, origin
  bottom-centre; each is stretched to the exact typed width × height × depth.
- `HallPlan.swift`: the hallway from above, the object at the core's turning angle.
- `FitAnswer.swift`, `ShareCard.swift`: Android's verdict wording per space, and the answer as a
  1080 × 1920 card (3D view or plan, verdict, object, space) for the share sheet.
- `MeasureView.swift`: permission handling, LiDAR RoomPlan doors/openings, explicit
  opening selection, and a two-point AR raycast tape on supported non-LiDAR devices
  (also selectable on LiDAR). Tape endpoints must hit the same detected plane.
  Width/height feed Check; hallway tape also measures the width after the turn.
  RoomPlan hall intake fills entrance width and clear height only, leaving the turn
  width for separate measurement. Backgrounding and view removal stop camera sessions.
  Simulator Measure shows a real-camera/LiDAR requirement and manual-entry route.
- `WillItFitCore/Sources/WillItFitAppModel`: Foundation-only check/view-model,
  validation, canonical cm storage and unit formatting.
- `WillItFitCore/Sources/WillItFitCore/SellerItem.swift`: seller parser and export.
  The existing Sprint 1 fit engine is otherwise unchanged; see `WillItFitCore/PARITY.md`.
- `WillItFitApp/Assets.xcassets`: supplied 1024 × 1024 opaque single-size AppIcon.

## Free

The app is free: every check is open and there is no purchase code.

## Seller links

Example: `https://thomasgorisse.github.io/willitfit/?o=60x60x85&name=Washer`.
The parser mirrors the live `shared-item.js` read on 2026-11-29: W×D×H in cm, ASCII
complete decimals, 1–1000 bounds, seven characters per component, first duplicate
parameter wins, form decoding, control-character removal and 60 Unicode code points
for names. Display units do not change incoming or exported centimetres.

The handler accepts HTTPS on `thomasgorisse.github.io/willitfit/` (also without its
trailing slash). Invalid links leave the current object intact and show an error.
`WillItFit.entitlements` prepares associated domains **in a comment**. Universal-link
launching is not enabled until the website serves the correct AASA association for
the app's signing team and that entitlement is uncommented. No website change was made.

## Verification and device QA

Compilation checks do not establish visual or camera correctness. Verify on an iPhone with
LiDAR and one without it: permission denial, scan/no-opening/error flow, tape accuracy,
background/resume, gesture rendering, Save/Share, light/dark and Dynamic Type.

## Credits

- `WillItFitApp/Models/studio_small_08.hdr`: [Studio Small 08](https://polyhaven.com/a/studio_small_08)
  by Sergej Majboroda, Poly Haven, CC0-1.0. Image-based lighting of the 3D stage (iOS 18+).
- `Models/sofa2.usdz`: [Rivet Sloane sofa](https://amazon-berkeley-objects.s3.amazonaws.com/3dmodels/original/S/B072PZC1KS.glb)
  by Amazon.com (Amazon Berkeley Objects), CC-BY-4.0. Converted to USDZ, fabric recoloured to the brand vermilion (A93C14, as Android's cloth since #82; `*_miss.usdz` is the crimson 8E1B34 bake shown on a miss), stretched to the preset's sizes.
- `Models/sofa3.usdz`: [Sofa (IKEA Nockeby)](https://sketchfab.com/3d-models/sofa-ikea-nockeby-db5d6bbf7f34482ca1be89456fcc4070)
  by Filipe.Soares, CC-BY-4.0. Converted to USDZ, fabric recoloured to the brand vermilion (A93C14, as Android's cloth since #82; `*_miss.usdz` is the crimson 8E1B34 bake shown on a miss), stretched to the preset's sizes.
- `Models/bike.usdz`: [Bicycle](https://sketchfab.com/3d-models/bicycle-197dd882a69846e0825e80566996cbba)
  by TheDrone, CC-BY-4.0. Converted to USDZ, stretched to the preset's sizes.
- The other furniture and the parquet: our own procedural geometry (`tools/furniture`), shared with Android.
  Real scanned or product models for them are still to come.
