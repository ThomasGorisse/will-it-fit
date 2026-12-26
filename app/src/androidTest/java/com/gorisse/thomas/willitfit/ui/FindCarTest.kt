package com.gorisse.thomas.willitfit.ui

import android.content.Context
import android.view.View
import android.view.ViewGroup
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.view.inspector.WindowInspector
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.UriHandler
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.ComposeContentTestRule
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.descendants
import androidx.test.filters.SdkSuppress
import androidx.test.platform.app.InstrumentationRegistry
import com.gorisse.thomas.willitfit.R
import com.gorisse.thomas.willitfit.data.Prefs
import com.gorisse.thomas.willitfit.fit.*
import com.gorisse.thomas.willitfit.instrumentedTestRule
import java.util.concurrent.CopyOnWriteArrayList
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

/** Observe the Android event, including when its text has no visible semantics node. */
@Suppress("DEPRECATION")
internal fun ComposeContentTestRule.assertVerdictAnnouncement(
    answer: String,
    vararg details: String,
    afterAnnouncement: () -> Unit = {},
    action: () -> Unit,
) {
    val instrumentation = InstrumentationRegistry.getInstrumentation()
    val automation = instrumentation.uiAutomation
    val packageName = instrumentation.targetContext.packageName
    val announcements = CopyOnWriteArrayList<String>()
    automation.setOnAccessibilityEventListener { event ->
        if (event.eventType == AccessibilityEvent.TYPE_ANNOUNCEMENT && event.packageName == packageName) {
            // Count every announcement from the app, so a stale verdict before the final one fails.
            announcements.add(event.text.joinToString())
        }
    }
    try {
        action()
        waitUntil("the settled verdict announcement", 30_000) {
            announcements.any { text -> answer in text && details.all { it in text } }
        }
        afterAnnouncement()
        // Let another debounce expire, then drain Android's asynchronous event delivery
        // while the listener can still catch a second verdict.
        mainClock.advanceTimeBy(600)
        waitForIdle()
        automation.waitForIdle(250, 5_000)
        instrumentation.waitForIdleSync()
        assertEquals("Verdict announcements: $announcements", 1, announcements.size)
        assertTrue("Verdict announcements: $announcements", answer in announcements.single())
    } finally {
        automation.setOnAccessibilityEventListener(null)
    }
}

/** Runs in first-launch CI without loading a 3D scene or requiring AR. */
class FindCarTest {
    private val compose = createComposeRule()
    @get:Rule val rules = instrumentedTestRule(compose)

    private val context get() = InstrumentationRegistry.getInstrumentation().targetContext

    private fun bootEditorPrefs(): Prefs {
        val file = context.getSharedPreferences("find_car_editor_test", Context.MODE_PRIVATE)
        file.edit().clear().commit()
        return Prefs(file, file).apply {
            unit = LengthUnit.CM
            selectedSpace = Space.BOOT
            chooseCar(CarCatalogue.byId(BootPreset.ESTATE.id)!!)
            lift = Lift.TYPICAL
        }
    }

    @Composable
    private fun Editor(prefs: Prefs, item: Dimensions) {
        WithoutScene { DoorScreen(item, prefs.door, prefs.unit, prefs, onDoor = {}, onBack = {}) }
    }

    // Verify delivery of the estate's initial 28 cm clearance before listening for edits.
    private fun startEstateCheck(content: @Composable () -> Unit) {
        compose.assertVerdictAnnouncement(context.getString(R.string.boot_yes), "28 cm") {
            compose.setContent(content)
        }
    }

    @Test fun onlyMeasuredSizesAreCalledTheirs() {
        val file = context.getSharedPreferences("find_car_editor_test", Context.MODE_PRIVATE)
        file.edit().clear().commit()
        val prefs = Prefs(file, file).apply { unit = LengthUnit.CM; selectedSpace = Space.BOOT }
        val launch = mutableIntStateOf(0)
        compose.setContent { key(launch.intValue) { Editor(prefs, Dimensions(40f, 40f, 40f)) } }
        val toCheck = context.getString(R.string.boot_to_check, context.getString(TapeTarget.BOOT_OPENING_WIDTH.label()))
        val theirs = compose.onNodeWithText(context.getString(R.string.boot_preset_custom))
        val saved = compose.onNodeWithTag("find_car_row_saved")
        fun openPicker() {
            compose.onNodeWithTag("find_car_entry").performScrollTo().performClick()
            compose.waitUntil("the cars", 30_000) {
                compose.onAllNodesWithTag("find_car_row_${BootPreset.ESTATE.id}").fetchSemanticsNodes().isNotEmpty()
            }
        }
        compose.onNodeWithText(toCheck, useUnmergedTree = true).assertExists()
        theirs.assertDoesNotExist()
        openPicker()
        saved.assertDoesNotExist()

        prefs.setBootField(TapeTarget.BOOT_OPENING_WIDTH, 100f)
        compose.runOnIdle { launch.intValue++ }
        theirs.assertExists()
        openPicker()
        compose.onNodeWithText("100 × — cm", substring = true, useUnmergedTree = true).assertExists()
    }

