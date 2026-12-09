package com.gorisse.thomas.willitfit.scene

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.junit4.ComposeContentTestRule

/** Drive the real SceneView with the manual clock while Android attaches and draws the surface. */
internal fun ComposeContentTestRule.awaitSceneCoverRemoval() {
    val cover = onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsProperties.ProgressBarRangeInfo))
    cover.assertCountEquals(1)
    waitUntil("the scene loading cover has disappeared", 60_000) {
        mainClock.advanceTimeByFrame()
        // A normal semantics query waits for Espresso and another Choreographer frame. Doing
        // that on each virtual frame makes the wall timeout depend on the speed of that wait.
        // waitUntil yields to Android between polls so surface and GLB callbacks can run.
        runOnUiThread { runWithoutImplicitWait { cover.fetchSemanticsNodes().isEmpty() } }
    }
    cover.assertCountEquals(0)
}
