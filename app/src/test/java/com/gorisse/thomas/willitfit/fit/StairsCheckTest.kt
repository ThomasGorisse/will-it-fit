package com.gorisse.thomas.willitfit.fit

import org.junit.Assert.*
import org.junit.Test

class StairsCheckTest {
    private val sofa = Dimensions(220f, 95f, 85f)
    private val straight = Stairs.TYPICAL.copy(widthCm = 90f)

    @Test fun pitchAndFlightClearance() {
        assertEquals(35.7539f, straight.pitchDeg, 0.001f)
        val narrow = checkStairs(sofa, Stairs.TYPICAL)
        assertFalse(narrow.fits)
        assertEquals(StairsLimit.WIDTH, narrow.limit)
        assertEquals(-5f, narrow.marginCm, 0.001f)
        val wide = checkStairs(sofa, straight)
        assertTrue(wide.fits)
        assertEquals(Carry.ON_ITS_BACK_SIDEWAYS, wide.carry)
        assertEquals(5f, wide.marginCm, 0.001f)
    }

    @Test fun landingUsesHallTurnAndRanksEveryMiss() {
        // At 45 degrees: 2 * 90 * sqrt(2) - 2 * 85 = 84.558 cm.
        val landing = turn(90f, 90f, 85f)
        assertEquals(84.5584f, landing.longestCm, 0.001f)
        assertEquals(-135.4416f, landing.longestCm - sofa.widthCm, 0.001f)
        val verdict = checkStairs(sofa, straight.copy(turn = true))
        assertFalse(verdict.fits)
        // Like checkHall, total deficits rank misses. Standing on its side misses headroom
        // by 57.693 cm and the turn by 10.442 cm, closer than the laid carry's 135.442 cm.
        assertEquals(StairsLimit.HEADROOM, verdict.limit)
        assertEquals(-57.6931f, verdict.marginCm, 0.001f)
        assertEquals(45f, verdict.turnAngleDeg, 0.001f)
        // With more headroom the same long sofa still cannot turn, in any carry.
        val turnOnly = checkStairs(sofa, straight.copy(headroomCm = 300f, turn = true))
        assertFalse(turnOnly.fits)
        assertEquals(StairsLimit.TURN, turnOnly.limit)
        assertEquals(-10.4416f, turnOnly.marginCm, 0.001f)
    }

    @Test fun washerPassesTypicalFlightsAndLandingsAndUprightWins() {
        val washer = Dimensions(60f, 60f, 85f)
        for (unit in LengthUnit.entries) for (turn in listOf(false, true)) {
            val result = checkStairs(washer, Stairs.typicalFor(unit).copy(turn = turn))
            assertTrue(result.fits)
            assertTrue(result.carry.isUpright)
        }
    }

    @Test fun wardrobeMustBeLaidAndTightMeansLessThanTwoCm() {
        val result = checkStairs(Dimensions(100f, 60f, 201f), Stairs.TYPICAL)
        assertTrue(result.fits)
        assertFalse(result.carry.isUpright)
        val tight = checkStairs(Dimensions(60f, 60f, 85f), Stairs.TYPICAL.copy(widthCm = 61f))
        assertTrue(tight.isTight)
    }

    @Test fun inchExampleRoundTripsInWholeInches() {
        val s = Stairs.typicalFor(LengthUnit.INCH)
        assertEquals(listOf("36", "80", "8", "10"), listOf(s.widthCm, s.headroomCm, s.riseCm, s.goingCm).map {
            formatNumber(it, LengthUnit.INCH)
        })
        assertTrue(s.isValid)
    }

    @Test fun invalidInputNeverFitsOrThrows() {
        val bad = listOf(Stairs.TYPICAL.copy(widthCm = Float.NaN), Stairs.TYPICAL.copy(headroomCm = Float.POSITIVE_INFINITY),
            Stairs.TYPICAL.copy(widthCm = 0f), Stairs.TYPICAL.copy(headroomCm = Dimensions.MAX_CM + 1),
            Stairs.TYPICAL.copy(riseCm = 9.9f), Stairs.TYPICAL.copy(riseCm = 30.1f),
            Stairs.TYPICAL.copy(goingCm = 14.9f), Stairs.TYPICAL.copy(goingCm = 40.1f))
        for (s in bad) { assertFalse(s.isValid); assertFalse(checkStairs(sofa, s).fits) }
        assertTrue(Stairs.TYPICAL.copy(riseCm = 10f, goingCm = 15f).isValid)
        assertTrue(Stairs.TYPICAL.copy(riseCm = 30f, goingCm = 40f).isValid)
        assertFalse(checkStairs(Dimensions(Float.NaN, 60f, 85f), straight).fits)
    }
}
