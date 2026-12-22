package com.gorisse.thomas.willitfit.data

import com.gorisse.thomas.willitfit.fit.Boot
import com.gorisse.thomas.willitfit.fit.BootMeasure
import com.gorisse.thomas.willitfit.fit.BootOrigin
import com.gorisse.thomas.willitfit.fit.BootProvenance
import com.gorisse.thomas.willitfit.fit.CarCatalogue
import com.gorisse.thomas.willitfit.fit.Dimensions
import com.gorisse.thomas.willitfit.fit.Door
import com.gorisse.thomas.willitfit.fit.Hall
import com.gorisse.thomas.willitfit.fit.LengthUnit
import com.gorisse.thomas.willitfit.fit.Stairs
import com.gorisse.thomas.willitfit.fit.Lift
import com.gorisse.thomas.willitfit.fit.Preset
import com.gorisse.thomas.willitfit.fit.SharedCheck
import com.gorisse.thomas.willitfit.fit.Space
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import com.gorisse.thomas.willitfit.fit.TapeSet
import com.gorisse.thomas.willitfit.fit.TapeTarget
import androidx.lifecycle.SavedStateHandle
import com.gorisse.thomas.willitfit.fit.checkDoor
import com.gorisse.thomas.willitfit.fit.dimensionsIn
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

    @Test fun changingUnitsWithTheTapeOpenRefreshesOnlyExamples() {
        val home = Prefs(MemoryPreferences(), MemoryPreferences())
        home.unit = LengthUnit.INCH
        home.dimensions = Preset.SOFA_3.dimensionsIn(home.unit)
        val editor = CheckEditorViewModel(home, MemoryPreferences(), SavedStateHandle())
        assertEquals(Door.TYPICAL_INCH, editor.door)

        home.unit = LengthUnit.CM
        assertEquals(Preset.SOFA_3.dimensions, home.dimensions)
        assertEquals(Door.TYPICAL, editor.door)

        val custom = home.dimensions.withWidth(167f)
        home.dimensions = custom
        editor.tapeSpace(TapeSet.DOOR, TapeTarget.DOOR_WIDTH, 92.5f)
        home.unit = LengthUnit.INCH
        assertEquals(custom, home.dimensions)
        assertEquals(Door(92.5f, 200f), editor.door)
    }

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
        val editor = CheckEditorViewModel(home, MemoryPreferences(), SavedStateHandle())
        editor.open(link)
        editor.editDoor(editor.door.copy(heightCm = 208f))
        assertEquals(208f, editor.shared!!.door!!.heightCm, 0f)
        editor.tapeSpace(TapeSet.DOOR, TapeTarget.DOOR_HEIGHT, 205f)
        assertEquals(Door(90f, 205f), editor.shared!!.door)
        assertEquals(Door(90f, 205f), editor.spacePrefs.door)
        editor.close()
        for (saved in listOf(home, reopenHome())) {
            assertEquals(Door(70f, 200f), saved.door)
            assertEquals(-10f, checkDoor(cube, saved.door).marginCm, 0f)
        }
    }

    @Test fun doorLinksCopyTheSavedBootAndCustomBootLinksReplaceItsProvenance() {
        val file = MemoryPreferences()
        val home = Prefs(file, MemoryPreferences())
        home.chooseCar(CarCatalogue.byId("audi-a4-sedan-2009")!!)
        home.setBootField(TapeTarget.BOOT_WIDTH, 97.2f, measuredByAr = true)
        val saved = file.all
        val origins = home.bootProvenance
        assertEquals(BootOrigin.MEASURED_AR, origins.getValue(BootMeasure.WIDTH).origin)
        val scratch = MemoryPreferences()
        val door = home.openWorkingCopy(scratch, SharedCheck(fridge, Space.DOOR, door = Door(90f, 210f)))
        assertEquals(origins, door.bootProvenance)
        assertEquals(saved.filterKeys { it.startsWith("boot_origin_") },
            scratch.all.filterKeys { it.startsWith("boot_origin_") })
        door.setBootField(TapeTarget.BOOT_WIDTH, 99f)
        assertEquals(BootOrigin.TYPED, door.bootProvenance.getValue(BootMeasure.WIDTH).origin)
        assertEquals(saved, file.all)

        val custom = Boot.ESTATE.copy(lengthCm = 99f)
        val boot = home.openWorkingCopy(scratch, SharedCheck(fridge, Space.BOOT, boot = custom, bootPresetId = null))
        assertEquals(custom, boot.boot)
        assertEquals(null, boot.bootCarId)
        assertEquals(BootMeasure.entries.associateWith { BootProvenance(BootOrigin.UNKNOWN) }, boot.bootProvenance)
        assertEquals(BootMeasure.entries.associate { "boot_origin_${it.target.name}" to BootOrigin.UNKNOWN.name },
            scratch.all.filterKeys { it.startsWith("boot_origin_") })
        assertEquals(saved, file.all)
    }

    @Test fun tapingOneFigureKeepsTheLinkedCarAndItsOtherSourcesAcrossRecreation() {
        val home = Prefs(MemoryPreferences(), MemoryPreferences())
        val scratch = MemoryPreferences()
        val state = SavedStateHandle()
        val car = CarCatalogue.byId("audi-a4-sedan-2009")!!
        val editor = CheckEditorViewModel(home, scratch, state)
        editor.open(SharedCheck(fridge, Space.BOOT, boot = car.boot, bootPresetId = car.id))
        editor.tapeSpace(TapeSet.BOOT, TapeTarget.BOOT_WIDTH, 97.2f)
        val edited = editor.spacePrefs.selectedCar!!
        assertEquals(car.id, edited.id)
        assertEquals(setOf(BootMeasure.WIDTH), edited.yours)
        assertEquals(car.estimated - BootMeasure.WIDTH, edited.estimated)
        assertEquals(car.sources, edited.sources)
        assertEquals(car.sourceByMeasure - BootMeasure.WIDTH, edited.sourceByMeasure)
        assertEquals(car.boot.copy(widthCm = 97.2f), edited.boot)
        val reopened = CheckEditorViewModel(home, scratch, state)
        assertEquals(edited, reopened.spacePrefs.selectedCar)
        assertEquals(car.provenance + (BootMeasure.WIDTH to BootProvenance(BootOrigin.MEASURED_AR)),
            reopened.spacePrefs.bootProvenance)
        assertTrue(home.bootProvenance.values.all { it.origin == BootOrigin.UNKNOWN })
        assertEquals(edited.boot, reopened.shared?.boot)
        assertEquals(car.id, reopened.shared?.bootPresetId)
        assertEquals(null, home.bootCarId)
    }

    @Test fun anObjectOnlyOpeningUsesTheHomeDoorImmediately() {
        val file = MemoryPreferences()
        val home = Prefs(file, MemoryPreferences())
        home.door = Door(70f, 200f)
        val scratch = MemoryPreferences()
        val editor = CheckEditorViewModel(home, scratch, SavedStateHandle())
        val check = SharedCheck.parse("#o=80x80x80")!!
        editor.open(check)
        assertTrue(scratch.getAll().isEmpty())
        editor.editDoor(editor.door.copy(widthCm = 90f))
        val saved = Prefs(file, MemoryPreferences())
        assertEquals(10f, checkDoor(saved.dimensions, saved.savedHome().door).marginCm, 0f)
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
