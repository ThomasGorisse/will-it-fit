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
        assertEquals(
            listOf(R.string.lift_limit_door_width, R.string.lift_limit_door_height,
                R.string.lift_limit_floor, R.string.lift_limit_height, R.string.lift_limit_entry),
            LiftLimit.entries.map { it.label() },
        )
    }

    @Test fun bootAndStairsKeepTheirSpecificLimits() {
        assertEquals(listOf(R.string.boot_over_opening_width, R.string.boot_over_opening_height,
            R.string.boot_over_length, R.string.boot_over_width, R.string.boot_over_height),
            BootLimit.entries.map { it.overLabel() })
        assertEquals(listOf(R.string.boot_limit_opening_width, R.string.boot_limit_opening_height,
            R.string.boot_limit_length, R.string.boot_limit_width, R.string.boot_limit_height),
            BootLimit.entries.map { it.label() })
        assertEquals(listOf(R.string.stairs_over_width, R.string.stairs_over_headroom, R.string.stairs_over_turn),
            StairsLimit.entries.map { it.overLabel() })
        assertEquals(listOf(R.string.hall_limit_width, R.string.hall_limit_turn, R.string.hall_limit_ceiling),
            HallLimit.entries.map { it.label() })
    }

    @Test fun eachSpaceKeepsItsPromptsTapeSetAndVerdictHeadlinePriority() {
        assertEquals(
            mapOf(
                Space.DOOR to TapeSet.DOOR, Space.BOOT to TapeSet.BOOT, Space.HALL to TapeSet.HALL,
                Space.LIFT to TapeSet.LIFT, Space.STAIRS to TapeSet.STAIRS,
            ),
            Space.entries.associateWith { it.tapeSet },
        )
        assertEquals(R.string.door_enter, Space.DOOR.enterPrompt())
        assertEquals(R.string.boot_measure, Space.BOOT.measurePrompt())

        val doorFit = DoorVerdict(fits = true, carry = Carry.UPRIGHT, marginCm = 10f)
        val doorTight = DoorVerdict(fits = true, carry = Carry.UPRIGHT, marginCm = 1f)
        val doorNo = DoorVerdict(fits = false, carry = Carry.UPRIGHT, marginCm = -5f)
        assertEquals(R.string.door_yes, verdictAnswerId(Space.DOOR, doorFit, null, checkEntry = false, savedByLegs = false))
        assertEquals(R.string.legs_yes, verdictAnswerId(Space.DOOR, doorFit, null, checkEntry = false, savedByLegs = true))
        assertEquals(R.string.door_tight, verdictAnswerId(Space.DOOR, doorTight, null, checkEntry = false, savedByLegs = true))
        assertEquals(R.string.door_no, verdictAnswerId(Space.DOOR, doorNo, null, checkEntry = false, savedByLegs = false))

        assertEquals(
            R.string.tape_side_cabin_width,
            verdictAnswerId(Space.LIFT, LiftVerdict(false, Carry.UPRIGHT, 0f, LiftLimit.CABIN_FLOOR, false, missing = TapeTarget.CABIN_WIDTH),
                TapeTarget.CABIN_WIDTH, checkEntry = true, savedByLegs = false),
        )
        assertEquals(
            R.string.lift_check_entry,
            verdictAnswerId(Space.LIFT, LiftVerdict(false, Carry.UPRIGHT, 0f, LiftLimit.ENTRY, false),
                null, checkEntry = true, savedByLegs = false),
        )
        assertEquals(
            R.string.boot_yes_seats_down,
            verdictAnswerId(Space.BOOT, BootVerdict(true, Carry.UPRIGHT, 10f, BootLimit.LENGTH, angleDeg = 20f, rearSeatsDown = true),
                null, checkEntry = false, savedByLegs = false),
        )
        assertEquals(
            R.string.boot_yes_diagonal,
            verdictAnswerId(Space.BOOT, BootVerdict(true, Carry.UPRIGHT, 10f, BootLimit.LENGTH, angleDeg = 20f, rearSeatsDown = false),
                null, checkEntry = false, savedByLegs = false),
        )
        assertEquals(
            R.string.hall_no_ceiling,
            verdictAnswerId(Space.HALL, HallVerdict(false, Carry.UPRIGHT, -5f, HallLimit.CEILING, 0f),
                null, checkEntry = false, savedByLegs = false),
        )
        assertEquals(
            R.string.hall_no_width,
            verdictAnswerId(Space.HALL, HallVerdict(false, Carry.UPRIGHT, -5f, HallLimit.WIDTH, 0f),
                null, checkEntry = false, savedByLegs = false),
        )
        assertEquals(
            R.string.hall_no,
            verdictAnswerId(Space.HALL, HallVerdict(false, Carry.UPRIGHT, -5f, HallLimit.TURN, 45f),
                null, checkEntry = false, savedByLegs = false),
        )
    }
}
