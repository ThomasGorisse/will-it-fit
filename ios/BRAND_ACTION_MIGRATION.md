# iOS — one brand action per screen

Commit blocked locally: `git add` and `git commit` could not create
`/Users/thomasgorisse/Projects/will-it-fit/.git/worktrees/codex-coherence-ios-couleur/index.lock`
(`Operation not permitted`). All changes remain in the current worktree, uncommitted. The parent
must commit them on `codex/coherence-ios-couleur` before its push/PR step. No permission bypass
was attempted. A complete recovery patch is saved at `/private/tmp/wif-ios-brand-migration.patch`.

Validation still required before merge: the parent must run `ios.yml` on the PR and review the
light/dark iPhone, iPad and French captures, including wrapping. Local syntax parsing is not an
Xcode build or a visual proof. The actual AR camera, RoomPlan results and hidden Pass have not
been captured here. No remaining direct brand use was found outside the theme/primary style.

## Inventory

Audit covers all `ios/` Swift, asset-catalog metadata and project configuration, including Core
and tests: `accent`, `action`, brand literals, `foregroundStyle`/`foregroundColor`, backgrounds,
borders, `tint`, `accentColor`, `Button`, `NavigationLink`, `Link`, `Picker` and platform defaults.

Paths below are relative to `ios/`. **Before** line numbers refer to the parent commit; **after**
line numbers refer to this change. Rows group repetitions of the same role, not omitted usages.

| Before file:line | Before role | After file:line / role | Why / category |
|---|---|---|---|
| `WillItFitApp/Theme.swift:10,11` | Brand aliases `accent` and `action`, day/night literals | `Theme.swift:10,11`, unchanged tokens | Existing palette is preserved. `accent` has no consumers; only the primary style consumes `action`. (1) |
| `Theme.swift:33,34` | Full primary fill / owned ink | `Theme.swift:41,42`, unchanged pair | Brand belongs to the single main action. (1) |
| `WillItFitApp/WillItFitApp.swift:43` | Global brand `.tint`, inherited by all native controls | Same line: `Ink.foreground` | Neutral root tint covers toolbar, back, keyboard, menu, picker, alert and sheet defaults. (3–5) |
| `WillItFitApp/Screens.swift:53,169` | Settings/share icons inherited brand tint | Same lines, neutral root tint | Toolbar icons use text ink. (4) |
| `Screens.swift:198` | “Change object or sizes”, explicit action ink | Same line: strong text ink | Text action, not the main action. (3) |
| `Screens.swift:212,217` | Two AR navigation actions, explicit brand text | Same lines: `SecondaryAction` | One neutral style, opaque surface and strong text, no outline. (2) |
| `Screens.swift:328` | Source link, explicit brand ink | `Screens.swift:317`, strong text ink | Standalone link. There are no links embedded in prose needing an underline. (3) |
| `Screens.swift:395` | Settings privacy link, explicit brand ink | `Screens.swift:389`, strong text ink | Standalone legal link. (3) |
| `Screens.swift:370,371` | Pass privacy/terms links, inherited brand | `Screens.swift:364,365`, explicit strong text ink | Legal links retain their role without brand. (3) |
| `Screens.swift:310–319` | Car menu inherited brand | `Screens.swift:299–308`, neutral root tint | A choice control is not a primary action; selection logic is unchanged. (3) |
| `Screens.swift:229,374`; `Theme.swift:49`; `WillItFitApp.swift:76` | Keyboard Done, sheet Done and alert OK inherited brand | `Screens.swift:229,368`; `Theme.swift:72`; `WillItFitApp.swift:76`, neutral root tint | Native text controls. (3) |
| `Screens.swift:364,368,388,389` | Reload/restore/open Pass, inherited brand | `Screens.swift:358,362,382,383`, `SecondaryAction` | Same neutral secondary style, including dormant premium code. (2) |
| `Screens.swift:43,123` | Check fit / Choose a pass, full brand buttons | Same lines, unchanged `PrimaryAction` | One main action in each mutually exclusive context. (1) |
| `Screens.swift:350,360` | Continue plus every purchase offer used primary styling | `Screens.swift:339,351,353` | Continue when active; otherwise only first existing offer is primary. Other offers are secondary. No new selection/state or offer order. (1,2) |
| `WillItFitApp/FitStage.swift:49` | Recenter, brand ink on material | `FitStage.swift:47`, `SecondaryAction(fullWidth: false)` | Same secondary style, compact scene placement, opaque neutral surface. (2,4) |
| `WillItFitApp/PlaceView.swift:41,73–81` | Recenter/Photo used a separate white-on-scrim style | `PlaceView.swift:41`, existing secondary styling unified in `Theme.swift:47` | One secondary button style across the app, legible independently of camera pixels. (2) |
| `PlaceView.swift:23,48` | Back-to-check primary fallback | Same lines, unchanged | Only main action when AR cannot run. (1) |
| `WillItFitApp/MeasureView.swift:68,105,133,145` | Simulator return, resume, apply tape, finish scan: primary | Same lines, unchanged | Conditional branches show at most one main action. (1) |
| `MeasureView.swift:89` | Open Settings inherited brand | Same line: explicit strong text ink | Text link. (3) |
| `MeasureView.swift:93,135,136,148–157,164,165` | Manual/reset/return/use opening/retry/tape inherited brand | Same lines: `SecondaryAction` | One neutral secondary role; repeated opening results never become repeated primary actions. (2) |
| `MeasureView.swift:282,292` | AR tape line/endpoints, literal brand | Same lines: `Ink.measurementMarker`, existing neutral text pair | Measurement indicators are UI, not furniture. (5) |
| `WillItFitApp/ShareCard.swift:47` | Tagline used literal brand pair | `ShareCard.swift:41`, muted text | Signature is supporting copy, not product-name branding. (5) |
| `ShareCard.swift:45` | Product name in strong text | `ShareCard.swift:39`, unchanged | Product identity could use brand; choosing neutral leaves no brand on the card. (7) |
| `Theme.swift:15–21`; `Screens.swift:277–280,297–298`; `ShareCard.swift:19–25,36–37` | Semantic colours duplicated in card; tight fit incorrectly shared success glyph | `Theme.swift:16–24`; `FitAnswer.swift:14–23`; `Screens.swift:286–287`; `ShareCard.swift:19,30–31` | One semantic colour function and glyph mapping: check = success, triangle = tight/check-entry, cross = failure. Existing colours preserved. (6) |
| `Screens.swift:101` | Invalid dimension, semantic failure ink | Same line, unchanged | Error is not a brand role. (6) |
| `WillItFitApp/Assets.xcassets` | No `AccentColor.colorset`; app icon is product identity | Unchanged; guard rejects introduction of an unreviewed AccentColor asset | Root `.tint(Ink.foreground)` explicitly neutralizes defaults without editing assets/palette. App icon remains identity. (7) |
| `WillItFitApp/HallPlan.swift`; `FitStage.swift`; bundled models/images | Plan/object/material colours, UIKit PBR `.baseColor.tint`, lights | Unchanged materials and plan | Scene colours are outside the UI migration. No brand literal or `Ink.action`/`Ink.accent` consumer in these materials. |

