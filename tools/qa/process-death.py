#!/usr/bin/env python3
"""Android kills the app in the background: does the person find everything as they left it?

Opens the debug app on the very file version 3.7.6 left behind (app/src/test/resources/saved),
checks the sofa at the door without its legs, sends the app to the background, kills its process,
comes back, and compares the words on screen and the saved file. Any emulator or phone:
  APK=app/build/outputs/apk/debug/app-debug.apk python3 tools/qa/process-death.py
"""
import json, os, pathlib, re, subprocess, sys, time
import xml.etree.ElementTree as ET
from xml.sax.saxutils import quoteattr, escape

ID = "com.gorisse.thomas.willitfit.debug"
ACTIVITY = f"{ID}/com.gorisse.thomas.willitfit.MainActivity"
ROOT = pathlib.Path(__file__).resolve().parents[2]
STARTED = {"last_open_at"}                       # written at every opening, by design


def adb(*args, data=None, check=True):
    done = subprocess.run(["adb", *args], input=data, capture_output=True, text=True)
    if check and done.returncode: sys.exit(f"adb {' '.join(args)}: {done.stdout}{done.stderr}")
    return done.stdout


def shell(command, **k): return adb("shell", command, **k)


def words():
    """What the app shows, in order; None while the screen is still moving."""
    out = shell("uiautomator dump /sdcard/wif.xml >/dev/null 2>&1 && cat /sdcard/wif.xml", check=False)
    if "<hierarchy" not in out: return None
    nodes = [n for n in ET.fromstring(out[out.index("<hierarchy"):]).iter("node") if n.get("package") == ID]
    return [(n.get("text") or n.get("content-desc"), n.get("bounds")) for n in nodes if n.get("text") or n.get("content-desc")]


def wait_for(pattern, seconds=90):
    end = time.time() + seconds
    seen = []
    while time.time() < end:
        seen = words() or seen
        for text, bounds in seen:
            if re.search(pattern, text): return text, bounds
        time.sleep(1)
    sys.exit(f"« {pattern} » never came. On screen: {[t for t, _ in seen]}")


def tap(pattern):
    _, bounds = wait_for(pattern)
    x1, y1, x2, y2 = map(int, re.findall(r"\d+", bounds))
    shell(f"input tap {(x1 + x2) // 2} {(y1 + y2) // 2}")


def saved():
    out = shell(f"run-as {ID} cat shared_prefs/will_it_fit.xml")
    return {n.get("name"): n.get("value") or n.text for n in ET.fromstring(out[out.index("<map"):])}


def seed(version, name):
    entries = json.loads((ROOT / f"app/src/test/resources/saved/{version}.json").read_text())[name]
    lines = []
    for key, e in entries.items():
        kind, value = e["type"], e["value"]
        if kind == "string": lines.append(f"<string name={quoteattr(key)}>{escape(value)}</string>")
        else: lines.append(f"<{kind} name={quoteattr(key)} value=\"{str(value).lower()}\" />")
    xml = "<?xml version='1.0' encoding='utf-8' standalone='yes' ?>\n<map>\n" + "\n".join(lines) + "\n</map>\n"
    adb("shell", f"run-as {ID} sh -c 'mkdir -p shared_prefs && cat > shared_prefs/{name}.xml'", data=xml)
    return {k: e["value"] for k, e in entries.items()}


def same(a, b): return {k: v for k, v in a.items() if k not in STARTED} == {k: v for k, v in b.items() if k not in STARTED}


if os.environ.get("APK"): adb("install", "-r", os.environ["APK"])
shell(f"pm clear {ID}"); shell("settings put global hide_error_dialogs 1", check=False)
shell(f"cmd locale set-app-locales {ID} --locales en-GB", check=False)
before = seed("3.7.6", "will_it_fit"); seed("3.7.6", "moving_day")
shell(f"am start -W -n {ACTIVITY}")
wait_for("^Sofa, 3 seats")
opened = saved()
lost = [k for k in before if k not in opened and k not in STARTED]
if lost: sys.exit(f"Lost on opening 3.7.6's file: {lost}")

tap("^Door, Hallway")
tap("^Door$")                                    # 3.7.6 was left on the hallway
tap("^Check without its legs$")
wait_for("^Put its legs back$")
time.sleep(3)
screen = [t for t, _ in words() or sys.exit("no screen before")]
file = saved()

shell("input keyevent KEYCODE_HOME"); time.sleep(3)
pid = shell(f"pidof {ID}", check=False).strip()
for _ in range(10):
    shell(f"am kill {ID}"); time.sleep(1)
    if not shell(f"pidof {ID}", check=False).strip(): break
else: sys.exit("Android did not kill the app")
shell(f"am start -W -a android.intent.action.MAIN -c android.intent.category.LAUNCHER -n {ACTIVITY}")
wait_for("^Put its legs back$")
time.sleep(3)
again = [t for t, _ in words() or sys.exit("no screen after")]
if again != screen: sys.exit(f"The screen changed.\nbefore: {screen}\nafter:  {again}")
if not same(file, saved()): sys.exit(f"The file changed.\nbefore: {file}\nafter:  {saved()}")
print(f"process {pid} killed: same {len(screen)} words on screen, same {len(file)} saved values")
