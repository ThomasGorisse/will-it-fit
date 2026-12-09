package com.gorisse.thomas.willitfit.ui

import android.app.Activity
import android.opengl.Matrix
import android.os.SystemClock
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CenterFocusStrong
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Rotate90DegreesCw
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.google.ar.core.Anchor
import com.google.ar.core.Frame
import com.google.ar.core.Session
import com.google.ar.core.TrackingFailureReason
import com.google.ar.core.TrackingState
import com.gorisse.thomas.willitfit.R
import com.gorisse.thomas.willitfit.scene.FurnitureFabric
import com.gorisse.thomas.willitfit.capture.PhotoFailure
import com.gorisse.thomas.willitfit.capture.PhotoResult
import com.gorisse.thomas.willitfit.capture.captureScene
import com.gorisse.thomas.willitfit.capture.savePhoto
import com.gorisse.thomas.willitfit.capture.takePhoto
import com.gorisse.thomas.willitfit.fit.Dimensions
import com.gorisse.thomas.willitfit.fit.LengthUnit
import com.gorisse.thomas.willitfit.fit.formatDimensions
import com.gorisse.thomas.willitfit.fit.formatLength
import com.gorisse.thomas.willitfit.fit.toSize
import io.github.sceneview.DimensionMarks
import io.github.sceneview.DimensionTagClearance
import com.gorisse.thomas.willitfit.scene.Furniture
import com.gorisse.thomas.willitfit.scene.rememberFurnitureMaterialPool
import com.gorisse.thomas.willitfit.scene.UpdateFurnitureLook
import io.github.sceneview.ar.ARHapticFeedback
import io.github.sceneview.ar.AutoPlacementNode
import io.github.sceneview.ar.ARCoreAvailability
import io.github.sceneview.ar.AutoPlacementScene
import io.github.sceneview.ar.AutoPlacementState
import io.github.sceneview.ar.PlacementPhase
import io.github.sceneview.ar.rememberArGuidanceState
import io.github.sceneview.ar.replay.ARSessionProbe
import io.github.sceneview.ar.replay.LocalARSessionProbe
import io.github.sceneview.math.Position
import io.github.sceneview.rememberEngine
import io.github.sceneview.rememberMaterialLoader
import io.github.sceneview.rememberModelLoader
import kotlinx.coroutines.Job
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.sqrt
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File

/**
 * What the AR camera does: the object at real size. The two-point tape is its own screen
 * ([MeasureScreen]): it needs walls and depth, and no object in the way.
 */
enum class ArTool { OBJECT /*, MEASURE */ }

/**
 * Screen 2, "In my room". The object lands on the floor at real size by itself — no tap — with its
 * dimensions on the floor around it. Drag slides it, twist turns it; the size is locked.
 */
