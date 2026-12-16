package com.gorisse.thomas.willitfit.scene

import android.util.Log
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.produceState
import com.gorisse.thomas.willitfit.LOG_TAG
import io.github.sceneview.loaders.ModelLoader
import io.github.sceneview.model.ModelInstance
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.withTimeoutOrNull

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
    copies: Int = 1,
    file: String = if (palette.isNight) "models/floor_night.glb" else "models/floor.glb",
): StageDecor? = key(loader) {
    val current = produceState<StageDecor?>(null, file, copies) {
        val models = mutableListOf<ModelInstance>()
        try {
            val ready = withTimeoutOrNull(MODEL_FALLBACK_MS) {
                repeat(copies) { models += loader.awaitModelInstance(file) }
                StageDecor(palette, models.toList())
            }
            value = ready ?: StageDecor(palette, emptyList())
            if (ready != null) models.clear() // Ownership passed to the mounted set.
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            Log.w(LOG_TAG, "Could not load $file", error)
            value = StageDecor(palette, emptyList())
        } finally {
            models.forEach { loader.destroyModel(it.asset) }
        }
    }.value
    DisposableEffect(current) {
        onDispose { current?.models?.forEach { loader.destroyModel(it.asset) } }
    }
    current
}
