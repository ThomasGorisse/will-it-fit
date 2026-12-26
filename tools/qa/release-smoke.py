#!/usr/bin/env python3
"""The minified release, from its first opening to the answer for a chosen car.

Screens are found by test tag, never by their words. One that does not come fails the run.
  python3 tools/qa/release-smoke.py release.apk captures
"""
import pathlib, re, subprocess, sys, time
import xml.etree.ElementTree as ET

ID = "com.gorisse.thomas.willitfit"
APK, OUT = sys.argv[1], pathlib.Path(sys.argv[2])
OUT.mkdir(parents=True, exist_ok=True)


def adb(*args, check=True):
    done = subprocess.run(["adb", *args], capture_output=True, timeout=180)
    if check and done.returncode: sys.exit(f"adb {' '.join(args)}: {(done.stdout + done.stderr).decode()}")
    return done.stdout


def shell(command, **k): return adb("shell", command, **k).decode(errors="replace")


def nodes(package=ID):
    """What the app shows, or everything on screen; nothing while the screen is still moving."""
    xml = shell("uiautomator dump /sdcard/ui.xml >/dev/null 2>&1 && cat /sdcard/ui.xml", check=False)
    if "<hierarchy" not in xml: return []
    return [n for n in ET.fromstring(xml[xml.index("<hierarchy"):]).iter("node") if package in (None, n.get("package"))]


def words(node): return " ".join(filter(None, (n.get("text") or n.get("content-desc") for n in node.iter("node"))))


def logs():
    uid = re.search(r"uid:(\d+)", shell(f"pm list packages -U {ID}"))[1]
    text = shell(f"logcat -d --uid={uid}")
    (OUT / "logcat.txt").write_text(text)
    return re.findall(r".*(?:FATAL EXCEPTION|ClassNotFoundException|NoSuch(?:Method|Field)Error|AbstractMethodError).*", text)


step = 0


def wait(tag, ok=words, seconds=90):
    """The first node whose tag starts with [tag] and that is [ok]: by default, one that has words."""
    global step
    step += 1
    end, seen = time.time() + seconds, []
    found = None
    while time.time() < end and found is None:
        seen = nodes() or seen
        found = next((n for n in seen if n.get("resource-id", "").startswith(tag) and ok(n)), None)
        if found is None: time.sleep(1)
    (OUT / f"{step:02}-{tag}{'' if found is not None else '-missing'}.png").write_bytes(adb("exec-out", "screencap", "-p"))
    if found is None:
        print("\n".join(logs()))
        front = sorted({n.get("package") for n in nodes(None)})
        if ID not in front: sys.exit(f"::error::{tag} never came: the app is not on screen, {front} is")
        sys.exit(f"::error::{tag} never came. On screen: {sorted({n.get('resource-id') for n in seen} - {''})}")
    print(f"{found.get('resource-id')}: {words(found)}")
    return found


def tap(node):
    left, top, right, bottom = map(int, re.findall(r"\d+", node.get("bounds")))
    shell(f"input tap {(left + right) // 2} {(top + bottom) // 2}")


# A quarter of the pixels, same layout: at full size the software renderer hangs and Android closes the app.
shell("wm size 540x1200 && wm density 210 && svc power stayon true && wm dismiss-keyguard")
# The launcher's own "not responding" dialog would cover the app.
shell("settings put global hide_error_dialogs 1")
shell("am broadcast -a android.intent.action.CLOSE_SYSTEM_DIALOGS --receiver-registered-only")
adb("install", "-r", APK)
adb("logcat", "-c")
shell(f"am start -W -n {ID}/.MainActivity")
shell("input keyevent KEYCODE_HOME")  # One-off proof: the home screen covers the app.

tap(wait("onboarding_next_1"))
tap(wait("onboarding_next_2"))
tap(wait("answer_tab_boot"))
entry = wait("find_car_entry")
unanswered = wait("answer_verdict")
tap(entry)
tap(wait("find_car_row_"))
wait("find_car_entry", lambda now: words(now) not in ("", words(entry)))
wait("answer_verdict", lambda now: words(now) not in ("", words(unanswered)))

time.sleep(5)
if not shell(f"pidof {ID}", check=False).strip(): sys.exit(f"::error::{ID} is no longer running")
if crash := logs(): sys.exit("::error::Crash or missing code in the release\n" + "\n".join(crash))
