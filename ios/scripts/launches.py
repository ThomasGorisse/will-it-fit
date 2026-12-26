#!/usr/bin/env python3
"""Check that the iPhone app draws its first screen, even during a share."""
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


def blank(bmp):
    """Sample the middle of the screen, ignoring the status bar and home indicator."""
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


def check_picture(path):
    with tempfile.TemporaryDirectory() as folder:
        bmp = Path(folder) / "picture.bmp"
        subprocess.run(["sips", "-s", "format", "bmp", path, "--out", bmp], check=True, stdout=subprocess.DEVNULL)
        if blank(bmp):
            sys.exit(f"Empty screen: {path}")


def simctl(*args, check=True):
    return subprocess.run(["xcrun", "simctl", *args], check=check, stdout=subprocess.PIPE, text=True).stdout.strip()


def launch(device, out, name, *arguments):
    """Start the app and return once it has drawn a screen."""
    simctl("terminate", device, APP, check=False)
    pid = int(simctl("launch", device, APP, *arguments).rsplit(":", 1)[1])
    start = time.monotonic()
    picture = out / "screen.bmp"
    time.sleep(1)  # Let the transition from the home screen finish before sampling.
    while True:
        simctl("io", device, "screenshot", "--type=bmp", str(picture))
        elapsed = time.monotonic() - start
        try:
            os.kill(pid, 0)
        except ProcessLookupError:
            break
        if not blank(picture):
            print(f"{name} drew a screen after {elapsed:.1f}s", flush=True)
            return
        if elapsed >= LIMIT:
            subprocess.run(["sudo", "sample", str(pid), "2", "-mayDie", "-file", out / f"{name}-stack.txt"])
            break
        time.sleep(.5)
    log = simctl("spawn", device, "log", "show", "--last", "5m", "--style", "compact",
                 "--predicate", 'process == "WillItFit"', check=False)
    (out / f"{name}-log.txt").write_text(log)
    sys.exit(f"{name}: the app exited or stayed blank for {LIMIT} seconds")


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
        launch(device, args.out, f"home-{n}")
    for n in range(args.fresh):
        simctl("uninstall", device, APP)
        simctl("install", device, args.app)
        launch(device, args.out, f"fresh-{n}")
    if args.lock:
        groups = simctl("get_app_container", device, APP, "groups")
        folder = dict(line.split(None, 1) for line in groups.splitlines() if len(line.split()) >= 2)[GROUP]
        # Hold the same lock as the share extension for the whole launch (#254).
        with open(Path(folder.strip()) / "MovingDay.plist.lock", "a") as held:
            fcntl.flock(held, fcntl.LOCK_EX)
            for n in range(args.lock):
                launch(device, args.out, f"lock-{n}")


if __name__ == "__main__":
    if sys.argv[1:2] == ["--check-picture"]:
        check_picture(sys.argv[2])
    else:
        main()
