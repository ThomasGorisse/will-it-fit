package com.gorisse.thomas.willitfit.scene

import android.content.Context
import android.os.SystemClock
import android.util.Log
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import com.google.android.filament.MaterialInstance
import com.gorisse.thomas.willitfit.LOG_TAG
import com.gorisse.thomas.willitfit.fit.Dimensions
import com.gorisse.thomas.willitfit.fit.LengthUnit
import com.gorisse.thomas.willitfit.fit.Preset
import com.gorisse.thomas.willitfit.fit.Shape
import com.gorisse.thomas.willitfit.fit.formatLength
import com.gorisse.thomas.willitfit.fit.shape
import io.github.sceneview.SceneScope
import io.github.sceneview.loaders.MaterialLoader
import io.github.sceneview.material.setColor
import io.github.sceneview.math.Direction
import io.github.sceneview.math.Position
import io.github.sceneview.math.Rotation
import io.github.sceneview.math.Scale
import io.github.sceneview.math.Size
import io.github.sceneview.node.ContactShadowContext
import io.github.sceneview.node.RenderableNode
import io.github.sceneview.rememberEngine
import io.github.sceneview.rememberModelLoader
import io.github.sceneview.rememberModelInstance
import io.github.sceneview.model.ModelInstance
import io.github.sceneview.loaders.ModelLoader
import com.google.android.filament.Engine
import kotlin.math.atan2
import kotlinx.coroutines.delay
import kotlin.math.hypot
import io.github.sceneview.node.ModelNode as ModelNodeImpl
import io.github.sceneview.node.Node as NodeImpl

/**
 * The materials of one object. [opacity] fades them in AR (placement and tracking loss);
 * [transparent] picks the blended material, which the fade needs and the 3D room does not.
 */
class FurnitureLook internal constructor(
    val body: MaterialInstance,
    val soft: MaterialInstance,
    val wood: MaterialInstance,
    val dark: MaterialInstance,
    val metal: MaterialInstance,
    val white: MaterialInstance,
    val glass: MaterialInstance,
    /** Touches on a part reach the AR placement pivot instead of moving the part. */
    val selectable: Boolean,
) {
    /** The colours the modelled furniture's fabrics take, and how present it is (AR fade). */
    var accent: Color by mutableStateOf(FurnitureFabric)
        internal set
    var opacity: Float by mutableFloatStateOf(1f)
        internal set
    /** Under the app's own warm sun (room, door), not the real light of AR. */
    var roomLit: Boolean by mutableStateOf(false)
        internal set

    val part: RenderableNode.() -> Unit = {
        isShadowCaster = true
        if (selectable) makeFixedSelectable()
    }
}

/** Selectable, but every gesture goes to the parent pivot (AutoPlacementNode's contract). */
internal fun NodeImpl.makeFixedSelectable() {
    isEditable = true
    isPositionEditable = false
    isRotationEditable = false
    isScaleEditable = false
}

/**
 * The object's own fabric, the same on every phone (not the wallpaper's colour): a deep
 * vermilion, the brand's, a step darker than the UI's C2410C, because the room's sun lifts it
 * and a lighter cloth reads as orange plastic. The GLBs carry the same cloth and sheen
 * (tools/furniture/make_furniture.py), so the thumbnails and the 3D object match.
 */
val FurnitureFabric = Color(0xFFA93C14)

/**
 * The object when it does not fit (boot, lift): a cold crimson, a clear step away from the
 * vermilion cloth, where the old brick red was a near neighbour of it.
 */
val FurnitureMiss = Color(0xFF8E1B34)

// Cushions use the same cloth, a little lighter than the frame.
private fun softFabric(color: Color) = lerp(color, Color.White, 0.04f)

private val Oak = Color(0xFFB98B5E)

// The modelled oak and wood as tools/furniture/make_furniture.py writes them, and as the 3D
// scenes show them: their warm sun and tone mapping turned the source oak peach (a wardrobe read
// 234, 189, 137 on screen), so there it starts cooler and a step darker, like the parquet.
private val SourceOak = Color(0xFFD3AE80)
private val SourceWood = Color(0xFFC49A6C)
internal val RoomOak = Color(0xFFC4A783)
private val RoomWood = Color(0xFFB59470)
private val Charcoal = Color(0xFF2A2B2F)
private val Steel = Color(0xFFB9BEC5)
private val Linen = Color(0xFFF3F0EA)
private val Screen = Color(0xFF07090D)

