package com.gorisse.thomas.willitfit.ui

import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import com.gorisse.thomas.willitfit.fit.*
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class TapedFieldTest {
    @get:Rule val compose = createComposeRule()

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
        width.assertTextContains("80,4")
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
        width.assertTextContains("79.6")
        height.assertTextContains("0").assert(SemanticsMatcher.keyIsDefined(SemanticsProperties.Error))
        compose.runOnIdle {
            assertEquals(-0.4f, checkDoor(Dimensions(80f, 80f, 80f), door.value).marginCm, 0.00001f)
        }
    }
}