@Composable
fun ArScreen(
    dims: Dimensions,
    unit: LengthUnit,
    onBack: () -> Unit,
    onPhoto: (File) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val engine = rememberEngine()
    val modelLoader = rememberModelLoader(engine)
    val materialLoader = rememberMaterialLoader(engine)
    // Reuse loader-owned materials after disposal, while overlapping placements retain their
    // own opacity. The loader releases every pooled instance when this screen leaves.
    val furnitureMaterials = rememberFurnitureMaterialPool(materialLoader, FurnitureFabric)
    // Furniture never changes size in AR: pinch, double-tap and scaleTo are off.
    // The size is the answer here: the marks stay on whenever the object stands (#5209).
    val state = remember { AutoPlacementState().apply { allowsScaling = false; alwaysShowsDimensions = true } }
    ARHapticFeedback(state)
    @Suppress("UNUSED_VARIABLE") val tool = ArTool.OBJECT
    // Below a QA replay probe, if a harness provides one: ours passes everything on to it.
    val outerProbe = LocalARSessionProbe.current
    val camera = remember(outerProbe) { CameraWatch(outerProbe) }

    var capturing by remember { mutableStateOf(false) }
    // Where the shutter row (and its hint) begins, from the top of the screen: a tag on the floor
    // in front of the object slid under the buttons when the phone came close.
    var screenHeight by remember { mutableIntStateOf(0) }
    var controlsTop by remember { mutableFloatStateOf(Float.NaN) }
    // And where the back button and the title end: up close to a washer, its height tag grew
    // past them at the top of the screen.
    var backBottom by remember { mutableFloatStateOf(Float.NaN) }
    var titleBottom by remember { mutableFloatStateOf(Float.NaN) }
    val clearance = remember(camera) {
        DimensionTagClearance(
            screenY = camera::screenY,
            bottomLimit = {
                val h = screenHeight
                // A photo has no buttons over it: every tag stays in it.
                if (capturing || h <= 0 || controlsTop.isNaN()) -1f else 1f - 2f * controlsTop / h
            },
            topLimit = {
                val h = screenHeight
                val bar = maxOf(backBottom, titleBottom)
                if (capturing || h <= 0 || bar.isNaN()) 1f else 1f - 2f * bar / h
            },
        )
    }
    // The last photo that did not come out, and why: a card with Try again until it is dealt with.
    var photoFailure by remember { mutableStateOf<PhotoFailure?>(null) }
    var shot by remember { mutableStateOf<Job?>(null) }
    // SceneView draws its own card while ARCore cannot run ("Couldn't start AR" and its Try
    // again, install, update): ours stays away then, so the screen says one thing at a time.
    var availability by remember { mutableStateOf<ARCoreAvailability?>(null) }
    val arCoreCard = availability != null
    // Our own coaching card (WifCoachingOverlay) reads the same guidance SceneView's would, and
    // stays silent under the same cards: ARCore unavailable, camera refused.
    var cameraDenied by remember { mutableStateOf(false) }
    var trackingFailure by remember { mutableStateOf<TrackingFailureReason?>(null) }
    val guidance = rememberArGuidanceState(state, trackingFailureReason = trackingFailure)
    var showHint by remember { mutableStateOf(false) }
    LaunchedEffect(state.hasPlacement) {
        if (state.hasPlacement) { showHint = true; delay(4_000); showHint = false }
    }
    val placed = state.phase == PlacementPhase.PLACED || state.phase == PlacementPhase.ADJUSTING
    // The object landed on a bed or a table with no lower floor tracked yet (FloorRest, #83): a
    // card asks to point at the floor, until the user keeps it there or a floor shows up.
    var raised by remember { mutableStateOf(false) }
    var keptSurfaceY by remember(state.placementsCreated) { mutableStateOf<Float?>(null) }
    var visibleBaseY by remember(state.placementsCreated) { mutableStateOf<Float?>(null) }
    var visibleAnchor by remember(state.placementsCreated) { mutableStateOf<Anchor?>(null) }
    var keptAnchor by remember(state.placementsCreated) { mutableStateOf<Anchor?>(null) }
    // Seen on a 65" TV: the object slid off the side of the picture and nothing said how to get
    // it back. Out of the frame's middle for a moment, a Recenter button brings it in front.
    var outOfView by remember { mutableStateOf(false) }
    var showRecenter by remember { mutableStateOf(false) }
    LaunchedEffect(outOfView, state.phase) {
        if (outOfView && state.phase == PlacementPhase.PLACED) { delay(RECENTER_DELAY_MS); showRecenter = true }
        else showRecenter = false
    }
    val recenter: () -> Unit = {
        // The anchor goes and the search starts again from the middle of the view: the object
        // lands on the floor (or plane) the camera is looking at, at the same real size.
        showRecenter = false
        outOfView = false
        keptSurfaceY = null
        keptAnchor = null
        visibleBaseY = null
        visibleAnchor = null
        state.resetPlacement(SystemClock.uptimeMillis())
    }
    val scheme = MaterialTheme.colorScheme
    val name = objectName(dims)
    val summary = formatDimensions(dims, unit)
    val realSize = stringResource(R.string.ar_real_size, summary)
    val signature = stringResource(R.string.photo_signature)
    val shoot: () -> Unit = shoot@{
        val activity = context as? Activity ?: return@shoot
        if (shot?.isActive == true) return@shoot // one photo at a time, saving included
        photoFailure = null
        shot = scope.launch {
            val result = takePhoto(
                setBusy = { capturing = it },
                capture = { captureScene(activity) },
                save = { savePhoto(context, it, name, realSize, emptyList(), signature) },
            )
            when (result) {
                is PhotoResult.Success -> onPhoto(result.value)
                is PhotoResult.Failure -> photoFailure = result.reason
            }
        }
    }

    Box(Modifier.fillMaxSize().onSizeChanged { screenHeight = it.height }) {
        CompositionLocalProvider(LocalARSessionProbe provides camera) {
            AutoPlacementScene(
                assetReady = true,
                modifier = Modifier.fillMaxSize().then(if (availability.offersManualEntry()) Modifier.clearAndSetSemantics {} else Modifier),
                state = state,
                engine = engine,
                modelLoader = modelLoader,
                materialLoader = materialLoader,
                // SceneView's coaching drew its points in SceneView blue: ours is drawn below, in
                // the studio glass and Will It Fit's vermilion.
                coaching = false,
                coachingContentPadding = PaddingValues(bottom = CoachingBottom),
                // The light-estimated shadow fell on ARCore's plane polygons, which cut it with
                // hard straight edges and swung it away under a lamp: the object keeps only its
                // soft contact shadow, as Scene Viewer and AR Quick Look draw.
                groundShadows = false,
                onARCoreAvailability = { availability = it },
                onTrackingFailureChanged = { trackingFailure = it },
                onCameraPermissionStateChanged = { cameraDenied = it != null },
            ) { placement ->
                val furnitureLook = remember(placement, furnitureMaterials) { furnitureMaterials.acquire() }
                DisposableEffect(placement, furnitureMaterials) {
                    onDispose { furnitureMaterials.release(furnitureLook) }
                }
                // SceneView draws the contact shadow and the footprint ring for a sized node.
                AutoPlacementNode(placement, state, size = dims.toSize()) { opacity ->
                    // Every object stands on the floor (#83): set down on a bed or a table above
                    // the tracked floor, it goes down to it with its marks. `placement.pose` is no
                    // state: reading the phase recomposes this after each placement and each
                    // committed drag, and the floor and camera heights are states of their own.
                    @Suppress("UNUSED_VARIABLE") val phase = state.phase
                    val placedY = placement.pose.ty()
                    val keptY = FloorRest.keptHeight(
                        keptSurfaceY, moved = keptAnchor !== placement.anchor,
                    )
                    val drop = FloorRest.drop(state.floorHeight, placedY, keptY)
                    val onBed = FloorRest.looksRaised(state.floorHeight, state.cameraHeight, placedY)
                    SideEffect {
                        keptSurfaceY = keptY
                        visibleAnchor = placement.anchor
                        raised = onBed
                        visibleBaseY = placedY + drop
                        // SceneView's ring and shadow stay at the anchor, on the bed: once the
                        // object is down, it draws its own shadow on the floor and no ring.
                        state.showsSelectionRing = drop == 0f
                        state.showsContactShadow = drop == 0f
                    }
                    Node(position = Position(y = drop)) {
                    // Walk into the washer and its white top filled the whole screen: the object
                    // gives way when the phone comes within 15 cm of it and returns past 30 cm,
                    // leaving its lines and sizes to show where it stands.
                    var near by remember { mutableStateOf(false) }
                    val box by rememberUpdatedState(dims)
                    Node(apply = {
                        onFrame = {
                            // Both committed drags and accessibility moves replace the anchor; neither
                            // increments placementsCreated. A rotation keeps the same anchor.
                            keptSurfaceY = FloorRest.keptHeight(
                                keptSurfaceY, moved = keptAnchor !== placement.anchor,
                            )
                            val gap = gapToBox(getLocalPosition(camera.position()), box)
                            if (!near && gap < NEAR_HIDE_M) near = true
                            else if (near && gap > NEAR_SHOW_M) near = false
                            // The middle of the box, where it shows on the screen: off it, or
                            // behind the phone, the object is out of view.
                            val base = worldPosition
                            val centre = Position(base.x, base.y + box.heightCm / 200f, base.z)
                            outOfView = camera.isOutOfView(centre)
                        }
                    })
                    val presence by animateFloatAsState(if (near) 0f else 1f, tween(150), label = "near")
                    UpdateFurnitureLook(
                        furnitureLook, FurnitureFabric, opacity = opacity * presence, transparent = true,
                    )
                    // The marks wait for the object, should it still be loading.
                    var objectShown by remember { mutableStateOf(false) }
                    Furniture(dims, furnitureLook, contactShadow = drop != 0f, onShown = { objectShown = true })
                    if (objectShown && state.guide.dimensions) DimensionMarks(
                        size = dims.toSize(),
                        format = { formatLength(it * 100f, unit) },
                        lineColor = Color.White,
                        labelText = Color.White,
                        labelBackground = ArOverlay.Label,
                        selectable = true,
                        // Seen from behind or from the side, the tags read backwards ("mo 501"):
                        // they turn to the camera, as in the 3D room.
                        facing = camera::position,
                        clearance = clearance,
                    )
                    }
                }
            }
        }

        if (availability.offersManualEntry()) ManualArCard(availability, onBack)
        if (!capturing) {
            WifCoachingOverlay(
                guidance = guidance,
                trackingFailure = trackingFailure,
                suppressed = arCoreCard || cameraDenied || state.phase == PlacementPhase.CAMERA_ERROR,
                contentPadding = PaddingValues(top = 56.dp, bottom = CoachingBottom),
            )
            StatusBarScrim()
            OverlayBackButton(
                onClick = onBack,
                modifier = Modifier.statusBarsPadding().padding(12.dp)
                    .onGloballyPositioned { backBottom = it.positionInParent().y + it.size.height },
            )
            // One chip, one syntax: "1:1 · 87 × 37 × 33 in". The name and "real size" go to
            // TalkBack; the size is locked in AR, so the chip always reads 1:1.
            if (!arCoreCard && !cameraDenied && state.phase != PlacementPhase.CAMERA_ERROR) MeasureChip(
                dimensions = summary,
                realSize = true,
                description = "$name, $realSize",
                modifier = Modifier.align(Alignment.TopCenter).statusBarsPadding()
                    .padding(top = 20.dp, start = 72.dp, end = 72.dp)
                    .onGloballyPositioned { titleBottom = it.positionInParent().y + it.size.height },
            )

            if (!arCoreCard && !cameraDenied) Column(
                Modifier.align(Alignment.BottomCenter).formWidth().fillMaxWidth().navigationBarsPadding().padding(bottom = 16.dp)
                    .onGloballyPositioned { controlsTop = it.positionInParent().y },
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                // The states SceneView leaves to the app: no coaching runs then, so without a card
                // the camera just sat there with greyed buttons after 10 s without a floor.
                val card = if (arCoreCard) null else when (state.phase) {
                    PlacementPhase.NO_SURFACE -> ArCard.NO_FLOOR
                    PlacementPhase.RECOVERY_FAILED -> ArCard.LOST
                    PlacementPhase.CAMERA_ERROR -> ArCard.CAMERA
                    else -> if (raised && placed && keptSurfaceY == null) ArCard.RAISED else null
                }
                // A failed photo speaks only when the scene has nothing more urgent to say.
                val failure = photoFailure.takeIf { card == null && !arCoreCard }
                var shownFailure by remember { mutableStateOf(PhotoFailure.COPY_FAILED) }
                if (failure != null) shownFailure = failure
                AnimatedVisibility(
                    failure != null,
                    enter = fadeIn() + slideInVertically { it / 3 },
                    exit = fadeOut(),
                ) {
                    PhotoFailedCard(
                        reason = shownFailure,
                        onRetry = shoot,
                        onDismiss = { photoFailure = null },
                        retryEnabled = placed,
                    )
                }
                // Kept through the exit fade, so the card does not go blank while it leaves.
                var shownCard by remember { mutableStateOf(ArCard.NO_FLOOR) }
                if (card != null) shownCard = card
                AnimatedVisibility(
                    card != null,
                    enter = fadeIn() + slideInVertically { it / 3 },
                    exit = fadeOut(),
                ) {
                    StatusCard(
                        card = shownCard,
                        onKeepLooking = { state.keepScanning(SystemClock.uptimeMillis()) },
                        onPlaceAgain = recenter,
                        onBack = onBack,
                        onKeepHere = { keptAnchor = visibleAnchor; keptSurfaceY = visibleBaseY },
                    )
                }
                AnimatedVisibility(
                    showRecenter && !arCoreCard && !cameraDenied && card == null,
                    enter = fadeIn() + slideInVertically { it / 3 },
                    exit = fadeOut(),
                ) {
                    if (failure != null) StudioSecondaryButton(
                        text = stringResource(R.string.ar_recenter),
                        onClick = recenter,
                        icon = Icons.Outlined.CenterFocusStrong,
                        modifier = Modifier.padding(bottom = 16.dp),
                    ) else StudioPrimaryButton(
                        text = stringResource(R.string.ar_recenter),
                        onClick = recenter,
                        icon = Icons.Outlined.CenterFocusStrong,
                        overMedia = true,
                        modifier = Modifier.padding(bottom = 16.dp),
                    )
                }
                AnimatedVisibility(showHint && placed && !showRecenter && !arCoreCard && !cameraDenied, enter = fadeIn(), exit = fadeOut()) {
                    OverMediaSurface(modifier = Modifier.padding(bottom = 16.dp), shape = StudioTokens.Shape.Sm) {
                        Text(
                            stringResource(R.string.ar_hint_placed),
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                        )
                    }
                }
                // One floating toolbar for the camera's three controls (component 6), once there is
                // an object to turn or shoot: while the coaching or a card speaks, a bar of greyed
                // controls under it was dead weight (relecture Gemini, 29/11).
                AnimatedVisibility(
                    state.hasPlacement && !arCoreCard && !cameraDenied && card == null,
                    enter = fadeIn(StudioTokens.Motion.fast()) + slideInVertically(StudioTokens.Motion.enter()) { it / 2 },
                    exit = fadeOut(StudioTokens.Motion.fast()),
                ) {
                ArToolbar {
                    OverlayIconButton(
                        onClick = { state.rotateBy(90f) },
                        icon = Icons.Outlined.Rotate90DegreesCw,
                        label = stringResource(R.string.ar_turn),
                        enabled = placed,
                    )
                    OverlayShutter(
                        enabled = placed,
                        label = stringResource(R.string.ar_photo),
                        onClick = shoot,
                    )
                    // The same action as the Recenter button (the anchor goes, the object lands
                    // again in the middle of the view), under the same name: while that labelled
                    // button shows, this one steps aside so the screen offers it once.
                    Box(Modifier.size(StudioTokens.Component.ArDockItemSize)) {
                        androidx.compose.animation.AnimatedVisibility(!showRecenter, enter = fadeIn(), exit = fadeOut()) {
                            OverlayIconButton(
                                onClick = recenter,
                                icon = Icons.Outlined.Refresh,
                                label = stringResource(R.string.ar_recenter),
                                enabled = state.hasPlacement,
                            )
                        }
                    }
                }
                }
            }
        }
    }
}

