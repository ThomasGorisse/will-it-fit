#!/usr/bin/env bash
# Tour of Will It Fit (debug build, com.gorisse.thomas.willitfit.debug).
# First launch (onboarding, two pages), then every passage opened from a shared check link, the way
# a friend's link opens it: door, car boot, hallway turn, lift, stairs. Then the evening (dark)
# view and French, then the brand-colour screens. Each screen is a PNG in $SORTIE, named
# in order; coverage.txt records missing steps and emulator-only limitations. On GitHub, a missing
# step fails the tour: its words were not on screen.
#
# WIF_TOUR_FULL=1 adds the longer brand-colour/moving-day tour, for a real phone such as the Pixel 4a bench:
#   ANDROID_SERIAL=… APK=… SORTIE=… WIF_TOUR_FULL=1 bash tools/qa/wif-tour.sh
# Run by .github/workflows/nightly.yml (GitHub emulator) and by the pro machine's channel
# (profile-private machine-pro.sh --scenario tools/qa/wif-tour.sh): both set ANDROID_SERIAL, APK
# and SORTIE. Taps aim at a text (uiautomator dump), not at coordinates; a step it cannot find is
# logged and the tour goes on.
set -u
P=${WIF_PACKAGE:-com.gorisse.thomas.willitfit.debug}
OUT=${SORTIE:-/tmp/wif-tour}; mkdir -p "$OUT"
SECONDS=0
: > "$OUT/coverage.txt"
report() { echo "$*" | tee -a "$OUT/coverage.txt"; }
WAIT=${WIF_WAIT:-8}   # seconds for a 3D scene to settle; software GPU on CI is slow
# Why the app closed, if it did: crashes, "isn't responding", memory kills.
trap 'adb logcat -d -b crash > "$OUT/crash.txt" 2>/dev/null
  adb logcat -d -b events 2>/dev/null | grep -E "am_(crash|anr|kill|proc_died)" | grep -i willitfit > "$OUT/ends.txt"
  adb logcat -d 2>/dev/null | grep -E "WillItFit|SceneRecorder|MediaCodec|MediaMuxer|AndroidRuntime|DEBUG  *:|ActivityManager.*willitfit" | tail -n 1500 > "$OUT/log.txt"' EXIT
LINK=https://thomasgorisse.github.io/willitfit/check/
a() { adb shell "$@"; }
shot() { adb exec-out screencap -p > "$OUT/$1.png" 2>/dev/null && echo "shot $1 (${SECONDS}s)"; }

