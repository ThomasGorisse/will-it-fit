package com.gorisse.thomas.willitfit.ui

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FiniteAnimationSpec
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp

@Immutable
object StudioTokens {

    object Space {
        val Xs = 4.dp
        val Sm = 8.dp
        val Md = 12.dp
        val Gutter = 16.dp
        val TouchMin = 48.dp
    }

    private val LargeRadius = 28.dp

    object Shape {
        val Xs = RoundedCornerShape(8.dp)
        val Sm = RoundedCornerShape(12.dp)
        val Md = RoundedCornerShape(20.dp)
        val Lg = RoundedCornerShape(LargeRadius)
        val Pill = RoundedCornerShape(percent = 50)

        val Top = RoundedCornerShape(topStart = LargeRadius, topEnd = LargeRadius)

        val Material = Shapes(
            extraSmall = Xs,
            small = Sm,
            medium = Md,
            large = Lg,
            extraLarge = Lg,
        )
    }

    /** Only floating controls and sheets cast shadows. */
    object Elevation {
        val Floating = 6.dp
        val Modal = 12.dp
        val Hairline = 1.dp
        val UsefulOutline = 1.5.dp
        val SelectedBorder = 2.dp
    }

    object Type {
        private fun sans(size: Int, line: Int, weight: FontWeight, tracking: Double = 0.0) = TextStyle(
            fontFamily = FontFamily.SansSerif,
            fontWeight = weight,
            fontSize = size.sp,
            lineHeight = line.sp,
            letterSpacing = tracking.em,
        )

        val Card = sans(16, 22, FontWeight.SemiBold)
        val Body = sans(14, 20, FontWeight.Normal)
        val Label = sans(13, 18, FontWeight.Medium)
        val MetricMono = TextStyle(
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Medium,
            fontSize = 12.sp,
            lineHeight = 16.sp,
            letterSpacing = 0.02.em,
            fontFeatureSettings = "tnum",
        )

        // Tabular figures keep the text still as a measurement changes.
        private fun TextStyle.tabular() = copy(fontFeatureSettings = "tnum")

        val Material = run {
            val display = sans(28, 34, FontWeight.SemiBold, -0.02).tabular()
            val title = sans(20, 26, FontWeight.SemiBold, -0.015).tabular()
            val card = Card.tabular()
            val body = Body.tabular()
            val label = Label.tabular()
            Typography(
                displayLarge = display, displayMedium = display, displaySmall = display,
                headlineLarge = title, headlineMedium = title, headlineSmall = title,
                titleLarge = title, titleMedium = card, titleSmall = card,
                bodyLarge = body, bodyMedium = body, bodySmall = label,
                labelLarge = card, labelMedium = label, labelSmall = MetricMono,
            )
        }
    }

    /** Camera coaching can skip motion without skipping a state. */
    object Motion {
        const val FastMs: Int = 150
        const val StandardMs: Int = 240
        const val EnterMs: Int = 300
        const val ExitMs: Int = 180

        const val SettleDamping: Float = 0.82f
        const val SettleStiffness: Float = 420f

        val EaseStandard = CubicBezierEasing(0.20f, 0.00f, 0.00f, 1.00f)
        val EaseEnter = CubicBezierEasing(0.05f, 0.70f, 0.10f, 1.00f)
        val EaseExit = CubicBezierEasing(0.30f, 0.00f, 0.80f, 0.15f)

        fun <T> fast(motionEnabled: Boolean = true): FiniteAnimationSpec<T> =
            if (motionEnabled) tween(FastMs, easing = EaseStandard) else snap()

        fun <T> standard(motionEnabled: Boolean = true): FiniteAnimationSpec<T> =
            if (motionEnabled) tween(StandardMs, easing = EaseStandard) else snap()

        fun <T> enter(motionEnabled: Boolean = true): FiniteAnimationSpec<T> =
            if (motionEnabled) tween(EnterMs, easing = EaseEnter) else snap()

        fun <T> exit(motionEnabled: Boolean = true): FiniteAnimationSpec<T> =
            if (motionEnabled) tween(ExitMs, easing = EaseExit) else snap()

        fun <T> settle(motionEnabled: Boolean = true): FiniteAnimationSpec<T> =
            if (motionEnabled) spring(SettleDamping, SettleStiffness) else snap()
    }

