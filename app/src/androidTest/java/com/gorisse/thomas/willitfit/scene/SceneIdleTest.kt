package com.gorisse.thomas.willitfit.scene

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
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.junit4.createComposeRule
import com.gorisse.thomas.willitfit.fit.Door
import com.gorisse.thomas.willitfit.fit.LengthUnit
import com.gorisse.thomas.willitfit.fit.Preset
import com.gorisse.thomas.willitfit.fit.checkDoor
import com.gorisse.thomas.willitfit.ui.HomeScreen
import com.gorisse.thomas.willitfit.ui.WillItFitTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalComposeRuntimeApi::class, InternalComposeApi::class, ExperimentalTestApi::class)
class SceneIdleTest {
    @get:Rule val compose = createComposeRule(effectContext = object : MotionDurationScale {
        override val scaleFactor = 1f
    })

    private val sofa = Preset.SOFA_3.dimensions

    @Test fun theHomeSofaSettlesAfterLoading() {
        checkIdle { unit ->
            HomeScreen(dims = sofa, unit = unit, arAvailable = false, onDims = {}, onAr = {},
                onDoor = {}, onSettings = {})
        }
    }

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
            DoorScene(sofa, door, checkDoor(sofa, door), FurnitureFabric, RoomPalette.Day, prepared = prepared)
        }
        assertTrue("The carry animation must run during the observation", positions.max() - positions.min() > 0.1f)
    }

    private fun checkIdle(sample: () -> Unit = {}, screen: @Composable (LengthUnit) -> Unit) {
        val unit = mutableStateOf(LengthUnit.CM)
        lateinit var composition: Composition
        compose.mainClock.autoAdvance = false
        compose.setContent {
            val current = currentComposer.composition
            SideEffect { composition = current }
            WillItFitTheme { screen(unit.value) }
        }
        val cover = compose.onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsProperties.ProgressBarRangeInfo))
        cover.assertCountEquals(1)
        compose.waitUntil(60_000) {
            compose.mainClock.advanceTimeByFrame()
            cover.fetchSemanticsNodes().isEmpty()
        }
        val counter = ScopeCounter()
        val handle = compose.runOnIdle { checkNotNull(composition.setObserver(counter)) }
        try {
            // A real UI change must reach the observer, including when only a child scope restarts.
            compose.runOnIdle { unit.value = LengthUnit.INCH }
            compose.mainClock.advanceTimeBy(2_000)
            val baseline = compose.runOnIdle { counter.entries }
            assertTrue("The observer must see the unit change", baseline > 0)
            // Six seconds spans an entire carry cycle, including travel and both pauses.
            repeat(12) {
                compose.mainClock.advanceTimeBy(500)
                compose.runOnIdle(sample)
            }
            compose.runOnIdle { assertEquals("Scopes entered at rest", baseline, counter.entries) }
        } finally {
            compose.runOnIdle { handle.dispose() }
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
