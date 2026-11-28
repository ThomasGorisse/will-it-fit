# Will It Fit 3.2.0 release preparation

## Changes

- Changed `versionName` from `3.1.0` to `3.2.0` in `app/build.gradle.kts`.
- Preserved the documented versionCode policy exactly: a release build supplies
  `-PversionCode=<current epoch minutes>`; the checked-in fallback remains `29_908_470`.
  No release versionCode was generated in this session.
- Replaced `store/play/<locale>/changelogs/default.txt` for the six explicitly requested
  locales: en-US, de-DE, es-ES, fr-FR, it-IT and pt-BR. The repository actually has 16
  configured locales; the other ten changelogs are unchanged and no locale was added.
- Notes lead with the 3D car boot/trunk check and its 20 vehicle profiles, distinguish
  measured from estimated dimensions, explain straight/diagonal/seats-folded results,
  and describe the one-tap share card. Each locale uses its own wording.
- Used “popular models” rather than claiming a verified best-selling ranking:
  `CAR_TRUNK_MODE.md` explicitly says the catalogue is not the current twenty sales leaders.
- #66 removes the unused billing permission while premium is disabled. It introduces
  no new in-app interaction; the notes retain the existing free/offline/no-ads/no-account
  message without presenting it as a newly added feature.

## Checks run

Read `README.md` and `store/play/README.md` before making changes.

`df -h /` (exit 0):

```text
Filesystem        Size    Used   Avail Capacity iused ifree %iused  Mounted on
/dev/disk3s1s1   228Gi    13Gi   7.7Gi    63%    487k   82M    1%   /
```

Free space was above the required 6 GiB stop threshold.

`python3 store/play/check.py` (exit 0; actual output):

```text
Characters (title / short / full / what's new; limits 30 / 80 / 4000 / 500):
en-US: 30/30 / 76/80 / 2879/4000 / 329/500
fr-FR: 30/30 / 72/80 / 3348/4000 / 349/500
de-DE: 30/30 / 74/80 / 3270/4000 / 331/500
es-ES: 29/30 / 80/80 / 3260/4000 / 358/500
it-IT: 30/30 / 80/80 / 3257/4000 / 357/500
pt-BR: 30/30 / 73/80 / 3142/4000 / 360/500
en-GB: 30/30 / 72/80 / 2885/4000 / 240/500
es-419: 30/30 / 79/80 / 3233/4000 / 263/500
nl-NL: 30/30 / 78/80 / 3197/4000 / 253/500
pl-PL: 30/30 / 77/80 / 3148/4000 / 285/500
sv-SE: 29/30 / 77/80 / 2978/4000 / 270/500
tr-TR: 30/30 / 77/80 / 3081/4000 / 254/500
ja-JP: 22/30 / 42/80 / 1407/4000 / 146/500
ko-KR: 21/30 / 59/80 / 1593/4000 / 166/500
id: 30/30 / 78/80 / 3209/4000 / 246/500
ru-RU: 29/30 / 71/80 / 3164/4000 / 273/500
feature-graphic.png: 1024x500, 8-bit RGB, no alpha
PASS: 64 text files across 16 locales; all character limits checked.
```

Additional read-only inline Python assertions compared the build file against `HEAD`
and checked the changed changelog paths and lengths (exit 0; actual output):

```text
PASS: versionName is 3.2.0; versionCode policy and all other build configuration are unchanged.
de-DE: 331/500 characters (including final LF)
en-US: 329/500 characters (including final LF)
es-ES: 358/500 characters (including final LF)
fr-FR: 349/500 characters (including final LF)
it-IT: 357/500 characters (including final LF)
pt-BR: 360/500 characters (including final LF)
PASS: release notes updated in exactly the six requested existing locales; no locale added.
```

`git diff --check` passed (exit 0, no output).
No Python or npm unit suite was found. The existing app unit tests are Kotlin/Gradle
tests and were not run under this session's no-Gradle rule.

## What remains

The requested worktree edits and light checks are complete. No commit, push or PR
creation was performed. A later authorized session can commit/push these changes and
open the release PR so GitHub CI can compile the app and run its unit tests.

**Nothing was compiled locally.** No Gradle or xcodebuild command was run, and no CI
run was triggered or verified in this session. Existing car-boot documentation records
that on-screen behavior, exported PNG appearance and share-sheet handoff still need
visual verification; these release edits do not establish that validation.

No paid API call, deploy, store or Play/App Store action was performed. No credentials,
keys, `.env`, `local.properties` or `gradle.properties` were read.

Device actions: **none**. No device/package install, uninstall, launch, start or stop;
no ADB command, emulator or simulator was used.
