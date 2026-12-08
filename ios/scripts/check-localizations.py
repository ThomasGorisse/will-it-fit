#!/usr/bin/env python3
"""CI guard: every catalogue entry must be translated in every shipped language."""
import json
from pathlib import Path
import plistlib
import re
from collections import Counter

LANGUAGES = ("en", "fr", "de", "es", "it", "pt-BR")
IOS = Path(__file__).resolve().parents[1]
# Ignore literal %% while retaining argument positions and printf types.
FORMAT = re.compile(r"%(?:(\d+)\$)?[-+ #0]*(?:\d+)?(?:\.\d+)?(lld|llu|ld|lu|d|i|u|f|g|s|@)")


def placeholders(text):
    found = Counter()
    for index, match in enumerate(FORMAT.finditer(text.replace("%%", "")), 1):
        found[(int(match[1]) if match[1] else index, match[2])] += 1
    return found


def units(node, path=()):
    """Keep plural/device paths so a missing variation cannot silently fall back."""
    if "stringUnit" in node:
        yield path, node["stringUnit"]
    for dimension, variants in node.get("variations", {}).items():
        for variant, child in variants.items():
            yield from units(child, path + (dimension, variant))
    for name, substitution in node.get("substitutions", {}).items():
        yield from units(substitution, path + ("substitution", name))


def main():
    errors = []
    for filename in ("Localizable.xcstrings", "InfoPlist.xcstrings"):
        catalogue = json.loads((IOS / "WillItFitApp" / filename).read_text())
        for key, entry in catalogue["strings"].items():
            localizations = entry.get("localizations", {})
            reference = dict(units(localizations.get("en", {})))
            for language in LANGUAGES:
                prefix = f"{filename}: {language}: {key!r}"
                leaves = dict(units(localizations.get(language, {})))
                if not leaves:
                    errors.append(f"{prefix}: missing translation")
                    continue
                for path in reference.keys() - leaves.keys():
                    errors.append(f"{prefix}: missing variation {path}")
                for path, unit in leaves.items():
                    value = unit.get("value")
                    if unit.get("state") != "translated" or not isinstance(value, str) or not value.strip():
                        errors.append(f"{prefix}: untranslated or empty {path}")
                        continue
                    expected = reference.get(path, reference.get((), {})).get("value", key)
                    if placeholders(value) != placeholders(expected):
                        errors.append(f"{prefix}: changed format arguments {path}")
    with (IOS / "WillItFitApp" / "Info.plist").open("rb") as file:
        declared = plistlib.load(file).get("CFBundleLocalizations", [])
    if set(declared) != set(LANGUAGES):
        errors.append("Info.plist: CFBundleLocalizations must declare all six languages")
    # Keep XcodeGen's generated Info.plist consistent with the checked-in one.
    project = (IOS / "project.yml").read_text()
    match = re.search(r"CFBundleLocalizations: \[([^\]]+)\]", project)
    if not match or {part.strip() for part in match[1].split(",")} != set(LANGUAGES):
        errors.append("project.yml: CFBundleLocalizations must declare all six languages")
    if errors:
        raise SystemExit("\n".join(errors))
    print("Both string catalogues cover all six languages, with translated format arguments.")


if __name__ == "__main__":
    main()