# Decode XML entities (notably apostrophes/ampersands) and use only visible semantic labels.
# EditText labels may be merged into its text or exposed as descendants by Compose.
dump_ui() {
  : > "$OUT/current-ui.xml"
  if ! a uiautomator dump /sdcard/wif-ui.xml >/dev/null 2>&1; then
    report "UI dump failed; current snapshot left empty" >&2
    return 1
  fi
  a cat /sdcard/wif-ui.xml > "$OUT/current-ui.xml" 2>/dev/null
}
ui() {  # ui <center|field|has|scroll> <label> [up|down]
  python3 - "$OUT/current-ui.xml" "$@" <<'PY_UI'
import re, sys, xml.etree.ElementTree as ET
try:
    root = ET.parse(sys.argv[1]).getroot()
except (ET.ParseError, OSError):
    sys.exit(1)
mode, want = sys.argv[2:4]
def bounds(node):
    b = tuple(map(int, re.findall(r"\d+", node.get("bounds", ""))))
    return b if len(b) == 4 else (0, 0, 0, 0)
def visible(node):
    x1, y1, x2, y2 = bounds(node)
    return x2 > x1 and y2 > y1
def matches(node):
    return any(want in v.splitlines() or want in v.split(", ") for v in
               (node.get("text", ""), node.get("content-desc", "")))
if mode == "scroll":
    # Derive the swipe from the actual vertical scroll container, never a screen position.
    candidates = [n for n in root.iter("node") if n.get("scrollable") == "true"
                  and visible(n) and bounds(n)[3] - bounds(n)[1] > bounds(n)[2] - bounds(n)[0]]
    if candidates:
        n = max(candidates, key=lambda n: (bounds(n)[2]-bounds(n)[0]) * (bounds(n)[3]-bounds(n)[1]))
        x1, y1, x2, y2 = bounds(n)
        top, bottom = y1 + (y2-y1)//5, y2 - (y2-y1)//5
        if sys.argv[4] == "up": top, bottom = bottom, top
        print((x1+x2)//2, bottom, (x1+x2)//2, top)
        sys.exit(0)
else:
    for n in root.iter("node"):
        match = matches(n)
        if mode == "field":
            match = n.get("class") == "android.widget.EditText" and any(matches(c) for c in n.iter())
        if match and visible(n):
            if mode != "has":
                x1, y1, x2, y2 = bounds(n)
                print((x1+x2)//2, (y1+y2)//2)
            sys.exit(0)
sys.exit(1)
PY_UI
}
center_of() { dump_ui; ui center "$1"; }
tap_text() {
  local xy
  for _ in 1 2 3 4 5 6; do
    dismiss_anr
    xy=$(center_of "$1"); [ -n "$xy" ] && {
      # shellcheck disable=SC2086 # Two integer coordinates from ui.
      a input tap $xy; echo "tap \"$1\" ($xy)"; return 0; }
    sleep 1
  done
  report "not found: \"$1\""; return 1
}
# A slow emulator may say the app "isn't responding" while Filament starts: wait, and say so.
dismiss_anr() {
  local xy; xy=$(center_of "Wait"); [ -n "$xy" ] && {
    # shellcheck disable=SC2086 # Two integer coordinates from ui.
    a input tap $xy; echo "ANR dialog: tapped Wait"; sleep 3;
  }
}
# Bounded scrolling, anchored by the sought text and the UI's scrollable bounds.
seek_text() {  # seek_text <label> [up|down]
  local swipe
  for _ in 1 2 3 4 5 6; do
    dump_ui
    if ui has "Wait" && ui has "Close app"; then dismiss_anr; sleep 5; continue; fi
    ui has "$1" && return 0
    swipe=$(ui scroll "" "${2:-down}")
    [ -n "$swipe" ] || break
    # shellcheck disable=SC2086 # Four integer coordinates from ui.
    a input swipe $swipe 250; sleep 1
  done
  report "not found after scrolling: \"$1\""; return 1
}
set_field() {  # set_field <semantic label> <ASCII value>
  local xy
  dump_ui; xy=$(ui field "$1")
  if [ -z "$xy" ]; then report "editable field not found: $1"; return 1; fi
  # shellcheck disable=SC2086 # Two integer coordinates from ui.
  a input tap $xy; sleep 0.3
  # API 34 CI: Ctrl+A selects the whole value, including multi-digit old measurements.
  a input keycombination 113 29
  a input text "$2"
  a input keyevent KEYCODE_BACK; sleep 1
}
capture() {  # capture <name> <required visible label>...
  local name=$1 missing=0 label; shift
  # The CI emulator renders 3D in software: the app can answer late and Android shows "isn't responding".
  # Be patient: tap Wait and look again, up to about a minute, before calling a label missing.
  for _ in {1..12}; do
    dump_ui
    if ui has "Wait" && ui has "Close app"; then
      dismiss_anr; sleep 5; continue
    fi
    missing=0
    for label in "$@"; do ui has "$label" || missing=1; done
    [ "$missing" -eq 0 ] && break
    sleep 5
  done
  cp "$OUT/current-ui.xml" "$OUT/$name.xml"
  missing=0
  for label in "$@"; do
    ui has "$label" || { report "$name: missing \"$label\" (PNG skipped; see XML)"; missing=1; }
  done
  if [ "$missing" -eq 0 ]; then
    # The ANR dialog can appear between the dump and the screenshot: never keep a shot that shows it.
    dump_ui
    if ui has "Wait" && ui has "Close app"; then dismiss_anr; sleep 5; fi
    if shot "$name"; then
      report "$name: captured"
    else
      rm -f "$OUT/$name.png"
      report "$name: screencap failed"
      return 1
    fi
  else
    return 1
  fi
}
# A shared check, opened in the app as from a link.
start_check() {
  a am start -W -a android.intent.action.VIEW -d "'$LINK#$1'" -p "$P" >/dev/null 2>&1
  sleep "$WAIT"; dismiss_anr
}
open_check() {  # open_check <name> <fragment> [required visible labels...]
  local name=$1 fragment=$2; shift 2
  start_check "$fragment"
  if [ "$#" -gt 0 ]; then capture "$name" "$@"; else shot "$name"; fi
}
# The manifest accepts SEND text/plain; subject supplies the saved object's name.
share_listing() {  # share_listing <cube side in cm>
  a am start -W -a android.intent.action.SEND -t text/plain -p "$P" \
    --es android.intent.extra.SUBJECT "'Moving cube'" \
    --es android.intent.extra.TEXT "'$1 x $1 x $1 cm'" >/dev/null 2>&1
  sleep 3
}

# Skip uses TextAction on both welcome pages. Capture each in both languages and themes before
# finishing onboarding; changing the app locale recreates the activity and preserves its step.
welcome_variants() {  # welcome_variants <page>
  local page=$1 mode locale night skip title
  for mode in en-light fr-dark; do
    case "$mode" in fr-*) locale=fr-FR; skip=Passer ;; *) locale=en-GB; skip=Skip ;; esac
    case "$locale/$page" in
      fr-FR/object) title="Que déplacez-vous ?" ;;
      fr-FR/spaces) title="Par où faut-il passer ?" ;;
      en-GB/object) title="What are you moving?" ;;
      en-GB/spaces) title="Where must it go through?" ;;
    esac
    case "$mode" in *-dark) night=yes ;; *) night=no ;; esac
    a cmd locale set-app-locales "$P" --locales "$locale" >/dev/null 2>&1
    a cmd uimode night "$night" >/dev/null 2>&1; sleep 2
    capture "text-welcome-$page-$mode" "$skip" "$title"
  done
  a cmd locale set-app-locales "$P" --locales en-GB >/dev/null 2>&1
  a cmd uimode night no >/dev/null 2>&1; sleep 2
}

