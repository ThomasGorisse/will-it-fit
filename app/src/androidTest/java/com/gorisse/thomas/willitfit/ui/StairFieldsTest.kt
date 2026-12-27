package com.gorisse.thomas.willitfit.ui

import android.content.Context
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.text.AnnotatedString
import androidx.test.platform.app.InstrumentationRegistry
import com.gorisse.thomas.willitfit.R
import com.gorisse.thomas.willitfit.data.Prefs
import com.gorisse.thomas.willitfit.fit.*
import com.gorisse.thomas.willitfit.instrumentedTestRule
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class StairFieldsTest {
    private val compose = createComposeRule()
    @get:Rule val rules = instrumentedTestRule(compose)

    @Test fun changingUnitAndRecreatingTheStairScreenKeepsBothLimitsValid() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val stairs = Stairs.TYPICAL.copy(riseCm = 10f, goingCm = 15f)
        val link = SharedCheck(Dimensions(40f, 40f, 40f), Space.STAIRS, stairs = stairs)
        val draft = Prefs(context).openWorkingCopy(context.getSharedPreferences("step_test", Context.MODE_PRIVATE), link)
        val unit = mutableStateOf(LengthUnit.CM)
        val restoration = StateRestorationTester(compose)
        restoration.setContent {
            WithoutScene {
                DoorScreen(link.dims, draft.door, unit.value, draft, onDoor = {}, onBack = {},
                    shared = link)
            }
        }
        compose.runOnIdle { unit.value = LengthUnit.INCH }
        fun assertValidSteps() {
            for ((label, value) in listOf(R.string.stairs_rise to "3.9", R.string.stairs_going to "5.9")) {
                compose.onNode(hasSetTextAction() and hasText(context.getString(label))).assertTextContains(value)
                    .assert(SemanticsMatcher.keyNotDefined(SemanticsProperties.Error))
            }
            compose.onNodeWithText(context.getString(R.string.stairs_yes)).assertExists()
        }
        assertValidSteps()
        restoration.emulateSavedInstanceStateRestore()
        assertValidSteps()
    }

    @Test fun twoEditsBeforeTheNextFrameBothCount() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val stairs = Stairs.TYPICAL
        val link = SharedCheck(Dimensions(40f, 40f, 40f), Space.STAIRS, stairs = stairs)
        val draft = Prefs(context).openWorkingCopy(context.getSharedPreferences("step_test", Context.MODE_PRIVATE), link)
        compose.setContent {
            WithoutScene {
                DoorScreen(link.dims, draft.door, LengthUnit.CM, draft, onDoor = {}, onBack = {}, shared = link)
            }
        }
        val width = compose.onNode(hasSetTextAction() and hasText(context.getString(R.string.stairs_width))).fetchSemanticsNode()
        val turn = compose.onNode(isToggleable()).fetchSemanticsNode()
        compose.runOnUiThread {
            width.config[SemanticsActions.SetText].action!!(AnnotatedString("60"))
            turn.config[SemanticsActions.OnClick].action!!()
        }
        compose.runOnIdle { assertEquals(stairs.copy(widthCm = 60f, turn = !stairs.turn), draft.stairs) }
    }
}
