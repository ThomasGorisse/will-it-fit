# App Store Connect — Will It Fit iOS

Prepared 2026-12-02. Follow in order; files are relative to `store/appstore/`.
The copy/paste work targets five minutes, excluding build/upload/Apple processing.
No App Store Connect action has been performed by this branch.

## Thomas: the 5 minutes (only what the API cannot do)

1. **Apps → + → New App**: platform **iOS**; name **Will It Fit: Door & Car Boot**; primary
   language **English (U.S.)**; bundle ID **com.gorisse.thomas.willitfit** (if it is not in the list:
   Certificates, Identifiers & Profiles → Identifiers → + → App IDs → explicit, description
   `Will It Fit`, no capability); SKU **willitfit-ios**; user access **Full Access** → **Create**.
   If the name is taken, type another name and tell the session; it updates the files.
2. **App Privacy** (no API for it): Privacy Policy URL
   `https://thomasgorisse.github.io/willitfit/privacy/` → **Get Started** → **No, we do not collect
   data from this app** → **Save** → **Publish**.
3. **Version 3.2.0 → App Review Information**: your phone number with country code (the rest is
   filled by the session).
4. If a banner asks for agreements or EU trader status: accept or fill it; nothing is invented here.

Then tell the session "fiche créée". It uploads the build (`ios/scripts/testflight.sh`) and fills
everything below through the App Store Connect API with the existing key: name, subtitle and
French localization, categories, age rating, free price in all territories, version texts,
screenshots, review notes, copyright, the internal TestFlight group and What to Test. Sections 1–6
below remain the manual fallback if the key lacks the rights.

## Before opening Connect (agent / release operator)

- The PR's **iOS** workflow must be green, including **Unsigned Release archive** and
  **App Store screenshots**. Download `appstore-screenshots` from that same run and
  inspect the 20 images for layout, translated text and complete 3D rendering.
  The older `ios-captures` artifact is additional QA, not the listing upload set.
- Publish the iOS section in `privacy-policy-ios.html` at the existing
  `https://thomasgorisse.github.io/willitfit/privacy/` page in the website repository.
  Keep the Android policy under its own heading; update the page's Android-only
  introduction to identify both platforms. This is agent work, not an ASC task for Thomas.
  **Submission gate:** the live page currently only describes Android/Google services;
  the iOS policy is prepared here but has not been deployed by this branch.
- Check the shared Mac has at least 8 GiB free before upload; it had only 6.8 GiB
  during preparation. Xcode must already be signed in to team `5G3DZ3TH45` and the
  existing API key must have access to this app. Never paste a private key into ASC,
  a terminal command, a PR, or this repository.

## 1. Apps → + → New App (Thomas; this unlocks the upload)

| Field | Value |
| --- | --- |
| Platforms | **iOS** (the same app supports iPhone and iPad) |
| Name | Copy `en-US/name.txt`: **Will It Fit: Furniture & Trunk** (American English); `en-GB/name.txt` keeps **Will It Fit: Door & Car Boot** |
| Primary language | **English (U.S.)** |
| Bundle ID | **com.gorisse.thomas.willitfit** |
| SKU | **willitfit-ios** |
| User access | **Full Access** |

Click **Create**. If the bundle ID is absent, register the explicit identifier
`com.gorisse.thomas.willitfit` under Certificates, Identifiers & Profiles →
Identifiers → App IDs (description `Will It Fit`, no extra capabilities), then return.
If the name is unavailable, Thomas must choose a new name and update the name files;
name availability cannot be checked without creating the record.

After Create, the release operator can run from the repository root:

```sh
ASC_KEY_ID=… ASC_ISSUER_ID=… bash ios/scripts/testflight.sh
```

Use the existing key identifiers locally. The script generates the project, archives,
signs and uploads; no separate export command is needed. It retains the timestamp
build number. Do not retry within the same minute with the same build number.
The marketing version stays **3.2.0**, deliberately aligned with Android by PR #76
(commit `537fd5e`); create the first version page as **3.2.0**, not 1.0.
Do not wait for processing to complete before filling the following pages.

## 2. Distribution → App Information

| Field | Value |
| --- | --- |
| English name / subtitle | `en-US/name.txt` / `en-US/subtitle.txt` |
| Add localization | **French (France)**; paste `fr-FR/name.txt` / `fr-FR/subtitle.txt` |
| Primary category | **Utilities** |
| Secondary category | **Lifestyle** |
| Content rights | **Yes, it contains/shows third-party content, and I have the necessary rights** (bundled CC-BY sofas/bicycle and CC0 lighting; credits are in app Settings and `ios/README.md`) |
| License agreement | **Apple's Standard License Agreement** |
| Regulated medical device, if asked | **No** |

Age Ratings → **Set Up / Edit**, answer each descriptor below and Save.
The resulting global rating is expected to be **4+**; keep Apple's regional ratings.
Do not select Made for Kids or override to a higher rating.

