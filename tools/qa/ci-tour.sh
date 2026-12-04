#!/usr/bin/env bash
# CI wrapper around wif-tour.sh: films the tour (screenrecord stops at 180 s per part).
set -u
apks=(app/build/outputs/apk/debug/*.apk)
export SORTIE=qa-out APK="${apks[0]}"
mkdir -p "$SORTIE"
adb shell settings put system screen_off_timeout 1800000
adb shell svc power stayon true
# The required light/dark + English/French link tour outlasts the old nine-minute window.
# Record until the tour finishes (up to 36 minutes, inside the job's 45-minute limit).
( for part in {1..12}; do
    adb shell screenrecord --bit-rate 6000000 --time-limit 180 "/sdcard/tour-$part.mp4"
  done ) &
REC=$!
bash tools/qa/wif-tour.sh 2>&1 | tee "$SORTIE/tour.log"
sleep 2
kill "$REC" 2>/dev/null || true
adb shell pkill -INT screenrecord || true
sleep 3
for part in {1..12}; do
  adb pull "/sdcard/tour-$part.mp4" "$SORTIE/" >/dev/null 2>&1 || true
done
ls -la "$SORTIE"
