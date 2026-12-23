package com.gorisse.thomas.willitfit.scene

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.platform.LocalLayoutDirection
import com.google.android.filament.Engine
import io.github.sceneview.DEFAULT_FILL_LIGHT_INTENSITY
import io.github.sceneview.environment.Environment
import io.github.sceneview.math.Direction
import io.github.sceneview.node.LightNode
import io.github.sceneview.rememberFillLightNode
import io.github.sceneview.rememberMainLightNode

/**
 * Width over height of the part of the view that [contentPadding] leaves (the sheet below, the
 * buttons above), or 0.6 before the view is measured. The door, boot, lift and stairs scenes
 * frame on it.
 */
@Composable
internal fun visibleViewAspect(viewSize: IntSize, contentPadding: PaddingValues): Float {
    val direction = LocalLayoutDirection.current
    return with(LocalDensity.current) {
        visibleViewAspect(viewSize,
            contentPadding.calculateLeftPadding(direction).toPx() + contentPadding.calculateRightPadding(direction).toPx(),
            contentPadding.calculateTopPadding().toPx() + contentPadding.calculateBottomPadding().toPx())
    }
}

/**
 * The check scenes' light (door, boot, lift, stairs): the sky's ambient, dimmed at night, and a
 * low sun from the front right that throws the object's shadow onto the floor, warm in the
 * evening. With one flat white light the wall read as a plain brown board and the bed as a beige
 * box.
 */
@Composable
internal fun rememberCheckSceneSun(engine: Engine, environment: Environment, palette: RoomPalette): LightNode {
    val dayIbl = remember(environment) { environment.indirectLight?.intensity ?: 30_000f }
    SideEffect { environment.indirectLight?.intensity = if (palette.isNight) dayIbl * 0.6f else dayIbl }
    val sun = rememberMainLightNode(engine) {
        intensity = if (palette.isNight) 30_000f else 100_000f
        // Set in both branches: a theme change keeps this light, so day must undo night's.
        color = if (palette.isNight) io.github.sceneview.math.Color(1f, 0.86f, 0.7f, 1f) else io.github.sceneview.DEFAULT_MAIN_LIGHT_COLOR
        lightDirection = Direction(-0.55f, -0.7f, -0.45f)
    }
    // As in the room, through SceneView (google/filament#10565), and a finer map.
    LaunchedEffect(sun) { sun.updateShadowOptions { mapSize = 2048; shadowFar = 12f; normalBias = 3f } }
    return sun
}

/** The check scenes' fill light, lower at night. */
@Composable
internal fun rememberCheckSceneFill(engine: Engine, palette: RoomPalette): LightNode =
    rememberFillLightNode(engine) {
        intensity = if (palette.isNight) 900f else DEFAULT_FILL_LIGHT_INTENSITY
    }

/** The same, from the pixels covered on the sides and above and below. */
internal fun visibleViewAspect(viewSize: IntSize, horizontalPx: Float, verticalPx: Float): Float =
    if (viewSize.width > 0 && viewSize.height > 0) {
        (viewSize.width - horizontalPx).coerceAtLeast(viewSize.width * 0.1f) /
            (viewSize.height - verticalPx).coerceAtLeast(viewSize.height * 0.1f)
    } else 0.6f