    @Test fun pickingByTouchReturnsToTheVerdictAndAnnouncesEvenAnUnchangedYes() {
        val prefs = bootEditorPrefs()
        val item = Dimensions(40f, 40f, 40f)
        lateinit var editorView: View
        startEstateCheck {
            editorView = LocalView.current
            Box(Modifier.height(390.dp)) { Editor(prefs, item) }
        }
        val yes = context.getString(R.string.boot_yes)
        // Approach the picker from below so the old answer is outside the viewport.
        compose.onNodeWithText(context.getString(R.string.boot_example)).performScrollTo()
        val picker = compose.onNodeWithText(context.getString(BootPreset.ESTATE.label()))
        picker.performScrollTo()
        compose.onNodeWithText(yes).assertIsNotDisplayed()
        val search = compose.onNode(hasSetTextAction() and hasText(context.getString(R.string.boot_catalogue_search)))
        val name = context.getString(BootPreset.CLIO.label())
        val margin = formatMargin(checkCarBoot(item, BootPreset.CLIO.boot).marginCm, prefs.unit)
        compose.assertVerdictAnnouncement(yes, name, margin) {
            // Open the picker before the edit settles. Only the chosen car may speak.
            compose.mainClock.autoAdvance = false
            bootField(TapeTarget.BOOT_OPENING_HEIGHT).performSemanticsAction(SemanticsActions.SetText) {
                it(AnnotatedString("45"))
            }
            compose.mainClock.advanceTimeBy(100)
            picker.performClick()
            compose.mainClock.advanceTimeByFrame()
            compose.waitUntil("the picker to take focus", 30_000) {
                compose.runOnUiThread { !editorView.hasWindowFocus() }
            }
            compose.mainClock.autoAdvance = true
            compose.mainClock.advanceTimeBy(600)
            search.performTextReplacement("Clio TCe")
            compose.onNodeWithTag("find_car_row_clio").performTouchInput { click(center) }
        }
        compose.onNodeWithText(yes, useUnmergedTree = true).assertIsDisplayed()
        // Check Android's tree after the announcement. A separate content description
        // is another swipe stop even if the visible text occurs only once.
        fun AccessibilityNodeInfo.verdictStops(): Int {
            if (isVisibleToUser && (text?.contains(yes) == true || contentDescription?.contains(yes) == true)) {
                return 1
            }
            return (0 until childCount).sumOf { getChild(it)?.verdictStops() ?: 0 }
        }
        val automation = InstrumentationRegistry.getInstrumentation().uiAutomation
        compose.waitUntil("one visible verdict in the accessibility tree", 30_000) {
            automation.rootInActiveWindow?.verdictStops() == 1
        }
        compose.onNodeWithText(name).performScrollTo().performClick()
        search.assertTextContains("Clio TCe")
    }

    @Test fun pickingWithTheVerdictAlreadyVisibleKeepsTheSheetInPlace() {
        val prefs = bootEditorPrefs()
        startEstateCheck { Editor(prefs, Dimensions(40f, 40f, 40f)) }
        val picker = compose.onNodeWithText(context.getString(BootPreset.ESTATE.label()))
        val sheet = picker.sheetViewport()
        fun offset() = sheet.fetchSemanticsNode().config[SemanticsProperties.VerticalScrollAxisRange].value()
        sheet.performSemanticsAction(SemanticsActions.ScrollBy) { it(0f, 48f) }
        picker.performScrollTo()
        val before = offset()
        assertTrue(before > 0f)
        val yes = context.getString(R.string.boot_yes)
        compose.onNodeWithText(yes).assertIsDisplayed()
        picker.performClick()
        compose.assertVerdictAnnouncement(yes, "28 cm") {
            compose.onNodeWithTag("find_car_row_${BootPreset.ESTATE.id}").performClick()
        }
        assertEquals(before, offset(), 1f)
    }

    @Test fun theEstateShortcutRevealsTheSettledExampleVerdictAtEitherTextSize() {
        val prefs = bootEditorPrefs()
        val item = Dimensions(40f, 40f, 40f)
        // Short viewports leave the verdict above the shortcut, at normal and at the largest text.
        val scale = mutableFloatStateOf(1f)
        val height = mutableStateOf(390.dp)
        startEstateCheck {
            DeviceConfigurationOverride(DeviceConfigurationOverride.FontScale(scale.floatValue)) {
                Box(Modifier.height(height.value)) { Editor(prefs, item) }
            }
        }
        val yes = context.getString(R.string.boot_yes)
        val name = context.getString(BootPreset.ESTATE.label())
        val shortcut = compose.onNodeWithText(context.getString(R.string.boot_example))
        // The example adds a title above the answer and a line below it once the sheet has moved.
        val title = compose.onNodeWithText(
            context.getString(R.string.result_example, context.getString(R.string.space_boot)), substring = true,
        )
        val enterYours = compose.onNodeWithText(context.getString(R.string.result_enter_yours))
        for ((fontScale, viewport) in listOf(1f to 390.dp, 2f to 560.dp)) {
            if (fontScale != 1f) {
                compose.runOnIdle {
                    scale.floatValue = fontScale
                    height.value = viewport
                }
                // Back to the measured estate, so the shortcut grows the verdict again.
                compose.onNodeWithText(name).performScrollTo().performClick()
                compose.assertVerdictAnnouncement(yes, name, "28 cm") {
                    compose.onNodeWithTag("find_car_row_${BootPreset.ESTATE.id}").performClick()
                }
                enterYours.assertDoesNotExist()
            }
            shortcut.performScrollTo()
            compose.onNodeWithText(yes).assertIsNotDisplayed()
            // One announcement, with the car the shortcut loaded.
            compose.assertVerdictAnnouncement(yes, name, "28 cm") { shortcut.performClick() }
            val sheet = enterYours.sheetViewport().getUnclippedBoundsInRoot()
            val top = title.getUnclippedBoundsInRoot().top
            val bottom = enterYours.getUnclippedBoundsInRoot().bottom
            val where = "Verdict $top..$bottom, sheet ${sheet.top}..${sheet.bottom} at ${fontScale}x"
            if (bottom - top <= sheet.bottom - sheet.top) {
                assertTrue(where, top >= sheet.top - 1.dp && bottom <= sheet.bottom + 1.dp)
            } else {
                // Taller than the sheet: it starts at the top, the rest a scroll away.
                assertEquals(where, sheet.top.value, top.value, 1f)
            }
        }
    }

