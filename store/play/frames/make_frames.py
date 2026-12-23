#!/usr/bin/env python3
"""Rebuild six localized Play slides from real 3.8.0 captures and one local art slide.

Python 3 + Pillow. Paths are relative to this file, so any working directory works.
Run: store/play/frames/.venv/bin/python3 store/play/frames/make_frames.py
Optional: --locale en-US --locale fr-FR
Only writes inside frames/out/. No network, build, upload, or source-image edits.
"""

import argparse
from functools import lru_cache
import json
from pathlib import Path
import sys
import unicodedata

try:
    from PIL import Image, ImageDraw, ImageFilter, ImageFont, ImageOps
except ImportError:
    sys.exit(
        "Pillow is required. Use python3 -m pip install --user pillow, or create "
        "store/play/frames/.venv and install pillow there."
    )


ROOT = Path(__file__).resolve().parent
CAPTURES = ROOT.parent / "screenshots" / "phone"
OUT = ROOT / "out"
LOCALES = ("en-US", "fr-FR", "de-DE", "es-ES", "it-IT", "pt-BR")
# First three cards form the Play Store thumb-scroll strip (Door, Car trunk, Stairs):
# instant 3D comprehension in Vermilion / Ivory / Graphite, followed by Hallway turn,
# Share a listing (dark phone on Vermilion for contrast), and AR in your room.
# The last slide is local artwork, not the app, and is not uploaded.
SLIDES = ("12-legs", "14-boot", "13-stairs", "8-hall", "11-listing", "1-sofa", "6-free")
UPLOADED = 6
SIZE = WIDTH, HEIGHT = 1242, 2208
MARGIN = 84
TEXT_WIDTH = WIDTH - 2 * MARGIN
HEADLINE_TOP = 90
HEADLINE_STEP = 108
SUBLINE_TOP = 338
PHONE_TOP = 456
PHONE_WIDTH = 918
BEZEL = 14
SCREEN_WIDTH = PHONE_WIDTH - 2 * BEZEL
SCREEN_HEIGHT = 2 * SCREEN_WIDTH
PHONE_HEIGHT = SCREEN_HEIGHT + 2 * BEZEL
PHONE_RADIUS = round(PHONE_WIDTH * 0.068)
ART_SLIDE = 7

# Theme per uploaded slide index: alternates Vermilion / Ivory / Graphite with zero repeats,
# and keeps the dark-mode listing capture (slide 5) off dark graphite for strong figure-ground pop.
THEMES = {
    1: {
        "bg": ("#CF4723", "#9F2F13"),
        "glow": (244, 128, 86, 48),
        "line1": "#FFFFFF",
        "line2": "#FFD9C2",
        "subline": "#FCEAE0",
        "rim": "#8A6D5E",
        "shadow_alpha": 92,
    },
    2: {
        "bg": ("#F8F4EE", "#EAE1D5"),
        "glow": (255, 255, 255, 90),
        "line1": "#1C1917",
        "line2": "#C64220",
        "subline": "#524A44",
        "rim": "#4A433D",
        "shadow_alpha": 64,
    },
    3: {
        "bg": ("#292420", "#14110F"),
        "glow": (96, 78, 66, 62),
        "line1": "#FAF7F2",
        "line2": "#F38A62",
        "subline": "#D8CEC4",
        "rim": "#6E645B",
        "shadow_alpha": 115,
    },
    4: {
        "bg": ("#F8F4EE", "#EAE1D5"),
        "glow": (255, 255, 255, 90),
        "line1": "#1C1917",
        "line2": "#C64220",
        "subline": "#524A44",
        "rim": "#4A433D",
        "shadow_alpha": 64,
    },
    5: {
        "bg": ("#CF4723", "#9F2F13"),
        "glow": (244, 128, 86, 44),
        "line1": "#FFFFFF",
        "line2": "#FFD9C2",
        "subline": "#FCEAE0",
        "rim": "#8F776A",
        "shadow_alpha": 100,
    },
    6: {
        "bg": ("#292420", "#14110F"),
        "glow": (96, 78, 66, 62),
        "line1": "#FAF7F2",
        "line2": "#F38A62",
        "subline": "#D8CEC4",
        "rim": "#6E645B",
        "shadow_alpha": 115,
    },
    ART_SLIDE: {
        "bg": ("#F8F4EE", "#EAE1D5"),
        "glow": (255, 255, 255, 0),
        "line1": "#1C1917",
        "line2": "#C64220",
        "subline": "#524A44",
        "rim": "#4A433D",
        "shadow_alpha": 0,
    },
}


