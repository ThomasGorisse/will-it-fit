package com.gorisse.thomas.willitfit.ui

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import android.content.Context
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.ComposeContentTestRule
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.text.AnnotatedString
import androidx.test.platform.app.InstrumentationRegistry
import com.gorisse.thomas.willitfit.R
import com.gorisse.thomas.willitfit.data.Prefs
import com.gorisse.thomas.willitfit.fit.*
import com.gorisse.thomas.willitfit.data.takeTape
import com.gorisse.thomas.willitfit.instrumentedTestRule
import com.gorisse.thomas.willitfit.scene.setSceneContentAndAwaitModel
import org.junit.Assert.assertEquals
import org.junit.Ignore
import org.junit.Rule
import org.junit.Test

class CheckEditorTest {
    private val compose = createAndroidComposeRule<ComponentActivity>()
    @get:Rule val rules = instrumentedTestRule(compose)
    private val context get() = InstrumentationRegistry.getInstrumentation().targetContext

    @Test fun anOfferOutsideTheViewportCanStillBeShownOnTheNextVisit() {
        var offered = false
        val visit = mutableIntStateOf(1)
        compose.setContent {
            key(visit.intValue) {
                Column(Modifier.height(160.dp).verticalScroll(rememberScrollState())) {
                    Spacer(Modifier.height(300.dp))
                    if (!offered) NewsOfferCard(onShown = { offered = true }, onYes = {}, onNo = {})
                }
            }
        }
        compose.runOnIdle {
            org.junit.Assert.assertFalse(offered)
            visit.intValue++
        }
        val offer = compose.onNodeWithText(context.getString(R.string.news_offer))
        offer.performScrollTo().assertIsDisplayed()
        compose.runOnIdle { org.junit.Assert.assertTrue(offered) }
    }

    @Test fun firstDoorIsAnExampleUntilEditedAndStaysPersonalAcrossRecreation() {
        val file = context.getSharedPreferences("first_door_test", Context.MODE_PRIVATE)
        file.edit().clear().commit()
        compose.mainClock.autoAdvance = false
        // The real surface can keep requesting frames. Give the restoration tester a frame
        // between saving, removing the children, and emitting the restored children.
        val restoration = StateRestorationTester(object : ComposeContentTestRule by compose {
            override fun <T> runOnIdle(action: () -> T): T {
                compose.mainClock.advanceTimeByFrame()
                return compose.runOnIdle(action)
            }
        })
        var editorEntries = 0
        restoration.setContent {
            DisposableEffect(Unit) {
                editorEntries++
                onDispose {}
            }
            val prefs = remember { Prefs(file, file).apply { unit = LengthUnit.INCH } }
            var door by remember { mutableStateOf(prefs.door) }
            WillItFitTheme {
                DoorScreen(prefs.dimensions, door, prefs.unit, prefs,
                    onDoor = { prefs.door = it; door = it }, onBack = {})
            }
        }
        compose.mainClock.advanceTimeByFrame()
        val example = compose.onNodeWithText(context.getString(R.string.result_enter_yours))
        example.assertExists()
        restoration.emulateSavedInstanceStateRestore()
        assertEquals(2, editorEntries)
        example.assertExists()
        val width = compose.onNode(hasSetTextAction() and hasText(context.getString(R.string.door_width)))
        compose.scrollSheetTo(width, "the restored door width").performTextReplacement("36")
        compose.mainClock.advanceTimeByFrame()
        example.assertDoesNotExist()
        val yes = compose.onNodeWithText(context.getString(R.string.door_yes))
        yes.assertExists()
        restoration.emulateSavedInstanceStateRestore()
        assertEquals(3, editorEntries)
        example.assertDoesNotExist()
        yes.assertExists()
    }

    @Test fun keyboardCorrectionFeedsTheNextTapeApplicationOnTheSharedHall() {
        val link = SharedCheck(Dimensions(60f, 65f, 185f), Space.HALL, hall = Hall(90f, 90f, 240f))
        val draft = Prefs(context).openWorkingCopy(context.getSharedPreferences("editor_test", Context.MODE_PRIVATE), link)
        var shown = link
        compose.setContent {
            WithoutScene {
                DoorScreen(link.dims, draft.door, LengthUnit.CM, draft, onDoor = {}, onBack = {},
                    shared = link, onSharedEdit = { shown = it })
            }
        }
        compose.onNode(hasSetTextAction() and hasText(context.getString(R.string.hall_width)))
            .performScrollTo().performTextReplacement("85")
        compose.runOnIdle {
            val result = draft.takeTape(shown, TapeSet.HALL, TapeTarget.HALL_CEILING, 251.3f)
            assertEquals(Hall(85f, 90f, 251.3f), result?.hall)
        }
    }

