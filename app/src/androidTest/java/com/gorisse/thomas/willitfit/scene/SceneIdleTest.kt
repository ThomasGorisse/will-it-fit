package com.gorisse.thomas.willitfit.scene

import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Composition
import androidx.compose.runtime.ExperimentalComposeRuntimeApi
import androidx.compose.runtime.InternalComposeApi
import androidx.compose.runtime.RecomposeScope
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.currentComposer
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.tooling.CompositionObserver
import androidx.compose.runtime.tooling.ObservableComposition
import androidx.compose.runtime.tooling.setObserver
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.platform.AndroidUiDispatcher
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import com.gorisse.thomas.willitfit.fit.Door
import com.gorisse.thomas.willitfit.fit.LengthUnit
import com.gorisse.thomas.willitfit.fit.Preset
import com.gorisse.thomas.willitfit.fit.checkDoor
import com.gorisse.thomas.willitfit.instrumentedTestRule
import com.gorisse.thomas.willitfit.ui.HomeScreen
import com.gorisse.thomas.willitfit.ui.WillItFitTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Ignore
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalComposeRuntimeApi::class, InternalComposeApi::class, ExperimentalTestApi::class)
class SceneIdleTest {
    private val compose = createAndroidComposeRule<ComponentActivity>()
    @get:Rule val rules = instrumentedTestRule(compose)

    private val sofa = Preset.SOFA_3.dimensions

    @Ignore("Software-GPU CI emulator never finishes loading the model; passes on a Pixel 4a. See will-it-fit#150")
    @Test fun theHomeSofaSettlesAfterLoading() {
        checkIdle { unit ->
            HomeScreen(dims = sofa, unit = unit, arAvailable = false, onDims = {}, onAr = {},
                onDoor = {}, onSettings = {})
        }
    }

    @Ignore("Software-GPU CI emulator never finishes loading the model; passes on a Pixel 4a. See will-it-fit#150")
    @Test fun theDoorSofaMovesWithoutRecomposingTheScene() {
        var model: DoorModel? = null
        val positions = mutableListOf<Float>()
        checkIdle(sample = {
            val loaded = checkNotNull(model)
            val manager = loaded.engine.transformManager
            val transform = FloatArray(16)
            manager.getWorldTransform(manager.getInstance(checkNotNull(loaded.instance).root), transform)
            positions += transform[14] // world Z of the actual sofa
        }) { unit ->
            val door = Door.typicalFor(unit)
            val prepared = rememberDoorModel(sofa)
            SideEffect { model = prepared }
            DoorScene(sofa, door, checkDoor(sofa, door), LengthUnit.CM, FurnitureFabric, RoomPalette.Day, prepared = prepared)
        }
        assertTrue("The carry animation must run during the observation", positions.max() - positions.min() > 0.1f)
    }

    private fun checkIdle(sample: () -> Unit = {}, screen: @Composable (LengthUnit) -> Unit) {
        val unit = mutableStateOf(LengthUnit.CM)
        lateinit var composition: Composition
        compose.setSceneContentAndAwaitModel {
            val current = currentComposer.composition
            SideEffect { composition = current }
            WillItFitTheme { screen(unit.value) }
        }
        runBlocking(AndroidUiDispatcher.Main) {
            val counter = ScopeCounter()
            val handle = checkNotNull(composition.setObserver(counter))
            try {
                unit.value = LengthUnit.INCH
                delay(2_000)
                val baseline = counter.entries
                assertTrue("The observer must see the unit change", baseline > 0)
                // Sample Android frames for a full carry cycle, including both pauses.
                val start = withFrameMillis { it }
                do {
                    val now = withFrameMillis { time ->
                        sample()
                        time
                    }
                } while (now - start < 6_000)
                assertEquals("Scopes entered at rest", baseline, counter.entries)
            } finally {
                handle.dispose()
            }
        }
    }

    private class ScopeCounter : CompositionObserver {
        var entries = 0
        override fun onScopeEnter(scope: RecomposeScope) { entries++ }
        override fun onScopeExit(scope: RecomposeScope) {}
        override fun onBeginComposition(composition: ObservableComposition) {}
        override fun onEndComposition(composition: ObservableComposition) {}
        override fun onReadInScope(scope: RecomposeScope, value: Any) {}
        override fun onScopeInvalidated(scope: RecomposeScope, value: Any?) {}
        override fun onScopeDisposed(scope: RecomposeScope) {}
    }
}
