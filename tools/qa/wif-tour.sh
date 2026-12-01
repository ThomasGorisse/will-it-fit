#!/usr/bin/env bash
# A filmed tour of Will It Fit (debug build, com.gorisse.thomas.willitfit.debug), about two minutes.
# First launch (onboarding, two pages), then every passage opened from a shared check link, the way
# a friend's link opens it: door, car boot, hallway turn, lift, stairs. Then the evening (dark)
# view and French. Each screen is a PNG in $SORTIE, named in order.
#
# Run by .github/workflows/qa-captures.yml (GitHub emulator) and by the pro machine's channel
# (profile-private machine-pro.sh --scenario tools/qa/wif-tour.sh): both set ANDROID_SERIAL, APK
# and SORTIE. Taps aim at a text (uiautomator dump), not at coordinates; a step it cannot find is
# logged and the tour goes on.
set -u
P=${WIF_PACKAGE:-com.gorisse.thomas.willitfit.debug}
OUT=${SORTIE:-/tmp/wif-tour}; mkdir -p "$OUT"
WAIT=${WIF_WAIT:-8}   # seconds for a 3D scene to settle; software GPU on CI is slow
LINK=https://thomasgorisse.github.io/willitfit/check/
a() { adb shell "$@"; }
shot() { adb exec-out screencap -p > "$OUT/$1.png" 2>/dev/null && echo "shot $1"; }

center_of() {
  a uiautomator dump /sdcard/wif-ui.xml >/dev/null 2>&1
  a cat /sdcard/wif-ui.xml 2>/dev/null | python3 -c '
import re, sys
want = sys.argv[1]
for m in re.finditer(r"<node [^>]*>", sys.stdin.read()):
    n = m.group(0)
    t = re.search(r"\btext=\"([^\"]*)\"", n); d = re.search(r"content-desc=\"([^\"]*)\"", n)
    if want in ((t.group(1) if t else ""), (d.group(1) if d else "")):
        x1, y1, x2, y2 = map(int, re.search(r"bounds=\"\[(\d+),(\d+)\]\[(\d+),(\d+)\]\"", n).groups())
        print((x1 + x2) // 2, (y1 + y2) // 2); break' "$1"
}
tap_text() {
  local xy
  for _ in 1 2 3 4; do
    xy=$(center_of "$1"); [ -n "$xy" ] && { a input tap $xy; echo "tap \"$1\" ($xy)"; return 0; }
    sleep 1
  done
  echo "not found: \"$1\""; return 1
}
# A slow emulator may say the app "isn't responding" while Filament starts: wait, and say so.
dismiss_anr() {
  local xy; xy=$(center_of "Wait"); [ -n "$xy" ] && { a input tap $xy; echo "ANR dialog: tapped Wait"; sleep 3; }
}
# A shared check, opened in the app as from a link.
open_check() {  # open_check <name> <fragment>
  a am start -W -a android.intent.action.VIEW -d "'$LINK#$2'" -p "$P" >/dev/null 2>&1
  sleep "$WAIT"; dismiss_anr; shot "$1"
}

[ -n "${APK:-}" ] && [ -f "$APK" ] && adb install -r "$APK" >/dev/null && echo "installed $APK"
a cmd uimode night no >/dev/null 2>&1
a am force-stop "$P"; a pm clear "$P" >/dev/null; sleep 1
a pm grant "$P" android.permission.POST_NOTIFICATIONS >/dev/null 2>&1
a cmd locale set-app-locales "$P" --locales en-GB >/dev/null 2>&1

# First launch: what are you moving, where must it go through.
a monkey -p "$P" -c android.intent.category.LAUNCHER 1 >/dev/null 2>&1; sleep "$WAIT"
shot 01-onboarding-object
tap_text "Continue"; sleep "$WAIT"
shot 02-onboarding-spaces
tap_text "Continue"; sleep "$WAIT"
shot 03-home

# Every passage, from a link. A three-seat sofa, 220 x 95 x 85 cm.
O="o=220x95x85&p=sofa3"
open_check 04-door "$O&door=83x204"
# The door result once more, later: does the camera settle and the object come into view?
sleep 15; dismiss_anr; shot 04b-door-later
open_check 05-boot "o=60x60x85&p=washer&boot=100x75x105x100x80"
open_check 06-hall "$O&hall=90x90x240"
open_check 07-lift "$O&lift=80x200x110x140x220"
open_check 08-stairs "$O&stairs=90x200x18x25x0"
open_check 09-stairs-landing "$O&stairs=90x200x18x25x1"
open_check 10-stairs-washer "o=60x60x85&p=washer&stairs=80x200x18x25x1"

# The evening view.
a cmd uimode night yes >/dev/null 2>&1; sleep 3
open_check 11-stairs-dark "$O&stairs=90x200x18x25x1"
a cmd uimode night no >/dev/null 2>&1

# French.
a cmd locale set-app-locales "$P" --locales fr-FR >/dev/null 2>&1
a am force-stop "$P"; sleep 1
open_check 12-stairs-fr "$O&stairs=90x200x18x25x1"
open_check 13-hall-fr "$O&hall=90x90x240"
a cmd locale set-app-locales "$P" --locales en-GB >/dev/null 2>&1

# Did it crash?
adb logcat -d -b crash > "$OUT/crash.txt" 2>/dev/null
[ -s "$OUT/crash.txt" ] && echo "CRASH BUFFER NOT EMPTY" || echo "crash buffer empty"
