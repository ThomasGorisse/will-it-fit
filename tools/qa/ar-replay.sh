#!/usr/bin/env bash
# AR without a phone in hand: replays a recorded ARCore session (an .mp4 from the SceneView demo's
# recorder, sceneview://demo/ar-rerun?tab=session-mp4) into the debug build, and checks the two AR
# screens on a real ARCore device. ARCore does not replay on the emulator: 0 frames means untested.
#
#   1. Placement ("See it in my room"): the object lands on the floor by itself.
#      Pass = the ARReplay log reaches anchors>=1 and models>=1.
#   2. AR tape ("Measure with AR"): two points dropped where the dot aims (+ at TAPE_AT1 and
#      TAPE_AT2 seconds). Pass = the length card shows. The length is whatever the clip's camera
#      path aims at, here a stretch of floor.
#   3. Door width by touch: the door tab from a shared link, "Measure the door with AR", then two
#      touches on the floor at the foot of each jamb (DOOR_T1, DOOR_T2 in screen px) when the
#      clip reaches DOOR_AT seconds, "Use as door width", and back to the verdict.
#      Pass = a width between DOOR_MIN and DOOR_MAX cm lands in the door's width field.
#      The replay starts 1 to 2 s late, and not the same each time: ar-replay-sync.py finds where
#      the clip is by matching a screenshot against the clip's frames, then touches on time.
#      The defaults fit the reference clip, ar-session-20261201-225659.mp4 (Pixel 9, 172 s), on
#      the Pixel 4a (1080 x 2340): at 29 s the camera rests on the door of a small room.
#      Another clip needs its own values: set DOOR_AT empty to skip this check.
#
# Exit 0 = every check PASS.
# Env: ANDROID_SERIAL; CLIP (local .mp4, pushed once into the app's files dir: the debug build only
# reads a clip from there); APK (optional, installed first); SORTIE (captures, default /tmp/wif-ar).
# The debug build reads `--es ar_playback_file`, and logs ARReplay once a second (MainActivity).
# The clip is read once, when the AR session starts: each screen gets its own fresh launch.
set -u
P=${WIF_PACKAGE:-com.gorisse.thomas.willitfit.debug}
OUT=${SORTIE:-/tmp/wif-ar}; mkdir -p "$OUT"
SETTLE=${PLACE_WAIT:-20}
AT1=${TAPE_AT1:-8}; AT2=${TAPE_AT2:-12}
DOOR_AT=${DOOR_AT-29.0}; DOOR_T1=${DOOR_T1:-410 1900}; DOOR_T2=${DOOR_T2:-925 1900}
DOOR_MIN=${DOOR_MIN:-60}; DOOR_MAX=${DOOR_MAX:-95}
DEV_CLIP=/sdcard/Android/data/$P/files/ar.mp4
a() { adb shell "$@"; }
shot() { adb exec-out screencap -p > "$OUT/$1.png" 2>/dev/null && echo "shot $1"; }

texts() {
  a uiautomator dump /sdcard/wif-ui.xml >/dev/null 2>&1
  a cat /sdcard/wif-ui.xml 2>/dev/null
}
center_of() {
  texts | python3 -c '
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
launch() {
  adb logcat -c
  a am start -S -W -n "$P/com.gorisse.thomas.willitfit.MainActivity" --es ar_playback_file "$DEV_CLIP" >/dev/null
  sleep 4
}
# The first launch shows the onboarding: skip it, then start again on the home screen.
fresh_launch() { launch; [ -n "$(center_of Skip)" ] && { tap_text Skip; sleep 2; launch; }; true; }
# Only this app's lines: another debug app on the bench (ARMV's, seen 02/12) logs ARReplay too.
last_replay() {
  local pid; pid=$(a pidof "$P" | tr -d '\r')
  [ -n "$pid" ] && adb logcat -d --pid="$pid" -s ARReplay:I | grep -o 'frames=.*' | tail -1
}

[ -n "${APK:-}" ] && adb install -r -t "$APK" | tail -1
a pm grant "$P" android.permission.CAMERA
if [ -n "${CLIP:-}" ]; then
  size=$(wc -c < "$CLIP" | tr -d ' ')
  if [ "$(a stat -c %s "$DEV_CLIP" 2>/dev/null | tr -d '\r')" != "$size" ]; then
    a mkdir -p "$(dirname "$DEV_CLIP")"; adb push "$CLIP" "$DEV_CLIP" | tail -1
  fi
fi
a ls "$DEV_CLIP" >/dev/null 2>&1 || { echo "no clip on the device: set CLIP"; exit 2; }

fail=0
echo "== placement"
fresh_launch
a "screenrecord --time-limit $((SETTLE + 10)) --bit-rate 4000000 /sdcard/wif-place.mp4" &
rec=$!
tap_text "See it in my room"
sleep 9; shot 01-placed
sleep $((SETTLE - 9)); shot 02-placed-later
wait $rec; adb pull /sdcard/wif-place.mp4 "$OUT/placement.mp4" >/dev/null && echo "video placement.mp4"
v=$(last_replay); echo "ARReplay $v"
case "$v" in
  *"plane=null"*|"") echo "placement: UNTESTED (no plane, or no replay)"; fail=1 ;;
  *"anchors=0"*|*"models=0"*) echo "placement: FAIL"; fail=1 ;;
  *) echo "placement: PASS" ;;
