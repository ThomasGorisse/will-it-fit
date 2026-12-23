#!/usr/bin/env python3
"""Start the app many times on a simulator and say how often its launch screen stays.

  launches.py --is-empty <picture>
  launches.py <WillItFit.app> <out> [--demo N] [--home N] [--fresh N] [--lock N]

--demo   N starts on the capture screens (debug build), looked at once after 7 s, as captures.sh does
--home   N plain starts, looked at from the first second until something is drawn
--fresh  N plain starts, each right after an install: what a new user sees
--lock   N plain starts while another process holds the lock shared with the share extension
         (needs a signed build: only that one has the App Group folder)

An empty screen is kept with its picture, the main thread's stack (`sample`) and the log, then
watched for 40 s to see whether it ends. Results: launches.csv, and a summary on stdout.
"""
import argparse, collections, csv, fcntl, json, os, pathlib, struct, subprocess, sys, tempfile, time

ID = "com.gorisse.thomas.willitfit"
GROUP = "group.com.gorisse.thomas.willitfit"
LOOK = 7.0      # captures.sh looks after 7 s
WATCH = 40.0
SCREENS = ["door:sofa3", "door:wardrobe", "hall:wardrobe", "boot:wardrobe:OCTAVIA", "legs-offer:sofa3",
           "door:fridge", "lift:fridge", "settings", "measure:sofa3", "myhome"]

def plain(path):
    """The share of a BMP (status bar left out) in one single colour."""
    data = path.read_bytes()
    start, = struct.unpack_from("<I", data, 10)
    width, height, _, bits = struct.unpack_from("<iiHH", data, 18)
    rows, step = abs(height), bits // 8
    line = (width * step + 3) // 4 * 4
    seen = collections.Counter()
    for y in range(int(rows * .12), int(rows * .94), 9):
        row = y if height < 0 else rows - 1 - y
        for x in range(0, width, 9):
            at = start + row * line + x * step
            seen[bytes(v >> 3 for v in data[at:at + 3])] += 1
    return seen.most_common(1)[0][1] / sum(seen.values())

def empty(share): return share > .997

if sys.argv[1] == "--is-empty":  # captures.sh asks about one picture
    with tempfile.TemporaryDirectory() as folder:
        bmp = pathlib.Path(folder) / "picture.bmp"
        subprocess.run(["sips", "-s", "format", "bmp", sys.argv[2], "--out", str(bmp)], check=True, capture_output=True)
        sys.exit(0 if empty(plain(bmp)) else 1)

parser = argparse.ArgumentParser()
parser.add_argument("app"); parser.add_argument("out", type=pathlib.Path)
for kind in ("demo", "home", "fresh", "lock"): parser.add_argument(f"--{kind}", type=int, default=0)
args = parser.parse_args()
args.out.mkdir(parents=True, exist_ok=True)

def simctl(*a, check=True):
    return subprocess.run(["xcrun", "simctl", *a], check=check, capture_output=True, text=True).stdout.strip()

runtimes = sorted(json.loads(simctl("list", "devices", "available", "-j"))["devices"].items(), reverse=True)
device = next(d for r, l in runtimes if "iOS" in r for d in l if d["name"].startswith("iPhone"))
UDID = device["udid"]
print(device["name"], UDID, flush=True)
simctl("boot", UDID, check=False); simctl("bootstatus", UDID, "-b")
simctl("ui", UDID, "appearance", "light")
simctl("install", UDID, args.app)

def picture():
    """The screen, and the share of it in one single colour."""
    path = args.out / "now.bmp"
    simctl("io", UDID, "screenshot", "--type=bmp", str(path))
    return path, plain(path)

def running(pid):  # a simulator's app is a process of this Mac
    try: os.kill(pid, 0); return True
    except ProcessLookupError: return False

def evidence(name, pid, path):
    subprocess.run(["sips", "-s", "format", "jpeg", str(path), "--out", str(args.out / f"{name}.jpg")], capture_output=True)
    subprocess.run(["sudo", "sample", str(pid), "2", "-mayDie", "-file", str(args.out / f"{name}-stack.txt")], capture_output=True)
    log = simctl("spawn", UDID, "log", "show", "--last", "40s", "--info", "--style", "compact", "--predicate",
                 f'process == "WillItFit" OR eventMessage CONTAINS "{ID}"', check=False)
    (args.out / f"{name}-log.txt").write_text(log)

table = csv.writer(open(args.out / "launches.csv", "w", newline=""))
table.writerow("kind n screen launch_s looked_s drawn_s ended_s".split())
summary = []

def launch(kind, n, screen):
    simctl("terminate", UDID, ID, check=False)
    began = time.monotonic()
    answer = simctl("launch", UDID, ID, *(["-demo", screen] if screen else []))
    pid = int(answer.rsplit(":", 1)[1])
    launched = time.monotonic()
    if kind == "demo": time.sleep(LOOK)
    drawn = ended = None
    while True:
        path, share = picture()
        at = time.monotonic() - launched
        if not running(pid): break  # crashed: what is on screen is the home screen, not the app
        if not empty(share): drawn = at; break
        if at >= LOOK: break
        time.sleep(.2)
    looked = at
    if drawn is None:
        name = f"{kind}-{n:03d}-empty"
        print(f"EMPTY {name} {screen} after {looked:.1f} s", flush=True)
        evidence(name, pid, path)
        while running(pid) and time.monotonic() - launched < WATCH:
            _, share = picture()
            if not empty(share): ended = time.monotonic() - launched; break
            time.sleep(.5)
        print("  ended after %.1f s" % ended if ended else f"  still empty after {WATCH:.0f} s" if running(pid)
              else "  the app is no longer running", flush=True)
    table.writerow([kind, n, screen, *("" if v is None else f"{v:.2f}" for v in (launched - began, looked, drawn, ended))])
    return drawn, looked, ended

def series(kind, count, screens=("",), before=None):
    if not count: return
    results = []
    for n in range(count):
        if before: before()
        results.append(launch(kind, n, screens[n % len(screens)]))
        if n % 25 == 24: print(f"{kind} {n + 1}/{count}", flush=True)
    blank = [r for r in results if r[0] is None]
    times = sorted(r[0] for r in results if r[0] is not None)
    line = f"{kind}: {len(blank)} empty screen(s) in {count} starts"
    if blank: line += f", {sum(r[2] is None for r in blank)} still empty after {WATCH:.0f} s"
    if times: line += f"; drawn when looked at {times[len(times) // 2]:.1f} s (median), {times[-1]:.1f} s (longest)"
    summary.append(line)

def reinstall():
    simctl("uninstall", UDID, ID); simctl("install", UDID, args.app)

series("demo", args.demo, SCREENS)
series("home", args.home)
series("fresh", args.fresh, before=reinstall)
groups = dict(l.split(None, 1) for l in simctl("get_app_container", UDID, ID, "groups", check=False).splitlines() if "\t" in l or " " in l)
folder = groups.get(GROUP)
summary.append(f"App Group folder: {'yes' if folder else 'none, so no lock is taken at launch'}")
if args.lock:
    if not folder: sys.exit("--lock needs a signed build")
    with open(pathlib.Path(folder.strip()) / "MovingDay.plist.lock", "a") as held:
        fcntl.flock(held, fcntl.LOCK_EX)
        series("lock", args.lock)
(args.out / "now.bmp").unlink(missing_ok=True)
print("\n" + "\n".join(summary))
