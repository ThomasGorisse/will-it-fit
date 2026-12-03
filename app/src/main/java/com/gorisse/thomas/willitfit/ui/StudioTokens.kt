package com.gorisse.thomas.willitfit.ui

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.SpringSpec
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
        val Xl: Dp = 32.dp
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
     * Élévation : les cartes en flux sont plates ([None]) et séparées par saut tonal + filet [Hairline].
     * Seules les surfaces flottantes portent une ombre.
     */
    object Elevation {
        val None: Dp = 0.dp
        val Floating: Dp = 6.dp
        val Modal: Dp = 12.dp
        val Hairline: Dp = 1.dp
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

        val Display: TextStyle = display()
        val Title: TextStyle = title()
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

        const val PressScale: Float = 0.97f

        const val SettleDamping: Float = 0.82f
        const val SettleStiffness: Float = 420f
        const val SnappyDamping: Float = 0.90f
        const val SnappyStiffness: Float = 1200f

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

        fun <T> snappy(motionEnabled: Boolean = true): FiniteAnimationSpec<T> =
            if (motionEnabled) spring(SnappyDamping, SnappyStiffness) else snap()

        fun <T> settleSpring(): SpringSpec<T> = spring(SettleDamping, SettleStiffness)
        fun <T> snappySpring(): SpringSpec<T> = spring(SnappyDamping, SnappyStiffness)
    }

    /**
     * Chrome sur flux caméra AR ou scène 3D (indépendant du thème clair/sombre).
     * Double bordure [EdgeInner] + [EdgeOuter] pour garantir ≥ 3:1 de nuit comme sur mur blanc.
     */
    object OverMedia {
        /** Voile strictement confiné à l'inset de la barre d'état. */
        val StatusBarScrim: Color = Color(0x99000000)

        /** Fond fumé des pilules et du dock AR (texte blanc ≥ 12:1 sur mur blanc). */
        val GlassSurface: Color = Color(0xCC121419)

        /** Filet interne 1 dp blanc 36 % (lisible sur scène sombre). */
        val EdgeInner: Color = Color(0x5CFFFFFF)

        /** Halo externe 1 dp noir 75 % (lisible sur mur blanc). */
        val EdgeOuter: Color = Color(0xBF000000)

        val EdgeWidth: Dp = 1.dp
        val Content: Color = Color(0xFFFFFFFF)
        val ContentMuted: Color = Color(0xB8FFFFFF)
    }

    /** Dimensions exactes des 8 composants partagés. */
    object Component {
        // 1. Barre d'action en bas
        val BottomBarHeight: Dp = 64.dp
        val BottomBarPillWidth: Dp = 56.dp
        val BottomBarPillHeight: Dp = 32.dp
        val BottomBarIconSize: Dp = 22.dp

        // 2. Chip de mesure (« 1:1 62 × 54 cm »)
        val MeasureChipHeight: Dp = 32.dp
        val MeasureChipPaddingH: Dp = 12.dp
        val MeasureChipDotSize: Dp = 6.dp

        // 3. Bouton primaire
        val PrimaryButtonHeight: Dp = 52.dp
        val PrimaryButtonPaddingH: Dp = 24.dp
        val PrimaryButtonIconSize: Dp = 18.dp

        // 4. Carte de modèle
        const val ModelCardMediaAspect: Float = 4f / 3f
        val ModelCardRadius: Dp = Radius.Md
        val ModelCardPadding: Dp = Space.Md

        // 5. Feuille modale
        val SheetRadius: Dp = Radius.Lg
        val SheetHandleWidth: Dp = 36.dp
        val SheetHandleHeight: Dp = 4.dp
        val SheetHandleTopMargin: Dp = 10.dp
        const val SheetPeekFraction: Float = 0.36f
        const val SheetExpandedFraction: Float = 0.88f

        // 6. Barre d'outils AR
        val ArDockHeight: Dp = 60.dp
        val ArDockPadding: Dp = 6.dp
        val ArDockRadius: Dp = Radius.Lg
        val ArDockItemSize: Dp = Space.TouchMin
        val ArDockItemRadius: Dp = Radius.inner(Radius.Lg, 6.dp) // 22 dp concentrique
        val ArDockIconSize: Dp = 22.dp
        const val ArDockMaxControls: Int = 4

        // 7. État de chargement 3D
        val LoadingPillHeight: Dp = 36.dp
        val LoadingTrackHeight: Dp = 2.dp

        // 8. Toast
        val ToastMinHeight: Dp = 44.dp
        val ToastMaxWidth: Dp = 360.dp
        val ToastRadius: Dp = Radius.Sm
        val ToastIconSize: Dp = 18.dp
        const val ToastDurationMs: Long = 2500L
        const val ToastErrorDurationMs: Long = 4000L
    }

    /** Cadrage 3D et mise en scène commune (`ASSETS_BAR_2026.md`). */
    object Stage3D {
        const val FovDegrees: Float = 32f
        const val NdcFillMin: Float = 0.75f
        const val NdcFillMax: Float = 0.82f
        const val CameraEntryDistanceFactor: Float = 1.06f
        const val CameraEntryAzimuthDeg: Float = -12f
        const val MaxHeroTriangles: Int = 150_000
        const val MaxPropTriangles: Int = 50_000
        const val MaxGlbSizeMb: Int = 15
    }
}

/**
 * Palette sémantique complète d'une app du studio.
 * Chaque couple texte/fond et accent/sur-accent est vérifié WCAG AA (≥ 5.0:1).
 */
