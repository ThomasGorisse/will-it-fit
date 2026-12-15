package com.gorisse.thomas.willitfit.ui

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp

/**
 * Keep the camera framed for the sheet at rest. The keyboard first takes space from the
 * scroll viewport. Only lift the sheet if less than a header and a row of fields would
 * remain. The surface extends behind both system bars and the IME throughout the slide.
 */
internal class SceneSheet {
    var restingHeight by mutableIntStateOf(0)
        private set
    private var lift by mutableIntStateOf(0)

    // Translate the full-size view with the centre of the exposed area. Changing its size
    // or projection instead would race SurfaceView buffer updates and the camera's refit.
    val sceneModifier = Modifier.offset { IntOffset(0, -lift / 2) }
    val aboveSheet = Modifier.offset { IntOffset(0, -lift) }

    @Composable
    fun formModifier(
        maxHeight: Dp = sceneSheetMaxHeight(),
        ime: WindowInsets = WindowInsets.ime,
        navigation: WindowInsets = WindowInsets.navigationBars,
        scroll: ScrollState = rememberScrollState(),
    ): Modifier {
        return Modifier.layout { measurable, constraints ->
            val limit = minOf(constraints.maxHeight, maxHeight.roundToPx())
            val nav = navigation.getBottom(this)
            val keyboard = ime.getBottom(this)
            val ceiling = if (keyboard > nav && restingHeight > 0) {
                editingSheetHeight(restingHeight, keyboard, 184.dp.roundToPx(), constraints.maxHeight)
            } else limit
            val form = measurable.measure(constraints.copy(maxHeight = ceiling))
            // verticalScroll measures its entire child even when the IME clips the viewport.
            // Reconstruct the resting height without including any part of the keyboard.
            restingHeight = restingSheetHeight(scroll.viewportSize, scroll.maxValue, nav, limit)
            lift = (form.height - restingHeight).coerceAtLeast(0)
            layout(form.width, form.height) { form.place(0, 0) }
        }.windowInsetsPadding(navigation).windowInsetsPadding(ime).verticalScroll(scroll)
    }
}

// Every bottom sheet scrolls long forms (large type, extra rows or a news offer)
// while keeping at least 38% of the window for the scene at rest.
internal const val SCENE_SHEET_MAX_FRACTION = 0.62f

@Composable
private fun sceneSheetMaxHeight(): Dp = with(LocalDensity.current) {
    LocalWindowInfo.current.containerSize.height.toDp() * SCENE_SHEET_MAX_FRACTION
}

internal fun restingSheetHeight(viewport: Int, scrollRange: Int, navigation: Int, limit: Int): Int =
    minOf(viewport + scrollRange + navigation, limit)

internal fun editingSheetHeight(resting: Int, ime: Int, minForm: Int, available: Int): Int =
    maxOf(resting, ime + minForm).coerceAtMost(available)
