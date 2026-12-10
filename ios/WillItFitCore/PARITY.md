# Kotlin → Swift parity

The original parity suite covers 12 files under `app/src/main/java/com/gorisse/thomas/willitfit/fit/`
and their 13 Kotlin test files under `app/src/test`. The stairs port also covers
the solver, saved measurements, moving-day verdicts and shared checklists. Its
XCTest ports identify the source Kotlin method in a comment.

## Numeric and algorithm behavior

- All source `Float` data and Float arithmetic remain Swift `Float`. Searches use
  `Double` trigonometry at the same points, then narrow to Float as Kotlin does.
- Bounds are inclusive 1…1000 cm; a fitting margin below 2 cm is tight, including
  an exact fit. No added safety allowance is introduced.
- Six `Carry` cases retain declaration order. Door/hall/lift prefer upright fits;
  boot chooses the largest margin. Equal scores preserve the source order.
  Miss ranking and first limiting-axis ties follow Kotlin. Moving-day groups keep
  insertion order. The car pass uses `checkCarBoot` and includes folded seats when needed.
- Hall sweeps 0.1…89.9° in 0.1° steps. Lift/boot floor search sweeps 0.1…90°,
  then refines ±0.1° in 200 subdivisions. Straight placements win first; boot
  folding is recommended only when seats up fail and folding produces a fit.
- Kotlin `roundToInt` rounds half ties toward positive infinity and saturates at
  signed 32-bit limits. A helper preserves that behavior instead of using Swift's
  default ties-away-from-zero rounding. Tape rounding retains Float multiplication
  before rounding. Float total ordering and NaN-propagating minima are explicit
  for door/hall, whose Kotlin entry points have no validation guard.
- Preset values, identity, silhouettes, whole-inch rounding, source URLs and
  estimate sets are preserved. All 20 named cars and 5 generic profiles exist.
- Shared links retain field order, tenths, preset-name tolerance, last duplicate
  key behavior, form `+` decoding, 512 UTF-16-unit limit and door → boot → hall →
  lift → stairs priority. A malformed optional folded length leaves legacy boot data usable.
- SizeText retains tokenization, role resolution, fractions, mixed metre spelling,
  thousands/millimetre rules and first-value precedence. Tape remains pure math,
  including column-major projection and the original asymmetry: object tape edits
  do not validate, while space edits validate and retain the supplied precision.

## Adaptations and exact-parity limits

There is no known fit-algorithm difference for the finite inputs covered by the
ported suite. This is tested case parity, not an exhaustive mathematical proof or
a claim of bit-identical JVM/Darwin behavior for every possible string/Float.

1. **Renderer adapter:** Kotlin `Dimensions.toSize()` constructs SceneView's `Size`.
   Swift returns the local Codable `Size3D` with the same metre conversion and
   X/Y/Z mapping. This preserves the math without importing a renderer.
2. **Exceptions:** Kotlin `roundToInt(NaN)` throws `IllegalArgumentException`.
   The internal Swift helper uses a precondition failure; its public formatters
   therefore require a non-NaN value. Swift cannot offer the same catchable JVM
   exception through a non-throwing Swift signature. Validated data avoids this
   path; boot/lift reject non-finite inputs just as the source does.
3. **Trigonometry:** Java Math and Darwin libm need not produce bit-identical last
   bits. The search steps, operation order and Float narrowing are retained; the
   original tolerances are unchanged. No JVM execution was performed in this
   sprint (Gradle is forbidden), so there is no new cross-runtime bitwise oracle.
4. **Text/locale libraries:** Foundation normalization, regex and Unicode character
   classification replace JVM Normalizer/Regex/Char, and Apple Locale supplies
   region and decimal separator data. All six source-language parser/caption
   cases are tested, including accented words, NBSP, inches and French decimals.
   Behavior for arbitrary supplementary Unicode digits/graphemes or different
   ICU/CLDR versions is not guaranteed identical to JVM UTF-16 processing.
