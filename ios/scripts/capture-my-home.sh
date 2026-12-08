#!/bin/bash
# Run after xcodebuild test succeeds. Uses only the explicitly supplied simulator.
set -euo pipefail
if [ "$#" -ne 2 ]; then
  echo "Usage: bash ios/scripts/capture-my-home.sh SIMULATOR_UDID /path/to/WillItFit.app" >&2
  exit 2
fi
simulator="$1"
app_bundle="$2"
capture_dir="$(cd "$(dirname "$0")/.." && pwd)/build/my-home-captures"
mkdir -p "$capture_dir"
package="com.gorisse.thomas.willitfit"
xcrun simctl install "$simulator" "$app_bundle"
for style in light dark; do
  xcrun simctl ui "$simulator" appearance "$style"
  for scene in empty populated share; do
    xcrun simctl terminate "$simulator" "$package" >/dev/null 2>&1 || true
    demo="myhome"
    if [ "$scene" = empty ]; then demo="myhome-empty"; fi
    if [ "$scene" = share ]; then
      xcrun simctl launch "$simulator" "$package" -AppleLanguages '(en)' -AppleLocale en_GB -demo "$demo" -demoShare 1
    else
      xcrun simctl launch "$simulator" "$package" -AppleLanguages '(en)' -AppleLocale en_GB -demo "$demo"
    fi
    sleep 3
    xcrun simctl io "$simulator" screenshot "$capture_dir/$scene-$style.png"
  done
done
xcrun simctl terminate "$simulator" "$package"
echo "Installed, launched and terminated $package on simulator $simulator."
echo "Appearance left dark. Captures: $capture_dir"
