package com.gorisse.thomas.willitfit.scene

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.setValue
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import com.gorisse.thomas.willitfit.fit.Carry
import com.gorisse.thomas.willitfit.fit.Dimensions
import com.gorisse.thomas.willitfit.fit.Space
import com.gorisse.thomas.willitfit.fit.Door
import com.gorisse.thomas.willitfit.fit.DoorLimit
import com.gorisse.thomas.willitfit.fit.DoorVerdict
import com.gorisse.thomas.willitfit.fit.LengthUnit
import com.gorisse.thomas.willitfit.fit.formatSignedMargin
import com.gorisse.thomas.willitfit.capture.FilmBeat
import com.gorisse.thomas.willitfit.fit.side
import com.gorisse.thomas.willitfit.fit.standing
import com.gorisse.thomas.willitfit.ui.WifPalette
import io.github.sceneview.SceneScope
import io.github.sceneview.rememberCameraNode
import io.github.sceneview.rememberRenderInvalidator
import io.github.sceneview.Aabb
import io.github.sceneview.SceneView
import io.github.sceneview.material.setColor
import io.github.sceneview.math.Position
import io.github.sceneview.math.Rotation
import io.github.sceneview.math.Size
import io.github.sceneview.rememberEngine
import io.github.sceneview.rememberEnvironment
import io.github.sceneview.rememberEnvironmentLoader
import io.github.sceneview.rememberMaterialLoader
import io.github.sceneview.rememberModelLoader
import io.github.sceneview.utils.SurfaceMirrorer
import kotlin.math.max
import kotlinx.coroutines.delay

/**
 * A wall with the door opening, and the object carried towards it the way the verdict says.
 * When it fits it slides through and comes back; when it does not, it stops against the frame.
 * [hold] stops it on that answer — in the doorway, or against the frame — for a picture.
 */