5. **URL decoding:** Foundation rejects invalid percent-encoded UTF-8; Java's
   URLDecoder replaces malformed byte sequences with a replacement character.
   The numeric protocol and known preset IDs reject those values either way;
   arbitrary malformed text is not promised byte-for-byte equivalence.
6. **Share templates:** Swift handles `%1$s`, `%s` and `%%`, which cover all shipped
   labels, with injected templates and locale decimal separators. It does not
   implement Java Formatter's unrelated numeric/width/precision conversions or
   its exception behavior for malformed arbitrary templates. Six locale label
   fixtures are copied into test-only Swift data, so tests do not read Android XML
   or depend on the checkout layout at runtime.
7. **Serialization:** Codable is a native Swift addition. It is not an Android
   preferences persistence port or a promise to decode Android storage.
   The shared URL protocol is the existing interchange format.

## Coverage

The per-file rows count the original parity cases, the full MovingDayTest suite
and the stairs ports. The listing-verdict and checklist rows count the cases involving stairs.

| Kotlin test file | Kotlin cases represented | Swift XCTest cases |
| --- | ---: | ---: |
| DimensionsTest | 15 | 15 |
| DoorCheckTest | 11 | 11 |
| HallCheckTest | 10 | 10 |
| LiftCheckTest | 10 | 10 |
| BootCheckTest | 8 | 8 |
| CarBootCheckTest | 11 | 11 |
| BootCatalogueTest | 4 | 4 |
| MovingDayTest | 7 | 7 |
| ListingVerdictTest (stairs) | 3 | 3 |
| MovingDayShareTest (stairs) | 1 | 1 |
| PresetSourcesTest | 4 | 4 |
| SharedCheckTest | 11 | 11 |
| SizeTextTest | 9 | 9 |
| TapeTest | 9 | 9 |
| BootShareTextTest | 6 | 6 |
| StairsCheckTest | 6 | 6 |
| PrefsStairsTest | 6 | 6 |
| **Ported total for the cases above** | **131** | **131** |
| SharedListingTests (7 share/check intake cases, 2 listing-name cases, 1 iOS regression) | 9 | 10 |
| SwiftParityTest (rounding, Float order, size/Codable adapters) | — | 4 |
| SharedVectorsTest (`testdata/` vectors, also read by the Android SharedVectorsTest) | — | 3 |
| Other core test cases (including additional Kotlin ports and Swift regressions) | — | 59 |
| **Swift core total** | — | **206** |
| App model tests (including 10 shared-home cases) | — | 53 |
| **Swift package total** | — | **259** |
| App-only tests in WillItFitTests | — | 46 |
| **Full iOS test target (including the package suites)** | — | **305** |

The car-grid case checks 25 × 6 × 3 × 4 = 1,800 combinations and independently
projects four box corners for every passing result. Caption fixtures cover all
six shipped UI locales and all five caption outcomes. Kotlin test counts are
source counts, not a claim that the Android tests were executed during this sprint.

## Shared vectors

`testdata/size-text.json`, `testdata/door.json` and `testdata/stairs.json` at the root of the repository hold
inputs and expected answers that both platforms read: `SharedVectorsTest.kt` on the JVM and
`SharedVectorsTest.swift` here. A behaviour changed on one side only fails one of the two.
A case where the platforms disagree stays out of these files.

## My home (iOS)

`MyThings` ports the cleaning, limit, case-insensitive replacement, non-overwriting
keep, rename, remove and damaged-line storage cases from `MyThingsTest.kt`.
`HomeVerdictTests` covers entry order, first blocker, tightest space and checklist
names, dimensions, signs, units, localized labels, optional car/lift/stairs and uncertain
lift entry from `ListingVerdictTest.kt` and `MovingDayShareTest.kt`.
The shared text ends with the cross-platform Will It Fit landing page rather than
Android's Play Store URL. Foundation name cleaning counts Swift characters, so
supplementary Unicode/grapheme truncation is subject to the text-library limit above.

