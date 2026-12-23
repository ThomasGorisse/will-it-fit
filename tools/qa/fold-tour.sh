#!/usr/bin/env bash
# The answer screen unfolded: the same check at the sizes of real foldables and of a tablet, then
# folded and unfolded without restarting. The window's size and density are changed with `wm`, so any
# phone emulator will do; there is no hinge. Needs a real GPU (the pro machine's channel):
#   ANDROID_SERIAL=… APK=… SORTIE=… bash tools/qa/fold-tour.sh
set -u
P=${WIF_PACKAGE:-com.gorisse.thomas.willitfit.debug}
OUT=${SORTIE:-/tmp/wif-fold}; mkdir -p "$OUT"
LINK=https://thomasgorisse.github.io/willitfit/check/
a() { adb shell "$@"; }
shot() { adb exec-out screencap -p > "$OUT/$1.png"; echo "$1 (${SECONDS}s)"; }
window() { a wm size "$1"; a wm density "$2"; sleep 3; } # window <px>x<px> <dpi>
look() { # look <locale> <night yes|no> <font scale>
  a cmd locale set-app-locales "$P" --locales "$1"; a cmd uimode night "$2"; a settings put system font_scale "$3"; sleep 1
} >/dev/null 2>&1
check() { # check <name> <fragment>
  a am force-stop "$P"; sleep 0.5
  a am start -W -a android.intent.action.VIEW -d "'$LINK#$2'" -p "$P" >/dev/null 2>&1; sleep 11; shot "$1"
}
tap() { # tap <visible text>
  local xy
  a uiautomator dump /sdcard/fold.xml >/dev/null 2>&1; a cat /sdcard/fold.xml > "$OUT/ui.xml"
  xy=$(python3 -I - "$OUT/ui.xml" "$1" <<'PY'
import re, sys, xml.etree.ElementTree as ET
for n in ET.parse(sys.argv[1]).iter("node"):
    if sys.argv[2] in (n.get("text"), n.get("content-desc")):
        x1, y1, x2, y2 = map(int, re.findall(r"\d+", n.get("bounds")))
        print((x1 + x2) // 2, (y1 + y2) // 2); break
PY
)
  # shellcheck disable=SC2086 # Two integer coordinates.
  if [ -n "$xy" ]; then a input tap $xy; echo "tap $1 ($xy)"; else echo "not found: $1" | tee -a "$OUT/missing.txt"; fi
}
back() {
  look en-GB no 1.0; a wm size reset; a wm density reset
} >/dev/null 2>&1
trap 'back; echo "crashes:"; adb logcat -d -b crash | grep -A12 willitfit | tail -40' EXIT

[ -n "${APK:-}" ] && [ -f "$APK" ] && adb install -r "$APK" >/dev/null && echo "installed $APK"
a settings put global hide_error_dialogs 1
a pm clear "$P" >/dev/null; adb logcat -c -b crash 2>/dev/null

NO="o=220x95x85&p=sofa3&door=78x200"
GUESS="o=220x95x73&p=sofa3&legs=12&legsGuess=1&door=78x200"
YES="o=220x95x73&p=sofa3&legs=12&door=78x200"
for w in "zfold 1968x2184 420" "zfold-turned 2184x1968 420" "pixelfold 2076x2152 390" "tablet 2560x1600 320" "phone 1080x2400 420"; do
  read -r name size dpi <<< "$w"
  window "$size" "$dpi"
  look fr-FR no 1.0; check "$name-offer" "$NO"; check "$name-guess" "$GUESS"
  look fr-FR yes 1.0; check "$name-yes-dark" "$YES"
  look de-DE no 1.5; check "$name-offer-de-large" "$NO"
done
look fr-FR no 1.0
window 1968x2184 420
check zfold-stairs "o=220x95x85&p=sofa3&stairs=90x200x18x25x0"
check zfold-boot "o=60x60x85&p=washer&boot=100x75x105x100x80"
check zfold-hall "o=220x95x85&p=sofa3&hall=100x100x240"
check zfold-lift "o=220x95x85&p=sofa3&lift=80x200x110x230x220"

# The margin's tag over the lintel, whole: a tall box that passes, and one higher than the door.
check zfold-tall "o=60x60x186&door=78x200"
window 1080x2400 420; check phone-tall "o=60x60x186&door=78x200"; check phone-too-tall "o=100x100x230&door=78x200"

# Folding keeps the check, its passage and its legs; nothing restarts.
window 1080x2400 420; check fold-0-phone "$NO"
tap "Vérifier sans les pieds"; sleep 4; shot fold-1-phone-legs-off
window 1968x2184 420; sleep 3; shot fold-2-unfolded
tap "Escalier"; sleep 5; shot fold-3-unfolded-stairs
window 1080x2400 420; sleep 3; shot fold-4-folded-stairs

# Typing beside the scene, then the film.
window 1968x2184 420; check zfold-type "$YES"
tap "78"; sleep 2; shot zfold-type-keyboard
a input keyevent KEYCODE_BACK; sleep 1
tap "Partager un petit film"; sleep 3; shot zfold-film-a; sleep 3; shot zfold-film-b; sleep 14; shot zfold-film-share
f=$(a "run-as $P ls cache/photos" 2>/dev/null | tr -d '\r' | grep mp4 | tail -1)
[ -n "$f" ] && adb exec-out "run-as $P cat cache/photos/$f" > "$OUT/zfold-film.mp4"
a input keyevent KEYCODE_BACK
for w in "zfold 1968x2184 420" "zfold-turned 2184x1968 420" "pixelfold 2076x2152 420" "tablet 2560x1600 320"; do
  read -r name size dpi <<< "$w"; window "$size" "$dpi"; a am force-stop "$P"
  a am start -W -n "$P/com.gorisse.thomas.willitfit.MainActivity" >/dev/null 2>&1; sleep 11; shot "$name-home"
done
