#!/usr/bin/env node
/**
 * Will It Fit — Store Pack Generator (Google Play + App Store iOS 6.9")
 *
 * Uses 100% REAL device captures (Pixel 4a Android 3.2.0 Filament + iPhone RealityKit 3D)
 * and the shared DA Commune Store Kit (frameless studio cards, ZERO fake phone bezels,
 * ZERO dirty status bars, ZERO AI rooms, strict 8-bit RGB PNG without alpha).
 */
import fs from 'node:fs';
import path from 'node:path';
import { execFileSync } from 'node:child_process';
import {
  launchStudioBrowser,
  buildVerticalSlideHtml,
  buildFeatureGraphicHtml,
  renderHtmlToRgbPng,
  renderContactSheet,
  toDataUri,
} from '/Users/thomasgorisse/Projects/ThomasGorisse/profile-private/plans/design-system-2026/da-commune/store-kit/kit.mjs';

const REPO = '/private/tmp/claude-501/gemini/20261129-164457-stores-icons/repo';
const OUT_REVIEW = '/private/tmp/claude-501/gemini/20261129-164457-stores-icons/out/wif-store';
const RAW_ANDROID = '/private/tmp/claude-501/gemini/20261129-164457-stores-icons/out/raw-wif-android';
const RAW_IOS = '/Users/thomasgorisse/Projects/ThomasGorisse/profile-private/plans/journee-2026-11-29/wif-ios';
const ICON_DIR =
  '/Users/thomasgorisse/Projects/ThomasGorisse/profile-private/plans/design-system-2026/icons-3d-2026/directions-2026/dir-a-tactile';

const PLAY_DIR = path.join(REPO, 'store/play');
const PLAY_EN_SHOTS = path.join(PLAY_DIR, 'en-US/images/phoneScreenshots');
const FRAMES_OUT = path.join(PLAY_DIR, 'frames/out');
const IOS_OUT = path.join(REPO, 'store/appstore/en-US/images/iphone-6.9');

for (const d of [OUT_REVIEW, PLAY_EN_SHOTS, FRAMES_OUT, IOS_OUT]) {
  fs.mkdirSync(d, { recursive: true });
}

// ---------------------------------------------------------------------------
// 1. Sync Official Icons (Direction A — Tactile Instruments) across Play, Android Launcher, iOS
// ---------------------------------------------------------------------------
function syncIcons() {
  const icon1024 = path.join(ICON_DIR, 'willitfit-1024.png');
  const icon512 = path.join(ICON_DIR, 'willitfit-512.png');
  const adaptiveFg = path.join(ICON_DIR, 'willitfit-adaptive-fg-432.png');

  fs.copyFileSync(icon512, path.join(PLAY_DIR, 'icon-512.png'));
  fs.copyFileSync(icon512, path.join(REPO, 'art/icon-512.png'));
  fs.copyFileSync(
    icon1024,
    path.join(REPO, 'ios/WillItFitApp/Assets.xcassets/AppIcon.appiconset/AppIcon.png')
  );

  // Android Adaptive Icon foreground (432x432 transparent PNG; replace legacy webp so AAPT has one resource)
  const legacyWebp = path.join(REPO, 'app/src/main/res/mipmap-xxxhdpi/ic_launcher_foreground.webp');
  if (fs.existsSync(legacyWebp)) fs.unlinkSync(legacyWebp);
  fs.copyFileSync(
    adaptiveFg,
    path.join(REPO, 'app/src/main/res/mipmap-xxxhdpi/ic_launcher_foreground.png')
  );
  console.log('Synced Play icon-512, Android adaptive foreground PNG, and iOS 1024 AppIcon.');
}