/** Room the coaching card leaves for the toolbar and its cards at the bottom. */
private val CoachingBottom = 96.dp

/**
 * Where the AR camera stands, in the scene's world, for the tags to face it. AutoPlacementScene
 * keeps its camera node to itself; [ARSessionProbe] is SceneView's public per-frame hook, called on
 * the main thread after the scene is updated. Until the camera tracks, the tags look at eye height
 * in front of the origin; they only appear once an object is placed, which needs tracking.
 * A probe provided further up (a QA replay) still gets its dataset and every frame.
 */
private class CameraWatch(private val outer: ARSessionProbe?) : ARSessionProbe {
    private var last = Position(0f, 1.5f, 1f)
    private val view = FloatArray(16)
    private val projection = FloatArray(16)
    private val viewProjection = FloatArray(16)
    private val point = FloatArray(4)
    private val clip = FloatArray(4)
    private var projects = false
    fun position(): Position = last
    override val playbackDataset: File? get() = outer?.playbackDataset

    /**
     * How high [world] appears on the screen, -1 at the bottom edge and 1 at the top, or null
     * behind the camera or before it tracks.
     */
    fun screenY(world: Position): Float? = toClip(world)?.let { it[1] / it[3] }

    /**
     * Whether [world] is out of the middle of the picture: past [RECENTER_EDGE] of the way to an
     * edge, or behind the camera. False until the camera tracks.
     */
    fun isOutOfView(world: Position): Boolean {
        if (!projects) return false
        val c = toClip(world) ?: return true
        return abs(c[0] / c[3]) > RECENTER_EDGE || abs(c[1] / c[3]) > RECENTER_EDGE
    }

