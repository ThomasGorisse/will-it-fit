package com.gorisse.thomas.willitfit.scene

import androidx.compose.foundation.layout.size
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.dp
import com.google.android.filament.Scene
import com.gorisse.thomas.willitfit.fit.Preset
import com.gorisse.thomas.willitfit.instrumentedTestRule
import io.github.sceneview.SceneView
import io.github.sceneview.model.ModelInstance
import io.github.sceneview.model.isDestroyed
import io.github.sceneview.model.renderableEntities
import io.github.sceneview.rememberEngine
import io.github.sceneview.rememberModelLoader
import io.github.sceneview.rememberScene
import kotlinx.coroutines.CompletableDeferred
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class FurnitureSwapTest {
    private val compose = createComposeRule()
    @get:Rule val rules = instrumentedTestRule(compose)

    @Test fun wideDoorLoadsTenTilesFromOneParquetFileEvenAfterFallback() {
        val visible = mutableStateOf(true)
        val release = CompletableDeferred<Unit>()
        val reads = mutableListOf<String>()
        val decor = mutableStateOf<StageDecor?>(null)
        val fade = DecorFade()
        compose.mainClock.autoAdvance = false
        compose.setContent {
            val engine = rememberEngine()
            val loader = rememberModelLoader(engine)
            if (visible.value) {
                val floor = rememberStageDecor(loader, RoomPalette.FitDay, fade, copies = 10) { file, count ->
                    release.await()
                    reads += file
                    loader.loadInstancedModel(file, count)
                }
                SideEffect { decor.value = floor }
            }
        }
        compose.mainClock.advanceTimeBy(MODEL_FALLBACK_MS + 64)
        compose.runOnIdle {
            assertTrue(checkNotNull(decor.value).models.isEmpty())
            release.complete(Unit)
        }
        compose.waitUntil(20_000) {
            compose.mainClock.advanceTimeByFrame()
            !decor.value?.models.isNullOrEmpty()
        }
        val tiles = compose.runOnIdle {
            assertEquals(listOf("models/floor.glb"), reads)
            // Until the first frame with the tiles, the whole stage must be covered.
            assertTrue(fade.visible && fade.opacity.value == 1f)
            val models = checkNotNull(decor.value).models
            assertEquals(10, models.size)
            assertEquals(10, models.map { it.root }.distinct().size)
            assertTrue(models.all { it.asset === models.first().asset })
            visible.value = false
            models
        }
        compose.mainClock.advanceTimeByFrame()
        compose.runOnIdle { assertTrue(tiles.all { it.isDestroyed }) }
    }

    @Test fun oldFurnitureStaysInFilamentUntilItsReplacementIsReady() {
        val pick = mutableStateOf(Preset.SOFA_3)
        val visible = mutableStateOf(true)
        val bed = CompletableDeferred<Unit>()
        val sofa = CompletableDeferred<Unit>()
        val fridge = CompletableDeferred<Unit>()
        val loads = mutableMapOf<String, ModelInstance>()
        lateinit var scene: Scene
        compose.mainClock.autoAdvance = false
        compose.setContent {
            val engine = rememberEngine()
            val loader = rememberModelLoader(engine)
            val stage = rememberScene(engine)
            SideEffect { scene = stage }
            if (visible.value) {
                val dims = pick.value.dimensions
                val furniture = rememberStageFurniture(loader, dims) { file ->
                    when (file) {
                        "models/bed.glb" -> bed.await()
                        "models/sofa2.glb" -> sofa.await()
                        "models/fridge.glb" -> fridge.await()
                    }
                    // Real bundled meshes, deterministic completion even on the software GPU.
                    loader.createModelInstance(assetFileLocation = file).also {
                        check(loads.put(file, it) == null) { "Reloaded $file" }
                    }
                }
                SceneView(
                    modifier = Modifier.size(96.dp), engine = engine, modelLoader = loader,
                    scene = stage, autoCenterContent = false,
                ) {
                    Node {
                        val look = rememberFurnitureLook(FurnitureFabric, roomLit = true)
                        StageObject(furniture, furniture?.dims ?: dims, look, onShown = {})
                    }
                }
            }
        }

        fun assertOnly(vararg allowed: Preset) = compose.runOnIdle {
            val attached = loads.filterValues { instance ->
                if (instance.isDestroyed) return@filterValues false
                val parts = instance.renderableEntities
                assertTrue(parts.isNotEmpty())
                val count = parts.count { scene.hasEntity(it) }
                assertTrue("Partly detached furniture", count == 0 || count == parts.size)
                count > 0
            }.keys
            assertEquals("Visible GLBs: $attached", 1, attached.size)
            assertTrue("Expected ${allowed.toList()}, saw $attached",
                allowed.any { modelFile(it.shape, it.id) == attached.single() })
        }

        fun switch(from: Preset, to: Preset, gate: CompletableDeferred<Unit>) {
            compose.runOnIdle { pick.value = to }
            repeat(33) { // 528 ms at 16 ms per frame, longer than the Pixel 4a gap.
                compose.mainClock.advanceTimeByFrame()
                assertOnly(from)
            }
            compose.runOnIdle { gate.complete(Unit) }
            // The test dispatcher may resume the load on the next tick. Check that
            // tick too, including the frame that changes the ModelNode.
            repeat(3) {
                compose.mainClock.advanceTimeByFrame()
                assertOnly(from, to)
            }
            assertOnly(to)
        }

        compose.mainClock.advanceTimeBy(80)
        assertOnly(Preset.SOFA_3)
        // Change back while the load is suspended. The next request must still be able
        // to use the bed, and the original sofa must stay mounted throughout.
        compose.runOnIdle { pick.value = Preset.BED_140 }
        compose.mainClock.advanceTimeByFrame()
        assertOnly(Preset.SOFA_3)
        compose.runOnIdle { pick.value = Preset.SOFA_3 }
        compose.mainClock.advanceTimeByFrame()
        assertOnly(Preset.SOFA_3)
        switch(Preset.SOFA_3, Preset.BED_140, bed)
        switch(Preset.BED_140, Preset.SOFA_2, sofa)
        // Back to the original instance in a single frame, without a second load.
        compose.runOnIdle { pick.value = Preset.SOFA_3 }
        compose.mainClock.advanceTimeByFrame()
        assertOnly(Preset.SOFA_3)
        switch(Preset.SOFA_3, Preset.FRIDGE, fridge)
        compose.runOnIdle {
            assertTrue(loads.getValue("models/bed.glb").isDestroyed)
            assertEquals(3, loads.values.count { !it.isDestroyed })
            visible.value = false
        }
        compose.mainClock.advanceTimeByFrame()
        compose.runOnIdle { assertTrue(loads.values.all { it.isDestroyed }) }
    }
}
