#!/usr/bin/env bash
# CI wrapper around wif-tour.sh: films the tour (screenrecord stops at 180 s, so three parts).
set -u
apks=(app/build/outputs/apk/debug/*.apk)
export SORTIE=qa-out APK="${apks[0]}"
mkdir -p "$SORTIE"
adb shell settings put system screen_off_timeout 1800000
adb shell svc power stayon true
# WIF_WAIT=14 plus semantic UI dumps and the added sheets can exceed six minutes.
( for part in 1 2 3; do
    adb shell screenrecord --bit-rate 6000000 --time-limit 180 "/sdcard/tour-$part.mp4"
  done ) &
REC=$!
bash tools/qa/wif-tour.sh 2>&1 | tee "$SORTIE/tour.log"
sleep 2
kill "$REC" 2>/dev/null || true
adb shell pkill -INT screenrecord || true
sleep 3
for part in 1 2 3; do
  adb pull "/sdcard/tour-$part.mp4" "$SORTIE/" >/dev/null 2>&1 || true
done
ls -la "$SORTIE"
