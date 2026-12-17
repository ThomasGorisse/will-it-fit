package com.gorisse.thomas.willitfit.ui

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.TweenSpec
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.coerceAtLeast
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp

/**
 * Socle de tokens partagé entre ARMV, Will It Fit et SceneView Demo (copie WIF : seule [WifPalette]).
 * Source : profile-private `plans/design-system-2026/da-commune/Tokens.kt` (29/11/2026).
 *
 * Aucune dépendance externe hors Jetpack Compose (UI, Animation, Foundation, Material 3).
 * Toutes les valeurs correspondent 1:1 à `DA_COMMUNE.md`.
 */
@Immutable
object StudioTokens {

    /** Grille stricte multiple de 4 dp. */
    object Space {
        val Xs: Dp = 4.dp
        val Sm: Dp = 8.dp
        val Md: Dp = 12.dp
        val Gutter: Dp = 16.dp
        val Lg: Dp = 24.dp
        val TouchMin: Dp = 48.dp
    }

    /** Quatre rayons + Pill, avec calcul concentrique pour les formes imbriquées. */
    object Radius {
        val Xs: Dp = 8.dp
        val Sm: Dp = 12.dp
        val Md: Dp = 20.dp
        val Lg: Dp = 28.dp
        val Pill: Dp = 9999.dp

        /** Rayon concentrique d'un élément placé avec un [padding] dans un conteneur de rayon [outer]. */
        fun inner(outer: Dp, padding: Dp): Dp = (outer - padding).coerceAtLeast(4.dp)
    }

    /** Formes prêtes à l'emploi et mapping Material 3. */
    object Shape {
        val Xs: RoundedCornerShape = RoundedCornerShape(Radius.Xs)
        val Sm: RoundedCornerShape = RoundedCornerShape(Radius.Sm)
        val Md: RoundedCornerShape = RoundedCornerShape(Radius.Md)
        val Lg: RoundedCornerShape = RoundedCornerShape(Radius.Lg)
        val Pill: RoundedCornerShape = RoundedCornerShape(percent = 50)

        fun top(radius: Dp = Radius.Lg): RoundedCornerShape =
            RoundedCornerShape(topStart = radius, topEnd = radius)

        fun materialShapes(): Shapes = Shapes(
            extraSmall = Xs,
            small = Sm,
            medium = Md,
            large = Lg,
            extraLarge = Lg,
        )
    }

    /**
     * Élévation : les cartes en flux sont plates et séparées par saut tonal + filet [Hairline].
     * Seules les surfaces flottantes portent une ombre.
     */
    object Elevation {
        val Floating: Dp = 6.dp
        val Modal: Dp = 12.dp
        val Hairline: Dp = 1.dp
        val UsefulOutline: Dp = 1.5.dp
        val SelectedBorder: Dp = 2.dp
    }

    /**
     * Échelle typographique à 6 rôles.
     * Passer les [FontFamily] `Inter` et `JetBrainsMono` de l'app à [materialTypography] ;
     * les valeurs par défaut (`SansSerif` / `Monospace`) permettent la compilation autonome.
     */
    object Type {
        const val TabularNumerals: String = "tnum"

        fun display(sans: FontFamily = FontFamily.SansSerif): TextStyle = TextStyle(
            fontFamily = sans,
            fontWeight = FontWeight.SemiBold,
            fontSize = 28.sp,
            lineHeight = 34.sp,
            letterSpacing = (-0.02).em,
        )

        fun title(sans: FontFamily = FontFamily.SansSerif): TextStyle = TextStyle(
            fontFamily = sans,
            fontWeight = FontWeight.SemiBold,
            fontSize = 20.sp,
            lineHeight = 26.sp,
            letterSpacing = (-0.015).em,
        )

        fun card(sans: FontFamily = FontFamily.SansSerif): TextStyle = TextStyle(
            fontFamily = sans,
            fontWeight = FontWeight.SemiBold,
            fontSize = 16.sp,
            lineHeight = 22.sp,
            letterSpacing = 0.em,
        )

        fun body(sans: FontFamily = FontFamily.SansSerif): TextStyle = TextStyle(
            fontFamily = sans,
            fontWeight = FontWeight.Normal,
            fontSize = 14.sp,
            lineHeight = 20.sp,
            letterSpacing = 0.em,
        )

        fun label(sans: FontFamily = FontFamily.SansSerif): TextStyle = TextStyle(
            fontFamily = sans,
            fontWeight = FontWeight.Medium,
            fontSize = 13.sp,
            lineHeight = 18.sp,
            letterSpacing = 0.em,
        )