@Composable
fun SceneScope.rememberFurnitureLook(
    fabricColor: Color,
    opacity: Float = 1f,
    transparent: Boolean = false,
    selectable: Boolean = false,
    roomLit: Boolean = false,
): FurnitureLook {
    val look = rememberFurnitureMaterials(materialLoader, fabricColor, transparent, selectable)
    UpdateFurnitureLook(look, fabricColor, opacity, transparent, roomLit)
    return look
}

/** Loader-owned materials: disposing furniture nodes never destroys these shared instances. */
@Composable
fun rememberFurnitureMaterials(
    materialLoader: MaterialLoader,
    fabricColor: Color,
    transparent: Boolean = false,
    selectable: Boolean = false,
): FurnitureLook = remember(materialLoader, transparent, selectable) {
    createFurnitureMaterials(materialLoader, fabricColor, transparent, selectable)
}

/** Each live placement leases a distinct look; only a disposed placement's look is reused. */
internal class FurnitureMaterialPool(private val create: () -> FurnitureLook) {
    private val available = mutableListOf<FurnitureLook>()

    fun acquire(): FurnitureLook = if (available.isEmpty()) create() else available.removeAt(available.lastIndex)
    fun release(look: FurnitureLook) { available += look }
}

@Composable
internal fun rememberFurnitureMaterialPool(
    materialLoader: MaterialLoader,
    fabricColor: Color,
): FurnitureMaterialPool = remember(materialLoader, fabricColor) {
    FurnitureMaterialPool {
        createFurnitureMaterials(materialLoader, fabricColor, transparent = true, selectable = true)
    }
}

private fun createFurnitureMaterials(
    materialLoader: MaterialLoader,
    accent: Color,
    transparent: Boolean,
    selectable: Boolean,
): FurnitureLook {
    val soft = softFabric(accent)
    val start = if (transparent) 0f else 1f
    fun mat(c: Color, metallic: Float = 0f, roughness: Float = 0.75f) =
        materialLoader.createColorInstance(c.copy(alpha = start), metallic = metallic, roughness = roughness)
    return FurnitureLook(
        body = mat(accent, roughness = 0.85f),
        soft = mat(soft, roughness = 0.9f),
        wood = mat(Oak, roughness = 0.55f),
        dark = mat(Charcoal, roughness = 0.6f),
        metal = mat(Steel, metallic = 0.9f, roughness = 0.3f),
        white = mat(Linen, roughness = 0.9f),
        glass = mat(Screen, roughness = 0.08f),
        selectable = selectable,
    )
}

/** Update a reusable set of materials without allocating instances for each placement. */
@Composable
fun UpdateFurnitureLook(
    look: FurnitureLook,
    fabricColor: Color,
    opacity: Float = 1f,
    transparent: Boolean = false,
    roomLit: Boolean = false,
) {
    val soft = softFabric(fabricColor)
    SideEffect {
        look.accent = fabricColor
        look.opacity = opacity
        look.roomLit = roomLit
        val a = if (transparent) opacity else 1f
        look.body.setColor(look.accent.copy(alpha = a))
        look.soft.setColor(soft.copy(alpha = a))
        look.wood.setColor(Oak.copy(alpha = a))
        look.dark.setColor(Charcoal.copy(alpha = a))
        look.metal.setColor(Steel.copy(alpha = a))
        look.white.setColor(Linen.copy(alpha = a))
        look.glass.setColor(Screen.copy(alpha = a))
    }
}

internal enum class FurnitureGeometry { Model, Silhouette }

/**
 * The object at [dims], bottom-centre on the origin, front toward +Z, in metres. The modelled
 * furniture (`assets/models/<name>.glb`, made by `tools/furniture/make_furniture.py`) is drawn
 * when it ships with the app; the silhouette built from boxes stands in for anything missing.
 * Either way the object is drawn once at its authored size and stretched to the dimensions, so
 * the bounding box is exactly width × height × depth whatever the user types.
 */
