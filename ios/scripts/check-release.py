#!/usr/bin/env python3
"""Check the actual unsigned archive, including generated/localized bundle resources."""
from pathlib import Path
import plistlib
import re
import sys

app = Path(sys.argv[1])
with (app / "Info.plist").open("rb") as file:
    info = plistlib.load(file)
extension = app / "PlugIns/ShareExtension.appex"
if not extension.is_dir():
    sys.exit(f"Missing embedded share extension: {extension}")
with (extension / "Info.plist").open("rb") as file:
    extension_info = plistlib.load(file)
expected_id = "com.gorisse.thomas.willitfit.ShareExtension"
if extension_info.get("CFBundleIdentifier") != expected_id:
    sys.exit(f"ShareExtension CFBundleIdentifier: expected {expected_id}, got {extension_info.get('CFBundleIdentifier')!r}")
for key in ("CFBundleShortVersionString", "CFBundleVersion"):
    expected = info.get(key)
    if not expected or extension_info.get(key) != expected:
        sys.exit(f"ShareExtension {key} must match the app: app={expected!r}, extension={extension_info.get(key)!r}")
attributes = extension_info["NSExtension"]["NSExtensionAttributes"]
assert attributes["NSExtensionJavaScriptPreprocessingFile"] == "ExtensionPreprocessing"
assert attributes["NSExtensionActivationRule"]["NSExtensionActivationSupportsWebPageWithMaxCount"] == 1
assert (extension / "ExtensionPreprocessing.js").is_file(), "Missing Safari preprocessing resource"
assert info["CFBundleIdentifier"] == "com.gorisse.thomas.willitfit"
# The archive must carry the marketing version of ios/project.yml (it went stale at 3.4.0 once).
project = (Path(__file__).resolve().parent.parent / "project.yml").read_text()
marketing = re.search(r"MARKETING_VERSION:\s*'([^']+)'", project).group(1)
assert info["CFBundleShortVersionString"] == marketing, (info["CFBundleShortVersionString"], marketing)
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
print(f"PASS: Release {info['CFBundleShortVersionString']} ({info['CFBundleVersion']}), embedded ShareExtension with matching versions, iPhone/iPad, camera en/fr, no ARKit installation requirement, Data Not Collected")
