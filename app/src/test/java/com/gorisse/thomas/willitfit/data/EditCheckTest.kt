package com.gorisse.thomas.willitfit.data

import com.gorisse.thomas.willitfit.fit.Boot
import com.gorisse.thomas.willitfit.fit.Dimensions
import com.gorisse.thomas.willitfit.fit.Door
import com.gorisse.thomas.willitfit.fit.Hall
import com.gorisse.thomas.willitfit.fit.Lift
import com.gorisse.thomas.willitfit.fit.Preset
import com.gorisse.thomas.willitfit.fit.SharedCheck
import com.gorisse.thomas.willitfit.fit.Space
import com.gorisse.thomas.willitfit.fit.Stairs
import com.gorisse.thomas.willitfit.fit.TapeSet
import com.gorisse.thomas.willitfit.fit.TapeTarget
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Test

class EditCheckTest {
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
    private val link = SharedCheck(fridge, Space.HALL, hall = Hall(90f, 90f, 240f))

    /** What the screen does with a typed hallway: the working copy follows, the saved home takes it. */
    private fun Store.type(shown: SharedCheck, value: Hall): SharedCheck {
        hall = value
        return shown.edited(hall = value)
    }

    @Test fun theTapeComesOnTopOfACorrectionTypedAfterTheLinkOpened() {
        val store = Store()
        // A 90 cm hallway opens from a link, its width is corrected to 85 cm, then only the ceiling is taped.
        var shown: SharedCheck? = shownCheck(link.query(), null)
        assertEquals(Hall(90f, 90f, 240f), shown?.hall)
        shown = store.type(shown!!, shown.hall!!.copy(widthCm = 85f))
        shown = store.takeTape(shown, TapeSet.HALL, TapeTarget.HALL_CEILING, 251.3f)
        val both = Hall(85f, 90f, 251.3f)
        assertEquals(both, shown?.hall)
        assertEquals(both, store.hall)
        // A second length goes on top of the first.
        shown = store.takeTape(shown, TapeSet.HALL, TapeTarget.HALL_TURN_WIDTH, 88f)
        assertEquals(Hall(85f, 88f, 251.3f), shown?.hall)
        assertEquals(Hall(85f, 88f, 251.3f), store.hall)
    }

    @Test fun theWorkingCopySurvivesARecreationOfTheActivity() {
        val store = Store()
        val typed = store.type(link, link.hall!!.copy(widthCm = 85f))
        // Recreated: the copy in memory is gone, the saved query brings the edited check back.
        val restored = shownCheck(typed.query(), null)
        assertEquals(Hall(85f, 90f, 240f), restored?.hall)
        val taped = store.takeTape(restored, TapeSet.HALL, TapeTarget.HALL_CEILING, 250f)
        assertEquals(Hall(85f, 90f, 250f), taped?.hall)
        assertEquals(Hall(85f, 90f, 250f), store.hall)
    }

    @Test fun theCopyInMemoryKeepsSizesAsTypedWhileItIsTheCheckShown() {
        val exact = link.edited(hall = Hall(33.5f * 2.54f, 90f, 240f))
        assertSame(exact, shownCheck(exact.query(), exact))
        // Another check was opened, or this one was left: the old copy is not shown again.
        assertEquals(link.hall, shownCheck(link.query(), exact)?.hall)
        assertNull(shownCheck(null, exact))
    }

    @Test fun everySpaceALinkBringsIsEditedOnItsOwnCopy() {
        val store = Store()
        val boot = SharedCheck(fridge, Space.BOOT, boot = Boot.ESTATE.copy(lengthCm = 99f))
        val bootTaped = store.takeTape(boot.edited(boot = boot.boot!!.copy(widthCm = 101f)), TapeSet.BOOT, TapeTarget.BOOT_HEIGHT, 60f)
        assertEquals(Boot.ESTATE.copy(lengthCm = 99f, widthCm = 101f, heightCm = 60f), bootTaped?.boot)
        assertEquals(bootTaped?.boot, store.boot)

        val lift = SharedCheck(fridge, Space.LIFT, lift = Lift.TYPICAL.copy(doorWidthCm = 70f))
        val liftTaped = store.takeTape(lift.edited(lift = lift.lift!!.copy(cabinDepthCm = 130f)), TapeSet.LIFT, TapeTarget.CABIN_WIDTH, 105f)
        assertEquals(Lift.TYPICAL.copy(doorWidthCm = 70f, cabinDepthCm = 130f, cabinWidthCm = 105f), liftTaped?.lift)
        assertEquals(liftTaped?.lift, store.lift)

        val stairs = SharedCheck(fridge, Space.STAIRS, stairs = Stairs.TYPICAL.copy(widthCm = 90f))
        val stairsTaped = store.takeTape(stairs.edited(stairs = stairs.stairs!!.copy(riseCm = 17f)), TapeSet.STAIRS, TapeTarget.STAIRS_HEADROOM, 195f)
        assertEquals(Stairs.TYPICAL.copy(widthCm = 90f, riseCm = 17f, headroomCm = 195f), stairsTaped?.stairs)
        assertEquals(stairsTaped?.stairs, store.stairs)
    }

    @Test fun aSpaceTheLinkDidNotBringIsTheSavedOne() {
        val store = Store()
        // A hallway link is open, the person tapes their own boot: the link's copy is left alone.
        val shown = store.takeTape(link, TapeSet.BOOT, TapeTarget.BOOT_LENGTH, 120f)
        assertEquals(link, shown)
        assertEquals(Boot.ESTATE.copy(lengthCm = 120f), store.boot)
        assertEquals(link, link.edited(boot = Boot.ESTATE, door = Door(70f, 200f)))
    }

    @Test fun withoutASharedCheckTheTapeEditsTheSavedHome() {
        val store = Store()
        assertNull(store.takeTape(null, TapeSet.HALL, TapeTarget.HALL_WIDTH, 87f))
        assertEquals(Hall(87f, 92f, 250f), store.hall)
    }

    @Test fun stairsThatCannotBeCheckedAreNotSaved() {
        val store = Store()
        val broken = SharedCheck(fridge, Space.STAIRS, stairs = Stairs.TYPICAL.copy(riseCm = 9f))
        store.takeTape(broken, TapeSet.STAIRS, TapeTarget.STAIRS_WIDTH, 65f)
        assertEquals(Stairs.TYPICAL, store.stairs)
    }

    @Test fun theDoorOfADoorLinkFollowsItsEdits() {
        val door = SharedCheck(fridge, Space.DOOR, door = Door(70f, 200f))
        val edited = door.edited(door = Door(72f, 200f))
        assertEquals(Door(72f, 200f), shownCheck(edited.query(), null)?.door)
        // The door and the object are the screen's own state: the tape helper leaves them alone.
        assertSame(edited, Store().takeTape(edited, TapeSet.DOOR, TapeTarget.DOOR_WIDTH, 80f))
    }
}