    @Test fun legsStillComeOffALinkedSofaOnceTheLanguageChangesItsUnit() {
        val link = SharedCheck(Preset.SOFA_3.dimensions, Space.DOOR, door = Door(78f, 204f))
        val draft = Prefs(context).openWorkingCopy(context.getSharedPreferences("editor_test", Context.MODE_PRIVATE), link)
        val unit = mutableStateOf(LengthUnit.CM)
        compose.setContent {
            WithoutScene {
                // A preset is resized to the unit: the same screen now checks another object.
                DoorScreen(Preset.SOFA_3.dimensionsIn(unit.value), link.door!!, unit.value, draft, onDoor = {}, onBack = {},
                    shared = link)
            }
        }
        compose.runOnIdle { unit.value = LengthUnit.INCH }
        compose.onNodeWithTag("legs_off").performScrollTo().performClick()
        compose.onNodeWithText(context.getString(R.string.legs_put_back)).assertExists()
    }

    @Test fun aHallwayNamesTheSideNobodyGaveUntilItIsTyped() {
        val file = context.getSharedPreferences("hall_sides_test", Context.MODE_PRIVATE)
        file.edit().clear().commit()
        val prefs = Prefs(file, file).apply { unit = LengthUnit.CM; selectedSpace = Space.HALL }
        compose.setContent {
            WithoutScene {
                DoorScreen(Preset.SOFA_3.dimensions, prefs.door, LengthUnit.CM, prefs, onDoor = {}, onBack = {})
            }
        }
        fun type(label: Int, text: String) = compose.onNode(hasSetTextAction() and hasText(context.getString(label)))
            .performScrollTo().performTextReplacement(text)
        fun example(side: Int) = compose.onNodeWithText(context.getString(R.string.result_example, context.getString(side)))
        type(R.string.hall_width, "100")
        example(R.string.tape_side_hall_turn_width).assertExists()
        // Typed over the 90 shown, as a keyboard does it: one figure, then the other.
        type(R.string.hall_turn, "9")
        type(R.string.hall_turn, "90")
        example(R.string.tape_side_hall_ceiling).assertExists()
        type(R.string.hall_turn, "83")
        compose.onNodeWithText(context.getString(R.string.result_enter_yours)).assertDoesNotExist()
    }

    @Test fun foldedLengthKeepsItsDraftUntilItReachesTheNormalLength() {
        val link = SharedCheck(Dimensions(135f, 35f, 40f), Space.BOOT, boot = BootPreset.CLIO.boot)
        val prefs = Prefs(context).openWorkingCopy(context.getSharedPreferences("editor_test", Context.MODE_PRIVATE), link)
        compose.setContent {
            WithoutScene {
                DoorScreen(link.dims, prefs.door, LengthUnit.CM, prefs, onDoor = {}, onBack = {})
            }
        }
        val field = compose.onNode(hasSetTextAction() and hasText(context.getString(R.string.boot_length_seats_down)))
        for (text in listOf("1", "14")) {
            field.performScrollTo().performTextReplacement(text)
            field.assertTextContains(text).assert(SemanticsMatcher.keyIsDefined(SemanticsProperties.Error))
            compose.onNodeWithText(context.getString(R.string.boot_enter)).assertExists()
            compose.runOnIdle { assertEquals(BootPreset.CLIO.boot, prefs.boot) }
        }
        field.performTextReplacement("140")
        compose.onNodeWithText(context.getString(R.string.boot_yes_seats_down)).assertExists()
        compose.runOnIdle { assertEquals(140f, prefs.boot.seatsDownLengthCm) }
    }

    private fun showPersonalBoot(seatsDownLengthCm: Float? = null): Prefs {
        val link = SharedCheck(Dimensions(160f, 40f, 50f), Space.BOOT,
            boot = Boot(108f, 80f, 150f, 100f, 68f, seatsDownLengthCm))
        val prefs = Prefs(context).openWorkingCopy(context.getSharedPreferences("editor_test", Context.MODE_PRIVATE), link)
        compose.mainClock.autoAdvance = false
        compose.setContent {
            WillItFitTheme {
                DoorScreen(link.dims, prefs.door, LengthUnit.CM, prefs, onDoor = {}, onBack = {})
            }
        }
        compose.mainClock.advanceTimeByFrame()
        return prefs
    }

    @Test fun aPersonalBootWithoutAFoldedMeasurementCanAddOne() {
        val prefs = showPersonalBoot()
        val folded = compose.onNode(hasSetTextAction() and hasText(context.getString(R.string.boot_length_seats_down)))
        compose.scrollSheetTo(folded, "the folded boot length").performTextReplacement("175")
        compose.mainClock.advanceTimeByFrame()
        compose.onNodeWithText(context.getString(R.string.boot_yes_seats_down)).assertExists()
        compose.runOnIdle { assertEquals(175f, prefs.boot.seatsDownLengthCm) }
    }