@Composable
internal fun SceneScope.Furniture(
    dims: Dimensions,
    look: FurnitureLook,
    shape: Shape = dims.shape,
    contactShadow: Boolean = true,
    onShown: (FurnitureGeometry) -> Unit = {},
) {
    val file = modelFile(shape, dims.presetId)
    val context = LocalContext.current
    val bundled = remember(file) { context.hasAsset(file) }
    if (bundled) {
        // A new file gets its own load; nothing is drawn for the few frames it takes, not even
        // its shadow: on a first launch the pool and the marks stood alone on the floor for
        // seconds before the sofa came. A file that never comes (seen with the bike on a Pixel
        // 9: its lines on an empty floor) gives way to the silhouette after MODEL_FALLBACK_MS.
        key(file) {
            ModelFurniture(file, dims, look, look.accent, contactShadow, onShown) {
                SilhouetteFurniture(dims, look, shape, contactShadow, onShown)
            }
        }
        return
    }
    SilhouetteFurniture(dims, look, shape, contactShadow, onShown)
}

/** How long a bundled model may take before the built silhouette stands in for it. */
internal const val MODEL_FALLBACK_MS = 4_000L

/** The name of the object's node: StageCamera looks for it to know a tap landed on the object. */
internal const val STAGE_OBJECT_NODE = "stage-object"

/** The object built from boxes, bars and rings, stretched to [dims]. */
@Composable
private fun SceneScope.SilhouetteFurniture(
    dims: Dimensions,
    look: FurnitureLook,
    shape: Shape,
    contactShadow: Boolean,
    onShown: (FurnitureGeometry) -> Unit,
) {
    if (contactShadow) ContactShadows(dims, look)
    LaunchedEffect(Unit) { onShown(FurnitureGeometry.Silhouette) }
    val base = baseSize(shape, dims)
    val legs = if (dims.legsAreOff) SILHOUETTE_LEG / base.y else 0f
    Node(
        apply = { name = STAGE_OBJECT_NODE },
        position = Position(y = -legsDrop(dims, legs)),
        scale = Scale(
            dims.widthCm / 100f / base.x,
            dims.heightCm / 100f / (base.y * (1f - legs)),
            dims.depthCm / 100f / base.z,
        ),
    ) {
        when (shape) {
            Shape.SOFA -> Sofa(base, look, seats = if (dims.presetId == Preset.SOFA_2.id) 2 else 3, legs = !dims.legsAreOff)
            Shape.BED -> Bed(base, look)
            Shape.WARDROBE -> Wardrobe(base, look)
            Shape.FRIDGE -> Fridge(base, look)
            Shape.WASHER -> Washer(base, look)
            Shape.TV -> Tv(base, look)
            Shape.BIKE -> Bike(base, look)
            Shape.STROLLER -> Stroller(base, look)
            Shape.BOX -> Parcel(base, look)
        }
    }
}

/** A sofa carried without its legs: they are not drawn, and what is left fills [Dimensions.heightCm]. */
private val Dimensions.legsAreOff: Boolean get() = legsOffCm > 0f && shape == Shape.SOFA

/** How far down to draw it, metres, so that the seat's base, not the missing legs, meets the floor. */
private fun legsDrop(dims: Dimensions, legs: Float): Float = dims.heightCm / 100f * legs / (1f - legs)

/**
 * The part of the modelled sofas' height that is legs: their frame starts 11.5 cm up, out of 85
 * (tools/furniture/make_furniture.py). The legs are the "wood" mesh, the only one of that name.
 */
private const val MODEL_LEGS = 0.1149f / 0.85f
private const val LEGS_MESH = "_wood"

/** How far the legs slide out of the seat before they go, metres of the model. */
private const val LEGS_SLIDE = 0.3f

private fun ModelNodeImpl.legNodes() = renderableNodes.filter { it.name?.endsWith(LEGS_MESH) == true }

/** The built silhouette's own legs, metres. */
private const val SILHOUETTE_LEG = 0.08f