// ---------------------------------------------------------------------------
// 2. Copy for the 6 Google Play Slides across all 6 Localized Graphic Languages
// ---------------------------------------------------------------------------
const ANDROID_SLIDES = [
  {
    id: '1-car-boot-3d',
    index: 1,
    theme: 'wif-light',
    image: path.join(RAW_ANDROID, '14-boot-washer-clean-light.png'),
    cropTopPx: 102,
    cropBottomPx: 44,
  },
  {
    id: '2-room-3d-ar',
    index: 2,
    theme: 'wif-light',
    image: path.join(RAW_ANDROID, '01-debug-home-light.png'),
    cropTopPx: 102,
    cropBottomPx: 44,
  },
  {
    id: '3-doorway-3d',
    index: 3,
    theme: 'wif-light',
    image: path.join(RAW_ANDROID, '02-door-sofa-light.png'),
    cropTopPx: 102,
    cropBottomPx: 44,
  },
  {
    id: '4-hallway-turn',
    index: 4,
    theme: 'wif-light',
    image: path.join(RAW_ANDROID, '12-hall-light.png'),
    cropTopPx: 102,
    cropBottomPx: 44,
  },
  {
    id: '5-lift-cabin-3d',
    index: 5,
    theme: 'wif-light',
    image: path.join(RAW_ANDROID, '13-lift-fridge-light.png'),
    cropTopPx: 102,
    cropBottomPx: 44,
  },
  {
    id: '6-dark-mode-offline',
    index: 6,
    theme: 'wif-dark',
    image: path.join(RAW_ANDROID, '11-home-sofa-dark.png'),
    cropTopPx: 102,
    cropBottomPx: 44,
  },
];