@Immutable
data class StudioColorScheme(
    val background: Color,
    val surface: Color,
    val surfaceHigh: Color,
    val border: Color,
    val text: Color,
    val textSecondary: Color,
    val accent: Color,
    val onAccent: Color,
    val accentOnBg: Color,
    val success: Color,
    val error: Color,
) {
    /** Attention uses the existing secondary ink, with a warning glyph, never the brand. */
    val warning: Color get() = textSecondary

    /** The same three verdict roles on checks, saved passages and shared listings. */
    fun verdictColor(fits: Boolean, tight: Boolean): Color = when {
        !fits -> error
        tight -> warning
        else -> success
    }

    /** A control edge must remain visible against both its fill and its surrounding surface. */
    val controlBorder: BorderStroke get() = BorderStroke(StudioTokens.Elevation.Hairline, textSecondary)

    /** Bordure plate 1 dp pour les cartes en flux. */
    val hairline: BorderStroke get() = BorderStroke(StudioTokens.Elevation.Hairline, border)

    /** Paire inverse neutre : un choix sélectionné ne prend jamais la couleur de marque. */
    val inverseSurface: Color get() = text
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
     * StudioPrimaryButton alone owns the brand fill/ink pair. Selection keeps its inverse pair.
     */
    fun toMaterialColorScheme(isDark: Boolean): ColorScheme = if (isDark) {
        darkColorScheme(
            primary = text,
            onPrimary = surface,
            primaryContainer = surfaceHigh,
            onPrimaryContainer = text,
            secondary = textSecondary,
            onSecondary = background,
            secondaryContainer = surfaceHigh,
            onSecondaryContainer = text,
            tertiary = textSecondary,
            onTertiary = background,
            background = background,
            onBackground = text,
            surface = background,
            onSurface = text,
            inverseSurface = inverseSurface,
            inverseOnSurface = inverseOnSurface,
            surfaceVariant = surfaceHigh,
            onSurfaceVariant = textSecondary,
            surfaceContainerLowest = background,
            surfaceContainerLow = surface,
            surfaceContainer = surface,
            surfaceContainerHigh = surfaceHigh,
            surfaceContainerHighest = surfaceHigh,
            outline = border,
            outlineVariant = border,
            error = error,
            onError = background,
            scrim = Color.Black,
        )
    } else {
        lightColorScheme(
            primary = text,
            onPrimary = surface,
            primaryContainer = surfaceHigh,
            onPrimaryContainer = text,
            secondary = textSecondary,
            onSecondary = surface,
            secondaryContainer = surfaceHigh,
            onSecondaryContainer = text,
            tertiary = textSecondary,
            onTertiary = surface,
            background = background,
            onBackground = text,
            surface = background,
            onSurface = text,
            inverseSurface = inverseSurface,
            inverseOnSurface = inverseOnSurface,
            surfaceVariant = surfaceHigh,
            onSurfaceVariant = textSecondary,
            surfaceContainerLowest = surface,
            surfaceContainerLow = background,
            surfaceContainer = surface,
            surfaceContainerHigh = surfaceHigh,
            surfaceContainerHighest = surfaceHigh,
            outline = border,
            outlineVariant = border,
            error = error,
            onError = Color.White,
            scrim = Color.Black,
        )
    }
}

/**
 * Palette Will It Fit — Matière : Warm Stone / Vermilion (polarité par défaut : Clair).
 * Correction QG du 29/11 : l'accent de Will It Fit est le vermillon de `Palette2026` (#71, fiche
 * Play 3.2.0), pas le teal de la DA d'origine. Depuis le 04/12, c'est le `brand-wif` du hub (design/DESIGN.md) : CTA `#C64220` (blanc dessus 5,0:1),
 * le même pour le graphisme et le grand texte. Sombre : basalte chaud, accent `#E5714F`.
 * Le succès reste en Emerald, et seulement pour « ça passe ».
 */
@Immutable
object WifPalette {
    const val DefaultIsDark: Boolean = false

    val Dark: StudioColorScheme = StudioColorScheme(
        background = Color(0xFF131210),
        surface = Color(0xFF1E1C19),
        surfaceHigh = Color(0xFF2B2824),
        border = Color(0xFF3E3A34),
        text = Color(0xFFF3F0EA),
        textSecondary = Color(0xFFAEA89E),
        accent = Color(0xFFE5714F), // brand-wif (hub), 6,2:1 avec onAccent
        onAccent = Color(0xFF1C0A02),
        accentOnBg = Color(0xFFE5714F), // brand-wif-text (hub), 4,75:1 sur surfaceHigh, 6,1:1 sur le fond
        success = Color(0xFF34D399), // Emerald 400
        error = Color(0xFFF87171),
    )

    val Light: StudioColorScheme = StudioColorScheme(
        background = Color(0xFFF4F3EF), // Palette2026.WarmStone
        surface = Color(0xFFFDFCFA),
        surfaceHigh = Color(0xFFE7E2D8),
        border = Color(0xFFD1CBC0),
        text = Color(0xFF191816),
        textSecondary = Color(0xFF55524B),
        accent = Color(0xFFC64220), // brand-wif (hub), blanc dessus 5,0:1
        onAccent = Color(0xFFFFFFFF),
        accentOnBg = Color(0xFFA8361A), // brand-wif-text (hub), 5,1:1 sur surfaceHigh
        success = Color(0xFF047857), // Emerald 700
        error = Color(0xFFB91C1C),
    )

    /** La couleur de marque du hub (`brand-wif`, le fond de l'icône), pour le graphisme et le grand texte. */
    val Vermilion: Color = Color(0xFFC64220)

    fun forTheme(isDark: Boolean): StudioColorScheme = if (isDark) Dark else Light
}