    @Test fun pickingTheSameCarSpeaksOnceAndEditingANonLimitingWidthStaysSilent() {
        val prefs = bootEditorPrefs()
        startEstateCheck { Editor(prefs, Dimensions(40f, 40f, 40f)) }
        val name = context.getString(BootPreset.ESTATE.label())
        compose.onNodeWithText(name).performScrollTo().performClick()
        compose.assertVerdictAnnouncement(
            context.getString(R.string.boot_yes), name, "28 cm", heightWarning(),
            afterAnnouncement = {
                // Height still limits the upright cube. Keep listening through the edit's debounce.
                bootField(TapeTarget.BOOT_WIDTH).performSemanticsAction(SemanticsActions.SetText) {
                    it(AnnotatedString("110"))
                }
                compose.runOnIdle { assertEquals(110f, prefs.boot.widthCm) }
            },
        ) {
            compose.onNodeWithTag("find_car_row_${BootPreset.ESTATE.id}").performClick()
        }
    }

    @Test fun tightDiagonalWithSeatsDownKeepsItsWarningAcrossWindowSizes() {
        val prefs = bootEditorPrefs().apply { boot = Boot(110f, 61f, 100f, 110f, 61f, 190f) }
        val item = Dimensions(205f, 10f, 60f)
        val portrait = DpSize(390.dp, 800.dp)
        val landscape = DpSize(800.dp, 390.dp)
        val split = DpSize(350.dp, 370.dp)
        val window = mutableStateOf(portrait)
        compose.setContent {
            DeviceConfigurationOverride(DeviceConfigurationOverride.WindowSize(window.value)) {
                Editor(prefs, item)
            }
        }
        val warning = context.getString(R.string.boot_just_seats_down_diagonal) + " · 1 cm"
        for (size in listOf(portrait, landscape, split)) {
            compose.runOnIdle { window.value = size }
            compose.onNodeWithText(warning).performScrollTo().assertIsDisplayed()
        }
    }

    private fun bootField(target: TapeTarget) = compose.onNode(
        hasSetTextAction() and hasText(context.getString(target.label()), substring = true),
    )

    private fun heightWarning() = context.getString(
        R.string.boot_verify_estimate, context.getString(R.string.tape_side_boot_height),
    )