esac

echo "== AR tape"
fresh_launch
a "screenrecord --time-limit $((AT2 + 12)) --bit-rate 4000000 /sdcard/wif-tape.mp4" &
rec=$!
tap_text "Measure with AR"
sleep "$AT1"; tap_text "Add a point"; shot 03-tape-first
sleep $((AT2 - AT1)); tap_text "Add a point"
sleep 2; shot 04-tape-length
length=$(texts | grep -o 'text="[0-9.,]* \(in\|cm\|m\)"' | head -1)
wait $rec; adb pull /sdcard/wif-tape.mp4 "$OUT/tape.mp4" >/dev/null && echo "video tape.mp4"
echo "ARReplay $(last_replay)"
if [ -n "$length" ]; then echo "tape: PASS ($length)"; else echo "tape: FAIL (no length card)"; fail=1; fi

if [ -n "$DOOR_AT" ]; then
  echo "== door width by touch"
  # en-GB: the width comes back in cm. The shared link opens a 120 cm door, outside the pass
  # range: a pass proves the tape's width replaced it.
  a cmd locale set-app-locales "$P" --locales en-GB >/dev/null 2>&1
  adb logcat -c
  a am start -S -W -a android.intent.action.VIEW \
    -d "'https://thomasgorisse.github.io/willitfit/check/#o=220x95x85&p=sofa3&door=120x204'" \
    -n "$P/com.gorisse.thomas.willitfit.MainActivity" --es ar_playback_file "$DEV_CLIP" >/dev/null
  sleep 6
  a "screenrecord --time-limit $(( ${DOOR_AT%.*} + 14 )) --bit-rate 4000000 /sdcard/wif-door.mp4" &
  rec=$!
  sleep 0.5
  tap_text "Measure the door with AR"
  sleep $(( ${DOOR_AT%.*} - 14 ))
  python3 "$(dirname "$0")/ar-replay-sync.py" "${CLIP:?CLIP is needed to find the moment}" "$DOOR_AT" "$DOOR_T1" "$DOOR_T2"
  sleep 2; shot 05-door-touched
  length=$(texts | grep -o 'text="[0-9.,]* cm"' | head -1 | grep -o '[0-9.,]*' | tr , .)
  tap_text "Use as door width" && sleep 1 && tap_text "Done" && { sleep 3; shot 06-door-verdict; }
  field=$(texts | grep -o 'text="[0-9]\+\(\.[0-9]\)\?"' | head -1 | grep -o '[0-9.]\+')
  wait $rec; adb pull /sdcard/wif-door.mp4 "$OUT/door.mp4" >/dev/null && echo "video door.mp4"
  a cmd locale set-app-locales "$P" --locales "" >/dev/null 2>&1
  if [ -n "$length" ] && [ -n "$field" ] && python3 -c "import sys; sys.exit(not $DOOR_MIN <= float('$field') <= $DOOR_MAX)"; then
    echo "door width: PASS (tape $length cm, door width field $field cm)"
  else
    echo "door width: FAIL (tape ${length:-none}, field ${field:-none})"; fail=1
  fi
fi

a am force-stop "$P"
a rm -f /sdcard/wif-place.mp4 /sdcard/wif-tape.mp4 /sdcard/wif-door.mp4 /sdcard/wif-ui.xml
crash=$(adb logcat -d -b crash | grep -A20 "$P")
[ -n "$crash" ] && { echo "crash:"; echo "$crash"; fail=1; }
exit $fail
