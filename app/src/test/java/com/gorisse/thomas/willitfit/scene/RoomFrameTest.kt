package com.gorisse.thomas.willitfit.scene

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RoomFrameTest {
    private val sofa = RoomFrame(2.2f, 0.95f, 0.85f, 0.83f)
    private val fridge = RoomFrame(0.6f, 0.65f, 1.85f, 0.75f)

    @Test
    fun aPhoneKeepsItsFraming() = assertEquals(sofa.seen, sofa.seenIn(null), 0f)

    @Test
    fun aNarrowStripStepsBackForAWideSofaButNotForATallFridge() {
        // An unfolded phone leaves 398 of its 830 dp beside the pane: the sofa's ends were cut off.
        val strip = 398f / 830f
        assertTrue(sofa.seenIn(strip) > 1.8f * sofa.seen)
        assertEquals(fridge.seen, fridge.seenIn(strip), 0.05f)
    }

    @Test
    fun aWideTabletStageNeedsNoStepBack() = assertEquals(sofa.seen, sofa.seenIn(860f / 800f), 0f)
}
