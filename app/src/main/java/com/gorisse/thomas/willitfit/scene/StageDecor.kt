package com.gorisse.thomas.willitfit.scene

import android.util.Log
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import com.gorisse.thomas.willitfit.LOG_TAG
import io.github.sceneview.loaders.ModelLoader
import io.github.sceneview.model.Model
import io.github.sceneview.model.ModelInstance
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch

/** A missing asset uses the existing plain floor or rug. Null decor is still loading. */
internal class StageDecor(val palette: RoomPalette, val models: List<ModelInstance>)

/**
 * Prepare the whole floor before switching the lights. produceState retains the previous
 * set until the replacement can be mounted, including all tiles in a wide doorway.
 */
@Composable
internal fun rememberStageDecor(
    loader: ModelLoader,
    palette: RoomPalette,
    fade: DecorFade,
    copies: Int = 1,
    file: String = if (palette.isNight) "models/floor_night.glb" else "models/floor.glb",
    loadTiles: suspend (String, Int) -> List<ModelInstance> = { path, count ->
        loader.loadInstancedModel(path, count)
    },
): StageDecor? = key(loader) {
    // All tiles share one asset. Own it from publication, even if the screen goes away
    // before Compose mounts it, and retire the previous asset only after detaching its nodes.
    val owned = remember { mutableSetOf<Model>() }
    DisposableEffect(Unit) {
        onDispose { owned.forEach(loader::destroyModel) }
    }
    val state = produceState<StageDecor?>(null, file, copies) {
        var late = false
        val fallback = launch {
            delay(MODEL_FALLBACK_MS)
            late = true
            value = StageDecor(palette, emptyList())
        }
        val models = try {
            // Only the texture-free parquet is tiled. The rug still needs its texture upload.
            if (copies == 1) listOf(loader.awaitModelInstance(file)) else loadTiles(file, copies)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            Log.w(LOG_TAG, "Could not load $file", error)
            emptyList()
        } finally {
            fallback.cancel()
        }
        val asset = models.firstOrNull()?.asset
        if (asset == null || models.size != copies) {
            asset?.let(loader::destroyModel)
            value = StageDecor(palette, emptyList())
            return@produceState
        }
        var published = false
        fun publish() {
            owned += asset
            value = StageDecor(palette, models)
            published = true
        }
        try {
            ensureActive()
            if (late) fade.replace(loader.engine, ::publish) else publish()
        } finally {
            // Navigation can cancel the fade before the swap.
            if (!published) loader.destroyModel(asset)
        }
    }
    val current = state.value
    SideEffect {
        if (state.value === current) {
            val mounted = current?.models?.firstOrNull()?.asset
            owned.removeAll { asset ->
                if (asset === mounted) return@removeAll false
                loader.destroyModel(asset)
                true
            }
        }
    }
    current
}
