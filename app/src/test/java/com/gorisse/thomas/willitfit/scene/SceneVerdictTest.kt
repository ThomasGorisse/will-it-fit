package com.gorisse.thomas.willitfit.scene

import com.gorisse.thomas.willitfit.fit.BootPreset
import com.gorisse.thomas.willitfit.fit.Dimensions
import com.gorisse.thomas.willitfit.fit.Door
import com.gorisse.thomas.willitfit.fit.Hall
import com.gorisse.thomas.willitfit.fit.Lift
import com.gorisse.thomas.willitfit.fit.Stairs
import com.gorisse.thomas.willitfit.fit.TapeTarget
import com.gorisse.thomas.willitfit.fit.checkCarBoot
import com.gorisse.thomas.willitfit.fit.checkDoor
import com.gorisse.thomas.willitfit.fit.checkHall
import com.gorisse.thomas.willitfit.fit.checkLift
import com.gorisse.thomas.willitfit.fit.checkStairs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class SceneVerdictTest {
    private val sofa = Dimensions(220f, 95f, 85f)

    @Test fun clearingARequiredFieldDropsTheLastFitOrMissUntilCorrected() {
        for (size in listOf(50f, 120f)) {
            val item = Dimensions(size, size, size)
            val door = checkDoor(item, Door.TYPICAL)
            val stairs = checkStairs(item, Stairs.TYPICAL)
            val hall = checkHall(item, Hall.TYPICAL)
            for (fits in listOf(door.fits, stairs.fits, hall.fits)) assertEquals(size == 50f, fits)

            assertNull(door.forScene(fieldsValid = false))
            assertNull(stairs.forScene(fieldsValid = false))
            assertNull(hall.forScene(fieldsValid = false))
            assertSame(door, door.forScene(fieldsValid = true))
            assertSame(stairs, stairs.forScene(fieldsValid = true))
            assertSame(hall, hall.forScene(fieldsValid = true))
        }
    }

    @Test fun incompleteHallShowsThePassageWithoutDrawingAnObstruction() {
        val hall = Hall.TYPICAL
        val miss = checkHall(sofa, hall)
        assertFalse(miss.fits)
        val pending = hallPlan(sofa, hall, miss.forScene(fieldsValid = false))
        assertTrue(pending.footprint.isEmpty())
        assertTrue(pending.bounds.width > hall.widthCm && pending.bounds.height > hall.turnWidthCm)
        assertEquals(4, hallPlan(sofa, hall, miss.forScene(fieldsValid = true)).footprint.size)
    }

    @Test fun clearingThe3008HeightRemovesTheMissTintUntilTheDraftIsValid() {
        val result = checkCarBoot(sofa, BootPreset.PEUGEOT_3008.boot)
        // The saved result stays a miss during both the empty and zero drafts.
        val colors = listOf(true, false, false, true).map { valid ->
            result.forScene(valid).fabricColor(FurnitureFabric)
        }
        assertEquals(listOf(FurnitureMiss, FurnitureFabric, FurnitureFabric, FurnitureMiss), colors)
    }

    @Test fun invalidBootDraftClearsBothPlacementsUntilCorrected() {
        val miss = checkCarBoot(sofa, BootPreset.PEUGEOT_3008.boot)
        val fit = checkCarBoot(sofa, BootPreset.VAN.boot.copy(fallback = emptySet()))
        assertFalse(miss.fits)
        assertTrue(fit.fits)
        for (result in listOf(miss, fit)) {
            assertNull(result.forScene(fieldsValid = false))
            assertSame(result, result.forScene(fieldsValid = true))
        }
        assertNull(checkCarBoot(sofa, BootPreset.VAN.boot).forScene(fieldsValid = true))
    }

    @Test fun pendingLiftChecksHaveNoPlacementOrMissColour() {
        val empty = checkLift(sofa, Lift.TYPICAL, TapeTarget.LIFT.toSet())
        assertNull(empty.forScene(fieldsValid = true))
        val entry = checkLift(Dimensions(200f, 78f, 190f), Lift(82f, 200f, 205f, 90f, 210f))
        assertNull(entry.forScene(fieldsValid = true))
        for (item in listOf(sofa, Dimensions(60f, 60f, 85f))) {
            val result = checkLift(item, Lift.TYPICAL)
            assertNull(result.forScene(fieldsValid = false))
            assertSame(result, result.forScene(fieldsValid = true))
        }
    }
}
