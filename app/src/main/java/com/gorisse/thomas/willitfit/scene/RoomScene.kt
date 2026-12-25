package com.gorisse.thomas.willitfit.scene

import com.gorisse.thomas.willitfit.ui.SceneColors
import com.gorisse.thomas.willitfit.ui.WifPalette

import androidx.compose.runtime.key
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.dp
import io.github.sceneview.rememberRenderInvalidator
import io.github.sceneview.model.ModelInstance
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import com.google.android.filament.LightManager
import com.gorisse.thomas.willitfit.fit.Dimensions
import com.gorisse.thomas.willitfit.fit.formatLength
import com.gorisse.thomas.willitfit.fit.toSize
import com.gorisse.thomas.willitfit.fit.LengthUnit
import com.gorisse.thomas.willitfit.fit.shape
import io.github.sceneview.SceneScope
import io.github.sceneview.SceneView
import io.github.sceneview.material.setColor
import io.github.sceneview.DimensionMarks
import io.github.sceneview.math.Direction
import io.github.sceneview.math.Position
import io.github.sceneview.math.Rotation
import io.github.sceneview.math.Scale
import io.github.sceneview.math.Size
import io.github.sceneview.rememberCameraNode
import io.github.sceneview.rememberEngine
import io.github.sceneview.rememberEnvironment
import io.github.sceneview.rememberEnvironmentLoader
import io.github.sceneview.rememberFillLightNode
import io.github.sceneview.rememberView
import io.github.sceneview.DEFAULT_FILL_LIGHT_INTENSITY
import com.google.android.filament.Colors
import io.github.sceneview.rememberMainLightNode
import io.github.sceneview.rememberMaterialLoader
import io.github.sceneview.rememberModelLoader
import kotlin.math.max
import kotlin.math.sin
import kotlin.math.sqrt

/** Room colours. Day for the light theme, a lamp-lit evening for the dark one. */
data class RoomPalette(
    val wall: Color,
    val floor: Color,
    val skirting: Color,
    val window: Color,
    val lamp: Color,
    val rug: Color,
    val curtain: Color,
    val isNight: Boolean,
    /** The hallway plan's walls, their outline and its writing (2D, drawn). */
    val planWall: Color,
    val planLine: Color,
    val planInk: Color,
    /** The ground the car stands on in the boot check. */
    val ground: Color,
) {
    companion object {
        val Day = RoomPalette(
            wall = Color(0xFFF5E9D9), floor = Color(0xFFB59C80), skirting = Color(0xFFF7F4EF),
            window = Color(0xFFFFF7E6), lamp = Color(0xFFFFE2B0), rug = Color(0xFFC4B8A6),
            curtain = Color(0xFFF2EADF), isNight = false,
            planWall = Color(0xFFE4D6C3), planLine = Color(0xFF8A7866), planInk = Color(0xFF3B3129),
            ground = Color(0xFFB6B2AA),
        )
        val Night = RoomPalette(
            // Warm taupe walls, a dusky window and a dim rug: lamp-lit, not a cold grey box.
            wall = Color(0xFF7A6656), floor = Color(0xFF6E5038), skirting = Color(0xFF7A6C60),
            window = Color(0xFF2C3646), lamp = Color(0xFFFFC27A), rug = Color(0xFF6B5F52),
            curtain = Color(0xFF7C6C5C), isNight = true,
            planWall = Color(0xFF3A2F27), planLine = Color(0xFF221B16), planInk = Color(0xFFF3E9DD),
            ground = Color(0xFF514D48),
        )

        /**
         * The fit screens' stage (door, boot, hallway, lift) in the 2026 palette: warm stone by
         * day, warm basalt by night, instead of the cream and brown taupe the home room keeps.
         */
        val FitDay = Day.copy(
            wall = SceneColors.StageLight, floor = Color(0xFFCFCBC2), skirting = WifPalette.Light.canvas,
            planWall = WifPalette.Light.canvas, planLine = Color(0xFF8C867C), planInk = Color(0xFF191816),
            ground = Color(0xFFC9C5BC),
        )
        val FitNight = Night.copy(
            wall = SceneColors.StageDark, floor = Color(0xFF4E4A44), skirting = Color(0xFF726C64),
            planWall = Color(0xFF1E1C19), planLine = WifPalette.Dark.canvas, planInk = Color(0xFFF3F0EA),
            ground = Color(0xFF3E3A35),
        )
    }
}

