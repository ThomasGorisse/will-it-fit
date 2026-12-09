package com.gorisse.thomas.willitfit.scene

import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.junit4.createComposeRule
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class SceneCoverTest {
    @get:Rule val compose = createComposeRule()

    @Test fun anEarlyEmptyFrameCannotRevealTheSurfaceWhileTheModelLoads() {
        val ready = mutableStateOf(false)
        var uploaded = false
        var requests = 0
        lateinit var frame: (Long) -> Unit
        compose.mainClock.autoAdvance = false
        compose.setContent {
            SceneCover(Color.White, ready.value, requestRender = { requests++ }, resourcesReady = { uploaded }) { callback -> SideEffect { frame = callback } }
        }
        val progress = compose.onNode(SemanticsMatcher.keyIsDefined(SemanticsProperties.ProgressBarRangeInfo))
        compose.runOnIdle { frame(1L) }
        compose.mainClock.advanceTimeBy(8_000)
        progress.assertExists()
        compose.runOnIdle { ready.value = true }
        compose.mainClock.advanceTimeByFrame()
        progress.assertExists()
        compose.runOnIdle { assertEquals(1, requests); frame(2L) }
        compose.mainClock.advanceTimeBy(500)
        progress.assertExists()
        compose.runOnIdle { uploaded = true; frame(3L) }
        compose.mainClock.advanceTimeBy(500)
        progress.assertDoesNotExist()
    }

    @Test fun theSafetyTimeoutStartsOnlyOnceAFrameReachedTheSurface() {
        lateinit var frame: (Long) -> Unit
        compose.mainClock.autoAdvance = false
        compose.setContent {
            SceneCover(Color.White, ready = false, requestRender = {}) { callback ->
                SideEffect { frame = callback }
            }
        }
        val progress = compose.onNode(SemanticsMatcher.keyIsDefined(SemanticsProperties.ProgressBarRangeInfo))
        compose.mainClock.advanceTimeBy(30_000)
        progress.assertExists()
        compose.runOnIdle { frame(1L) }
        compose.mainClock.advanceTimeBy(4_000)
        progress.assertExists()
        // The scene went idle after its first frame and never called back again.
        compose.mainClock.advanceTimeBy(7_000)
        progress.assertDoesNotExist()
    }
}