    /** A light inner edge and a dark outer edge work over both bright and dark camera frames. */
    object OverMedia {
        val StatusBarScrim = Color(0x99000000)
        val EdgeInner = Color(0x5CFFFFFF)
        val EdgeOuter = Color(0xBF000000)
        val EdgeWidth = 1.dp
        val Content = Color(0xFFFFFFFF)
        val ContentMuted = Color(0xB8FFFFFF)
    }

    object Component {
        val MeasureChipHeight = 32.dp
        val MeasureChipPaddingH = 12.dp
        val MeasureChipDotSize = 6.dp

        val PrimaryButtonHeight = 52.dp
        val PrimaryButtonPaddingH = 24.dp
        val PrimaryButtonIconSize = 18.dp

        val SheetHandleWidth = 36.dp
        val SheetHandleHeight = 4.dp
        val SheetHandleTopMargin = 10.dp

        val ArDockHeight = 60.dp
        val ArDockPadding = 6.dp
        val ArDockRadius = LargeRadius
        val ArDockItemSize = Space.TouchMin
        val ArDockItemRadius = ArDockRadius - ArDockPadding
        val ArDockIconSize = 22.dp
    }
}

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
    /** Attention uses the existing secondary ink, with a warning glyph, never the brand. */
    val warning: Color get() = textSecondary

    /** The same three verdict roles on checks, saved passages and shared listings. */
    fun verdictColor(fits: Boolean, tight: Boolean): Color = when {
        !fits -> error
        tight -> warning
        else -> success
    }

    /** Badge container and ink for a verdict chip or video overlay card. */
    fun verdictBadgeColors(fits: Boolean, tight: Boolean): Pair<Color, Color> = when {
        !fits -> error.copy(alpha = 0.12f) to error
        tight -> estContainer to onEstContainer
        else -> okContainer to onOkContainer
    }

    /** Useful control outline (1.5 dp, >= 3:1 WCAG 1.4.11) on inactive fields, segments and buttons. */
    val outlineUseful: BorderStroke get() = BorderStroke(StudioTokens.Elevation.UsefulOutline, borderField)

    /** Purely decorative 1 dp divider/hairline for cards and separators. */
    val outlineDecorative: BorderStroke get() = BorderStroke(StudioTokens.Elevation.Hairline, borderSubtle)

    /** Selected controls invert the neutral surface and text colours. */
    val inverseSurface: Color get() = textPrimary
    val inverseOnSurface: Color get() = surface
    val selectedBorder: BorderStroke get() = BorderStroke(StudioTokens.Elevation.SelectedBorder, inverseSurface)

    val disabledContainer: Color get() = surfaceHigh
    val disabledContent: Color get() = textSecondary

    /** Keep Material controls neutral. Primary actions opt into the accent explicitly. */
    fun toMaterialColorScheme(isDark: Boolean): ColorScheme {
        val defaults = if (isDark) darkColorScheme(primary = textPrimary) else lightColorScheme(primary = textPrimary)
        val secondaryInk = if (isDark) canvas else surface
        return defaults.copy(
            onPrimary = surface,
            primaryContainer = surfaceHigh,
            onPrimaryContainer = textPrimary,
            secondary = textSecondary,
            onSecondary = secondaryInk,
            secondaryContainer = surfaceHigh,
            onSecondaryContainer = textPrimary,
            tertiary = textSecondary,
            onTertiary = secondaryInk,
            background = canvas,
            onBackground = textPrimary,
            surface = canvas,
            onSurface = textPrimary,
            inverseSurface = inverseSurface,
            inverseOnSurface = inverseOnSurface,
            surfaceVariant = surfaceHigh,
            onSurfaceVariant = textSecondary,
            surfaceContainerLowest = if (isDark) canvas else surface,
            surfaceContainerLow = if (isDark) surface else canvas,
            surfaceContainer = surface,
            surfaceContainerHigh = surfaceHigh,
            surfaceContainerHighest = surfaceHighest,
            outline = borderField,
            outlineVariant = borderSubtle,
            error = error,
            onError = if (isDark) canvas else Color.White,
            scrim = Color.Black,
        )
    }
}

@Immutable
object WifPalette {
    val Dark = StudioColorScheme(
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
        success = Color(0xFF34D399),
        okContainer = Color(0xFF0E2920),
        onOkContainer = Color(0xFF6EE7B7), // 10.15:1 / okContainer
        estContainer = Color(0xFF2D2212),
        estBorder = Color(0xFFD99B26), // 7.67:1 / surface
        onEstContainer = Color(0xFFFCD34D), // 10.80:1 / estContainer
        error = Color(0xFFF87171),
    )

    val Light = StudioColorScheme(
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
