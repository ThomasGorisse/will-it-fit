package com.gorisse.thomas.willitfit.ui

import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AdaptiveLayoutTest {
    @Test fun followsWindowWidthThresholds() {
        assertFalse(sceneLayout(412f, 915f).sidePane)
        assertEquals(SceneLayout(0, 0, 28), sceneLayout(599f, 410f))
        assertEquals(SceneLayout(340, 12, 28), sceneLayout(600f, 830f))
        assertEquals(352, sceneLayout(799f, 830f).coveredWidth)
        assertEquals(SceneLayout(368, 16, 28), sceneLayout(800f, 480f))
        assertEquals(SceneLayout(368, 12, 24), sceneLayout(999f, 479f))
        assertEquals(SceneLayout(400, 20, 28), sceneLayout(1000f, 800f))
        assertEquals(420, sceneLayout(1280f, 800f).coveredWidth)
        // A system bar beside the sheet covers the scene too; a phone's bottom sheet covers no width.
        assertEquals(400, sceneLayout(799f, 830f).copy(endInset = 48).coveredWidth)
        assertEquals(0, sceneLayout(412f, 915f).copy(endInset = 48).coveredWidth)
        val fold = sceneLayout(750f, 830f)
        assertTrue(fold.sidePane)
        assertEquals(398.dp, fold.stageWidth(750.dp))
        assertEquals(374.dp, fold.tabsWidth(750.dp))
        assertFalse(fold.showTabIcons(750.dp))
        val tablet = sceneLayout(1280f, 800f)
        assertEquals(860.dp, tablet.stageWidth(1280.dp))
        assertEquals(480.dp, tablet.tabsWidth(1280.dp))
        assertTrue(tablet.showTabIcons(1280.dp))
    }
}
