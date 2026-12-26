package com.gorisse.thomas.willitfit.data

import android.content.Intent
import androidx.lifecycle.SavedStateHandle
import com.gorisse.thomas.willitfit.IncomingIntent
import com.gorisse.thomas.willitfit.fit.Boot
import com.gorisse.thomas.willitfit.fit.Dimensions
import com.gorisse.thomas.willitfit.fit.Door
import com.gorisse.thomas.willitfit.fit.Hall
import com.gorisse.thomas.willitfit.fit.LengthUnit
import com.gorisse.thomas.willitfit.fit.Lift
import com.gorisse.thomas.willitfit.fit.Preset
import com.gorisse.thomas.willitfit.fit.SharedCheck
import com.gorisse.thomas.willitfit.fit.Space
import com.gorisse.thomas.willitfit.fit.Stairs
import com.gorisse.thomas.willitfit.fit.TapeSet
import com.gorisse.thomas.willitfit.fit.TapeTarget
import com.gorisse.thomas.willitfit.fit.checkLift
import com.gorisse.thomas.willitfit.fit.movingDay
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class EditCheckTest {
    private fun home() = Prefs(MemoryPreferences(), MemoryPreferences()).apply {
        unit = LengthUnit.CM
        hall = Hall(95f, 92f, 250f)
        boot = Boot.ESTATE
    }

    private val fridge = Dimensions(60f, 65f, 185f)
    private val link = SharedCheck(fridge, Space.HALL, hall = Hall(90f, 90f, 240f))

    @Test fun theTapeComesOnTopOfACorrectionTypedAfterTheLinkOpened() {
        val store = home()
        // A 90 cm hallway opens from a link, its width is corrected to 85 cm, then only the ceiling is taped.
        var shown: SharedCheck? = SharedCheck.parse(link.query())
        assertEquals(Hall(90f, 90f, 240f), shown?.hall)
        store.editHallField(shown!!.hall!!, 0, 85f, shown) { shown = it }
        shown = store.takeTape(shown, TapeSet.HALL, TapeTarget.HALL_CEILING, 251.3f)
        val both = Hall(85f, 90f, 251.3f)
        assertEquals(both, shown?.hall)
        assertEquals(both, store.hall)
        // A second length goes on top of the first.
        shown = store.takeTape(shown, TapeSet.HALL, TapeTarget.HALL_TURN_WIDTH, 88f)
        assertEquals(Hall(85f, 88f, 251.3f), shown?.hall)
        assertEquals(Hall(85f, 88f, 251.3f), store.hall)
    }

    @Test fun aHallwayWithOnlyItsWidthTypedIsNotAnAnswerForASofa() {
        val prefs = Prefs(MemoryPreferences(), MemoryPreferences()).apply { unit = LengthUnit.CM }
        fun type(index: Int, cm: Float) = prefs.editHallField(prefs.hall, index, cm, null) {}
        fun answer(obj: Preset) = movingDay(obj.dimensions, prefs.savedHome()).hall
        type(0, 100f)
        assertEquals(TapeTarget.HALL_TURN_WIDTH, answer(Preset.SOFA_3).missing)
        // A washing machine goes through the narrowest door after the turn: nothing to ask.
        assertTrue(answer(Preset.WASHER).fits)
        // Typing the usual size confirms it. The sofa stands on its end, so the ceiling counts too.
        type(1, 90f)
        assertEquals(TapeTarget.HALL_CEILING, answer(Preset.SOFA_3).missing)
        type(2, 240f)
        assertTrue(answer(Preset.SOFA_3).fits)
        // The turn is into an ordinary room, through its door.
        type(1, 83f)
        assertEquals(false to null, answer(Preset.SOFA_3).let { it.fits to it.missing })
    }

    @Test fun theWorkingCopySurvivesARecreationOfTheActivity() {
        val store = home()
        val typed = link.edited(hall = link.hall!!.copy(widthCm = 85f))
        // Recreated: the copy in memory is gone, the saved query brings the edited check back.
        val restored = restoreEditorState(listOf(typed.query()))
        assertEquals(Hall(85f, 90f, 240f), restored?.hall)
        val taped = store.takeTape(restored, TapeSet.HALL, TapeTarget.HALL_CEILING, 250f)
        assertEquals(Hall(85f, 90f, 250f), taped?.hall)
        assertEquals(Hall(85f, 90f, 250f), store.hall)
    }

    @Test fun aRecreationKeepsSizesAsTypedNotRoundedToTheLink() {
        val store = home()
        // The saved state of the earlier editor used a three-decimal query and a sidecar.
        val typedWidth = 85.0904f
        val typed = link.edited(hall = link.hall!!.copy(widthCm = typedWidth))
        val legacyQuery = typed.query().substringBefore("&exact=")
        assertEquals("o=60x65x185&hall=85.09x90x240", legacyQuery)
        val rounded = SharedCheck.parse(legacyQuery)!!.hall!!.widthCm
        assertEquals(85.09f.toRawBits(), rounded.toRawBits())
        assertNotEquals(typedWidth.toRawBits(), rounded.toRawBits())
        val legacyRestore = restoreEditorState(listOf(legacyQuery, "85.0904;90;240"))!!
        assertEquals(typedWidth.toRawBits(), legacyRestore.hall!!.widthCm.toRawBits())
        val restored = restoreEditorState(listOf(typed.query()))
        assertEquals(typedWidth.toRawBits(), restored!!.hall!!.widthCm.toRawBits())
        val taped = store.takeTape(restored, TapeSet.HALL, TapeTarget.HALL_CEILING, 250f)
        assertEquals(Hall(typedWidth, 90f, 250f), taped?.hall)
        assertEquals(Hall(typedWidth, 90f, 250f), store.hall)
    }

    @Test fun aSecondIntentStartsWithItsOwnLiftWidthEvenAcrossRotation() {
        val url = SharedCheck.LINK_BASE + "#o=80.02x80.02x80.02&lift=80x200x110x140x220"
        fun receive() = (IncomingIntent.parse(Intent.ACTION_VIEW, url) as IncomingIntent.Check).check
        for (rotate in listOf(false, true)) {
            val home = Prefs(MemoryPreferences(), MemoryPreferences())
            val scratch = MemoryPreferences()
            val state = SavedStateHandle()
            var editor = CheckEditorViewModel(home, scratch, state)
            editor.open(receive())
            editor.tapeSpace(TapeSet.LIFT, TapeTarget.DOOR_WIDTH, 80.04f)
            if (rotate) editor = CheckEditorViewModel(home, scratch, state)
            assertTrue(checkLift(editor.shared!!.dims, editor.spacePrefs.lift).fits)
            editor.open(receive())
            for (current in listOf(editor, CheckEditorViewModel(home, scratch, state))) {
                val shown = current.shared!!
                assertEquals(shown.lift, current.spacePrefs.lift)
                assertEquals(-0.02f, checkLift(shown.dims, shown.lift!!).marginCm, 0.00001f)
            }
        }
    }

    @Test fun previousVersionRoundedQueryStillRestoresItsExactSidecar() {
        val query = "o=60x65x185&hall=85.1x90x240"
        fun restore(sizes: String) = restoreEditorState(listOf(query, sizes))!!
        val restored = restore("85.09;90.0;240.0")
        assertEquals(85.09f, restored.hall!!.widthCm, 0f)
        assertEquals(restored.hall, restoreEditorState(listOf(restored.query()))!!.hall)
        assertEquals(85.1f, restore("85.16;90;240").hall!!.widthCm, 0f)
        assertEquals(85.1f, restore("NaN;90;240").hall!!.widthCm, 0f)
        assertEquals(85.1f, restore("85.09;90;-1").hall!!.widthCm, 0f)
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
            val restored = restoreEditorState(listOf(check.query()))!!
            assertEquals("${check.space}", check.space, restored.space)
            assertEquals("${check.space}", listOf(check.door, check.boot, check.hall, check.lift, check.stairs),
                listOf(restored.door, restored.boot, restored.hall, restored.lift, restored.stairs))
        }
    }

    @Test fun olderStatesKeepTheSeatAndLandingOptionsWithPreciseMeasurements() {
        val boot = restoreEditorState(listOf(
            "o=60x65x185&boot=100x80x110x115x70&bootDown=176.1", "100;80;110;115;70;176.09",
        ))
        assertEquals(Boot(100f, 80f, 110f, 115f, 70f, 176.09f), boot?.boot)

        val query = "o=60x65x185&stairs=90x210x10x25x1"
        assertEquals(Stairs(90f, 210f, 10.02f, 25f, true),
            restoreEditorState(listOf(query, "90;210;10.02;25"))?.stairs)
        assertEquals(Stairs(90f, 210f, 10f, 25f, true),
            restoreEditorState(listOf(query, "90;210;9.99;25"))?.stairs)
    }

    @Test fun exactSizesOfAnotherCheckOrUnreadableOnesAreNotTaken() {
        for (invalid in listOf("85;90;240", "90;x;240", "90;90", "70;200")) {
            assertEquals(link.hall, restoreEditorState(listOf(link.query(), invalid))?.hall)
        }
    }

    @Test fun aSpaceThatCannotBeCheckedNeverEntersTheWorkingCopy() {
        // Otherwise the link would not read after a rotation and the shared check would vanish.
        val door = SharedCheck(fridge, Space.DOOR, door = Door(70f, 200f))
        val edited = door.edited(door = Door(0f, 200f))
        assertEquals(door, edited)
        assertEquals(Space.DOOR, restoreEditorState(listOf(edited.query()))?.space)
        val stairs = SharedCheck(fridge, Space.STAIRS, stairs = Stairs.TYPICAL)
        assertEquals(stairs, stairs.edited(stairs = Stairs.TYPICAL.copy(riseCm = 9f)))
    }

    @Test fun closingASharedCheckKeepsItClosedAfterRecreation() {
        val home = Prefs(MemoryPreferences(), MemoryPreferences())
        val scratch = MemoryPreferences()
        val state = SavedStateHandle()
        val editor = CheckEditorViewModel(home, scratch, state)
        editor.open(link)
        editor.tapeSpace(TapeSet.HALL, TapeTarget.HALL_WIDTH, 85.09f)
        assertEquals(85.09f, editor.shared!!.hall!!.widthCm, 0f)
        editor.close()
        assertNull(editor.shared)
        assertNull(CheckEditorViewModel(home, scratch, state).shared)
    }

    @Test fun tapingALinkedPassagePreservesTheOtherEditsAndThePersonalHome() {
        val home = home()
        val original = home.savedHome()
        val editor = CheckEditorViewModel(home, MemoryPreferences(), SavedStateHandle())
        val boot = Boot.ESTATE.copy(lengthCm = 99f)
        editor.open(SharedCheck(fridge, Space.BOOT, boot = boot))
        editor.spacePrefs.setBootField(TapeTarget.BOOT_WIDTH, 101f)
        editor.updateShared(editor.shared!!.edited(boot = editor.spacePrefs.boot))
        editor.tapeSpace(TapeSet.BOOT, TapeTarget.BOOT_HEIGHT, 60f)
        assertEquals(boot.copy(widthCm = 101f, heightCm = 60f), editor.shared?.boot)
        assertEquals(editor.shared?.boot, editor.spacePrefs.boot)

        val lift = Lift.TYPICAL.copy(doorWidthCm = 70f)
        editor.open(SharedCheck(fridge, Space.LIFT, lift = lift))
        editor.tapeSpace(TapeSet.LIFT, TapeTarget.CABIN_DEPTH, 130f)
        editor.tapeSpace(TapeSet.LIFT, TapeTarget.CABIN_WIDTH, 105f)
        assertEquals(lift.copy(cabinDepthCm = 130f, cabinWidthCm = 105f), editor.shared?.lift)
        assertEquals(editor.shared?.lift, editor.spacePrefs.lift)

        val stairs = Stairs.TYPICAL.copy(widthCm = 90f)
        editor.open(SharedCheck(fridge, Space.STAIRS, stairs = stairs))
        editor.spacePrefs.stairs = stairs.copy(riseCm = 17f)
        editor.updateShared(editor.shared!!.edited(stairs = editor.spacePrefs.stairs))
        editor.tapeSpace(TapeSet.STAIRS, TapeTarget.STAIRS_HEADROOM, 195f)
        assertEquals(stairs.copy(riseCm = 17f, headroomCm = 195f), editor.shared?.stairs)
        assertEquals(editor.shared?.stairs, editor.spacePrefs.stairs)
        assertEquals(original, home.savedHome())
    }

    @Test fun tapingTheBootFromAHallwayLinkOnlyChangesTheDraft() {
        val home = home()
        val saved = home.boot
        val editor = CheckEditorViewModel(home, MemoryPreferences(), SavedStateHandle())
        editor.open(link)
        editor.spacePrefs.selectedSpace = Space.BOOT
        assertEquals(saved, editor.spacePrefs.boot)

        editor.tapeSpace(TapeSet.BOOT, TapeTarget.BOOT_LENGTH, 120f)
        assertEquals(saved.copy(lengthCm = 120f), editor.spacePrefs.boot)
        assertEquals(link, editor.shared)
        assertEquals(saved, home.boot)

        editor.close()
        assertEquals(saved, editor.spacePrefs.boot)
    }

    @Test fun withoutASharedCheckTheTapeEditsTheSavedHome() {
        val store = home()
        assertNull(store.takeTape(null, TapeSet.HALL, TapeTarget.HALL_WIDTH, 87f))
        assertEquals(Hall(87f, 92f, 250f), store.hall)
    }

    @Test fun stairsThatCannotBeCheckedAreNotSaved() {
        val store = home()
        val broken = SharedCheck(fridge, Space.STAIRS, stairs = Stairs.TYPICAL.copy(riseCm = 9f))
        store.takeTape(broken, TapeSet.STAIRS, TapeTarget.STAIRS_WIDTH, 65f)
        assertEquals(Stairs.TYPICAL, store.stairs)
    }

    @Test fun theDoorOfADoorLinkFollowsItsEdits() {
        val door = SharedCheck(fridge, Space.DOOR, door = Door(70f, 200f))
        val edited = door.edited(door = Door(72f, 200f))
        assertEquals(Door(72f, 200f), restoreEditorState(listOf(edited.query()))?.door)
        val editor = CheckEditorViewModel(home(), MemoryPreferences(), SavedStateHandle())
        editor.open(edited)
        editor.tapeSpace(TapeSet.DOOR, TapeTarget.DOOR_WIDTH, 80f)
        assertEquals(Door(80f, 200f), editor.shared?.door)
    }
}
