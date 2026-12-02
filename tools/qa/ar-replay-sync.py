#!/usr/bin/env python3
"""Touch the screen at a given moment of a replayed ARCore clip, whatever the replay's start lag.

The replay starts a variable time after the AR screen opens (seen: 1 to 2 s on the Pixel 4a), so a
fixed sleep lands the touches on another part of the clip. This reads where the replay is: it
screenshots the phone, matches the camera picture against the clip's own frames (thumbnails,
sum of absolute differences), and sleeps until the clip reaches AT seconds before touching.

  ar-replay-sync.py CLIP AT "X1 Y1" ["X2 Y2" ...]

Env: ANDROID_SERIAL (adb's own). Needs ffmpeg. Prints the measured offset and the match error.
The camera picture fills the screen height (portrait clip scaled, sides cropped), which is how
ARSceneView draws a 16:9 camera on a taller phone.
"""
import statistics
import subprocess
import sys
import time

TW, TH = 32, 30          # thumbnail size
FPS = 10                 # clip thumbnails per second
WINDOW = 14.0            # clip seconds searched before AT
MAX_ERROR = 8.0          # a close match (grey levels, 0-255); a wrong one scores 20 and more
AGREE = 0.3              # seconds two close matches may differ by
SAMPLES = 12             # screenshots at most, about 0.7 s each on the Pixel 4a


def adb(*args, **kw):
    return subprocess.run(["adb", *args], check=True, capture_output=True, **kw).stdout


def screen_size():
    out = adb("shell", "wm", "size").decode()
    w, h = out.strip().splitlines()[-1].split(":")[-1].strip().split("x")
    return int(w), int(h)


def region(w, h):
    """The camera band compared: below the top card, above the dock."""
    return int(h * 0.26), int(h * 0.68)


def thumbs_from(cmd):
    raw = subprocess.run(cmd, check=True, capture_output=True).stdout
    n = TW * TH
    return [raw[i:i + n] for i in range(0, len(raw) - n + 1, n)]


def clip_thumbs(clip, start, length, w, h):
    sw = round(h * 9 / 16)  # a portrait 9:16 picture scaled to the screen height
    y0, y1 = region(w, h)
    vf = (f"fps={FPS},scale={sw}:{h},crop={w}:{y1 - y0}:{(sw - w) // 2}:{y0},"
          f"scale={TW}:{TH},format=gray")
    return thumbs_from(["ffmpeg", "-loglevel", "error", "-ss", str(start), "-t", str(length),
                        "-i", clip, "-map", "0:v:0", "-vf", vf, "-f", "rawvideo", "-"])


def screen_thumb(w, h):
    t0 = time.time()
    png = adb("exec-out", "screencap", "-p")
    t1 = time.time()
    y0, y1 = region(w, h)
    th = subprocess.run(
        ["ffmpeg", "-loglevel", "error", "-i", "-", "-vf",
         f"crop={w}:{y1 - y0}:0:{y0},scale={TW}:{TH},format=gray", "-f", "rawvideo", "-"],
        input=png, check=True, capture_output=True).stdout
    # screencap grabs the frame as it starts; the PNG encoding and transfer take the rest.
    return th, t0 + 0.1 * (t1 - t0)


def main():
    clip, at, touches = sys.argv[1], float(sys.argv[2]), sys.argv[3:]
    w, h = screen_size()
    start = max(0.0, at - WINDOW)
    ref = clip_thumbs(clip, start, WINDOW + 2, w, h)
    # Early in a clip the camera may sweep a bare floor under the plane dots, and match nothing
    # well: only close matches count, and two of them must agree.
    good, seen = [], []
    for _ in range(SAMPLES):
        th, when = screen_thumb(w, h)
        scores = [sum(abs(a - b) for a, b in zip(th, r)) / (TW * TH) for r in ref]
        k = min(range(len(ref)), key=scores.__getitem__)
        seen.append(f"{start + k / FPS:.1f}s/{scores[k]:.1f}")
        if scores[k] <= MAX_ERROR:
            good.append(when - (start + k / FPS))   # wall clock at clip 0
            pair = [o for o in good if abs(o - good[-1]) <= AGREE]
            if len(pair) >= 2:
                zero = statistics.median(pair)
                break
    else:
        print(f"sync: no two close matches ({' '.join(seen)})"); sys.exit(1)
    wait = zero + at - time.time()
    print(f"sync: clip at {time.time() - zero:.1f} s, touching at {at} s in {wait:.1f} s "
          f"(samples {' '.join(seen)})")
    if wait < 0:
        print("sync: too late, the clip is past that moment"); sys.exit(1)
    time.sleep(max(0.0, wait - 0.08))  # adb input tap takes about 0.1 s to land
    for xy in touches:
        adb("shell", "input", "tap", *xy.split())


if __name__ == "__main__":
    main()
