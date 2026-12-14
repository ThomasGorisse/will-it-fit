package com.gorisse.thomas.willitfit.ui

import android.content.Context
import android.content.Intent
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.text.AnnotatedString
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.test.core.app.ActivityScenario
import androidx.test.filters.SdkSuppress
import androidx.test.platform.app.InstrumentationRegistry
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
        }
        fun node(id: Int) = compose.onNodeWithText(context.getString(id))
        fun awaitText(text: String, present: Boolean = true): SemanticsNodeInteraction {
            val condition = if (present) "text '$text' to appear" else "text '$text' to disappear"
            compose.waitUntil(condition, 30_000) {
                compose.mainClock.advanceTimeByFrame()
                compose.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty() == present
            }
            return compose.onNodeWithText(text)
        }
        fun advancePastNewsDelay(activity: ActivityScenario<MainActivity>) {
            // The verdict can appear before Android delivers window focus and clears the IME insets.
            // The news effect starts its 1.2 s delay only once those conditions are met.
            // On the software-GPU emulator, advancing one frame per poll can exhaust the wall-clock
            // budget before that delay has elapsed. Wait for Android, then advance Compose time.
            compose.waitUntil("a focused window with no IME inset", 30_000) {
                var ready = false
                activity.onActivity {
                    val decor = it.window.decorView
                    val ime = ViewCompat.getRootWindowInsets(decor)?.getInsets(WindowInsetsCompat.Type.ime())
                    ready = decor.hasWindowFocus() && ime?.bottom == 0
                }
                ready
            }
            compose.mainClock.advanceTimeBy(2_000)
        }
        fun open() = ActivityScenario.launch<MainActivity>(Intent(context, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        val next = node(R.string.onboarding_next)
        val width = compose.onNode(hasSetTextAction() and hasText(context.getString(R.string.door_width)))
        val personalWidth = "36"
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
            // SetText updates the field through its normal edit callback without opening the keyboard.
            width.performScrollTo().performSemanticsAction(SemanticsActions.SetText) {
                it(AnnotatedString(personalWidth))
            }
            awaitText(exampleText, present = false).assertDoesNotExist()
            node(R.string.door_yes).assertExists()
            advancePastNewsDelay(activity)
            news.assertDoesNotExist()
            activity.recreate()
            awaitText(yesText).assertExists()
            width.assertTextContains(personalWidth)
            node(R.string.result_enter_yours).assertDoesNotExist()
            advancePastNewsDelay(activity)
            news.assertDoesNotExist()
            org.junit.Assert.assertFalse(prefs.newsOffered)
        }
        open().use { activity ->
            val check = context.getString(R.string.action_door, context.getString(R.string.space_door),
                context.getString(R.string.space_hall), context.getString(R.string.space_stairs),
                context.getString(R.string.space_lift), context.getString(R.string.space_boot))
            awaitText(check).performScrollTo().performClick()
            awaitText(yesText).assertExists()
            advancePastNewsDelay(activity)
            news.performScrollTo().assertIsDisplayed()
            compose.runOnIdle { org.junit.Assert.assertTrue(prefs.newsOffered) }
            width.performScrollTo().performClick()
            awaitText(newsText, present = false).assertDoesNotExist()
        }
    }
}
