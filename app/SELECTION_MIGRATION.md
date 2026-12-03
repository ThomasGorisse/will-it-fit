# Android selection migration — audit #36

PR handoff for `codex/coherence-selection`, based on `9f650ce`.
Android only. Existing cards, Material controls and Studio colour factories are reused.
No screen or rendered component was added.

`DESIGN.md` is absent from both this checkout and the repository root. The canonical
`profile-private/design/DESIGN.md` was read instead, especially §2.2 and §2.7, along
with `plans/coherence-2026-12/apps/will-it-fit.md` in the shared plans directory.

## Inventory: every application choice in `app/src/main`

Paths below are relative to `app/src/main/java/com/gorisse/thomas/willitfit/`.
The before column uses line numbers at the base commit; the after column uses this change.
Repeated cards are listed at their call sites as well as their shared rendering site.

| Screen / site | Before: file:line and appearance | After: file:line and appearance |
| --- | --- | --- |
| Shared selected border | `ui/StudioTokens.kt:344`: 2 dp brand accent | `ui/StudioTokens.kt:348`: same 2 dp, neutral `inverseSurface` |
| Shared selected fill / ink | `ui/StudioTokens.kt:347`: accent at 10%; normal text | `ui/StudioTokens.kt:344`: opaque `inverseSurface = text`, `inverseOnSurface = surface`; both mapped into Material light/dark schemes |
| Active pill role | `ui/StudioTokens.kt:350`: accent at 16% | `ui/StudioTokens.kt:351`: opaque inverse fill; used for the native segment indicator, with inverse ink |
| Shared object card rendering | `ui/HomeScreen.kt:335`: accent border and tint | `ui/HomeScreen.kt:332`: `studioSelectionCardColors`, inverse ink and neutral selected border |
| Home: recent dimensions | `ui/HomeScreen.kt:277`: selected via dimension match; accent card and clock icon | `ui/HomeScreen.kt:274`: same selection logic, inverse card; clock inherits the card's ink (`:293`) |
| Home: object presets | `ui/HomeScreen.kt:302`: selected preset in accent | `ui/HomeScreen.kt:299`: selected preset in inverse pair |
| Home: custom object | `ui/HomeScreen.kt:317`: accent card and pencil | `ui/HomeScreen.kt:314`: inverse card; pencil inherits ink (`:323`) |
| Welcome, step 1: object / Other | `ui/PremiumScreen.kt:296`: selected `PresetCard`, accent pencil for Other | `ui/PremiumScreen.kt:296`: same shared inverse card; pencil inherits ink (`:302`) |
| Welcome, step 2: Door, Hall, Boot, Lift | `ui/PremiumScreen.kt:318`, `:341`: independently selected cards; neutral container but accent border and check | Same sites: inverse fill, inverse text/check, 2 dp neutral border; unselected check now uses readable `textSecondary` |
| Door, Boot, Hall, Lift, Stairs segments | `ui/DoorScreen.kt:475`; `ui/StudioComponents.kt:175`: accent-tinted active segment and accent label | `ui/DoorScreen.kt:475`; `ui/StudioComponents.kt:182`: existing segmented colours factory now uses inverse fill/ink and neutral active edge |
| Stairs: turn switch | `ui/DoorScreen.kt:576`: implicit M3 checked track in primary | Same site: `studioSwitchColors`, inverse checked track / thumb |
| Settings: cm / in segments | `ui/SettingsScreen.kt:72`: implicit M3 secondary-container selection | Same site (`colours :76`): same inverse segment factory as all passage checks |
| Settings: news switch | `ui/SettingsScreen.kt:106`: implicit M3 primary checked track | `ui/SettingsScreen.kt:107`: same inverse switch factory as Stairs; whole-row toggle preserved |
| Premium offers (currently latent) | `ui/PremiumScreen.kt:179`, `:231`: accent selected border, secondary container | `ui/PremiumScreen.kt:178`, `:230`: inverse card / ink and 2 dp neutral border |
| Premium offer radio | `ui/PremiumScreen.kt:238`: implicit M3 selected primary | Same site: `studioRadioColors`, inverse ink on selected card, neutral ink on resting card |
| AR toolbar active control (currently unused by callers) | `ui/ArOverlay.kt:179`, `:185`: active flag selects vermilion fill | Same sites: dark overlay's fixed inverse pair in both system themes; disabled handling unchanged |
| AR object / footprint | `ui/ArScreen.kt:253`, `:276`, `:287`; `scene/Furniture.kt:69`, `:74`, `:345`: selectable furniture and SceneView's white ring with black edging | Unchanged: already neutral over camera imagery. SDK ring and gesture forwarding are retained; furniture fabric is not a selection tint |

There are no `NavigationBarItem`, navigation tabs, filter/input chips or actual Checkbox
widgets in `src/main`. The welcome passages have checkbox semantics and their check/circle
icons are covered above. `PassChip` in My Home and Listing is a verdict, not a selectable
chip. The boot catalogue (`ui/DoorScreen.kt:751`) applies a preset and closes, with no
selected row/indicator; its text-button styling belongs to the later action motif.
Saved objects/passages in My Home open a check rather than holding a selected visual state.
Input focus, text editing, progress, tracking status and verdicts are not choice selection.

## Contrast measurements

WCAG sRGB relative luminance, `(Lmax + 0.05) / (Lmin + 0.05)`, from the actual opaque
`WifPalette` colours. No new hex values were added to production code.

