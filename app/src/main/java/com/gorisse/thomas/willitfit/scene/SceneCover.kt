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
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull

private const val MODEL_GRACE_MS = 10_000L
private const val MAX_COVER_MS = 12_000L
internal const val PRESENTATION_TIMEOUT_MS = 1_000L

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

// SceneView calls onFrame after endFrame, while the SurfaceView may still show the old
// buffer. Put the fence behind that submission before releasing the Compose sheet.
// Start the fence timeout here so a slow relight cannot exhaust it before submission.
// A newer request cancels the wait, including a fence already in flight.
@Composable
private fun rememberPresentedFrame(
    request: Any,
    requestRender: () -> Unit,
    awaitPresentation: suspend () -> Unit,
    publish: () -> Unit,
): CompletableDeferred<Unit> {
    val submitted = remember(request) { CompletableDeferred<Unit>() }
    LaunchedEffect(submitted) {
        requestRender()
        submitted.await()
        withTimeoutOrNull(PRESENTATION_TIMEOUT_MS) { awaitPresentation() }
        publish()
    }
    return submitted
}

/** The floor and rug may both arrive late. Only swap under an opaque whole-scene cover. */
internal class DecorFade {
    private val lock = Mutex()
    val opacity = Animatable(0f)
    var visible by mutableStateOf(false)
        private set
    var submitted by mutableStateOf<CompletableDeferred<Unit>?>(null)
        private set

    suspend fun replace(engine: Engine, publish: () -> Unit) = lock.withLock {
        opacity.snapTo(0f)
        visible = true
        try {
            opacity.animateTo(1f, tween(100))
            val frame = CompletableDeferred<Unit>()
            publish()
            submitted = frame
            // A paused surface may submit its first tiled frame only on resume.
            frame.await()
            withTimeoutOrNull(PRESENTATION_TIMEOUT_MS) { engine.awaitStageFrame() }
            opacity.animateTo(0f, tween(150))
        } finally {
            submitted = null
            visible = false
        }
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
    decorFade: DecorFade? = null,
    onSelectionFrame: (() -> Unit)? = null,
    awaitPresentation: suspend () -> Unit = {},
    content: @Composable (onFrame: (Long) -> Unit) -> Unit,
) {
    val firstFrame = remember { CompletableDeferred<Unit>() }
    val objectFrame = remember { CompletableDeferred<FurnitureGeometry>() }
    val opacity = remember { Animatable(1f) }
    var reveal by remember { mutableStateOf<SceneReveal?>(null) }

    // Keep the sheet and system icons on the displayed palette until the relit frame.
    val stageNight = LocalStageNight.current
    DisposableEffect(stageNight) {
        stageNight?.value = night
        onDispose { stageNight?.value = null }
    }
    val relit = if (stageNight?.value != null && stageNight.value != night) {
        rememberPresentedFrame(night, requestRender, awaitPresentation) { stageNight.value = night }
    } else null
    // The scene supplies this callback only once the requested furniture is mounted.
    // A concurrent pick must not restart the theme's presentation deadline (or vice versa).
    val selected = if (onSelectionFrame != null) {
        rememberPresentedFrame(onSelectionFrame, requestRender, awaitPresentation, onSelectionFrame)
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
    val decorFrame = decorFade?.submitted
    if (decorFrame != null) LaunchedEffect(decorFrame) { requestRender() }
    Box(modifier.semantics { reveal?.let { this[SceneRevealKey] = it } }) {
        // Never queue a decor-only buffer. StageFurniture retains the mounted model
        // during later picks, so this gate only delays the first mount.
        if (readyToDraw) content {
            relit?.complete(Unit)
            selected?.complete(Unit)
            decorFrame?.complete(Unit)
            if (reveal == null && !objectFrame.isCompleted) {
                if (!firstFrame.isCompleted) firstFrame.complete(Unit)
                if (geometry != null && resourcesReady()) objectFrame.complete(geometry)
            }
        }
        if (decorFade?.visible == true) Box(
            Modifier.matchParentSize().graphicsLayer { alpha = decorFade.opacity.value }.background(color)
        )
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
