package com.gorisse.thomas.willitfit.fit

import com.gorisse.thomas.willitfit.fit.TapeTracking.PAUSED
import com.gorisse.thomas.willitfit.fit.TapeTracking.STOPPED
import com.gorisse.thomas.willitfit.fit.TapeTracking.TRACKING
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TapeTrackingTest {
    private val first = Any()
    private val second = Any()

    @Test fun aPointFromASessionThatFailedIsForgottenWhenANewOneStarts() {
        // First point set, fatal error, Try again: the new session never sees the old point.
        val retry = tapeDecision(heldIn = first, current = second, camera = TRACKING, points = listOf(TRACKING))
        assertTrue(retry.forget)
        assertFalse(retry.canApply)
        // The session closed and nothing replaced it yet.
        assertTrue(tapeDecision(first, null, PAUSED, listOf(TRACKING, TRACKING)).forget)
    }

    @Test fun aMeasureFromAnotherSessionIsNeverApplied() {
        assertFalse(tapeDecision(first, second, TRACKING, listOf(TRACKING, TRACKING)).canApply)
        assertFalse(tapeDecision(null, null, TRACKING, listOf(TRACKING, TRACKING)).canApply)
    }

    @Test fun theSameSessionKeepsItsPoints() {
        assertFalse(tapeDecision(first, first, TRACKING, listOf(TRACKING)).forget)
        assertFalse(tapeDecision(first, first, PAUSED, listOf(PAUSED, TRACKING)).forget)
        assertFalse(tapeDecision(null, null, PAUSED, emptyList()).forget)
    }

    @Test fun twoTrackedPointsUnderATrackingCameraCanBeApplied() {
        assertTrue(tapeDecision(first, first, TRACKING, listOf(TRACKING, TRACKING)).canApply)
    }

    @Test fun aLostCameraOrPointSuspendsTheMeasureAndTrackingBringsItBack() {
        assertFalse(tapeDecision(first, first, PAUSED, listOf(TRACKING, TRACKING)).canApply)
        assertFalse(tapeDecision(first, first, STOPPED, listOf(TRACKING, TRACKING)).canApply)
        assertFalse(tapeDecision(first, first, TRACKING, listOf(TRACKING, PAUSED)).canApply)
        assertFalse(tapeDecision(first, first, TRACKING, listOf(PAUSED, TRACKING)).canApply)
        assertFalse(tapeDecision(first, first, TRACKING, listOf(TRACKING, STOPPED)).canApply)
        // Suspended, not lost: the points are kept and the same measure is applicable again.
        assertFalse(tapeDecision(first, first, PAUSED, listOf(PAUSED, PAUSED)).forget)
        assertTrue(tapeDecision(first, first, TRACKING, listOf(TRACKING, TRACKING)).canApply)
    }

    @Test fun oneOrThreePointsAreNotAMeasure() {
        assertFalse(tapeDecision(first, first, TRACKING, emptyList()).canApply)
        assertFalse(tapeDecision(first, first, TRACKING, listOf(TRACKING)).canApply)
        assertFalse(tapeDecision(first, first, TRACKING, listOf(TRACKING, TRACKING, TRACKING)).canApply)
    }
}
