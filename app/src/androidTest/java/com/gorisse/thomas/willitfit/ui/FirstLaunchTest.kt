package com.gorisse.thomas.willitfit.ui

import android.content.Context
import android.content.Intent
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.filters.SdkSuppress
import com.gorisse.thomas.willitfit.MainActivity
import com.gorisse.thomas.willitfit.R
import com.gorisse.thomas.willitfit.data.Prefs
import com.gorisse.thomas.willitfit.fit.LengthUnit
import com.gorisse.thomas.willitfit.fit.Preset
import org.junit.Rule
import org.junit.Test

class FirstLaunchTest {
    @get:Rule val compose = createEmptyComposeRule()

    @Test @SdkSuppress(minSdkVersion = 33)
    fun welcomeToPersonalVerdictAndNewsOnNextOpening() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        context.getSharedPreferences("will_it_fit", Context.MODE_PRIVATE).edit().clear().commit()
        val prefs = Prefs(context).apply {
            unit = LengthUnit.INCH
            referrerRead = true
            decideFreshForQa()
        }
        fun node(id: Int) = compose.onNodeWithText(context.getString(id))
        fun awaitText(text: String, present: Boolean = true): SemanticsNodeInteraction {
            // Wall-clock budget: the software-GPU CI emulator can take over 10 s to bring the app back.
            compose.waitUntil(30_000) {
                compose.mainClock.advanceTimeByFrame()
                compose.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty() == present
            }
            return compose.onNodeWithText(text)
        }
        fun open() = ActivityScenario.launch<MainActivity>(Intent(context, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        val next = node(R.string.onboarding_next)
        val width = compose.onNode(hasSetTextAction() and hasText(context.getString(R.string.door_width)))
        val exampleText = context.getString(R.string.result_enter_yours)
        val yesText = context.getString(R.string.door_yes)
        val newsText = context.getString(R.string.news_offer)
        val news = compose.onNodeWithText(newsText)
        open().use { activity ->
            val sofa = node(Preset.DEFAULT.label())
            sofa.performClick().assertIsSelected()
            next.assertIsEnabled().performClick()
            val door = node(R.string.space_door)
            val hall = node(R.string.space_hall)
            door.performClick().assertIsSelected()
            next.assertIsEnabled()
            hall.performClick().assertIsSelected()
            hall.performClick().assertIsNotSelected()
            door.assertIsSelected()
            // The door has a live SceneView. Advance to each UI change independently of its frames.
            compose.mainClock.autoAdvance = false
            next.performClick()
            awaitText(exampleText).assertExists()
            width.performScrollTo().performClick().performTextReplacement("36")
            awaitText(exampleText, present = false).assertDoesNotExist()
            node(R.string.door_yes).assertExists()
            compose.onNode(hasSetTextAction() and hasText(context.getString(R.string.door_height)))
                .performScrollTo().performClick().performImeAction()
            compose.mainClock.advanceTimeBy(2_000)
            news.assertDoesNotExist()
            activity.recreate()
            awaitText(yesText).assertExists()
            node(R.string.result_enter_yours).assertDoesNotExist()
            compose.mainClock.advanceTimeBy(2_000)
            news.assertDoesNotExist()
            org.junit.Assert.assertFalse(prefs.newsOffered)
        }
        open().use {
            val check = context.getString(R.string.action_door, context.getString(R.string.space_door),
                context.getString(R.string.space_hall), context.getString(R.string.space_stairs),
                context.getString(R.string.space_lift), context.getString(R.string.space_boot))
            awaitText(check).performScrollTo().performClick()
            awaitText(yesText).assertExists()
            compose.mainClock.advanceTimeBy(2_000)
            awaitText(newsText).performScrollTo().assertIsDisplayed()
            compose.runOnIdle { org.junit.Assert.assertTrue(prefs.newsOffered) }
            width.performScrollTo().performClick()
            awaitText(newsText, present = false).assertDoesNotExist()
        }
    }
}