// The room is fixed; the object stands against the back wall, as you would push it.
/**
 * Where the floor lamp stands, metres right of the object's centre, for an object [width] wide
 * with tags at [labelScale]: past the height post (OFFSET 7 cm + heightOffset 20 cm out from the
 * side), the depth tag beyond it (3 cm gap, one tag wide, turned to the camera) and the lamp's
 * 14 cm foot, with a few centimetres to spare.
 */
internal fun lampX(width: Float, labelScale: Float): Float =
    width / 2f + 0.07f + 0.2f + 0.03f + 0.34f * labelScale + 0.18f

private const val BACK_WALL_Z = -1.5f
private const val LEFT_WALL_X = -2.3f
private const val ROOM_WIDTH = 6.5f
private const val ROOM_DEPTH = 6f
// 3.8 m, not 3: framing a 2 m wardrobe on a tall phone (20:9, the Pixel 9), the camera rises
// and looked over a 3 m wall into the black, a dark band under the status bar.
private const val WALL_HEIGHT = 3.8f
private const val WALL_T = 0.1f

/** The room's width, floor depth and wall height; [Large] for the wide windows (see [RoomFrame]). */
internal class RoomSize(across: Int, front: Int, val height: Float) {
    val width = across * ROOM_WIDTH
    val depth = front * ROOM_DEPTH

    /** The modelled planks come in one 6.5 × 6 m tile: the centre of each one the floor takes. */
    val floorTiles = List(across * front) { i ->
        Position(LEFT_WALL_X + (i % across + 0.5f) * ROOM_WIDTH, 0.001f, BACK_WALL_Z + (i / across + 0.5f) * ROOM_DEPTH)
    }

    companion object {
        val Phone = RoomSize(across = 1, front = 1, height = WALL_HEIGHT)

        /** Beside the pane the camera steps back, and the window shows past the pane: more room. */
        val Large = RoomSize(across = 2, front = 2, height = 6.5f)
    }
}

/**
 * How wide the object with its tags is as the camera sees it, against how tall, in metres. On a
 * phone the larger of the two sets the camera's distance. Beside a pane, a strip can be left much
 * narrower than it is high: the width then counts for more, or the ends of a sofa are cut off.
 */
internal class RoomFrame(width: Float, depth: Float, height: Float, tagReach: Float) {
    private val wide = 0.91f * width + 0.41f * depth + 0.45f * tagReach
    private val tall = height + 0.27f * depth + 0.3f
    val seen = max(wide, tall)

    /** [stage] is the width over the height of the strip beside the pane; null without a pane. */
    fun seenIn(stage: Float?): Float =
        if (stage == null) seen else max(wide * (STAGE_ASPECT / stage).coerceIn(1f, 3.5f), tall)

    private companion object {
        /** The strip that shows the width as it is, with a small margin at both ends. */
        const val STAGE_ASPECT = 0.95f
    }
}

/**
 * The first screen: a room corner, the object standing in it at its size with its dimensions
 * written on the floor. One finger turns around it, a pinch comes closer. Each new size grows
 * the object into place; until the first touch the room sways a few degrees so it never reads as
 * a still image.
 */
