package com.gorisse.thomas.willitfit.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.Undo
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ButtonDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.google.ar.core.Anchor
import com.google.ar.core.Config
import com.google.ar.core.DepthPoint
import com.google.ar.core.Frame
import com.google.ar.core.Plane
import com.google.ar.core.Point
import com.google.ar.core.Pose
import com.google.ar.core.Session
import com.google.ar.core.Trackable
import com.google.ar.core.TrackingState
import com.gorisse.thomas.willitfit.R
import com.gorisse.thomas.willitfit.fit.LengthUnit
import com.gorisse.thomas.willitfit.fit.TapePoint
import com.gorisse.thomas.willitfit.fit.TapeTarget
import com.gorisse.thomas.willitfit.fit.TapeTracking
import com.gorisse.thomas.willitfit.fit.tapeDecision
import com.gorisse.thomas.willitfit.fit.formatLength
import com.gorisse.thomas.willitfit.fit.projectToView
import com.gorisse.thomas.willitfit.fit.resultCardOnTop
import com.gorisse.thomas.willitfit.fit.tapeCm
import com.gorisse.thomas.willitfit.fit.usableTapeCm
import io.github.sceneview.ar.ARSceneView
import io.github.sceneview.ar.ARCoreAvailability
import io.github.sceneview.ar.ARCoreAvailabilityOverlay
import io.github.sceneview.rememberEngine
import io.github.sceneview.rememberMaterialLoader
import io.github.sceneview.rememberModelLoader
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

