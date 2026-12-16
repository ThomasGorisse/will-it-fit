package com.gorisse.thomas.willitfit.scene

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.SemanticsPropertyKey
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.google.android.filament.Engine
import com.google.android.filament.Fence
import com.gorisse.thomas.willitfit.ui.LocalStageNight
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.withTimeoutOrNull

private const val MODEL_GRACE_MS = 10_000L
private const val MAX_COVER_MS = 12_000L

internal enum class SceneReveal { ModelFrame, SilhouetteFrame, NoFrame, TimeoutAfterFrame }
internal val SceneRevealKey = SemanticsPropertyKey<SceneReveal>("SceneReveal")

/**
 * SceneView accepted the frame, but the driver can still be compiling its first shaders
 * while the previous buffer is on screen. Poll behind that submission without blocking UI.
 */
internal suspend fun Engine.awaitStageFrame() {
    val fence = createFence()
    try {
        while (fence.wait(Fence.Mode.FLUSH, 0L) == Fence.FenceStatus.TIMEOUT_EXPIRED) {
            withFrameNanos { }
        }
    } finally {
        destroyFence(fence)
    }
}

/** Reveal on a model frame, allowing at most 12 seconds including the fade. */
@Composable
internal fun SceneCover(
    color: Color,
    geometry: FurnitureGeometry?,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(),
    requestRender: () -> Unit,
    resourcesReady: () -> Boolean = { true },
    readyToDraw: Boolean = true,
    night: Boolean = false,
    awaitPresentation: suspend () -> Unit = {},
    content: @Composable (onFrame: (Long) -> Unit) -> Unit,
) {
    val firstFrame = remember { CompletableDeferred<Unit>() }
    val objectFrame = remember { CompletableDeferred<FurnitureGeometry>() }
    val opacity = remember { Animatable(1f) }
    var reveal by remember { mutableStateOf<SceneReveal?>(null) }

    // Stage lighting follows the requested palette. Keep the sheet and system icons
    // on the displayed one until the matching frame has passed the driver queue.
    val stageNight = LocalStageNight.current
    DisposableEffect(stageNight) {
        stageNight?.value = night
        onDispose { stageNight?.value = null }
    }
    val relit = if (stageNight?.value != null && stageNight.value != night) {
        val submitted = remember(night) { CompletableDeferred<Unit>() }
        LaunchedEffect(submitted) {
            // A reversal or navigation cancels this wait. A stalled surface keeps its
            // matching sheet until it resumes, even on a slow first shader compile.
            requestRender()
            submitted.await()
            awaitPresentation()
            stageNight.value = night
        }
        submitted
    } else null

    if (reveal == null) {
        LaunchedEffect(geometry) {
            if (geometry != null) {
                while (!objectFrame.isCompleted) {
                    requestRender()
                    withFrameNanos { }
                }
            }
        }
        LaunchedEffect(Unit) {
            val revealedGeometry = withTimeoutOrNull(MAX_COVER_MS) {
                firstFrame.await()
                val presented = withTimeoutOrNull(MODEL_GRACE_MS) {
                    val submitted = objectFrame.await()
                    awaitPresentation()
                    submitted
                }
                opacity.animateTo(0f, tween(200))
                presented
            }
            reveal = when (revealedGeometry) {
                FurnitureGeometry.Model -> SceneReveal.ModelFrame
                FurnitureGeometry.Silhouette -> SceneReveal.SilhouetteFrame
                null -> if (firstFrame.isCompleted) SceneReveal.TimeoutAfterFrame else SceneReveal.NoFrame
            }
        }
    }
    Box(modifier.semantics { reveal?.let { this[SceneRevealKey] = it } }) {
        // Never queue a decor-only buffer. StageFurniture retains the mounted model
        // during later picks, so this gate only delays the first mount.
        if (readyToDraw) content {
            relit?.complete(Unit)
            if (reveal == null && !objectFrame.isCompleted) {
                if (!firstFrame.isCompleted) firstFrame.complete(Unit)
                if (geometry != null && resourcesReady()) objectFrame.complete(geometry)
            }
        }
        if (reveal == null) Box(
            Modifier.matchParentSize().graphicsLayer { alpha = opacity.value }
                .background(color).padding(contentPadding),
            contentAlignment = Alignment.Center,
        ) {
            CircularProgressIndicator(Modifier.size(24.dp), color = MaterialTheme.colorScheme.onSurfaceVariant,
                strokeWidth = 2.dp)
        }
    }
}