@Composable
internal fun DoorScene(
    dims: Dimensions,
    door: Door,
    verdict: DoorVerdict?,
    unit: LengthUnit,
    accent: Color,
    palette: RoomPalette,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(),
    hold: Boolean = false,
    prepared: DoorModel? = null,
    /** The yes rests on a typical height, not a measured one: the band is amber. */
    estimated: Boolean = false,
    /** The part of a film to act out, instead of the endless back and forth. */
    film: FilmBeat? = null,
    surfaceMirrorer: SurfaceMirrorer? = null,
) {
    val engine = prepared?.engine ?: rememberEngine()
    val modelLoader = prepared?.loader ?: rememberModelLoader(engine)
    val materialLoader = rememberMaterialLoader(engine)
    val furniture = if (prepared == null) rememberStageFurniture(modelLoader, dims) else prepared.furniture?.let {
        // Prepared on its legs: the same model does for the object carried without them.
        if (it.dims.standing() == dims.standing()) it.copy(dims = dims) else it
    }
    val shown = furniture?.dims ?: dims
    val pose = furniture.displayedVerdict(dims, verdict)

    val carry = pose?.carry ?: Carry.UPRIGHT
    val across = shown.side(carry.across) / 100f
    val up = shown.side(carry.up) / 100f
    val along = shown.side(carry.along) / 100f
    val dw = door.widthCm / 100f
    val dh = door.heightCm / 100f

    val fits = pose?.fits
    val progress = if (hold || film != null || fits == null) null else key(fits) { doorCarryProgress(fits) }
    val startZ = along / 2f + START_GAP
    val endZ = if (fits == true) -(along / 2f + 0.5f) else WALL_THICKNESS / 2f + along / 2f + 0.005f
    // Against the left jamb, so the whole margin, or everything too wide, is on one side: the band
    // drawn there is as wide as the number says.
    val sideX = if (pose?.limit == DoorLimit.WIDTH) (across - dw) / 2f + (if (pose.fits) JAMB_LINER else 0f) else 0f
    // StageCamera samples this centre on double tap. Only the moving node updates it.
    val carryFocus = remember(up, along, sideX) { Position(sideX, up / 2f, startZ) }

    // Frame between the buttons and the resting sheet. Keyboard movement translates the
    // surface without changing this aspect or starting a new camera glide.
    var viewSize by remember { mutableStateOf(IntSize.Zero) }
    val aspect = visibleViewAspect(viewSize, contentPadding)
    val reach = if (fits == false) across + 2f * sideX else across
    // The tag turns to the camera: as deep as it is wide.
    val tag = pose?.let { Aabb(tagPosition(it.limit, dw, dh, up), Position(TAG_W / 2f, TAG_H / 2f, TAG_W / 4f)) }
    val view = doorView(dw = dw, dh = dh, across = reach, up = up, along = along, aspect = aspect, tag = tag)
    val manipulator = rememberStageCamera(
        view.eye, view.target,
        contentKey = shown.stageKey(Space.DOOR),
        radius = dev.romainguy.kotlin.math.length(Position(shown.widthCm, shown.heightCm, shown.depthCm)) / 200f,
        focus = carryFocus,
        bounds = doorBoxes(dw, dh, reach, up, along, tag),
        aspect = aspect,
    )
    // The margin's tag turns to face this camera.
    val cameraNode = rememberCameraNode(engine)
    val environmentLoader = rememberEnvironmentLoader(engine)
    val environment = rememberEnvironment(environmentLoader)
    val centres = remember(aspect > 1f) {
        buildList {
            add(Position(0f, 0.001f, 1.2f))
            // A wide window can see past the main 6.5 × 6 m tile, left and in front.
            if (aspect > 1f) for (i in -3..1) for (j in 0..1) {
                if (i != 0 || j != 0) add(Position(i * PARQUET_W, 0.001f, 1.2f + j * PARQUET_D))
            }
        }
    }
    val decorFade = remember(modelLoader) { DecorFade() }
    val parquet = rememberStageDecor(modelLoader, palette, decorFade, centres.size)
    val lighting = parquet?.palette ?: palette
    val sun = rememberCheckSceneSun(engine, environment, lighting)
    var geometry by remember { mutableStateOf<FurnitureGeometry?>(null) }
    val invalidator = rememberRenderInvalidator()
    SceneCover(MaterialTheme.colorScheme.surface, geometry, modifier.onSizeChanged { viewSize = it }, contentPadding,
        readyToDraw = furniture != null && parquet != null, night = lighting.isNight, decorFade = decorFade,
        awaitPresentation = engine::awaitStageFrame,
        requestRender = invalidator::requestRender, resourcesReady = { !modelLoader.isLoading }) { onFrame ->
        SceneView(
            modifier = Modifier.fillMaxSize(),
            onFrame = onFrame,
            renderInvalidator = invalidator,
            engine = engine,
            modelLoader = modelLoader,
            materialLoader = materialLoader,
            autoCenterContent = false,
            contentPadding = contentPadding,
            cameraManipulator = manipulator,
            cameraNode = cameraNode,
            surfaceMirrorer = surfaceMirrorer,
            onGestureListener = stageGestures(manipulator),
            onTouchEvent = { e, hit -> manipulator.touch(e, hit); false },
            environmentLoader = environmentLoader,
            environment = environment,
            mainLightNode = sun,
            fillLightNode = rememberCheckSceneFill(engine, lighting),
        ) {
            val wall = remember(materialLoader) { materialLoader.createColorInstance(lighting.wall, roughness = 0.95f) }
            val floor = remember(materialLoader) { materialLoader.createColorInstance(lighting.floor, roughness = 0.5f) }
            val frame = remember(materialLoader) { materialLoader.createColorInstance(Color(0xFFF4F1EC), roughness = 0.45f) }
            val skirting = remember(materialLoader) { materialLoader.createColorInstance(lighting.skirting, roughness = 0.6f) }
            val leaf = remember(materialLoader) { materialLoader.createColorInstance(Color(0xFFEDE8E0), roughness = 0.5f) }
            val brass = remember(materialLoader) { materialLoader.createColorInstance(Color(0xFFB89A62), metallic = 0.8f, roughness = 0.35f) }
            val oak = remember(materialLoader) { materialLoader.createColorInstance(RoomOak, roughness = 0.55f) }
            SideEffect { wall.setColor(lighting.wall); floor.setColor(lighting.floor); skirting.setColor(lighting.skirting) }
            CubeNode(
                size = Size(OUTER_W, 0.04f, OUTER_W), position = Position(0f, -0.02f, 0f), materialInstance = floor,
                apply = { isShadowReceiver = true },
            )
            parquet?.models?.forEachIndexed { index, tile ->
                centres.getOrNull(index)?.let { Parquet(tile, it) }
            }
            // Tall and wide enough that the camera never sees past it, and a far wall in the next
            // room, so neither the top of the frame nor the doorway opens onto the void. Framed
            // between the buttons and the keyboard, the camera stands further back: at 10 m wide the
            // wall ended at the left edge.
            val wallW = 16f; val wallH = max(4.5f, dh + 0.4f)
            CubeNode(size = Size(wallW, wallH, WALL_THICKNESS), position = Position(0f, wallH / 2f, -3.6f), materialInstance = wall)
            val half = dw / 2f
            CubeNode(size = Size(wallW / 2f - half, wallH, WALL_THICKNESS), position = Position(-(half + (wallW / 2f - half) / 2f), wallH / 2f, 0f), materialInstance = wall)
            CubeNode(size = Size(wallW / 2f - half, wallH, WALL_THICKNESS), position = Position(half + (wallW / 2f - half) / 2f, wallH / 2f, 0f), materialInstance = wall)
            CubeNode(size = Size(dw, wallH - dh, WALL_THICKNESS), position = Position(0f, dh + (wallH - dh) / 2f, 0f), materialInstance = wall)
            // The same wall, higher and wider, out of the light's way (no shadow cast), so the light
            // through the doorway stays as it was. Above the keyboard the camera stands so far back
            // that a 16 × 4.5 m wall still left a black corner at the top left (3.0.5, Pixel 9).
            val sideW = (OUTER_W - wallW) / 2f
            CubeNode(
                size = Size(OUTER_W, OUTER_H - wallH, WALL_THICKNESS), position = Position(0f, wallH + (OUTER_H - wallH) / 2f, 0f),
                materialInstance = wall, apply = { isShadowCaster = false },
            )
            CubeNode(
                size = Size(sideW, wallH, WALL_THICKNESS), position = Position(-(wallW / 2f + sideW / 2f), wallH / 2f, 0f),
                materialInstance = wall, apply = { isShadowCaster = false },
            )
            CubeNode(
                size = Size(sideW, wallH, WALL_THICKNESS), position = Position(wallW / 2f + sideW / 2f, wallH / 2f, 0f),
                materialInstance = wall, apply = { isShadowCaster = false },
            )
            // A doorway, not a white frame on a board: casing standing proud of the wall on both
            // faces, the jambs lining the opening, an oak threshold, skirting along the wall, and the
            // door itself, open into the next room, with its handle.
            val t = WALL_THICKNESS
            val cw = 0.07f // casing width
            for (face in listOf(1f, -1f)) {
                val z = face * (t / 2f + 0.009f)
                CubeNode(size = Size(cw, dh + cw, 0.018f), position = Position(-half - cw / 2f, (dh + cw) / 2f, z), materialInstance = frame)
                CubeNode(size = Size(cw, dh + cw, 0.018f), position = Position(half + cw / 2f, (dh + cw) / 2f, z), materialInstance = frame)
                CubeNode(size = Size(dw + 2f * cw, cw, 0.018f), position = Position(0f, dh + cw / 2f, z), materialInstance = frame)
                // Skirting, stopping at the casing.
                val run = wallW / 2f - half - cw
                CubeNode(size = Size(run, 0.08f, 0.014f), position = Position(-(half + cw + run / 2f), 0.04f, face * (t / 2f + 0.007f)), materialInstance = skirting)
                CubeNode(size = Size(run, 0.08f, 0.014f), position = Position(half + cw + run / 2f, 0.04f, face * (t / 2f + 0.007f)), materialInstance = skirting)
            }
            // Jamb liners 2 mm thin, so the opening stays the width typed.
            CubeNode(size = Size(0.002f, dh, t), position = Position(-half + 0.001f, dh / 2f, 0f), materialInstance = frame)
            CubeNode(size = Size(0.002f, dh, t), position = Position(half - 0.001f, dh / 2f, 0f), materialInstance = frame)
            CubeNode(size = Size(dw, 0.002f, t), position = Position(0f, dh - 0.001f, 0f), materialInstance = frame)
            CubeNode(size = Size(dw, 0.003f, t + 0.02f), position = Position(0f, 0.0015f, 0f), materialInstance = oak)
            // The door, hinged on the left jamb at the far face and swung open past square, along the
            // next room's side of the wall: seen through the opening, never in the object's way.
            Node(position = Position(-half - 0.005f, 0f, -t / 2f), rotation = Rotation(y = 105f)) {
                val leafW = dw - 0.02f
                CubeNode(size = Size(leafW, dh - 0.01f, 0.04f), position = Position(leafW / 2f, (dh - 0.01f) / 2f, -0.02f), materialInstance = leaf)
                CylinderNode(radius = 0.009f, height = 0.13f, position = Position(leafW - 0.07f, 1.02f, 0.012f), rotation = Rotation(z = 90f), materialInstance = brass)
                CylinderNode(radius = 0.009f, height = 0.13f, position = Position(leafW - 0.07f, 1.02f, -0.052f), rotation = Rotation(z = 90f), materialInstance = brass)
            }
            // A light switch beside the frame, at hand height: the scale of a real wall.
            CubeNode(size = Size(0.08f, 0.08f, 0.01f), position = Position(half + cw + 0.16f, 1.1f, t / 2f + 0.005f), materialInstance = frame)

            pose?.let { MarginBand(it, estimated, dw, dh, up, unit, lighting.isNight, cameraPosition = { cameraNode.worldPosition }) }

            // The object in the room's own cloth and wood, whatever the answer: in brick, a bed on its
            // side looked like a red-sided prototype box. The answer is the sheet's, and the stop.
            val look = rememberFurnitureLook(accent, roomLit = true)
            // Where a film left the object, metres: the next beat goes on from there.
            val filmZ = remember { floatArrayOf(startZ) }
            // Carried: lifted by half its "up" side, turned about its own centre.
            Node(position = Position(sideX, up / 2f, if (film == null) startZ else filmZ[0])) {
                val carrier = parentNode
                LaunchedEffect(carrier, film, up, along, fits, sideX) {
                    if (film == null) { filmZ[0] = startZ; return@LaunchedEffect }
                    fun place(z: Float) {
                        filmZ[0] = z
                        carryFocus.z = z
                        carrier.position = carryFocus.copy()
                    }
                    suspend fun carry(to: Float, millis: Int) =
                        animate(filmZ[0], to, animationSpec = tween(millis, easing = FastOutSlowInEasing)) { z, _ -> place(z) }
                    when (film) {
                        FilmBeat.WAIT -> place(startZ)
                        FilmBeat.BLOCKED -> { place(startZ); carry(endZ, 1_100) }
                        FilmBeat.THROUGH -> {
                            // From where it stands: against the frame once its legs are off, or the start.
                            place(filmZ[0])
                            delay(650) // The legs slide off first.
                            carry(0f, 1_250)
                            delay(900)
                            carry(endZ, 950)
                        }
                    }
                }
                LaunchedEffect(carrier, progress, up, along, fits, sideX, film) {
                    if (film != null) return@LaunchedEffect
                    // Observe the animation outside composition. Only the carrier's transform
                    // and the double-tap focus move; the rest of the room has no frame input.
                    val heldProgress = when (fits) {
                        null -> 0f // Wait at the start without demonstrating the previous result.
                        true -> 0.5f
                        false -> 1f
                    }
                    snapshotFlow { progress?.value ?: heldProgress }.collect { at ->
                        carryFocus.z = startZ + (endZ - startZ) * at
                        if (carrier.position != carryFocus) carrier.position = carryFocus.copy()
                    }
                }
                Node(rotation = outerRotation(carry)) {
                    Node(rotation = innerRotation(carry)) {
                        Node(position = Position(0f, -shown.heightCm / 200f, 0f)) {
                            StageObject(furniture, shown, look, onShown = { geometry = it })
                        }
                    }
                }
            }
        }
    }
}

