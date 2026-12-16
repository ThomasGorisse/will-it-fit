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
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.text.AnnotatedString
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
import com.gorisse.thomas.willitfit.ui.label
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
        var requests = 0
        var presented = CompletableDeferred(Unit)
        compose.mainClock.autoAdvance = false
        compose.setContent {
            val mode = if (night.value) Configuration.UI_MODE_NIGHT_YES else Configuration.UI_MODE_NIGHT_NO
            val config = Configuration(LocalConfiguration.current).apply { uiMode = mode }
            CompositionLocalProvider(LocalConfiguration provides config) {
                WillItFitTheme(onStageNight = { icons = useLightStatusBarIcons(mode, false, it) }) {
                    val surface = StudioTheme.colors.surface
                    SideEffect { sheet = surface }
                    SceneCover(surface, FurnitureGeometry.Model, requestRender = { requests++ }, night = night.value,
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
                requests = 0
                presented = CompletableDeferred()
                night.value = target
            }
            // A slow submission must not consume the fence budget or release the sheet.
            compose.mainClock.advanceTimeBy(PRESENTATION_TIMEOUT_MS + 64)
            checkPalette(!target)
            compose.runOnIdle { frame(2L) }
            compose.mainClock.advanceTimeBy(640)
            checkPalette(!target)
            compose.runOnIdle {
                assertEquals(1, requests)
                presented.complete(Unit)
            }
            compose.mainClock.advanceTimeByFrame()
            checkPalette(target)
        }
        // A driver that never signals must not pin the palette after submission.
        compose.runOnIdle {
            presented = CompletableDeferred()
            night.value = false
        }
        compose.mainClock.advanceTimeByFrame()
        compose.runOnIdle { frame(3L) }
        compose.mainClock.advanceTimeBy(PRESENTATION_TIMEOUT_MS - 64)
        checkPalette(true)
        compose.mainClock.advanceTimeBy(128)
        checkPalette(false)
    }

    @Test fun typingBeforeThePickedSofaRendersEditsThatSofa() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val dims = mutableStateOf(Preset.SOFA_3.dimensions)
        compose.mainClock.autoAdvance = false
        compose.setContent {
            WillItFitTheme {
                HomeScreen(dims = dims.value, unit = LengthUnit.CM, arAvailable = false,
                    onDims = { dims.value = it }, onAr = {}, onDoor = {}, onSettings = {})
            }
        }
        compose.mainClock.advanceTimeBy(64)
        val sofa = compose.onNodeWithText(context.getString(Preset.SOFA_2.label()))
        val fields = compose.onAllNodes(hasSetTextAction())
        sofa.performSemanticsAction(SemanticsActions.OnClick)
        // Compose has the request, but the stage cannot submit it until the next tick.
        compose.mainClock.advanceTimeByFrame()
        compose.runOnIdle { assertEquals(Preset.SOFA_2.dimensions, dims.value) }
        sofa.assertIsNotSelected()
        fields[0].assertTextContains("220")
            .performSemanticsAction(SemanticsActions.SetText) { it(AnnotatedString("181")) }
        compose.mainClock.advanceTimeByFrame()
        sofa.assertIsSelected()
        fields[0].assertTextContains("181")
        fields[1].assertTextContains("90")
        compose.runOnIdle { assertEquals(Preset.SOFA_2.dimensions.withWidth(181f), dims.value) }

        // Even earlier, the pick and edit can reach the same composition.
        compose.onNodeWithText(context.getString(Preset.SOFA_3.label()))
            .performSemanticsAction(SemanticsActions.OnClick)
        fields[2].performSemanticsAction(SemanticsActions.SetText) { it(AnnotatedString("88")) }
        compose.mainClock.advanceTimeByFrame()
        fields[0].assertTextContains("220")
        fields[2].assertTextContains("88")
        compose.runOnIdle { assertEquals(Preset.SOFA_3.dimensions.withHeight(88f), dims.value) }
    }

    @Test fun homeActionsPublishThePickedObjectWithoutWaitingForTheStage() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val dims = mutableStateOf(Preset.SOFA_3.dimensions)
        val actions = mutableListOf<String>()
        compose.mainClock.autoAdvance = false
        compose.setContent {
            WillItFitTheme {
                HomeScreen(dims = dims.value, unit = LengthUnit.CM, arAvailable = true,
                    onDims = { dims.value = it }, onSettings = {},
                    onAr = { actions.add("AR ${dims.value.presetId}") },
                    onDoor = { actions.add("Door ${dims.value.presetId}") })
            }
        }
        compose.mainClock.advanceTimeBy(64)
        val door = context.getString(R.string.action_door,
            context.getString(R.string.space_door), context.getString(R.string.space_hall),
            context.getString(R.string.space_stairs), context.getString(R.string.space_lift),
            context.getString(R.string.space_boot))
        fun pickAndAct(preset: Preset, action: String) {
            val card = compose.onNodeWithText(context.getString(preset.label()))
            card.performSemanticsAction(SemanticsActions.OnClick)
            compose.mainClock.advanceTimeByFrame()
            card.assertIsNotSelected()
            val before = compose.runOnIdle { actions.size }
            compose.onNodeWithText(action).performSemanticsAction(SemanticsActions.OnClick)
            compose.runOnIdle { assertEquals(before, actions.size) }
            compose.mainClock.advanceTimeByFrame()
            card.assertIsSelected()
            compose.runOnIdle { assertEquals(before + 1, actions.size) }
        }
        pickAndAct(Preset.SOFA_2, context.getString(R.string.action_ar))
        pickAndAct(Preset.SOFA_3, door)
        compose.runOnIdle { assertEquals(listOf("AR sofa2", "Door sofa3"), actions) }
    }

    @Test fun typingBeforeThePickedCarRendersKeepsTheDraftAndUsesItsFoldedRange() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val file = context.getSharedPreferences("scene_cover_car_edit", Context.MODE_PRIVATE)
        file.edit().clear().commit()
        val prefs = Prefs(file, file).apply { carBoot = true; useExampleBoot() }
        compose.mainClock.autoAdvance = false
        compose.setContent {
            WillItFitTheme {
                DoorScreen(Preset.SOFA_3.dimensions, prefs.door, LengthUnit.CM, prefs,
                    onDoor = {}, onBack = {})
            }
        }
        compose.mainClock.advanceTimeBy(64)
        val estate = compose.onNodeWithText(context.getString(BootPreset.ESTATE.label()))
        estate.performSemanticsAction(SemanticsActions.OnClick)
        compose.mainClock.advanceTimeBy(64)
        compose.onNode(hasSetTextAction() and hasText(context.getString(R.string.boot_catalogue_search)))
            .performSemanticsAction(SemanticsActions.SetText) { it(AnnotatedString("Clio TCe")) }
        compose.mainClock.advanceTimeBy(64)
        compose.onNodeWithTag("find_car_row_${BootPreset.CLIO.id}").performSemanticsAction(SemanticsActions.OnClick)
        compose.mainClock.advanceTimeByFrame()
        compose.runOnIdle { assertEquals(BootPreset.CLIO.id, prefs.bootCarId) }
        estate.assertExists()
        val fields = compose.onAllNodes(hasSetTextAction())
        // Deliver all three edits to the outgoing fields before allowing another frame.
        fields[0].performSemanticsAction(SemanticsActions.SetText) { it(AnnotatedString("0112")) }
        fields[1].performSemanticsAction(SemanticsActions.SetText) { it(AnnotatedString("0")) }
        // Long enough for the Clio, too short for the estate.
        fields[5].performSemanticsAction(SemanticsActions.SetText) { it(AnnotatedString("90")) }
        compose.mainClock.advanceTimeByFrame()
        compose.onNodeWithText(context.getString(BootPreset.CLIO.label())).assertExists()
        fields[0].assertTextContains("0112")
        fields[1].assertTextContains("0")
        fields[5].assertTextContains("90")
        compose.onNode(hasContentDescription(context.getString(R.string.door_share)) and isEnabled())
            .assertDoesNotExist()
        compose.runOnIdle {
            assertEquals(BootPreset.CLIO.id, prefs.bootCarId)
            assertEquals(112f, prefs.boot.openingWidthCm)
            assertEquals(BootPreset.CLIO.boot.openingHeightCm, prefs.boot.openingHeightCm)
            assertEquals(90f, prefs.boot.seatsDownLengthCm)
        }
    }

    @Test fun onlyThePresentedFurnitureFrameCanPublishTheNewSheet() {
        val first = Preset.SOFA_3.dimensions
        val second = Preset.SOFA_2.dimensions
        val requested = mutableStateOf(first)
        val mounted = mutableStateOf(first)
        var shown = first
        var requests = 0
        var fences = 0
        val presented = CompletableDeferred<Unit>()
        lateinit var frame: (Long) -> Unit
        compose.mainClock.autoAdvance = false
        compose.setContent {
            val dims = requested.value
            val pick = rememberFrameSelection(dims, dims, waitForScene = true,
                timeoutMs = MODEL_FALLBACK_MS + PRESENTATION_TIMEOUT_MS)
            SideEffect { shown = pick.shown }
            val furniture = StageFurniture(mounted.value, null)
            SceneCover(Color.White, FurnitureGeometry.Silhouette, requestRender = { requests++ },
                awaitPresentation = {
                    if (furniture.dims == second) {
                        fences++
                        presented.await()
                    }
                },
                onSelectionFrame = furniture.selectionFrame(dims, pick.onFrame)) { callback ->
                SideEffect { frame = callback }
            }
        }
        compose.runOnIdle { frame(0L) }
        compose.mainClock.advanceTimeBy(320)
        compose.runOnIdle { requested.value = second }
        compose.mainClock.advanceTimeBy(640)
        compose.runOnIdle { frame(1L) } // The old sofa can still be animating.
        compose.mainClock.advanceTimeByFrame()
        compose.runOnIdle {
            assertEquals(first, shown)
            assertEquals(0, fences)
            requests = 0
            mounted.value = second
        }
        compose.mainClock.advanceTimeByFrame()
        compose.runOnIdle { frame(2L); frame(3L) }
        compose.mainClock.advanceTimeBy(640)
        compose.runOnIdle {
            assertEquals(first, shown)
            assertEquals(1, requests)
            assertEquals(1, fences)
            presented.complete(Unit)
        }
        compose.mainClock.advanceTimeByFrame()
        compose.runOnIdle { assertEquals(second, shown); requests = 0 }
        compose.mainClock.advanceTimeBy(64)
        compose.runOnIdle { assertEquals(0, requests); requested.value = first }
        compose.mainClock.advanceTimeBy(MODEL_FALLBACK_MS + PRESENTATION_TIMEOUT_MS + 64)
        compose.runOnIdle { assertEquals(first, shown) }
    }

    @Test fun aSupersededCarFenceCannotPublishItsReferenceMeasurementsOrVerdict() {
        val dims = Preset.SOFA_3.dimensions
        val car = mutableStateOf(BootPreset.VAN_6M3)
        var shown = car.value
        var verdict = checkCarBoot(dims, shown.boot)
        lateinit var frame: (Long) -> Unit
        val stale = CompletableDeferred<Unit>()
        val current = CompletableDeferred<Unit>()
        compose.mainClock.autoAdvance = false
        compose.setContent {
            val target = car.value
            val pick = rememberFrameSelection(target, target.id, true, PRESENTATION_TIMEOUT_MS)
            SideEffect {
                shown = pick.shown
                verdict = checkCarBoot(dims, pick.shown.boot)
            }
            SceneCover(Color.White, FurnitureGeometry.Model, requestRender = {},
                onSelectionFrame = pick.onFrame, awaitPresentation = {
                    if (target == BootPreset.ESTATE) stale.await()
                    if (target == BootPreset.PEUGEOT_3008) current.await()
                }) { callback ->
                SideEffect { frame = callback }
            }
        }
        compose.runOnIdle { frame(0L) }
        compose.mainClock.advanceTimeBy(320)
        compose.runOnIdle { car.value = BootPreset.ESTATE }
        compose.mainClock.advanceTimeByFrame()
        compose.runOnIdle { frame(1L) }
        compose.mainClock.advanceTimeByFrame()
        compose.runOnIdle { car.value = BootPreset.PEUGEOT_3008 }
        compose.mainClock.advanceTimeByFrame()
        compose.runOnIdle { frame(2L); stale.complete(Unit) }
        compose.mainClock.advanceTimeBy(320)
        compose.runOnIdle {
            assertEquals(BootPreset.VAN_6M3, shown)
            assertEquals(checkCarBoot(dims, BootPreset.VAN_6M3.boot), verdict)
            current.complete(Unit)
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
