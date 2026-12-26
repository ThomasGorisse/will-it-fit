"""Pick the checks for the patch that GitHub actually merged for this PR."""
import os
from pathlib import Path
import subprocess
import sys


def select(paths):
    shared = any(p == "catalogue/cars.json" or p.startswith("testdata/") for p in paths)
    gradle = any(p.startswith(("gradle/", "gradlew")) or p.endswith((".gradle.kts", ".gradle"))
                 or p == "gradle.properties" for p in paths)
    ui = any(p.startswith("app/src/androidTest/") for p in paths)
    swift = any(p.startswith("ios/") and p.endswith(".swift") for p in paths)
    checks = {
        "workflows": any(p.startswith(".github/workflows/") for p in paths),
        "play": any(p.startswith("store/play/") for p in paths),
        "appstore": any(p.startswith(("store/appstore/", "ios/WillItFitApp/Info", "ios/WillItFitApp/Privacy",
                                      "ios/WillItFitApp/Assets.xcassets/AppIcon", "ios/project.yml")) for p in paths),
        "syntax": swift,
        "translations": any(p.startswith("ios/") and p.endswith((".xcstrings", "Info.plist", "project.yml",
                                                                  "check-localizations.py")) for p in paths),
        "share": any(p.startswith(("ios/ShareExtension/", "ios/scripts/fixtures/", "ios/scripts/test-share-page",
                                   "ios/WillItFitCore/Sources/WillItFitCore/SizeText.swift")) for p in paths),
        "swift": shared or any(p.startswith("ios/WillItFitCore/") for p in paths),
        "android": shared or gradle or any(p.startswith("app/") for p in paths),
    }
    selected = {name: "yes" for name, needed in checks.items() if needed}
    if ui or gradle:
        selected["apk"] = ":app:assembleDebugAndroidTest"
    elif any(p.startswith(("app/src/main/", "app/src/debug/")) for p in paths):
        selected["apk"] = ":app:assembleDebug"
    return selected


def main():
    if os.environ["GITHUB_EVENT_NAME"] == "workflow_dispatch":
        selected = {"android": "yes", "apk": ":app:assembleDebug"}
    else:
        # HEAD's first parent is the base. Include both sides of renames, even on large PRs.
        subprocess.run(["git", "diff", "--check", "HEAD^", "HEAD"], check=True)
        diff = subprocess.check_output(["git", "diff", "--no-renames", "--name-only", "-z", "HEAD^", "HEAD"])
        paths = os.fsdecode(diff).split("\0")[:-1]
        if not paths:
            sys.exit("Empty patch")
        print(f"Checked {len(paths)} changed paths")
        for path in map(Path, paths):
            if path.is_file() and path.suffix == ".py":
                compile(path.read_bytes(), str(path), "exec")
            if path.is_file() and path.suffix == ".sh":
                subprocess.run(["bash", "-n", "--", path], check=True)
        selected = select([p for p in paths if not p.endswith(".md")])
    with open(os.environ["GITHUB_OUTPUT"], "a") as output:
        for name, value in selected.items():
            print(f"{name}={value}", file=output)


if __name__ == "__main__":
    main()
