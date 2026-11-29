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

French (`fr-FR/`): the same files, worded as Android's `values-fr` and the Play `fr-FR` listing.
The app is universal (iPhone and iPad): CI captures the largest iPad in light and dark
(`ios-captures` artifact, `ipad/`), the source for the 13-inch screenshots.

App privacy: **Data Not Collected** (no account, no analytics, no network calls; camera frames
stay on the device). Age rating: 4+. Export compliance: `ITSAppUsesNonExemptEncryption = false`.
