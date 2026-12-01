#!/usr/bin/env bash
# CI wrapper around wif-tour.sh: films the tour (screenrecord stops at 180 s, so two parts).
set -u
export SORTIE=qa-out APK=$(ls app/build/outputs/apk/debug/*.apk | head -1)
mkdir -p "$SORTIE"
adb shell settings put system screen_off_timeout 1800000
adb shell svc power stayon true
( adb shell screenrecord --bit-rate 6000000 --time-limit 180 /sdcard/tour-1.mp4;
  adb shell screenrecord --bit-rate 6000000 --time-limit 180 /sdcard/tour-2.mp4 ) &
REC=$!
bash tools/qa/wif-tour.sh 2>&1 | tee "$SORTIE/tour.log"
sleep 2
kill "$REC" 2>/dev/null || true
adb shell pkill -INT screenrecord || true
sleep 3
adb pull /sdcard/tour-1.mp4 "$SORTIE/" >/dev/null 2>&1 || true
adb pull /sdcard/tour-2.mp4 "$SORTIE/" >/dev/null 2>&1 || true
ls -la "$SORTIE"
