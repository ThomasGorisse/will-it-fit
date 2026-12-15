package com.gorisse.thomas.willitfit.scene

import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.junit4.createComposeRule
import com.gorisse.thomas.willitfit.fit.BootPreset
import com.gorisse.thomas.willitfit.fit.LengthUnit
import com.gorisse.thomas.willitfit.fit.Preset
import com.gorisse.thomas.willitfit.fit.checkCarBoot
import com.gorisse.thomas.willitfit.instrumentedTestRule
import com.gorisse.thomas.willitfit.ui.fieldLength
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.awaitCancellation
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class SceneCoverTest {
    private val compose = createComposeRule()
    @get:Rule val rules = instrumentedTestRule(compose)

    @Test fun bootVerdictWaitsForTheNeutralFrameWhenWidthIsClearedOrZeroed() {
        val result = checkCarBoot(Preset.SOFA_3.dimensions, BootPreset.PEUGEOT_3008.boot)
        val width = mutableStateOf("105")
        val fences = mutableListOf<CompletableDeferred<Unit>>()
        var showingVerdict = false
        lateinit var frame: () -> Unit
        compose.mainClock.autoAdvance = false
        compose.setContent {
            val valid = fieldLength(width.value, LengthUnit.CM, null) != null
            val listener = rememberBootFrameListener(
                hasVerdict = result.forScene(valid) != null,
                awaitRender = { CompletableDeferred<Unit>().also { fences.add(it) }.await() },
                onVerdictFrame = { showingVerdict = it },
            )
            SideEffect { frame = listener }
        }
        fun step(action: () -> Unit) {
            compose.runOnIdle(action)
            compose.mainClock.advanceTimeByFrame()
        }
        for (invalid in listOf("", "0")) {
            step { frame(); width.value = invalid }
            step {
                // Recomposition alone cannot retire the old frame.
                assertEquals(true, showingVerdict)
                assertEquals(0, fences.size)
                frame()
                frame()
            }
            step {
                assertEquals(true, showingVerdict)
                fences.single().complete(Unit)
                width.value = "0"
            }
            step {
                assertEquals(false, showingVerdict)
                width.value = "105"
                fences.clear()
            }
        }
        // A correction overtakes the swap. Its completion cannot clear the new verdict.
        step { frame(); width.value = "" }
        step { frame() }
        step { width.value = "105" }
        step { frame(); fences.single().complete(Unit) }
        compose.runOnIdle { assertEquals(true, showingVerdict) }
    }

    @Test fun bootVerdictExpiresAfter500MsEvenIfSubmissionOrRenderingStalls() {
        var waitingForSubmission = true
        var waitingForRender = true
        lateinit var submit: () -> Unit
        compose.mainClock.autoAdvance = false
        compose.setContent {
            rememberBootFrameListener(
                hasVerdict = false,
                awaitRender = { error("No frame submitted") },
                onVerdictFrame = { waitingForSubmission = it },
            )
            val listener = rememberBootFrameListener(
                hasVerdict = false,
                awaitRender = { awaitCancellation() },
                onVerdictFrame = { waitingForRender = it },
            )
            SideEffect { submit = listener }
        }
        // A late submission must not restart the timeout.
        compose.mainClock.advanceTimeBy(240)
        compose.runOnIdle { submit() }
        compose.mainClock.advanceTimeBy(240)
        compose.runOnIdle {
            assertEquals(true, waitingForSubmission)
            assertEquals(true, waitingForRender)
        }
        compose.mainClock.advanceTimeBy(48)
        compose.runOnIdle {
            assertEquals(false, waitingForSubmission)
            assertEquals(false, waitingForRender)
        }
    }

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
