# Android — one form for text navigation

Commit blocked locally: `git add` could not create
`/Users/thomasgorisse/Projects/will-it-fit/.git/worktrees/codex-coherence-liens-texte/index.lock`
(`Operation not permitted`). All nine changed/new files remain uncommitted on
`codex/coherence-liens-texte`. The parent must commit them before pushing/creating the PR.
Suggested commit: `Unify Android text navigation actions and guard their styling`.
A complete recovery patch is saved at `/private/tmp/wif-android-text-action-migration.patch`;
its reverse-apply check against this worktree passed. No permission bypass was attempted.

Pending before merge: the parent must run CI (including JVM tests) and QA captures, then judge
the light/dark and French proof. No local build was allowed: the required
`df -g / | awk 'NR==2{print $4}'` check returned **11**, below the 12 GB minimum.
Live AR status-card navigation and dormant Premium links cannot be reached by the emulator tour.

Base: `cc4022a` (iOS reference merged as #115). Android migration only: no new screen, palette,
resource text, destination, selection value, permission flow or purchase behaviour.

Read before editing: canonical `profile-private/design/DESIGN.md`, coherence audit #39 and
blind-review point 6, iOS `TextAction` and its calls, and `ios/BRAND_ACTION_MIGRATION.md`.

## Inventory

All `app/src/main` Kotlin/XML was searched for `TextButton`, `ClickableText`, `Text`/`BasicText`,
`clickable`, `combinedClickable`, pointer input, link annotations, URI handlers and web intents.
There was no `ClickableText`. Paths below are relative to the Android `ui/` source directory;
before appearances refer to the base commit. Repeated catalogue entries are one dynamic site.

| Screen / file | Label | What it does / classification | Before | After |
| --- | --- | --- | --- | --- |
| Welcome, both steps / `PremiumScreen.kt` | Skip | Finish welcome and navigate onward / internal | Default Material TextButton, brand ink | TextAction, neutral ink + chevron |
| Boot check / `DoorScreen.kt` | Change object or sizes | Return to Home / internal | Default Material TextButton, brand ink | TextAction, neutral ink + chevron |
| Boot check / `DoorScreen.kt` | Choose a boot preset, or selected preset name | Open catalogue / selector | Bare TextButton with dropdown icon, brand ink | Existing compact StudioSecondaryButton capsule, neutral ink, dropdown icon |
| Boot check / `DoorScreen.kt` | Estate car | Apply the example boot, or existing Premium gate when read-only / selector | Default Material TextButton, brand ink | Existing compact neutral capsule; no navigation glyph |
| Boot catalogue / `DoorScreen.kt` | Each car/preset name + provenance | Apply selection, close catalogue / selector | Full-width TextButton; text explicitly neutral | Same selector, explicit neutral button ink, no chevron |
| Boot catalogue / `DoorScreen.kt` | Close | Dismiss dialog / dialog | Material TextButton | Unchanged |
| Check notification prompt / `DoorScreen.kt` | No thanks | Dismiss in-card prompt / dialog-style action | Default Material TextButton, brand ink | Same TextButton, neutral ink, no glyph |
| Check notification prompt / `DoorScreen.kt` | Yes | Request notification permission / dialog-style action | Default Material TextButton, brand ink | Same TextButton, neutral ink, no glyph |
| Settings, latent Premium / `SettingsScreen.kt` | Manage in Google Play | Open Play subscriptions / external page | Default Material TextButton, brand ink | TextAction, neutral ink + external arrow |
| Settings, latent Premium / `SettingsScreen.kt` | See the offer | Open existing offer / internal | Default Material TextButton, brand ink | TextAction, neutral ink + chevron |
| Settings / `SettingsScreen.kt` | Privacy policy | Open app privacy URL / external page | Underlined neutral annotated text | TextAction, neutral ink + external arrow |
| Settings ARCore notice / `SettingsScreen.kt` | Google Play Services for AR | Open Play ARCore listing / external page | Underlined neutral inline link | Inline TextAction, neutral ink + external arrow |
| Same notice | ARCore | Open Google developer page / external page | Underlined neutral inline link | Inline TextAction, neutral ink + external arrow |
| Same notice | Google Privacy Policy | Open Google privacy page / external page | Underlined neutral inline link | Inline TextAction, neutral ink + external arrow |
| AR no-floor / lost-tracking cards / `ArScreen.kt` | Back | Leave AR / internal | White Material TextButton | TextAction, existing dark neutral ink + chevron |
| AR raised-object card / `ArScreen.kt` | Keep it here | Accept placement, dismiss card / dialog-style action | White Material TextButton sharing Back's branch | Same white TextButton, no glyph |
| Photo failure card / `PhotoFailedCard.kt` | Dismiss | Dismiss card in place / dialog-style action | White Material TextButton | Unchanged |
| AR tape / `MeasureScreen.kt` | Measure again | Clear current measurement in place / reset action | White Material TextButton | Unchanged, no destination glyph |
| Saved-object dialog / `MyHomeScreen.kt` | Rename | Rename object, close dialog / dialog | Material TextButton | Unchanged |
| Same dialog | Delete | Remove object, close dialog / dialog | Material TextButton, semantic error ink | Unchanged |
| Same dialog | Cancel | Close dialog / dialog | Material TextButton | Unchanged |

Whole clickable controls were inspected as well; they are not bare text links:

| Site | Labels / behaviour | Classification / existing form |
| --- | --- | --- |
| `MyHomeScreen.kt: SpaceItem` | Door, Hallway, Boot, Lift, Stairs; trailing Edit or Measure | Internal navigation via a whole ListItem and existing neutral secondary capsule; unchanged |
| `MyHomeScreen.kt: ThingCard` | Saved object name/dimensions/verdicts; tap loads object; long press manages it | Internal navigation / management dialog via whole card; unchanged |
| `SizeFields.kt: LengthFields` | Read-only dimension field overlay opens existing feature gate | Internal navigation on a field, rather than a bare text action; unchanged |
| `HomeScreen.kt: PresetCard` | Presets, recent sizes, custom dimensions | Selector cards; unchanged |
| `PremiumScreen.kt: SpaceCard / PlanCard` | Welcome passages and latent purchase plans | Existing selector cards; unchanged |
| `SettingsScreen.kt` and checks | Unit/passage segments, switches | Native selectors with existing neutral factories; unchanged |
| Home, check, photo, listing, My home, Premium and AR | Existing primary/secondary capsule actions, icon buttons, shutter and scene gestures | Existing controls, rather than bare text actions; unchanged |

**Android/iOS differences:** Android has no “Terms of use” action or Android terms URL. Its
boot-source notes are **non-clickable text**, both below the preset control and inside catalogue
rows; `BootPreset.sourceUrl` is data, never opened by the Android UI. Those are left unchanged
under the brief's no-behaviour-change rule. No new legal/source link or label was invented.

**Vocabulary flagged, not edited:** “Estate car” (“Break compact” in French) and the catalogue's
“Peugeot 308 SW · PureTech 130 Allure (2014)” apply the same numeric preset; the example action
also clears `bootTyped`. “Edit” / “Measure” in My home open the same check, with wording depending
on whether dimensions have been entered. AR “Back” / “Back to the check” share the return
destination in different states. All existing labels and their state distinctions remain intact.

## Shared component and ownership

`Theme.kt` owns TextAction: a standalone text-button form and an overload for links inside the
required ARCore prose. Both use the same decorative icon renderer. Internal destinations use
a chevron (mirrored for RTL); external pages use an up-right arrow. Icons have a null content
description; inline placeholders contain only a silent zero-width character. The original notice
and each link's original words/URL remain unchanged. The component owns ink and accepts no
colour or custom-content override. Over-camera links reuse the existing dark neutral ink.

The boot selector reuses the app's existing compact capsule and dropdown icon; no new selector
family was created. Its callback, selected title, search, catalogue and values are unchanged.
Dialog controls keep Material rendering; there are no destination glyphs on them. Links and
in-card notification responses are neutral. Existing primary buttons retain the brand colour.

## Guard and validation

`TextActionGuardTest` scans every main Kotlin file, including future files. Raw TextButtons,
clickable/combined-clickable modifiers, ClickableText and link construction fail unless owned by
TextAction or an exact exception. Pointer-driven Text/BasicText modifiers also fail. Each of the
13 exceptions is scoped to a file, function and complete call; stale/duplicated entries fail:

- Material dialog controls: catalogue Close; object Rename, Delete, Cancel.
- In-card actions: notification No thanks/Yes; photo Dismiss; raised-object Keep it here.
- In-place reset/selection: Measure again; catalogue selection rows.
- Whole controls: space ListItem, saved-object Card, read-only dimension-field overlay.

Fixtures cover new navigation, multiline/qualified calls, changed callbacks inside existing
exception files, raw spans, pointer text, comments and strings. Destination checks retain each
internal/external glyph choice. The existing `BrandActionGuardTest` also scans Theme.kt and
rejects brand roles, literals and aliases outside its already-reviewed primary/material owners.
Together the JVM guards protect shared ownership and neutral link ink.

Local checks passed: `git diff --check`; `bash -n` on both tour scripts; a Python lexical mirror
of all 16 raw interaction sites (13 exact exceptions + 3 shared implementation calls); a mocked
shell run of the added tour functions (36 unique capture names across all four combinations).
The mock overrides every device function and sleep; it does not call adb or produce visual proof.
**No Gradle/JVM-test/build execution is claimed.** Existing PR CI runs `:app:testDebugUnitTest`.

## Capture coverage and handoff

`tools/qa/wif-tour.sh`, run by the existing QA captures workflow, now unconditionally captures:

- Welcome object and passage pages (Skip).
- Boot verification: Change object or sizes, preset capsule, catalogue, example capsule.
- Settings: top, app privacy link, and ARCore notice with its three links.

Each is requested in English/light, English/dark, French/light and French/dark. These additions
do not depend on the phone-only `WIF_TOUR_FULL` flag. Existing door, hallway, lift and stairs
captures remain. Missing required labels are reported in `coverage.txt` and skip the affected PNG.
External pages are never opened by the tour. `ci-tour.sh` now records until tour completion,
up to twelve 180-second parts, rather than cutting off the added steps after nine minutes.

The parent owns pushing, creating the PR, triggering CI and judging actual captures. Inspect
French wrapping, inline arrow baselines, touch targets and the complete notice in the PNG/XML
artifacts. Live AR Back needs tracking-failure evidence outside this emulator tour. Latent
Premium destinations remain disabled and have source guards only. No device action was taken:
neither Pixel, emulator-5554 nor any package was queried, installed, uninstalled, launched,
started or stopped; no adb server or emulator was started/stopped.

## Files changed

- `app/src/main/java/com/gorisse/thomas/willitfit/ui/Theme.kt`: shared TextAction and glyphs.
- `.../ui/DoorScreen.kt`: internal link, two existing selector capsules, neutral prompt/rows.
- `.../ui/SettingsScreen.kt`: all existing external/internal text destinations use TextAction.
- `.../ui/PremiumScreen.kt`: Skip on both welcome pages.
- `.../ui/ArScreen.kt`: Back separated from the in-place Keep it here action.
- `app/src/test/java/com/gorisse/thomas/willitfit/ui/TextActionGuardTest.kt`: JVM guard and explicit exceptions.
- `tools/qa/wif-tour.sh`, `tools/qa/ci-tour.sh`: mandatory capture coverage and complete recording window.
- `app/TEXT_ACTION_MIGRATION.md`: inventory, differences, validation and handoff.