def pick_fonts():
    """TTC face indices are explicit: Avenir Next Heavy / Demi Bold on macOS."""
    candidates = (
        ("/System/Library/Fonts/Avenir Next.ttc", 8,
         "/System/Library/Fonts/Avenir Next.ttc", 2),
        ("/System/Library/Fonts/HelveticaNeue.ttc", 1,
         "/System/Library/Fonts/HelveticaNeue.ttc", 10),
        ("/System/Library/Fonts/Supplemental/Arial Bold.ttf", 0,
         "/System/Library/Fonts/Supplemental/Arial.ttf", 0),
        ("/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf", 0,
         "/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf", 0),
    )
    for bold, bold_index, regular, regular_index in candidates:
        if Path(bold).is_file() and Path(regular).is_file():
            return {"bold": (bold, bold_index), "regular": (regular, regular_index)}
    raise ValueError("No supported sans font found; add a font pair in pick_fonts().")


@lru_cache(maxsize=None)
def font(style, size):
    path, index = FONT_FILES[style]
    return ImageFont.truetype(path, size=size, index=index)


def validate_captions(captions):
    if tuple(captions) != LOCALES:
        raise ValueError("captions.json must contain the six locales in listing order")
    glyphs = set("çãßñéœüêÀÇ¿¡’—")
    for locale, slides in captions.items():
        if not set(SLIDES).issubset(slides):
            raise ValueError(f"{locale}: expected at least {', '.join(SLIDES)}")
        for slide, copy in slides.items():
            headline = copy["headline"]
            subline = copy.get("subline", "")
            if not 1 <= len(headline.splitlines()) <= 2:
                raise ValueError(f"{locale}/{slide}: headline must use one or two lines")
            if "\n" in subline:
                raise ValueError(f"{locale}/{slide}: subline must be a single line")
            for text in (headline, subline):
                if text != unicodedata.normalize("NFC", text):
                    raise ValueError(f"{locale}/{slide}: use NFC Unicode")
                glyphs.update(text)
    # Pillow renders unsupported characters with the same .notdef glyph.
    # Check every used character in both faces, plus language-specific probes.
    for style in FONT_FILES:
        face = font(style, 64)
        missing = face.getmask("\U0010ffff")
        missing_signature = (missing.size, bytes(missing))
        for char in sorted(glyphs):
            if char.isspace():
                continue
            mask = face.getmask(char)
            if not mask.getbbox() or (mask.size, bytes(mask)) == missing_signature:
                raise ValueError(f"{style}: missing glyph {char!r} (U+{ord(char):04X})")
    print("Glyphs: all caption characters and ç ã ß ñ é œ ü ê À Ç ¿ ¡ ’ — present in both faces")


def studio_backdrop(theme):
    top, bottom = theme["bg"]
    ramp = Image.linear_gradient("L").resize(SIZE)
    base = ImageOps.colorize(ramp, top, bottom).convert("RGBA")
    r, g, b, alpha = theme["glow"]
    if alpha > 0:
        # Soft radial studio halo behind the upper body of the phone.
        glow = Image.new("RGBA", SIZE, (0, 0, 0, 0))
        cx, cy = WIDTH // 2, PHONE_TOP + 420
        rx, ry = 660, 720
        ImageDraw.Draw(glow).ellipse((cx - rx, cy - ry, cx + rx, cy + ry), fill=(r, g, b, alpha))
        glow = glow.filter(ImageFilter.GaussianBlur(190))
        base = Image.alpha_composite(base, glow)
    return base


def rounded_mask(size, radius):
    # Supersampling keeps the bezel and screen corners crisp.
    scale = 3
    mask = Image.new("L", (size[0] * scale, size[1] * scale))
    ImageDraw.Draw(mask).rounded_rectangle(
        (0, 0, mask.width - 1, mask.height - 1), radius * scale, fill=255
    )
    return mask.resize(size, Image.Resampling.LANCZOS)


