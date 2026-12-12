#!/usr/bin/env python3
"""Validate all App Store text and source bundle compliance; standard library only."""
import json
from pathlib import Path
import plistlib
import re
import struct
import sys
import unicodedata
from urllib.parse import urlparse

ROOT = Path(__file__).resolve().parent
APP = ROOT.parents[1] / "ios/WillItFitApp"
LIMITS = {"name": 30, "subtitle": 30, "promotional_text": 170,
          "description": 4000, "keywords": 100, "review_notes": 4000,
          "what_to_test": 4000, "copyright": 100,
          "support_url": 1000, "privacy_url": 1000}
MULTILINE = {"description", "review_notes", "what_to_test"}
# Review notes and TestFlight What to Test are typed once in these locales only.
REVIEW_LOCALES = ("en-US", "en-GB", "fr-FR")
REVIEW_FIELDS = {"review_notes", "what_to_test"}


def locales():
    """Every listing directory present, plus the review locales, which must exist."""
    found = {p.name for p in ROOT.iterdir() if p.is_dir() and not p.name.startswith((".", "_"))}
    return sorted(found | set(REVIEW_LOCALES))


def check():
    errors = []
    for locale in locales():
        fields = {}
        for field, limit in LIMITS.items():
            if field in REVIEW_FIELDS and locale not in REVIEW_LOCALES:
                continue
            path = ROOT / locale / (field + ".txt")
            try:
                raw = path.read_text(encoding="utf-8")
            except (OSError, UnicodeError) as exc:
                errors.append(f"{path}: {exc}")
                continue
            # Permit a file's final LF, which is not part of the value pasted into ASC.
            value = raw.removesuffix("\n")
            fields[field] = value
            print(f"{locale}/{field}: {len(value)}/{limit}")
            if not value.strip() or len(value) > limit:
                errors.append(f"{path}: empty or exceeds {limit} characters")
            # App Store Connect counts keywords in UTF-8 bytes, not characters.
            if field == "keywords" and len(value.encode("utf-8")) > limit:
                errors.append(f"{path}: exceeds {limit} UTF-8 bytes ({len(value.encode('utf-8'))})")
            if value != value.strip():
                errors.append(f"{path}: leading/trailing whitespace")
            if value != unicodedata.normalize("NFC", value):
                errors.append(f"{path}: expected NFC Unicode")
            if "\ufeff" in value or any(unicodedata.category(c) == "Cc" and c != "\n" for c in value):
                errors.append(f"{path}: unexpected control character/BOM")
            if field not in MULTILINE and "\n" in value:
                errors.append(f"{path}: expected a single line")
            if field.endswith("_url"):
                url = urlparse(value)
                if url.scheme != "https" or not url.netloc or any(c.isspace() for c in value):
                    errors.append(f"{path}: expected an HTTPS URL")
        # App Store Connect rejects any "<" or ">" in release notes as markup (HTTP 409 on submit).
        notes = ROOT / locale / "whats_new.txt"
        if notes.exists():
            value = notes.read_text(encoding="utf-8").removesuffix("\n")
            print(f"{locale}/whats_new: {len(value)}/4000")
            if not value.strip() or len(value) > 4000:
                errors.append(f"{notes}: empty or exceeds 4000 characters")
            if "<" in value or ">" in value:
                errors.append(f"{notes}: App Store Connect refuses < and > as markup")
        name_words = set(re.findall(r"\w+", fields.get("name", "").casefold()))
        keywords = fields.get("keywords", "").split(",")
        if any(not k or any(c.isspace() for c in k) for k in keywords):
            errors.append(f"{locale}/keywords: comma-separated, no spaces or empty words")
        if len(set(k.casefold() for k in keywords)) != len(keywords):
            errors.append(f"{locale}/keywords: duplicate words")
        repeated = name_words.intersection(k.casefold() for k in keywords)
        if repeated:
            errors.append(f"{locale}/keywords: already in name: {sorted(repeated)}")
        if fields.get("copyright") != "2026 Thomas Gorisse":
            errors.append(f"{locale}/copyright: expected 2026 Thomas Gorisse")

    try:
        with (APP / "Info.plist").open("rb") as file:
            info = plistlib.load(file)
        assert info["ITSAppUsesNonExemptEncryption"] is False
        assert "arkit" not in info.get("UIRequiredDeviceCapabilities", [])
        assert not info.get("UIRequiresFullScreen", False)
        assert len(set(info["UISupportedInterfaceOrientations~ipad"])) == 4
        camera = json.loads((APP / "InfoPlist.xcstrings").read_text())["strings"]["NSCameraUsageDescription"]["localizations"]
        assert all(camera[lang]["stringUnit"]["value"].strip() for lang in ("en", "fr"))
        with (APP / "PrivacyInfo.xcprivacy").open("rb") as file:
            privacy = plistlib.load(file)
        assert privacy["NSPrivacyTracking"] is False
        assert privacy["NSPrivacyTrackingDomains"] == privacy["NSPrivacyCollectedDataTypes"] == []
        assert privacy["NSPrivacyAccessedAPITypes"] == [{
            "NSPrivacyAccessedAPIType": "NSPrivacyAccessedAPICategoryUserDefaults",
            "NSPrivacyAccessedAPITypeReasons": ["CA92.1"]}]
        icon = (APP / "Assets.xcassets/AppIcon.appiconset/AppIcon.png").read_bytes()
        assert icon[:8] == b"\x89PNG\r\n\x1a\n" and icon[12:16] == b"IHDR"
        assert struct.unpack(">IIBB", icon[16:26]) == (1024, 1024, 8, 2)
        offset = 8
        while offset < len(icon):
            length = struct.unpack(">I", icon[offset:offset + 4])[0]
            assert icon[offset + 4:offset + 8] != b"tRNS", "Icon must not have transparency"
            offset += length + 12
        print("PASS bundle sources: encryption, camera en/fr, iPad, optional AR, privacy, opaque 1024 icon")
    except (OSError, ValueError, KeyError, AssertionError, struct.error) as exc:
        errors.append(f"Bundle compliance: {type(exc).__name__} {exc}")
    for error in errors:
        print(f"FAIL {error}")
    return 1 if errors else 0


if __name__ == "__main__":
    sys.exit(check())
