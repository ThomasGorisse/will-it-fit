package com.gorisse.thomas.willitfit.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/**
 * The studio's shared art direction (`StudioTokens`, `WifPalette`): Warm Stone with one vermilion
 * (the hub's brand-wif: CTA #C64220 by day, #E5714F at night), light by default, warm basalt #131210 at night. No teal
 * in the chrome, no cold blue-green, no violet: one accent per app, emerald only for "it fits".
 *
 * The named colours below are the few the 3D stages and the drawn plans need beyond the scheme,
 * all taken from [WifPalette] or warmed to sit with it.
 */
object Palette2026 {
    val WarmStone = WifPalette.Light.background
    /** Warm basalt: the night background, and the ink drawn on the light plans. */
    val DeepGraphite = WifPalette.Dark.background

    // The 3D stage's wall behind the sheet, as a material: the scene's sun and night lamp darken
    // it, so night starts lighter than basalt to land on it (a #26282C wall rendered pitch black).
    val StageLight = Color(0xFFE9E5DC)
    val StageDark = Color(0xFF5E5A54)

    // The object's footprint on the drawn hallway plan: neutral ink, where it was the brand teal.
    val PlanObjectLight = WifPalette.Light.textSecondary
    val PlanObjectDark = Color(0xFF9C968C)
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

// Only a mounted 3D stage can hold back the sheet. Other routes follow the system directly.
internal val LocalStageNight = staticCompositionLocalOf<MutableState<Boolean?>?> { null }

@Composable
fun WillItFitTheme(
    onStageNight: (Boolean?) -> Unit = {},
    content: @Composable () -> Unit,
) {
    // Light unless the phone is in dark mode; never the wallpaper's colours: the buttons, the AR
    // overlay and the store captures all speak the same vermilion.
    val stage = remember { mutableStateOf<Boolean?>(null) }
    val shown = stage.value
    SideEffect { onStageNight(shown) }
    val dark = shown ?: isSystemInDarkTheme()
    val studio = WifPalette.forTheme(dark)
    CompositionLocalProvider(LocalStageNight provides stage, LocalStudioColors provides studio) {
        MaterialTheme(
            colorScheme = studio.toMaterialColorScheme(dark),
            typography = WifTypography,
            shapes = StudioTokens.Shape.materialShapes(),
            content = content,
        )
    }
}