@Composable
fun RoomScene(
    dims: Dimensions,
    unit: LengthUnit,
    accent: Color,
    palette: RoomPalette,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(),
    selection: Dimensions = dims,
) {
    val engine = rememberEngine()
    val modelLoader = rememberModelLoader(engine)
    val materialLoader = rememberMaterialLoader(engine)

    val furniture = rememberStageFurniture(modelLoader, dims, warmUp = true)
    // Keep the old footprint, shadow and labels together until the next object is drawable.
    // The camera still starts its glide as soon as the user picks a preset.
    val visible = furniture?.dims ?: dims
    val file = modelFile(visible.shape, visible.presetId)
    // Resize edits smoothly, but never squash a new bed into the previous sofa's bounds.
    val shown = key(file) {
        val spec = spring<Float>(dampingRatio = 0.72f, stiffness = Spring.StiffnessLow)
        val w by animateFloatAsState(visible.widthCm, spec, label = "w")
        val d by animateFloatAsState(visible.depthCm, spec, label = "d")
        val h by animateFloatAsState(visible.heightCm, spec, label = "h")
        visible.copy(widthCm = w, depthCm = d, heightCm = h)
    }

    var geometry by remember { mutableStateOf<FurnitureGeometry?>(null) }
    val objectShown = geometry != null

    val pop = remember { Animatable(1f) }
    LaunchedEffect(file, objectShown) {
        if (!objectShown) return@LaunchedEffect
        pop.snapTo(0.82f)
        pop.animateTo(1f, spring(dampingRatio = 0.5f, stiffness = Spring.StiffnessMediumLow))
    }

    // Object pushed against the back wall, centred left-right.
    val wallZ = BACK_WALL_Z + WALL_T / 2f + 0.04f
    val objZ = wallZ + dims.depthCm / 200f
    val visibleZ = wallZ + visible.depthCm / 200f
    val size = max(dims.widthCm, max(dims.depthCm, dims.heightCm)) / 100f
    // The tags grow with the object, to stay readable from the step back the camera takes.
    val labelScale = (size / 1.4f).coerceIn(1f, 1.8f)
    // Near eye level and three-quarter front, like the product shot of the target picture.
    // Framed on what the camera actually sees: the width and depth as they turn towards it, or
    // the height with its tag on top, whichever is larger; deep objects (a bed) come nearer the
    // lens at the front, so they stand further back. Aimed a little right of the object, so it
    // sits left of centre and its depth and height tags keep the room on the right.
    val ow = dims.widthCm / 100f; val od = dims.depthCm / 100f; val oh = dims.heightCm / 100f
    // The depth tag reaches past the object's right side: the height post (7 + 20 cm out), a
    // 3 cm gap, then the tag itself. Left out of the framing, it ran off the right edge on wide
    // objects ("105 cm" of the bike, "29 cm" of the 65" TV, Pixel 9 and 4a, 2026-11-29).
    val tagReach = 0.3f + 0.34f * labelScale
    val frame = RoomFrame(ow, od, oh, tagReach)
    val seen = frame.seen
    // Taller, narrower phones (a Pixel 4a or 9, about 2.2:1) see less width than a 2:1 screen,
    // so the camera steps back in proportion and the object and its tags keep their margins.
    // The whole window, edge to edge: screenHeightDp leaves the system bars out and reads 2:1.
    val window = LocalWindowInfo.current.containerSize
    val narrow = (window.height.toFloat() / window.width.coerceAtLeast(1)).coerceIn(2f, 2.6f) / 2f
    val paneBeside = contentPadding.calculateEndPadding(LocalLayoutDirection.current) > 0.dp
    val stage = if (paneBeside) visibleViewAspect(window, contentPadding) else null
    // A step further back than a product shot: the room (rug, lamp, window) gives the scale.
    val dist = (1.2f * frame.seenIn(stage) + 0.5f * od + 0.9f) * narrow * 1.1f
    val target = Position(0.11f * seen + 0.3f * tagReach, oh * 0.5f, objZ)
    val dir = Triple(0.45f, 0.3f, 1f).let { (x, y, z) ->
        val n = sqrt(x * x + y * y + z * z); Triple(x / n, y / n, z / n)
    }
    val eye = Position(target.x + dir.first * dist, target.y + dir.second * dist, target.z + dir.third * dist)
    val manipulator = rememberStageCamera(
        eye, target, dev.romainguy.kotlin.math.length(Position(ow, oh, od)) / 2f,
        focus = Position(0f, oh / 2f, objZ),
        contentKey = dims.stageKey(), selectionKey = selection.stageKey(),
    )
    val cameraNode = rememberCameraNode(engine)

    val decorFade = remember(modelLoader) { DecorFade() }
    val room = if (paneBeside) RoomSize.Large else RoomSize.Phone
    val floor = rememberStageDecor(modelLoader, palette, decorFade, room.floorTiles.size)
    val rug = rememberStageDecor(modelLoader, palette, decorFade, file = "models/rug.glb")
    val lighting = floor?.palette ?: palette
    // The tags are part of the 3D frame, so follow its lighting while the sheet waits.
    val tags = WifPalette.forTheme(lighting.isNight)

    // Evening: the lamp is the light. The sky's ambient (IBL) and the fill light drop low, so the
    // room falls dark towards its edges around the lamp's warm pool, as in the target.
    val view = rememberView(engine)
    val environmentLoader = rememberEnvironmentLoader(engine)
    val environment = rememberEnvironment(environmentLoader)
    val dayIbl = remember(environment) { environment.indirectLight?.intensity ?: 30_000f }
    SideEffect { environment.indirectLight?.intensity = if (lighting.isNight) dayIbl * 0.45f else dayIbl }

    val sun = rememberMainLightNode(engine) {
        intensity = if (lighting.isNight) 12_000f else 80_000f
        // Evening light is the lamp's: warm, like the target's dark picture.
        // Set in both branches: a theme change keeps this light, so day must undo night's.
        color = if (lighting.isNight) io.github.sceneview.math.Color(1f, 0.85f, 0.68f, 1f) else io.github.sceneview.DEFAULT_MAIN_LIGHT_COLOR
        // Low afternoon sun from the window side: the object throws a real shadow sideways
        // onto the floor, as in the target picture, instead of straight down under itself.
        // It comes partly from the front too: grazing the fronts edge-on (z -0.18), it left
        // them dark and hatched with shadow acne.
        lightDirection = Direction(-0.55f, -0.7f, -0.45f)
    }
    // Set once, through SceneView: the raw LightManager.setShadowOptions of Filament 1.77 writes the
    // shadow transform in the wrong order (google/filament#10565). Re-applied on every frame of the
    // sway, it flipped the sun's shadows from run to run: the whole room shaded some runs, a grey
    // square or L under the height tag on a wardrobe's door others. A finer map kept to the room:
    // at the default 1024 over the whole view, a wardrobe's own frame laid a jagged streak down its
    // door.
    LaunchedEffect(sun) { sun.updateShadowOptions { mapSize = 2048; shadowFar = 10f; normalBias = 3f } }
    val invalidator = rememberRenderInvalidator()
    // The sway runs on SceneView's animation tick and writes the pivot node directly: no Compose
    // state changes per frame. 3.6.2 kept it in a mutableFloatStateOf read by the composition, which
    // recomposed the home 60 times a second at rest (Pixel 4a Perfetto trace, 2026-12-09).
    val sway = remember { RoomSway() }
    // The room itself turns under the camera. Restore the angle at which the
    // first touch stopped it, otherwise even a restored camera sees a moving room.
    var stoppedAt by rememberSaveable { mutableStateOf<Float?>(null) }
    val ready = furniture != null && floor != null && rug != null
    SceneCover(lighting.wall, geometry, modifier, contentPadding,
        readyToDraw = ready, night = lighting.isNight, decorFade = decorFade,
        awaitPresentation = engine::awaitStageFrame,
        requestRender = invalidator::requestRender, resourcesReady = { !modelLoader.isLoading }) { onFrame ->
        SceneView(
            modifier = Modifier.fillMaxSize(),
            onFrame = onFrame,
            // Stops after the first touch: the room stays where it was and rendering can settle.
            onAnimationFrame = if (stoppedAt != null) null else sway::tick,
            renderInvalidator = invalidator,
            engine = engine,
            modelLoader = modelLoader,
            materialLoader = materialLoader,
            environmentLoader = environmentLoader,
            view = view,
            environment = environment,
            fillLightNode = rememberFillLightNode(engine) {
                intensity = if (lighting.isNight) 600f else DEFAULT_FILL_LIGHT_INTENSITY
            },
            autoCenterContent = false,
            contentPadding = contentPadding,
            cameraNode = cameraNode,
            cameraManipulator = manipulator,
            onGestureListener = stageGestures(manipulator),
            mainLightNode = sun,
            onTouchEvent = { e, hit ->
                if (stoppedAt == null) stoppedAt = sway.angle
                manipulator.touch(e, hit)
                false
            },
        ) {
            // The room turns about the object's centre, so the object stays put in the frame.
            Node(position = Position(0f, 0f, visibleZ), rotation = Rotation(y = stoppedAt ?: sway.angle)) {
                val pivot = parentNode
                SideEffect { sway.pivot = pivot }
                Node(position = Position(0f, 0f, -visibleZ)) {
                    // Keep the lamp beyond the width line and the depth tag, including for the bike.
                    Room(lighting, room, lampX(shown.widthCm / 100f, labelScale),
                        floor?.models.orEmpty(), rug?.models?.firstOrNull())
                }
                val look = rememberFurnitureLook(accent, roomLit = true)
                Node(scale = Scale(pop.value)) {
                    StageObject(furniture, shown, look, onShown = { geometry = it }, contactShadow = true)
                }
                // Over the rug (1.4 cm at its top), which hid the width line where it crossed it: the
                // marks stand 1.6 cm up. SceneView's DimensionMarks draws its floor lines on the floor.
                if (objectShown) Node(position = Position(y = 0.016f)) {
                    DimensionMarks(
                        size = shown.toSize(), labels = visible.toSize(),
                        format = { formatLength(it * 100f, unit) },
                        lineColor = Color.White,
                        labelText = tags.textPrimary, labelBackground = tags.surface.copy(alpha = 0.95f),
                        labelScale = labelScale,
                        facing = { cameraNode.worldPosition },
                        heightOffset = 0.2f,
                        // The camera's left, flat: the tag starts just right of the post and runs
                        // back over the object. Run to the camera's right, it left the frame on wide
                        // objects (the bike's "105 cm" cut at the screen edge, Pixel 9).
                        heightTagSide = sqrt(dir.first * dir.first + dir.third * dir.third).let { Direction(-dir.third / it, 0f, dir.first / it) },
                    )
                }
            }
        }
    }
    // After SceneView, so its render-quality preset (applied once) does not undo it: a little
    // more bloom in the evening, for the lamp's halo. No vignette: the view's centre sits under
    // the sheet, so a screen vignette darkens the whole visible room, not its edges.
    if (ready) LaunchedEffect(view, lighting.isNight) {
        view.bloomOptions = view.bloomOptions.apply { strength = if (lighting.isNight) 0.2f else 0.1f }
    }
}

