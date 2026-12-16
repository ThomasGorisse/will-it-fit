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
import kotlinx.coroutines.isActive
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

    // First reveal and decor replacement still need a driver fence under their cover.
    // On an exposed stage, waiting for that fence would leave the old sheet over new light.
    val stageNight = LocalStageNight.current
    DisposableEffect(stageNight) {
        stageNight?.show(night)
        onDispose { stageNight?.show(null) }
    }
    val relit = if (stageNight?.shown != null && stageNight.shown != night) {
        rememberFrameCommit(night, PRESENTATION_TIMEOUT_MS) { stageNight.show(night) }
    } else null
    if (relit != null || onSelectionFrame != null) {
        // A busy renderer can reject a submission. Publishing (including on timeout)
        // removes the callback and cancels these retries on the next recomposition.
        LaunchedEffect(relit, onSelectionFrame) {
            val budget = if (onSelectionFrame == null) PRESENTATION_TIMEOUT_MS
                else MODEL_FALLBACK_MS + PRESENTATION_TIMEOUT_MS
            withTimeoutOrNull(budget) {
                while (isActive) {
                    requestRender()
                    withFrameNanos { }
                }
            }
        }
    }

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
            relit?.invoke()
            onSelectionFrame?.invoke()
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
