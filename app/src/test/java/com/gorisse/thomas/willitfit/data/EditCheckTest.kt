package com.gorisse.thomas.willitfit.data

import android.content.Intent
import com.gorisse.thomas.willitfit.IncomingIntent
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
import com.gorisse.thomas.willitfit.fit.checkDoor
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

    @Test fun tapingOnlyTheHeightOfAReceivedDoorLeavesMyHomeIntactAfterClosingAndRestarting() {
        val file = MemoryPreferences()
        fun open() = Prefs(file, MemoryPreferences())
        val prefs = open()
        val personal = Door(70f, 200f)
        prefs.door = personal
        val url = SharedCheck.LINK_BASE + "#o=80x80x80&door=90x210"
        val received = (IncomingIntent.parse(Intent.ACTION_VIEW, url) as IncomingIntent.Check).check
        prefs.takeCheck(received)
        val edited = prefs.takeTape(received, TapeSet.DOOR, TapeTarget.DOOR_HEIGHT, 205f)!!
        assertEquals(Door(90f, 205f), edited.door)
        assertEquals(10f, checkDoor(received.dims, edited.door!!).marginCm, 0f)

        val reopenedDoor = shownCheck(null, edited)?.door ?: prefs.door
        for (door in listOf(reopenedDoor, open().door)) {
            assertEquals(personal, door)
            assertEquals(-10f, checkDoor(received.dims, door).marginCm, 0f)
        }
    }

    @Test fun theTapeComesOnTopOfACorrectionTypedAfterTheLinkOpened() {
        val store = Store()
        val personal = store.hall
        // A 90 cm hallway opens from a link, its width is corrected to 85 cm, then only the ceiling is taped.
        var shown: SharedCheck? = shownCheck(link.query(), null)
        assertEquals(Hall(90f, 90f, 240f), shown?.hall)
        shown = store.editSpace(shown, hall = shown!!.hall!!.copy(widthCm = 85f))
        assertEquals(personal, store.hall)
        shown = store.takeTape(shown, TapeSet.HALL, TapeTarget.HALL_CEILING, 251.3f)
        val both = Hall(85f, 90f, 251.3f)
        assertEquals(both, shown?.hall)
        assertEquals(personal, store.hall)
        // A second length goes on top of the first.
        shown = store.takeTape(shown, TapeSet.HALL, TapeTarget.HALL_TURN_WIDTH, 88f)
        assertEquals(Hall(85f, 88f, 251.3f), shown?.hall)
        assertEquals(personal, store.hall)
    }

    @Test fun theWorkingCopySurvivesARecreationOfTheActivity() {
        val store = Store()
        val personal = store.hall
        val typed = store.editSpace(link, hall = link.hall!!.copy(widthCm = 85f))!!
        // Recreated: the copy in memory is gone, the saved query brings the edited check back.
        val restored = shownCheck(typed.query(), null)
        assertEquals(Hall(85f, 90f, 240f), restored?.hall)
        val taped = store.takeTape(restored, TapeSet.HALL, TapeTarget.HALL_CEILING, 250f)
        assertEquals(Hall(85f, 90f, 250f), taped?.hall)
        assertEquals(personal, store.hall)
    }

    @Test fun aRecreationKeepsSizesAsTypedNotRoundedToTheLink() {
        val store = Store()
        val personal = store.hall
        // 33.5 in is 85.090004 cm as a Float; only the sidecar keeps every bit.
        val typedWidth = 33.5f * 2.54f
        val typed = store.editSpace(link, hall = link.hall!!.copy(widthCm = typedWidth))!!
        assertEquals(85.09f, shownCheck(typed.query(), null)!!.hall!!.widthCm, 0f)
        val restored = shownCheck(typed.query(), null, typed.exactSizes())
        assertEquals(typedWidth, restored!!.hall!!.widthCm, 0f)
        val taped = store.takeTape(restored, TapeSet.HALL, TapeTarget.HALL_CEILING, 250f)
        assertEquals(Hall(typedWidth, 90f, 250f), taped?.hall)
        assertEquals(personal, store.hall)
    }

    @Test fun previousVersionRoundedQueryStillRestoresItsExactSidecar() {
        val query = "o=60x65x185&hall=85.1x90x240"
        val restored = shownCheck(query, null, "85.09;90.0;240.0")!!
        assertEquals(85.09f, restored.hall!!.widthCm, 0f)
        assertEquals(restored.hall, shownCheck(restored.query(), null, restored.exactSizes())!!.hall)
        assertEquals(85.1f, shownCheck(query, null, "85.16;90;240")!!.hall!!.widthCm, 0f)
        assertEquals(85.1f, shownCheck(query, null, "NaN;90;240")!!.hall!!.widthCm, 0f)
        assertEquals(85.1f, shownCheck(query, null, "85.09;90;-1")!!.hall!!.widthCm, 0f)
    }

    @Test fun everySpaceComesBackExactAfterARecreation() {
        val i = 2.54f
        val checks = listOf(
            SharedCheck(fridge, Space.DOOR, door = Door(31.3f * i, 79.7f * i)),
            SharedCheck(fridge, Space.BOOT, boot = Boot(41.3f * i, 30.7f * i, 40.1f * i, 39.9f * i, 26.3f * i, 70.7f * i)),
            SharedCheck(fridge, Space.BOOT, boot = Boot(41.3f * i, 30.7f * i, 40.1f * i, 39.9f * i, 26.3f * i)),
            SharedCheck(fridge, Space.HALL, hall = Hall(33.5f * i, 35.3f * i, 95.9f * i)),
            SharedCheck(fridge, Space.LIFT, lift = Lift(31.3f * i, 79.7f * i, 40.1f * i, 50.3f * i, 84.7f * i)),
            SharedCheck(fridge, Space.STAIRS, stairs = Stairs(33.5f * i, 79.7f * i, 7.3f * i, 10.7f * i, turn = true)),
        )
        for (check in checks) {
            val restored = shownCheck(check.query(), null, check.exactSizes())!!
            assertEquals("${check.space}", check.space, restored.space)
            assertEquals("${check.space}", listOf(check.door, check.boot, check.hall, check.lift, check.stairs),
                listOf(restored.door, restored.boot, restored.hall, restored.lift, restored.stairs))
        }
    }

    @Test fun exactSizesOfAnotherCheckOrUnreadableOnesAreNotTaken() {
        val other = link.edited(hall = Hall(85f, 90f, 240f))
        assertEquals(link.hall, shownCheck(link.query(), null, other.exactSizes())?.hall)
        assertEquals(link.hall, shownCheck(link.query(), null, "90;x;240")?.hall)
        assertEquals(link.hall, shownCheck(link.query(), null, "90;90")?.hall)
        val door = SharedCheck(fridge, Space.DOOR, door = Door(70f, 200f))
        assertEquals(link.hall, shownCheck(link.query(), null, door.exactSizes())?.hall)
    }

    @Test fun aSpaceThatCannotBeCheckedNeverEntersTheWorkingCopy() {
        // Otherwise the link would not read after a rotation and the shared check would vanish.
        val door = SharedCheck(fridge, Space.DOOR, door = Door(70f, 200f))
        val edited = door.edited(door = Door(0f, 200f))
        assertEquals(door, edited)
        assertEquals(Space.DOOR, shownCheck(edited.query(), null, edited.exactSizes())?.space)
        val stairs = SharedCheck(fridge, Space.STAIRS, stairs = Stairs.TYPICAL)
        assertEquals(stairs, stairs.edited(stairs = Stairs.TYPICAL.copy(riseCm = 9f)))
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
        val bootTyped = store.editSpace(boot, boot = boot.boot!!.copy(widthCm = 101f))
        val bootTaped = store.takeTape(bootTyped, TapeSet.BOOT, TapeTarget.BOOT_HEIGHT, 60f)
        assertEquals(Boot.ESTATE.copy(lengthCm = 99f, widthCm = 101f, heightCm = 60f), bootTaped?.boot)
        assertEquals(Boot.ESTATE, store.boot)

        val lift = SharedCheck(fridge, Space.LIFT, lift = Lift.TYPICAL.copy(doorWidthCm = 70f))
        val liftTyped = store.editSpace(lift, lift = lift.lift!!.copy(cabinDepthCm = 130f))
        val liftTaped = store.takeTape(liftTyped, TapeSet.LIFT, TapeTarget.CABIN_WIDTH, 105f)
        assertEquals(Lift.TYPICAL.copy(doorWidthCm = 70f, cabinDepthCm = 130f, cabinWidthCm = 105f), liftTaped?.lift)
        assertEquals(Lift.TYPICAL, store.lift)

        val stairs = SharedCheck(fridge, Space.STAIRS, stairs = Stairs.TYPICAL.copy(widthCm = 90f))
        val stairsTyped = store.editSpace(stairs, stairs = stairs.stairs!!.copy(riseCm = 17f))
        val stairsTaped = store.takeTape(stairsTyped, TapeSet.STAIRS, TapeTarget.STAIRS_HEADROOM, 195f)
        assertEquals(Stairs.TYPICAL.copy(widthCm = 90f, riseCm = 17f, headroomCm = 195f), stairsTaped?.stairs)
        assertEquals(Stairs.TYPICAL, store.stairs)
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
        assertNull(store.takeTape(null, TapeSet.DOOR, TapeTarget.DOOR_HEIGHT, 205f))
        assertEquals(Door(83f, 205f), store.door)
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
        val store = Store()
        val personal = store.door
        val edited = store.editSpace(door, door = Door(72f, 200f))!!
        assertEquals(Door(72f, 200f), shownCheck(edited.query(), null)?.door)
        assertEquals(personal, store.door)
    }
}