/**
 * The answer's number, at its real size on the door: the free space in the opening, or the part of
 * the object that the frame stops. A band the height of the door beside the object, or the width of
 * the door above it, whichever side decides.
 */
@Composable
private fun SceneScope.MarginBand(
    verdict: DoorVerdict, estimated: Boolean, dw: Float, dh: Float, up: Float, unit: LengthUnit, night: Boolean, cameraPosition: () -> Position,
) {
    val palette = if (night) WifPalette.Dark else WifPalette.Light
    val color = if (verdict.isTight || (estimated && verdict.fits)) palette.estBorder else palette.verdictColor(verdict.fits, false)
    val band = remember(materialLoader) { materialLoader.createUnlitColorInstance(color.copy(alpha = 0.45f)) }
    val edge = remember(materialLoader) { materialLoader.createUnlitColorInstance(color) }
    SideEffect { band.setColor(color.copy(alpha = 0.45f)); edge.setColor(color) }
    // Thinner than this, a line still shows where it touches.
    val gap = max(kotlin.math.abs(verdict.marginCm) / 100f, 0.004f)
    // Just proud of the casing, clear of its face.
    val z = WALL_THICKNESS / 2f + 0.024f
    val line = 0.006f
    if (verdict.limit == DoorLimit.WIDTH) {
        val from = if (verdict.fits) dw / 2f - gap else dw / 2f
        CubeNode(size = Size(gap, dh, 0.002f), position = Position(from + gap / 2f, dh / 2f, z), materialInstance = band, apply = { isShadowCaster = false })
        for (x in listOf(from, from + gap)) {
            CubeNode(size = Size(line, dh, 0.004f), position = Position(x, dh / 2f, z), materialInstance = edge, apply = { isShadowCaster = false })
        }
    } else {
        val from = if (verdict.fits) dh - gap else dh
        CubeNode(size = Size(dw, gap, 0.002f), position = Position(0f, from + gap / 2f, z), materialInstance = band, apply = { isShadowCaster = false })
        for (y in listOf(from, from + gap)) {
            CubeNode(size = Size(dw, line, 0.004f), position = Position(0f, y, z), materialInstance = edge, apply = { isShadowCaster = false })
        }
    }
    TextNode(
        text = formatSignedMargin(verdict.marginCm, unit),
        // Read across the room, on a phone: the figure fills its tag.
        fontSize = 88f,
        widthMeters = TAG_W, heightMeters = TAG_H,
        position = tagPosition(verdict.limit, dw, dh, up),
        textColor = Color.White.toArgb(),
        backgroundColor = Color(0xF0171411).toArgb(),
        cameraPositionProvider = cameraPosition,
    )
}

