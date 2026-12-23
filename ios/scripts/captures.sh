#!/usr/bin/env bash
# QA captures of the demo app on a simulator, one lot at a time so CI runs the lots side by side.
#   captures.sh <app> <out> english|languages|ipad
set -euo pipefail
APP=$1 OUT=$2 LOT=$3
ID=com.gorisse.thomas.willitfit
mkdir -p "$OUT"

FAMILY=iPhone
[ "$LOT" = ipad ] && FAMILY=iPad
# The newest iOS first; for iPad, the 13-inch Pro when the runner has it (App Store size).
UDID=$(xcrun simctl list devices available -j | python3 -c '
import json, sys
family = sys.argv[1]
runtimes = sorted(json.load(sys.stdin)["devices"].items(), reverse=True)
found = [d for r, l in runtimes if "iOS" in r for d in l if d["name"].startswith(family)]
large = [d for d in found if d["name"].startswith("iPad Pro") and "13" in d["name"]]
print((large or found)[0]["udid"])' "$FAMILY")
echo "$FAMILY $UDID"
xcrun simctl boot "$UDID" || true
xcrun simctl bootstatus "$UDID" -b
xcrun simctl status_bar "$UDID" override --time 9:41 --batteryState discharging --batteryLevel 100 --cellularBars 4 --wifiBars 3
xcrun simctl install "$UDID" "$APP"

SETTLE=7
start() {  # start <launch arguments>...
  xcrun simctl terminate "$UDID" "$ID" 2>/dev/null || true
  PID=$(xcrun simctl launch "$UDID" "$ID" "$@"); echo "$PID"; PID=${PID##*: }
}
shot() {  # shot <file>: an empty screen is explained (stack, log), then given 30 s more
  xcrun simctl io "$UDID" screenshot "$1"
  python3 "$(dirname "$0")/launches.py" --is-empty "$1" || return 0
  echo "::warning::$(basename "$1") was still empty after $SETTLE s"
  sips -s format jpeg "$1" --out "${1%.png}-empty.jpg" > /dev/null
  sudo sample "$PID" 2 -mayDie -file "${1%.png}-empty-stack.txt" > /dev/null 2>&1 || true
  xcrun simctl spawn "$UDID" log show --last 1m --info --style compact --predicate 'process == "WillItFit"' > "${1%.png}-empty-log.txt" || true
  sleep 30; xcrun simctl io "$UDID" screenshot "$1"
}
screens() {  # screens <prefix> "<specs>" [launch arguments]...
  local prefix=$1 specs=$2 spec; shift 2
  for spec in $specs; do
    start -demo "$spec" "$@"; sleep "$SETTLE"
    shot "$OUT/$prefix-${spec//:/-}.png"
  done
}
car_and_card() {  # car_and_card <prefix> [launch arguments]...
  local prefix=$1; shift
  start -demo boot:washer:volkswagen-golf-2012 -demoSearch "golf 2015" "$@"; sleep "$SETTLE"
  shot "$OUT/$prefix-find-car.png"
  start -demo boot:wardrobe:OCTAVIA -demoCard 1 "$@"; sleep 10
  cp "$(xcrun simctl get_app_container "$UDID" "$ID" data)/Documents/card.png" "$OUT/$prefix-share-card.png" || echo "no card"
}

for mode in light dark; do
  xcrun simctl ui "$UDID" appearance "$mode"
  case "$LOT" in
    english)
      screens "$mode" "legs-offer:sofa3 legs-off:sofa3 legs-off:sofa2 home door:sofa3 door:sofa2 door:wardrobe boot:washer:ESTATE boot:wardrobe:OCTAVIA boot:bike:ESTATE boot:stroller:ESTATE hall:wardrobe lift:fridge settings measure:sofa3 place:sofa3 myhome-empty myhome"
      car_and_card "$mode" ;;
    languages)
      FR=(-AppleLanguages "(fr)" -AppleLocale fr_FR)
      # French: include the secondary AR labels and the share signature.
      screens "fr-$mode" "legs-offer:sofa3 legs-off:sofa3 home door:sofa3 door:fridge boot:wardrobe:OCTAVIA hall:wardrobe settings measure:sofa3 place:sofa3 myhome" "${FR[@]}"
      car_and_card "fr-$mode" "${FR[@]}"
      screens "de-$mode" "legs-offer:sofa3 legs-off:sofa3 home door:sofa3 myhome" -AppleLanguages "(de)" -AppleLocale de_DE
      # Inches (US locale): typical sizes and catalogue items open in whole inches, as on Android.
      screens "in-$mode" "legs-off:sofa3 door:sofa3 hall:wardrobe lift:fridge" -AppleLanguages "(en)" -AppleLocale en_US
      # Large accessibility text, French: the longest words at the largest usual size.
      xcrun simctl ui "$UDID" content_size accessibility-large
      screens "large-$mode" "legs-offer:sofa3 legs-off:sofa3 home door:sofa3 myhome" "${FR[@]}"
      xcrun simctl ui "$UDID" content_size large ;;
    ipad)
      SETTLE=8
      screens "$mode" "legs-off:sofa3 home door:sofa3 boot:bike:ESTATE hall:wardrobe lift:fridge settings measure:sofa3 place:sofa3" ;;
    *) echo "unknown lot $LOT" >&2; exit 2 ;;
  esac
done

# Read by eye: JPEG at 80 is a fifth of the simulator's PNG.
for f in "$OUT"/*.png; do
  sips -s format jpeg -s formatOptions 80 "$f" --out "${f%.png}.jpg" > /dev/null && rm "$f"
done
ls -la "$OUT"
