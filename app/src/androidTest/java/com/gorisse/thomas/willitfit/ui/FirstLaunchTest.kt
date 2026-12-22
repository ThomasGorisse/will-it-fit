package com.gorisse.thomas.willitfit.ui

import android.content.Context
import android.content.Intent
import android.os.ParcelFileDescriptor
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
import com.gorisse.thomas.willitfit.instrumentedTestRule
import org.junit.Rule
import org.junit.Test

class FirstLaunchTest {
    private val compose = createEmptyComposeRule()
    @get:Rule val rules = instrumentedTestRule(compose)

    private fun dumpLines(service: String, vararg keys: String): String = runCatching {
        val automation = InstrumentationRegistry.getInstrumentation().uiAutomation
        val output = automation.executeShellCommand("dumpsys $service")
        ParcelFileDescriptor.AutoCloseInputStream(output).bufferedReader().useLines { lines ->
            lines.map { it.trim() }.filter { line -> keys.any { line.startsWith(it) } }
                .joinToString().ifEmpty { "$service: no matching lines" }
        }
    }.getOrElse { "$service unavailable ($it)" }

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
        fun advancePastNewsDelay(activity: ActivityScenario<MainActivity>, phase: String) {
            // A system dialog can leave the verdict in the semantics tree but take window focus.
            // DoorScreen won't start its 1.2 s delay until focus returns and editing has ended.
            val ime = WindowInsetsCompat.Type.ime()
            var focused = false
            var insets: WindowInsetsCompat? = null
            var lifecycle = "unknown"
            try {
                compose.waitUntil("a focused window with no IME inset", 30_000) {
                    activity.onActivity {
                        val decor = it.window.decorView
                        focused = decor.hasWindowFocus()
                        insets = ViewCompat.getRootWindowInsets(decor)
                        lifecycle = it.lifecycle.currentState.name
                    }
                    focused && insets?.getInsets(ime)?.bottom == 0
                }
            } catch (timeout: ComposeTimeoutException) {
                // Preserve the last failed sample even if focus changes during the shell dumps.
                throw AssertionError(
                    "$phase: ${timeout.message}. lifecycle=$lifecycle, hasWindowFocus=$focused, " +
                        "imeBottom=${insets?.getInsets(ime)?.bottom}, imeVisible=${insets?.isVisible(ime)}, " +
                        dumpLines("window displays", "mCurrentFocus=", "mFocusedApp=") + ", " +
                        dumpLines("input_method", "mInputShown="),
                    timeout,
                )
            }
            compose.onAllNodes(hasSetTextAction() and isFocused()).assertCountEquals(0)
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
            compose.scrollSheetTo(width, "the initial door width").performSemanticsAction(SemanticsActions.SetText) {
                it(AnnotatedString(personalWidth))
            }
            awaitText(exampleText, present = false).assertDoesNotExist()
            node(R.string.door_yes).assertExists()
            advancePastNewsDelay(activity, "first width edit")
            news.assertDoesNotExist()
            activity.recreate()
            awaitText(yesText).assertExists()
            width.assertTextContains(personalWidth)
            node(R.string.result_enter_yours).assertDoesNotExist()
            advancePastNewsDelay(activity, "after recreation")
            news.assertDoesNotExist()
            org.junit.Assert.assertFalse(prefs.newsOffered)
        }
        open().use { activity ->
            val check = context.getString(R.string.action_door, context.getString(R.string.space_door),
                context.getString(R.string.space_hall), context.getString(R.string.space_stairs),
                context.getString(R.string.space_lift), context.getString(R.string.space_boot))
            compose.scrollSheetTo(awaitText(check), "the check action on Home").performClick()
            awaitText(yesText).assertExists()
            advancePastNewsDelay(activity, "second opening")
            compose.scrollSheetTo(news, "the news offer")
            compose.runOnIdle { org.junit.Assert.assertTrue(prefs.newsOffered) }
            compose.scrollSheetTo(width, "the door width after the offer").performClick()
            awaitText(newsText, present = false).assertDoesNotExist()
        }
    }
}
