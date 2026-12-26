#!/usr/bin/env bash
# Real screens in both themes, at normal and large type: they caught untranslated car names and
# clipped sizes (#258). launches.py fails a picture that is empty or does not show the app.
set -euo pipefail
app=$1 out=$2 device=$3
mkdir -p "$out"
xcrun simctl bootstatus "$device" -b
xcrun simctl install "$device" "$app"

capture() {
  local name=$1 demo=$2
  shift 2
  python3 "$(dirname "$0")/launches.py" --capture "$device" "$out/$name.png" -demo "$demo" "$@"
}

for mode in light dark; do
  xcrun simctl ui "$device" appearance "$mode"
  fr=(-AppleLanguages "(fr)" -AppleLocale fr_FR)
  capture "cars-$mode" boot:washer:volkswagen-golf-2012 -demoSearch "golf 2015" "${fr[@]}"
  capture "presets-$mode" boot:washer:ESTATE "${fr[@]}"
  capture "no-car-$mode" boot:sofa3 "${fr[@]}"
  capture "listing-$mode" listing:washer "${fr[@]}"
  capture "moving-$mode" myhome "${fr[@]}"
  capture "hall-side-$mode" hall-side:sofa3 "${fr[@]}"
  capture "legs-$mode" legs-off:sofa3 -AppleLanguages "(de)" -AppleLocale de_DE
  xcrun simctl ui "$device" content_size accessibility-large
  capture "home-$mode" home "${fr[@]}"
  capture "door-$mode" door:sofa3 "${fr[@]}"
  capture "sizes-$mode" home -AppleLanguages "(en)" -AppleLocale en_US
  xcrun simctl ui "$device" content_size large
done
