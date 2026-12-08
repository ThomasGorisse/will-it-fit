#!/bin/bash
# Archive, sign and upload Will It Fit iOS to TestFlight from this Mac.
# Needs: Xcode signed in to team 5G3DZ3TH45 (automatic signing), the app record in App Store
# Connect, and an ASC API key used by path only (never printed):
#   ASC_KEY_ID=<key-id> ASC_ISSUER_ID=<issuer> bash ios/scripts/testflight.sh
# The key file is ~/.appstoreconnect/private_keys/AuthKey_$ASC_KEY_ID.p8.
set -euo pipefail
cd "$(dirname "$0")/.."
python3 ../store/appstore/check.py
avail=$(df -g / | awk 'NR==2 {print $4}')
if [ "$avail" -lt 8 ]; then echo "Only ${avail} GiB free; Xcode needs 8. Stop." >&2; exit 1; fi
: "${ASC_KEY_ID:?set ASC_KEY_ID}" "${ASC_ISSUER_ID:?set ASC_ISSUER_ID}"
KEY="$HOME/.appstoreconnect/private_keys/AuthKey_${ASC_KEY_ID}.p8"
[ -f "$KEY" ] || { echo "No key file for $ASC_KEY_ID" >&2; exit 1; }
BUILD=${BUILD:-$(date +%Y%m%d%H%M)}
OUT=.derivedData
AUTH=(-allowProvisioningUpdates -authenticationKeyPath "$KEY" -authenticationKeyID "$ASC_KEY_ID" -authenticationKeyIssuerID "$ASC_ISSUER_ID")
/opt/homebrew/bin/xcodegen generate -q
/usr/bin/lockf -k /tmp/mac-build.lock xcodebuild archive -scheme WillItFit -configuration Release \
  -destination 'generic/platform=iOS' -archivePath "$OUT/WillItFit.xcarchive" -derivedDataPath "$OUT/dd" \
  CURRENT_PROJECT_VERSION="$BUILD" "${AUTH[@]}"
# Export with the system PATH: Homebrew's rsync 3.x breaks Xcode's `rsync -E` copy ("Copy failed", 07/12).
/usr/bin/lockf -k /tmp/mac-build.lock env PATH=/usr/bin:/bin:/usr/sbin:/sbin xcodebuild -exportArchive -archivePath "$OUT/WillItFit.xcarchive" \
  -exportOptionsPlist scripts/ExportOptions.plist -exportPath "$OUT/export" "${AUTH[@]}"
echo "Uploaded build $BUILD. Remove $OUT when done: rm -rf ios/$OUT"
