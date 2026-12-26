"""One-off: what the old and the new check say of the same pictures."""
import json, sys, time
from pathlib import Path
import launches
from launches import simctl, APP

app, out = sys.argv[1], Path(sys.argv[2])
out.mkdir(parents=True, exist_ok=True)
launches.LIMIT = 90
devices = json.loads(simctl("list", "devices", "available", "-j"))["devices"]
device = next(d["udid"] for r in sorted(devices, reverse=True) if "iOS" in r
              for d in devices[r] if d["name"].startswith("iPhone"))
simctl("bootstatus", device, "-b")
simctl("install", device, app)


def both(name, pid):
    picture = out / f"{name}.png"
    start = time.monotonic()
    new = launches.photograph(device, pid, picture)
    print(f"{name}: old check {'red' if launches.blank(picture) else 'GREEN'}, new check {new or 'GREEN'} ({time.monotonic() - start:.1f}s)", flush=True)


pid = launches.launch(device, out / "app.png", "-demo", "home")
both("app", pid)
simctl("launch", device, "com.apple.Preferences")
time.sleep(8)
both("settings-in-front", pid)
simctl("terminate", device, "com.apple.Preferences")
time.sleep(4)
both("settings-closed", pid)
simctl("terminate", device, APP)
time.sleep(4)
both("app-closed", pid)
pid = int(simctl("launch", "--wait-for-debugger", device, APP).rsplit(":", 1)[1])
time.sleep(8)
both("app-not-started", pid)
simctl("terminate", device, APP)
# The real path, with Settings opened over the app: this must end the run in red.
real = launches.simctl
def covered(*args, **kwargs):
    said = real(*args, **kwargs)
    if args[0] == "launch": real("launch", device, "com.apple.Preferences")
    return said
launches.simctl = covered
launches.capture(device, out / "home-light.png", "-demo", "home")