/** The soft pool under the object that makes it stand on the floor instead of hovering. */
@Composable
private fun SceneScope.ContactShadows(dims: Dimensions, look: FurnitureLook) {
    val w = dims.widthCm / 100f; val d = dims.depthCm / 100f
    // A unit quad scaled to the footprint: resizing never rebuilds it.
    // Just above the parquet's top face (1 mm up), or the planks hide it and the object floats.
    if (dims.shape == Shape.BIKE) {
        // A bike stands on two tyres, not on its whole footprint: pooled under 178 × 60 cm, the
        // shadow read in AR as a big black smear on the floor. A faint streak along the wheelbase,
        // and a small pool under each tyre, where the wheels sit (0.3 of the length off centre).
        Pool(look, 0.22f, Position(y = 0.004f), Scale(w * 0.85f, 1f, 0.22f))
        Pool(look, 0.45f, Position(-0.3f * w, 0.005f, 0f), Scale(0.3f, 1f, 0.1f))
        Pool(look, 0.45f, Position(0.3f * w, 0.005f, 0f), Scale(0.3f, 1f, 0.1f))
        return
    }
    // A broad soft pool, and a tight darker one where it meets the floor.
    Pool(look, 0.5f, Position(y = 0.004f), Scale(w + 0.45f, 1f, d + 0.45f))
    Pool(look, 0.7f, Position(y = 0.005f), Scale(w + 0.06f, 1f, d + 0.06f))
}

@Composable
private fun SceneScope.Pool(look: FurnitureLook, intensity: Float, position: Position, scale: Scale) {
    // Shown with the object, as the modelled object is (a cut at half faded), and created at its
    // own strength. In AR it was created at 0 while the object faded in, then raised: on the
    // Pixel 9 no pool showed under the washer at all.
    if (look.opacity <= 0.5f) return
    ContactShadow(
        size = Size(1f, 0f, 1f),
        context = ContactShadowContext.Floor,
        intensity = intensity,
        position = position,
        scale = scale,
    )
}

/** Owned above navigation so the choice of passage and the door can use the same GLB load. */
internal class DoorModel(val engine: Engine, val loader: ModelLoader, val furniture: StageFurniture?) {
    val instance get() = furniture?.instance
}

@Composable
internal fun rememberDoorModel(dims: Dimensions): DoorModel {
    val engine = rememberEngine()
    val loader = rememberModelLoader(engine)
    val furniture = rememberStageFurniture(loader, dims)
    return remember(engine, loader, furniture) { DoorModel(engine, loader, furniture) }
}

/** The modelled object for a shape, as an asset path. */
internal fun modelFile(shape: Shape, presetId: String?): String = when (shape) {
    Shape.SOFA -> if (presetId == Preset.SOFA_2.id) "models/sofa2.glb" else "models/sofa3.glb"
    Shape.BED -> "models/bed.glb"
    Shape.WARDROBE -> "models/wardrobe.glb"
    Shape.FRIDGE -> "models/fridge.glb"
    Shape.WASHER -> "models/washer.glb"
    Shape.TV -> "models/tv.glb"
    Shape.BIKE -> "models/bike.glb"
    Shape.STROLLER -> "models/stroller.glb"
    Shape.BOX -> "models/box.glb"
}

private fun Context.hasAsset(path: String): Boolean =
    runCatching { assets.open(path).close() }.isSuccess

/**
 * One glTF object, stretched from its own bounding box to [dims]. Its `fabric` and
 * `fabric_soft` materials take the look's colours, so the object wears the brand vermilion like the
 * silhouettes did. glTF materials are opaque, so the AR fade becomes a cut: the object shows
 * once it is more than half there.
 */
@Composable
private fun SceneScope.ModelFurniture(
    file: String,
    dims: Dimensions,
    look: FurnitureLook,
    fabricColor: Color,
    contactShadow: Boolean,
    onShown: (FurnitureGeometry) -> Unit,
    fallback: @Composable SceneScope.() -> Unit,
) {
    val asked = remember(file) { SystemClock.uptimeMillis() }
    // Each placement loads its own instance. One shared across a reset was not safe: SceneView
    // can build the new placement's ModelNode before the old one leaves, both wrapping the same
    // entities, and on the 4a a body of the old object stayed on the floor without its lines.
    val instance = rememberModelInstance(modelLoader, file)
    LaunchedEffect(instance) {
        // Load time on real phones, read from logcat: the emulator is far slower.
        if (instance != null) {
            Log.i(LOG_TAG, "$file ready in ${SystemClock.uptimeMillis() - asked} ms")
            onShown(FurnitureGeometry.Model)
        }
    }
    var late by remember(file) { mutableStateOf(false) }
    LaunchedEffect(file) {
        delay(MODEL_FALLBACK_MS)
        late = true
    }
    if (instance == null) {
        if (late) {
            LaunchedEffect(Unit) { Log.w(LOG_TAG, "$file not ready after $MODEL_FALLBACK_MS ms: silhouette") }
            fallback()
        }
        return
    }
    DrawModel(instance, dims, look, fabricColor, contactShadow)
}

