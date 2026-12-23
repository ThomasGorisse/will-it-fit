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

    @Test
    fun aPhoneKeepsItsOneFloorTileAndTheLargeRoomIsTiledToItsEdges() {
        assertEquals(1, RoomSize.Phone.floorTiles.size)
        assertEquals(0.95f, RoomSize.Phone.floorTiles.single().x, 0.001f)
        assertEquals(1.5f, RoomSize.Phone.floorTiles.single().z, 0.001f)
        val large = RoomSize.Large
        assertEquals(large.width - 6.5f, large.floorTiles.maxOf { it.x } - large.floorTiles.minOf { it.x }, 0.001f)
        assertEquals(large.depth - 6f, large.floorTiles.maxOf { it.z } - large.floorTiles.minOf { it.z }, 0.001f)
    }
}
