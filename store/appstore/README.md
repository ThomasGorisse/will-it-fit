# App Store listing (iOS)

Minimal listing for the first TestFlight and App Store version, kept beside `store/play`.
Bundle `com.gorisse.thomas.willitfit`, SKU `willitfit-ios`, primary category Utilities,
secondary Lifestyle. Free, no in-app purchase while `Premium.on = false`.

| Field | File | Limit |
| --- | --- | --- |
| Name | `en-US/name.txt` | 30 |
| Subtitle | `en-US/subtitle.txt` | 30 |
| Promotional text | `en-US/promotional_text.txt` | 170 |
| Description | `en-US/description.txt` | 4000 |
| Keywords | `en-US/keywords.txt` | 100 |
| Support URL | `en-US/support_url.txt` | |
| Privacy policy URL | `en-US/privacy_url.txt` | |
| TestFlight "What to test" | `en-US/what_to_test.txt` | 4000 |

App privacy: **Data Not Collected** (no account, no analytics, no network calls; camera frames
stay on the device). Age rating: 4+. Export compliance: `ITSAppUsesNonExemptEncryption = false`.

### Screenshots (iPhone 6.9", 1320×2868 RGB)

`en-US/images/iphone-6.9/01-car-boot-3d.png` … `06-share-verdict.png`: 6 frameless DA Commune
slides built from **real CI RealityKit iOS captures** (`ios.yml` `ios-captures` artifact — zero
fake phone bezels, zero clipped bottom controls, strict 8-bit RGB without alpha).
`AppIcon.png` remains on `main` until Thomas selects an icon track from `gemini/icones`.