@Composable
private fun SceneScope.Room(
    p: RoomPalette,
    room: RoomSize,
    lampX: Float,
    planks: List<ModelInstance>,
    rugModel: ModelInstance?,
) {
    val wall = remember(materialLoader) { materialLoader.createColorInstance(p.wall, roughness = 0.95f) }
    val floor = remember(materialLoader) { materialLoader.createColorInstance(p.floor, roughness = 0.5f) }
    val skirting = remember(materialLoader) { materialLoader.createColorInstance(p.skirting, roughness = 0.6f) }
    val window = remember(materialLoader) { materialLoader.createUnlitColorInstance(p.window) }
    val lamp = remember(materialLoader) { materialLoader.createUnlitColorInstance(p.lamp) }
    // Brighter than white (linear HDR): the bloom turns the lit shade into a glow.
    val glow = remember(materialLoader) { materialLoader.createUnlitColorInstance(Color(0xFFFFF1DA)) }
    val halo = remember(materialLoader) { materialLoader.createUnlitColorInstance(Color(0x1FFFC98A)) }
    val haloWide = remember(materialLoader) { materialLoader.createUnlitColorInstance(Color(0x0FFFB870)) }
    val shade = remember(materialLoader) { materialLoader.createColorInstance(Color(0xFFF3ECE2), roughness = 0.9f) }
    val bronze = remember(materialLoader) { materialLoader.createColorInstance(Color(0xFF4A4038), metallic = 0.4f, roughness = 0.5f) }
    val curtain = remember(materialLoader) { materialLoader.createColorInstance(p.curtain, roughness = 1f) }
    val frame = remember(materialLoader) { materialLoader.createColorInstance(Color(0xFFF4F1EC), roughness = 0.5f) }
    SideEffect {
        wall.setColor(p.wall); floor.setColor(p.floor); skirting.setColor(p.skirting)
        window.setColor(p.window); lamp.setColor(p.lamp); curtain.setColor(p.curtain)
        glow.setParameter("color", Colors.RgbaType.LINEAR, 4f, 3.3f, 2.4f, 1f)
    }
    val cx = LEFT_WALL_X + room.width / 2f
    val cz = BACK_WALL_Z + room.depth / 2f
    // Floor: modelled oak planks when they ship with the app (tools/furniture), else a flat
    // colour with thin seams. The flat floor stays underneath as the base either way.
    CubeNode(
        size = Size(room.width, 0.04f, room.depth), position = Position(cx, -0.02f, cz), materialInstance = floor,
        apply = { isShadowReceiver = true },
    )
    if (planks.isNotEmpty()) room.floorTiles.zip(planks).forEach { (centre, tile) -> Parquet(tile, centre) } else {
        var x = LEFT_WALL_X + 0.18f
        while (x < LEFT_WALL_X + room.width) {
            CubeNode(size = Size(0.004f, 0.001f, room.depth), position = Position(x, 0.0005f, cz), materialInstance = skirting)
            x += 0.18f
        }
    }
    // Back wall with a window on the right.
    val winX0 = 1.35f; val winX1 = 2.55f; val winY0 = 0.85f; val winY1 = 2.15f
    val backZ = BACK_WALL_Z
    val right = LEFT_WALL_X + room.width
    wallPiece(wall, LEFT_WALL_X, winX0, 0f, room.height, backZ)
    wallPiece(wall, winX1, right, 0f, room.height, backZ)
    wallPiece(wall, winX0, winX1, 0f, winY0, backZ)
    wallPiece(wall, winX0, winX1, winY1, room.height, backZ)
    CubeNode(size = Size(winX1 - winX0, winY1 - winY0, 0.01f), position = Position((winX0 + winX1) / 2f, (winY0 + winY1) / 2f, backZ - 0.03f), materialInstance = window)
    CubeNode(size = Size(0.04f, winY1 - winY0, 0.06f), position = Position((winX0 + winX1) / 2f, (winY0 + winY1) / 2f, backZ), materialInstance = frame)
    CubeNode(size = Size(winX1 - winX0 + 0.1f, 0.04f, 0.16f), position = Position((winX0 + winX1) / 2f, winY0 - 0.02f, backZ + 0.05f), materialInstance = frame)
    // Floor-length linen curtains on a rod: what makes the dark pane read as a window at night.
    val cz0 = backZ + WALL_T / 2f + 0.07f
    Curtain(curtain, winX0 - 0.2f, winX0 + 0.16f, cz0)
    Curtain(curtain, winX1 - 0.16f, winX1 + 0.2f, cz0)
    CylinderNode(
        radius = 0.012f, height = winX1 - winX0 + 0.7f, position = Position((winX0 + winX1) / 2f, 2.44f, cz0),
        rotation = Rotation(z = 90f), materialInstance = bronze,
    )
    // Left wall with a doorway, nearer the viewer.
    val doorZ0 = 0.1f; val doorZ1 = 0.93f; val doorH = 2.04f
    val lx = LEFT_WALL_X
    sideWallPiece(wall, lx, BACK_WALL_Z, doorZ0, 0f, room.height)
    sideWallPiece(wall, lx, doorZ1, BACK_WALL_Z + room.depth, 0f, room.height)
    sideWallPiece(wall, lx, doorZ0, doorZ1, doorH, room.height)
    // Door casing.
    CubeNode(size = Size(0.14f, doorH, 0.05f), position = Position(lx, doorH / 2f, doorZ0 - 0.025f), materialInstance = frame)
    CubeNode(size = Size(0.14f, doorH, 0.05f), position = Position(lx, doorH / 2f, doorZ1 + 0.025f), materialInstance = frame)
    CubeNode(size = Size(0.14f, 0.05f, doorZ1 - doorZ0 + 0.1f), position = Position(lx, doorH + 0.025f, (doorZ0 + doorZ1) / 2f), materialInstance = frame)
    // Skirting boards.
    CubeNode(size = Size(room.width, 0.08f, 0.015f), position = Position(cx, 0.04f, backZ + WALL_T / 2f + 0.0075f), materialInstance = skirting)
    CubeNode(size = Size(0.015f, 0.08f, doorZ0 - BACK_WALL_Z), position = Position(lx + WALL_T / 2f + 0.0075f, 0.04f, (BACK_WALL_Z + doorZ0) / 2f), materialInstance = skirting)
    // Rug in front, picture above where the object stands, a plant by the window.
    if (rugModel != null) KnitRug(rugModel, p, Position(-0.9f, 0.002f, 1.25f), Rotation(y = 8f)) else {
        val rug = remember(materialLoader) { materialLoader.createColorInstance(p.rug, roughness = 1f) }
        SideEffect { rug.setColor(p.rug) }
        CubeNode(size = Size(2.2f, 0.012f, 1.5f), position = Position(-0.9f, 0.006f, 1.25f), rotation = Rotation(y = 8f), materialInstance = rug)
    }
    val art = remember(materialLoader) { materialLoader.createColorInstance(Color(0xFF8FA89A), roughness = 0.9f) }
    val artSky = remember(materialLoader) { materialLoader.createColorInstance(Color(0xFFE9E1D3), roughness = 0.9f) }
    // A small print above the object, as in the target, not a poster cut by the top of the view.
    CubeNode(size = Size(0.62f, 0.46f, 0.03f), position = Position(-0.15f, 1.52f, backZ + WALL_T / 2f + 0.015f), materialInstance = frame)
    CubeNode(size = Size(0.54f, 0.38f, 0.01f), position = Position(-0.15f, 1.52f, backZ + WALL_T / 2f + 0.031f), materialInstance = artSky)
    CubeNode(size = Size(0.54f, 0.14f, 0.012f), position = Position(-0.15f, 1.40f, backZ + WALL_T / 2f + 0.033f), materialInstance = art)
    val pot = remember(materialLoader) { materialLoader.createColorInstance(Color(0xFFE8E2DA), roughness = 0.7f) }
    val leaf = remember(materialLoader) { materialLoader.createColorInstance(Color(0xFF3F6B45), roughness = 0.8f) }
    val plantX = 2.85f; val plantZ = BACK_WALL_Z + 0.4f
    CylinderNode(radius = 0.17f, height = 0.38f, position = Position(plantX, 0.19f, plantZ), materialInstance = pot, apply = { isShadowCaster = true })
    SphereNode(radius = 0.3f, position = Position(plantX, 0.72f, plantZ), materialInstance = leaf, apply = { isShadowCaster = true })
    SphereNode(radius = 0.22f, position = Position(plantX - 0.12f, 1.0f, plantZ + 0.05f), materialInstance = leaf, apply = { isShadowCaster = true })
    SphereNode(radius = 0.18f, position = Position(plantX + 0.1f, 1.18f, plantZ - 0.05f), materialInstance = leaf, apply = { isShadowCaster = true })

    // Floor lamp beside the object: a linen drum by day, the evening's warm light by night,
    // throwing a pool of light on the floor next to the object, as in the target.
    val lampZ = BACK_WALL_Z + 0.32f
    CylinderNode(radius = 0.14f, height = 0.02f, position = Position(lampX, 0.011f, lampZ), materialInstance = bronze, apply = { isShadowCaster = true })
    CylinderNode(radius = 0.012f, height = 1.28f, position = Position(lampX, 0.66f, lampZ), materialInstance = bronze, apply = { isShadowCaster = true })
    CylinderNode(
        radius = 0.15f, height = 0.24f, position = Position(lampX, 1.42f, lampZ),
        // The shade casts no shadow: the low sun would lay it as a dark blotch across the object.
        materialInstance = if (p.isNight) glow else shade, apply = { isShadowCaster = false },
    )
    if (p.isNight) {
        // A soft halo round the lit shade, then the light itself just under it: a warm pool on
        // the floor, the wall behind and the object's near side, raking across the velvet.
        SphereNode(radius = 0.24f, position = Position(lampX, 1.42f, lampZ), materialInstance = halo, apply = { isShadowCaster = false; isShadowReceiver = false })
        SphereNode(radius = 0.36f, position = Position(lampX, 1.42f, lampZ), materialInstance = haloWide, apply = { isShadowCaster = false; isShadowReceiver = false })
        LightNode(
            type = LightManager.Type.POINT,
            intensity = 300_000f,
            position = Position(lampX, 1.22f, lampZ + 0.12f),
            color = io.github.sceneview.math.Color(1f, 0.78f, 0.52f, 1f),
            apply = { falloff(3.8f) },
        )
        // And a cone from the shade down and forward: the warm pool on the floor in front of
        // the object's near end, where the camera sees it (the lamp's own foot is behind it).
        LightNode(
            type = LightManager.Type.SPOT,
            intensity = 220_000f,
            position = Position(lampX, 1.3f, lampZ + 0.05f),
            direction = Direction(-0.2f, -1f, 0.7f),
            color = io.github.sceneview.math.Color(1f, 0.76f, 0.5f, 1f),
            apply = { falloff(4f); spotLightCone(0.35f, 0.95f) },
        )
    }
}