| Questionnaire group | Answers |
| --- | --- |
| In-app controls | Parental controls **No**; age assurance **No** |
| Capabilities | Unrestricted web access **No**; user-generated content **No**; social media **No**; social media disabled under 13 **No**; messaging/chat **No**; shared location **No**; advertising **No** |
| Mature themes | Profanity/crude humor **None**; horror/fear **None**; alcohol/tobacco/drugs **None**; dating/relationships **No** |
| Medical / wellness | Medical or treatment information **None**; health/wellness topics **No** |
| Sexuality / nudity | Mature/suggestive themes **None**; sexual content/nudity **None**; graphic sexual content/nudity **None** |
| Violence | Cartoon/fantasy **None**; realistic **None**; prolonged graphic/sadistic **None**; guns/weapons **None** |
| Chance activities | Gambling **No**; simulated gambling **None**; contests **None**; loot boxes **No** |
| Age category / override | No override; **not Made for Kids** |

Sharing uses the system share sheet. There is no in-app public feed, chat, arbitrary
web browser or shared location. These answers describe this iOS binary, not Android.

## 3. Distribution → Pricing and Availability

- Add price: base country **France**, price **0.00 (Free)**, starting **today**, no end date.
- App availability: **All Countries or Regions**; enable future territories if offered.
- Distribution method: **Public — discoverable by anyone on the App Store**.
- In-App Purchases: **none to add**. All features are free.
- If agreements or EU trader compliance blocks availability: complete the account
  banner with `<Thomas: legal business/trader identity, address, verified phone and email>`.
  These are account declarations; no address or trader answer is invented here.

## 4. Distribution → App Privacy

- Privacy Policy URL: copy `en-US/privacy_url.txt` (same value in French).
  Check that the iOS section described above is live first.
- **Get Started → Do you or your third-party partners collect data from this app? →
  No, we do not collect data from this app → Save → Publish**.
- The label must read **Data Not Collected**. No tracking, analytics or advertising.
- User Privacy Choices URL: **leave blank** (no account or server-side data to delete).

## 5. Distribution → iOS App → version 3.2.0

Select English (U.S.), then add/select French (France). For each language:

| Field | Source / value |
| --- | --- |
| iPhone 6.9-inch screenshots | Artifact `iphone-6.9/<locale>/1-home.png` through `5-lift.png`, in numeric order (1320 × 2868) |
| iPad 13-inch screenshots | Artifact `ipad-13/<locale>/1-home.png` through `5-lift.png`, in numeric order (2064 × 2752) |
| Promotional text | `<locale>/promotional_text.txt` |
| Description | `<locale>/description.txt` |
| Keywords | `<locale>/keywords.txt` (paste one line without the final newline) |
| Support URL | `<locale>/support_url.txt` |
| Marketing URL | Leave blank (optional) |
| Copyright | `<locale>/copyright.txt`: **2026 Thomas Gorisse** |
| Version | **3.2.0** |
| What's New | Leave blank for this first App Store version |

Below the localized text:

| Field | Value |
| --- | --- |
| Build | Select the processed **3.2.0** build with the timestamp printed by the upload script |
| Export compliance | The bundle declares **no non-exempt encryption**; no encryption document is required for this app. If prompted about non-exempt encryption, **No** |
| App Review sign-in | **Sign-in required: unchecked**; username/password blank |
| Review notes | `en-US/review_notes.txt` (French translation in `fr-FR/review_notes.txt`) |
| Review first name | **Thomas** |
| Review last name | **Gorisse** |
| Review phone | `<Thomas: reachable phone number with country code>` |
| Review email | **thomas.gorisse@gmail.com** |
| Attachment | None |
| Version release | **Manually release this version** |
| Game Center / routing coverage / App Clip | None |

Save. For TestFlight alone, an App Store review submission is not required.
After camera QA and screenshot inspection, **Add for Review → Submit to App Review**
when ready for the public launch. No accessibility support claims should be selected
without separately validating them on devices.

## 6. TestFlight (after Apple's build processing)

- Test Information: beta description from `en-US/description.txt`, feedback email
  **thomas.gorisse@gmail.com**, support/privacy URLs from the corresponding files.
  Add the French text if localizing the beta information.
- Beta App Review Information, if requested: same Thomas contact and no sign-in;
  notes from `en-US/review_notes.txt`. External testing requires a separate beta review.
- Internal Testing → **+** → group **Will It Fit Internal** → enable automatic
  distribution if desired → add `<Thomas: existing ASC users to include; at least yourself>`.
- Open the group → **Add Build** → select the processed timestamp build **3.2.0**.
- What to Test: copy `en-US/what_to_test.txt`; add `fr-FR/what_to_test.txt` for French.
- Install through TestFlight on `<Thomas: iPhone/iPad available for camera QA>`.
  Check manual entry, the four verdicts, share, AR placement/photo, two-point tape,
  and LiDAR opening scan where supported. Camera accuracy still needs real hardware;
  simulator screenshots cannot establish it.

References checked against Apple Help:
[screenshot sizes](https://developer.apple.com/help/app-store-connect/reference/app-information/screenshot-specifications/),
[age descriptors](https://developer.apple.com/help/app-store-connect/reference/app-information/age-ratings-values-and-definitions/),
[privacy](https://developer.apple.com/help/app-store-connect/manage-app-information/manage-app-privacy).