/**
 * The AR tape: aim the dot in the middle of the screen at one end, tap +, aim at the other end,
 * tap + again. Or touch each end on the camera image: a door's width is two touches on the floor at
 * the foot of each jamb, without sweeping the dot across the opening. The length shows on the line as you aim. Then it goes where [targets] say: a side
 * of the object, or of the door. [onUse] takes it in at once; the tape clears for the next one,
 * and the side it went to gets a tick, so the three sides of a box can be taken in a row.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MeasureScreen(
    unit: LengthUnit,
    targets: List<TapeTarget>,
    onUse: (TapeTarget, Float) -> Unit,
    onBack: () -> Unit,
) {
    val engine = rememberEngine()
    val modelLoader = rememberModelLoader(engine)
    val materialLoader = rememberMaterialLoader(engine)
    val tape = remember { TapeSession() }
    // No detach on leaving, nor after a session failed: the AR scene is already closing its session
    // by then, and ARCore forbids touching its anchors once it closes. Closing the session releases
    // them; the tape only forgets them, as soon as another session takes over. A failure alone
    // forgets nothing: a camera busy on the way back from another app leaves the session, and
    // the points in it, alive.

    var unavailable by remember { mutableStateOf<ARCoreAvailability?>(null) }
    var cameraDenied by remember { mutableStateOf(false) }
    var sessionFailed by remember { mutableStateOf(false) }
    Box(Modifier.fillMaxSize().onSizeChanged { tape.viewSize = it }) {
        ARSceneView(
            modifier = Modifier.fillMaxSize(),
            engine = engine,
            modelLoader = modelLoader,
            materialLoader = materialLoader,
            // The dotted surfaces show where the dot can land.
            planeRenderer = unavailable == null && !cameraDenied && !sessionFailed,
            onARCoreAvailability = { unavailable = it },
            onCameraPermissionStateChanged = { cameraDenied = it != null },
            onSessionFailed = { sessionFailed = true },
            // Bound before the overlay comes back: it reads the points as soon as it is composed.
            onSessionCreated = { tape.bind(it) },
            onSessionResumed = { tape.bind(it); sessionFailed = false },
            arCoreAvailabilityOverlay = { state ->
                if (state.availability.offersManualEntry()) ManualArCard(state.availability, onBack)
                else ARCoreAvailabilityOverlay(state)
            },
            sessionConfiguration = { session, config -> configureTape(session, config) },
            onSessionUpdated = { session, frame -> tape.onFrame(session, frame) },
        )
        if (unavailable == null && !cameraDenied && !sessionFailed) {
            TapeOverlay(tape, unit, targets, onUse, onBack)
        } else {
            StatusBarScrim()
            OverlayBackButton(onClick = onBack, modifier = Modifier.statusBarsPadding().padding(12.dp))
        }
    }
}

/**
 * Everything drawn over the camera. Its own composable: it redraws on every ARCore frame, and the
 * AR scene above it does not recompose with it.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TapeOverlay(
    tape: TapeSession,
    unit: LengthUnit,
    targets: List<TapeTarget>,
    onUse: (TapeTarget, Float) -> Unit,
    onBack: () -> Unit,
) {
    val haptics = LocalHapticFeedback.current
    val used = remember { mutableStateListOf<TapeTarget>() }
    var lastUse by remember { mutableStateOf<Pair<TapeTarget, Float>?>(null) }
    var cardPx by remember { mutableIntStateOf(0) }
    val anchors = tape.anchors
    val aim = tape.aim
    val tracking = tape.tracking
    val viewSize = tape.viewSize
    val viewProjection = tape.viewProjection
    val add: () -> Unit = add@{
        if (tape.add()) haptics.performHapticFeedback(HapticFeedbackType.LongPress)
    }
    fun clear() = tape.clear()
    // A touch on the image is resolved on the next ARCore frame (a Frame only hit-tests while it
    // is the latest): the mark shows where it went, filled once a point landed there.
    val touch = tape.touch
    LaunchedEffect(touch) {
        if (touch?.landed == true) haptics.performHapticFeedback(HapticFeedbackType.LongPress)
        if (touch != null) { delay(700); if (tape.touch === touch) tape.touch = null }
    }

    Box(Modifier.fillMaxSize()) {
        // Under every control: the cards and the dock take their own touches first.
        Box(Modifier.fillMaxSize().pointerInput(Unit) {
            detectTapGestures { if (tape.anchors.size < 2) tape.touchAt(it) }
        })

        // What the anchors and the aim are on screen this frame (read, so each frame redraws).
        @Suppress("UNUSED_VARIABLE") val frame = tape.tick
        // A point ARCore lost for a moment keeps its last place and its slot: dropped, the tape read
        // as one end short and the next + cleared both. One lost for good leaves on the next frame.
        val held = anchors.filter { it.trackingState != TrackingState.STOPPED }
        val points = held.map { it.pose.toTapePoint() }
        // Both ends and the camera tracked, in the session on screen: only then is the length handed on.
        val canApply = tapeDecision(
            tape.session, tape.session, if (tracking) TapeTracking.TRACKING else TapeTracking.PAUSED,
            held.map { it.trackingState.toTapeTracking() },
        ).canApply
        val aimPoint = aim?.pose?.toTapePoint()
        val w = viewSize.width.toFloat()
        val h = viewSize.height.toFloat()
        // While the camera is lost the view is the last one it knew: the marks stay where they were.
        fun screen(p: TapePoint) = projectToView(viewProjection, p, w, h)?.let { Offset(it.first, it.second) }
        // The segment being drawn: both ends set, or the first end to where the dot aims.
        val end = when {
            points.size >= 2 -> points[1]
            points.size == 1 -> aimPoint
            else -> null
        }
        val start = points.firstOrNull()
        val lengthCm = if (start != null && end != null) tapeCm(start, end) else null
        val startPx = start?.let(::screen)
        val endPx = end?.let(::screen)
        val done = points.size >= 2
        // The measured card covers the bottom of the screen, where a door is touched at the foot of its
        // frame: then it goes to the top, so both points and the line stay in sight. Decided once per
        // measure (the points move with the phone; a card hopping up and down would be worse).
        val density = LocalDensity.current
        val topInset = WindowInsets.statusBars.getTop(density)
        val bottomInset = WindowInsets.navigationBars.getBottom(density)
        val cardOnTop = remember(done) {
            if (!done || startPx == null || endPx == null) return@remember false
            with(density) {
                val card = if (cardPx > 0) cardPx.toFloat() else CardGuess.toPx()
                resultCardOnTop(
                    ys = listOf(startPx.y, endPx.y, (startPx.y + endPx.y) / 2f - 24.dp.toPx()),
                    topTo = topInset + CardTopGap.toPx() + card,
                    bottomFrom = h - bottomInset - 16.dp.toPx() - card,
                )
            }
        }
        val resultCard: @Composable (Float) -> Unit = { cm ->
            val usable = usableTapeCm(cm)?.takeIf { canApply }
            OverMediaSurface(
                color = ArOverlay.Card,
                shape = StudioTokens.Shape.Md,
                modifier = Modifier.padding(horizontal = 16.dp).widthIn(max = 420.dp).onSizeChanged { cardPx = it.height },
            ) {
                // Five space targets must stay reachable with large text or a short screen.
                Column(Modifier.verticalScroll(rememberScrollState()).padding(start = 20.dp, end = 12.dp, top = 16.dp, bottom = 10.dp)) {
                    Text(formatLength(cm, unit), style = MaterialTheme.typography.headlineMedium)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        // Lost for a moment: the buttons wait, and this says what brings them back.
                        stringResource(if (canApply) R.string.tape_accuracy else R.string.tape_searching),
                        style = MaterialTheme.typography.bodySmall,
                        color = ArOverlay.ContentMuted,
                        modifier = Modifier.padding(end = 8.dp),
                    )
                    Spacer(Modifier.height(10.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        targets.forEach { target ->
                            StudioSecondaryButton(
                                text = stringResource(R.string.tape_use_as, stringResource(target.label())),
                                icon = if (target in used) Icons.Outlined.Check else null,
                                onClick = {
                                    val use = usable ?: return@StudioSecondaryButton
                                    onUse(target, use)
                                    if (target !in used) used += target
                                    lastUse = target to use
                                    clear()
                                },
                                enabled = usable != null,
                            )
                        }
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        TextButton(onClick = { clear() }, colors = ButtonDefaults.textButtonColors(contentColor = Color.White)) {
                            Text(stringResource(R.string.tape_again))
                        }
                    }
                }
            }
        }

        Canvas(Modifier.fillMaxSize()) {
            if (startPx != null && endPx != null) {
                drawLine(Color.Black.copy(alpha = 0.35f), startPx, endPx, strokeWidth = 7.dp.toPx(), cap = StrokeCap.Round)
                drawLine(Color.White, startPx, endPx, strokeWidth = 3.dp.toPx(), cap = StrokeCap.Round)
            }
            listOfNotNull(startPx, if (done) endPx else null).forEach {
                drawCircle(Color.White, 7.dp.toPx(), it)
                drawCircle(TapePoint, 4.5.dp.toPx(), it)
            }
            // The aim, in the middle: a ring, filled once it lands on a surface.
            if (!done) {
                val c = Offset(size.width / 2f, size.height / 2f)
                drawCircle(Color.Black.copy(alpha = 0.3f), 18.dp.toPx(), c, style = Stroke(4.dp.toPx()))
                drawCircle(Color.White, 18.dp.toPx(), c, style = Stroke(2.dp.toPx()))
                if (aimPoint != null) drawCircle(Color.White, 4.dp.toPx(), c)
            }
            touch?.let { t ->
                drawCircle(Color.Black.copy(alpha = 0.3f), 12.dp.toPx(), t.at, style = Stroke(4.dp.toPx()))
                drawCircle(Color.White, 12.dp.toPx(), t.at, style = Stroke(2.dp.toPx()))
                if (t.landed == true) {
                    drawCircle(ArOverlay.Content, 7.dp.toPx(), t.at)
                    drawCircle(TapePoint, 5.dp.toPx(), t.at)
                }
            }
        }

        // The length, on the line.
        if (lengthCm != null && startPx != null && endPx != null) {
            val mid = Offset((startPx.x + endPx.x) / 2f, (startPx.y + endPx.y) / 2f)
            OverMediaSurface(
                shape = StudioTokens.Shape.Pill,
                modifier = Modifier.layout { measurable, constraints ->
                    val p = measurable.measure(constraints.copy(minWidth = 0, minHeight = 0))
                    layout(constraints.maxWidth, constraints.maxHeight) {
                        // Just above the line's middle, never off the screen.
                        val x = (mid.x - p.width / 2f).coerceIn(0f, (constraints.maxWidth - p.width).toFloat())
                        val y = (mid.y - p.height - 10.dp.toPx()).coerceIn(0f, (constraints.maxHeight - p.height).toFloat())
                        p.place(x.roundToInt(), y.roundToInt())
                    }
                },
            ) {
                Text(
                    formatLength(lengthCm, unit),
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                )
            }
        }

        StatusBarScrim()
        OverlayBackButton(onClick = onBack, modifier = Modifier.statusBarsPadding().padding(12.dp))
        if (!cardOnTop) OverMediaSurface(
            modifier = Modifier.align(Alignment.TopCenter).formWidth().statusBarsPadding().padding(top = 12.dp, start = 72.dp, end = 72.dp),
            shape = StudioTokens.Shape.Sm,
        ) {
            Column(Modifier.padding(horizontal = 14.dp, vertical = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(stringResource(R.string.tape_title), style = MaterialTheme.typography.labelLarge)
                Text(
                    stringResource(
                        when {
                            done && canApply -> R.string.tape_pick_side
                            !tracking || done || aimPoint == null && points.isEmpty() -> R.string.tape_searching
                            points.isEmpty() -> R.string.tape_aim_first
                            else -> R.string.tape_aim_second
                        },
                    ),
                    style = MaterialTheme.typography.labelMedium,
                )
            }
        }

        Column(
            Modifier.align(Alignment.BottomCenter).formWidth().fillMaxWidth().navigationBarsPadding().padding(bottom = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            lastUse?.takeIf { !done && points.isEmpty() }?.let { (target, cm) ->
                OverMediaSurface(modifier = Modifier.padding(bottom = 16.dp), shape = StudioTokens.Shape.Sm) {
                    Text(
                        stringResource(R.string.tape_set, stringResource(target.label()), formatLength(cm, unit)),
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                    )
                }
            }
            AnimatedContent(
                when { !done -> TapeDock.Controls; cardOnTop -> TapeDock.Empty; else -> TapeDock.Card },
                label = "tape",
            ) { dock ->
                if (dock == TapeDock.Empty) {
                    Spacer(Modifier.height(0.dp))
                } else if (dock == TapeDock.Card) {
                    lengthCm?.let { resultCard(it) }
                } else {
                    ArToolbar {
                        OverlayIconButton(
                            onClick = { tape.undo() },
                            icon = Icons.AutoMirrored.Outlined.Undo,
                            label = stringResource(R.string.tape_undo),
                            enabled = anchors.isNotEmpty(),
                        )
                        OverlayShutter(
                            enabled = aimPoint != null,
                            label = stringResource(R.string.tape_add),
                            onClick = add,
                            icon = Icons.Outlined.Add,
                        )
                        if (used.isNotEmpty()) {
                            OverlayIconButton(onClick = onBack, icon = Icons.Outlined.Check, label = stringResource(R.string.tape_done))
                        } else {
                            Spacer(Modifier.size(StudioTokens.Component.ArDockItemSize))
                        }
                    }
                }
            }
        }

        AnimatedVisibility(
            done && cardOnTop,
            // Bounded by the navigation bar too: a tall card (large text) scrolls instead of going under it.
            modifier = Modifier.align(Alignment.TopCenter).formWidth().statusBarsPadding().padding(top = CardTopGap)
                .navigationBarsPadding().padding(bottom = 16.dp),
            enter = fadeIn(),
            exit = fadeOut(),
        ) {
            lengthCm?.let { resultCard(it) }
        }
    }
}

private val TapePoint = WifPalette.Dark.background

/** What the bottom of the tape shows: its controls, the measured card, or nothing (card on top). */
private enum class TapeDock { Controls, Card, Empty }