# Mandatory CI coverage, independent of WIF_TOUR_FULL (which adds the longer moving-day tour).
# Existing screens only. Never open external pages: the proof is the app's links and glyphs.
text_action_tour() {  # text_action_tour <en-light|fr-dark>
  local mode=$1 locale night edit choose back settings units privacy
  case "$mode" in
    fr-*) locale=fr-FR; edit="Changer d’objet ou de dimensions"; choose='Trouver ma voiture'
          back=Retour; settings=Réglages; units=Unités; privacy='Politique de confidentialité' ;;
    *) locale=en-GB; edit='Change object or sizes'; choose='Find your car'
       back=Back; settings=Settings; units=Units; privacy='Privacy policy' ;;
  esac
  case "$mode" in *-dark) night=yes ;; *) night=no ;; esac
  a cmd locale set-app-locales "$P" --locales "$locale" >/dev/null 2>&1
  a cmd uimode night "$night" >/dev/null 2>&1
  # A fresh process frees the previous software-rendered 3D scenes on the GitHub emulator.
  a am force-stop "$P"; sleep 1
  start_check 'o=60x60x60&boot=111x77x123x101x88'
  capture "text-boot-navigation-$mode" "$edit"
  if seek_text "$choose"; then
    capture "text-boot-selector-$mode" "$choose"
    if tap_text "$choose"; then
      capture "text-boot-catalogue-$mode" "$choose" "$back"
      tap_text "$back"; sleep 1
    fi
  fi
  # The same action returns to Home; it must still be reachable after scrolling the fields.
  if seek_text "$edit" up && tap_text "$edit"; then
    sleep "$WAIT"
    if tap_text "$settings"; then
      # Home's gear is also named Settings: wait for a row only the Settings screen has.
      capture "text-settings-$mode" "$units"
      if seek_text "$privacy"; then capture "text-settings-privacy-$mode" "$settings" "$privacy"; fi
      # The ARCore title is not localized. Keep the end of the notice in frame, even when it
      # wraps further in French. Licences follows it, so seeking that row brings both into view.
      local licences='Open-source licences'
      [ "$locale" = fr-FR ] && licences='Licences open source'
      if seek_text "$licences"; then capture "text-settings-arcore-$mode" "$settings" 'Google Play Services for AR'; fi
      tap_text "$back"; sleep 1
    fi
  fi
}