    private fun toClip(world: Position): FloatArray? {
        if (!projects) return null
        point[0] = world.x; point[1] = world.y; point[2] = world.z; point[3] = 1f
        Matrix.multiplyMV(clip, 0, viewProjection, 0, point, 0)
        return if (clip[3] > 0f) clip else null
    }

    override fun onSessionFrame(session: Session, frame: Frame, nodes: List<io.github.sceneview.node.Node>) {
        outer?.onSessionFrame(session, frame, nodes)
        val camera = frame.camera
        if (camera.trackingState != TrackingState.TRACKING) return
        val pose = camera.pose
        last = Position(pose.tx(), pose.ty(), pose.tz())
        camera.getViewMatrix(view, 0)
        camera.getProjectionMatrix(projection, 0, 0.05f, 100f)
        Matrix.multiplyMM(viewProjection, 0, projection, 0, view, 0)
        projects = true
    }
}

/** How far from the middle (1 = the edge) the object's centre may wander before Recenter shows. */
private const val RECENTER_EDGE = 0.8f
/** And for how long: a sweep of the phone across the room is not a lost object. */
private const val RECENTER_DELAY_MS = 800L

private const val NEAR_HIDE_M = 0.15f
private const val NEAR_SHOW_M = 0.30f

/**
 * How far [p] (metres, in the object's frame: bottom-centre at the origin, +Y up) is from the
 * object's box, 0 inside it.
 */