/** The measured card, when at the top: under the back button. */
private val CardTopGap = 68.dp

/** The measured card's height before it was ever laid out. */
private val CardGuess = 260.dp

/** Where the dot aims: a surface ARCore tracks, and the pose on it. */
private class Aim(val trackable: Trackable, val pose: Pose)

/** A touch on the camera image: where, and whether a point landed there (null while pending). */
private class Touch(val at: Offset, val landed: Boolean?)

/** The tape's state between ARCore frames and the overlay: written on frames, read by Compose. */
private class TapeSession {
    var viewSize by mutableStateOf(IntSize.Zero)
    var aim by mutableStateOf<Aim?>(null)
    var tracking by mutableStateOf(false)
    var tick by mutableIntStateOf(0)
    val anchors = mutableStateListOf<Anchor>()
    var touch by mutableStateOf<Touch?>(null)

    /** The AR session the points, the aim and the pending touch were taken in. */
    var session: Session? = null
        private set
    val viewProjection = FloatArray(16)
    private val view = FloatArray(16)
    private val projection = FloatArray(16)

    /**
     * The session now on screen. After a fatal error, Try again starts a new one: what the old
     * one gave is not asked for its state again, the session that made it is closed. The same
     * session back from the background keeps its points.
     */
    fun bind(current: Session) {
        if (tapeDecision(session, current, TapeTracking.PAUSED, emptyList()).forget) {
            forget()
            session = current
        }
    }