if [ -n "${APK:-}" ]; then
  adb install -r "$APK" || exit 1
fi
a cmd uimode night no >/dev/null 2>&1
# The hosted emulator is slow enough that system_server, the launcher or the app trip "isn't responding"
# and the dialog hides the screen being captured. Hide those dialogs for the tour (emulator setting).
a settings put global hide_error_dialogs 1 >/dev/null 2>&1
a am force-stop "$P"; a pm clear "$P" >/dev/null; sleep 1
a pm grant "$P" android.permission.POST_NOTIFICATIONS >/dev/null 2>&1
a cmd locale set-app-locales "$P" --locales en-GB >/dev/null 2>&1

# WIF_TOUR=door: only the door's answer (no, without the legs, yes), in ten minutes instead of forty.
if [ "${WIF_TOUR:-}" = door ]; then
  D="o=220x95x85&p=sofa3&door=78x200"
  door_answers() {  # door_answers <name> <locale> <no|yes> <font scale> <"take off" label> <"without legs" answer>
    a cmd locale set-app-locales "$P" --locales "$2" >/dev/null 2>&1
    a cmd uimode night "$3" >/dev/null 2>&1
    a settings put system font_scale "$4" >/dev/null 2>&1
    a am force-stop "$P"; sleep 1
    start_check "$D"
    shot "door-no-$1"
    if seek_text "$5"; then
      capture "door-offer-$1" "$5"
      if tap_text "$5"; then
        sleep "$WAIT"; seek_text "$6" up
        capture "door-legs-off-$1" "$6"
        sleep 3; shot "door-legs-off-$1-later"
      fi
    fi
  }
  door_answers en-light en-GB no 1.0 "Check without its legs" "Yes, without its legs"
  door_answers fr-dark fr-FR yes 1.0 "Vérifier sans les pieds" "Oui, sans ses pieds"
  door_answers fr-light-large fr-FR no 1.5 "Vérifier sans les pieds" "Oui, sans ses pieds"
  door_answers de-dark-large de-DE yes 1.5 "Ohne Füße prüfen" "Ja, ohne die Füße"
  a settings put system font_scale 1.0 >/dev/null 2>&1
  a cmd uimode night no >/dev/null 2>&1
  a cmd locale set-app-locales "$P" --locales fr-FR >/dev/null 2>&1
  a am force-stop "$P"; sleep 1
  film() {  # film <name> <fragment> <answer> <button>: shares the film and keeps the MP4
    a run-as "$P" rm -rf cache/photos >/dev/null 2>&1
    a am force-stop "$P"; sleep 1
    start_check "$2"; capture "film-before-$1" "$3"
    seek_text "$4" && tap_text "$4" || return 0
    sleep 2; shot "film-$1-a"; sleep 2; shot "film-$1-b"; sleep 3; shot "film-$1-c"
    sleep 12; shot "film-$1-share"
    adb exec-out run-as "$P" sh -c 'cat cache/photos/*.mp4' > "$OUT/film-$1.mp4" 2>/dev/null
    if [ "$(wc -c < "$OUT/film-$1.mp4")" -gt 100000 ]; then
      report "film-$1: $(wc -c < "$OUT/film-$1.mp4") bytes"
    else
      report "film-$1: no film"
    fi
    a input keyevent KEYCODE_BACK; sleep 1
  }
  film legs-fr "o=220x95x73&p=sofa3&legs=12&door=78x200" "Oui, sans ses pieds" "Partager un petit film"
  a cmd uimode night yes >/dev/null 2>&1
  film yes-dark-fr "o=60x60x186&p=fridge&door=78x200" "Oui, ça passe" "Partager un petit film"
  a cmd uimode night no >/dev/null 2>&1
  open_check door-yes-fr "o=220x95x85&p=sofa3&door=92x204" "Oui, ça passe"
  open_check door-tight-fr "o=220x95x85&p=sofa3&door=86x204"
  open_check door-height-fr "o=60x60x195&door=90x200" "Oui, ça passe"
  open_check door-too-tall-fr "o=100x100x205&door=110x200"
  a cmd locale set-app-locales "$P" --locales en-US >/dev/null 2>&1
  open_check door-link-without-legs-en "o=220x95x73&p=sofa3&legs=12&door=78x200&u=in" "Yes, without its legs"
  a cmd locale set-app-locales "$P" --locales fr-FR >/dev/null 2>&1
  for passage in "hall=80x80x240" "lift=80x200x110x230x220" "stairs=80x200x18x25x0" "boot=100x78x230x105x80"; do
    a am force-stop "$P"; sleep 1
    open_check "legs-${passage%%=*}-fr" "o=220x95x73&p=sofa3&legs=12&$passage"
  done
  a pull /sdcard/wif-ui.xml "$OUT/" >/dev/null 2>&1
  exit 0