const PLAY_COPY = {
  'en-US': [
    {
      kicker: '20+ REAL CAR BOOTS',
      badge: 'FREE · OFFLINE',
      headline: 'Will it fit\nin your <em>car boot?</em>',
      subline: 'Real estate & SUV dimensions with tailgate clearance.',
    },
    {
      kicker: 'TRUE 1:1 SCALE IN 3D & AR',
      headline: 'See real sizes\nin your <em>room.</em>',
      subline: 'Enter width, depth & height, then place it in AR.',
    },
    {
      kicker: 'DOORWAY CLEARANCE',
      headline: 'Check the door\nbefore you <em>lift.</em>',
      subline: 'Instant pass/fail math, straight through the opening.',
    },
    {
      kicker: '90° HALLWAY TURN',
      headline: 'Know if it makes\nthe <em>corner.</em>',
      subline: 'Wall-to-wall clearance checked before moving day.',
    },
    {
      kicker: 'LIFT OR STAIRS',
      headline: 'Door and cabin\nchecked in <em>3D.</em>',
      subline: 'See exact spare margin upright or rotated.',
    },
    {
      kicker: 'ZERO ADS · NO ACCOUNT',
      badge: 'DARK MODE',
      headline: 'Day or night,\n<em>ready offline.</em>',
      subline: 'Works in basements, garages and furniture stores.',
    },
  ],
  'fr-FR': [
    {
      kicker: '20+ COFFRES RÉELS',
      badge: 'GRATUIT · HORS LIGNE',
      headline: 'Ça rentre dans\nvotre <em>coffre ?</em>',
      subline: 'Dimensions réelles de breaks et SUV, hayon compris.',
    },
    {
      kicker: 'ÉCHELLE 1:1 EN 3D & AR',
      headline: 'Voyez la vraie taille\ndans votre <em>pièce.</em>',
      subline: 'Saisissez largeur, profondeur et hauteur, puis testez en AR.',
    },
    {
      kicker: 'PASSAGE DE PORTE',
      headline: 'Vérifiez la porte\navant de <em>porter.</em>',
      subline: 'Verdict immédiat, tout droit dans l’ouverture.',
    },
    {
      kicker: 'VIRAGE À 90°',
      headline: 'Ça passe le\n<em>couloir ?</em>',
      subline: 'Marge mur à mur calculée avant le déménagement.',
    },
    {
      kicker: 'ASCENSEUR OU ESCALIER',
      headline: 'Porte et cabine\nvérifiées en <em>3D.</em>',
      subline: 'Marge exacte debout ou tourné dans la cabine.',
    },
    {
      kicker: 'SANS PUB · SANS COMPTE',
      badge: 'MODE SOMBRE',
      headline: 'Jour et nuit,\n<em>100 % hors ligne.</em>',
      subline: 'Fonctionne au garage, en cave ou en magasin.',
    },
  ],
  'de-DE': [
    {
      kicker: '20+ ECHTE KOFFERRÄUME',
      badge: 'KOSTENLOS · OFFLINE',
      headline: 'Passt es in\ndeinen <em>Kofferraum?</em>',
      subline: 'Echte Kombi- & SUV-Maße inklusive Heckklappe.',
    },
    {
      kicker: 'ECHTER 1:1-MASSSTAB',
      headline: 'Sieh die echte Größe\nim <em>Zimmer.</em>',
      subline: 'Breite, Tiefe & Höhe eingeben und in AR prüfen.',
    },
    {
      kicker: 'TÜRPRÜFUNG IN 3D',
      headline: 'Prüf die Tür,\nbevor du <em>trägst.</em>',
      subline: 'Klares Ergebnis für den geraden Durchgang.',
    },
    {
      kicker: '90°-FLURKURVE',
      headline: 'Passt es um\ndie <em>Ecke?</em>',
      subline: 'Wandabstand klar berechnet vor dem Umzug.',
    },
    {
      kicker: 'AUFZUG ODER TREPPE',
      headline: 'Tür und Kabine\nin <em>3D geprüft.</em>',
      subline: 'Exakter Spielraum aufrecht oder gedreht.',
    },
    {
      kicker: 'OHNE WERBUNG · OHNE KONTO',
      badge: 'DARK MODE',
      headline: 'Tag und Nacht,\n<em>immer offline.</em>',
      subline: 'Funktioniert in Tiefgarage, Keller und Möbelhaus.',
    },
  ],
  'es-ES': [
    {
      kicker: '20+ MALETEROS REALES',
      badge: 'GRATIS · SIN CONEXIÓN',
      headline: '¿Cabe en tu\n<em>maletero?</em>',
      subline: 'Medidas reales de familiares y SUV con portón.',
    },
    {
      kicker: 'ESCALA REAL 1:1',
      headline: 'Tamaño real en\ntu <em>habitación.</em>',
      subline: 'Introduce ancho, fondo y alto y míralo en RA.',
    },
    {
      kicker: 'PASO DE PUERTA',
      headline: 'Comprueba la puerta\nantes de <em>cargar.</em>',
      subline: 'Veredicto al instante pasando en línea recta.',
    },
    {
      kicker: 'GIRO DE 90°',
      headline: '¿Pasará por\nel <em>pasillo?</em>',
      subline: 'Holgura de pared a pared antes de la mudanza.',
    },
    {
      kicker: 'ASCENSOR O ESCALERAS',
      headline: 'Puerta y cabina\nen <em>3D real.</em>',
      subline: 'Margen exacto de pie o girado en cabina.',
    },
    {
      kicker: 'SIN ANUNCIOS · SIN CUENTA',
      badge: 'MODO OSCURO',
      headline: 'De día o noche,\n<em>sin conexión.</em>',
      subline: 'Funciona en garajes, trasteros y tiendas.',
    },
  ],
  'it-IT': [
    {
      kicker: '20+ BAGAGLIAI REALI',
      badge: 'GRATIS · OFFLINE',
      headline: 'Ci sta nel tuo\n<em>bagagliaio?</em>',
      subline: 'Misure reali di station wagon e SUV con portellone.',
    },
    {
      kicker: 'SCALA REALE 1:1',
      headline: 'Misura reale nella\ntua <em>stanza.</em>',
      subline: 'Inserisci le dimensioni e guardalo in AR.',
    },
    {
      kicker: 'PASSAGGIO PORTA',
      headline: 'Controlla la porta\nprima di <em>spostare.</em>',
      subline: 'Verdetto immediato dritto attraverso il telaio.',
    },
    {
      kicker: 'CURVA A 90°',
      headline: 'Riesce a girare\nnel <em>corridoio?</em>',
      subline: 'Margine da parete a parete prima del trasloco.',
    },
    {
      kicker: 'ASCENSORE O SCALE',
      headline: 'Porta e cabina\nverificate in <em>3D.</em>',
      subline: 'Margine esatto in piedi o ruotato in cabina.',
    },
    {
      kicker: 'ZERO PUBBLICITÀ · ZERO ACCOUNT',
      badge: 'MODALITÀ SCURA',
      headline: 'Giorno e notte,\n<em>sempre offline.</em>',
      subline: 'Funziona in garage, cantina e negozio.',
    },
  ],
  'pt-BR': [
    {
      kicker: '20+ PORTA-MALAS REAIS',
      badge: 'GRÁTIS · OFFLINE',
      headline: 'Cabe no seu\n<em>porta-malas?</em>',
      subline: 'Dimensões reais de SUVs e peruas com tampa.',
    },
    {
      kicker: 'ESCALA REAL 1:1',
      headline: 'Tamanho real no\nseu <em>ambiente.</em>',
      subline: 'Digite largura, profundidade e altura e veja em RA.',
    },
    {
      kicker: 'PASSAGEM DE PORTA',
      headline: 'Confira a porta\nantes de <em>carregar.</em>',
      subline: 'Veredicto imediato passando reto pelo vão.',
    },
    {
      kicker: 'CURVA DE 90°',
      headline: 'Passa na curva\ndo <em>corredor?</em>',
      subline: 'Folga de parede a parede antes da mudança.',
    },
    {
      kicker: 'ELEVADOR OU ESCADA',
      headline: 'Porta e cabine\nem <em>3D real.</em>',
      subline: 'Margem exata em pé ou girado na cabine.',
    },
    {
      kicker: 'SEM ANÚNCIOS · SEM CONTA',
      badge: 'MODO ESCURO',
      headline: 'Dia e noite,\n<em>100% offline.</em>',
      subline: 'Funciona em garagens, lojas e mudanças.',
    },
  ],
};