    fun onFrame(current: Session, frame: Frame) {
        bind(current)
        anchors.removeAll { it.trackingState == TrackingState.STOPPED }
        val camera = frame.camera
        tracking = camera.trackingState == TrackingState.TRACKING
        val size = viewSize
        if (tracking && size.width > 0) {
            aim = aimAt(frame, size.width / 2f, size.height / 2f)
            touch?.takeIf { it.landed == null }?.let { t ->
                val hit = aimAt(frame, t.at.x, t.at.y)
                touch = Touch(t.at, hit != null && anchors.size < 2 && addAt(hit))
            }
            camera.getViewMatrix(view, 0)
            camera.getProjectionMatrix(projection, 0, 0.05f, 100f)
            android.opengl.Matrix.multiplyMM(viewProjection, 0, projection, 0, view, 0)
        } else {
            aim = null
            touch?.takeIf { it.landed == null }?.let { touch = Touch(it.at, false) }
        }
        tick++
    }

    /** A point where the dot aims; a third one starts a new measure. False when nothing is aimed at. */
    fun add(): Boolean {
        val a = aim ?: return false
        if (anchors.size >= 2) clear()
        return addAt(a)
    }

    /** A point where the finger touched the image ([at] in view px), placed on the next frame. */
    fun touchAt(at: Offset) {
        touch = Touch(at, null)
    }