/** The margin's tag, metres. */
internal const val TAG_W = 0.76f
internal const val TAG_H = 0.19f
private const val TAG_CLEAR = 0.274f

/**
 * By the band, above a low object; over the lintel, and over the object, when a tall one would go
 * through the tag. Off the wall by more than half its width turned to the camera would take: any
 * closer, its far end goes into the wall and the figure loses its unit.
 */
internal fun tagPosition(limit: DoorLimit, dw: Float, dh: Float, up: Float): Position =
    if (limit == DoorLimit.HEIGHT || up > dh * 0.72f) Position(0f, max(dh, up) + 0.2f, WALL_THICKNESS / 2f + TAG_CLEAR)
    else Position(dw / 2f - 0.2f, dh * 0.82f, WALL_THICKNESS / 2f + TAG_CLEAR)

/** Travel along the clear path or up to the point of contact with the door frame. */
@Composable
private fun doorCarryProgress(fits: Boolean) =
    rememberInfiniteTransition(label = "carry").animateFloat(
        initialValue = 0f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            keyframes {
                durationMillis = 5600
                0f at 0
                0f at 700
                if (fits) {
                    // A beat in the doorway, framed by it: that is the answer to the question.
                    0.5f at 2100 using FastOutSlowInEasing
                    0.5f at 3100
                    1f at 4200 using FastOutSlowInEasing
                    1f at 4800
                } else {
                    1f at 3000 using FastOutSlowInEasing
                    1f at 4300
                }
                0f at 5600 using FastOutSlowInEasing
            },
            RepeatMode.Restart,
        ),
        label = "progress",
    )