        fun metricMono(mono: FontFamily = FontFamily.Monospace): TextStyle = TextStyle(
            fontFamily = mono,
            fontWeight = FontWeight.Medium,
            fontSize = 12.sp,
            lineHeight = 16.sp,
            letterSpacing = 0.02.em,
            fontFeatureSettings = TabularNumerals,
        )

        val Card: TextStyle = card()
        val Body: TextStyle = body()
        val Label: TextStyle = label()
        val MetricMono: TextStyle = metricMono()

        fun materialTypography(
            sans: FontFamily = FontFamily.SansSerif,
            mono: FontFamily = FontFamily.Monospace,
        ): Typography {
            val d = display(sans)
            val t = title(sans)
            val c = card(sans)
            val b = body(sans)
            val l = label(sans)
            val m = metricMono(mono)
            return Typography(
                displayLarge = d,
                displayMedium = d,
                displaySmall = d,
                headlineLarge = t,
                headlineMedium = t,
                headlineSmall = t,
                titleLarge = t,
                titleMedium = c,
                titleSmall = c,
                bodyLarge = b,
                bodyMedium = b,
                bodySmall = l,
                labelLarge = c,
                labelMedium = l,
                labelSmall = m,
            )
        }
    }

    /**
     * Motion unifiée : ressorts pour le spatial (interruptibles au doigt), tweens pour alpha/couleur.
     * Zéro overshoot. Passer `motionEnabled = false` pour `reduce-motion` / QA → [snap].
     */
    object Motion {
        const val FastMs: Int = 150
        const val StandardMs: Int = 240
        const val EnterMs: Int = 300
        const val ExitMs: Int = 180
        const val CameraMs: Int = 550

        const val SettleDamping: Float = 0.82f
        const val SettleStiffness: Float = 420f

        val EaseStandard: CubicBezierEasing = CubicBezierEasing(0.20f, 0.00f, 0.00f, 1.00f)
        val EaseEnter: CubicBezierEasing = CubicBezierEasing(0.05f, 0.70f, 0.10f, 1.00f)
        val EaseExit: CubicBezierEasing = CubicBezierEasing(0.30f, 0.00f, 0.80f, 0.15f)

        fun <T> fast(motionEnabled: Boolean = true): FiniteAnimationSpec<T> =
            if (motionEnabled) tween(FastMs, easing = EaseStandard) else snap()

        fun <T> standard(motionEnabled: Boolean = true): FiniteAnimationSpec<T> =
            if (motionEnabled) tween(StandardMs, easing = EaseStandard) else snap()

        fun <T> enter(motionEnabled: Boolean = true): FiniteAnimationSpec<T> =
            if (motionEnabled) tween(EnterMs, easing = EaseEnter) else snap()

        fun <T> exit(motionEnabled: Boolean = true): FiniteAnimationSpec<T> =
            if (motionEnabled) tween(ExitMs, easing = EaseExit) else snap()

        fun <T> camera(motionEnabled: Boolean = true): TweenSpec<T> =
            tween(if (motionEnabled) CameraMs else 0, easing = EaseEnter)

        fun <T> settle(motionEnabled: Boolean = true): FiniteAnimationSpec<T> =
            if (motionEnabled) spring(SettleDamping, SettleStiffness) else snap()
    }

    /**
     * Chrome sur flux caméra AR ou scène 3D (indépendant du thème clair/sombre).
     * Double bordure [EdgeInner] + [EdgeOuter] pour garantir ≥ 3:1 de nuit comme sur mur blanc.
     */
    object OverMedia {
        /** Voile strictement confiné à l'inset de la barre d'état. */
        val StatusBarScrim: Color = Color(0x99000000)

        /** Filet interne 1 dp blanc 36 % (lisible sur scène sombre). */
        val EdgeInner: Color = Color(0x5CFFFFFF)

        /** Halo externe 1 dp noir 75 % (lisible sur mur blanc). */
        val EdgeOuter: Color = Color(0xBF000000)

        val EdgeWidth: Dp = 1.dp
        val Content: Color = Color(0xFFFFFFFF)
        val ContentMuted: Color = Color(0xB8FFFFFF)
    }

    /** Dimensions exactes des composants partagés. */
    object Component {
        // Chip de mesure (« 1:1 62 × 54 cm »)
        val MeasureChipHeight: Dp = 32.dp
        val MeasureChipPaddingH: Dp = 12.dp
        val MeasureChipDotSize: Dp = 6.dp

        // Bouton primaire
        val PrimaryButtonHeight: Dp = 52.dp
        val PrimaryButtonPaddingH: Dp = 24.dp
        val PrimaryButtonIconSize: Dp = 18.dp