My home lists five spaces. Moving day checks the door and hallway, the lift once edited,
and the stairs when the saved width and headroom are valid. A stair blockage affects
the entry count. Blocked stairs are reported after the door and before the lift or
hallway. Tight stairs affect ordering, and the checklist includes the measured
flight’s signed margin in the selected unit. Door and hallway defaults are labeled
typical until edited. An explicitly selected car profile appears as an estimate
in the verdict and checklist. The car is a separate trip. UserDefaults stores the valid space dimensions on this device.
The shared App Group file holds the current My things list. HomeStoreTests exercises restoration, edits,
rename/delete and keeping conflicting names through the app state.

Debug capture routes: `-demo myhome-empty`, `-demo myhome`, and
`-demo myhome -demoShare 1`. They use a separate defaults suite, preserving the
person's saved list. Generated captures belong in `ios/build/my-home-captures/`
and are ignored by Git.

## Share a listing (iOS)

| Android reference | iOS path and behavior |
| --- | --- |
| `IncomingIntent.kt` | `ShareInput` reads the supplied title, plain text and web URL. `SharedListing` recognizes an embedded check before parsing listing sizes. Android launcher, shortcut and reminder actions have no share-extension equivalent. |
| `ListingVerdict.kt` | The title comes from the subject or first non-URL, non-size line, with a short trailing shop name removed. Seller URLs use the existing on-device parser. Titles use the iOS seller-name sanitizer. |
| `MainActivity.openListing` | Three usable sides open the whole-home verdict. Android applies partial sizes to its current object. The iOS extension opens the same form for partial or missing sizes, prefilling only the sides found in the listing in the saved unit. The verdict and Keep appear once all three fields are valid. |
| `ListingSheet.kt` | The extension and the app share `ListingSheet`, the Check answer heading, My home object heading, solver and Keep rules. The summary includes the ordered passes, margins, a typical-size note when needed and a disabled Keep for duplicates or a full list. |
| `MainActivity.onSee` | The full app opens its existing view of the limiting space. A buyer sharing from another app can Keep, then use “See it in 3D” on that item's My home row. The extension uses only text UI and returns to the sharing app. |

The app publishes the home measurements and display unit to a local App Group
file. The extension asks the user to open Will It Fit once and share again if it
cannot read a home snapshot. An object-only check offers the spaces the user has
measured. A check with a pictured space uses the sender's measurements.

On first launch the app merges the previous private My things list with any
earlier extension keeps. The merged list can exceed 30 objects. The limit
applies to the next Keep. Both processes read the latest list under the same file
lock before replacing it atomically. The app mirrors changes to its private
UserDefaults when it updates or refreshes the list. If the home snapshot cannot
be decoded, the app preserves the list and rebuilds the snapshot.

The app and extension compile one catalogue for en, fr, de, es, it and pt-BR.
The four hosted share tests cover item providers, migration after a failed
write, snapshot writes during editing, list refresh and the seller-link sheet.

## Stairs (iOS core)

`checkStairs` ports `StairsCheck.kt`: straight flights and quarter-turn landings,
with pitch-aware headroom and the hallway turn reused for a level carry on the
landing. `savedStairs` ports the pure rule behind Android's saved stairs
(`Prefs.kt`): each invalid dimension falls back to the typical value on its own,
and the flight counts as measured only when width and headroom are valid.

Stairs is the fifth choice on the iOS Check screen and opens from My home.
The editor shares the Door and Hallway fields and verdict layout. It reports
width, headroom or landing-turn limits from the same solver. The step ranges
are 10–30 cm rise and 15–40 cm depth. Validation uses canonical centimetres
when displaying a rounded inch value. The AR tape can fill width and headroom.

HomeStore saves the four raw dimensions and landing switch together in UserDefaults.
Each read calls `savedStairs(…, typical: .typicalFor(unit))`. The two unit systems
therefore supply their own defaults even for individual missing or invalid fields.
A keyboard draft can hide the verdict while the last valid flight remains saved.
A stairs check link carries all four dimensions and the landing flag. Edits to
an imported check stay in its working copy.

Android draws a cutaway staircase. iOS has no equivalent illustration, so the
editor uses the measurement sheet alone. For captures, `-demo stairs:washer`
opens a fitting example and `-demo stairs:sofa3` opens a width-limited one.
