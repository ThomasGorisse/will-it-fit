package com.gorisse.thomas.willitfit.ui

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.filterToOne
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.ComposeTestRule
import androidx.compose.ui.test.onAncestors
import androidx.compose.ui.test.performSemanticsAction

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
        waitUntil("the sheet to scroll $description fully into view", 10_000) {
            if (!mainClock.autoAdvance) mainClock.advanceTimeBy(64)
            remainingPx() == 0
        }
    }
    return target.assertIsDisplayed()
}
