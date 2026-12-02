#!/usr/bin/env python3
"""
Will It Fit's icon, drawn once and exported everywhere (retouch of 02/12, brief
profile-private/plans/icones-2026-12/avis.md § Will It Fit):
the same big sofa with a check, on the app's terracotta #C64220, sofa in linen #EDE6DD, the check
in ink #1B1A17 (no more green), the badge inside 72 % of the mask's radius (it reached 91 %),
thicker feet, and the cushion line kept inside the cushions.

Geometry is the adaptive icon's: a 108-unit canvas, centre (54, 54), the visible mask a circle of
radius 36, the safe zone radius 33. The badge is cut out of the sofa (not stroked over it), so the
same drawing makes the monochrome layer, where only alpha counts.

Outputs (needs rsvg-convert, and Pillow for the opaque squares: store/play/frames/.venv):
  art/icon/icon.svg, art/icon/icon-monochrome.svg         sources
  app/src/main/res/mipmap-xxxhdpi/ic_launcher_foreground.png, ic_launcher_monochrome.png (432 px)
  ios/WillItFitApp/Assets.xcassets/AppIcon.appiconset/AppIcon.png  (1024, opaque)
  store/play/icon-512.png, art/icon-512.png                (512, opaque)
Run from the repository root: store/play/frames/.venv/bin/python3 art/icon/make_icon.py
"""
import pathlib
import subprocess
import sys

ROOT = pathlib.Path(__file__).resolve().parents[2]
TERRACOTTA, LINEN, LINEN_DEEP, INK = "#C64220", "#EDE6DD", "#D8CBBB", "#1B1A17"
BADGE = (64.0, 42.0, 8.5)   # centre x, y, radius
GAP = 2.0                   # terracotta ring between the badge and the sofa


def rrect(x0, y0, x1, y1, r):
    return (f"M{x0 + r},{y0} H{x1 - r} A{r},{r} 0 0 1 {x1},{y0 + r} V{y1 - r} A{r},{r} 0 0 1 {x1 - r},{y1} "
            f"H{x0 + r} A{r},{r} 0 0 1 {x0},{y1 - r} V{y0 + r} A{r},{r} 0 0 1 {x0 + r},{y0} Z")


def circle(cx, cy, r, ccw=False):
    s = 0 if ccw else 1
    return f"M{cx + r},{cy} A{r},{r} 0 1 {s} {cx - r},{cy} A{r},{r} 0 1 {s} {cx + r},{cy} Z"


SOFA = [
    rrect(33, 37, 67, 57, 6),        # back
    rrect(27, 47, 39, 67, 5),        # arms
    rrect(61, 47, 73, 67, 5),
    rrect(35, 52, 65, 67, 0.01),     # seat, between the arms
    rrect(33.5, 65, 38, 72, 1.4),    # feet, thicker than before
    rrect(62, 65, 66.5, 72, 1.4),
]
CUSHIONS = rrect(39, 55.5, 61, 63.5, 1.6)
CUSHION_LINE = "M50,56.5 V62.5"      # inside the cushions, never past them
CHECK = "M60.2,42.4 L63,45.2 L68,39.6"
# The whole canvas clockwise, the badge's surround counter-clockwise: with the default nonzero
# rule the surround is a hole, so the sofa stops short of the badge.
CUT = "M0,0 H108 V108 H0 Z " + circle(BADGE[0], BADGE[1], BADGE[2] + GAP, ccw=True)


def svg(mono: bool, background: bool, view="0 0 108 108", size=432) -> str:
    fg = "#FFFFFF" if mono else LINEN
    parts = [f'<svg xmlns="http://www.w3.org/2000/svg" viewBox="{view}" width="{size}" height="{size}">']
    if background:
        parts.append(f'<rect x="-10" y="-10" width="128" height="128" fill="{TERRACOTTA}"/>')
    parts.append(f'<clipPath id="cut"><path d="{CUT}"/></clipPath><g clip-path="url(#cut)">')
    parts += [f'<path d="{d}" fill="{fg}"/>' for d in SOFA]
    if not mono:
        parts.append(f'<path d="{CUSHIONS}" fill="{LINEN_DEEP}"/>')
        parts.append(f'<path d="{CUSHION_LINE}" stroke="{TERRACOTTA}" stroke-width="1.4" stroke-linecap="round" fill="none"/>')
    parts.append("</g>")
    cx, cy, r = BADGE
    if mono:
        # Alpha only: a ring and the check, so the mark still reads once tinted by the system.
        parts.append(f'<circle cx="{cx}" cy="{cy}" r="{r - 1}" stroke="{fg}" stroke-width="2" fill="none"/>')
        parts.append(f'<path d="{CHECK}" stroke="{fg}" stroke-width="2.4" stroke-linecap="round" stroke-linejoin="round" fill="none"/>')
    else:
        parts.append(f'<circle cx="{cx}" cy="{cy}" r="{r}" fill="{LINEN}"/>')
        parts.append(f'<path d="{CHECK}" stroke="{INK}" stroke-width="2.4" stroke-linecap="round" stroke-linejoin="round" fill="none"/>')
    parts.append("</svg>")
    return "\n".join(parts)


def render(text: str, out: pathlib.Path, size: int, opaque=False):
    out.parent.mkdir(parents=True, exist_ok=True)
    subprocess.run(["rsvg-convert", "-w", str(size), "-h", str(size), "-o", str(out)], input=text.encode(), check=True)
    if opaque:
        # The App Store refuses an icon with an alpha channel, even a fully opaque one.
        from PIL import Image
        Image.open(out).convert("RGB").save(out, optimize=True)


def main():
    art = ROOT / "art" / "icon"
    (art / "icon.svg").write_text(svg(False, True))
    (art / "icon-monochrome.svg").write_text(svg(True, False))
    res = ROOT / "app/src/main/res/mipmap-xxxhdpi"
    render(svg(False, False), res / "ic_launcher_foreground.png", 432)
    render(svg(True, False), res / "ic_launcher_monochrome.png", 432)
    # Square stores: the visible 72 units, full bleed (iOS and Play round the corners themselves).
    square = svg(False, True, view="18 18 72 72")
    render(square, ROOT / "ios/WillItFitApp/Assets.xcassets/AppIcon.appiconset/AppIcon.png", 1024, opaque=True)
    render(square, ROOT / "store/play/icon-512.png", 512, opaque=True)
    render(square, ROOT / "art/icon-512.png", 512, opaque=True)
    # How far the badge reaches, in the mask's radius (the brief asks under 72 %).
    cx, cy, r = BADGE
    reach = ((cx - 54) ** 2 + (cy - 54) ** 2) ** 0.5 + r
    print(f"badge reaches {reach / 36:.0%} of the mask radius")
    return 0


if __name__ == "__main__":
    sys.exit(main())