    @Test fun clearingInteriorBootWidthImmediatelyDisablesSharing() {
        showPersonalBoot(seatsDownLengthCm = 175f)
        val share = hasContentDescription(context.getString(R.string.door_share))
        compose.onNode(share).assertIsEnabled()
        val width = hasSetTextAction() and hasText(context.getString(R.string.tape_side_boot_width))
        // Clear the interior value without moving focus or waiting for the keyboard and sheet.
        compose.onNode(width)
            .performSemanticsAction(SemanticsActions.SetText) { it(AnnotatedString("")) }
        compose.mainClock.advanceTimeByFrame()
        compose.onNode(width and SemanticsMatcher.keyIsDefined(SemanticsProperties.Error)).assertExists()
        // Share may already be gone if no verdict frame reached the surface.
        compose.onNode(share and isEnabled()).assertDoesNotExist()
    }

    @Ignore("Software-GPU CI emulator never finishes loading the model; passes on a Pixel 4a. See will-it-fit#150")
    @Test fun aLinkedAndAPickedCarArePersonalWhileTheExampleIsLabelled() {
        val link = SharedCheck(Dimensions(40f, 40f, 40f), Space.BOOT, boot = BootPreset.CLIO.boot)
        val prefs = Prefs(context).openWorkingCopy(context.getSharedPreferences("editor_test", Context.MODE_PRIVATE), link)
        compose.setSceneContentAndAwaitModel {
            WillItFitTheme {
                DoorScreen(link.dims, prefs.door, LengthUnit.CM, prefs, onDoor = {}, onBack = {})
            }
        }
        val example = compose.onNodeWithText(context.getString(R.string.result_enter_yours))
        example.assertDoesNotExist()
        compose.onNodeWithText(context.getString(R.string.boot_example)).performScrollTo().performClick()
        example.assertExists()
        compose.onNodeWithText(context.getString(BootPreset.ESTATE.label())).assertExists()
        compose.onNodeWithText(context.getString(R.string.boot_source_ridc)).assertExists()
        compose.onNode(hasSetTextAction() and hasText(context.getString(R.string.tape_side_boot_length)))
            .assertTextContains(formatFieldNumber(BootPreset.ESTATE.boot.lengthCm, LengthUnit.CM))
        compose.onNodeWithText(context.getString(R.string.boot_yes)).assertExists()
        compose.onNodeWithContentDescription(context.getString(R.string.door_share)).assertIsEnabled()
        compose.onNodeWithText(context.getString(BootPreset.ESTATE.label())).performScrollTo().performClick()
        compose.onNode(hasSetTextAction() and hasText(context.getString(R.string.boot_catalogue_search)))
            .performTextReplacement("Clio")
        compose.onNodeWithText(context.getString(BootPreset.CLIO.label())).performClick()
        example.assertDoesNotExist()
        compose.onNodeWithText(context.getString(R.string.boot_yes)).assertExists()
        compose.runOnIdle {
            org.junit.Assert.assertTrue(prefs.hasBootMeasurements)
            assertEquals(BootPreset.CLIO.boot, prefs.savedHome().boot)
        }
    }

    @Test fun clioKeepsInvalidLengthAndWithholdsVerdictAfterRecreation() {
        val link = SharedCheck(Dimensions(40f, 40f, 40f), Space.BOOT, boot = BootPreset.ESTATE.boot)
        val prefs = Prefs(context).openWorkingCopy(context.getSharedPreferences("editor_test", Context.MODE_PRIVATE), link)
        val restoration = StateRestorationTester(compose)
        restoration.setContent {
            WithoutScene {
                DoorScreen(link.dims, prefs.door, LengthUnit.CM, prefs, onDoor = {}, onBack = {})
            }
        }
        compose.onNodeWithText(context.getString(R.string.boot_example)).performScrollTo()
        compose.onNodeWithText(context.getString(BootPreset.ESTATE.label())).performScrollTo().performClick()
        compose.onNode(hasSetTextAction() and hasText(context.getString(R.string.boot_catalogue_search)))
            .performTextReplacement("Clio TCe")
        val name = context.getString(BootPreset.CLIO.label())
        val margin = formatMargin(checkCarBoot(link.dims, BootPreset.CLIO.boot).marginCm, LengthUnit.CM)
        compose.assertVerdictAnnouncement(context.getString(R.string.boot_yes), name, margin) {
            compose.onNodeWithText(name).performClick()
        }
        val field = compose.onNode(hasSetTextAction() and hasText(context.getString(R.string.tape_side_boot_length)))
        field.performScrollTo().performTextReplacement("0")
        fun assertInvalid() {
            field.assertTextContains("0").assert(SemanticsMatcher.keyIsDefined(SemanticsProperties.Error))
            compose.onNodeWithText(context.getString(R.string.boot_enter)).assertExists()
            compose.onNodeWithContentDescription(context.getString(R.string.door_share)).assertDoesNotExist()
        }
        assertInvalid()
        restoration.emulateSavedInstanceStateRestore()
        assertInvalid()
    }
}