/** The load is owned outside this node. Replace the node only when its successor is ready. */
@Composable
internal fun SceneScope.StageObject(
    furniture: StageFurniture?,
    dims: Dimensions,
    look: FurnitureLook,
    onShown: (FurnitureGeometry) -> Unit,
    contactShadow: Boolean = false,
    fabricColor: Color = look.accent,
) {
    if (furniture == null) return
    val instance = furniture.instance
    if (instance == null) {
        SilhouetteFurniture(dims, look, dims.shape, contactShadow, onShown)
    } else {
        LaunchedEffect(instance) { onShown(FurnitureGeometry.Model) }
        DrawModel(instance, dims, look, fabricColor, contactShadow)
    }
}

@Composable
private fun SceneScope.DrawModel(
    instance: ModelInstance,
    dims: Dimensions,
    look: FurnitureLook,
    fabricColor: Color,
    contactShadow: Boolean,
) {
    if (contactShadow) ContactShadows(dims, look)
    val box = remember(instance) { instance.asset.boundingBox }
    val he = box.halfExtent
    val bw = (he[0] * 2f).coerceAtLeast(0.01f)
    val bh = (he[1] * 2f).coerceAtLeast(0.01f)
    val bd = (he[2] * 2f).coerceAtLeast(0.01f)
    val soft = softFabric(fabricColor)
    val oak = if (look.roomLit) RoomOak else SourceOak
    val wood = if (look.roomLit) RoomWood else SourceWood
    SideEffect {
        instance.materialInstances.forEach { mi ->
            when (mi.name) {
                "fabric" -> mi.setColor("baseColorFactor", fabricColor)
                "fabric_soft" -> mi.setColor("baseColorFactor", soft)
                "oak" -> mi.setColor("baseColorFactor", oak)
                "wood" -> mi.setColor("baseColorFactor", wood)
            }
        }
    }
    val legsOff = dims.legsAreOff
    val legs = if (legsOff) MODEL_LEGS else 0f
    // The stage keeps one instance for the sofa with and without its legs: set both ways, every time.
    var model by remember(instance) { mutableStateOf<ModelNodeImpl?>(null) }
    // Taken off while someone looks, they slide out of the seat, then go: how it fits is seen, not only said.
    var legsLeaving by remember(instance) { mutableStateOf(false) }
    var legsDrawnOff by remember(instance) { mutableStateOf(legsOff) }
    if (dims.shape == Shape.SOFA) {
        if (legsOff != legsDrawnOff) { legsDrawnOff = legsOff; legsLeaving = legsOff }
        SideEffect { model?.legNodes()?.forEach { it.setLayerMask(0x01, if (legsOff && !legsLeaving) 0x00 else 0x01) } }
        LaunchedEffect(model, legsLeaving) {
            val nodes = model?.legNodes().orEmpty()
            if (!legsLeaving || nodes.isEmpty()) { legsLeaving = false; return@LaunchedEffect }
            val rest = nodes.map { it.position }
            fun slide(by: Float) = nodes.forEachIndexed { i, node -> node.position = rest[i] + Position(y = -by) }
            try {
                animate(0f, LEGS_SLIDE, animationSpec = tween(500, easing = FastOutSlowInEasing)) { by, _ -> slide(by) }
            } finally {
                slide(0f)
                legsLeaving = false
            }
        }
    }
    Node(
        apply = { name = STAGE_OBJECT_NODE },
        position = Position(y = -legsDrop(dims, legs)),
        scale = Scale(
            dims.widthCm / 100f / bw,
            dims.heightCm / 100f / (bh * (1f - legs)),
            dims.depthCm / 100f / bd,
        ),
    ) {
        ModelNode(
            modelInstance = instance,
            autoAnimate = false,
            // Bottom-centre on the origin, whatever the file's own pivot.
            centerOrigin = Position(0f, -1f, 0f),
            isVisible = look.opacity > 0.5f,
            apply = {
                model = this
                isShadowCaster = true
                isShadowReceiver = true
                if (look.selectable) {
                    makeFixedSelectable()
                    renderableNodes.forEach { it.makeFixedSelectable() }
                }
            },
        )
    }
}

