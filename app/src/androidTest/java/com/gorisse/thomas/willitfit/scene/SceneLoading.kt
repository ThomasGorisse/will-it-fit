package com.gorisse.thomas.willitfit.scene

import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.Composable
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.platform.createLifecycleAwareWindowRecomposer
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.junit4.AndroidComposeTestRule

/** SceneView passes withFrameNanos directly to Filament.beginFrame, which expects Android vsync. */
internal fun AndroidComposeTestRule<*, ComponentActivity>.setSceneContentAndAwaitModel(
    content: @Composable () -> Unit,
) {
    val host = activity
    runOnUiThread {
        val recomposer = host.window.decorView.createLifecycleAwareWindowRecomposer(
            coroutineContext = object : MotionDurationScale { override val scaleFactor = 1f },
            lifecycle = host.lifecycle,
        )
        host.setContent(parent = recomposer, content = content)
    }

    val revealed = SemanticsMatcher.keyIsDefined(SceneRevealKey)
    val scenes = onAllNodes(revealed)
    waitUntil("the scene has reported why its cover was removed", 60_000) {
        runOnUiThread { runWithoutImplicitWait { scenes.fetchSemanticsNodes().isNotEmpty() } }
    }
    onNode(revealed).assert(SemanticsMatcher.expectValue(SceneRevealKey, SceneReveal.ModelFrame))
    onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsProperties.ProgressBarRangeInfo)).assertCountEquals(0)
}