        // Feuille modale
        val SheetRadius: Dp = Radius.Lg
        val SheetHandleWidth: Dp = 36.dp
        val SheetHandleHeight: Dp = 4.dp
        val SheetHandleTopMargin: Dp = 10.dp

        // Barre d'outils AR
        val ArDockHeight: Dp = 60.dp
        val ArDockPadding: Dp = 6.dp
        val ArDockRadius: Dp = Radius.Lg
        val ArDockItemSize: Dp = Space.TouchMin
        val ArDockItemRadius: Dp = Radius.inner(Radius.Lg, 6.dp) // 22 dp concentrique
        val ArDockIconSize: Dp = 22.dp
    }
}

/**
 * Palette sémantique complète d'une app du studio.
 * Chaque couple texte/fond et accent/sur-accent est vérifié WCAG AA (≥ 5.0:1).
 */
@Immutable
data class StudioColorScheme(
    val canvas: Color,
    val surface: Color,
    val surfaceHigh: Color,
    val surfaceHighest: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textMuted: Color,
    val borderField: Color,
    val borderStrong: Color,
    val borderSubtle: Color,
    val accent: Color,
    val onAccent: Color,
    val accentOnBg: Color,
    val brandContainer: Color,
    val onBrandContainer: Color,
    val success: Color,
    val okContainer: Color,
    val onOkContainer: Color,
    val estContainer: Color,
    val estBorder: Color,
    val onEstContainer: Color,
    val error: Color,
) {
    /** Compatibility aliases for existing call sites. */
    val background: Color get() = canvas
    val text: Color get() = textPrimary
    val border: Color get() = borderSubtle

    /** Attention uses the existing secondary ink, with a warning glyph, never the brand. */
    val warning: Color get() = textSecondary

    /** The same three verdict roles on checks, saved passages and shared listings. */
    fun verdictColor(fits: Boolean, tight: Boolean): Color = when {
        !fits -> error
        tight -> warning
        else -> success
    }

    /** Useful control outline (1.5 dp, >= 3:1 WCAG 1.4.11) on inactive fields, segments and buttons. */
    val outlineUseful: BorderStroke get() = BorderStroke(StudioTokens.Elevation.UsefulOutline, borderField)

    /** Purely decorative 1 dp divider/hairline for cards and separators. */
    val outlineDecorative: BorderStroke get() = BorderStroke(StudioTokens.Elevation.Hairline, borderSubtle)

    /** A control edge must remain visible against both its fill and its surrounding surface. */
    val controlBorder: BorderStroke get() = outlineUseful

    /** Bordure plate 1 dp pour les cartes en flux. */
    val hairline: BorderStroke get() = outlineDecorative

    /** Paire inverse neutre : un choix sélectionné ne prend jamais la couleur de marque. */
    val inverseSurface: Color get() = textPrimary
    val inverseOnSurface: Color get() = surface

    /** Bordure d'état sélectionné 2 dp, contrastée avec la surface non sélectionnée. */
    val selectedBorder: BorderStroke get() = BorderStroke(StudioTokens.Elevation.SelectedBorder, inverseSurface)

    /** Indicateur actif uniquement, jamais le fond de tout un élément de navigation. */
    val navActivePill: Color get() = inverseSurface

    /** État désactivé lisible (≥ 6.0:1 sur [surfaceHigh]). */
    val disabledContainer: Color get() = surfaceHigh
    val disabledContent: Color get() = textSecondary

    /**
     * Material defaults are neutral: text links, focused fields and progress are not brand actions.
     * Shared brand components ([StudioPrimaryButton], [FindCarEntryCard]) alone own terracotta.
     * Selection keeps its inverse pair.
     */
    fun toMaterialColorScheme(isDark: Boolean): ColorScheme = if (isDark) {
        darkColorScheme(
            primary = textPrimary,
            onPrimary = surface,
            primaryContainer = surfaceHigh,
            onPrimaryContainer = textPrimary,
            secondary = textSecondary,
            onSecondary = canvas,
            secondaryContainer = surfaceHigh,
            onSecondaryContainer = textPrimary,
            tertiary = textSecondary,
            onTertiary = canvas,
            background = canvas,
            onBackground = textPrimary,
            surface = canvas,
            onSurface = textPrimary,
            inverseSurface = inverseSurface,
            inverseOnSurface = inverseOnSurface,
            surfaceVariant = surfaceHigh,
            onSurfaceVariant = textSecondary,
            surfaceContainerLowest = canvas,
            surfaceContainerLow = surface,
            surfaceContainer = surface,
            surfaceContainerHigh = surfaceHigh,
            surfaceContainerHighest = surfaceHighest,
            outline = borderField,
            outlineVariant = borderSubtle,
            error = error,
            onError = canvas,
            scrim = Color.Black,
        )
    } else {
        lightColorScheme(
            primary = textPrimary,
            onPrimary = surface,
            primaryContainer = surfaceHigh,
            onPrimaryContainer = textPrimary,
            secondary = textSecondary,
            onSecondary = surface,
            secondaryContainer = surfaceHigh,
            onSecondaryContainer = textPrimary,
            tertiary = textSecondary,
            onTertiary = surface,
            background = canvas,
            onBackground = textPrimary,
            surface = canvas,
            onSurface = textPrimary,
            inverseSurface = inverseSurface,
            inverseOnSurface = inverseOnSurface,
            surfaceVariant = surfaceHigh,
            onSurfaceVariant = textSecondary,
            surfaceContainerLowest = surface,
            surfaceContainerLow = canvas,
            surfaceContainer = surface,
            surfaceContainerHigh = surfaceHigh,
            surfaceContainerHighest = surfaceHighest,
            outline = borderField,
            outlineVariant = borderSubtle,
            error = error,
            onError = Color.White,
            scrim = Color.Black,
        )
    }
}

