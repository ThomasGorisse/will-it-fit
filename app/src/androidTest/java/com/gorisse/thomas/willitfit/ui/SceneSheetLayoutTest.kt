package com.gorisse.thomas.willitfit.ui

import android.content.Context
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.WindowInfo
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.test.platform.app.InstrumentationRegistry
import com.gorisse.thomas.willitfit.R
import com.gorisse.thomas.willitfit.data.Prefs
import com.gorisse.thomas.willitfit.fit.BootPreset
import com.gorisse.thomas.willitfit.fit.LengthUnit
import com.gorisse.thomas.willitfit.fit.Lift
import com.gorisse.thomas.willitfit.fit.Preset
import com.gorisse.thomas.willitfit.fit.Space
import com.gorisse.thomas.willitfit.instrumentedTestRule
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class SceneSheetLayoutTest {
    private val compose = createComposeRule()
    @get:Rule val rules = instrumentedTestRule(compose)

    @Test fun everyPassageReservesTheSceneAndScrollsToTheLastActionAtLargeType() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val file = context.getSharedPreferences("scene_sheet_test", Context.MODE_PRIVATE)
        file.edit().clear().commit()
        val prefs = Prefs(file, file).apply {
            unit = LengthUnit.CM
            lift = Lift(120f, 225f, 160f, 250f, 250f)
            selectedSpace = Space.LIFT
            boot = BootPreset.PEUGEOT_3008.boot
        }
        val scale = mutableFloatStateOf(1.3f)
        var windowHeight = 0
        // Both overrides end with this composition. No system font change or activity recreation.
        compose.setContent {
            windowHeight = LocalWindowInfo.current.containerSize.height
            val density = Density(LocalDensity.current.density, fontScale = scale.floatValue)
            CompositionLocalProvider(LocalDensity provides density, LocalInspectionMode provides true) {
                WillItFitTheme {
                    DoorScreen(Preset.SOFA_3.dimensions, prefs.door, prefs.unit, prefs,
                        onDoor = {}, onBack = {}, arAvailable = true)
                }
            }
        }
        for ((tab, action) in listOf(
            R.string.space_lift to R.string.lift_measure,
            R.string.space_door to R.string.door_measure,
            R.string.space_hall to R.string.hall_measure,
            R.string.space_stairs to R.string.stairs_measure,
            R.string.space_boot to R.string.boot_measure,
        )) {
            val passage = context.getString(tab)
            compose.onNodeWithText(passage).performSemanticsAction(SemanticsActions.OnClick)
            val last = compose.onNodeWithText(context.getString(action))
            for (fontScale in listOf(1.3f, 2f)) {
                compose.runOnIdle { scale.floatValue = fontScale }
                val case = "$passage at font scale $fontScale"
                val height = last.sheetViewport().fetchSemanticsNode("Missing sheet for $case").size.height
                assertTrue("$case covers $height of $windowHeight",
                    height > 0 && height <= windowHeight * SCENE_SHEET_MAX_FRACTION + 1)
                compose.scrollSheetTo(last, "the last action for $case")
            }
        }
    }

    @Test fun foldedWindowPlacesAnswerAndPassagesAroundTheStage() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val file = context.getSharedPreferences("adaptive_answer_test", Context.MODE_PRIVATE)
        file.edit().clear().commit()
        val prefs = Prefs(file, file).apply { unit = LengthUnit.CM }
        val width = mutableIntStateOf(750)
        val height = mutableIntStateOf(830)
        compose.setContent {
            val actual = LocalWindowInfo.current
            // Scale the test window into the device's available pixels, keeping its dp geometry.
            val scale = minOf(actual.containerSize.width / width.intValue.toFloat(),
                actual.containerSize.height / height.intValue.toFloat()) * 0.8f
            val density = Density(scale, fontScale = 1f)
            val window = object : WindowInfo by actual {
                override val containerSize = IntSize(
                    with(density) { width.intValue.dp.roundToPx() },
                    with(density) { height.intValue.dp.roundToPx() },
                )
            }
            CompositionLocalProvider(LocalDensity provides density, LocalWindowInfo provides window,
                LocalInspectionMode provides true) {
                WillItFitTheme {
                    Box(Modifier.requiredSize(width.intValue.dp, height.intValue.dp)) {
                        DoorScreen(Preset.SOFA_3.dimensions, prefs.door, prefs.unit, prefs,
                            onDoor = {}, onBack = {})
                    }
                }
            }
        }
        for ((w, h) in listOf(750 to 830, 1280 to 800, 412 to 915)) {
            compose.runOnIdle { width.intValue = w; height.intValue = h }
            val scene = compose.onNodeWithTag("answer_scene").getUnclippedBoundsInRoot()
            val sheet = compose.onNodeWithTag("answer_sheet").getUnclippedBoundsInRoot()
            val tabs = compose.onNodeWithTag("answer_tabs").getUnclippedBoundsInRoot()
            val verdict = compose.onNodeWithTag("answer_verdict").assertIsDisplayed().getUnclippedBoundsInRoot()
            assertTrue(verdict.top >= sheet.top && verdict.bottom <= sheet.bottom)
            if (w >= 600) {
                assertTrue(tabs.right <= sheet.left)
                assertTrue(tabs.bottom <= scene.bottom)
                assertTrue(sheet.left > scene.left && sheet.right < scene.right)
            } else {
                assertTrue(sheet.top > scene.top)
                assertTrue(tabs.top >= sheet.top && tabs.bottom <= verdict.top)
            }
        }
    }

    @Test fun wrappedFloorLabelClearsThePreviousOutlineAtDoubleFontScale() {
        val floor = "Longueur au sol · sièges arrière rabattus"
        compose.setContent {
            val density = Density(LocalDensity.current.density, fontScale = 2f)
            CompositionLocalProvider(LocalDensity provides density) {
                WillItFitTheme {
                    Column(Modifier.width(361.dp)) {
                        LengthFields(listOf("Hauteur · estimé"), listOf(70f), LengthUnit.CM,
                            onChange = { _, _ -> }, modifier = Modifier.testTag("height"))
                        LengthFields(listOf(floor), listOf(168f), LengthUnit.CM,
                            onChange = { _, _ -> }, modifier = Modifier.padding(vertical = 8.dp))
                    }
                }
            }
        }
        val height = compose.onNodeWithTag("height").getUnclippedBoundsInRoot()
        val label = compose.onNodeWithText(floor, useUnmergedTree = true).getUnclippedBoundsInRoot()
        assertTrue("Label at $label overlaps field at $height", label.top > height.bottom)
    }

    @Test fun stageKeepsItsSizeAndTheLastRowClearsTheLargerInset() {
        val sheet = SceneSheet()
        val keyboard = mutableIntStateOf(0)
        val nav = with(compose.density) { 24.dp.roundToPx() }
        val cap = with(compose.density) { 240.dp.roundToPx() }
        var stageHeight = 0
        var stageTop = 0f
        var sheetBottom = 0f
        var lastBottom = 0f
        compose.setContent {
            Box(Modifier.height(400.dp).fillMaxWidth().onGloballyPositioned {
                sheetBottom = it.positionInRoot().y + it.size.height
            }) {
                Spacer(sheet.sceneModifier.fillMaxSize().onGloballyPositioned {
                    stageHeight = it.size.height
                    stageTop = it.positionInRoot().y
                })
                val form = sheet.formModifier(
                    maxHeight = 240.dp,
                    navigation = WindowInsets(bottom = nav),
                    ime = WindowInsets(bottom = keyboard.intValue),
                )
                Column(Modifier.align(Alignment.BottomCenter).then(form)) {
                    Spacer(Modifier.height(400.dp))
                    Spacer(Modifier.fillMaxWidth().height(40.dp).testTag("last").onGloballyPositioned {
                        lastBottom = it.positionInRoot().y + it.size.height
                    })
                }
            }
        }
        compose.waitUntil("the stage and sheet to be measured", 5_000) {
            compose.runOnUiThread { stageHeight > 0 && sheet.restingHeight > 0 }
        }
        val initialHeight = stageHeight
        val initialTop = stageTop
        for (height in listOf(0, 40, 120, 40, 0)) {
            val inset = with(compose.density) { height.dp.roundToPx() }
            compose.runOnIdle { keyboard.intValue = inset }
            compose.scrollSheetTo(compose.onNodeWithTag("last"), "the last row with a $height dp IME")
            compose.runOnIdle {
                assertEquals(cap, sheet.restingHeight)
                assertEquals(initialHeight, stageHeight)
                assertEquals(maxOf(nav, inset).toFloat(), sheetBottom - lastBottom, 1f)
                // At 120 dp the sheet rises by 64 dp, so the stage moves up by half.
                val shift = if (height == 120) with(compose.density) { 32.dp.toPx() } else 0f
                assertEquals(initialTop - shift, stageTop, 1f)
            }
        }
    }
}
