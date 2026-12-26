#!/usr/bin/env python3
"""Capture unscaled App Store PNGs on hosted CI only; never boot the shared Mac."""
import argparse
import json
import os
from pathlib import Path
import struct
import subprocess
import time
from launches import check_picture, launch

SIZES = {"iphone-6.9": (1320, 2868), "ipad-13": (2064, 2752)}
SCREENS = [("1-home", "home"), ("2-door", "door:sofa3"),
           ("3-boot", "boot:wardrobe:OCTAVIA"),
           ("4-hall", "hall:wardrobe"), ("5-lift", "lift:fridge"), ("6-legs-offer", "legs-offer:sofa3"),
           ("7-legs-off", "legs-off:sofa3")]
LOCALES = {"en-US": ("en", "en_US"), "fr-FR": ("fr", "fr_FR")}
APP_ID = "com.gorisse.thomas.willitfit"


def sim(*args, check=True):
    return subprocess.run(["xcrun", "simctl", *map(str, args)], check=check,
                          text=True, stdout=subprocess.PIPE).stdout


def validate(root):
    expected = {root / device / locale / (name + ".png"): size
                for device, size in SIZES.items() for locale in LOCALES
                for name, _ in SCREENS}
    actual = set(root.rglob("*.png"))
    if actual != set(expected):
        raise ValueError(f"Incomplete/unexpected screenshots: missing {set(expected) - actual}, extra {actual - set(expected)}")
    for path, size in expected.items():
        with path.open("rb") as file:
            header = file.read(33)
        if header[:8] != b"\x89PNG\r\n\x1a\n" or header[12:16] != b"IHDR":
            raise ValueError(f"Invalid PNG: {path}")
        dimensions = struct.unpack(">II", header[16:24])
        if dimensions != size:
            raise ValueError(f"{path}: {dimensions}, expected {size}; do not resize screenshots")
        print(f"PASS {path.relative_to(root)}: {dimensions}", flush=True)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("app", type=Path)
    parser.add_argument("output", type=Path)
    parser.add_argument("--validate-only", action="store_true")
    args = parser.parse_args()
    if args.validate_only:
        validate(args.output)
        return
    if os.environ.get("GITHUB_ACTIONS") != "true":
        parser.error("Capture is restricted to GitHub Actions; do not boot a local simulator")
    if not (args.app / "Info.plist").is_file():
        parser.error(f"Missing built app: {args.app}")
    devices = json.loads(sim("list", "devices", "available", "-j"))["devices"]
    available = [d for runtime, values in sorted(devices.items(), reverse=True)
                 if "iOS" in runtime for d in values]
    # These Pro Max generations have the required native 1320x2868 screen.
    # No generic iPhone/iPad fallback: an unsuitable runtime must fail visibly.
    phone = next((d for d in available if d["name"] in
                  ("iPhone 17 Pro Max", "iPhone 16 Pro Max")), None)
    pad = next((d for d in available if d["name"].startswith("iPad Pro 13-inch")
                and ("M4" in d["name"] or "M5" in d["name"])), None)
    if not phone or not pad:
        raise RuntimeError(f"Required Pro Max / 13-inch Pro unavailable: {[d['name'] for d in available]}")
    for family, device in (("iphone-6.9", phone), ("ipad-13", pad)):
        udid = device["udid"]
        print(f"Capturing {family}: {device['name']} ({udid})", flush=True)
        try:
            if device["state"] != "Booted":
                sim("boot", udid)
            sim("bootstatus", udid, "-b")
            sim("ui", udid, "appearance", "light")
            sim("status_bar", udid, "override", "--time", "9:41", "--dataNetwork", "wifi",
                "--batteryState", "charged", "--batteryLevel", "100", "--cellularBars", "4", "--wifiBars", "3")
            sim("install", udid, args.app)
            # A freshly booted simulator posts first-run system banners ("Ready for Apple
            # Intelligence") within its first minute; one landed on the boot shot. Let them
            # come and go before the first capture.
            sim("launch", udid, APP_ID)
            time.sleep(60)
            for locale, (language, region) in LOCALES.items():
                out = args.output / family / locale
                out.mkdir(parents=True, exist_ok=True)
                for name, demo in SCREENS:
                    launch(udid, args.output, f"{family}-{locale}-{name}", "-demo", demo,
                           "-AppleLanguages", f"({language})", "-AppleLocale", region)
                    time.sleep(8)  # Allow RealityKit assets and the launch transition to settle.
                    picture = out / (name + ".png")
                    sim("io", udid, "screenshot", "--type=png", picture)
                    check_picture(picture)
        finally:
            sim("terminate", udid, APP_ID, check=False)
            sim("shutdown", udid, check=False)
    (args.output / "screen.bmp").unlink()
    validate(args.output)


if __name__ == "__main__":
    main()