// ---------------------------------------------------------------------------
// 3. iOS App Store 6.9" Slides (1320x2868) from REAL RealityKit captures
// ---------------------------------------------------------------------------
const IOS_SLIDES = [
  {
    file: '01-car-boot-3d.png',
    theme: 'wif-light',
    kicker: '20+ REAL CAR BOOTS',
    badge: 'FREE · OFFLINE',
    headline: 'Will it fit\nin your <em>car boot?</em>',
    subline: 'Real Peugeot, Škoda & SUV dimensions in RealityKit 3D.',
    image: path.join(RAW_IOS, 'light-boot-bike-ESTATE.png'),
    cropTopPx: 146,
    cropBottomPx: 36,
  },
  {
    file: '02-doorway-3d.png',
    theme: 'wif-light',
    kicker: 'DOORWAY CHECK',
    headline: 'Check the door\nbefore you <em>lift.</em>',
    subline: 'Instant pass/fail math with real 3D furniture & AR ruler.',
    image: path.join(RAW_IOS, 'light-door-sofa3.png'),
    cropTopPx: 146,
    cropBottomPx: 36,
  },
  {
    file: '03-hallway-turn.png',
    theme: 'wif-light',
    kicker: '90° HALLWAY TURN',
    headline: 'Know if it makes\nthe <em>corner.</em>',
    subline: 'Exact wall-to-wall & ceiling margin before moving day.',
    image: path.join(RAW_IOS, 'light-hall-wardrobe.png'),
    cropTopPx: 146,
    cropBottomPx: 36,
  },
  {
    file: '04-lift-cabin-3d.png',
    theme: 'wif-light',
    kicker: 'LIFT OR STAIRS',
    headline: 'Door and cabin\nchecked in <em>3D.</em>',
    subline: 'Test upright or rotated clearance inside the lift cabin.',
    image: path.join(RAW_IOS, 'light-lift-fridge.png'),
    cropTopPx: 146,
    cropBottomPx: 36,
  },
  {
    file: '05-dark-boot-pass.png',
    theme: 'wif-dark',
    kicker: 'DARK MODE · 100% OFFLINE',
    badge: 'PASS VERDICT',
    headline: 'Clear answers,\neven in <em>dark garages.</em>',
    subline: 'No ads, no account — works offline anywhere.',
    image: path.join(RAW_IOS, 'dark-boot-washer-ESTATE.png'),
    cropTopPx: 146,
    cropBottomPx: 36,
  },
  {
    file: '06-share-verdict.png',
    theme: 'wif-light',
    kicker: '1-TAP SHARE CARD',
    headline: 'Send the verdict\nbefore you <em>buy.</em>',
    subline: 'Share exact dimensions and fit result with seller or partner.',
    image: path.join(RAW_IOS, 'light-share-card.png'),
    cropTopPx: 0,
    cropBottomPx: 0,
  },
];