/** The size a silhouette is authored at, metres (x = width, y = height, z = depth). */
private fun baseSize(shape: Shape, dims: Dimensions): Size {
    val preset = Preset.byId(dims.presetId)?.takeIf { it.shape == shape }
        ?: Preset.entries.firstOrNull { it.shape == shape }
    val d = preset?.dimensions ?: return Size(1f, 1f, 1f)
    return Size(d.widthCm / 100f, d.heightCm / 100f, d.depthCm / 100f)
}

// ---- Silhouettes. Origin bottom-centre, +Y up, +Z front. -------------------------------------

@Composable
private fun SceneScope.Box(look: FurnitureLook, mat: MaterialInstance, x0: Float, x1: Float, y0: Float, y1: Float, z0: Float, z1: Float) {
    CubeNode(
        size = Size(x1 - x0, y1 - y0, z1 - z0),
        position = Position((x0 + x1) / 2f, (y0 + y1) / 2f, (z0 + z1) / 2f),
        materialInstance = mat,
        apply = look.part,
    )
}

/** A bar between two points of the XY plane at depth [z], square section [t]. */
@Composable
private fun SceneScope.Bar(look: FurnitureLook, mat: MaterialInstance, x0: Float, y0: Float, x1: Float, y1: Float, z: Float, t: Float) {
    val len = hypot(x1 - x0, y1 - y0)
    val angle = Math.toDegrees(atan2(y1 - y0, x1 - x0).toDouble()).toFloat()
    CubeNode(
        size = Size(len, t, t),
        position = Position((x0 + x1) / 2f, (y0 + y1) / 2f, z),
        rotation = Rotation(z = angle),
        materialInstance = mat,
        apply = look.part,
    )
}

/** A ring standing in the XY plane (facing ±Z), like a wheel seen from the side. */
@Composable
private fun SceneScope.Ring(look: FurnitureLook, mat: MaterialInstance, at: Position, radius: Float, tube: Float, facingX: Boolean = false) {
    TorusNode(
        majorRadius = radius,
        minorRadius = tube,
        majorSegments = 40,
        minorSegments = 10,
        position = at,
        rotation = if (facingX) Rotation(z = 90f) else Rotation(x = 90f),
        materialInstance = mat,
        apply = look.part,
    )
}

@Composable
private fun SceneScope.Sofa(s: Size, look: FurnitureLook, seats: Int, legs: Boolean = true) {
    val w = s.x; val h = s.y; val d = s.z
    val hw = w / 2f; val hd = d / 2f
    val arm = 0.2f; val leg = SILHOUETTE_LEG; val back = 0.22f
    val armTop = h * 0.72f
    if (legs) for (x in listOf(-hw + 0.06f, hw - 0.1f)) for (z in listOf(-hd + 0.06f, hd - 0.1f)) {
        Box(look, look.wood, x, x + 0.04f, 0f, leg, z, z + 0.04f)
    }
    Box(look, look.body, -hw, hw, leg, leg + 0.24f, -hd, hd)                       // base
    Box(look, look.body, -hw + arm, hw - arm, leg + 0.2f, h, -hd, -hd + back)       // back
    Box(look, look.body, -hw, -hw + arm, leg, armTop, -hd, hd)                      // arms
    Box(look, look.body, hw - arm, hw, leg, armTop, -hd, hd)
    val inner = w - 2 * arm
    val gap = 0.012f
    val cw = inner / seats
    for (i in 0 until seats) {
        val x0 = -hw + arm + i * cw + gap
        Box(look, look.soft, x0, x0 + cw - 2 * gap, leg + 0.24f, leg + 0.4f, -hd + back, hd - 0.02f)       // seat
        Box(look, look.soft, x0, x0 + cw - 2 * gap, leg + 0.4f, h - 0.06f, -hd + back, -hd + back + 0.16f) // back cushion
    }
}

