package com.gorisse.thomas.willitfit.scene

import android.util.Log
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.gorisse.thomas.willitfit.LOG_TAG
import com.gorisse.thomas.willitfit.fit.Dimensions
import com.gorisse.thomas.willitfit.fit.Preset
import com.gorisse.thomas.willitfit.fit.shape
import io.github.sceneview.loaders.ModelLoader
import io.github.sceneview.model.ModelInstance
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay

/** A null instance here means a ready silhouette. A null StageFurniture means first load. */
internal data class StageFurniture(val dims: Dimensions, val instance: ModelInstance?)

/** Frames from the retained mesh belong to the previous sheet, even during a new load. */
internal fun StageFurniture?.selectionFrame(requested: Dimensions, commit: (() -> Unit)?): (() -> Unit)? =
    if (this?.dims == requested) commit else null

/** Keep the old carry and tint with the old mesh. Edits to the same object apply immediately. */
@Composable
internal fun <T> StageFurniture?.displayedVerdict(requested: Dimensions, verdict: T): T {
    var last by remember { mutableStateOf(verdict) }
    if (this != null && dims != requested && verdict != null) return last
    SideEffect { last = verdict }
    return verdict
}

private const val MODEL_LIMIT = 3

/**
 * One owner per stage, never shared with an AR placement or another loader. SceneView's
 * rememberModelInstance destroys the asset on disposal, so keeping just its last value across
 * key(file) would leave the old node pointing at freed entities. Own the assets here instead.
 */
private class StageModels(
    private val loader: ModelLoader,
    private val loadInstance: suspend (String) -> ModelInstance,
) {
    private val models = linkedMapOf<String, ModelInstance>()
    var displayed: StageFurniture? = null
        private set

    operator fun get(file: String) = models[file]

    suspend fun load(file: String): ModelInstance? {
        models[file]?.let { return it }
        if (models.size == MODEL_LIMIT) {
            // A fast sequence of picks can supersede a completed load before it is drawn.
            val oldest = models.keys.first { models[it] !== displayed?.instance }
            loader.destroyModel(models.remove(oldest)!!.asset)
        }
        return try {
            loadInstance(file).also { models[file] = it }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            Log.w(LOG_TAG, "Could not load $file", error)
            null
        }
    }

    fun show(furniture: StageFurniture) {
        if (displayed == furniture) return
        displayed = furniture
        val file = modelFile(furniture.dims.shape, furniture.dims.presetId)
        models.remove(file)?.let { models[file] = it }
    }

    suspend fun warmUp() {
        for (preset in listOf(Preset.SOFA_3, Preset.BED_140, Preset.SOFA_2)) {
            if (models.size == MODEL_LIMIT) break
            load(modelFile(preset.shape, preset.id))
        }
    }

    fun dispose() {
        models.values.forEach { loader.destroyModel(it.asset) }
        models.clear()
        displayed = null
    }
}

@Composable
internal fun rememberStageFurniture(
    loader: ModelLoader,
    dims: Dimensions,
    warmUp: Boolean = false,
    loadInstance: suspend (String) -> ModelInstance = { loader.awaitModelInstance(it) },
): StageFurniture? = key(loader) {
    val models = remember { StageModels(loader, loadInstance) }
    DisposableEffect(models) { onDispose { models.dispose() } }
    val file = modelFile(dims.shape, dims.presetId)
    var instance by remember(file) { mutableStateOf(models[file]) }
    var fallback by remember(file) { mutableStateOf(false) }
    // Only the request changes key. Keep the last committed object mounted until gltfio
    // has finished uploading its replacement. A cancelled request cannot publish later.
    LaunchedEffect(file) {
        if (instance == null) {
            instance = models.load(file)
            if (instance == null) fallback = true
        }
        if (warmUp && instance != null) {
            delay(1_000) // Keep speculative loads out of the initial reveal and camera glide.
            models.warmUp()
        }
    }
    if (instance == null && !fallback) {
        LaunchedEffect(file) {
            delay(MODEL_FALLBACK_MS)
            fallback = true
        }
        models.displayed
    } else {
        val ready = StageFurniture(dims, instance)
        SideEffect { models.show(ready) }
        ready
    }
}
