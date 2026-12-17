package com.gorisse.thomas.willitfit.scene

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntSize
import com.gorisse.thomas.willitfit.fit.Carry
import com.gorisse.thomas.willitfit.fit.Stairs
import com.gorisse.thomas.willitfit.fit.LengthUnit
import com.gorisse.thomas.willitfit.fit.StairsLimit
import com.gorisse.thomas.willitfit.fit.formatLength
import com.gorisse.thomas.willitfit.fit.formatSignedMargin
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.res.stringResource
import com.gorisse.thomas.willitfit.R
import com.gorisse.thomas.willitfit.fit.StairsVerdict
import com.gorisse.thomas.willitfit.fit.Dimensions
import com.gorisse.thomas.willitfit.fit.Space
import com.gorisse.thomas.willitfit.fit.side
import io.github.sceneview.rememberRenderInvalidator
import io.github.sceneview.Aabb
import io.github.sceneview.SceneView
import io.github.sceneview.fitCameraToBounds
import io.github.sceneview.material.setColor
import io.github.sceneview.math.Position
import io.github.sceneview.math.Rotation
import io.github.sceneview.math.Size
import io.github.sceneview.rememberCameraNode
import io.github.sceneview.rememberEnvironment
import io.github.sceneview.rememberEnvironmentLoader
import io.github.sceneview.rememberEngine
import io.github.sceneview.rememberMaterialLoader
import io.github.sceneview.rememberModelLoader
import io.github.sceneview.verticalFovDegreesForFocalLength