fi

# First launch: what are you moving, where must it go through.
a monkey -p "$P" -c android.intent.category.LAUNCHER 1 >/dev/null 2>&1; sleep "$WAIT"
shot 01-onboarding-object
welcome_variants object
tap_text "Continue"; sleep "$WAIT"
shot 02-onboarding-spaces
welcome_variants spaces
tap_text "Continue"; sleep "$WAIT"
shot 03-home

# The news prompt shows once, on the first check that fits after a second opening (Android 13+). Catch
# it here, before the passage tour spends it: a 60 cm cube in a roomy boot fits.
a am force-stop "$P"; sleep 1
start_check 'o=60x60x60&boot=111x77x123x101x88'
if seek_text "Get a note when new checks arrive?"; then
  capture "text-news-prompt-en-light" "Get a note when new checks arrive?" "No thanks"
  tap_text "No thanks"; sleep 1
fi

# Nobody measured this home yet: a listing and moving day give an example, not an answer.
example_tour() {  # example_tour <mode> <locale> <night> <example> <listing answer> <keep label> <kept label> <My home>
  a cmd locale set-app-locales "$P" --locales "$2" >/dev/null 2>&1
  a cmd uimode night "$3" >/dev/null 2>&1
  a am force-stop "$P"; sleep 1
  share_listing 60
  capture "example-listing-$1" "$4" "$5"
  # The second pass finds the cube already kept.
  dump_ui; ui has "$7" || tap_text "$6"
  a input keyevent KEYCODE_BACK; sleep 1
  # Capture waits for the screen; a search would give up on the one still leaving.
  tap_text "$8"; capture "example-my-home-$1" "Moving cube" "$4"
}
example_tour en-light en-GB no "Example · Door, Hallway" "It gets in" "Keep for moving day" "Kept in My home" "My home"
example_tour fr-dark fr-FR yes "Exemple · Porte, Couloir" "Ça passe" "Garder pour le déménagement" "Gardé dans Mon logement" "Mon logement"
a cmd locale set-app-locales "$P" --locales en-GB >/dev/null 2>&1
a cmd uimode night no >/dev/null 2>&1

# Every passage, from a link. A three-seat sofa, 220 x 95 x 85 cm.
O="o=220x95x85&p=sofa3"
open_check 04-door "$O&door=83x204" "No, it won't go through"
if [ "${GITHUB_ACTIONS:-}" != true ]; then
  # The door result once more, later: does the camera settle and the object come into view?
  sleep 15; dismiss_anr; shot 04b-door-later
