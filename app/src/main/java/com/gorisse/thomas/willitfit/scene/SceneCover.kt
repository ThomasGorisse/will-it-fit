package com.gorisse.thomas.willitfit.scene

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.delay

private const val MODEL_GRACE_MS = 10_000L

/** Wait for the model, with a grace period starting at the first actual presentation. */
@Composable
internal fun SceneCover(
    color: Color,
    ready: Boolean,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(),
    requestRender: () -> Unit,
    resourcesReady: () -> Boolean = { true },
    content: @Composable (onFrame: (Long) -> Unit) -> Unit,
) {
    val firstFrame = remember { CompletableDeferred<Unit>() }
    var presented by remember { mutableStateOf(false) }
    LaunchedEffect(ready) {
        if (ready) {
            // The instance can be attached before its textures are uploaded. Keep asking for
            // a frame until onFrame acknowledges a presentation with the resources ready.
            while (!presented) {
                requestRender()
                withFrameNanos { }
            }
        }
    }
    if (!presented) {
        LaunchedEffect(firstFrame) {
            firstFrame.await()
            delay(MODEL_GRACE_MS)
            presented = true
        }
    }
    val alpha by animateFloatAsState(if (presented) 0f else 1f, tween(200), label = "sceneCover")
    Box(modifier) {
        content {
            // onFrame fires only for a frame that reached the surface (SceneView #3444).
            // The instance exists before gltfio has finished uploading it. Read progress
            // on a rendered frame, after SceneView pumps the model loader.
            if (!presented) {
                if (!firstFrame.isCompleted) firstFrame.complete(Unit)
                if (ready && resourcesReady()) presented = true
            }
        }
        if (alpha > 0f) Box(
            Modifier.matchParentSize().alpha(alpha).background(color).padding(contentPadding),
            contentAlignment = Alignment.Center,
        ) {
            CircularProgressIndicator(Modifier.size(24.dp), color = MaterialTheme.colorScheme.onSurfaceVariant,
                strokeWidth = 2.dp)
        }
    }
}