/** Cutaway flight: the near wall and ceiling are outlined so they never hide the carry. */
@Composable
fun StairsScene(
    dims: Dimensions,
    stairs: Stairs,
    unit: LengthUnit,
    verdict: StairsVerdict?,
    accent: Color,
    palette: RoomPalette,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(),
) {
    val engine = rememberEngine()
    val modelLoader = rememberModelLoader(engine)
    val materialLoader = rememberMaterialLoader(engine)
    val furniture = rememberStageFurniture(modelLoader, dims)
    val shown = furniture?.dims ?: dims
    val pose = furniture.displayedVerdict(dims, verdict)
    val w = stairs.widthCm / 100f
    val h = stairs.headroomCm / 100f
    val rise = stairs.riseCm / 100f
    val going = stairs.goingCm / 100f
    val d = going * 9
    val top = rise * 9
    val carry = pose?.carry ?: Carry.UPRIGHT
    val up = shown.side(carry.up) / 100f
    val across = shown.side(carry.across) / 100f
    val along = shown.side(carry.along) / 100f
    val pitch = Math.toRadians((pose?.pitchDeg ?: 0f).toDouble())
    val tiltedH = (up * kotlin.math.cos(pitch) + along * kotlin.math.sin(pitch)).toFloat()
    val tiltedD = (along * kotlin.math.cos(pitch) + up * kotlin.math.sin(pitch)).toFloat()
    val landingZ = -d - w / 2f
    // An incomplete draft leaves the object upright at the foot of the stairs.
    val objectY = when {
        pose == null -> up / 2f
        stairs.turn -> top + up / 2f
        else -> top / 2f + rise + up / (2f * kotlin.math.cos(pitch).toFloat())
    }
    val objectZ = when {
        pose == null -> along / 2f + 0.08f
        stairs.turn -> landingZ
        else -> -d / 2f
    }
    val turn = Math.toRadians((pose?.turnAngleDeg ?: 0f).toDouble())
    val objectReach = if (stairs.turn) (across * kotlin.math.abs(kotlin.math.cos(turn)) +
        along * kotlin.math.abs(kotlin.math.sin(turn))).toFloat() / 2f else across / 2f
    val depthReach = if (stairs.turn) (across * kotlin.math.abs(kotlin.math.sin(turn)) +
        along * kotlin.math.abs(kotlin.math.cos(turn))).toFloat() / 2f else tiltedD / 2f
    // Frame the flight, carry and readable tags, rather than the empty volume above the
    // far wall. Include the landing and second flight when the carry turns.
    val left = -maxOf(w / 2f + 0.95f, objectReach + 0.12f)
    val right = maxOf(w / 2f + 0.95f, if (stairs.turn) w / 2f + going * 3 else 0f, objectReach + 0.12f)
    val back = minOf(if (stairs.turn) -d - w else -d, objectZ - depthReach) - 0.2f
    val front = maxOf(0.9f, objectZ + depthReach + 0.1f)
    val marginPosition = when (pose?.limit) {
        null -> null
        StairsLimit.WIDTH -> Position(-w / 2f - 0.35f, rise + 0.35f, 0.5f)
        StairsLimit.HEADROOM -> Position(w / 2f + 0.35f, rise + h / 2f, 0.5f)
        StairsLimit.TURN -> Position(w / 2f + 0.35f, top + up + 0.25f, landingZ)
    }
    val subjectTop = maxOf(if (stairs.turn) top + rise * 3 else top,
        objectY + (if (stairs.turn) up else tiltedH) / 2f,
        rise + h + 0.3f, (marginPosition?.y ?: 0f) + 0.25f)
    val bounds = Aabb(
        center = Position((left + right) / 2f, subjectTop / 2f, (front + back) / 2f),
        halfExtent = Position((right - left) / 2f, subjectTop / 2f + 0.1f, (front - back) / 2f),
    )
    val limitLabel = if (pose == null) null else stringResource(when (pose.limit) {
        StairsLimit.WIDTH -> R.string.hall_width
        StairsLimit.HEADROOM -> R.string.stairs_headroom
        StairsLimit.TURN -> R.string.stairs_limit_turn
    })
    var viewSize by remember { mutableStateOf(IntSize.Zero) }
    val aspect = visibleViewAspect(viewSize, contentPadding)
    val view = fitCameraToBounds(
        bounds, direction = VIEW_DIRECTION,
        verticalFovDegrees = verticalFovDegreesForFocalLength(DEFAULT_FOCAL_LENGTH_MM),
        aspect = aspect.toDouble(), widthFill = 0.94f, heightFill = 0.9f,
    )
    // The tags turn to face this camera.
    val cameraNode = rememberCameraNode(engine)
    val manipulator = rememberStageCamera(
        contentKey = shown.stageKey(Space.STAIRS),
        eye = view?.eye ?: Position(2f, 2f, 3f),
        target = view?.target ?: bounds.center,
        radius = dev.romainguy.kotlin.math.length(Position(shown.widthCm, shown.heightCm, shown.depthCm)) / 200f,
        bounds = bounds, aspect = aspect,
        widthFill = 0.94f, heightFill = 0.9f,
        focus = Position(0f, objectY, objectZ),
    )
    val environmentLoader = rememberEnvironmentLoader(engine)
    // Opaque like the door's scene: a transparent SceneView is drawn above the Compose sheet, and
    // the ground then hides the verdict and the fields.
    val environment = rememberEnvironment(environmentLoader)
    val sun = rememberCheckSceneSun(engine, environment, palette)
    var geometry by remember { mutableStateOf<FurnitureGeometry?>(null) }
    val invalidator = rememberRenderInvalidator()
    SceneCover(MaterialTheme.colorScheme.surface, geometry, modifier, contentPadding,
        readyToDraw = furniture != null, night = palette.isNight,
        awaitPresentation = engine::awaitStageFrame,
        requestRender = invalidator::requestRender, resourcesReady = { !modelLoader.isLoading }) { onFrame ->
        SceneView(
            modifier = Modifier.fillMaxSize().onSizeChanged { viewSize = it },
            environmentLoader = environmentLoader, environment = environment,
            onFrame = onFrame,
            renderInvalidator = invalidator,
            engine = engine, modelLoader = modelLoader, materialLoader = materialLoader,
            autoCenterContent = false, contentPadding = contentPadding, cameraManipulator = manipulator,
            onGestureListener = stageGestures(manipulator),
            onTouchEvent = { e, hit -> manipulator.touch(e, hit); false },
            cameraNode = cameraNode,
            mainLightNode = sun,
            fillLightNode = rememberCheckSceneFill(engine, palette),
        ) {
            val wallColor = if (palette.isNight) Color(0xFF888A88) else Color(0xFFCDD0CB)
            val wall = remember(materialLoader) { materialLoader.createColorInstance(wallColor, metallic = 0.35f, roughness = 0.6f) }
            val floor = remember(materialLoader) { materialLoader.createColorInstance(palette.floor, roughness = 0.95f) }
            val backdrop = remember(materialLoader) { materialLoader.createColorInstance(palette.wall, roughness = 0.95f) }
            SideEffect { wall.setColor(wallColor); floor.setColor(palette.floor); backdrop.setColor(palette.wall) }
            // A room beyond the cutaway, as in DoorScene. These extensions never cast a
            // shadow across the flight, and stand behind the landing and the far stair wall.
            val outer = 96f
            val wallHeight = maxOf(16f, subjectTop + h)
            CubeNode(size = Size(outer, wallHeight, 0.12f),
                position = Position(0f, wallHeight / 2f, back - 0.5f), materialInstance = backdrop,
                apply = { isShadowCaster = false })
            CubeNode(size = Size(0.12f, wallHeight, outer),
                position = Position(left - 0.5f, wallHeight / 2f, 0f), materialInstance = backdrop,
                apply = { isShadowCaster = false })
            val ink = remember(materialLoader) { materialLoader.createUnlitColorInstance(Color.White) }
            CubeNode(size = Size(40f, 0.04f, 40f), position = Position(0f, -0.06f, 0f), materialInstance = floor, apply = { isShadowReceiver = true })
            for (i in 0 until 9) {
                val stepTop = rise * (i + 1)
                val z = -going * (i + 0.5f)
                CubeNode(size = Size(w, stepTop, going), position = Position(0f, stepTop / 2f, z), materialInstance = floor,
                    apply = { isShadowReceiver = true })
                // Far wall is solid; near wall is a low cutaway, with its ceiling edge above.
                CubeNode(size = Size(0.04f, h, going), position = Position(-w / 2f - 0.02f, stepTop + h / 2f, z), materialInstance = wall)
                CubeNode(size = Size(0.04f, 0.12f, going), position = Position(w / 2f + 0.02f, stepTop + 0.06f, z), materialInstance = wall)
            }
            val slopeLength = kotlin.math.hypot(d, top)
            for (side in listOf(-1f, 1f)) {
                CubeNode(size = Size(0.035f, 0.035f, slopeLength),
                    position = Position(side * (w / 2f + 0.02f), top / 2f + h + rise, -d / 2f),
                    rotation = Rotation(x = stairs.pitchDeg), materialInstance = wall)
            }
            if (stairs.turn) {
                CubeNode(size = Size(w, 0.08f, w), position = Position(0f, top - 0.04f, landingZ), materialInstance = floor)
                for (i in 0 until 3) {
                    val stepTop = top + rise * (i + 1)
                    CubeNode(size = Size(going, stepTop, w),
                        position = Position(w / 2f + going * (i + 0.5f), stepTop / 2f, landingZ), materialInstance = floor)
                }
            }
            if (pose != null && marginPosition != null) {
                // Marks live in front of the cutaway, never behind a wall or the furniture.
                CubeNode(size = Size(w, 0.012f, 0.012f), position = Position(0f, rise, 0.12f), materialInstance = ink)
                CubeNode(size = Size(0.012f, h, 0.012f), position = Position(w / 2f + 0.12f, rise + h / 2f, 0.12f), materialInstance = ink)
                TextNode(text = formatLength(stairs.widthCm, unit), widthMeters = 0.85f, heightMeters = 0.22f,
                    position = Position(0f, rise + 0.1f, 0.5f), cameraPositionProvider = { cameraNode.worldPosition })
                TextNode(text = formatLength(stairs.headroomCm, unit), widthMeters = 0.85f, heightMeters = 0.22f,
                    position = Position(w / 2f + 0.35f, rise + h + 0.12f, 0.35f), cameraPositionProvider = { cameraNode.worldPosition })
                TextNode(text = "$limitLabel ${formatSignedMargin(pose.marginCm, unit)}",
                    widthMeters = 1.15f, heightMeters = 0.28f,
                    position = marginPosition,
                    textColor = (if (pose.fits) Color.White else FurnitureMiss).toArgb(),
                    cameraPositionProvider = { cameraNode.worldPosition })
            }
            val fabricColor = if (pose?.fits == false) FurnitureMiss else accent
            val look = rememberFurnitureLook(fabricColor, roomLit = true)
            val rotation = when {
                pose == null -> Rotation()
                stairs.turn -> Rotation(y = pose.turnAngleDeg)
                else -> Rotation(x = pose.pitchDeg)
            }
            Node(position = Position(0f, objectY, objectZ), rotation = rotation) {
                Node(rotation = outerRotation(carry)) {
                    Node(rotation = innerRotation(carry)) {
                        Node(position = Position(0f, -shown.heightCm / 200f, 0f)) {
                            StageObject(furniture, shown, look, onShown = { geometry = it }, fabricColor = fabricColor)
                        }
                    }
                }
            }
        }
    }
}
