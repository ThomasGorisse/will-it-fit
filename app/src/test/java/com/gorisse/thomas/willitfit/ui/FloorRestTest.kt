package com.gorisse.thomas.willitfit.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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
