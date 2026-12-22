package com.gorisse.thomas.willitfit.ui

import kotlin.math.roundToInt
import org.junit.Assert.assertEquals
import org.junit.Test

class SceneSheetTest {
    @Test fun enlargedHomeFormScrollsWithoutConsumingTheRoom() {
        val window = 2340 // Pixel 4a, keyboard closed
        val limit = (window * SCENE_SHEET_MAX_FRACTION).roundToInt()
        val nav = 66
        assertEquals(1451, restingSheetHeight(limit - nav, scrollRange = 800, navigation = nav, limit = limit))
        assertEquals(1066, restingSheetHeight(1000, scrollRange = 0, navigation = nav, limit = limit))
    }

    @Test fun cameraPaddingIsIndependentOfTheKeyboardOnTheWayUpAndDown() {
        val content = 400
        val nav = 24
        val resting = content + nav
        for (ime in (0..365) + (365 downTo 0)) {
            val sheet = editingSheetHeight(resting, ime, minForm = 184, available = 810)
            val viewport = sheet - maxOf(nav, ime)
            val scrollRange = content - viewport
            assertEquals(resting, restingSheetHeight(viewport, scrollRange, nav, limit = 810))
        }
    }

    @Test fun longBootFormKeepsItsCapEvenWhileEditingBelowTheFold() {
        // A 62% sheet on an 851 dp window, with a three-button navigation bar.
        val resting = restingSheetHeight(viewport = 480, scrollRange = 420, navigation = 48, limit = 528)
        assertEquals(528, resting)
        assertEquals(resting, editingSheetHeight(resting, ime = 320, minForm = 184, available = 750))
        assertEquals(564, editingSheetHeight(resting, ime = 380, minForm = 184, available = 750))
        assertEquals(resting, restingSheetHeight(viewport = 184, scrollRange = 716, navigation = 48, limit = 528))
    }

    @Test fun onlyLiftForTheSpaceTheEditorNeedsAndStopBelowTheSceneButtons() {
        assertEquals(424, editingSheetHeight(424, ime = 240, minForm = 184, available = 510))
        assertEquals(425, editingSheetHeight(424, ime = 241, minForm = 184, available = 510))
        assertEquals(510, editingSheetHeight(424, ime = 380, minForm = 184, available = 510))
    }
}
