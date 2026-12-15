package com.gorisse.thomas.willitfit.scene

import android.animation.ValueAnimator
import android.view.MotionEvent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.platform.LocalContext
import android.view.ViewConfiguration
import androidx.compose.runtime.remember
import com.gorisse.thomas.willitfit.ui.rememberFinishEditing
import dev.romainguy.kotlin.math.length
import dev.romainguy.kotlin.math.lookAt
import io.github.sceneview.Aabb
import io.github.sceneview.fitCameraToBounds
import io.github.sceneview.verticalFovDegreesForFocalLength
import io.github.sceneview.collision.HitResult
import io.github.sceneview.createDefaultCameraManipulator
import io.github.sceneview.gesture.CameraGestureDetector.CameraManipulator
import io.github.sceneview.gesture.GestureDetector
import io.github.sceneview.math.Position
import io.github.sceneview.math.Transform
import io.github.sceneview.rememberOnGestureListener

internal data class StagePose(val eye: Position, val target: Position)

/** Movement is relative to the latest DOWN, not the first tap reported by onDoubleTap. */
internal class StageTapMotion(private val touchSlop: Float) {
    private var downX = 0f
    private var downY = 0f

    fun down(x: Float, y: Float) { downX = x; downY = y }
    fun exceedsSlop(x: Float, y: Float): Boolean =
        kotlin.math.hypot(x - downX, y - downY) > touchSlop
}

/** A double tap toggles at the home distance (10% tolerance), including after a manual zoom. */
internal fun doubleTapFraming(camera: Position, home: StagePose, pivot: Position, hit: Position?, radius: Float, centre: Position = home.target): StagePose {
    val homeDistance = length(home.eye - home.target)
    if (kotlin.math.abs(length(camera - pivot) - homeDistance) > homeDistance * 0.1f) return home
    // A moving object can update its centre again during the camera ease. Keep the tapped pose.
    val target = hit ?: centre.copy()
    val away = camera - target
    val distance = length(away)
    if (distance < 0.001f) return home
    // A hit is the nearest surface along this ray. Stay on its camera side; for a miss,
    // stay outside the bounding sphere of the furniture.
    val closest = if (hit != null) radius * 0.3f else radius * 1.01f
    val close = maxOf(distance * 0.5f, closest).coerceAtMost(distance)
    return StagePose(target + away * (close / distance), target)
}

internal fun reframeKeepingAngle(
    camera: Position, pivot: Position, home: StagePose, bounds: Aabb? = null,
    aspect: Float = 1f, widthFill: Float = 0.88f, heightFill: Float = 0.78f,
): StagePose {
    val away = camera - pivot
    val distance = length(away)
    if (distance < 0.001f) return home
    if (bounds != null) {
        fitCameraToBounds(bounds, direction = -away,
            verticalFovDegrees = verticalFovDegreesForFocalLength(DEFAULT_FOCAL_LENGTH_MM),
            aspect = aspect.toDouble(), widthFill = widthFill, heightFill = heightFill,
        )?.let { return StagePose(it.eye, it.target) }
    }
    return StagePose(
        home.target + away * (length(home.eye - home.target) / distance), home.target,
    )
}

/** Interpolate around the target: returning from the back must not cut through the object. */
internal fun interpolateStagePose(start: StagePose, end: StagePose, progress: Float): StagePose {
    val t = progress.coerceIn(0f, 1f)
    if (t == 0f) return start
    if (t == 1f) return end
    val ease = t * t * (3f - 2f * t)
    val a = start.eye - start.target
    val b = end.eye - end.target
    val ra = length(a).coerceAtLeast(0.001f)
    val rb = length(b).coerceAtLeast(0.001f)
    val ya = kotlin.math.atan2(a.x, a.z)
    val delta = kotlin.math.atan2(kotlin.math.sin(kotlin.math.atan2(b.x, b.z) - ya), kotlin.math.cos(kotlin.math.atan2(b.x, b.z) - ya))
    val yaw = ya + delta * ease
    val pa = kotlin.math.asin((a.y / ra).coerceIn(-1f, 1f))
    val pitch = pa + (kotlin.math.asin((b.y / rb).coerceIn(-1f, 1f)) - pa) * ease
    val radius = ra + (rb - ra) * ease
    val target = start.target + (end.target - start.target) * ease
    return StagePose(target + Position(kotlin.math.sin(yaw) * kotlin.math.cos(pitch), kotlin.math.sin(pitch), kotlin.math.cos(yaw) * kotlin.math.cos(pitch)) * radius, target)
}

/** Keeps a stable identity in SceneView; owns the 450 ms ease and defers changes during touches. */
internal class StageCamera(initial: StagePose, radius: Float, touchSlop: Float, private var focus: Position) : CameraManipulator {
    private var home = initial
    private var inner = stock(initial)
    private var radius = radius
    private var pivot = initial.target
    private var shown = initial
    private var start = initial
    private var end: StagePose? = null
    private var elapsed = 0f
    private var width = 1
    private var height = 1
    private var touching = false
    private var panning = false
    private var pending: StagePose? = null
    private var refit: (StagePose) -> StagePose = { reframeKeepingAngle(it.eye, it.target, home) }
    private var doubleTap: Position? = null
    private var lastHit: Position? = null
    private var tapped = false
    private var closeUp = false
    private val tapMotion = StageTapMotion(touchSlop)

