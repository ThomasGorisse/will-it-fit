package com.gorisse.thomas.willitfit.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ComposeTimeoutException
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.filterToOne
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.ComposeTestRule
import androidx.compose.ui.test.onAncestors
import androidx.compose.ui.test.performSemanticsAction

/** The app's screens without their live 3D scene: on CI's software GPU it never lets Compose settle. */
@Composable
internal fun WithoutScene(screen: @Composable () -> Unit) {
    CompositionLocalProvider(LocalInspectionMode provides true) { WillItFitTheme(content = screen) }
}

/**
 * With a paused clock, draw frames until exactly one node matches: a live 3D scene is never idle.
 * [replaced] is what it takes the place of, still in the tree while it fades out.
 */
internal fun ComposeTestRule.await(
    matcher: SemanticsMatcher,
    replaced: SemanticsMatcher? = null,
): SemanticsNodeInteraction {
    fun count(wanted: SemanticsMatcher) = onAllNodes(wanted).fetchSemanticsNodes().size
    try {
        waitUntil("semantics: ${matcher.description}", 30_000) {
            mainClock.advanceTimeByFrame()
            count(matcher) == 1 && (replaced == null || count(replaced) == 0)
        }
    } catch (timeout: ComposeTimeoutException) {
        val screen = onAllNodes(SemanticsMatcher("any node") { true }).fetchSemanticsNodes().flatMap { node ->
            node.config.getOrNull(SemanticsProperties.Text).orEmpty() +
                listOfNotNull(node.config.getOrNull(SemanticsProperties.EditableText))
        }
        throw AssertionError("${matcher.description}: not found once in $screen", timeout)
    }
    return onNode(matcher)
}

internal fun SemanticsNodeInteraction.sheetViewport() =
    onAncestors().filterToOne(SemanticsMatcher.keyIsDefined(SemanticsProperties.VerticalScrollAxisRange))

// performScrollTo retries ScrollBy until the bounds change. With a paused test clock the
// scroll animation never gets a frame. Send one action and drive it under a wall-clock limit.
internal fun ComposeTestRule.scrollSheetTo(
    target: SemanticsNodeInteraction,
    description: String,
): SemanticsNodeInteraction {
    val sheet = target.sheetViewport()
    fun remainingPx(): Int {
        val viewport = sheet.getUnclippedBoundsInRoot()
        val item = target.getUnclippedBoundsInRoot()
        return with(density) {
            when {
                item.top < viewport.top -> (item.top - viewport.top).roundToPx()
                item.bottom > viewport.bottom -> (item.bottom - viewport.bottom).roundToPx()
                else -> 0
            }
        }
    }

    val distance = remainingPx()
    if (distance != 0) {
        sheet.performSemanticsAction(SemanticsActions.ScrollBy) { scroll -> scroll(0f, distance.toFloat()) }
        waitUntil("the sheet to scroll $description fully into view", 30_000) {
            if (!mainClock.autoAdvance) mainClock.advanceTimeBy(64)
            remainingPx() == 0
        }
    }
    return target.assertIsDisplayed()
}