fi
open_check 05-boot "o=60x60x85&p=washer&boot=100x75x105x100x80" "Yes, it fits in the car boot"
open_check 06-hall "$O&hall=90x90x240" "No, it won't make the turn"
open_check 07-lift "$O&lift=80x200x110x140x220" "No, it won't fit in the lift"
open_check 08-stairs "$O&stairs=90x200x18x25x0" "Yes, it goes up the stairs"
open_check 09-stairs-landing "$O&stairs=90x200x18x25x1" "No, it won't go up the stairs"
open_check 10-stairs-washer "o=60x60x85&p=washer&stairs=80x200x18x25x1" "Yes, it goes up the stairs"

# The evening view.
a cmd uimode night yes >/dev/null 2>&1; sleep 3
open_check 11-stairs-dark "$O&stairs=90x200x18x25x1" "No, it won't go up the stairs"
a cmd uimode night no >/dev/null 2>&1

# French.
a cmd locale set-app-locales "$P" --locales fr-FR >/dev/null 2>&1
a am force-stop "$P"; sleep 1
open_check 12-stairs-fr "$O&stairs=90x200x18x25x1" "Non, ça ne monte pas"
open_check 13-hall-fr "$O&hall=90x90x240" "Non, ça ne passe pas le virage"
a cmd locale set-app-locales "$P" --locales en-GB >/dev/null 2>&1

# Only the hallway's width is typed: the answer names the side it still rests on.
hall_side() {  # hall_side <mode> <locale> <night> <Home's spaces button> <hallway tab> <width label> <example>
  a cmd locale set-app-locales "$P" --locales "$2" >/dev/null 2>&1
  a cmd uimode night "$3" >/dev/null 2>&1
  a am force-stop "$P"; sleep 1
  start_check "$O"
  tap_text "$4"; sleep "$WAIT"
  tap_text "$5"; sleep 2
  # The second pass finds the width already saved.
  if [ "$1" = en-light ]; then seek_text "$6" && set_field "$6" 100; seek_text "$7" up; fi
  capture "hall-side-$1" "$7"
}
hall_side en-light en-GB no "Door, Hallway, Stairs, Lift, Car boot?" Hallway Width "Example · width after the turn"
hall_side fr-dark fr-FR yes "Porte, Couloir, Escalier, Ascenseur, Coffre ?" Couloir Largeur "Exemple · largeur après le virage"

for mode in en-light fr-dark; do text_action_tour "$mode"; done
a cmd locale set-app-locales "$P" --locales en-GB >/dev/null 2>&1
a cmd uimode night no >/dev/null 2>&1

# The screens of the brand-colour motif (home with an object, verdicts, catalogue, listing, My home, Settings).
# A real phone only (WIF_TOUR_FULL=1, the Pixel 4a bench): the CI emulator renders 3D in software and answers
# too late for this part to fit in the job's 45 minutes.
if [ "${WIF_TOUR_FULL:-0}" = 1 ]; then
# Back to English after the locale recreation; an object-only link opens Home directly.
# A fresh process first: after thirteen 3D scenes the software-rendered emulator keeps answering late.
a am force-stop "$P"; sleep 2
a am force-stop "$P"
open_check 14-home-object "o=60x60x85&p=washer" "Will it fit?" "See it in my room" "Door, Hallway, Stairs, Lift, Car boot?"
a cmd uimode night yes >/dev/null 2>&1; sleep 3
capture 14b-home-object-dark "Will it fit?" "See it in my room" "Door, Hallway, Stairs, Lift, Car boot?"
a cmd uimode night no >/dev/null 2>&1; sleep 2
report "Home's second action is 'Door, Hallway, Stairs, Lift, Car boot?'; 'Measure the door with AR' is on the door check."
report "Not covered: live AR placement, AR tape measurements and camera photos. CI disables the back camera; no AR replay is supplied."

