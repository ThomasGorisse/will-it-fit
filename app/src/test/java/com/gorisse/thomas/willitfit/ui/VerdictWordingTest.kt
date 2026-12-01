package com.gorisse.thomas.willitfit.ui

import com.gorisse.thomas.willitfit.R
import com.gorisse.thomas.willitfit.fit.*
import org.junit.Assert.*
import org.junit.Test

class VerdictWordingTest {
    @Test fun doorNamesTheLimitingSide() {
        assertEquals(R.string.door_over_width, DoorLimit.WIDTH.overLabel())
        assertEquals(R.string.door_over_height, DoorLimit.HEIGHT.overLabel())
    }

    @Test fun liftNamesDoorOrCabinLimit() {
        val expected = listOf(R.string.lift_over_door_width, R.string.lift_over_door_height,
            R.string.lift_over_floor, R.string.lift_over_height, R.string.lift_over_entry)
        assertEquals(expected, LiftLimit.entries.map { it.overLabel() })
    }

    @Test fun bootAndStairsKeepTheirSpecificLimits() {
        assertEquals(listOf(R.string.boot_over_opening_width, R.string.boot_over_opening_height,
            R.string.boot_over_length, R.string.boot_over_width, R.string.boot_over_height),
            BootLimit.entries.map { it.overLabel() })
        assertEquals(listOf(R.string.stairs_over_width, R.string.stairs_over_headroom, R.string.stairs_over_turn),
            StairsLimit.entries.map { it.overLabel() })
    }
}
