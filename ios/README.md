# Will It Fit iOS

Native SwiftUI shell, iOS 17+, using RealityKit, ARKit and RoomPlan. The app consumes
the local `WillItFitCore` package; there are no external dependencies or SceneViewSwift.
Bundle ID: `com.gorisse.thomas.willitfit`. Display name: **Will It Fit**.

## Build and test

`project.yml` is the source of truth. The generated `.xcodeproj` is ignored: local
builds and CI must run XcodeGen first. `WillItFitApp/Info.plist` and the commented
associated-domains entitlement are retained as reviewable app configuration.

On the shared MacBook Air, use the [iOS workflow](../.github/workflows/ios.yml)
for app builds, full Xcode tests and simulator screenshots. Do not boot a simulator
or run a local archive/test build there. CI runs three parallel jobs, each capped at
25 minutes: tests and existing visual QA, an unsigned Release archive for
`generic/platform=iOS`, and the exact App Store screenshot set.

Pure core and view-model tests can run locally without an iOS runtime, only after
`df -h /` shows at least **8 GiB** free:

```sh
cd ios/WillItFitCore
/usr/bin/lockf -k /tmp/mac-build.lock swift test
```

In environments that reject SwiftPM's nested `sandbox-exec`, use
`swift test --disable-sandbox` inside the existing host sandbox. The native Xcode
suite includes the same package tests plus app link-intake and StoreKit tests.
Automatic signing uses Thomas’s team `5G3DZ3TH45` for the eventual TestFlight upload.

## TestFlight and App Store

Follow [`store/appstore/ASC_CHECKLIST.md`](../store/appstore/ASC_CHECKLIST.md).
The marketing version stays **3.2.0** as deliberately decided in #76. After the app
record exists, `ASC_KEY_ID=… ASC_ISSUER_ID=… bash ios/scripts/testflight.sh` from the
repository root validates the listing, generates the project, archives and uploads
with a timestamp build number. This command is for the release operator when the
shared Mac has sufficient space; it was not run during release preparation.
Never print or copy the existing private key.

CI publishes `appstore-screenshots` with five shots for each of en-US/fr-FR on
`iphone-6.9` (1320 × 2868) and `ipad-13` (2064 × 2752), light theme, status bar 9:41.
`ios/scripts/appstore-screenshots.py` refuses to boot simulators outside GitHub Actions
and rejects missing or incorrectly sized PNGs. The Release archive also validates
compiled camera localizations, privacy resources and optional AR installation.

## App flow and files

- `WillItFitApp/WillItFitApp.swift`: app state, navigation, unit persistence,
  `onOpenURL` and browsing-web activity intake.
- `Screens.swift`, `Theme.swift`: Home (preset tiles with the Android thumbnails, or your own sizes) →
  Check (Door / Boot / Hall / Lift) and Settings. Editorial rows, no card dashboard. Light/dark hex tokens from
  `.ref-uiux.md` §2.4; emerald is reserved for FITS. Text/CTA fills use the guideline's
  `brand-wif` of the hub (`design/DESIGN.md`, the icon's colour): `#C64220` by day, `#E5714F` at night.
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
- `PassStore.swift`, `MoveAndBuy.storekit`: verified StoreKit 2 purchase history,
  transaction updates, restore, pending/cancel/error states, revocation handling.
- `WillItFitCore/Sources/WillItFitAppModel`: Foundation-only check/view-model,
  validation, canonical cm storage, unit formatting and entitlement/gating policy.
- `WillItFitCore/Sources/WillItFitCore/SellerItem.swift`: seller parser and export.
  The existing Sprint 1 fit engine is otherwise unchanged; see `WillItFitCore/PARITY.md`.
- `WillItFitApp/Assets.xcassets`: supplied 1024 × 1024 opaque single-size AppIcon.

## Move & Buy Pass (off, as on Android)

Android 3.1.0+ is free at 100 % (`PREMIUM_ON = false`). iOS mirrors it with `Premium.on = false`
in `Screens.swift`: every check is open, no StoreKit call is made and Settings shows no Pass. The
code and tests below stay ready for the day the switch is turned on.

The Xcode run scheme selects the local StoreKit configuration. No App Store Connect
configuration was changed. Prices in UI come only from `Product.displayPrice`.

| Product | Local price | Type / access |
| --- | --- | --- |
| `wif_pass_7d` | €3.99 | Non-renewing subscription; 604800 seconds from verified purchase date |
| `wif_pass_lifetime` | €9.99 | Non-consumable; no expiry |

The Android policy is explicit in `data/PremiumPolicy.kt`, although Android currently
sets `PREMIUM_ON = false`. iOS mirrors the **defined policy with gates enabled**:

| Free | Pass |
| --- | --- |
| Door check, door tape, RoomPlan scan, object-link sharing, Settings | Hall, Lift and Boot checks (including 3D Boot), hall tape |

The fallback of gating only AR scan and 3D save/share was not used because the Android
policy is readable. Boot save/share is accessible with Boot access; sharing itself
has no extra gate. Seller-item links contain an object, not a promised shared space
check, so they do not bypass the Hall/Lift/Boot gates. Android grandfathering and its
separate read-only shared-check format are not ported in this new iOS app.

Seven-day expiry is evaluated against the current time, including while a screen is
open. Refunds/revocations are excluded from verified history. Restoring a 7-day pass
keeps the original expiry; repurchase starts a new seven-day window without stacking.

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

See [`IOS_SPRINT2.md`](IOS_SPRINT2.md) for this sprint's actual results. Compilation
checks do not establish visual or camera correctness. Verify on an iPhone with LiDAR
and one without it: permission denial, scan/no-opening/error flow, tape accuracy,
background/resume, Check updates, gesture rendering, Save/Share and light/dark/Dynamic
Type. Run the local StoreKit tests and pending/restore/refund flows on a working
simulator. Real purchases additionally require App Store Connect setup in a later task.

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
  Real scanned or product models for them are still to come (see `ASSETS_BAR_2026`).
