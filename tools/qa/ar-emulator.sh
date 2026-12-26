#!/usr/bin/env bash
# AR placement on the nightly GitHub emulator.
#
# SceneView prepares an API 30 emulator with the virtual scene camera and ARCore.
# APK_DIR holds the debug APK. AR_OUT collects the captures. The debug build carries the clip
# in its assets (ar/ar.mp4, downloaded before the build): on that image the shell cannot write the
# app's files folder, so ArClipDebugReceiver copies it there.
#
# Check: "See it in my room" places the object by itself on the recorded floor.
# Pass = the last ARReplay line has a plane, anchors>=1 and models>=1. The emulator renders about
# one frame a second (-gpu guest), so the screen gets 45 s; the captures are the visual proof.
# Exit 0 = PASS.
set -u
P=${WIF_PACKAGE:-com.gorisse.thomas.willitfit.debug}
ACT="$P/com.gorisse.thomas.willitfit.MainActivity"
OUT=${AR_OUT:-/tmp/wif-ar}; mkdir -p "$OUT"
SETTLE=${PLACE_WAIT:-45}
DEV_CLIP=/sdcard/Android/data/$P/files/ar.mp4
a() { timeout 30 adb shell "$@"; }
shot() { timeout 20 adb exec-out screencap -p > "$OUT/$1.png" 2>/dev/null; echo "shot $1 ($(wc -c < "$OUT/$1.png" | tr -d ' ') bytes)"; }
texts() { a uiautomator dump /sdcard/wif-ui.xml >/dev/null 2>&1; a cat /sdcard/wif-ui.xml 2>/dev/null; }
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
  for _ in 1 2 3 4 5 6; do
    xy=$(center_of "$1")
    if [ -n "$xy" ]; then
      a input tap "${xy% *}" "${xy#* }" || return 1
      echo "tap \"$1\" ($xy)"
      return 0
    fi
    sleep 2
  done
  echo "not found: \"$1\""; return 1
}
launch() {
  timeout 10 adb logcat -c
  # No -W: on the emulator (about one frame a second) the launch can outlast any wait.
  a am start -S -n "$ACT" --es ar_playback_file "$DEV_CLIP" >/dev/null
  sleep 20
  a pidof "$P" >/dev/null || echo "launch: $P is not running"
}
# Why a step failed: the whole logcat and the crash buffer, into the uploaded captures.
diag() {
  timeout 20 adb logcat -d > "$OUT/logcat.txt" 2>/dev/null
  timeout 20 adb logcat -d -b crash > "$OUT/crash.txt" 2>/dev/null
  [ -s "$OUT/crash.txt" ] && { echo "crash buffer:"; grep -m20 -E "FATAL|Exception|at " "$OUT/crash.txt"; }
  true
}
last_replay() {
  local pid; pid=$(a pidof "$P" | tr -d '\r')
  [ -n "$pid" ] && timeout 20 adb logcat -d --pid="$pid" -s ARReplay:I | grep -o 'frames=.*' | tail -1
}

APK=$(find "${APK_DIR:?APK_DIR}" -name '*.apk' | head -1)
[ -n "$APK" ] || { echo "no APK under $APK_DIR"; exit 2; }
# A fresh debug key on every CI build: uninstall first, and keep install's own exit code (no pipe).
timeout 60 adb uninstall "$P" >/dev/null 2>&1 || true
if ! timeout 300 adb install -t "$APK" > "$OUT/install.txt" 2>&1; then
  tail -1 "$OUT/install.txt"; echo "Install failed"; exit 1
fi
tail -1 "$OUT/install.txt"
a pm grant "$P" android.permission.CAMERA

# The clip: the app copies it from its debug assets.
timeout 10 adb logcat -c
a am broadcast -n "$P/com.gorisse.thomas.willitfit.qa.ArClipDebugReceiver" >/dev/null
clip=""
for _ in $(seq 1 30); do
  clip=$(timeout 10 adb logcat -d -s ARReplay:I | grep -o 'ARClip .*' | tail -1)
  [ -n "$clip" ] && break
  sleep 1
done
echo "${clip:-ARClip: no answer from ArClipDebugReceiver}"
case "$clip" in "ARClip ready"*) ;; *) echo "No clip in the app"; exit 1 ;; esac

echo "== placement"
launch
[ -n "$(center_of Skip)" ] && { tap_text Skip; sleep 2; launch; }
shot 00-home
timeout $((SETTLE + 20)) adb shell screenrecord --time-limit $((SETTLE + 10)) --bit-rate 4000000 /sdcard/wif-place.mp4 >/dev/null 2>&1 &
rec=$!
tap_text "See it in my room" || { shot 00-no-button; texts > "$OUT/00-no-button.xml"; diag; exit 1; }
sleep 20; shot 01-placed-20s
sleep $((SETTLE - 20)); shot "02-placed-${SETTLE}s"
wait $rec 2>/dev/null
timeout 60 adb pull /sdcard/wif-place.mp4 "$OUT/placement.mp4" >/dev/null 2>&1 && echo "video placement.mp4"
v=$(last_replay); echo "ARReplay $v"
a am force-stop "$P"
if ! grep -Eq '^frames=[1-9][0-9]* plane=[0-9]+ anchors=[1-9][0-9]* models=[1-9][0-9]*[[:space:]]*$' <<< "$v"; then
  echo "No confirmed placement"; diag; exit 1
fi
crash=$(timeout 20 adb logcat -d -b crash | grep -A20 "$P")
[ -z "$crash" ] || { echo "crash:"; echo "$crash"; exit 1; }
echo "placement: PASS"
