Google Play listing assets for Will It Fit 3.x. On Play since 2026-11-15 (3.0.0); 3.0.1 and the framed
slides 1-5 of each locale sent on 2026-11-16 with `publish.py` (see its docstring; `get_apk.py` fetches
the Play-signed APK to test before production).
From CI: `.github/workflows/bundle.yml` builds, signs with the upload key and runs publish.py, from
repository secrets (names at the top of that file); without them it stops after the unsigned AAB.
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

### Framed screenshots (slides 1-6 are the Play phone screenshots; slide 7 is artwork, not sent)

Since 3.5.0 (2026-12-02) slide 1 is `11-listing`: a furniture listing shared to the app, answered
for the whole home (door, hallway, lift, car), captured on the Pixel 7a emulator at 1280×2560
(`wm size`), dark theme, one listing per language.

After replacing the phone captures, run `python3 store/play/frames/make_frames.py`.
If Pillow is missing: `python3 -m venv store/play/frames/.venv`, then
`store/play/frames/.venv/bin/python3 -m pip install pillow`; use that interpreter to run the script.
Copy: `frames/captions.json`; font: Avenir Next Bold / Medium (sans fallbacks included).
Outputs: `frames/out/<locale>/1.jpg`–`6.jpg`, 1242×2208 RGB, plus 1572×465
`frames/out/contact-<locale>.png`. Optional: `--locale en-US --locale fr-FR`.
All caption glyphs and text bounds are checked. Each locale frames its own captures.
Slide 7 reuses `frames/free-offline-art.png`, staged artwork
made with built-in imagegen (prompt: `frames/free-offline-art-prompt.txt`). No upload occurs.

### 2026 phone screenshots (en-US, staged, not uploaded)

`en-US/images/phoneScreenshots/1-car-boot-3d.png`, `2-hallway-turns.png`, `3-lift-check.png`:
1080×1920 RGB, no alpha, 2026 palette (Warm Stone / Graphite / Vermilion), inches, from the
design-system 2026 pack of 2026-11-29. `check.py` checks their format. `publish.py` still sends
`frames/out/<locale>/1-5.jpg`; switching en-US to these three is a decision for the next upload.
Left out of that pack on purpose:
- doorway shot: its caption promised tilting and diagonal checks; the app and this listing say
  "straight through, without tilting";
- dark car-boot shot: its caption names IKEA, a third-party trademark in a store graphic;
- room shot: the old teal palette (teal sofa, chips and buttons);
- feature graphic: a generated photo of a real estate car with a "±1 cm" badge, while the app says
  boot heights are estimated; the real-capture `feature-graphic.png` stays;
- icon: not the launcher icon (white sofa on orange), so it would not match the installed app.
