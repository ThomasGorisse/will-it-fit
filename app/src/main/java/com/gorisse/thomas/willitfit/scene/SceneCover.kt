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

/**
 * Keep the room colour until Filament presents the loaded scene. A model that is slow to come
 * never hides a scene that is drawing for more than 4 s; a surface that has not presented a single
 * frame yet keeps the cover, since behind it there is only black. Seen in the tour of 01/12 on an
 * emulator: after a locale change the first frame took 3.9 s, the ceiling dropped the cover at 3.8 s
 * and the stairs flashed black for 120 ms.
 */
@Composable
internal fun SceneCover(
    color: Color,
    ready: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable (onFrame: (Long) -> Unit) -> Unit,
) {
    var presented by remember { mutableStateOf(false) }
    var drawing by remember { mutableStateOf(false) }
    var timedOut by remember { mutableStateOf(false) }
    // Include the 200 ms fade in the four-second ceiling.
    LaunchedEffect(Unit) { delay(3_800); timedOut = true }
    val alpha by animateFloatAsState(
        if (presented || timedOut && drawing) 0f else 1f, tween(200), label = "sceneCover",
    )
    Box(modifier) {
        content {
            // onFrame fires only for a frame that reached the surface (SceneView #3444).
            if (!drawing) drawing = true
            if (ready && !presented) presented = true
        }
        if (alpha > 0f) Box(Modifier.matchParentSize().alpha(alpha).background(color))
    }
}
