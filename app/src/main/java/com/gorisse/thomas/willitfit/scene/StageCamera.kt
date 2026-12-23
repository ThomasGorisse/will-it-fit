package com.gorisse.thomas.willitfit.scene

import android.animation.ValueAnimator
import android.view.MotionEvent
import android.view.ViewConfiguration
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.platform.LocalContext
import com.gorisse.thomas.willitfit.fit.DimensionSource
import com.gorisse.thomas.willitfit.fit.Dimensions
import com.gorisse.thomas.willitfit.fit.Space
import com.gorisse.thomas.willitfit.ui.rememberFinishEditing
import dev.romainguy.kotlin.math.length
import dev.romainguy.kotlin.math.lookAt
import io.github.sceneview.Aabb
import io.github.sceneview.verticalFovDegreesForFocalLength
import io.github.sceneview.collision.HitResult
import io.github.sceneview.createDefaultCameraManipulator
import io.github.sceneview.gesture.CameraGestureDetector.CameraManipulator
import io.github.sceneview.gesture.GestureDetector
import io.github.sceneview.math.Position
import io.github.sceneview.math.Transform
import io.github.sceneview.rememberOnGestureListener

internal data class StagePose(val eye: Position, val target: Position)

// Untouched presets can be rounded to whole inches on a locale change. Typed sizes
// keep their exact centimetres, even when two of them share the same silhouette.
internal fun Dimensions.stageKey(space: Space? = null, carId: String? = null): String {
    val size = if (source == DimensionSource.PRESET && presetId != null) "preset"
        else "$widthCm/$depthCm/${heightCm + legsOffCm}" // the same object with or without its legs
    return "${space?.key ?: "room"}/$carId/$presetId/$size"
}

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

/**
 * The nearest camera that looks along [direction] and still shows every one of [boxes] whole, with
 * [widthFill] × [heightFill] of the picture for them. Unlike a fit around the centre of one box, it
 * leaves no empty side: seen from an angle, the far end of a box takes less room than its near end.
 * The target is at the depth of the boxes' middle, so an orbit turns around what is on screen.
 */
internal fun fitStage(
    boxes: List<Aabb>, direction: Position, aspect: Float, widthFill: Float = 0.88f, heightFill: Float = 0.78f,
): StagePose? {
    val reach = length(direction)
    if (boxes.isEmpty() || reach < 0.001f || !(aspect > 0f)) return null
    val f = direction * (1f / reach)
    val across = kotlin.math.hypot(f.x, f.z)
    if (across < 0.001f) return null // Straight down: no "up" to frame with.
    val r = Position(-f.z / across, 0f, f.x / across)
    val u = Position(r.y * f.z - r.z * f.y, r.z * f.x - r.x * f.z, r.x * f.y - r.y * f.x)
    val tanHalf = kotlin.math.tan(Math.toRadians(verticalFovDegreesForFocalLength(DEFAULT_FOCAL_LENGTH_MM)) / 2.0).toFloat()
    val tx = tanHalf * aspect * widthFill
    val ty = tanHalf * heightFill
    // On each axis the camera must stay between two lines that meet at the nearest depth allowed.
    var lowX = Float.NEGATIVE_INFINITY; var highX = Float.POSITIVE_INFINITY
    var lowY = Float.NEGATIVE_INFINITY; var highY = Float.POSITIVE_INFINITY
    var near = Float.POSITIVE_INFINITY; var far = Float.NEGATIVE_INFINITY
    for (box in boxes) for (sx in SIDES) for (sy in SIDES) for (sz in SIDES) {
        val p = box.center + Position(box.halfExtent.x * sx, box.halfExtent.y * sy, box.halfExtent.z * sz)
        val x = p.dot(r); val y = p.dot(u); val z = p.dot(f)
        lowX = maxOf(lowX, x - tx * z); highX = minOf(highX, x + tx * z)
        lowY = maxOf(lowY, y - ty * z); highY = minOf(highY, y + ty * z)
        near = minOf(near, z); far = maxOf(far, z)
    }
    val depth = minOf((highX - lowX) / (2f * tx), (highY - lowY) / (2f * ty))
    if (!depth.isFinite() || depth >= near) return null
    val eye = r * ((lowX + highX) / 2f) + u * ((lowY + highY) / 2f) + f * depth
    return StagePose(eye, eye + f * ((near + far) / 2f - depth))
}

private val SIDES = floatArrayOf(-1f, 1f)
private fun Position.dot(o: Position) = x * o.x + y * o.y + z * o.z

