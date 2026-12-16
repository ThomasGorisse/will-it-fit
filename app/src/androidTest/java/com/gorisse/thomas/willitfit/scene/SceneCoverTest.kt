package com.gorisse.thomas.willitfit.scene

import android.content.Context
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
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.unit.Density
import androidx.test.platform.app.InstrumentationRegistry
import com.gorisse.thomas.willitfit.R
import com.gorisse.thomas.willitfit.data.Prefs
import com.gorisse.thomas.willitfit.fit.BootPreset
import com.gorisse.thomas.willitfit.fit.LengthUnit
import com.gorisse.thomas.willitfit.fit.Preset
import com.gorisse.thomas.willitfit.fit.checkCarBoot
import com.gorisse.thomas.willitfit.instrumentedTestRule
import com.gorisse.thomas.willitfit.shouldRecreateHost
import com.gorisse.thomas.willitfit.ui.DoorScreen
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

    @Test fun sheetAndStatusIconsSwitchInTheRelitFrameInBothDirections() {
        val night = mutableStateOf(false)
        var sheet = Color.Transparent
        var icons = false
        var submit = true
        val fence = CompletableDeferred<Unit>()
        compose.mainClock.autoAdvance = false
        compose.setContent {
            val target = night.value
            val mode = if (target) Configuration.UI_MODE_NIGHT_YES else Configuration.UI_MODE_NIGHT_NO
            val config = Configuration(LocalConfiguration.current).apply { uiMode = mode }
            CompositionLocalProvider(LocalConfiguration provides config) {
                WillItFitTheme(onStageNight = { icons = useLightStatusBarIcons(mode, false, it) }) {
                    val surface = StudioTheme.colors.surface
                    SideEffect { sheet = surface }
                    SceneCover(surface, FurnitureGeometry.Model, requestRender = {}, night = target,
                        awaitPresentation = { if (target) fence.await() }) { callback ->
                        val frame = rememberUpdatedState(callback)
                        LaunchedEffect(target) {
                            if (submit) withFrameNanos {
                                frame.value(it)
                                // The window request must already be sent before recomposition.
                                assertEquals(target, icons)
                            }
                        }
                    }
                }
            }
        }
        fun checkPalette(dark: Boolean) = compose.runOnIdle {
            assertEquals(WifPalette.forTheme(dark).surface, sheet)
            assertEquals(dark, icons)
        }
        compose.mainClock.advanceTimeBy(320)
        for (target in listOf(true, false)) {
            compose.runOnIdle { night.value = target }
            compose.mainClock.advanceTimeByFrame()
            checkPalette(!target)
            compose.mainClock.advanceTimeByFrame()
            checkPalette(target)
        }
        // Even a surface that never submits must not pin the palette.
        compose.runOnIdle { submit = false; night.value = true }
        compose.mainClock.advanceTimeBy(960)
        checkPalette(false)
        compose.mainClock.advanceTimeBy(96)
        checkPalette(true)
    }

    @Test fun onlyTheRequestedFurnitureFrameCanPublishTheNewSheet() {
        val first = Preset.SOFA_3.dimensions
        val second = Preset.SOFA_2.dimensions
        val requested = mutableStateOf(first)
        val mounted = mutableStateOf(first)
        var shown = first
        lateinit var frame: (Long) -> Unit
        compose.mainClock.autoAdvance = false
        compose.setContent {
            val dims = requested.value
            val pick = rememberFrameSelection(dims, dims, waitForScene = true,
                timeoutMs = MODEL_FALLBACK_MS + PRESENTATION_TIMEOUT_MS)
            SideEffect { shown = pick.shown }
            val furniture = StageFurniture(mounted.value, null)
            SceneCover(Color.White, FurnitureGeometry.Silhouette, requestRender = {},
                onSelectionFrame = furniture.selectionFrame(dims, pick.onFrame)) { callback ->
                SideEffect { frame = callback }
                LaunchedEffect(furniture) { withFrameNanos { callback(it) } }
            }
        }
        compose.mainClock.advanceTimeBy(320)
        compose.runOnIdle { requested.value = second }
        compose.mainClock.advanceTimeBy(640)
        compose.runOnIdle { frame(1L) } // The old sofa can still be animating.
        compose.mainClock.advanceTimeByFrame()
        compose.runOnIdle { assertEquals(first, shown); mounted.value = second }
        compose.mainClock.advanceTimeByFrame()
        compose.runOnIdle { assertEquals(first, shown) }
        compose.mainClock.advanceTimeByFrame()
        compose.runOnIdle { assertEquals(second, shown); requested.value = first }
        compose.mainClock.advanceTimeBy(MODEL_FALLBACK_MS + PRESENTATION_TIMEOUT_MS + 64)
        compose.runOnIdle { assertEquals(first, shown) }
    }

    @Test fun aSupersededCarFrameCannotPublishItsReferenceMeasurementsOrVerdict() {
        val dims = Preset.SOFA_3.dimensions
        val car = mutableStateOf(BootPreset.VAN_6M3)
        var shown = car.value
        var verdict = checkCarBoot(dims, shown.boot)
        var submit: (() -> Unit)? = null
        compose.mainClock.autoAdvance = false
        compose.setContent {
            val pick = rememberFrameSelection(car.value, car.value.id, true, PRESENTATION_TIMEOUT_MS)
            SideEffect {
                shown = pick.shown
                verdict = checkCarBoot(dims, pick.shown.boot)
                submit = pick.onFrame
            }
        }
        compose.runOnIdle { car.value = BootPreset.ESTATE }
        compose.mainClock.advanceTimeByFrame()
        val stale = compose.runOnIdle { checkNotNull(submit) }
        compose.runOnIdle { car.value = BootPreset.PEUGEOT_3008 }
        compose.mainClock.advanceTimeByFrame()
        compose.runOnIdle { stale() }
        compose.mainClock.advanceTimeByFrame()
        compose.runOnIdle {
            assertEquals(BootPreset.VAN_6M3, shown)
            assertEquals(checkCarBoot(dims, BootPreset.VAN_6M3.boot), verdict)
            checkNotNull(submit)()
        }
        compose.mainClock.advanceTimeByFrame()
        compose.runOnIdle {
            assertEquals(BootPreset.PEUGEOT_3008, shown)
            assertEquals(checkCarBoot(dims, BootPreset.PEUGEOT_3008.boot), verdict)
        }
    }

    @Test fun theFirstLiftSheetHasNoOutgoingBootVerdictAndViceVersa() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val file = context.getSharedPreferences("scene_cover_tabs", Context.MODE_PRIVATE)
        file.edit().clear().commit()
        val prefs = Prefs(file, file).apply {
            carBoot = true
            boot = BootPreset.PEUGEOT_3008.boot
        }
        compose.mainClock.autoAdvance = false
        compose.setContent {
            CompositionLocalProvider(LocalInspectionMode provides true) {
                WillItFitTheme {
                    DoorScreen(Preset.SOFA_3.dimensions, prefs.door, LengthUnit.CM, prefs,
                        onDoor = {}, onBack = {})
                }
            }
        }
        compose.mainClock.advanceTimeBy(320)
        val answer = compose.onNodeWithText(context.getString(R.string.boot_no))
        val liftQuestion = compose.onNodeWithText(context.getString(R.string.tape_side_door_width) + " ?")
        answer.assertExists()
        compose.onNodeWithText(context.getString(R.string.space_lift)).performSemanticsAction(SemanticsActions.OnClick)
        compose.mainClock.advanceTimeByFrame()
        answer.assertDoesNotExist()
        liftQuestion.assertExists()
        compose.mainClock.advanceTimeBy(320)
        compose.onNodeWithText(context.getString(R.string.space_boot)).performSemanticsAction(SemanticsActions.OnClick)
        compose.mainClock.advanceTimeByFrame()
        answer.assertExists()
        liftQuestion.assertDoesNotExist()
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
