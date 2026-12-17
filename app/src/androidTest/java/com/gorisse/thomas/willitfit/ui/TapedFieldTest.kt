package com.gorisse.thomas.willitfit.ui

import android.content.res.Configuration
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.text.AnnotatedString
import com.gorisse.thomas.willitfit.fit.*
import com.gorisse.thomas.willitfit.instrumentedTestRule
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class TapedFieldTest {
    private val compose = createComposeRule()
    @get:Rule val rules = instrumentedTestRule(compose)

    @Test fun returningFromTheTapeUpdatesOnlyTheTargetedDoorField() {
        val door = mutableStateOf(Door(80f, 200f))
        val tapeOpen = mutableStateOf(false)
        val widthRevision = mutableStateOf(0)
        compose.setContent {
            val state = rememberSaveableStateHolder()
            if (!tapeOpen.value) state.SaveableStateProvider("door") {
                LengthFields(listOf("Width", "Height"), listOf(door.value.widthCm, door.value.heightCm), LengthUnit.CM,
                    tapeRevisions = listOf(widthRevision.value, 0), onChange = { i, cm ->
                        door.value = door.value.withTape(TapeTarget.DOOR[i], cm)
                    })
            }
        }
        val width = compose.onNode(hasSetTextAction() and hasText("Width"))
        val height = compose.onNode(hasSetTextAction() and hasText("Height"))
        width.performTextReplacement("80,4")
        height.performTextReplacement("0")
        width.assert(SemanticsMatcher.expectValue(SemanticsProperties.InputText, AnnotatedString("80,4")))
        compose.runOnIdle {
            assertEquals("80", formatFieldNumber(door.value.widthCm, LengthUnit.CM))
            assertEquals("80", formatFieldNumber(79.6f, LengthUnit.CM))
            tapeOpen.value = true
        }
        compose.runOnIdle {
            door.value = door.value.withTape(TapeTarget.DOOR_WIDTH, 79.6f)
            widthRevision.value++
            tapeOpen.value = false
        }
        width.assert(SemanticsMatcher.expectValue(SemanticsProperties.InputText, AnnotatedString("79.6")))
        height.assertTextContains("0").assert(SemanticsMatcher.keyIsDefined(SemanticsProperties.Error))
        compose.runOnIdle {
            assertEquals(-0.4f, checkDoor(Dimensions(80f, 80f, 80f), door.value).marginCm, 0.00001f)
        }
    }

    @Test fun invalidDraftHidesTheAnswerUntilAllFieldsAreUsableAgain() {
        val opening = mutableStateOf(listOf(139.7f, 124.46f))
        var valid = true
        compose.setContent {
            val french = Configuration(LocalConfiguration.current).apply { setLocale(Locale.FRANCE) }
            CompositionLocalProvider(LocalConfiguration provides french) {
                LengthFields(
                    listOf("Width", "Height"), opening.value, LengthUnit.CM, preserveCm = true,
                    onChange = { i, cm -> opening.value = opening.value.toMutableList().apply { set(i, cm) } },
                    onValidChange = { valid = it },
                )
            }
        }
        val width = compose.onNode(hasSetTextAction() and hasText("Width"))
        val height = compose.onNode(hasSetTextAction() and hasText("Height"))
        width.assertTextContains("139,7")
        height.assertTextContains("124,46")
        width.performTextClearance()
        compose.runOnIdle {
            assertEquals(false, valid)
            assertEquals(139.7f, opening.value.first())
        }
        height.performTextReplacement("0")
        width.performTextReplacement("139,7")
        compose.runOnIdle { assertEquals(false, valid) }
        height.performTextReplacement("124.46")
        height.assertTextContains("124,46")
        compose.runOnIdle { assertEquals(true, valid) }
    }
}