async function main() {
  syncIcons();
  const icon512Path = path.join(PLAY_DIR, 'icon-512.png');
  const iconUri = toDataUri(icon512Path);

  const browser = await launchStudioBrowser();
  try {
    // Clean old staged Play en-US screenshots so only the 6 fresh slides live there
    for (const f of fs.readdirSync(PLAY_EN_SHOTS)) {
      if (f.endsWith('.png')) fs.unlinkSync(path.join(PLAY_EN_SHOTS, f));
    }

    // 1. Google Play Feature Graphic (1024x500 RGB, NO alpha) from REAL Pixel 4a 3.2.0 captures
    const fgHtml = buildFeatureGraphicHtml({
      themeName: 'wif-light',
      appName: 'Will It Fit',
      kicker: '3D & AR CLEARANCE',
      headline: 'Know before<br/>you <em>lift.</em>',
      subline: 'Doors, car boots, hallways & lifts in real 3D.',
      iconPath: icon512Path,
      heroImagePath: path.join(RAW_ANDROID, '14-boot-washer-clean-light.png'),
      secondaryImagePath: path.join(RAW_ANDROID, '01-debug-home-light.png'),
      heroCropTopPx: 102,
      secondaryCropTopPx: 102,
    });
    const fgPath = path.join(PLAY_DIR, 'feature-graphic.png');
    await renderHtmlToRgbPng(browser, fgHtml, fgPath, 1024, 500);
    fs.copyFileSync(fgPath, path.join(OUT_REVIEW, 'play-feature-graphic.png'));
    console.log('Rendered Play Feature Graphic (1024x500 RGB).');

    // 2. Google Play Phone Screenshots (1080x1920 RGB PNG + localized JPGs in frames/out/<locale>/)
    for (const [locale, copyList] of Object.entries(PLAY_COPY)) {
      const localeJpgDir = path.join(FRAMES_OUT, locale);
      fs.mkdirSync(localeJpgDir, { recursive: true });
      const sheetItems = [];

      for (let i = 0; i < ANDROID_SLIDES.length; i++) {
        const s = ANDROID_SLIDES[i];
        const c = copyList[i];
        const html = buildVerticalSlideHtml({
          width: 1080,
          height: 1920,
          themeName: s.theme,
          kicker: c.kicker,
          headline: c.headline,
          subline: c.subline,
          imagePath: s.image,
          cropTopPx: s.cropTopPx,
          cropBottomPx: s.cropBottomPx,
          brandBadge: c.badge || '',
          iconDataUri: c.badge && i === 0 ? iconUri : '',
        });

        const jpgPath = path.join(localeJpgDir, `${s.index}.jpg`);
        const pngPath =
          locale === 'en-US'
            ? path.join(PLAY_EN_SHOTS, `${s.id}.png`)
            : path.join(OUT_REVIEW, `_tmp-${locale}-${s.index}.png`);

        await renderHtmlToRgbPng(browser, html, pngPath, 1080, 1920, { outJpgPath: jpgPath });
        sheetItems.push({ path: jpgPath, label: `${locale} · #${s.index} ${s.id}`, width: 1080, height: 1920 });
        if (locale !== 'en-US') fs.unlinkSync(pngPath);
      }

      const contactOut = path.join(FRAMES_OUT, `contact-${locale}.png`);
      await renderContactSheet(browser, {
        title: `Will It Fit — Google Play (${locale})`,
        subtitle: '1080×1920 · REAL PIXEL 4a 3.2.0 CAPTURES · ZERO BEZEL · DA COMMUNE VERMILION',
        items: sheetItems,
        outPngPath: contactOut,
        columns: 6,
      });
      if (locale === 'en-US') {
        fs.copyFileSync(contactOut, path.join(OUT_REVIEW, 'contact-play-en-US.png'));
      }
      console.log(`Rendered Play ${locale} (6 slides + contact sheet).`);
    }

    // 3. App Store iOS 6.9" Screenshots (1320x2868 RGB PNG)
    const iosSheetItems = [];
    for (let i = 0; i < IOS_SLIDES.length; i++) {
      const s = IOS_SLIDES[i];
      const html = buildVerticalSlideHtml({
        width: 1320,
        height: 2868,
        themeName: s.theme,
        kicker: s.kicker,
        headline: s.headline,
        subline: s.subline,
        imagePath: s.image,
        cropTopPx: s.cropTopPx,
        cropBottomPx: s.cropBottomPx,
        brandBadge: s.badge || '',
        iconDataUri: s.badge && i === 0 ? iconUri : '',
      });
      const outPath = path.join(IOS_OUT, s.file);
      await renderHtmlToRgbPng(browser, html, outPath, 1320, 2868);
      iosSheetItems.push({ path: outPath, label: `iOS 6.9" · ${s.file}`, width: 1320, height: 2868 });
    }
    const iosContact = path.join(OUT_REVIEW, 'contact-ios-6.9.png');
    await renderContactSheet(browser, {
      title: 'Will It Fit — App Store iOS 6.9" (en-US)',
      subtitle: '1320×2868 RGB · REAL REALITYKIT CAPTURES · ZERO BEZEL · DA COMMUNE VERMILION',
      items: iosSheetItems,
      outPngPath: iosContact,
      columns: 6,
    });
    console.log('Rendered iOS 6.9" pack (6 slides + contact sheet).');
  } finally {
    await browser.close();
  }
}

main().catch((err) => {
  console.error(err);
  process.exit(1);
});
