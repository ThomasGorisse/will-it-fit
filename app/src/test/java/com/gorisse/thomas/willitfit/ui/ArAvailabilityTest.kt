package com.gorisse.thomas.willitfit.ui

import com.gorisse.thomas.willitfit.R
import io.github.sceneview.ar.ARCoreAvailability
import org.junit.Assert.*
import org.junit.Test

class ArAvailabilityTest {
    @Test fun onlyAnOfflineCheckFailureMentionsTheConnection() {
        assertTrue(ARCoreAvailability.CheckFailed.offersManualEntry())
        assertTrue(ARCoreAvailability.Unsupported.offersManualEntry())
        assertEquals(R.string.ar_unsupported_detail, arUnavailableDetail(ARCoreAvailability.CheckFailed, false))
        assertEquals(R.string.ar_offline_detail, arUnavailableDetail(ARCoreAvailability.CheckFailed, true))
        assertEquals(R.string.ar_unsupported_detail, arUnavailableDetail(ARCoreAvailability.Unsupported, true))
    }

    @Test fun installationUpdateAndCameraRecoveryStayWithSceneView() {
        assertFalse(ARCoreAvailability.NotInstalled.offersManualEntry())
        assertFalse(ARCoreAvailability.NeedsUpdate.offersManualEntry())
        assertFalse(ARCoreAvailability.SessionFailed.offersManualEntry())
    }
}
