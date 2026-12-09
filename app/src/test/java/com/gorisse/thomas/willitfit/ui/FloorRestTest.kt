package com.gorisse.thomas.willitfit.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FloorRestTest {
    @Test fun onTheFloorItStays() {
        assertEquals(0f, FloorRest.drop(floorY = -1.30f, placedY = -1.30f), 0f)
        assertEquals("the plane's jitter", 0f, FloorRest.drop(-1.30f, -1.27f), 0f)
    }

    @Test fun onABedItGoesDownToTheFloor() {
        // The washer of 29/11: a bed 0.55 m over the tiles.
        assertEquals(-0.55f, FloorRest.drop(floorY = -1.30f, placedY = -0.75f), 1e-5f)
    }

    @Test fun keepingTheTableWinsWhenALowerFloorAppears() {
        val tableY = -0.6f
        assertEquals(0f, FloorRest.drop(null, tableY, keptY = tableY), 0f)
        assertEquals(0f, FloorRest.drop(-1.3f, tableY, keptY = tableY), 0f)
        // Even a refined anchor keeps the visible base at the height the person chose.
        val refinedY = -0.58f
        assertEquals(tableY, refinedY + FloorRest.drop(-1.3f, refinedY, keptY = tableY), 1e-5f)
    }

    @Test fun replacingTheObjectReleasesTheKeptHeight() {
        val tableY = -0.6f
        assertEquals(-0.7f, FloorRest.drop(-1.3f, tableY, keptY = null), 1e-5f)
        assertEquals(0f, FloorRest.drop(-1.3f, -1.3f, keptY = null), 0f)
    }

    @Test fun anExplicitMoveReleasesTheKeptHeightSoTheObjectCanRestOnTheFloor() {
        val tableY = -0.6f
        assertEquals(tableY, FloorRest.keptHeight(tableY, moved = false)!!, 0f)
        // Both a drag and an accessibility anchor replacement take the moved path.
        val released = FloorRest.keptHeight(tableY, moved = true)
        assertNull(released)
        assertEquals(0f, FloorRest.drop(-1.3f, -1.3f, released), 0f)
        assertEquals(-0.7f, FloorRest.drop(-1.3f, tableY, released), 1e-5f)
        assertNull(FloorRest.keptHeight(null, moved = false))
    }

    @Test fun noFloorYetNoDrop() {
        assertEquals(0f, FloorRest.drop(floorY = null, placedY = -0.75f), 0f)
    }

    @Test fun aPhoneCloseOverTheOnlyPlaneIsOverABed() {
        // Sitting on the bed: the bed is the lowest plane, the phone 0.5 m above it.
        assertTrue(FloorRest.looksRaised(floorY = -0.75f, cameraY = -0.25f, placedY = -0.75f))
    }

    @Test fun standingOverTheFloorIsTheFloor() {
        assertFalse(FloorRest.looksRaised(floorY = -1.30f, cameraY = 0f, placedY = -1.30f))
        assertFalse("no camera yet", FloorRest.looksRaised(-1.30f, null, -1.30f))
    }

    @Test fun onceDroppedNothingToAsk() {
        assertFalse(FloorRest.looksRaised(floorY = -1.30f, cameraY = -0.25f, placedY = -0.75f))
    }
}
