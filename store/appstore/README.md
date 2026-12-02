# App Store listing (iOS)

First submission, English (U.S.) and French (France). Follow
[ASC_CHECKLIST.md](ASC_CHECKLIST.md) for the ordered Connect fields and upload command.
Bundle `com.gorisse.thomas.willitfit`, SKU `willitfit-ios`, Utilities / Lifestyle.
Free, all features available, no purchases while `Premium.on = false`.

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

Run `python3 store/appstore/check.py` from the repository root. It checks every field,
Unicode normalization, comma-separated keywords without spaces or name-word repeats,
and source bundle compliance (camera en/fr, encryption, privacy, iPad, optional AR,
unchanged opaque 1024 icon, Pass off). A single terminal LF is excluded from pasted text.

CI's **App Store screenshots** job publishes `appstore-screenshots` with five native,
unscaled light-theme PNGs per device/locale, status bar 9:41:

- `iphone-6.9/{en-US,fr-FR}/{1-home,2-door,3-boot,4-hall,5-lift}.png`: 1320 × 2868.
- `ipad-13/{en-US,fr-FR}/{1-home,2-door,3-boot,4-hall,5-lift}.png`: 2064 × 2752.

Any missing file or wrong size fails capture and prevents publishing this artifact.
Inspect the successful artifact before pasting. `ios-captures` retains extra light/dark
QA shots and 1080 × 1920 share cards; those cards are not App Store screenshots.

App privacy is **Data Not Collected**: no login, analytics or app network requests;
camera processing stays local and sharing requires a user-selected destination.
The source manifest declares only UserDefaults reason CA92.1. The Release CI job
also verifies the compiled plist, localized camera strings and bundled manifest.

**Website deployment remains required before submission:** the existing privacy URL
currently describes Android only. `privacy-policy-ios.html` provides English/French
iOS policy sections to integrate into that page in the website repository. No website
or App Store Connect setting is changed by this branch. See the checklist's first gate.