| Measurement | Light | Dark | Required |
| --- | --- | --- | --- |
| Selected text, check, radio or thumb against selected fill | **17.30:1** (`#FDFCFA` / `#191816`) | **14.95:1** (`#1E1C19` / `#F3F0EA`) | 4.5:1 text, 3:1 icon |
| Selected edge/fill against resting card or segment (`surface`) | 17.30:1 | 14.95:1 | 3:1 |
| Selected edge/fill against page (`background`) | 15.98:1 | 16.46:1 | 3:1 |
| Selected edge/fill against resting welcome card / off switch (`surfaceHigh`) | **13.74:1** | **12.90:1** | 3:1 |
| Selected border colour against unselected hairline colour | 11.00:1 | 9.93:1 | 3:1 |
| Resting object/offer label against `surface` | 17.30:1 | 14.95:1 | 4.5:1 |
| Resting welcome label against `surfaceHigh` | 13.74:1 | 12.90:1 | 4.5:1 |
| Resting segment label / offer radio against `surface` | 7.60:1 | 7.20:1 | 4.5:1 text, 3:1 icon |
| Resting passage check / off-switch thumb and edge against `surfaceHigh` | 6.04:1 | 6.21:1 | 3:1 |

The active AR toolbar role always uses the dark pair (14.95:1), as the existing overlay
does in both system themes. Its contrast against live imagery and the SDK footprint ring
cannot be certified from opaque palette values; those are capture checks. The unchanged
resting card hairline is not claimed to have 3:1 against its own surface: selection is
identified by the strong inverse fill/edge, not that decorative resting hairline.

## Validation and capture handoff

- `SelectionStyleGuardTest` scans **all Kotlin under `src/main`**, excluding only
  `StudioTokens.kt` and `StudioComponents.kt`. It rejects brand colours in selection
  `if`/`when` branches (including local aliases and selected colour arguments), and
  implicit Material selection colours. Existing Switch, RadioButton and SegmentedButton
  sites must use the shared colour factories. Regression fixtures cover multiline
  branches, aliases, defaults, comments and unrelated primary actions. No brand-selection
  exception is currently needed; the non-selection exclusions are commented in the test.
  This is a lexical source guard, not a Kotlin semantic/data-flow analyser.
- `SelectionContrastTest` checks both palettes, inverse Material role mapping, selected
  edges against all resting surfaces, resting text, radios and switch thumb/edge contrast.
- `OnboardingSelectionTest` is retained unchanged: the object remains single-select,
  including Other, and at least one welcome passage is required.
- No JVM render, screenshot or Robolectric tests exist for these screens in this repo.
- Source review: segment dimensions, typography, padding, native icons and autosizing
  are unchanged. The five passage segments still scroll at increased font scale. The
  welcome object rows still have three equal-width cards with wrapping labels. No new
  icon slot or border width was added to either layout. Rendered clipping remains for CI.
- Build/test result: **PASS**. `:app:compileDebugKotlin` succeeded, then
  `:app:testDebugUnitTest` passed **7 tests**, zero failures/errors (4 guard tests,
  1 contrast test, 2 existing onboarding tests). Only these three classes were selected.
  The first test launch hit the known refusal to delete `app/build/test-results/.../binary`;
  a temporary init script redirected binary/XML/HTML results to
  `/private/tmp/wif-selection-tests.OHSvDM/app/testDebugUnitTest/`.
  The final test run reported `BUILD SUCCESSFUL in 39s`.
  Every Gradle invocation checked at least 11 GB free **inside**
  `/usr/bin/lockf -k /tmp/mac-build.lock`, used `--no-daemon --max-workers=2`,
  a 1536 MB heap and the in-process Kotlin compiler. No daemon-stop command was used.
- The parent applies `qa-captures` and triggers hosted-emulator captures. Capture both
  themes: welcome objects (including Other), welcome passages selected/unselected, Home
  (preset/custom/recent), all five checks (Stairs switch on/off), Settings (both units,
  news on/off), and the latent offers if enabled by QA. Check long French/German labels,
  the three-card welcome rows, and increased font scale. No navigation item background
  modifier was introduced; there is no NavigationBarItem in this app.

## Files and scope

Production: `ui/StudioTokens.kt`, `ui/StudioComponents.kt`, `ui/HomeScreen.kt`,
`ui/PremiumScreen.kt`, `ui/DoorScreen.kt`, `ui/SettingsScreen.kt`, `ui/ArOverlay.kt`.
Tests: `ui/SelectionStyleGuardTest.kt`, `ui/SelectionContrastTest.kt` under `src/test`.
Report: this file.

Not done: iOS, brand palette (#35), secondary actions (#2), tight-fit verdict (#21),
navigation, state/selection logic, wording, shapes or layout redesign. Unconditional
trial badges, primary buttons and onboarding progress retain their existing styling.
No local screenshot, device/emulator operation, push or PR creation. The parent owns
the push, PR and capture workflow.

## Commit handoff: sandbox blocker

The requested commit could not be created. `git add` failed before staging any file:

```text
fatal: Unable to create '/Users/thomasgorisse/Projects/will-it-fit/.git/worktrees/codex-coherence-selection/index.lock': Operation not permitted
```

The session cannot request elevated permissions. All ten changed/new files remain in
this worktree on `codex/coherence-selection`; none was pushed. The parent must commit
them before its push/PR step, using the intended English message:

```sh
git add app/SELECTION_MIGRATION.md \
  app/src/main/java/com/gorisse/thomas/willitfit/ui/{ArOverlay,DoorScreen,HomeScreen,PremiumScreen,SettingsScreen,StudioComponents,StudioTokens}.kt \
  app/src/test/java/com/gorisse/thomas/willitfit/ui/{SelectionContrastTest,SelectionStyleGuardTest}.kt
git commit -m "Unify Android selection with neutral inverse colors"
```

Device actions: **none**. No ADB call, install, uninstall, launch, start or stop on
Pixel 9, Pixel 4a or emulator-5554; no emulator or ADB-server lifecycle action.
