package com.gorisse.thomas.willitfit.ui

import com.gorisse.thomas.willitfit.fit.Boot
import com.gorisse.thomas.willitfit.fit.Dimensions
import com.gorisse.thomas.willitfit.fit.Door
import com.gorisse.thomas.willitfit.fit.Hall
import com.gorisse.thomas.willitfit.fit.LengthUnit
import com.gorisse.thomas.willitfit.fit.Lift
import com.gorisse.thomas.willitfit.fit.SharedCheck
import com.gorisse.thomas.willitfit.fit.Space
import com.gorisse.thomas.willitfit.fit.Stairs
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ShareFreezeTest {
    private val dims = Dimensions(60f, 65f, 85f)
    private val checks = listOf(
        SharedCheck(dims, Space.DOOR, door = Door(80f, 200f)),
        SharedCheck(dims, Space.BOOT, boot = Boot.ESTATE),
        SharedCheck(dims, Space.HALL, hall = Hall.TYPICAL),
        SharedCheck(dims, Space.LIFT, lift = Lift.TYPICAL),
        SharedCheck(dims, Space.STAIRS, stairs = Stairs.TYPICAL),
    )

    @Test fun anUnchangedValidCheckCanFinishSharing() {
        checks.forEach { assertTrue(isShareCurrent(it, it.copy(), it.copy(), true)) }
    }

    @Test fun changingAnySpaceCancelsEvenBeforeTheScreenRecomposes() {
        val changed = listOf(
            checks[0].copy(door = checks[0].door!!.copy(widthCm = 79f)),
            checks[1].copy(boot = checks[1].boot!!.copy(seatsDownLengthCm = 180f)),
            checks[2].copy(hall = checks[2].hall!!.copy(widthCm = 85.09f)),
            checks[3].copy(lift = checks[3].lift!!.copy(cabinHeightCm = 205f)),
            checks[4].copy(stairs = checks[4].stairs!!.copy(turn = true)),
        )
        checks.zip(changed).forEach { (clicked, live) ->
            assertFalse(isShareCurrent(clicked, clicked, live, true))
            assertFalse(isShareCurrent(clicked, live, live, true))
        }
        assertFalse(isShareCurrent(checks[0], checks[0], checks[0].copy(space = Space.BOOT), true))
    }

    @Test fun invalidFieldsAndChangedObjectOrUnitCancelSharing() {
        val clicked = checks[0]
        assertFalse(isShareCurrent(clicked, clicked, clicked, false))
        val resized = clicked.copy(dims = dims.copy(widthCm = 61f))
        assertFalse(isShareCurrent(clicked, resized, resized, true))
        val converted = clicked.copy(unit = LengthUnit.INCH)
        assertFalse(isShareCurrent(clicked, converted, converted, true))
    }
}
