#!/usr/bin/env bash
# The Play listing's captures, in its six framed languages: 1280x2560, 9:41, centimetres.
# Three frames of each screen, since the object moves: the best is picked by eye, then
# store/play/frames/make_frames.py frames them. Needs a real GPU (the pro machine's channel):
#   ANDROID_SERIAL=… APK=… SORTIE=… bash tools/qa/store-shots.sh
set -u
P=${WIF_PACKAGE:-com.gorisse.thomas.willitfit.debug}
OUT=${SORTIE:-/tmp/wif-store}; mkdir -p "$OUT"
LINK=https://thomasgorisse.github.io/willitfit/check/
a() { adb shell "$@"; }
shots() { local i; for i in 1 2 3; do adb exec-out screencap -p > "$OUT/$1-$i.png"; sleep 1.1; done; echo "$1"; }
check() {  # check <name> <fragment>
  a am force-stop "$P"; sleep 0.5
  a am start -W -a android.intent.action.VIEW -d "'$LINK#$2'" -p "$P" >/dev/null 2>&1; sleep 8; shots "$1"
}
back() {
  a cmd uimode night no; a cmd locale set-app-locales "$P" --locales en-GB
  a am broadcast -a com.android.systemui.demo -e command exit; a wm size reset; a wm density reset
} >/dev/null 2>&1
trap back EXIT

[ -n "${APK:-}" ] && [ -f "$APK" ] && adb install -r "$APK" >/dev/null && echo "installed $APK"
a settings put global hide_error_dialogs 1
a wm size 1280x2560; a wm density 480; sleep 3
a settings put global sysui_demo_allowed 1
for c in "enter" "clock -e hhmm 0941" "battery -e level 100 -e plugged false" "network -e wifi show -e level 4 -e mobile hide" "notifications -e visible false"; do
  a am broadcast -a com.android.systemui.demo -e command $c >/dev/null 2>&1
done
a pm clear "$P" >/dev/null
# The offer of notes shows once, from the second start, under a yes: let it come and go before the first shot.
for _ in 1 2 3; do check warm-up "o=220x95x85&p=sofa3&stairs=90x200x18x25x0" >/dev/null; done
rm -f "$OUT"/warm-up-*.png

for row in \
  "en-US|en-GB|Oslo 4-seat sofa, grey velvet|Oslo 4-seat sofa, grey velvet. Width 246 cm, depth 95 cm, height 76 cm" \
  "fr-FR|fr-FR|Canapé Oslo 4 places, velours gris|Canapé Oslo 4 places, velours gris. Largeur 246 cm, profondeur 95 cm, hauteur 76 cm" \
  "de-DE|de-DE|Sofa Oslo, 4-Sitzer, grauer Samt|Sofa Oslo, 4-Sitzer, grauer Samt. Breite 246 cm, Tiefe 95 cm, Höhe 76 cm" \
  "es-ES|es-ES|Sofá Oslo de 4 plazas, terciopelo gris|Sofá Oslo de 4 plazas, terciopelo gris. Ancho 246 cm, fondo 95 cm, alto 76 cm" \
  "it-IT|it-IT|Divano Oslo 4 posti, velluto grigio|Divano Oslo 4 posti, velluto grigio. Larghezza 246 cm, profondità 95 cm, altezza 76 cm" \
  "pt-BR|pt-BR|Sofá Oslo de 4 lugares, veludo cinza|Sofá Oslo de 4 lugares, veludo cinza. Largura 246 cm, profundidade 95 cm, altura 76 cm"; do
  IFS='|' read -r out ui subject text <<< "$row"
  a cmd locale set-app-locales "$P" --locales "$ui" >/dev/null 2>&1
  a cmd uimode night no >/dev/null 2>&1
  check "$out-12-legs" "o=220x95x73&p=sofa3&legs=12&door=78x200"
  check "$out-14-boot" "o=60x60x85&p=washer&boot=100x75x105x100x80"
  check "$out-8-hall" "o=220x95x85&p=sofa3&hall=100x100x240"
  # The home before the listing: the size of the last thing checked stays on it, here the sofa's.
  check "$out-13-stairs" "o=220x95x85&p=sofa3&stairs=90x200x18x25x0"
  a am force-stop "$P"; sleep 1
  a am start -W -n "$P/com.gorisse.thomas.willitfit.MainActivity" >/dev/null 2>&1
  sleep 8; shots "$out-1-sofa"
  a cmd uimode night yes >/dev/null 2>&1; a am force-stop "$P"; sleep 1
  a am start -W -a android.intent.action.SEND -t text/plain -p "$P" --es android.intent.extra.SUBJECT "'$subject'" --es android.intent.extra.TEXT "'$text'" >/dev/null 2>&1
  sleep 9; shots "$out-11-listing"
  a cmd uimode night no >/dev/null 2>&1
done
