#!/usr/bin/env python3
"""Check that the iPhone app draws its first screen, even during a share, and photograph its screens."""
import argparse
from collections import Counter
import fcntl
import json
import os
from pathlib import Path
import struct
import subprocess
import sys
import tempfile
import time

# GitHub's Macs draw in two seconds or, overloaded, in up to 185. An app that waits for ever never draws.
LIMIT = 240
APP = "com.gorisse.thomas.willitfit"
GROUP = "group.com.gorisse.thomas.willitfit"


def simctl(*args, check=True):
    return subprocess.run(["xcrun", "simctl", *args], check=check, stdout=subprocess.PIPE, text=True).stdout.strip()


def blank(picture):
    """Sample the middle of the screen, ignoring the status bar and home indicator."""
    with tempfile.TemporaryDirectory() as folder:
        bmp = Path(folder) / "picture.bmp"
        subprocess.run(["sips", "-s", "format", "bmp", picture, "--out", bmp], check=True, stdout=subprocess.DEVNULL)
        data = bmp.read_bytes()
    start, = struct.unpack_from("<I", data, 10)
    width, height, _, bits = struct.unpack_from("<iiHH", data, 18)
    rows, step = abs(height), bits // 8
    stride = (width * step + 3) // 4 * 4
    seen = Counter()
    for y in range(int(rows * .12), int(rows * .94), 9):
        row = y if height < 0 else rows - 1 - y
        for x in range(0, width, 9):
            at = start + row * stride + x * step
            seen[bytes(v >> 3 for v in data[at:at + 3])] += 1
    return seen.most_common(1)[0][1] / sum(seen.values()) > .997


def in_front(device, pid):
    """The app logs whether it is in front (WillItFitApp.swift). A picture cannot tell: the home screen is not empty."""
    log = simctl("spawn", device, "log", "show", "--last", "10m", "--style", "ndjson", "--predicate",
                 f'processID == {pid} AND category == "launch" AND eventMessage BEGINSWITH "scene: "')
    said = [json.loads(line).get("eventMessage") for line in log.splitlines() if line.startswith("{")]
    return next((line for line in reversed(said) if line), "") == "scene: in front"


def photograph(device, pid, picture):
    """Take a picture. Returns what is wrong with it, or None when it shows the app."""
    front = in_front(device, pid)
    simctl("io", device, "screenshot", "--type=png", str(picture))
    try:
        os.kill(pid, 0)
    except ProcessLookupError:
        return "the app has exited"
    if not front:
        return "the app is not on screen"
    return "the screen is empty" if blank(picture) else None


def launch(device, picture, *arguments):
    """Start the app and return its process once it has drawn a screen."""
    name = picture.stem
    simctl("terminate", device, APP, check=False)
    pid = int(simctl("launch", device, APP, *arguments).rsplit(":", 1)[1])
    start = time.monotonic()
    while wrong := photograph(device, pid, picture):
        if wrong == "the app has exited" or time.monotonic() - start >= LIMIT:
            break
        time.sleep(.5)
    elapsed = time.monotonic() - start
    if not wrong:
        print(f"{name} drew a screen after {elapsed:.1f}s", flush=True)
        return pid
    subprocess.run(["sudo", "sample", str(pid), "2", "-mayDie", "-file", picture.with_name(f"{name}-stack.txt")])
    log = simctl("spawn", device, "log", "show", "--last", "5m", "--style", "compact",
                 "--predicate", 'process == "WillItFit"', check=False)
    picture.with_name(f"{name}-log.txt").write_text(log)
    sys.exit(f"::error::{name}: {wrong} after {elapsed:.0f}s. See {picture.name}")


def capture(device, picture, *arguments):
    """The picture of one settled screen of the app."""
    pid = launch(device, picture, *arguments)
    time.sleep(8)  # RealityKit assets and the launch transition.
    if wrong := photograph(device, pid, picture):
        sys.exit(f"::error::{picture.stem}: {wrong}. See {picture.name}")


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("app")
    parser.add_argument("out", type=Path)
    parser.add_argument("--home", type=int, default=0)
    parser.add_argument("--fresh", type=int, default=0)
    parser.add_argument("--lock", type=int, default=0)
    args = parser.parse_args()
    if min(args.home, args.fresh, args.lock) < 0 or not any((args.home, args.fresh, args.lock)):
        parser.error("Request at least one launch")
    args.out.mkdir(parents=True, exist_ok=True)
    devices = json.loads(simctl("list", "devices", "available", "-j"))["devices"]
    device = next(d["udid"] for r in sorted(devices, reverse=True) if "iOS" in r
                  for d in devices[r] if d["name"].startswith("iPhone"))
    simctl("bootstatus", device, "-b")
    simctl("install", device, args.app)
    for n in range(args.home):
        launch(device, args.out / f"home-{n}.png")
    for n in range(args.fresh):
        simctl("uninstall", device, APP)
        simctl("install", device, args.app)
        launch(device, args.out / f"fresh-{n}.png")
    if args.lock:
        groups = simctl("get_app_container", device, APP, "groups")
        folder = dict(line.split(None, 1) for line in groups.splitlines() if len(line.split()) >= 2)[GROUP]
        # Hold the same lock as the share extension for the whole launch (#254).
        with open(Path(folder.strip()) / "MovingDay.plist.lock", "a") as held:
            fcntl.flock(held, fcntl.LOCK_EX)
            for n in range(args.lock):
                launch(device, args.out / f"lock-{n}.png")


if __name__ == "__main__":
    if sys.argv[1:2] == ["--capture"]:
        capture(sys.argv[2], Path(sys.argv[3]), *sys.argv[4:])
    else:
        main()
