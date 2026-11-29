package com.gorisse.thomas.willitfit.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/**
 * The studio's shared art direction (`StudioTokens`, `WifPalette`): Warm Stone with one vermilion
 * (CTA #C2410C by day, #FB923C at night), light by default, warm basalt #131210 at night. No teal
 * in the chrome, no cold blue-green, no violet: one accent per app, emerald only for "it fits".
 *
 * The named colours below are the few the 3D stages and the drawn plans need beyond the scheme,
 * all taken from [WifPalette] or warmed to sit with it.
 */
object Palette2026 {
    val WarmStone = WifPalette.Light.background
    /** The brand vermilion, for graphics and large text; buttons take the scheme's accent. */
    val Vermilion = WifPalette.Vermilion
    /** Warm basalt: the night background, and the ink drawn on the light plans. */
    val DeepGraphite = WifPalette.Dark.background
    val EmeraldLight = WifPalette.Light.success
    val EmeraldDark = WifPalette.Dark.success

    // The 3D stage's wall behind the sheet, as a material: the scene's sun and night lamp darken
    // it, so night starts lighter than basalt to land on it (a #26282C wall rendered pitch black).
    val StageLight = Color(0xFFE9E5DC)
    val StageDark = Color(0xFF5E5A54)

    // The object's footprint on the drawn hallway plan: neutral ink, where it was the brand teal.
    val PlanObjectLight = WifPalette.Light.textSecondary
    val PlanObjectDark = Color(0xFF9C968C)
}

/** Semantic colours the charter adds to M3: green for "it goes through", and only that. */
object FitColors {
    @Composable fun success(): Color = StudioTheme.colors.success
}

/** The full studio palette of the current theme, for what M3's roles do not name (hairline, accentOnBg). */
val LocalStudioColors = staticCompositionLocalOf { WifPalette.Light }

object StudioTheme {
    val colors: StudioColorScheme
        @Composable @ReadOnlyComposable get() = LocalStudioColors.current
}

/**
 * Inter is not bundled: the system sans with the studio's six-role scale. Every figure in the app
 * is a size that changes as it is typed or measured, so every style takes tabular figures: a
 * "187 cm" never shifts when it becomes "188 cm".
 */
private val WifTypography = StudioTokens.Type.materialTypography().let { t ->
    fun androidx.compose.ui.text.TextStyle.tnum() = copy(fontFeatureSettings = StudioTokens.Type.TabularNumerals)
    t.copy(
        displayLarge = t.displayLarge.tnum(), displayMedium = t.displayMedium.tnum(), displaySmall = t.displaySmall.tnum(),
        headlineLarge = t.headlineLarge.tnum(), headlineMedium = t.headlineMedium.tnum(), headlineSmall = t.headlineSmall.tnum(),
        titleLarge = t.titleLarge.tnum(), titleMedium = t.titleMedium.tnum(), titleSmall = t.titleSmall.tnum(),
        bodyLarge = t.bodyLarge.tnum(), bodyMedium = t.bodyMedium.tnum(), bodySmall = t.bodySmall.tnum(),
        labelLarge = t.labelLarge.tnum(), labelMedium = t.labelMedium.tnum(), labelSmall = t.labelSmall.tnum(),
    )
}

@Composable
fun WillItFitTheme(content: @Composable () -> Unit) {
    // Light unless the phone is in dark mode; never the wallpaper's colours: the buttons, the AR
    // overlay and the store captures all speak the same vermilion.
    val dark = isSystemInDarkTheme()
    val studio = WifPalette.forTheme(dark)
    CompositionLocalProvider(LocalStudioColors provides studio) {
        MaterialTheme(
            colorScheme = studio.toMaterialColorScheme(dark),
            typography = WifTypography,
            shapes = StudioTokens.Shape.materialShapes(),
            content = content,
        )
    }
}

/**
 * The fit screens (door, boot, hallway, lift) and the AR overlay. They used to switch to a
 * vermilion scheme of their own over a teal app; the whole app now speaks vermilion, so this is
 * the app theme itself, kept as a name for the screens that wrap themselves in it.
 */
@Composable
fun Palette2026Theme(content: @Composable () -> Unit) = WillItFitTheme(content)