internal const val WALL_THICKNESS = 0.12f

/** The door's frame above the opening, metres. */
private const val FRAME_TOP = 0.06f

/** The jamb liners stand this far inside the opening, metres. */
private const val JAMB_LINER = 0.002f

/**
 * How far the wall and the floor reach, metres: past anything the camera sees, keyboard up. At
 * 48 m a landscape tablet still saw past the wall's end, a black corner at the top left.
 */
private const val OUTER_W = 96f

/** The parquet model's width and depth (tools/furniture, FLOOR_SIZE), metres. */
private const val PARQUET_W = 6.5f
private const val PARQUET_D = 6f
private const val OUTER_H = 16f

/** Where the camera stands and what it looks at. */
internal data class DoorView(val eye: Position, val target: Position)

/**
 * From the front-right and above, looking over the object into the doorway: where the camera
 * stands for the doorway and the object's whole path up to it to fill the visible area, [aspect]
 * wide for 1 high. Before, a fixed distance from the object's length left a bed carried on its
 * side cut at the left edge, and the keyboard cut the top of the door.
 *
 * The object starts [START_GAP] in front of the wall, so its near end is [along] further, and it
 * is [across] wide and [up] high; the frame stands just outside the opening. Room is kept at the
 * top for the back and share buttons.
 */