def phone(capture, rim_color):
    with Image.open(capture) as source:
        source = ImageOps.exif_transpose(source).convert("RGB")
        if source.size != (1280, 2560):
            raise ValueError(f"{capture.name}: expected 1280x2560, got {source.size}")
        screen = source.resize((SCREEN_WIDTH, SCREEN_HEIGHT), Image.Resampling.LANCZOS)
    body = Image.new("RGBA", (PHONE_WIDTH, PHONE_HEIGHT), "#171412")
    body.putalpha(rounded_mask(body.size, PHONE_RADIUS))
    draw = ImageDraw.Draw(body)
    # Fine metallic edge, deliberately no artificial notch or camera cutout.
    draw.rounded_rectangle(
        (1, 1, PHONE_WIDTH - 2, PHONE_HEIGHT - 2), PHONE_RADIUS,
        outline=rim_color, width=2
    )
    body.paste(screen, (BEZEL, BEZEL), rounded_mask(screen.size, PHONE_RADIUS - BEZEL))
    # Subtle 1px screen recess line keeps dark-mode captures cleanly defined against the bezel.
    draw.rounded_rectangle(
        (BEZEL, BEZEL, PHONE_WIDTH - BEZEL - 1, PHONE_HEIGHT - BEZEL - 1),
        PHONE_RADIUS - BEZEL, outline=(255, 255, 255, 26), width=1
    )
    return body


def phone_slide(index, capture):
    theme = THEMES[index]
    canvas = studio_backdrop(theme)
    device = phone(capture, theme["rim"])
    left = (WIDTH - PHONE_WIDTH) // 2
    alpha = theme["shadow_alpha"]
    # Two-stage elevation shadow: soft studio ambient + tight contact grounding.
    ambient = Image.new("RGBA", SIZE, (0, 0, 0, 0))
    ImageDraw.Draw(ambient).rounded_rectangle(
        (left - 10, PHONE_TOP + 34, left + PHONE_WIDTH + 10, PHONE_TOP + PHONE_HEIGHT + 34),
        PHONE_RADIUS, fill=(16, 12, 10, alpha)
    )
    canvas = Image.alpha_composite(canvas, ambient.filter(ImageFilter.GaussianBlur(44)))

    contact = Image.new("RGBA", SIZE, (0, 0, 0, 0))
    ImageDraw.Draw(contact).rounded_rectangle(
        (left - 2, PHONE_TOP + 10, left + PHONE_WIDTH + 2, PHONE_TOP + PHONE_HEIGHT + 10),
        PHONE_RADIUS, fill=(14, 10, 8, round(alpha * 0.72))
    )
    canvas = Image.alpha_composite(canvas, contact.filter(ImageFilter.GaussianBlur(14)))

    # Bottom gesture strip bleeds off the bottom edge; every action button remains visible.
    canvas.alpha_composite(device, (left, PHONE_TOP))
    return canvas.convert("RGB")


def art_slide():
    with Image.open(ROOT / "free-offline-art.png") as art:
        canvas = ImageOps.fit(art.convert("RGB"), SIZE, Image.Resampling.LANCZOS)
    # Full bleed, with a soft ivory scrim for headline contrast. No phone frame.
    overlay = Image.new("RGBA", (1, HEIGHT))
    overlay.putdata([
        (248, 244, 238, round(230 * max(0, 1 - y / 820) ** 0.65))
        for y in range(HEIGHT)
    ])
    return Image.alpha_composite(canvas.convert("RGBA"), overlay.resize(SIZE)).convert("RGB")


def fitted_font(texts, style, preferred, minimum):
    for size in range(preferred, minimum - 1, -1):
        candidate = font(style, size)
        if all(candidate.getlength(text) <= TEXT_WIDTH for text in texts):
            return candidate
    raise ValueError(f"Copy is too wide; shorten {texts!r}")


