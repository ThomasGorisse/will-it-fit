package com.gorisse.thomas.willitfit.data

import com.gorisse.thomas.willitfit.fit.Boot
import com.gorisse.thomas.willitfit.fit.BootPreset
import com.gorisse.thomas.willitfit.fit.Dimensions
import com.gorisse.thomas.willitfit.fit.LengthUnit
import com.gorisse.thomas.willitfit.fit.Lift
import com.gorisse.thomas.willitfit.fit.checkCarBoot
import com.gorisse.thomas.willitfit.fit.checkLift
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PrefsSpacesTest {
    private val file = MemoryPreferences()
    private fun open(unit: LengthUnit = LengthUnit.CM) = Prefs(file, MemoryPreferences()).also { it.unit = unit }
    private val boot = Boot(65f, 66f, 95f, 96f, 67f, 150f)
    private val lift = Lift(65f, 190f, 95f, 115f, 205f)
    private val cube = Dimensions(70f, 70f, 70f)
    private val invalid = listOf(0f, 1001f, Float.NaN, Float.POSITIVE_INFINITY, Float.NEGATIVE_INFINITY)

    @Test fun invalidBootFieldsNeverReplaceAStoredBoot() {
        for (bad in invalid) for (value in listOf(
            boot.copy(openingWidthCm = bad), boot.copy(openingHeightCm = bad),
            boot.copy(lengthCm = bad), boot.copy(widthCm = bad), boot.copy(heightCm = bad),
            boot.copy(seatsDownLengthCm = bad),
        )) {
            open().boot = boot
            open().boot = value
            assertEquals(boot, open().boot)
            assertTrue(open().bootTyped)
            assertFalse(checkCarBoot(cube, open().boot).fits)
        }
    }

    @Test fun invalidLiftFieldsNeverReplaceAStoredLift() {
        for (bad in invalid) for (value in listOf(
            lift.copy(doorWidthCm = bad), lift.copy(doorHeightCm = bad),
            lift.copy(cabinWidthCm = bad), lift.copy(cabinDepthCm = bad), lift.copy(cabinHeightCm = bad),
        )) {
            open().lift = lift
            open().lift = value
            assertEquals(lift, open().lift)
            assertTrue(open().liftTyped)
            assertFalse(checkLift(cube, open().lift).fits)
        }
    }

    @Test fun oldBootDataKeepsEveryValidField() {
        val keys = listOf("boot_ow", "boot_oh", "boot_l", "boot_w", "boot_h")
        val saved = listOf(65f, 66f, 95f, 96f, 67f)
        val example = BootPreset.ESTATE.boot
        val fallback = listOf(example.openingWidthCm, example.openingHeightCm, example.lengthCm, example.widthCm, example.heightCm)
        for (key in keys) for (bad in invalid) {
            open().boot = boot
            file.edit().putFloat(key, bad).apply()
            val read = open()
            val expected = saved.mapIndexed { i, cm -> if (keys[i] == key) fallback[i] else cm }
            assertEquals(Boot(expected[0], expected[1], expected[2], expected[3], expected[4], 150f), read.boot)
            assertEquals(key !in listOf("boot_ow", "boot_oh"), read.bootTyped)
        }
        // A corrupt height must never widen the measured opening from 65 cm to the example's.
        open().boot = boot
        file.edit().putFloat("boot_h", 0f).apply()
        assertTrue(open().bootTyped)
        assertFalse(checkCarBoot(cube, open().boot).fits)
    }

    @Test fun oldLiftDataKeepsEveryValidFieldInEitherUnit() {
        val keys = listOf("lift_dw", "lift_dh", "lift_cw", "lift_cd", "lift_ch")
        val saved = listOf(65f, 190f, 95f, 115f, 205f)
        for (unit in LengthUnit.entries) {
            val example = Lift.typicalFor(unit)
            val fallback = listOf(example.doorWidthCm, example.doorHeightCm, example.cabinWidthCm, example.cabinDepthCm, example.cabinHeightCm)
            for (key in keys) for (bad in invalid) {
                open(unit).lift = lift
                file.edit().putFloat(key, bad).apply()
                val read = open(unit)
                val expected = saved.mapIndexed { i, cm -> if (keys[i] == key) fallback[i] else cm }
                assertEquals(Lift(expected[0], expected[1], expected[2], expected[3], expected[4]), read.lift)
                assertEquals(key !in listOf("lift_dw", "lift_dh"), read.liftTyped)
            }
        }
        open().lift = lift
        file.edit().putFloat("lift_ch", 0f).apply()
        assertTrue(open().liftTyped)
        assertFalse(checkLift(cube, open().lift).fits)
    }

    @Test fun anInvalidFoldedLengthDoesNotDiscardTheMeasuredBoot() {
        for (bad in invalid) {
            open().boot = boot
            file.edit().putFloat("boot_down_l", bad).apply()
            assertEquals(boot.copy(seatsDownLengthCm = null), open().boot)
            assertTrue(open().bootTyped)
        }
        file.edit().remove("boot_down_l").apply()
        assertNull(open().boot.seatsDownLengthCm)
    }

    @Test fun aFoldedLengthShorterThanTheNormalLengthIsUnknownAndTheMeasuredBootStillCounts() {
        for (unit in LengthUnit.entries) {
            open(unit).boot = boot
            // The old normal length is corrupt. Its example fallback is longer than 100 cm.
            file.edit().putFloat("boot_l", 0f).putFloat("boot_down_l", 100f).apply()
            val read = open(unit)
            assertTrue(read.boot.isValid)
            assertEquals(boot.openingWidthCm, read.boot.openingWidthCm, 0f)
            assertEquals(boot.openingHeightCm, read.boot.openingHeightCm, 0f)
            assertEquals(boot.widthCm, read.boot.widthCm, 0f)
            assertEquals(BootPreset.ESTATE.boot.lengthCm, read.boot.lengthCm, 0f)
            assertNull(read.boot.seatsDownLengthCm)
            assertTrue(read.bootTyped)
        }
        open().boot = boot
        file.edit().putFloat("boot_down_l", boot.lengthCm - 1f).apply()
        assertNull(open().boot.seatsDownLengthCm)
        assertEquals(boot.lengthCm, open().boot.lengthCm, 0f)
        assertTrue(open().bootTyped)
    }

    @Test fun incompleteOldSpacesPreserveWhatWasMeasuredWithoutClaimingToBeMeasured() {
        file.edit().putFloat("boot_ow", 65f).putBoolean("boot_typed", true).putFloat("lift_dw", 65f).apply()
        assertEquals(65f, open().boot.openingWidthCm)
        assertEquals(65f, open().lift.doorWidthCm)
        assertFalse(open().bootTyped)
        assertFalse(open().liftTyped)
    }

    @Test fun invalidFirstEntriesLeaveTheExamplesUnmeasured() {
        open().boot = boot.copy(heightCm = 0f)
        open().lift = lift.copy(cabinHeightCm = 0f)
        assertEquals(BootPreset.ESTATE.boot, open().boot)
        assertEquals(Lift.TYPICAL, open().lift)
        assertFalse(open().bootTyped)
        assertFalse(open().liftTyped)
    }

    @Test fun validSpacesAndExamplesKeepTheirMeasuredStatus() {
        open().boot = boot
        open().lift = lift
        assertEquals(boot, open().boot)
        assertEquals(lift, open().lift)
        assertTrue(open().bootTyped)
        assertTrue(open().liftTyped)
        open().useExampleBoot()
        assertEquals(BootPreset.ESTATE.boot, open().boot)
        assertFalse(open().bootTyped)
    }
}