No other Swift brand aliases, hex literals, `accentColor` modifiers, brand borders/backgrounds,
UI tint overrides or AccentColor resources were found. There is no saved-verdict list screen in
this iOS app; no screen has been added. All rendered verdicts use the shared semantic mapping.

## What the user sees

- Home: neutral settings/back/keyboard controls; the custom-size check action keeps its brand fill.
- Door, boot, hallway and lift: neutral share icon, edit text, source link and AR secondary
  buttons; no brand action on the ordinary check screen. Car/unit choices retain native behaviour.
- 3D: Recenter uses the same opaque neutral secondary style.
- Place: Recenter and Photo share that style; the AR-unavailable return remains the only primary.
- Measure: reset, return, opening results and retries are neutral. Apply measurement, finish scan
  or resume keeps the brand only in its applicable branch. Tape indicators use neutral ink.
- Settings: privacy and native controls use strong neutral ink.
- Share card: neutral supporting signature; verdict uses exactly the screen's semantic colour/glyph.
- Dormant Pass/feature gate: one primary at a time; restoration, other offers and links are neutral.

Secondary labels wrap with `fixedSize(horizontal: false, vertical: true)`, have a minimum rather
than fixed height, and no line limit. French translations were read, including “Terminé, revenir
à la vérification” and “Utiliser le mètre en 2 points”. Final wrapping remains a CI capture check.

## Contrast measurements

WCAG sRGB relative luminance: each channel is linearized with `c / 12.92` for `c <= 0.04045`,
otherwise `((c + 0.055) / 1.055)^2.4`; luminance weights are 0.2126/0.7152/0.0722 and ratio is
`(Lmax + 0.05) / (Lmin + 0.05)`. Values below come from the actual existing theme pairs.