    private fun addAt(a: Aim): Boolean {
        val anchor = runCatching { a.trackable.createAnchor(a.pose) }.getOrNull() ?: return false
        anchors += anchor
        return true
    }

    /** A new measure in the same session: its points are given back to ARCore. */
    fun clear() {
        anchors.forEach { runCatching { it.detach() } }
        anchors.clear()
    }

    fun undo() {
        anchors.removeLastOrNull()?.let { runCatching { it.detach() } }
    }

    /**
     * The session is closed or closing: drop every reference to what it gave, without detaching.
     * SceneView releases the session's anchors with it and asks apps to discard theirs.
     */
    private fun forget() {
        anchors.clear()
        aim = null
        touch = null
        tracking = false
        session = null
    }
}

private fun TrackingState.toTapeTracking() = when (this) {
    TrackingState.TRACKING -> TapeTracking.TRACKING
    TrackingState.PAUSED -> TapeTracking.PAUSED
    TrackingState.STOPPED -> TapeTracking.STOPPED
}

private fun Pose.toTapePoint() = TapePoint(tx(), ty(), tz())

/**
 * The surface under the screen point ([x], [y] in view px): a plane inside its outline first, then
 * a depth point, then a feature point with a surface normal. Floors, walls, door frames and the
 * edges of furniture all show up as one of these.
 */
private fun aimAt(frame: Frame, x: Float, y: Float): Aim? = runCatching {
    frame.hitTest(x, y).firstOrNull { hit ->
        when (val t = hit.trackable) {
            is Plane -> t.trackingState == TrackingState.TRACKING && t.subsumedBy == null && t.isPoseInPolygon(hit.hitPose)
            is DepthPoint -> t.trackingState == TrackingState.TRACKING
            is Point -> t.trackingState == TrackingState.TRACKING &&
                t.orientationMode == Point.OrientationMode.ESTIMATED_SURFACE_NORMAL
            else -> false
        }
    }?.let { Aim(it.trackable, it.hitPose) }
}.getOrNull()

/** Floors and walls, and depth where the phone has it: the dot lands on more than the floor. */
private fun configureTape(session: Session, config: Config) {
    config.planeFindingMode = Config.PlaneFindingMode.HORIZONTAL_AND_VERTICAL
    config.focusMode = Config.FocusMode.AUTO
    config.instantPlacementMode = Config.InstantPlacementMode.DISABLED
    if (session.isDepthModeSupported(Config.DepthMode.AUTOMATIC)) config.depthMode = Config.DepthMode.AUTOMATIC
}

/** "width", "door height": the side a length goes to, as the buttons name it. */
fun TapeTarget.label(): Int = when (this) {
    TapeTarget.WIDTH -> R.string.tape_side_width
    TapeTarget.DEPTH -> R.string.tape_side_depth
    TapeTarget.HEIGHT -> R.string.tape_side_height
    TapeTarget.DOOR_WIDTH -> R.string.tape_side_door_width
    TapeTarget.DOOR_HEIGHT -> R.string.tape_side_door_height
    TapeTarget.BOOT_OPENING_WIDTH -> R.string.tape_side_boot_opening_width
    TapeTarget.BOOT_OPENING_HEIGHT -> R.string.tape_side_boot_opening_height
    TapeTarget.BOOT_SEATS_DOWN_LENGTH -> R.string.boot_length_seats_down
    TapeTarget.BOOT_LENGTH -> R.string.tape_side_boot_length
    TapeTarget.BOOT_WIDTH -> R.string.tape_side_boot_width
    TapeTarget.BOOT_HEIGHT -> R.string.tape_side_boot_height
    TapeTarget.HALL_WIDTH -> R.string.tape_side_hall_width
    TapeTarget.HALL_TURN_WIDTH -> R.string.tape_side_hall_turn_width
    TapeTarget.HALL_CEILING -> R.string.tape_side_hall_ceiling
    TapeTarget.CABIN_WIDTH -> R.string.tape_side_cabin_width
    TapeTarget.CABIN_DEPTH -> R.string.tape_side_cabin_depth
    TapeTarget.STAIRS_WIDTH -> R.string.hall_width
    TapeTarget.STAIRS_HEADROOM -> R.string.stairs_headroom
    TapeTarget.CABIN_HEIGHT -> R.string.tape_side_cabin_height
}