    private fun stock(pose: StagePose) = createDefaultCameraManipulator(eyePosition = pose.eye, targetPosition = pose.target).apply {
        isDoubleTapZoomEnabled = false
        // Keep the SDK's existing limits relative to the fitted view, also during a close-up.
        val ratio = length(home.eye - home.target) / length(pose.eye - pose.target).coerceAtLeast(0.001f)
        minZoomDistanceFactor *= ratio
        maxZoomDistanceFactor *= ratio
    }
    fun frame(pose: StagePose, radius: Float, focus: Position, refit: (StagePose) -> StagePose) {
        this.refit = refit
        this.focus = focus
        this.radius = radius
        if (pose == home) return
        home = pose
        pending = pose
    }
    fun touch(event: MotionEvent, hit: HitResult?) {
        lastHit = hit?.takeIf {
            generateSequence(it.nodeOrNull) { node -> node.parent }.any { node -> node.name == STAGE_OBJECT_NODE }
        }?.getWorldPosition()
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                tapMotion.down(event.x, event.y)
                touching = true
                interrupt()
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> touching = false
        }
        if (event.actionMasked == MotionEvent.ACTION_CANCEL || event.pointerCount > 1 ||
            (event.actionMasked == MotionEvent.ACTION_MOVE && tapMotion.exceedsSlop(event.x, event.y))) tapped = false
    }
    fun doubleTap() { doubleTap = lastHit; tapped = true }
    private fun interrupt() {
        if (end != null) {
            pivot = shown.target
            inner = stock(shown).also { it.setViewport(width, height) }
            end = null
        }
        inner.stopInertia()
    }
    private fun move(pose: StagePose) {
        panning = false
        start = shown
        elapsed = 0f
        end = pose
        pivot = pose.target
        inner = stock(pose).also { it.setViewport(width, height) }
    }
    override fun update(deltaTime: Float) {
        if (!touching) {
            if (tapped) {
                val next = if (closeUp) home else doubleTapFraming(shown.eye, home, pivot, doubleTap, radius, focus)
                closeUp = next != home
                tapped = false
                pending = null
                move(next)
            } else pending?.let {
                pending = null
                closeUp = false
                move(refit(shown))
            }
        }
        elapsed += deltaTime
        inner.update(deltaTime)
    }
    override fun getTransform(): Transform {
        val destination = end
        if (destination != null) {
            val t = if (ValueAnimator.areAnimatorsEnabled()) (elapsed / 0.45f).coerceIn(0f, 1f) else 1f
            shown = interpolateStagePose(start, destination, t)
            if (t == 1f) end = null
            return lookAt(shown.eye, shown.target, Position(0f, 1f, 0f))
        }
        val transform = inner.getTransform()
        if (panning) pivot += transform.position - shown.eye
        shown = StagePose(transform.position, pivot)
        return transform
    }
    override val isFrameActive: Boolean get() = end != null || pending != null || tapped || inner.isFrameActive
    override fun setViewport(width: Int, height: Int) { this.width = width; this.height = height; inner.setViewport(width, height) }
    override fun grabBegin(x: Int, y: Int, strafe: Boolean) { interrupt(); panning = strafe; inner.grabBegin(x, y, strafe) }
    override fun grabUpdate(x: Int, y: Int) = inner.grabUpdate(x, y)
    override fun grabEnd() = inner.grabEnd()
    override fun scrollBegin(x: Int, y: Int, separation: Float) { interrupt(); panning = false; inner.scrollBegin(x, y, separation) }
    override fun scrollUpdate(x: Int, y: Int, prevSeparation: Float, currSeparation: Float) = inner.scrollUpdate(x, y, prevSeparation, currSeparation)
    override fun scrollEnd() = inner.scrollEnd()
    override fun stopInertia() = interrupt()
}

@Composable
internal fun rememberStageCamera(
    eye: Position, target: Position, radius: Float, focus: Position = target,
    bounds: Aabb? = null, aspect: Float = 1f, widthFill: Float = 0.88f, heightFill: Float = 0.78f,
): StageCamera {
    val slop = ViewConfiguration.get(LocalContext.current).scaledTouchSlop.toFloat()
    val camera = remember { StageCamera(StagePose(eye, target), radius, slop, focus) }
    SideEffect {
        val home = StagePose(eye, target)
        camera.frame(home, radius, focus) {
            reframeKeepingAngle(it.eye, it.target, home, bounds, aspect, widthFill, heightFill)
        }
    }
    return camera
}

@Composable
internal fun stageGestures(camera: StageCamera): GestureDetector.OnGestureListener {
    val finishEditing = rememberFinishEditing()
    return rememberOnGestureListener(
        onSingleTapConfirmed = { _, _ -> finishEditing() },
        onDoubleTap = { _, _ -> camera.doubleTap() },
    )
}
