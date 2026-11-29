Google Play listing assets for Will It Fit 3.x. On Play since 2026-11-15 (3.0.0); 3.0.1 and the framed
slides 1-5 of each locale sent on 2026-11-16 with `publish.py` (see its docstring; `get_apk.py` fetches
the Play-signed APK to test before production).
Locales: all 16 codes in locales.json; en-US, fr-FR, de-DE, es-ES, it-IT and pt-BR have localized graphics.
Text-only locales (no frames/out/<locale>/ folder) upload listing text and release notes without screenshots or an icon; Play uses the default language graphics.
Each locale contains a title, short description, plain-text full description and changelogs/default.txt.
Run python3 store/play/check.py: character limits checked at 30 / 80 / 4000 / 500, including line breaks.
feature-graphic.png is 1024×500 RGB: since 2026-11-25 a crop of the real en-US capture `screenshots/phone/en-US/1-sofa.jpg` (crop 1280×624 from y 400, scaled with lanczos), the app's own 3D room with its dimension tags, no text to translate. It replaces a generated sofa photo that could pass for an AR capture. video.txt is empty on purpose: the trailer was a generated landscape clip (1 view), and publish.py clears the Play video when the file is empty.

Phone screenshots (`screenshots/phone/<locale>/1-sofa.jpg`…`5-dark.jpg`, 1280×2560, 2:1, cm): one
series per locale with the app UI in that language (en-US uses the en-GB UI, for centimetres), taken
on the Pixel 7a emulator on 2026-11-15, status bar in demo mode (9:41), from build `1d271e5`; shot 3
(wardrobe) retaken on 2026-11-23 from `9b88cf2`, its preset row dragged a few pixels per locale so no
label is cut at either edge.
The room sways, so each shot is a burst; en-US frames are picked by eye and every other locale takes
its burst frame closest to the en-US pick, so the six series share one composition. The emulator
image ships with animations off: the door shot needs `animator_duration_scale` 1, or the object
never leaves its start. Still missing: an AR shot on a real phone.

### Framed screenshots (slides 1-5 are the Play phone screenshots; slide 6 is artwork, not sent)

After replacing the phone captures, run `python3 store/play/frames/make_frames.py`.
If Pillow is missing: `python3 -m venv store/play/frames/.venv`, then
`store/play/frames/.venv/bin/python3 -m pip install pillow`; use that interpreter to run the script.
Copy: `frames/captions.json`; font: Avenir Next Bold / Medium (sans fallbacks included).
Outputs: `frames/out/<locale>/1.jpg`–`6.jpg`, 1242×2208 RGB, plus 1572×465
`frames/out/contact-<locale>.png`. Optional: `--locale en-US --locale fr-FR`.
All caption glyphs and text bounds are checked. Each locale frames its own captures.
Slide 5 is the evening view; slide 6 reuses `frames/free-offline-art.png`, staged artwork
made with built-in imagegen (prompt: `frames/free-offline-art-prompt.txt`). No upload occurs.

### 2026 phone screenshots, feature graphic & icon (real Pixel 4a 3.2.0 captures)

Generated with `node store/tools/build_store_assets.mjs` using the shared DA Commune HTML/Playwright store kit (frameless studio cards, zero fake phone bezels, zero status bar clutter, zero AI rooms):
- `en-US/images/phoneScreenshots/1-car-boot-3d.png` … `6-dark-mode-offline.png`: `1080×1920` 8-bit RGB PNG without alpha, built from real Pixel 4a Android 3.2.0 (DA Commune Vermilion) captures.
- `frames/out/<locale>/1.jpg` … `6.jpg` (`en-US`, `fr-FR`, `de-DE`, `es-ES`, `it-IT`, `pt-BR`) + `contact-<locale>.png`: localized framed decks ready for `publish.py`.
- `feature-graphic.png`: `1024×500` 8-bit RGB PNG without alpha, composed from real Pixel 4a 3.2.0 renders (Car Boot PASS + 3D Room Sofa) + official icon.
- `icon-512.png`: `512×512` 8-bit RGB PNG synced 1:1 with Android adaptive `ic_launcher_foreground.png` (`#D8460C` background) and iOS `AppIcon.png` (Direction A — Tactile Instruments).
- `publish.py`: uploads slides 1–6, `feature-graphic.png`, and `icon-512.png` per localized graphic deck.
