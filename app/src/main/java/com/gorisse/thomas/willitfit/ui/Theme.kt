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

/** Colours used by the 3D stages and their floor plans. */
object SceneColors {
    // The scene lights darken wall materials, especially in night mode.
    val StageLight = Color(0xFFE9E5DC)
    val StageDark = Color(0xFF5E5A54)
    val PlanObjectLight = WifPalette.Light.textSecondary
    val PlanObjectDark = Color(0xFF9C968C)
}

val LocalStudioColors = staticCompositionLocalOf { WifPalette.Light }

object StudioTheme {
    val colors: StudioColorScheme
        @Composable @ReadOnlyComposable get() = LocalStudioColors.current
}

// Only a mounted 3D stage can hold back the sheet. Other routes follow the system directly.
internal val LocalStageNight = staticCompositionLocalOf<MutableState<Boolean?>?> { null }

@Composable
fun WillItFitTheme(
    onStageNight: (Boolean?) -> Unit = {},
    content: @Composable () -> Unit,
) {
    val stage = remember { mutableStateOf<Boolean?>(null) }
    val shown = stage.value
    SideEffect { onStageNight(shown) }
    val dark = shown ?: isSystemInDarkTheme()
    val studio = WifPalette.forTheme(dark)
    CompositionLocalProvider(LocalStageNight provides stage, LocalStudioColors provides studio) {
        MaterialTheme(
            colorScheme = studio.toMaterialColorScheme(dark),
            typography = StudioTokens.Type.Material,
            shapes = StudioTokens.Shape.Material,
            content = content,
        )
    }
}

