# App Store listing (iOS)

Follow [ASC_CHECKLIST.md](ASC_CHECKLIST.md) for the ordered Connect fields and upload command.
Bundle `com.gorisse.thomas.willitfit`, SKU `willitfit-ios`, Utilities / Lifestyle.
Free, all features available, no purchases.

The first App Store version is **3.2.0**, already deliberately aligned with Android
in PR #76 (`537fd5e`), not reset to 1.0. `CURRENT_PROJECT_VERSION` defaults to 3;
`testflight.sh` overrides it with the existing timestamp on each upload.

| Field | File in each locale | Character limit |
| --- | --- | --- |
| Name | `name.txt` | 30 |
| Subtitle | `subtitle.txt` | 30 |
| Promotional text | `promotional_text.txt` | 170 |
| Description | `description.txt` | 4000 |
| Keywords | `keywords.txt` | 100 |
| Review notes | `review_notes.txt` | 4000 |
| TestFlight What to Test | `what_to_test.txt` | 4000 |
| Copyright | `copyright.txt` | 100 |
| Support URL | `support_url.txt` | 1000 |
| Privacy policy URL | `privacy_url.txt` | 1000 |

Each locale directory uses its App Store Connect code (`de-DE`, `ja`, `zh-Hant`...). Review notes
and What to Test exist only in `en-US`, `en-GB` and `fr-FR`.

Run `python3 store/appstore/check.py` from the repository root. It checks every locale and field
(keywords in UTF-8 bytes, as Connect counts them),
Unicode normalization, comma-separated keywords without spaces or name-word repeats,
and source bundle compliance (camera en/fr, encryption, privacy, iPad, optional AR,
unchanged opaque 1024 icon). A single terminal LF is excluded from pasted text.

Run the **App Store screenshots** workflow by hand: it produces `appstore-screenshots` with seven
native, unscaled light-theme PNGs per device and locale. The status bar shows 9:41.

- `iphone-6.9/{en-US,fr-FR}/{1-home,2-door,3-boot,4-hall,5-lift,6-legs-offer,7-legs-off}.png` at 1320 × 2868.
- `ipad-13/{en-US,fr-FR}/{1-home,2-door,3-boot,4-hall,5-lift,6-legs-offer,7-legs-off}.png` at 2064 × 2752.

Any missing file or wrong size fails capture and prevents publishing this artifact.
The nightly `ios` artifact covers light and dark mode, the car picker and large type.

App privacy is **Data Not Collected**: no login, analytics or app network requests;
camera processing stays local and sharing requires a user-selected destination.
The source manifest declares only UserDefaults reason CA92.1. The Release CI job
also verifies the compiled plist, localized camera strings and bundled manifest.
