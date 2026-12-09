package com.gorisse.thomas.willitfit.data

import com.gorisse.thomas.willitfit.fit.Dimensions
import com.gorisse.thomas.willitfit.fit.LengthUnit
import com.gorisse.thomas.willitfit.fit.Stairs
import com.gorisse.thomas.willitfit.fit.checkStairs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The stairs as the preferences keep them, over a preferences file held in memory. */
class PrefsStairsTest {
    private val file = MemoryPreferences()
    private fun open() = Prefs(file, MemoryPreferences()).also { it.unit = LengthUnit.CM }

    private val cube = Dimensions(70f, 70f, 70f)
    private val narrow = Stairs.TYPICAL.copy(widthCm = 65f)

    @Test fun aStepThatCannotBeNeverReplacesTheMeasuredStairs() {
        open().stairs = narrow
        // The person types 9 in the step rise and leaves: under the 10 cm a step needs.
        open().stairs = narrow.copy(riseCm = 9f)
        val reopened = open()
        assertEquals(narrow, reopened.stairs)
        assertTrue(reopened.stairsTyped)
        // 65 cm of stairs still refuse a 70 cm cube: the typical 80 cm would have let it up.
        assertFalse(checkStairs(cube, reopened.stairs).fits)
        assertTrue(checkStairs(cube, Stairs.TYPICAL).fits)
    }

    @Test fun aStepDepthOutOfRangeIsNotSavedEither() {
        open().stairs = narrow
        open().stairs = narrow.copy(goingCm = 45f)
        assertEquals(narrow, open().stairs)
    }

    @Test fun stairsSavedInvalidByAnOlderVersionKeepTheirMeasuredWidth() {
        // What 3.3.1 wrote for the same entry.
        file.edit().putFloat("stairs_w", 65f).putFloat("stairs_h", 190f).putFloat("stairs_r", 9f)
            .putFloat("stairs_g", 25f).putBoolean("stairs_turn", true).apply()
        val reopened = open()
        assertEquals(Stairs(65f, 190f, Stairs.TYPICAL.riseCm, 25f, turn = true), reopened.stairs)
        assertFalse(checkStairs(cube, reopened.stairs).fits)
        // Still measured: My home and a listing leave unmeasured stairs out, and the 70 cm cube
        // would get into a home whose stairs it cannot climb.
        assertTrue(reopened.stairsTyped)
    }

    @Test fun savedStairsWhoseWidthCannotBeAreNotMeasured() {
        file.edit().putFloat("stairs_w", 0f).putFloat("stairs_h", 190f).putFloat("stairs_r", 18f)
            .putFloat("stairs_g", 25f).apply()
        val reopened = open()
        assertEquals(Stairs(Stairs.TYPICAL.widthCm, 190f, 18f, 25f, turn = false), reopened.stairs)
        assertFalse(reopened.stairsTyped)
    }

    @Test fun noStairsSavedAreTheTypicalOnesUnmeasured() {
        val fresh = open()
        assertEquals(Stairs.TYPICAL, fresh.stairs)
        assertFalse(fresh.stairsTyped)
    }

    @Test fun validStairsAreSavedAndMeasured() {
        val stairs = Stairs(72f, 195f, 17f, 28f, turn = true)
        open().stairs = stairs
        assertEquals(stairs, open().stairs)
        assertTrue(open().stairsTyped)
    }
}