/** One curtain panel, gathered in soft vertical folds, from the rod down to the floor. */
@Composable
private fun SceneScope.Curtain(mat: com.google.android.filament.MaterialInstance, x0: Float, x1: Float, z: Float) {
    val folds = 6
    val r = (x1 - x0) / (2f * folds) * 1.25f
    for (i in 0 until folds) {
        val x = x0 + (x1 - x0) * (i + 0.5f) / folds
        CylinderNode(
            radius = r, height = 2.38f, position = Position(x, 1.23f, z + if (i % 2 == 0) 0.012f else -0.008f),
            materialInstance = mat, apply = { isShadowCaster = true },
        )
    }
}

@Composable
private fun SceneScope.wallPiece(mat: com.google.android.filament.MaterialInstance, x0: Float, x1: Float, y0: Float, y1: Float, z: Float) {
    CubeNode(size = Size(x1 - x0, y1 - y0, WALL_T), position = Position((x0 + x1) / 2f, (y0 + y1) / 2f, z), materialInstance = mat)
}

@Composable
private fun SceneScope.sideWallPiece(mat: com.google.android.filament.MaterialInstance, x: Float, z0: Float, z1: Float, y0: Float, y1: Float) {
    CubeNode(size = Size(WALL_T, y1 - y0, z1 - z0), position = Position(x, (y0 + y1) / 2f, (z0 + z1) / 2f), materialInstance = mat)
}