# DoorCheck: every orientation of a 60 cm cube has min(width-60, height-60) clearance.
# TIGHT_CM = 2: +20 cm passes, +1 cm is tight, -1 cm blocks. No preset/rotation ambiguity.
open_check 15-door-fits "o=60x60x60&door=80x200" "Yes, it goes through"
open_check 16-door-only-just "o=60x60x60&door=61x200" "Yes, but it's tight"
open_check 17-door-does-not-fit "o=60x60x60&door=59x200" "No, it won't go through"
# Shared links deliberately do not save a home. A real field edit does, on both app versions.
# This records a manually measured 82 cm door without writing version-specific preferences.
set_field "Width" 82 || report "My home setup: door measurement could not be entered"

# Non-preset boot dimensions guarantee the picker label, independent of the selected car.
start_check "o=60x60x60&boot=111x77x123x101x88"
if seek_text "Choose a car boot preset" && tap_text "Choose a car boot preset"; then
  # Generic presets lead the list: filter by name so real car titles AND provenance are visible.
  # The list first, as people see it (generic presets with their provenance), then filtered to real cars.
  capture 18-boot-car-catalogue "Choose a car boot preset"
  set_field "Search cars or presets" Peugeot && sleep 2 && capture 18b-boot-car-catalogue-peugeot "Choose a car boot preset"
  tap_text "Close"
fi

share_listing 60
capture 19-shared-listing "From the listing you shared" "Moving cube" "It gets in" "Keep for moving day"
if tap_text "Keep for moving day"; then
  sleep 1
  capture 19b-listing-kept "Kept in My home"
fi
# Back dismisses the modal sheet; its underlying route is Home.
a input keyevent KEYCODE_BACK; sleep 1
if tap_text "My home"; then
  sleep 2
  capture 20-my-home "My home" "Your spaces" "82 × 200 cm" "Edit" "Measure"
  if seek_text "Moving cube"; then
    capture 20b-my-home-moving-day "Moving day" "Moving cube"
  fi
  a cmd uimode night yes >/dev/null 2>&1; sleep 3
  if seek_text "Your spaces" up; then
    capture 20c-my-home-dark "My home" "Your spaces" "82 × 200 cm" "Edit" "Measure"
  fi
  if seek_text "Moving cube"; then
    capture 20d-my-home-moving-day-dark "Moving day" "Moving cube"
  fi
  a cmd uimode night no >/dev/null 2>&1; sleep 2
  tap_text "Back"; sleep 1
fi

# Also show ListingSheet's literal 'only just' and blocked states against the saved 82 cm door.
# The default 90 cm hallway clears these cubes; the unmeasured boot is excluded by homeVerdict.
share_listing 81
capture 21-listing-only-just "From the listing you shared" "It gets in, but only just" "Keep for moving day"
a input keyevent KEYCODE_BACK; sleep 1
share_listing 83
capture 22-listing-does-not-fit "From the listing you shared" "Door: blocked, 1 cm too big" "Keep for moving day"
a input keyevent KEYCODE_BACK; sleep 1

if tap_text "Settings"; then
  sleep 1
  # Scroll to the ARCore notice so both privacy links are in the frame, without opening them.
  capture 23-settings "Settings"
  # Scroll to the bottom, where the privacy links live, without opening them.
  for _ in 1 2 3 4; do a input swipe 540 1800 540 600 300; sleep 1; done
  capture 23b-settings-privacy "Settings" || shot 23b-settings-privacy
fi
fi

report "Tour elapsed: ${SECONDS}s."

# Did it crash? "GPU hang" in am_anr is the software renderer, not the app: Android then closes it.
adb logcat -d -b crash > "$OUT/crash.txt" 2>/dev/null
[ -s "$OUT/crash.txt" ] && echo "CRASH BUFFER NOT EMPTY" || echo "crash buffer empty"
adb logcat -d -b events 2>/dev/null | grep -E "am_(crash|anr)" | grep -i willitfit
if [ "${GITHUB_ACTIONS:-}" = true ]; then
  if grep -E '^(not found|editable field not found|[^ ]+: (missing|screencap failed))' "$OUT/coverage.txt"; then
    echo "The steps above never came on screen" >&2; exit 1
  fi
  if grep -Fq "$P" "$OUT/crash.txt"; then exit 1; fi
fi