def add_copy(canvas, copy, index):
    theme = THEMES[index]
    draw = ImageDraw.Draw(canvas)
    lines = copy["headline"].splitlines()
    title_font = fitted_font(lines, "bold", 96, 74)
    line_step = round(title_font.size * 1.12)
    block_height = title_font.size + (len(lines) - 1) * line_step
    # Vertically anchor the 2-line headline block cleanly above the subline.
    start_y = HEADLINE_TOP + max(0, (206 - block_height) // 2)
    cx = WIDTH // 2
    for line_index, line in enumerate(lines):
        color = theme["line1"] if line_index == 0 else theme["line2"]
        position = (cx, start_y + line_index * line_step)
        box = draw.textbbox(position, line, font=title_font, anchor="mt")
        if box[0] < MARGIN - 6 or box[2] > WIDTH - MARGIN + 6 or box[3] > SUBLINE_TOP - 18:
            raise ValueError(f"Headline would overflow: {line!r}, {box}")
        draw.text(position, line, font=title_font, fill=color, anchor="mt")
    if copy.get("subline"):
        sub_font = fitted_font([copy["subline"]], "regular", 44, 34)
        box = draw.textbbox((cx, SUBLINE_TOP), copy["subline"], font=sub_font, anchor="mt")
        if box[0] < MARGIN - 6 or box[2] > WIDTH - MARGIN + 6 or box[3] > PHONE_TOP - 34:
            raise ValueError(f"Subline would overflow: {copy['subline']!r}, {box}")
        draw.text((cx, SUBLINE_TOP), copy["subline"], font=sub_font, fill=theme["subline"], anchor="mt")


def save_rgb(image, path):
    path.parent.mkdir(parents=True, exist_ok=True)
    # Slides as JPEG (Play takes it; a sixth of the PNG weight in the repo), sheets as PNG.
    if path.suffix == ".jpg":
        image.convert("RGB").save(path, format="JPEG", quality=92, optimize=True, progressive=True)
    else:
        image.convert("RGB").save(path, format="PNG", optimize=True)
    # Reopen the actual deliverable, rather than only checking the in-memory image.
    with Image.open(path) as saved:
        saved.verify()


def contact_sheet(locale):
    thumb_size = (248, 441)
    gutter = 14
    n = UPLOADED
    sheet = Image.new("RGB", (n * thumb_size[0] + (n + 1) * gutter, thumb_size[1] + 2 * gutter), "#E4DED6")
    for index in range(1, n + 1):
        with Image.open(OUT / locale / f"{index}.jpg") as slide:
            thumb = slide.resize(thumb_size, Image.Resampling.LANCZOS)
        sheet.paste(thumb, (gutter + (index - 1) * (thumb_size[0] + gutter), gutter))
    save_rgb(sheet, OUT / f"contact-{locale}.png")


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--locale", action="append", choices=LOCALES, help="Repeat to rebuild selected locales only")
    args = parser.parse_args()
    captions = json.loads((ROOT / "captions.json").read_text(encoding="utf-8"))
    validate_captions(captions)
    print("Fonts:", font("bold", 96).getname(), "/", font("regular", 44).getname())
    # Each locale frames its own captures, so the phone speaks the caption's language.
    # Source captures and generated art stay untouched.
    art = art_slide()
    locales = tuple(dict.fromkeys(args.locale or LOCALES))
    for locale in locales:
        bases = [phone_slide(i, CAPTURES / locale / f"{slide}.jpg")
                 for i, slide in enumerate(SLIDES[:-1], 1)] + [art]
        for index, (slide, base) in enumerate(zip(SLIDES, bases), 1):
            canvas = base.copy()
            add_copy(canvas, captions[locale][slide], index)
            save_rgb(canvas, OUT / locale / f"{index}.jpg")
        contact_sheet(locale)
        print(f"{locale}: {len(SLIDES)} JPEGs, 1242x2208 RGB; contact-{locale}.png")
    print(f"Done: {len(SLIDES) * len(locales)} slides + {len(locales)} contact sheets in {OUT}")


if __name__ == "__main__":
    try:
        FONT_FILES = pick_fonts()
        main()
    except (OSError, ValueError, KeyError) as exc:
        sys.exit(f"FAIL: {exc}")