    @Test fun mergedBootHeightExposesTheQualifiedLabelAndEditableNumber() {
        val prefs = bootEditorPrefs()
        compose.setContent { Editor(prefs, Dimensions(40f, 40f, 40f)) }
        val height = bootField(TapeTarget.BOOT_HEIGHT)
        val label = context.getString(R.string.tape_side_boot_height)
        height.assertTextContains("$label · ${context.getString(R.string.boot_estimated)}")
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.EditableText, AnnotatedString("68")))
            .assert(SemanticsMatcher.keyNotDefined(SemanticsProperties.ContentDescription))
        height.performSemanticsAction(SemanticsActions.SetText) { it(AnnotatedString("72")) }
        height.assertTextContains("$label · ${context.getString(R.string.boot_yours)}")
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.EditableText, AnnotatedString("72")))
    }

    @Test fun verdictNamesTheEstimatedHeightUntilThatMeasurementIsConfirmed() {
        val prefs = bootEditorPrefs()
        compose.setContent { Editor(prefs, Dimensions(67f, 67f, 67f)) }
        val warning = heightWarning()
        compose.onNodeWithText(context.getString(R.string.boot_just) + " · 1 cm").assertIsDisplayed()
        compose.onNodeWithText(warning, substring = true).assertIsDisplayed()
        // Confirming even the original value removes its estimate status.
        bootField(TapeTarget.BOOT_HEIGHT).performSemanticsAction(SemanticsActions.SetText) {
            it(AnnotatedString("68.0"))
        }
        compose.onNodeWithText(warning, substring = true).assertDoesNotExist()
        compose.onNodeWithText(context.getString(R.string.boot_just) + " · 1 cm").assertExists()
    }

    @Test fun talkBackDistinguishesTheFieldsAndAnnouncesOnlyTheSettledMarginAndReserve() {
        val prefs = bootEditorPrefs()
        val yes = context.getString(R.string.boot_yes)
        startEstateCheck { Editor(prefs, Dimensions(40f, 40f, 40f)) }
        val heading = SemanticsMatcher.keyIsDefined(SemanticsProperties.Heading)
        for (section in listOf(R.string.boot_opening, R.string.boot_inside)) {
            compose.onNode(heading and hasText(context.getString(section))).assertExists()
        }
        for (field in TapeTarget.BOOT + TapeTarget.BOOT_SEATS_DOWN_LENGTH) bootField(field).assertExists()

        compose.mainClock.autoAdvance = false
        fun editOpeningHeight() {
            for (height in listOf("42", "45")) {
                bootField(TapeTarget.BOOT_OPENING_HEIGHT).performSemanticsAction(SemanticsActions.SetText) {
                    it(AnnotatedString(height))
                }
                compose.mainClock.advanceTimeBy(250)
            }
        }
        compose.assertVerdictAnnouncement(yes, "5 cm", heightWarning()) {
            editOpeningHeight()
            compose.mainClock.advanceTimeBy(350)
            // A second burst returns to the spoken 5 cm before 2 cm can settle.
            editOpeningHeight()
        }
    }

    @Test fun restoringTheSameHeightAnnouncesAgainOnlyAfterTheEmptyFieldSettles() {
        // Confirm the height up front so restoring it cannot change the estimate warning.
        val prefs = bootEditorPrefs().apply { setBootField(TapeTarget.BOOT_HEIGHT, 68f) }
        startEstateCheck { Editor(prefs, Dimensions(40f, 40f, 40f)) }
        val yes = context.getString(R.string.boot_yes)
        val height = bootField(TapeTarget.BOOT_HEIGHT)
        fun clearAndRestore(gapMs: Long) {
            height.performSemanticsAction(SemanticsActions.SetText) { it(AnnotatedString("")) }
            compose.mainClock.advanceTimeBy(gapMs)
            compose.onNodeWithText(context.getString(R.string.boot_enter)).assertExists()
            height.performSemanticsAction(SemanticsActions.SetText) { it(AnnotatedString("68")) }
            compose.mainClock.advanceTimeBy(600)
            compose.onNodeWithText(yes, useUnmergedTree = true).assertExists()
        }

        compose.mainClock.autoAdvance = false
        compose.assertVerdictAnnouncement(
            yes, "28 cm",
            afterAnnouncement = { clearAndRestore(gapMs = 200) },
        ) {
            clearAndRestore(gapMs = 600)
        }
    }

    @Test fun editingBootHeightAnnouncesOnceWhileTheVerdictIsScrolledOut() {
        val prefs = bootEditorPrefs()
        startEstateCheck {
            DeviceConfigurationOverride(DeviceConfigurationOverride.FontScale(2f)) {
                Box(Modifier.height(560.dp)) { Editor(prefs, Dimensions(40f, 40f, 40f)) }
            }
        }
        val yes = context.getString(R.string.boot_yes)
        val verdict = compose.onNodeWithText(yes, useUnmergedTree = true)
        val swipeStops = hasText(yes) or hasContentDescription(yes, substring = true)
        compose.onAllNodes(swipeStops).assertCountEquals(1)

        val height = bootField(TapeTarget.BOOT_HEIGHT)
        height.performScrollTo().assertIsDisplayed()
        assertTrue("Verdict still in view before editing", verdict.fetchSemanticsNode().boundsInRoot.isEmpty)
        compose.assertVerdictAnnouncement(yes, "5 cm") {
            height.performClick().performTextReplacement("45")
            compose.mainClock.advanceTimeBy(600)
        }
        assertTrue("Editing scrolled back to the verdict", verdict.fetchSemanticsNode().boundsInRoot.isEmpty)
        compose.onAllNodes(swipeStops).assertCountEquals(1)
    }

    @Test fun firstLiftFrameHasAlreadyDroppedTheBootVerdict() {
        val prefs = bootEditorPrefs()
        compose.setContent { Editor(prefs, Dimensions(70f, 70f, 70f)) }
        val boot = compose.onNodeWithText(context.getString(R.string.boot_no), useUnmergedTree = true)
        boot.assertIsDisplayed()
        // Pausing before the tab click catches even one frame of the outgoing fade.
        compose.mainClock.autoAdvance = false
        compose.onNodeWithText(context.getString(R.string.space_lift)).performSemanticsAction(SemanticsActions.OnClick)
        compose.mainClock.advanceTimeByFrame()
        compose.onNodeWithText(context.getString(R.string.space_lift)).assertIsSelected()
        boot.assertDoesNotExist()
        compose.onNodeWithText(context.getString(R.string.lift_yes)).assertIsDisplayed()
    }

    @SdkSuppress(minSdkVersion = 29)
    @Test fun pickingAPeugeotRemovesTheResultsWindowWithoutAnExitFade() {
        var picked: BootCar? = null
        compose.setContent {
            WillItFitTheme {
                BootPresetPicker(BootPreset.CLIO.boot, onEnterMeasurements = {}, onPick = { picked = it })
            }
        }
        compose.onNodeWithText(context.getString(BootPreset.CLIO.label())).performClick()
        compose.onNode(hasSetTextAction()).performTextReplacement("Peugeot 3008 2025")
        val row = compose.onNodeWithTag("find_car_row_peugeot-3008-2024")
        row.assertExists()
        // The semantics disappear at dismissal even when WindowManager still draws
        // the outgoing rows. Inspect the actual dialog window before choosing.
        compose.runOnIdle {
            val dialog = WindowInspector.getGlobalWindowViews().asSequence()
                .filterIsInstance<ViewGroup>().flatMap { it.descendants }
                .filterIsInstance<DialogWindowProvider>().single()
            assertEquals(0, dialog.window.attributes.windowAnimations)
        }
        row.performClick()
        compose.onNode(isDialog()).assertDoesNotExist()
        compose.runOnIdle { assertEquals("peugeot-3008-2024", picked?.id) }
    }

    @Test fun searchPickSaveAndOpenSource() {
        val store = context.getSharedPreferences("find_car_test", Context.MODE_PRIVATE)
        store.edit().clear().commit()
        val prefs = Prefs(context).openWorkingCopy(store,
            SharedCheck(Dimensions(40f, 40f, 40f), Space.BOOT, boot = BootPreset.CLIO.boot))
        val chosen = mutableStateOf(CarCatalogue.matching(prefs.boot))
        var picked: BootCar? = null
        val opened = mutableListOf<String>()
        compose.setContent {
            WillItFitTheme {
                CompositionLocalProvider(LocalUriHandler provides object : UriHandler {
                    override fun openUri(uri: String) { opened += uri }
                }) {
                    BootPresetPicker(
                        chosen.value?.boot ?: prefs.boot, selected = chosen.value,
                        onEnterMeasurements = { fail("Unexpected manual entry") },
                    ) {
                        prefs.chooseCar(it)
                        picked = it
                        chosen.value = it
                    }
                }
            }
        }
        compose.onNodeWithText(context.getString(BootPreset.CLIO.label())).performClick()
        compose.onNode(hasSetTextAction()).performTextInput("golf 2015")
        val car = CarCatalogue.byId("volkswagen-golf-2012")!!
        val locale = context.resources.configuration.locales[0]
        val expectedOpening = context.getString(
            R.string.home_my_boot_sizes,
            car.openingPreviewDimensions(LengthUnit.CM, locale)!!,
        )
        val expectedBadge = context.getString(
            R.string.boot_coverage_missing,
            car.coverage.published,
            car.coverage.total,
            car.coverage.missing,
        )
        compose.onNodeWithText(car.name).assertIsDisplayed()
        val rowTag = "find_car_row_${car.id}"
        compose.onNodeWithTag(rowTag)
            .assertIsDisplayed()
            .assertHeightIsAtLeast(64.dp)
            .assertTextContains(car.years, substring = true)
            .assertTextContains(expectedOpening, substring = true)
            .assertTextContains(expectedBadge, substring = true)
        compose.onNodeWithTag("find_car_row_volkswagen-golf-2019").assertDoesNotExist()
        // No external links inside the search results: the whole row picks the car.
        val source = car.sources.first()
        val sourceTag = "car_source:${car.id}:${source.url}"
        compose.onNodeWithTag(sourceTag).assertDoesNotExist()
        compose.onNodeWithTag(rowTag).assertHasClickAction().assertIsEnabled()
            .performScrollTo().performTouchInput { click(center) }
        compose.onNode(hasSetTextAction()).assertDoesNotExist()
        compose.onNodeWithTag(rowTag).assertDoesNotExist()
        compose.onNodeWithText(car.title).assertIsDisplayed().assertHasClickAction()
        compose.onNodeWithText(context.getString(R.string.boot_car_change))
            .assertIsDisplayed().assertHasClickAction()
            .assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp)
        compose.runOnIdle {
            assertEquals(emptyList<String>(), opened)
            assertEquals(car, picked)
            assertEquals(car.boot, prefs.boot)
            assertEquals(car.id, prefs.bootCarId)
            val reopened = Prefs(store, context.getSharedPreferences("find_car_moving_test", Context.MODE_PRIVATE))
            assertEquals(car.boot, reopened.boot)
            assertEquals(car.id, reopened.bootCarId)
            // Reopen the actual disk store, as an activity/process recreation does.
            assertEquals(car.id, store.getString("boot_car_id", null))
            assertEquals(car.boot.openingWidthCm, store.getFloat("boot_ow", 0f))
            assertEquals(car.boot.heightCm, store.getFloat("boot_h", 0f))
        }
        // Sources stay reachable in the boot sheet after selection.
        compose.onNodeWithTag(sourceTag).assertHasClickAction().performClick()
        compose.runOnIdle { assertEquals(listOf(source.url), opened) }

        // Tapping the opening preview or reliability badge on a row selects the car (never opens a URL).
        compose.onNodeWithText(car.title).performClick()
        compose.onNode(hasSetTextAction()).assertTextContains("golf 2015").performTextReplacement("Peugeot 3008 2025")
        val peugeot = CarCatalogue.byId("peugeot-3008-2024")!!
        val peugeotOpening = context.getString(
            R.string.home_my_boot_sizes,
            peugeot.openingPreviewDimensions(LengthUnit.CM, locale)!!,
        )
        compose.onNode(hasText(peugeotOpening) and hasAnyAncestor(hasTestTag("find_car_row_${peugeot.id}")),
            useUnmergedTree = true).performTouchInput { click() }
        compose.runOnIdle {
            assertEquals(peugeot, picked)
            assertEquals(listOf(source.url), opened)
        }
    }

    @Test fun noResultsKeepTheQueryAndOfferRetryClearAndManualEntry() {
        var manual = false
        compose.setContent {
            WillItFitTheme {
                BootPresetPicker(BootPreset.CLIO.boot, onEnterMeasurements = { manual = true },
                    onPick = { fail("Unexpected selection") })
            }
        }
        val picker = compose.onNodeWithText(context.getString(BootPreset.CLIO.label()))
        val search = compose.onNode(hasSetTextAction())
        val retry = compose.onNodeWithText(context.getString(R.string.boot_catalogue_without_year))
        picker.performClick()
        search.performTextReplacement("Golf 1901")
        compose.onNodeWithText(context.getString(R.string.boot_catalogue_empty)).assertIsDisplayed()
        // Back closes the full-screen search without picking anything and preserves the query.
        compose.onNodeWithContentDescription(context.getString(R.string.action_back))
            .assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp).performClick()
        search.assertDoesNotExist()
        picker.performClick()
        search.assertTextContains("Golf 1901")
        retry.performScrollTo().performClick()
        search.assertTextContains("Golf")
        compose.onNodeWithTag("find_car_row_${CarCatalogue.search("Golf").first().id}").assertIsDisplayed()
        search.performTextReplacement("no such car")
        retry.assertDoesNotExist()
        compose.onNodeWithText(context.getString(R.string.boot_catalogue_clear)).performScrollTo().performClick()
        search.assertTextContains("")
        compose.onNodeWithTag("find_car_row_${BootPreset.CLIO.id}").assertExists()
        search.performTextReplacement("no such car")
        compose.onNodeWithText(context.getString(R.string.boot_catalogue_manual)).performScrollTo().performClick()
        search.assertDoesNotExist()
        compose.runOnIdle { assertTrue(manual) }
        picker.performClick()
        search.assertTextContains("no such car")
    }

    @Test fun emptyEntryCardShowsFindYourCarAndTransitionsToActiveCardWithChangeAction() {
        val chosen = mutableStateOf<BootCar?>(null)
        val customBoot = Boot(95f, 70f, 90f, 100f, 72f)
        compose.setContent {
            WillItFitTheme {
                BootPresetPicker(
                    boot = chosen.value?.boot ?: customBoot,
                    selected = chosen.value,
                    onEnterMeasurements = {},
                    onPick = { chosen.value = it },
                )
            }
        }
        val subtitle = context.getString(R.string.boot_find_car_subtitle)
        val change = context.getString(R.string.boot_car_change)
        val isButton = SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button)
        val entry = compose.onNodeWithTag("find_car_entry")
        entry.assertIsDisplayed().assertHasClickAction().assert(isButton).assertHeightIsAtLeast(48.dp)
        compose.onNodeWithText(context.getString(R.string.boot_catalogue_search)).assertIsDisplayed()
        compose.onNodeWithText(subtitle).assertIsDisplayed()
        compose.onNodeWithText(change).assertDoesNotExist()

        entry.performClick()
        compose.onNode(hasSetTextAction()).performTextReplacement("golf 2015")
        val car = CarCatalogue.byId("volkswagen-golf-2012")!!
        compose.onNodeWithTag("find_car_row_${car.id}").performClick()

        compose.onNodeWithText(subtitle).assertDoesNotExist()
        entry.assertIsDisplayed().assertHasClickAction().assert(isButton).assertHeightIsAtLeast(48.dp)
        compose.onNodeWithText(car.title).assertIsDisplayed().assertHasClickAction()
        compose.onNodeWithText(change).assertIsDisplayed().assertHasClickAction()
            .assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp)
            .performClick()
        compose.onNode(hasSetTextAction()).assertIsDisplayed()
    }

    @Test fun groupedResultsShowBodyStylesUnitsPublishedBadgeAndGenericSectionAtBottom() {
        val locale = context.resources.configuration.locales[0]
        compose.setContent {
            WillItFitTheme {
                BootPresetPicker(
                    boot = BootPreset.CLIO.boot,
                    unit = LengthUnit.INCH,
                    onEnterMeasurements = {},
                    onPick = {},
                )
            }
        }
        compose.onNodeWithTag("find_car_entry").performClick()
        val search = compose.onNode(hasSetTextAction())
        search.performTextReplacement("golf 2015")
        val golf7 = CarCatalogue.byId("volkswagen-golf-2012")!!
        val golfEstate = CarCatalogue.byId("volkswagen-golf-estate-2013")!!
        val inchOpening = context.getString(
            R.string.home_my_boot_sizes,
            golf7.openingPreviewDimensions(LengthUnit.INCH, locale)!!,
        )
        val publishedBadge = context.getString(R.string.boot_coverage_published, 6, 6)
        compose.onNode(
            hasText(golf7.name) and hasText(context.getString(CarBody.HATCHBACK.label())),
        ).assertIsDisplayed()
        compose.onNodeWithTag("find_car_row_${golf7.id}").assertTextContains(inchOpening, substring = true)
        compose.onNodeWithTag("find_car_list").performScrollToNode(hasTestTag("find_car_row_${golfEstate.id}"))
        compose.onNodeWithTag("find_car_row_${golfEstate.id}").assertTextContains(publishedBadge, substring = true)

        // Searching a generic template term isolates generic templates in their own card at the bottom.
        search.performTextReplacement(context.getString(BootPreset.COMPACT.label()))
        compose.onNodeWithTag("find_car_generic_group").assertIsDisplayed()
        compose.onNodeWithTag("find_car_row_${BootPreset.COMPACT.id}")
            .assertIsDisplayed()
            .assertTextContains(context.getString(R.string.boot_catalogue_to_confirm), substring = true)
    }

    @Test fun fullScreenSearchRemainsUsableAtDoubleTextSize() {
        var picked: BootCar? = null
        compose.setContent {
            DeviceConfigurationOverride(DeviceConfigurationOverride.FontScale(2f)) {
                WillItFitTheme {
                    BootPresetPicker(
                        boot = BootPreset.CLIO.boot,
                        onEnterMeasurements = {},
                        onPick = { picked = it },
                    )
                }
            }
        }
        compose.onNodeWithTag("find_car_entry").performClick()
        val search = compose.onNode(hasSetTextAction())
        search.performTextReplacement("Golf 1901")
        compose.onNodeWithText(context.getString(R.string.boot_catalogue_empty)).assertIsDisplayed()
        compose.onNodeWithText(context.getString(R.string.boot_catalogue_without_year)).performScrollTo().assertIsDisplayed()
        compose.onNodeWithText(context.getString(R.string.boot_catalogue_clear)).performScrollTo().assertIsDisplayed()
        compose.onNodeWithText(context.getString(R.string.boot_catalogue_manual)).performScrollTo().assertIsDisplayed()
        compose.onNodeWithContentDescription(context.getString(R.string.action_back)).performClick()
        compose.runOnIdle { assertNull(picked) }
    }

    @Test fun coldStartResolvesSavedCatalogueCarEvenWhenPreloadFinishesBeforeEffect() {
        val golf = CarCatalogue.byId("volkswagen-golf-2012")!!
        val file = context.getSharedPreferences("find_car_cold_start_test", Context.MODE_PRIVATE)
        file.edit().clear().commit()
        val prefs = Prefs(file, file).apply {
            unit = LengthUnit.CM
            selectedSpace = Space.BOOT
            chooseCar(golf)
        }
        try {
            // Simulate preload completing after DoorScreen's remember sees !isLoaded, before LaunchedEffect runs.
            CarCatalogue.resetForTest()
            assertFalse(CarCatalogue.isLoaded)
            compose.setContent {
                Editor(prefs, Dimensions(40f, 40f, 40f))
                remember {
                    assertFalse("DoorScreen must not load the catalogue synchronously during composition", CarCatalogue.isLoaded)
                    CarCatalogue.ensureLoaded()
                }
            }
            compose.waitUntil("saved catalogue car resolved after preload race", 30_000) {
                compose.onAllNodesWithText(golf.title).fetchSemanticsNodes().isNotEmpty()
            }
            compose.onNodeWithText(golf.title).performScrollTo().assertIsDisplayed()
            val sourceTag = "car_source:${golf.id}:${golf.sources.first().url}"
            compose.onNodeWithTag(sourceTag).assertExists()
        } finally {
            CarCatalogue.ensureLoaded()
        }
    }

    @Test fun coverageBadgesDistinguishMissingFromEstimatedAndCombinedDimensions() {
        compose.setContent {
            WillItFitTheme {
                BootPresetPicker(
                    boot = BootPreset.ESTATE.boot,
                    onEnterMeasurements = {},
                    onPick = {},
                )
            }
        }
        compose.onNodeWithTag("find_car_entry").performClick()

        // Preset with 5 published + 1 estimated (0 missing) shows the estimated badge.
        val estateEstimatedBadge = "~ " + context.getString(R.string.boot_coverage_estimated, 5, 6, 1)
        compose.onNodeWithTag("find_car_row_${BootPreset.ESTATE.id}")
            .assertIsDisplayed()
            .assertTextContains(estateEstimatedBadge, substring = true)

        val search = compose.onNode(hasSetTextAction())

        // 2012 Golf has 5 published, 0 estimated, 1 missing: must label missing, never "1 est.".
        search.performTextReplacement("golf 2015")
        val golfMissingBadge = context.getString(R.string.boot_coverage_missing, 5, 6, 1)
        val bogusGolfEstimatedBadge = context.getString(R.string.boot_coverage_estimated, 5, 6, 1)
        val golfRow = compose.onNodeWithTag("find_car_row_volkswagen-golf-2012")
        golfRow.assertIsDisplayed().assertTextContains(golfMissingBadge, substring = true)
        val golfTexts = golfRow.fetchSemanticsNode().config[SemanticsProperties.Text].map { it.text }
        assertTrue(
            "2012 Golf must not show an estimate badge for a missing dimension: $golfTexts",
            golfTexts.none { it.contains(bogusGolfEstimatedBadge) || it.contains("~ ") },
        )

        // Car with both estimated and missing dimensions reports each count separately.
        search.performTextReplacement("bmw 2 series coupe 2021")
        val combinedBadge = "~ " + context.getString(R.string.boot_coverage_estimated_missing, 4, 6, 1, 1)
        compose.onNodeWithTag("find_car_row_bmw-2-series-coupe-2021")
            .assertIsDisplayed()
            .assertTextContains(combinedBadge, substring = true)
    }

    @Test fun editedCarMarksSavedCopyAsCurrentInsteadOfFactoryPreset() {
        val golf = CarCatalogue.byId("volkswagen-golf-2012")!!
        val file = context.getSharedPreferences("find_car_edited_saved_test", Context.MODE_PRIVATE)
        file.edit().clear().commit()
        val prefs = Prefs(file, file).apply {
            unit = LengthUnit.CM
            selectedSpace = Space.BOOT
            chooseCar(golf)
            setBootField(TapeTarget.BOOT_WIDTH, 90f)
        }
        compose.setContent { Editor(prefs, Dimensions(40f, 40f, 40f)) }
        compose.onNodeWithTag("find_car_entry").performScrollTo().performClick()

        val savedRow = compose.onNodeWithTag("find_car_row_saved")
        val factoryRow = compose.onNodeWithTag("find_car_row_${golf.id}")
        val selectedInList = isSelected() and hasAnyAncestor(hasTestTag("find_car_list"))
        savedRow.assertIsDisplayed().assertIsSelected()
            .assertTextContains(context.getString(R.string.boot_yours), substring = true)
        factoryRow.assertExists().assertIsNotSelected()
        compose.onAllNodes(selectedInList).assertCountEquals(1)

        // Tapping the current (selected) row keeps the user's edited measurement.
        compose.onNode(selectedInList).performClick()
        compose.runOnIdle {
            assertEquals(90f, prefs.boot.widthCm)
            assertTrue(BootMeasure.WIDTH in prefs.selectedCar!!.yours)
        }

        // Filtering to the factory car must not mark the unedited original as current either.
        compose.onNodeWithTag("find_car_entry").performScrollTo().performClick()
        compose.onNode(hasSetTextAction() and hasText(context.getString(R.string.boot_catalogue_search)))
            .performTextReplacement("golf 2015")
        factoryRow.assertIsDisplayed().assertIsNotSelected()
    }

    @Test fun searchSheetAppliesHorizontalSafeDrawingInsetsWhileKeepingBackdropFullBleed() {
        val golf = CarCatalogue.byId("volkswagen-golf-2012")!!
        val leftInset = 48.dp
        val rightInset = 64.dp
        compose.setContent {
            WillItFitTheme {
                FullScreenCarSearchSheet(
                    query = "golf 2015",
                    onQueryChange = {},
                    labels = emptyMap(),
                    saved = golf,
                    unit = LengthUnit.CM,
                    onDismiss = {},
                    onEnterMeasurements = {},
                    onPick = {},
                    safeDrawingInsets = WindowInsets(left = leftInset, right = rightInset),
                )
            }
        }
        val backdrop = compose.onNodeWithTag("find_car_backdrop").getUnclippedBoundsInRoot()
        val back = compose.onNodeWithContentDescription(context.getString(R.string.action_back))
            .getUnclippedBoundsInRoot()
        val clear = compose.onNodeWithContentDescription(context.getString(R.string.boot_catalogue_clear))
            .getUnclippedBoundsInRoot()
        val row = compose.onNodeWithTag("find_car_row_${golf.id}").getUnclippedBoundsInRoot()

        assertEquals(0f, backdrop.left.value, 0.5f)
        assertTrue("Back button (${back.left}) must clear left inset ($leftInset)", back.left >= backdrop.left + leftInset - 0.5.dp)
        assertTrue("Clear button (${clear.right}) must clear right inset ($rightInset) inside ${backdrop.right}", clear.right <= backdrop.right - rightInset + 0.5.dp)
        assertTrue("Result row (${row.left}) must clear left inset ($leftInset)", row.left >= backdrop.left + leftInset - 0.5.dp)
        assertTrue("Result row (${row.right}) must clear right inset ($rightInset) inside ${backdrop.right}", row.right <= backdrop.right - rightInset + 0.5.dp)
    }

    @Test fun pickingFactoryRowOfEditedCarOffersUndoThatRestoresPersonalCopyAndProvenance() {
        val golf = CarCatalogue.byId("volkswagen-golf-2019")!!
        assertEquals(103.5f, golf.boot.openingWidthCm, 0f)
        val file = context.getSharedPreferences("find_car_factory_undo_test", Context.MODE_PRIVATE)
        file.edit().clear().commit()
        val prefs = Prefs(file, file).apply {
            unit = LengthUnit.CM
            selectedSpace = Space.BOOT
            chooseCar(golf)
            setBootField(TapeTarget.BOOT_OPENING_WIDTH, 111f)
            setBootField(TapeTarget.BOOT_WIDTH, 102.5f, measuredByAr = true)
        }
        val editedCar = prefs.selectedCar!!
        val editedProvenance = prefs.bootProvenance
        val item = Dimensions(40f, 40f, 40f)
        val missing = checkCarBoot(item, golf.boot).missing!!
        val headline = context.getString(R.string.boot_to_check, context.getString(missing.label()))

        compose.assertVerdictAnnouncement(headline) {
            compose.setContent { Box(Modifier.height(390.dp)) { Editor(prefs, item) } }
        }
        // Scroll below the verdict to also verify return-to-verdict (#230) on factory pick.
        compose.onNodeWithText(context.getString(R.string.boot_example)).performScrollTo()
        val entry = compose.onNodeWithTag("find_car_entry")
        entry.performScrollTo()
        compose.onNodeWithText(headline).assertIsNotDisplayed()
        entry.performClick()

        val savedRow = compose.onNodeWithTag("find_car_row_saved")
        val factoryRow = compose.onNodeWithTag("find_car_row_${golf.id}")
        savedRow.assertIsDisplayed().assertIsSelected()
        compose.onNodeWithTag("find_car_list").performScrollToNode(hasTestTag("find_car_row_${golf.id}"))
        factoryRow.assertIsDisplayed().assertIsNotSelected()

        // Picking the factory row still returns to the verdict (#230) and speaks once (#229).
        compose.assertVerdictAnnouncement(headline, golf.title) {
            factoryRow.performClick()
        }
        compose.onNodeWithText(headline, useUnmergedTree = true).assertIsDisplayed()
        compose.runOnIdle {
            assertEquals(103.5f, prefs.boot.openingWidthCm, 0f)
            assertTrue(prefs.selectedCar!!.yours.isEmpty())
        }

        val restoredMessage = compose.onNodeWithText(context.getString(R.string.boot_factory_restored))
        val undoButton = compose.onNodeWithText(context.getString(R.string.action_undo))
        restoredMessage.assertIsDisplayed()
        undoButton.assertIsDisplayed().performClick()

        restoredMessage.assertDoesNotExist()
        compose.runOnIdle {
            assertEquals(111f, prefs.boot.openingWidthCm, 0f)
            assertEquals(editedCar, prefs.selectedCar)
            assertEquals(editedProvenance, prefs.bootProvenance)
            assertEquals(BootOrigin.TYPED, prefs.bootProvenance.getValue(BootMeasure.OPENING_WIDTH).origin)
            assertEquals(BootOrigin.MEASURED_AR, prefs.bootProvenance.getValue(BootMeasure.WIDTH).origin)
            assertEquals(BootOrigin.CATALOGUE, prefs.bootProvenance.getValue(BootMeasure.OPENING_HEIGHT).origin)
        }
        bootField(TapeTarget.BOOT_OPENING_WIDTH)
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.EditableText, AnnotatedString("111")))
            .assertTextContains(context.getString(R.string.boot_yours), substring = true)

        // Personal copy is back in the list and marked current.
        entry.performScrollTo().performClick()
        savedRow.assertIsDisplayed().assertIsSelected()
            .assertTextContains(context.getString(R.string.boot_yours), substring = true)
        factoryRow.assertExists().assertIsNotSelected()

        // Picking a different car does not show the factory-restore snackbar.
        compose.onNode(hasSetTextAction() and hasText(context.getString(R.string.boot_catalogue_search)))
            .performTextReplacement("Clio TCe")
        compose.onNodeWithTag("find_car_row_${BootPreset.CLIO.id}").performClick()
        restoredMessage.assertDoesNotExist()
        compose.runOnIdle { assertEquals(BootPreset.CLIO.id, prefs.bootCarId) }
    }
}
