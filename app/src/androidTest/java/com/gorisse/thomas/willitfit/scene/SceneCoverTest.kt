package com.gorisse.thomas.willitfit.scene

import android.content.pm.ActivityInfo
import android.content.res.Configuration
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.Density
import androidx.test.platform.app.InstrumentationRegistry
import com.gorisse.thomas.willitfit.R
import com.gorisse.thomas.willitfit.fit.BootPreset
import com.gorisse.thomas.willitfit.fit.LengthUnit
import com.gorisse.thomas.willitfit.fit.Preset
import com.gorisse.thomas.willitfit.fit.checkCarBoot
import com.gorisse.thomas.willitfit.instrumentedTestRule
import com.gorisse.thomas.willitfit.shouldRecreateHost
import com.gorisse.thomas.willitfit.ui.HomeScreen
import com.gorisse.thomas.willitfit.ui.StudioTheme
import com.gorisse.thomas.willitfit.ui.WifPalette
import com.gorisse.thomas.willitfit.ui.WillItFitTheme
import com.gorisse.thomas.willitfit.ui.fieldLength
import com.gorisse.thomas.willitfit.useLightStatusBarIcons
import kotlinx.coroutines.CompletableDeferred
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class SceneCoverTest {
    private val compose = createComposeRule()
    @get:Rule val rules = instrumentedTestRule(compose)

    @Test fun bootVerdictClearsInTheNeutralFrameWhenWidthIsClearedOrZeroed() {
        val result = checkCarBoot(Preset.SOFA_3.dimensions, BootPreset.PEUGEOT_3008.boot)
        val width = mutableStateOf("105")
        val rendered = mutableStateOf(false)
        var showingVerdict = false
        val reports = mutableListOf<Boolean>()
        compose.mainClock.autoAdvance = false
        compose.setContent {
            val valid = fieldLength(width.value, LengthUnit.CM, null) != null
            val listener = rememberBootFrameListener(result.forScene(valid) != null) {
                reports.add(it)
                rendered.value = it
            }
            // SceneView reads the latest callback inside the frame clock, before recomposition.
            val currentFrame = rememberUpdatedState(listener)
            LaunchedEffect(valid) {
                withFrameNanos {
                    currentFrame.value()
                    assertEquals(valid, rendered.value)
                    currentFrame.value() // A second submission must not publish twice.
                }
            }
            val visible = valid || rendered.value
            SideEffect { showingVerdict = visible }
        }
        compose.mainClock.advanceTimeByFrame()
        for (invalid in listOf("", "0")) {
            compose.runOnIdle {
                assertEquals(listOf(true), reports)
                width.value = invalid
            }
            compose.mainClock.advanceTimeByFrame()
            compose.runOnIdle { assertEquals(true, showingVerdict) }
            compose.mainClock.advanceTimeByFrame()
            compose.runOnIdle {
                assertEquals(listOf(true, false), reports)
                assertEquals(false, showingVerdict)
                reports.clear()
                width.value = "105"
            }
            compose.mainClock.advanceTimeByFrame()
            compose.mainClock.advanceTimeByFrame()
            compose.runOnIdle { assertEquals(true, showingVerdict) }
        }
    }

    @Test fun bootVerdictExpiresAfter500MsWithoutSubmissionUnlessCorrected() {
        val width = mutableStateOf("")
        val reports = mutableListOf<Boolean>()
        lateinit var frame: () -> Unit
        compose.mainClock.autoAdvance = false
        compose.setContent {
            val listener = rememberBootFrameListener(width.value == "105") { reports.add(it) }
            SideEffect { frame = listener }
        }
        // Another invalid edit must not restart the deadline.
        compose.mainClock.advanceTimeBy(240)
        compose.runOnIdle { width.value = "0" }
        compose.mainClock.advanceTimeBy(240)
        compose.runOnIdle { assertEquals(emptyList<Boolean>(), reports) }
        compose.mainClock.advanceTimeBy(48)
        compose.runOnIdle {
            assertEquals(listOf(false), reports)
            frame()
            assertEquals(listOf(false), reports)
            width.value = "105"
        }
        compose.mainClock.advanceTimeByFrame()
        compose.runOnIdle { frame(); width.value = "" }
        compose.mainClock.advanceTimeBy(240)
        compose.runOnIdle { width.value = "105" }
        compose.mainClock.advanceTimeByFrame()
        compose.runOnIdle { frame() }
        compose.mainClock.advanceTimeBy(528)
        compose.runOnIdle { assertEquals(listOf(false, true, true), reports) }
    }

    @Test fun homeTitleAndMeasurementsResizeInOneFrameWithoutASecondWindow() {
        assertEquals(false, shouldRecreateHost(ActivityInfo.CONFIG_FONT_SCALE, arCameraOpen = false))
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val scale = mutableStateOf(1.3f)
        compose.mainClock.autoAdvance = false
        compose.setContent {
            val density = Density(LocalDensity.current.density, fontScale = scale.value)
            CompositionLocalProvider(LocalDensity provides density, LocalInspectionMode provides true) {
                WillItFitTheme {
                    HomeScreen(dims = Preset.SOFA_3.dimensions, unit = LengthUnit.CM, arAvailable = false,
                        onDims = {}, onAr = {}, onDoor = {}, onSettings = {})
                }
            }
        }
        compose.mainClock.advanceTimeBy(64)
        val title = compose.onNodeWithText(context.getString(R.string.home_title))
        val fields = compose.onAllNodes(hasSetTextAction())
        val oldTitle = title.fetchSemanticsNode().size.height
        val oldWidths = fields.fetchSemanticsNodes().map { it.size.width }
        assertEquals(3, oldWidths.size)
        compose.runOnIdle { scale.value = 2f }
        compose.mainClock.advanceTimeByFrame()
        assertTrue(title.fetchSemanticsNode().size.height > oldTitle)
        val widths = fields.fetchSemanticsNodes().map { it.size.width }
        assertEquals(3, widths.size)
        // The first row goes from at least two columns to one on the CI phone.
        assertTrue(widths.first() > oldWidths.first())
        assertEquals(1, widths.distinct().size)
    }

    @Test fun sheetAndStatusIconsWaitForTheRelitFrameInBothDirections() {
        val night = mutableStateOf(true)
        var sheet = Color.Transparent
        var icons = false
        lateinit var frame: (Long) -> Unit
        var presented = CompletableDeferred(Unit)
        compose.mainClock.autoAdvance = false
        compose.setContent {
            val mode = if (night.value) Configuration.UI_MODE_NIGHT_YES else Configuration.UI_MODE_NIGHT_NO
            val config = Configuration(LocalConfiguration.current).apply { uiMode = mode }
            CompositionLocalProvider(LocalConfiguration provides config) {
                WillItFitTheme(onStageNight = { icons = useLightStatusBarIcons(mode, false, it) }) {
                    val surface = StudioTheme.colors.surface
                    SideEffect { sheet = surface }
                    SceneCover(surface, FurnitureGeometry.Model, requestRender = {}, night = night.value,
                        awaitPresentation = { presented.await() }) { callback ->
                        SideEffect { frame = callback }
                    }
                }
            }
        }
        fun checkPalette(dark: Boolean) = compose.runOnIdle {
            assertEquals(WifPalette.forTheme(dark).surface, sheet)
            assertEquals(dark, icons)
        }
        compose.runOnIdle { frame(1L) }
        compose.mainClock.advanceTimeBy(320)
        for (target in listOf(false, true)) {
            compose.runOnIdle {
                presented = CompletableDeferred()
                night.value = target
            }
            compose.mainClock.advanceTimeBy(64)
            checkPalette(!target)
            compose.runOnIdle { frame(2L) }
            compose.mainClock.advanceTimeBy(640)
            checkPalette(!target)
            compose.runOnIdle { presented.complete(Unit) }
            compose.mainClock.advanceTimeByFrame()
            checkPalette(target)
        }
    }

    @Test fun firstLoadNeverMountsAnEmptyStageOrFadesBeforeTheDriverCatchesUp() {
        val furnitureReady = mutableStateOf(false)
        val presented = CompletableDeferred<Unit>()
        var frame: ((Long) -> Unit)? = null
        compose.mainClock.autoAdvance = false
        compose.setContent {
            SceneCover(Color.White, FurnitureGeometry.Model, requestRender = {},
                readyToDraw = furnitureReady.value, awaitPresentation = { presented.await() }) { callback ->
                SideEffect { frame = callback }
            }
        }
        val progress = compose.onNode(SemanticsMatcher.keyIsDefined(SemanticsProperties.ProgressBarRangeInfo))
        compose.mainClock.advanceTimeBy(400)
        progress.assertExists()
        compose.runOnIdle {
            assertEquals(null, frame)
            furnitureReady.value = true
        }
        compose.mainClock.advanceTimeByFrame()
        compose.runOnIdle { checkNotNull(frame)(1L) }
        compose.mainClock.advanceTimeBy(400)
        progress.assertExists()
        compose.runOnIdle { presented.complete(Unit) }
        compose.mainClock.advanceTimeBy(320)
        compose.onNode(SemanticsMatcher.expectValue(SceneRevealKey, SceneReveal.ModelFrame)).assertExists()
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
