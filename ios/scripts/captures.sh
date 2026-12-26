#!/usr/bin/env bash
# Real screens in both themes, at normal and large type: they caught untranslated car names and
# clipped sizes (#258). An overloaded Mac has taken three minutes to draw; still empty after four is a defect.
set -euo pipefail
app=$1 out=$2 device=$3
id=com.gorisse.thomas.willitfit
mkdir -p "$out"
xcrun simctl bootstatus "$device" -b
xcrun simctl install "$device" "$app"

capture() {
  local name=$1 demo=$2 deadline=$((SECONDS + 240))
  shift 2
  xcrun simctl terminate "$device" "$id" 2>/dev/null || true
  xcrun simctl launch "$device" "$id" -demo "$demo" "$@"
  until ((SECONDS > deadline)); do
    sleep 7
    xcrun simctl io "$device" screenshot "$out/$name.png" || continue
    if python3 "$(dirname "$0")/launches.py" --check-picture "$out/$name.png"; then return 0; fi
  done
  return 1
}

for mode in light dark; do
  xcrun simctl ui "$device" appearance "$mode"
  fr=(-AppleLanguages "(fr)" -AppleLocale fr_FR)
  capture "cars-$mode" boot:washer:volkswagen-golf-2012 -demoSearch "golf 2015" "${fr[@]}"
  capture "presets-$mode" boot:washer:ESTATE "${fr[@]}"
  capture "no-car-$mode" boot:sofa3 "${fr[@]}"
  capture "listing-$mode" listing:washer "${fr[@]}"
  capture "moving-$mode" myhome "${fr[@]}"
  capture "legs-$mode" legs-off:sofa3 -AppleLanguages "(de)" -AppleLocale de_DE
  xcrun simctl ui "$device" content_size accessibility-large
  capture "home-$mode" home "${fr[@]}"
  capture "door-$mode" door:sofa3 "${fr[@]}"
  capture "sizes-$mode" home -AppleLanguages "(en)" -AppleLocale en_US
  xcrun simctl ui "$device" content_size large
done
