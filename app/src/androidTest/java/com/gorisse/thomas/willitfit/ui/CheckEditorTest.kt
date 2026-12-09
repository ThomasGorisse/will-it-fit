package com.gorisse.thomas.willitfit.ui

import android.content.Context
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.test.platform.app.InstrumentationRegistry
import com.gorisse.thomas.willitfit.R
import com.gorisse.thomas.willitfit.data.Prefs
import com.gorisse.thomas.willitfit.data.PremiumState
import com.gorisse.thomas.willitfit.fit.*
import com.gorisse.thomas.willitfit.data.takeTape
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class CheckEditorTest {
    @get:Rule val compose = createComposeRule()
    private val context get() = InstrumentationRegistry.getInstrumentation().targetContext

    @Test fun keyboardCorrectionFeedsTheNextTapeApplicationOnTheSharedHall() {
        val link = SharedCheck(Dimensions(60f, 65f, 185f), Space.HALL, hall = Hall(90f, 90f, 240f))
        val draft = Prefs(context).openWorkingCopy(context.getSharedPreferences("editor_test", Context.MODE_PRIVATE), link)
        var shown = link
        compose.setContent {
            WillItFitTheme {
                DoorScreen(link.dims, draft.door, LengthUnit.CM, draft, onDoor = {}, onBack = {},
                    premiumState = PremiumState.PURCHASED, shared = link, onSharedEdit = { shown = it })
            }
        }
        compose.onNode(hasSetTextAction() and hasText(context.getString(R.string.hall_width)))
            .performScrollTo().performTextReplacement("85")
        compose.runOnIdle {
            val result = draft.takeTape(shown, TapeSet.HALL, TapeTarget.HALL_CEILING, 251.3f)
            assertEquals(Hall(85f, 90f, 251.3f), result?.hall)
        }
    }

    @Test fun clioKeepsInvalidLengthAndWithholdsVerdictAfterRecreation() {
        val link = SharedCheck(Dimensions(40f, 40f, 40f), Space.BOOT, boot = BootPreset.ESTATE.boot)
        val prefs = Prefs(context).openWorkingCopy(context.getSharedPreferences("editor_test", Context.MODE_PRIVATE), link)
        val restoration = StateRestorationTester(compose)
        restoration.setContent {
            WillItFitTheme {
                DoorScreen(link.dims, prefs.door, LengthUnit.CM, prefs, onDoor = {}, onBack = {},
                    premiumState = PremiumState.PURCHASED)
            }
        }
        compose.onNodeWithText(context.getString(BootPreset.ESTATE.label())).performScrollTo().performClick()
        compose.onNode(hasSetTextAction() and hasText(context.getString(R.string.boot_catalogue_search)))
            .performTextReplacement("Clio")
        compose.onNodeWithText(context.getString(BootPreset.CLIO.label())).performClick()
        val field = compose.onNode(hasSetTextAction() and hasText(context.getString(R.string.boot_length)))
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
