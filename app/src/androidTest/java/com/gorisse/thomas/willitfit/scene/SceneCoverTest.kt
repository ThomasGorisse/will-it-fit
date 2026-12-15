package com.gorisse.thomas.willitfit.scene

import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.junit4.createComposeRule
import com.gorisse.thomas.willitfit.instrumentedTestRule
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class SceneCoverTest {
    private val compose = createComposeRule()
    @get:Rule val rules = instrumentedTestRule(compose)

    @Test fun anEarlyEmptyFrameCannotRevealTheSurfaceWhileTheModelLoads() {
        val geometry = mutableStateOf<FurnitureGeometry?>(null)
        var uploaded = false
        var requests = 0
        lateinit var frame: (Long) -> Unit
        compose.mainClock.autoAdvance = false
        compose.setContent {
            SceneCover(Color.White, geometry.value, requestRender = { requests++ }, resourcesReady = { uploaded }) { callback ->
                SideEffect { frame = callback }
            }
        }
        val progress = compose.onNode(SemanticsMatcher.keyIsDefined(SemanticsProperties.ProgressBarRangeInfo))
        compose.runOnIdle { frame(1L) }
        compose.mainClock.advanceTimeBy(8_000)
        progress.assertExists()
        compose.runOnIdle { geometry.value = FurnitureGeometry.Model }
        compose.mainClock.advanceTimeByFrame()
        progress.assertExists()
        compose.runOnIdle { assertEquals(1, requests); frame(2L) }
        compose.mainClock.advanceTimeBy(500)
        progress.assertExists()
        compose.runOnIdle { uploaded = true; frame(3L) }
        compose.mainClock.advanceTimeBy(500)
        progress.assertDoesNotExist()
        compose.onNode(SemanticsMatcher.expectValue(SceneRevealKey, SceneReveal.ModelFrame)).assertExists()
    }

    @Test fun theModelGracePeriodStartsAtTheFirstFrame() {
        lateinit var frame: (Long) -> Unit
        compose.mainClock.autoAdvance = false
        compose.setContent {
            SceneCover(Color.White, geometry = null, requestRender = {}) { callback ->
                SideEffect { frame = callback }
            }
        }
        val progress = compose.onNode(SemanticsMatcher.keyIsDefined(SemanticsProperties.ProgressBarRangeInfo))
        compose.mainClock.advanceTimeBy(800)
        compose.runOnIdle { frame(1L) }
        compose.mainClock.advanceTimeBy(9_600)
        progress.assertExists()
        // The ten-second grace period and fade finish before the absolute deadline.
        compose.mainClock.advanceTimeBy(800)
        progress.assertDoesNotExist()
        compose.onNode(SemanticsMatcher.expectValue(SceneRevealKey, SceneReveal.TimeoutAfterFrame)).assertExists()
    }

    @Test fun theCoverExpiresTwelveSecondsAfterCompositionWithoutAnyFrame() {
        compose.mainClock.autoAdvance = false
        compose.setContent {
            SceneCover(Color.White, FurnitureGeometry.Model, requestRender = {}) { }
        }
        val progress = compose.onNode(SemanticsMatcher.keyIsDefined(SemanticsProperties.ProgressBarRangeInfo))
        compose.mainClock.advanceTimeBy(11_984)
        progress.assertExists()
        compose.mainClock.advanceTimeByFrame()
        // Commit the state change scheduled at the deadline.
        compose.mainClock.advanceTimeByFrame()
        progress.assertDoesNotExist()
        compose.onNode(SemanticsMatcher.expectValue(SceneRevealKey, SceneReveal.NoFrame)).assertExists()
    }

    @Test fun aPresentedSilhouetteIsReportedAsTheFallback() {
        lateinit var frame: (Long) -> Unit
        compose.mainClock.autoAdvance = false
        compose.setContent {
            SceneCover(Color.White, FurnitureGeometry.Silhouette, requestRender = {}) { callback ->
                SideEffect { frame = callback }
            }
        }
        compose.runOnIdle { frame(1L) }
        compose.mainClock.advanceTimeBy(500)
        compose.onNode(SemanticsMatcher.expectValue(SceneRevealKey, SceneReveal.SilhouetteFrame)).assertExists()
    }
}