/**
 * Palette Will It Fit — Matière : Papier studio chaud / Obsidienne chaude + Terracotta.
 * Marque inchangée (`#C64220` en clair, `#E5714F` en sombre), contours utiles >= 3:1 (`borderField`)
 * séparés des filets décoratifs (`borderSubtle`). Le succès reste en Émeraude.
 */
@Immutable
object WifPalette {
    val Dark: StudioColorScheme = StudioColorScheme(
        canvas = Color(0xFF0A0808),
        surface = Color(0xFF161212),
        surfaceHigh = Color(0xFF201A19),
        surfaceHighest = Color(0xFF2B2322),
        textPrimary = Color(0xFFF5EFEA),
        textSecondary = Color(0xFFBEB5AE),
        textMuted = Color(0xFF9C928B),
        borderField = Color(0xFF786E68), // 3.74:1 / surface, 3.46:1 / surfaceHigh (WCAG 1.4.11)
        borderStrong = Color(0xFF968B83),
        borderSubtle = Color(0xFF2E2625), // purely decorative
        accent = Color(0xFFE5714F), // brand terracotta, 6.03:1 / surface
        onAccent = Color(0xFF140907), // 6.35:1 / accent
        accentOnBg = Color(0xFFE5714F), // 5.56:1 / surfaceHigh
        brandContainer = Color(0xFF3A1B13),
        onBrandContainer = Color(0xFFFFB59E), // 9.18:1 / brandContainer
        success = Color(0xFF34D399), // Emerald DA
        okContainer = Color(0xFF0E2920),
        onOkContainer = Color(0xFF6EE7B7), // 10.15:1 / okContainer
        estContainer = Color(0xFF2D2212),
        estBorder = Color(0xFFD99B26), // 7.67:1 / surface
        onEstContainer = Color(0xFFFCD34D), // 10.80:1 / estContainer
        error = Color(0xFFF87171),
    )

    val Light: StudioColorScheme = StudioColorScheme(
        canvas = Color(0xFFF7F3EE),
        surface = Color(0xFFFFFFFF),
        surfaceHigh = Color(0xFFF5F0EB),
        surfaceHighest = Color(0xFFEAE2DA),
        textPrimary = Color(0xFF1A1614),
        textSecondary = Color(0xFF57504B),
        textMuted = Color(0xFF6B635D),
        borderField = Color(0xFF827973), // 4.26:1 / surface, 3.76:1 / surfaceHigh (WCAG 1.4.11)
        borderStrong = Color(0xFF5E5752),
        borderSubtle = Color(0xFFE4DCD4), // purely decorative
        accent = Color(0xFFC64220), // brand terracotta, 5.00:1 / white
        onAccent = Color(0xFFFFFFFF), // 5.00:1 / accent
        accentOnBg = Color(0xFFB33716), // 5.34:1 / surfaceHigh
        brandContainer = Color(0xFFFDECE6),
        onBrandContainer = Color(0xFF8C2A10), // 7.47:1 / brandContainer
        success = Color(0xFF0A7B55), // Emerald AA light (5.28:1 / white)
        okContainer = Color(0xFFE4F7EE),
        onOkContainer = Color(0xFF06573C), // 7.73:1 / okContainer
        estContainer = Color(0xFFFEF3D9),
        estBorder = Color(0xFF9A5B00), // 5.43:1 / surface
        onEstContainer = Color(0xFF704200), // 7.71:1 / estContainer
        error = Color(0xFFB91C1C),
    )

    fun forTheme(isDark: Boolean): StudioColorScheme = if (isDark) Dark else Light
}