internal fun reframeKeepingAngle(
    camera: Position, pivot: Position, home: StagePose, bounds: List<Aabb> = emptyList(),
    aspect: Float = 1f, widthFill: Float = 0.88f, heightFill: Float = 0.78f,
): StagePose {
    val away = camera - pivot
    val distance = length(away)
    if (distance < 0.001f) return home
    fitStage(bounds, -away, aspect, widthFill, heightFill)?.let { return it }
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
internal class StageCamera(
    private var home: StagePose, private var radius: Float, touchSlop: Float, private var focus: Position,
    private var selectionKey: String, restored: StagePose? = null, private var closeUp: Boolean = false,
) : CameraManipulator {
    private var userView = restored != null
    private val initial = restored ?: home
    private var inner = stock(initial)
    private var bounds: List<Aabb> = emptyList()
    private var pivot = initial.target
    var shown = initial
        private set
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
    private val tapMotion = StageTapMotion(touchSlop)

    // Sample only at save time. Filament's look-at target is one unit from the eye
    // after an orbit, whereas shown tracks the actual pivot, including pan and easing.
    fun save(contentKey: String): List<Any> {
        if (!userView) return emptyList()
        val (eye, target) = shown
        return listOf(contentKey, eye.x, eye.y, eye.z, target.x, target.y, target.z, closeUp)
    }

    private fun stock(pose: StagePose) = createDefaultCameraManipulator(eyePosition = pose.eye, targetPosition = pose.target).apply {
        isDoubleTapZoomEnabled = false
        // Keep the SDK's existing limits relative to the fitted view, also during a close-up.
        val ratio = length(home.eye - home.target) / length(pose.eye - pose.target).coerceAtLeast(0.001f)
        minZoomDistanceFactor *= ratio
        maxZoomDistanceFactor *= ratio
    }
    fun frame(
        selectionKey: String, pose: StagePose, radius: Float, focus: Position, bounds: List<Aabb>,
        refit: (StagePose) -> StagePose,
    ) {
        val resizedSubject = this.bounds != bounds || this.radius != radius
        this.bounds = bounds
        this.refit = refit
        this.focus = focus
        this.radius = radius
        // Even identical fits can belong to different cars. Ease from the visible pose
        // on the next free frame, discarding any close-up or tap on the previous object.
        if (selectionKey != this.selectionKey) {
            this.selectionKey = selectionKey
            userView = false
            closeUp = false
            tapped = false
            lastHit = null
            doubleTap = null
        } else if (pose == home) return
        // The unmeasured surface, measured surface and resting sheet can all give
        // different fits. Update the reset pose and pinch limits without moving a
        // user-controlled camera. Edits to the subject still need an angle-preserving fit.
        if (userView && !resizedSubject && pending == null) {
            val ratio = length(pose.eye - pose.target) / length(home.eye - home.target).coerceAtLeast(0.001f)
            inner.minZoomDistanceFactor *= ratio
            inner.maxZoomDistanceFactor *= ratio
        } else {
            pending = pose
        }
        home = pose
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
                userView = closeUp
                tapped = false
                pending = null
                move(next)
            } else pending?.let { fit ->
                pending = null
                closeUp = false
                move(if (userView) refit(shown) else fit)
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
    override fun grabUpdate(x: Int, y: Int) {
        userView = true
        inner.grabUpdate(x, y)
    }
    override fun grabEnd() = inner.grabEnd()
    override fun scrollBegin(x: Int, y: Int, separation: Float) { interrupt(); panning = false; inner.scrollBegin(x, y, separation) }
    override fun scrollUpdate(x: Int, y: Int, prevSeparation: Float, currSeparation: Float) {
        userView = true
        inner.scrollUpdate(x, y, prevSeparation, currSeparation)
    }
    override fun scrollEnd() = inner.scrollEnd()
    override fun stopInertia() = interrupt()
}

@Composable
internal fun rememberStageCamera(
    eye: Position, target: Position, radius: Float, focus: Position = target,
    contentKey: String, selectionKey: String = contentKey,
    bounds: List<Aabb> = emptyList(), aspect: Float = 1f, widthFill: Float = 0.88f, heightFill: Float = 0.78f,
): StageCamera {
    val slop = ViewConfiguration.get(LocalContext.current).scaledTouchSlop.toFloat()
    val home = StagePose(eye, target)
    val saver = listSaver<StageCamera, Any>(
        save = { it.save(contentKey) },
        restore = {
            // After typing, the live selection can differ from the saved dimensions.
            // Validate the actual content and start tracking the new screen's selection.
            if (it.firstOrNull() != contentKey) null else StageCamera(
                home, radius, slop, focus, selectionKey,
                restored = StagePose(
                    Position(it[1] as Float, it[2] as Float, it[3] as Float),
                    Position(it[4] as Float, it[5] as Float, it[6] as Float),
                ),
                closeUp = it[7] as Boolean,
            )
        },
    )
    val camera = rememberSaveable(saver = saver) { StageCamera(home, radius, slop, focus, selectionKey) }
    SideEffect {
        camera.frame(selectionKey, home, radius, focus, bounds) {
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