@Composable
private fun SceneScope.Bed(s: Size, look: FurnitureLook) {
    val w = s.x; val h = s.y; val d = s.z
    val hw = w / 2f; val hd = d / 2f
    Box(look, look.wood, -hw, hw, 0.06f, 0.3f, -hd + 0.06f, hd)                      // frame
    for (x in listOf(-hw + 0.02f, hw - 0.07f)) for (z in listOf(-hd + 0.08f, hd - 0.07f)) {
        Box(look, look.wood, x, x + 0.05f, 0f, 0.06f, z, z + 0.05f)
    }
    Box(look, look.body, -hw, hw, 0.06f, h, -hd, -hd + 0.08f)                        // headboard
    Box(look, look.white, -hw + 0.05f, hw - 0.05f, 0.3f, 0.52f, -hd + 0.1f, hd - 0.04f) // mattress
    Box(look, look.soft, -hw + 0.03f, hw - 0.03f, 0.3f, 0.56f, -hd + d * 0.42f, hd - 0.02f) // duvet
    val pw = (w - 0.3f) / 2f
    Box(look, look.white, -hw + 0.1f, -hw + 0.1f + pw, 0.52f, 0.64f, -hd + 0.14f, -hd + 0.5f)
    Box(look, look.white, hw - 0.1f - pw, hw - 0.1f, 0.52f, 0.64f, -hd + 0.14f, -hd + 0.5f)
}

@Composable
private fun SceneScope.Wardrobe(s: Size, look: FurnitureLook) {
    val w = s.x; val h = s.y; val d = s.z
    val hw = w / 2f; val hd = d / 2f
    Box(look, look.dark, -hw + 0.02f, hw - 0.02f, 0f, 0.08f, -hd, hd - 0.03f)        // plinth
    Box(look, look.body, -hw, hw, 0.08f, h, -hd, hd - 0.02f)                          // carcass
    val g = 0.006f
    Box(look, look.soft, -hw + g, -g, 0.1f, h - 0.02f, hd - 0.02f, hd)                // doors
    Box(look, look.soft, g, hw - g, 0.1f, h - 0.02f, hd - 0.02f, hd)
    Box(look, look.wood, -0.05f, -0.03f, h * 0.42f, h * 0.62f, hd, hd + 0.025f)        // handles
    Box(look, look.wood, 0.03f, 0.05f, h * 0.42f, h * 0.62f, hd, hd + 0.025f)
}

@Composable
private fun SceneScope.Fridge(s: Size, look: FurnitureLook) {
    val w = s.x; val h = s.y; val d = s.z
    val hw = w / 2f; val hd = d / 2f
    Box(look, look.dark, -hw + 0.03f, hw - 0.03f, 0f, 0.04f, -hd, hd - 0.05f)
    Box(look, look.body, -hw, hw, 0.04f, h, -hd, hd - 0.05f)                          // cabinet
    val split = h * 0.36f
    Box(look, look.soft, -hw, hw, 0.05f, split - 0.006f, hd - 0.05f, hd - 0.01f)      // freezer door
    Box(look, look.soft, -hw, hw, split + 0.006f, h, hd - 0.05f, hd - 0.01f)          // fridge door
    Box(look, look.metal, hw - 0.07f, hw - 0.05f, split + 0.08f, split + 0.5f, hd - 0.01f, hd)
    Box(look, look.metal, hw - 0.07f, hw - 0.05f, split - 0.3f, split - 0.06f, hd - 0.01f, hd)
}

@Composable
private fun SceneScope.Washer(s: Size, look: FurnitureLook) {
    val w = s.x; val h = s.y; val d = s.z
    val hw = w / 2f; val hd = d / 2f
    Box(look, look.body, -hw, hw, 0.02f, h, -hd, hd - 0.01f)
    Box(look, look.dark, -hw + 0.02f, hw - 0.02f, 0f, 0.02f, -hd, hd - 0.03f)
    Box(look, look.soft, -hw + 0.01f, hw - 0.01f, h - 0.11f, h - 0.01f, hd - 0.01f, hd)   // control panel
    Box(look, look.dark, hw - 0.16f, hw - 0.06f, h - 0.08f, h - 0.04f, hd, hd + 0.005f)  // display
    val cy = h * 0.46f
    Ring(look, look.metal, Position(0f, cy, hd + 0.005f), radius = w * 0.3f, tube = 0.022f)
    CylinderNode(
        radius = w * 0.27f, height = 0.01f,
        position = Position(0f, cy, hd),
        rotation = Rotation(x = 90f),
        materialInstance = look.glass,
        apply = look.part,
    )
}

