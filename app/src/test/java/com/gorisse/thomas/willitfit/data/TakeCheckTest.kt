package com.gorisse.thomas.willitfit.data

import com.gorisse.thomas.willitfit.fit.Boot
import com.gorisse.thomas.willitfit.fit.Dimensions
import com.gorisse.thomas.willitfit.fit.Door
import com.gorisse.thomas.willitfit.fit.Hall
import com.gorisse.thomas.willitfit.fit.Stairs
import com.gorisse.thomas.willitfit.fit.Lift
import com.gorisse.thomas.willitfit.fit.Preset
import com.gorisse.thomas.willitfit.fit.SharedCheck
import com.gorisse.thomas.willitfit.fit.Space
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import com.gorisse.thomas.willitfit.fit.TapeTarget
import com.gorisse.thomas.willitfit.fit.withTape
import com.gorisse.thomas.willitfit.fit.checkDoor
import org.junit.Test

class TakeCheckTest {
    private class Store : CheckStore {
        override var dimensions = Preset.SOFA_3.dimensions
        override var door = Door(83f, 201f)
        override var boot = Boot.ESTATE
        override var hall = Hall(95f, 92f, 250f)
        override var stairs = Stairs.TYPICAL
        override var stairsSelected = false
        override var lift = Lift.TYPICAL
        override var liftSelected = false
        override var carBoot = false
        override var hallway = false
    }

    private val fridge = Dimensions(60f, 65f, 185f)

    @Test fun aSharedCheckNeverOverwritesTheSavedSpaces() {
        val sender = mapOf(
            Space.DOOR to SharedCheck(fridge, Space.DOOR, door = Door(70f, 200f)),
            Space.BOOT to SharedCheck(fridge, Space.BOOT, boot = Boot.ESTATE.copy(lengthCm = 99f)),
            Space.HALL to SharedCheck(fridge, Space.HALL, hall = Hall(80f, 81f, 240f)),
            Space.STAIRS to SharedCheck(fridge, Space.STAIRS, stairs = Stairs.TYPICAL.copy(widthCm = 90f)),
            Space.LIFT to SharedCheck(fridge, Space.LIFT, lift = Lift.TYPICAL.copy(doorWidthCm = 70f)),
        )
        for ((space, check) in sender) {
            val store = Store()
            val own = listOf(store.door, store.boot, store.hall, store.lift, store.stairs)
            store.takeCheck(check)
            assertEquals("$space link", own, listOf(store.door, store.boot, store.hall, store.lift, store.stairs))
        }
    }

    @Test fun typingAndTapingTheSharedDoorLeaveThePersonalDoorAfterRestart() {
        val file = MemoryPreferences()
        fun reopenHome() = Prefs(file, MemoryPreferences())
        val home = reopenHome()
        home.door = Door(70f, 200f)
        val cube = Dimensions(80f, 80f, 80f)
        val link = SharedCheck(cube, Space.DOOR, door = Door(90f, 210f))
        val draft = home.openWorkingCopy(MemoryPreferences(), link)
        val manual = draft.editDoor(link, link.door!!.copy(heightCm = 208f))!!
        assertEquals(208f, manual.door!!.heightCm, 0f)
        val taped = draft.editDoor(manual, manual.door.withTape(TapeTarget.DOOR_HEIGHT, 205f))!!
        assertEquals(Door(90f, 205f), taped.door)
        assertEquals(Door(90f, 205f), draft.door)
        for (saved in listOf(home, reopenHome())) {
            assertEquals(Door(70f, 200f), saved.door)
            assertEquals(-10f, checkDoor(cube, saved.door).marginCm, 0f)
        }
    }

    @Test fun aSharedCheckOpensItsObjectAndSpace() {
        val store = Store()
        store.takeCheck(SharedCheck(fridge, Space.LIFT, lift = Lift.TYPICAL.copy(doorWidthCm = 70f)))
        assertEquals(fridge, store.dimensions)
        assertTrue(store.liftSelected)
        store.takeCheck(SharedCheck(fridge, Space.STAIRS, stairs = Stairs.TYPICAL))
        assertTrue(store.stairsSelected && !store.liftSelected)
        store.takeCheck(SharedCheck(fridge, Space.BOOT, boot = Boot.ESTATE))
        assertTrue(store.carBoot && !store.stairsSelected && !store.liftSelected && !store.hallway)
    }
}
