#!/usr/bin/env python3
"""Check the actual unsigned archive, including generated/localized bundle resources."""
from pathlib import Path
import plistlib
import sys

app = Path(sys.argv[1])
with (app / "Info.plist").open("rb") as file:
    info = plistlib.load(file)
assert info["CFBundleIdentifier"] == "com.gorisse.thomas.willitfit"
assert info["CFBundleShortVersionString"] == "3.4.0"
assert info["ITSAppUsesNonExemptEncryption"] is False
assert info["NSCameraUsageDescription"].strip()
assert "arkit" not in info.get("UIRequiredDeviceCapabilities", [])
assert not info.get("UIRequiresFullScreen", False)
assert set(info["UIDeviceFamily"]) == {1, 2}
assert set(info["UISupportedInterfaceOrientations~ipad"]) == {
    "UIInterfaceOrientationPortrait", "UIInterfaceOrientationPortraitUpsideDown",
    "UIInterfaceOrientationLandscapeLeft", "UIInterfaceOrientationLandscapeRight"}
for language in ("en", "fr"):
    with (app / f"{language}.lproj/InfoPlist.strings").open("rb") as file:
        assert plistlib.load(file)["NSCameraUsageDescription"].strip()
with (app / "PrivacyInfo.xcprivacy").open("rb") as file:
    privacy = plistlib.load(file)
assert privacy["NSPrivacyTracking"] is False
assert privacy["NSPrivacyCollectedDataTypes"] == []
assert privacy["NSPrivacyTrackingDomains"] == []
assert privacy["NSPrivacyAccessedAPITypes"] == [{
    "NSPrivacyAccessedAPIType": "NSPrivacyAccessedAPICategoryUserDefaults",
    "NSPrivacyAccessedAPITypeReasons": ["CA92.1"]}]
print(f"PASS: Release {info['CFBundleShortVersionString']} ({info['CFBundleVersion']}), iPhone/iPad, camera en/fr, no ARKit installation requirement, Data Not Collected")
