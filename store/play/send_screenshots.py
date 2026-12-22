"""Replace the Play phone screenshots only: no build, no track, no listing text.

For each locale with a frames/out/<locale>/ folder, the six framed slides (1.jpg-6.jpg from
make_frames.py) replace that locale's phone screenshots, in one edit. Use it when the slides
change between releases; publish.py sends them with a release otherwise.

  python3 store/play/send_screenshots.py dry|commit [--locale en-US ...]

  dry     uploads into an edit, runs edits:validate, deletes the edit: nothing changes on Play.
  commit  commits the edit; Play reviews the listing change like any other.
"""
import json
import sys
import urllib.request
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
import play_api as sp  # standard library only

PKG = "com.gorisse.thomas.willitfit"
ROOT = Path(__file__).resolve().parent
FRAMES = ROOT / "frames" / "out"
UPLOADED = 6  # make_frames.UPLOADED


def main(argv):
    if not argv or argv[0] not in ("dry", "commit"):
        raise SystemExit(__doc__)
    commit = argv[0] == "commit"
    wanted = [argv[i + 1] for i, a in enumerate(argv) if a == "--locale"]
    locales = [l for l in json.loads((ROOT / "locales.json").read_text())
               if (FRAMES / l).is_dir() and (not wanted or l in wanted)]
    if not locales:
        raise SystemExit("no locale with frames/out/<locale>/ to send")
    for l in locales:
        missing = [i for i in range(1, UPLOADED + 1) if not (FRAMES / l / f"{i}.jpg").is_file()]
        if missing:
            raise SystemExit(f"{l}: missing slides {missing}; run make_frames.py first")

    api = sp.PlayApi()
    edits = f"/androidpublisher/v3/applications/{PKG}/edits"
    edit_id = api.call("POST", edits)["id"]
    done = False
    try:
        for l in locales:
            base = f"{edits}/{edit_id}/listings/{l}/phoneScreenshots"
            api.call("DELETE", base)
            for i in range(1, UPLOADED + 1):
                data = (FRAMES / l / f"{i}.jpg").read_bytes()
                req = urllib.request.Request(f"{sp.ANDROIDPUBLISHER_BASE}/upload{base}?uploadType=media",
                                             data=data, method="POST")
                req.add_header("Authorization", f"Bearer {api.token}")
                req.add_header("Content-Type", "image/jpeg")
                with urllib.request.urlopen(req) as resp:
                    resp.read()
            got = api.call("GET", base).get("images", [])
            print(f"{l}: {len(got)} phone screenshots in the edit")
        api.call("POST", f"{edits}/{edit_id}:validate")
        print("edit validated")
        if commit:
            api.call("POST", f"{edits}/{edit_id}:commit")
            done = True
            print("committed: Play reviews the listing change")
    finally:
        if not done:
            api.call("DELETE", f"{edits}/{edit_id}")
            print("edit deleted, nothing changed on Play")


if __name__ == "__main__":
    main(sys.argv[1:])
