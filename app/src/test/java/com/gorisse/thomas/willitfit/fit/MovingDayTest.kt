package com.gorisse.thomas.willitfit.fit

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MovingDayTest {
    @Test fun onlyMeasuredLiftCountsForGettingInAndOrdering() {
        val obj = Dimensions(60f, 60f, 85f)
        val measured = home.copy(lift = Lift(50f, 200f, 100f, 125f, 210f))
        val unmeasured = movingDay(obj, home)
        val blocked = movingDay(obj, measured)
        assertTrue(unmeasured.getsIn)
        assertEquals(null, unmeasured.lift)
        assertFalse(blocked.getsIn)
        assertEquals(listOf("blocked", "clear"), orderMovingDay(listOf("clear" to unmeasured, "blocked" to blocked), false).map { it.first })
        val tight = unmeasured.copy(lift = Pass(true, true, 1f))
        assertEquals(listOf("tight", "clear"), orderMovingDay(listOf("clear" to unmeasured, "tight" to tight), false).map { it.first })
    }

    private val home = Home(Door(80f, 204f), Hall(90f, 90f, 240f), Boot.ESTATE)

    @Test fun eachSpaceGetsTheAnswerOfItsOwnCheck() {
        val sofa = Dimensions(220f, 95f, 85f)
        val row = movingDay(sofa, home)
        assertEquals(checkDoor(sofa, home.door).fits, row.door.fits)
        assertEquals(checkHall(sofa, home.hall).marginCm, row.hall.marginCm, 0.001f)
        assertEquals(checkCarBoot(sofa, home.boot).fits, row.boot.fits)
    }

    @Test fun foldedSeatsGiveTheSameAnswerAsTheBootScreen() {
        val boot = BootPreset.ESTATE.boot
        val obj = Dimensions(160f, 40f, 50f)
        assertFalse(checkBoot(obj, boot).fits)
        val expected = checkCarBoot(obj, boot)
        val pass = movingDay(obj, home.copy(boot = boot)).boot
        assertTrue(expected.fits)
        assertEquals(expected.fits, pass.fits)
        assertEquals(expected.isTight, pass.isTight)
        assertEquals(expected.marginCm, pass.marginCm, 0.001f)
        assertTrue(pass.rearSeatsDown)
        assertFalse(movingDay(Dimensions(40f, 30f, 20f), home.copy(boot = boot)).boot.rearSeatsDown)
    }

    @Test fun aWasherGetsInAndIntoTheCar() {
        val row = movingDay(Dimensions(60f, 60f, 85f), home)
        assertTrue(row.getsIn)
        assertTrue(row.boot.fits)
    }

    @Test fun aWardrobeTallerThanTheCeilingDoesNotGetIn() {
        val row = movingDay(Dimensions(100f, 250f, 260f), home)
        assertFalse(row.getsIn)
    }

    @Test fun blockedThenTightThenTheRestKeepInsertionOrderWithinEachGroup() {
        val clear = Pass(true, false, 4f)
        val tight = Pass(true, true, 1f)
        val blocked = Pass(false, false, -12f)
        val rows = listOf(
            "Clear first" to MovingDayRow(clear, clear, clear),
            "Tight car" to MovingDayRow(clear, clear, tight),
            "Blocked turn" to MovingDayRow(clear, blocked, tight),
            "Car only blocked" to MovingDayRow(clear, clear, blocked),
            "Blocked door" to MovingDayRow(blocked, clear, clear),
            "Tight door" to MovingDayRow(tight, clear, clear),
            "Tight turn" to MovingDayRow(clear, tight, clear),
        )
        assertEquals(
            listOf("Blocked turn", "Blocked door", "Tight car", "Tight door", "Tight turn", "Clear first", "Car only blocked"),
            orderMovingDay(rows, bootTyped = true).map { it.first },
        )
        assertEquals(
            listOf("Blocked turn", "Blocked door", "Tight door", "Tight turn", "Clear first", "Tight car", "Car only blocked"),
            orderMovingDay(rows, bootTyped = false).map { it.first },
        )
        assertEquals(emptyList<Pair<String, MovingDayRow>>(), orderMovingDay<String>(emptyList(), bootTyped = false))
    }

    @Test fun onlyMeasuredStairsCountAndTheirOwnCheckDeterminesTheResult() {
        val obj = Dimensions(60f, 60f, 85f)
        val unmeasured = movingDay(obj, home)
        assertEquals(null, unmeasured.stairs)
        val stairs = Stairs.TYPICAL.copy(widthCm = 50f)
        val blocked = movingDay(obj, home.copy(stairs = stairs))
        assertFalse(blocked.getsIn)
        assertEquals(checkStairs(obj, stairs).marginCm, blocked.stairs!!.marginCm, 0.001f)
        val tight = unmeasured.copy(stairs = Pass(true, true, 1f))
        assertEquals(listOf("blocked", "tight", "clear"), orderMovingDay(
            listOf("clear" to unmeasured, "tight" to tight, "blocked" to blocked), false).map { it.first })
    }

}
