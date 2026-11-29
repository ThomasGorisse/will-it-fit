# iOS Sprint 2 — native app shell

Worktree: `wif-ios2`; branch: `feat/ios-app-shell`. Changes are intentionally uncommitted
and unpushed, as requested. No App Store Connect or website changes.

Implemented the SwiftUI Home → Check → RealityKit 3D Boot / Measure flow, Pass and
Settings. The app uses the existing fit engine, 11 object presets and all 20 named
cars. RoomPlan handles doors/openings on LiDAR; plane-raycast tape handles non-LiDAR
width/height and hallway turns. Simulator camera UI is explicitly unavailable.

## Files

| Area | Files |
| --- | --- |
| Generation/configuration | `ios/project.yml`, `.gitignore`, `ios/WillItFitApp/Info.plist`, `WillItFit.entitlements` |
| App/screens/design | `ios/WillItFitApp/{WillItFitApp,Screens,Theme}.swift`, `Assets.xcassets` |
| RealityKit/ARKit/RoomPlan | `ios/WillItFitApp/{BootView,MeasureView}.swift` |
| StoreKit | `ios/WillItFitApp/PassStore.swift`, `ios/MoveAndBuy.storekit` |
| Pure view-models/policy | `ios/WillItFitCore/Sources/WillItFitAppModel/{CheckViewModel,PassPolicy}.swift`, `Package.swift` |
| Seller-link parser | `ios/WillItFitCore/Sources/WillItFitCore/SellerItem.swift` |
| Tests | `SellerItemTests.swift`, `AppModelTests.swift`, `ios/WillItFitAppTests/{AppIntegrationTests,PassStoreTests}.swift` |
| Documentation | `ios/README.md`, this report |

`project.yml` is authoritative. Generated `.xcodeproj` output is ignored; CI must run
XcodeGen rather than committing its output. The supplied icon was copied unchanged;
`sips` confirms 1024 × 1024 and no alpha. Plists and JSON pass syntax validation.

## Verification

Disk: 18 GiB free before building, 8.5 GiB at final validation; never below the 8 GiB stop
threshold. All builds/tests were serialized with `/usr/bin/lockf -k /tmp/mac-build.lock`.

- `/opt/homebrew/bin/xcodegen generate`: **success**.
- `swift test --package-path ios/WillItFitCore --disable-sandbox`: **131 passed, zero
  failures** (116 existing fit-engine tests, 6 new seller-parser tests, 9 new pure
  view-model/policy tests). Core suite reports 122; app-model suite reports 9.
- Exact requested `xcodebuild -scheme WillItFit -destination 'platform=iOS Simulator,name=iPhone 18 Pro Max' build test`:
  **exit 74 before compilation**. Package resolution fails with
  `sandbox-exec: sandbox_apply: Operation not permitted`; CoreSimulator also reports
  `CoreSimulatorService connection became invalid` / `Connection refused`.
- Direct SDK validation via `xcrun swiftc -disable-sandbox`, using temporary outputs:
  simulator core/model static libraries and app executable **compile and link** for
  `arm64-apple-ios17.0-simulator`. `vtool` confirms `IOSSIMULATOR`, minimum iOS 17.0.
  All **136 configured test methods type-check**, including the 5 app/StoreKit tests.
  This does not compile the asset catalog, package/sign an `.app`, or run an iOS process.
- Device SDK core/model libraries and app executable also **compile and link** for
  `arm64-apple-ios17.0`, including RoomPlan and ARKit code excluded from the simulator.
  `vtool` confirms platform `IOS`, minimum iOS 17.0. No device execution or visual
  inspection has occurred.
- `git diff --check`: clean.

Session-local logs: `/tmp/wif-ios2-swift-test.log`, `/tmp/wif-ios2-xcode-test.log`,
`/tmp/wif-ios2-compile.log`, `/tmp/wif-ios2-compile-device.log`.
These logs are not repository artifacts.

This remains an **unverified app prototype**, despite successful Swift tests and SDK
compilation. A full Xcode build/test and rendered app QA are still required.

## Build on an unrestricted local Xcode session

```sh
df -h / # Stop if less than 8 GiB free.
cd ios
/opt/homebrew/bin/xcodegen generate
/usr/bin/lockf -k /tmp/mac-build.lock xcodebuild -scheme WillItFit \
  -destination 'platform=iOS Simulator,name=iPhone 18 Pro Max' build test
```

The scheme points to `MoveAndBuy.storekit`. It defines `wif_pass_7d` as a €3.99
non-renewing subscription and `wif_pass_lifetime` as a €9.99 non-consumable. UI prices
come from StoreKit. The pure policy tests cover exact expiry, refund exclusion,
lifetime access, repurchase, free/paid gates and unit toggles without measurement drift.
The three StoreKit integration tests cover configured types/prices, entitlement
reconstruction/refund and purchase-date expiry; they are compiled, **not run** here.

## Explicit scope decisions

Android's `PremiumPolicy.kt` defines its gates clearly but currently disables them
with `PREMIUM_ON = false`. iOS implements those defined gates with monetisation
active: Door, door tape, RoomPlan scan, object sharing and Settings are free;
Hall/Lift/Boot (including 3D Boot) and hall tape require a Pass. Save/share within Boot
has no extra gate. The unclear-gating fallback was unnecessary. No Android
installation grandfathering is inferred for a new iOS app.

Seller parsing mirrors the actual web `shared-item.js` retrieved on 2026-11-29,
including first-duplicate semantics, decimal bounds, form decoding and Unicode name
sanitisation. The UIKit/SwiftUI URL handlers are ready. Associated domains remain
commented until a signing-team-specific AASA file is deployed; universal-link app
launch is **not enabled or verified** in this sprint.

## Remaining real-device / runtime QA

- LiDAR iPhone/iPad: camera permission, RoomPlan door/opening extraction, multiple
  opening selection, empty/error result and fallback to tape.
- Non-LiDAR ARKit iPhone: vertical/horizontal plane detection, same-plane endpoints,
  width/height accuracy, reset and feeding Door/Hall Check.
- Background/resume, camera interruption, and stopping sessions when leaving Measure.
- RealityKit orbit/zoom, correct carry/diagonal/folded seats, screenshot Save/Share.
- Visual QA in light/dark, Dynamic Type, portrait/landscape and iPad layout.
- Working simulator: execute all 136 Xcode tests and manually exercise local StoreKit
  pending/cancel/restore/refund states and Pass expiry while a gated screen is open.

## Device actions

**None.** No device package was installed, uninstalled or launched. No device,
Android emulator, simulator or ADB server was started or stopped. `simctl list devices
available` was attempted read-only and failed to connect. The requested Xcode test
command failed before any simulator launch. Direct SDK compilation uses no device.

## Verified on 29/11 (full Xcode session)

- `xcodegen generate`, then `xcodebuild test -scheme WillItFit` on the iPhone 18 Pro Max simulator: **136 tests, 0 failures**
  (fit engine, seller parser, app model, app integration, StoreKit pass).
- `PassStoreTests` fixes:
  - one shared `SKTestSession`, waited on for up to 10 s, as in ARMV, because a fresh session does not answer its
    first product query;
  - purchases and refunds are awaited for up to 5 s before reading them;
  - prices are checked on `displayPrice`, because StoreKitTest returns `Product.price` truncated (3, 9) on this
    runtime;
  - the local `.storekit` storefront moved from FRA to USA.
- The app launches on a clean simulator with no StoreKit alert, in light and dark. Home ("Know it fits.") renders
  in both themes. The camera flows (RoomPlan, AR tape) are not available in the simulator and remain to be checked
  on an iPhone.
