package com.gorisse.thomas.willitfit.fit

import org.junit.Assert.*
import org.junit.Test

class DoorLimitTest {
    @Test fun widthAndHeightMissesReportTheActualConstraint() {
        val cube = Dimensions(110f, 110f, 110f)
        val width = checkDoor(cube, Door(100f, 200f))
        assertFalse(width.fits)
        assertEquals(DoorLimit.WIDTH, width.limit)
        assertEquals(-10f, width.marginCm, 0.001f)
        val height = checkDoor(cube, Door(200f, 100f))
        assertFalse(height.fits)
        assertEquals(DoorLimit.HEIGHT, height.limit)
        assertEquals(-10f, height.marginCm, 0.001f)
    }

    @Test fun limitFollowsChosenCarryRatherThanOriginalObjectAxes() {
        val dims = Dimensions(220f, 85f, 95f)
        for (door in listOf(Door(78f, 200f), Door(90f, 80f), Door(100f, 240f))) {
            val result = checkDoor(dims, door)
            val width = door.widthCm - dims.side(result.carry.across)
            val height = door.heightCm - dims.side(result.carry.up)
            assertEquals(if (width <= height) DoorLimit.WIDTH else DoorLimit.HEIGHT, result.limit)
            assertEquals(minOf(width, height), result.marginCm, 0.001f)
        }
    }
}