| Role pair | Light | Dark | Requirement |
|---|---:|---:|---|
| Strong neutral text / page | 16.46:1 | 16.58:1 | ≥ 4.5:1 text; also toolbar icons ≥ 3:1 |
| Strong neutral text / secondary surface | 15.33:1 | 15.24:1 | ≥ 4.5:1 text |
| Secondary while pressed (75% composite over page) | 7.33:1 | 8.97:1 | ≥ 4.5:1 text |
| Muted signature / card background | 6.42:1 | 7.41:1 | ≥ 4.5:1 text |
| Primary label / brand fill (unchanged) | 5.00:1 | 6.37:1 | ≥ 4.5:1 text |
| Primary fill / page (unchanged) | 4.50:1 | 6.07:1 | ≥ 3:1 control boundary |
| Success glyph / page (unchanged palette) | 3.39:1 | 9.75:1 | ≥ 3:1 icon |
| Warning glyph / page (unchanged palette) | 4.52:1 | 11.23:1 | ≥ 3:1 icon |
| Failure glyph / page (unchanged palette) | 5.83:1 | 6.78:1 | ≥ 3:1 icon |

No secondary control has an outline, so there is no secondary border contrast to claim. Its
text identifies the control, with the contrast above; the subtle surface fill is not a 3:1 edge.
Success green is used for glyphs, not small verdict text: 3.39:1 is not a 4.5:1 text pass.
Disabled controls are excluded from WCAG's active-control contrast threshold.

The secondary button's opaque fill owns its ink even over the camera. The AR tape itself draws
on live camera pixels: no fixed contrast against arbitrary footage can be measured or promised.
No on-device camera readability proof was produced in this task.

## Guard and validation

- `python3 ios/scripts/check-brand-actions.py`: passed its three self-tests and whole-tree scan.
  Tests cover roles, aliases, whitespace/newlines, hex forms, `accentColor`, comments and recursive
  coverage of future app/Core/test sources. Explicit exceptions are empty; stale exceptions fail.
  Only `Theme.swift` owns direct brand usage and the primary style. CI runs this script before
  the core tests/build; a future unreviewed AccentColor asset also fails.
- `xcrun swiftc -frontend -parse ios/WillItFitApp/*.swift ios/WillItFitAppTests/*.swift`: passed.
  This parses syntax only, including conditional source. It does not type-check/link SwiftUI.
- `git diff --check`: passed. Workflow YAML parsing and `bash -n` on every workflow shell
  step passed. Compared all original adaptive theme pairs and verdict hex values: unchanged.
- XCTest adds a regression check for distinct success/warning/failure glyphs. Execution belongs
  to CI; no XCTest result is claimed here.
- CI capture matrix now includes Measure and Place fallbacks and Settings on iPhone/iPad,
  plus French in both themes and the French share card. Real AR remains unavailable in a simulator.

## Files changed

- `ios/WillItFitApp/Theme.swift`: shared roles and secondary style; all palette values preserved.
- `ios/WillItFitApp/WillItFitApp.swift`: neutral inherited tint.
- `ios/WillItFitApp/Screens.swift`: neutral UI roles, shared secondary style, single Pass primary.
- `ios/WillItFitApp/FitStage.swift`, `PlaceView.swift`, `MeasureView.swift`: neutral secondary actions/indicators.
- `ios/WillItFitApp/FitAnswer.swift`, `ShareCard.swift`: shared verdict signals, neutral signature.
- `ios/WillItFitApp/Demo.swift`: CI launch routes for existing Measure/Place screens.
- `ios/WillItFitAppTests/FitAnswerTests.swift`: verdict glyph regression.
- `ios/scripts/check-brand-actions.py`: direct-brand guard and self-tests.
- `.github/workflows/ios.yml`: run guard, broaden existing captures.
- `ios/BRAND_ACTION_MIGRATION.md`: this audit and handoff.

## Not done

No palette, Android, vocabulary, selection/state logic, furniture/material, new screen, app-icon,
version or signing change. No local `xcodebuild`, simulator, Core build/test or screenshot run.
No push or PR creation: the parent owns those and CI/capture judgment.

Device actions: **none**. No device queried, package installed/uninstalled/launched/stopped,
no emulator or adb server started/stopped. This includes both Pixels and emulator-5554.