@Composable
private fun SceneScope.Tv(s: Size, look: FurnitureLook) {
    val w = s.x; val h = s.y; val d = s.z
    val hw = w / 2f; val hd = d / 2f
    Box(look, look.body, -w * 0.22f, w * 0.22f, 0f, 0.02f, -hd, hd)                 // stand foot
    Box(look, look.body, -0.04f, 0.04f, 0.02f, 0.1f, -0.03f, 0.01f)                  // neck
    Box(look, look.dark, -hw, hw, 0.08f, h, -0.02f, 0.015f)                           // panel
    Box(look, look.glass, -hw + 0.012f, hw - 0.012f, 0.092f, h - 0.012f, 0.015f, 0.02f) // screen
}

@Composable
private fun SceneScope.Bike(s: Size, look: FurnitureLook) {
    val w = s.x; val h = s.y; val d = s.z
    val r = 0.34f; val t = 0.022f
    val rear = -w / 2f + r + 0.02f; val front = w / 2f - r - 0.02f
    val hub = r + 0.02f
    Ring(look, look.dark, Position(rear, hub, 0f), r, 0.025f)
    Ring(look, look.dark, Position(front, hub, 0f), r, 0.025f)
    val bb = Position(rear + 0.45f, 0.3f, 0f)            // bottom bracket
    val seat = Position(rear + 0.3f, h * 0.82f, 0f)
    val head = Position(front - 0.18f, h * 0.84f, 0f)
    Bar(look, look.body, rear, hub, bb.x, bb.y, 0f, t)                // chain stay
    Bar(look, look.body, rear, hub, seat.x, seat.y, 0f, t)            // seat stay
    Bar(look, look.body, bb.x, bb.y, seat.x, seat.y, 0f, t * 1.3f)    // seat tube
    Bar(look, look.body, bb.x, bb.y, head.x, head.y - 0.08f, 0f, t * 1.4f) // down tube
    Bar(look, look.body, seat.x, seat.y - 0.06f, head.x, head.y - 0.02f, 0f, t * 1.2f) // top tube
    Bar(look, look.metal, front, hub, head.x, head.y, 0f, t)          // fork
    Box(look, look.dark, seat.x - 0.13f, seat.x + 0.1f, seat.y, seat.y + 0.05f, -0.07f, 0.07f) // saddle
    Box(look, look.dark, head.x - 0.02f, head.x + 0.02f, h - 0.04f, h, -d / 2f, d / 2f)       // handlebar
    Bar(look, look.metal, head.x, head.y, head.x - 0.01f, h - 0.03f, 0f, t)                    // stem
}

@Composable
private fun SceneScope.Stroller(s: Size, look: FurnitureLook) {
    val w = s.x; val h = s.y; val d = s.z
    val hw = w / 2f; val hd = d / 2f
    val r = 0.1f
    for (x in listOf(-hw + 0.03f, hw - 0.03f)) for (z in listOf(-hd + r, hd - r)) {
        Ring(look, look.dark, Position(x, r, z), r, 0.025f, facingX = true)
    }
    Box(look, look.metal, -hw + 0.02f, hw - 0.02f, r - 0.01f, r + 0.01f, -hd + r, -hd + r + 0.02f)
    Box(look, look.metal, -hw + 0.02f, hw - 0.02f, r - 0.01f, r + 0.01f, hd - r - 0.02f, hd - r)
    Box(look, look.body, -hw + 0.07f, hw - 0.07f, 0.42f, 0.72f, -hd + 0.18f, hd - 0.08f)       // bassinet
    Box(look, look.soft, -hw + 0.07f, hw - 0.07f, 0.72f, 0.95f, -hd + 0.18f, -hd + 0.5f)       // hood
    // Frame from the wheels up to the handle at the back.
    for (x in listOf(-hw + 0.05f, hw - 0.05f)) {
        Box(look, look.metal, x - 0.012f, x + 0.012f, r, 0.45f, -0.01f, 0.01f)
    }
    Box(look, look.metal, -hw + 0.05f, hw - 0.05f, h - 0.03f, h, -hd + 0.02f, -hd + 0.05f)     // handle
    Box(look, look.metal, -hw + 0.04f, -hw + 0.065f, 0.45f, h, -hd + 0.03f, -hd + 0.05f)
    Box(look, look.metal, hw - 0.065f, hw - 0.04f, 0.45f, h, -hd + 0.03f, -hd + 0.05f)
}

@Composable
private fun SceneScope.Parcel(s: Size, look: FurnitureLook) {
    val hw = s.x / 2f; val hd = s.z / 2f
    Box(look, look.body, -hw, hw, 0f, s.y, -hd, hd)
}