internal fun gapToBox(p: Position, dims: Dimensions): Float {
    val dx = max(abs(p.x) - dims.widthCm / 200f, 0f)
    val dy = max(max(-p.y, p.y - dims.heightCm / 100f), 0f)
    val dz = max(abs(p.z) - dims.depthCm / 200f, 0f)
    return sqrt(dx * dx + dy * dy + dz * dz)
}

private enum class ArCard { NO_FLOOR, LOST, CAMERA, RAISED }

/** What went wrong, in one line and one hint, with the way on: above the bottom bar. */
@Composable
private fun StatusCard(
    card: ArCard,
    onKeepLooking: () -> Unit,
    onPlaceAgain: () -> Unit,
    onBack: () -> Unit,
    onKeepHere: () -> Unit = {},
) {
    val (title, detail) = when (card) {
        ArCard.NO_FLOOR -> R.string.ar_no_floor_title to R.string.ar_no_floor_detail
        ArCard.LOST -> R.string.ar_lost_title to R.string.ar_lost_detail
        ArCard.CAMERA -> R.string.ar_camera_title to R.string.ar_camera_detail
        ArCard.RAISED -> R.string.ar_raised_title to R.string.ar_raised_detail
    }
    OverMediaSurface(
        color = ArOverlay.Card,
        shape = StudioTokens.Shape.Md,
        modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 16.dp).widthIn(max = 420.dp),
    ) {
        Column(Modifier.padding(start = 20.dp, end = 16.dp, top = 18.dp, bottom = 16.dp)) {
            Text(stringResource(title), style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(end = 8.dp))
            Spacer(Modifier.height(6.dp))
            Text(
                stringResource(detail),
                style = MaterialTheme.typography.bodyMedium,
                color = ArOverlay.ContentMuted,
                modifier = Modifier.padding(end = 8.dp),
            )
            Spacer(Modifier.height(8.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
                if (card != ArCard.CAMERA) {
                    // On a bed or a table, the way out is to keep the object there, not to leave.
                    val raisedCard = card == ArCard.RAISED
                    if (raisedCard) TextButton(
                        onClick = onKeepHere, colors = ButtonDefaults.textButtonColors(contentColor = Color.White),
                    ) {
                        Text(stringResource(R.string.ar_keep_here))
                    } else TextAction(text = stringResource(R.string.action_back), onClick = onBack, overMedia = true)
                    Spacer(Modifier.size(8.dp))
                }
                StudioPrimaryButton(
                    text = stringResource(
                        when (card) {
                            ArCard.NO_FLOOR -> R.string.ar_keep_looking
                            ArCard.LOST -> R.string.ar_reset
                            ArCard.CAMERA -> R.string.action_back
                            ArCard.RAISED -> R.string.ar_reset
                        },
                    ),
                    onClick = when (card) {
                        ArCard.NO_FLOOR -> onKeepLooking
                        ArCard.LOST -> onPlaceAgain
                        ArCard.CAMERA -> onBack
                        ArCard.RAISED -> onPlaceAgain
                    },
                    minHeight = 48.dp,
                    overMedia = true,
                )
            }
        }
    }
}
