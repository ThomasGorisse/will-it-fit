package com.gorisse.thomas.willitfit.ui

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

/** Keep forms readable in wide windows without changing any compact-window constraints. */
@Composable
internal fun Modifier.formWidth(): Modifier =
    if (LocalConfiguration.current.screenWidthDp >= 600) widthIn(max = 640.dp) else this

/** [endInset] is a system bar on the end side, which pushes the sheet further in. All in dp. */
internal data class SceneLayout(val sheetWidth: Int, val margin: Int, val radius: Int, val endInset: Int = 0) {
    val sidePane get() = sheetWidth > 0
    val coveredWidth get() = if (sidePane) sheetWidth + margin + endInset else 0
    fun stageWidth(windowWidth: Dp) = windowWidth - coveredWidth.dp
    fun tabsWidth(windowWidth: Dp) = minOf(stageWidth(windowWidth) - 24.dp, 480.dp).coerceAtLeast(48.dp)
    fun showTabIcons(windowWidth: Dp) = stageWidth(windowWidth) >= 560.dp
}

internal fun sceneLayout(widthDp: Float, heightDp: Float): SceneLayout = when {
    widthDp < 600 -> SceneLayout(0, 0, 28)
    widthDp < 800 -> SceneLayout(340, 12, 28)
    widthDp < 1000 -> SceneLayout(368, if (heightDp < 480) 12 else 16, if (heightDp < 480) 24 else 28)
    else -> SceneLayout(400, 20, 28)
}

@Composable
internal fun currentSceneLayout(): SceneLayout {
    val size = LocalWindowInfo.current.containerSize
    val bar = WindowInsets.navigationBars.asPaddingValues().calculateEndPadding(LocalLayoutDirection.current)
    return with(LocalDensity.current) {
        sceneLayout(size.width.toDp().value, size.height.toDp().value)
    }.copy(endInset = bar.value.roundToInt())
}

@Composable
internal fun SceneLayout.animatedCoveredWidth() = animateDpAsState(
    coveredWidth.dp, tween(300, easing = FastOutSlowInEasing), label = "scene padding",
).value

internal fun Modifier.floatingSheet(layout: SceneLayout): Modifier =
    statusBarsPadding().navigationBarsPadding().padding(layout.margin.dp)
        .width(layout.sheetWidth.dp).fillMaxHeight()