internal fun doorView(dw: Float, dh: Float, across: Float, up: Float, along: Float, aspect: Float, tag: Aabb? = null): DoorView =
    fitStage(doorBoxes(dw, dh, across, up, along, tag), VIEW_DIRECTION, aspect)?.let { DoorView(it.eye, it.target) }
        ?: DoorView(eye = Position(2f, 2.5f, along + 4f), target = Position(0f, dh * 0.42f, along * 0.3f))

/** What has to be seen whole: the door in its frame, the object's path up to it, and the margin's tag. */
internal fun doorBoxes(dw: Float, dh: Float, across: Float, up: Float, along: Float, tag: Aabb? = null): List<Aabb> {
    val halfW = max(dw / 2f + FRAME_TOP, across / 2f)
    val back = WALL_THICKNESS / 2f + 0.015f
    val front = along + START_GAP
    return listOfNotNull(
        Aabb(Position(0f, (dh + FRAME_TOP) / 2f, 0f), Position(halfW, (dh + FRAME_TOP) / 2f, back)),
        Aabb(Position(0f, up / 2f, (front - back) / 2f), Position(halfW, up / 2f, (front + back) / 2f)),
        tag,
    )
}

/** Front-right and above, a three-quarter view down into the doorway. */
internal val VIEW_DIRECTION = Position(-0.42f, -0.42f, -0.8f)

/** SceneView's default lens, which this scene keeps. */
internal const val DEFAULT_FOCAL_LENGTH_MM = 28.0

/** The gap between the wall and the object's far end where it starts, metres. */
internal const val START_GAP = 0.3f

// Object axes: x = width, y = height, z = depth. Inner rotation first, then the outer yaw.
// See Carry: each maps (across, up, along) onto world (x, y, z).
internal fun innerRotation(c: Carry): Rotation = when (c) {
    Carry.UPRIGHT, Carry.UPRIGHT_SIDEWAYS -> Rotation()
    Carry.ON_ITS_SIDE, Carry.ON_ITS_SIDE_SIDEWAYS -> Rotation(z = 90f)
    Carry.ON_ITS_BACK, Carry.ON_ITS_BACK_SIDEWAYS -> Rotation(x = -90f)
}

internal fun outerRotation(c: Carry): Rotation = when (c) {
    Carry.UPRIGHT, Carry.ON_ITS_SIDE, Carry.ON_ITS_BACK -> Rotation()
    Carry.UPRIGHT_SIDEWAYS, Carry.ON_ITS_SIDE_SIDEWAYS, Carry.ON_ITS_BACK_SIDEWAYS -> Rotation(y = 90f)
}
