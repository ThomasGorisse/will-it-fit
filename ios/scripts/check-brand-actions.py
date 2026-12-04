#!/usr/bin/env python3
"""Guard every iOS Swift source against direct brand usage outside shared ownership.

Run from any directory. Self-tests run before the repository scan; no dependencies/build needed.
"""
from collections import Counter
from pathlib import Path
import re
import sys
import unittest

IOS = Path(__file__).resolve().parents[1]
# Tokens and the existing primary ButtonStyle are both owned by Theme.swift.
OWNERS = {"WillItFitApp/Theme.swift"}
# Exact (relative file, trimmed statement): reason. No exceptions today: even the share-card
# signature is neutral, and AR measurement controls are not furniture/scene materials.
# Future product-name or scene-material exceptions must be justified here, not whole files.
EXCEPTIONS = {}
BRAND = re.compile(
    r"\bInk\s*\.\s*(?:action|accent)\b|\.\s*accentColor\b|"
    r"(?:0x|#)(?:ff)?(?:c64220|e5714f)\b|\bAccentColor\b", re.IGNORECASE
)


def without_comments(source):
    """Keep offsets, strings and newlines; ignore Swift comments (including nested blocks)."""
    token = re.compile(r'"""[\s\S]*?"""|"(?:\\.|[^"\\])*"|//[^\n]*|/\*')
    result = list(source)
    cursor = 0
    while match := token.search(source, cursor):
        start, end = match.span()
        if match[0] == "/*":
            depth = 1
            while depth and end < len(source):
                if source.startswith("/*", end):
                    depth += 1
                    end += 2
                elif source.startswith("*/", end):
                    depth -= 1
                    end += 2
                else:
                    end += 1
        if match[0].startswith("//") or match[0] == "/*":
            result[start:end] = ["\n" if c == "\n" else " " for c in source[start:end]]
        cursor = end
    return "".join(result)


def brand_lines(source):
    clean = without_comments(source)
    return sorted({clean.count("\n", 0, m.start()) + 1 for m in BRAND.finditer(clean)})


def violations(root):
    errors = []
    used = Counter()
    for path in sorted(root.rglob("*.swift")):
        if any(part in {".build", ".swiftpm"} for part in path.relative_to(root).parts):
            continue
        relative = path.relative_to(root).as_posix()
        if relative in OWNERS:
            continue
        source = path.read_text()
        lines = source.splitlines()
        for number in brand_lines(source):
            key = (relative, lines[number - 1].strip())
            if key in EXCEPTIONS and not used[key]:
                used[key] += 1
            else:
                errors.append(f"{relative}:{number}: {lines[number - 1].strip()}")
    errors += [f"Stale exception: {key}: {reason}" for key, reason in EXCEPTIONS.items() if not used[key]]
    return errors


class BrandActionGuardTest(unittest.TestCase):
    def test_catches_roles_aliases_modifiers_and_literals(self):
        for source in (
            "Text(name).foregroundStyle(Ink.action)", "let alias = Ink . accent",
            "RootView().tint(Ink.action)", "Text(name).accentColor(.red)",
            "Color(0xC64220)", "Ink.ui(0xe5714f)", 'Color(hex: "#C64220")',
            'Color("AccentColor")', "Color(0xFFE5714F)", "Ink\n . action",
        ):
            with self.subTest(source=source):
                self.assertTrue(brand_lines(source))

    def test_neutral_semantic_shared_styles_and_comments_are_allowed(self):
        for source in (
            "Text(name).foregroundStyle(Ink.foreground)", "Ink.verdict(.tight)",
            "Button(name) {}.buttonStyle(PrimaryAction())", "Ink.measurementMarker",
            "// Ink.action\n/* Ink.accent /* nested */ 0xC64220 */ Text(name)",
        ):
            self.assertEqual(brand_lines(source), [])
        self.assertEqual(brand_lines('// ignored\nText("https://site").tint(Ink.action)'), [2])

    def test_scans_core_tests_and_new_directories(self):
        import tempfile
        with tempfile.TemporaryDirectory() as temporary:
            root = Path(temporary)
            for name in ("WillItFitApp/NewScreen.swift", "WillItFitCore/Sources/New.swift", "WillItFitAppTests/New.swift"):
                path = root / name
                path.parent.mkdir(parents=True, exist_ok=True)
                path.write_text("let alias = Ink.accent")
            self.assertEqual(len(violations(root)), 3)


if __name__ == "__main__":
    suite = unittest.defaultTestLoader.loadTestsFromTestCase(BrandActionGuardTest)
    if not unittest.TextTestRunner().run(suite).wasSuccessful():
        sys.exit(1)
    errors = violations(IOS)
    # The app deliberately has no AccentColor asset. A future asset needs an explicit review;
    # do not silently reintroduce a platform default brand tint behind the neutral root tint.
    errors += [f"Unexpected AccentColor asset: {p.relative_to(IOS)}" for p in IOS.rglob("AccentColor.colorset")]
    if errors:
        sys.exit("Direct iOS brand usage:\n" + "\n".join(errors))
    print("PASS: brand owned by Theme/PrimaryAction; no direct iOS brand usage or exceptions")