/**
 * The knit rug (models/rug.glb, the one textured asset) in the foreground: its stitches give the
 * room depth. Dimmed in the evening through its base colour factor.
 */
@Composable
private fun SceneScope.KnitRug(rug: ModelInstance, p: RoomPalette, position: Position, rotation: Rotation) {
    SideEffect {
        val tint = if (p.isNight) Color(0xFF6E655C) else Color(0xFFB5AB9F)
        rug.materialInstances.forEach { it.setColor("baseColorFactor", tint) }
    }
    ModelNode(
        modelInstance = rug,
        autoAnimate = false,
        position = position,
        rotation = rotation,
        apply = { isShadowReceiver = true; isShadowCaster = false },
    )
}

/** Modelled oak planks with their top face on the floor plane at [centre]. */
@Composable
internal fun SceneScope.Parquet(planks: ModelInstance, centre: Position) {
    ModelNode(
        modelInstance = planks,
        autoAnimate = false,
        centerOrigin = Position(0f, 1f, 0f),
        position = centre,
        apply = { isShadowReceiver = true; isShadowCaster = false },
    )
}

/** The home's idle sway, written straight onto [pivot] from SceneView's animation tick. */
private class RoomSway {
    var pivot: io.github.sceneview.node.Node? = null
    private var start = -1L
    var angle = 0f
        private set

    fun tick(frameTimeNanos: Long) {
        if (start < 0L) start = frameTimeNanos
        val target = (sin((frameTimeNanos - start) / 2.6e9) * 7.0).toFloat()
        // Ease towards the target so the first frames never jump.
        angle += (target - angle) * 0.04f
        pivot?.rotation = Rotation(y = angle)
    }
}
