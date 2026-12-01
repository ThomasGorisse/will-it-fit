package com.gorisse.thomas.willitfit.scene

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import kotlinx.coroutines.delay

/** Keep the room colour until Filament presents the loaded scene; never obscure it past 4 s. */
@Composable
internal fun SceneCover(
    color: Color,
    ready: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable (onFrame: (Long) -> Unit) -> Unit,
) {
    var presented by remember { mutableStateOf(false) }
    var timedOut by remember { mutableStateOf(false) }
    // Include the 200 ms fade in the four-second ceiling.
    LaunchedEffect(Unit) { delay(3_800); timedOut = true }
    val alpha by animateFloatAsState(if (presented || timedOut) 0f else 1f, tween(200), label = "sceneCover")
    Box(modifier) {
        content { if (ready && !presented) presented = true }
        if (alpha > 0f) Box(Modifier.matchParentSize().alpha(alpha).background(color))
    }
}
