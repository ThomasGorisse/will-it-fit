package com.gorisse.thomas.willitfit.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import com.gorisse.thomas.willitfit.MainActivity
import com.gorisse.thomas.willitfit.R
import com.gorisse.thomas.willitfit.data.Prefs
import com.gorisse.thomas.willitfit.data.Thing
import com.gorisse.thomas.willitfit.fit.*
import com.gorisse.thomas.willitfit.instrumentedTestRule
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class IncomingCheckTest {
    private val compose = createEmptyComposeRule()
    @get:Rule val rules = instrumentedTestRule(compose)

    @Test fun objectLinkReceivedOnHomeKeepsTheNextDoorEditInMyHome() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val prefs = Prefs(context)
        val cube = Dimensions(80f, 80f, 80f)
        prefs.onboardingDone = true
        prefs.referrerRead = true
        prefs.newsOffered = true
        prefs.unit = LengthUnit.CM
        prefs.dimensions = Dimensions(50f, 50f, 50f)
        prefs.door = Door(70f, 200f)
        prefs.myThings = listOf(Thing("Cube", cube))
        prefs.stairsSelected = false
        prefs.liftSelected = false
        prefs.hallway = false
        prefs.carBoot = false
        val launch = Intent(context, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        ActivityScenario.launch<MainActivity>(launch).use { activity ->
            val checkSpaces = compose.onNodeWithText(context.getString(R.string.action_door,
                context.getString(R.string.space_door), context.getString(R.string.space_hall),
                context.getString(R.string.space_stairs), context.getString(R.string.space_lift),
                context.getString(R.string.space_boot)))
            checkSpaces.assertExists()
            activity.onActivity {
                it.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(SharedCheck.LINK_BASE + "#o=80x80x80"),
                    context, MainActivity::class.java))
            }
            compose.waitUntil("the incoming object to replace the home dimensions", 5_000) { prefs.dimensions == cube }
            checkSpaces.performScrollTo().performClick()
            compose.onNode(hasSetTextAction() and hasText(context.getString(R.string.door_width)))
                .performScrollTo().performTextReplacement("90")
            compose.onNodeWithContentDescription(context.getString(R.string.action_back)).performClick()
            compose.onNodeWithContentDescription(context.getString(R.string.home_my_title)).performClick()
            val pass = context.getString(R.string.home_my_pass_yes, context.getString(R.string.space_door),
                formatMargin(10f, LengthUnit.CM))
            compose.waitUntil("My home to show '$pass'", 10_000) {
                compose.onAllNodesWithContentDescription(pass, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
            }
            assertEquals(Door(90f, 200f), Prefs(context).door)
        }
    }

    @Test fun listingShowsABlockFromASingleMeasuredLiftWidth() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val file = context.getSharedPreferences("will_it_fit", Context.MODE_PRIVATE)
        val prefs = Prefs(context)
        prefs.unit = LengthUnit.CM
        prefs.referrerRead = true
        prefs.door = Door(250f, 250f)
        prefs.hall = Hall(250f, 250f, 250f)
        file.edit().putFloat("lift_dw", 65f).remove("lift_dh").remove("lift_cw").remove("lift_cd")
            .remove("lift_ch").remove("stairs_w").apply()
        val listing = Intent(Intent.ACTION_SEND, null, context, MainActivity::class.java)
            .setType("text/plain").putExtra(Intent.EXTRA_TEXT, "Cube 70 x 70 x 70 cm")
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        ActivityScenario.launch<MainActivity>(listing).use {
            val lift = context.getString(R.string.space_lift)
            compose.onNodeWithText(context.getString(R.string.listing_from)).assertExists()
            compose.onNodeWithText(context.getString(R.string.home_my_pass_no, lift, formatMargin(-5f, LengthUnit.CM)))
                .assertExists()
            compose.onNodeWithText(context.getString(R.string.listing_see, lift)).assertExists()
        }
    }

    @Test fun consecutiveIntentsReplaceTheEditedLiftWithAndWithoutRecreation() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val url = SharedCheck.LINK_BASE + "#o=80.02x80.02x80.02&lift=80x200x110x140x220"
        fun opening() = Intent(Intent.ACTION_VIEW, Uri.parse(url), context, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        ActivityScenario.launch<MainActivity>(opening()).use { activity ->
            for (rotate in listOf(false, true)) {
                val width = compose.onNode(hasSetTextAction() and hasText(context.getString(R.string.tape_side_door_width)))
                width.performScrollTo().performTextReplacement("80.04cm")
                compose.onNodeWithText(context.getString(R.string.lift_tight)).assertExists()
                if (rotate) {
                    activity.recreate()
                    compose.onNodeWithText(context.getString(R.string.lift_tight)).assertExists()
                }
                activity.onActivity { it.startActivity(opening()) }
                val blocked = context.getString(R.string.lift_no)
                compose.waitUntil("the new lift intent to show '$blocked' (rotate=$rotate)", 5_000) {
                    compose.onAllNodesWithText(blocked).fetchSemanticsNodes().isNotEmpty()
                }
                if (rotate) {
                    activity.recreate()
                    compose.onNodeWithText(blocked).assertExists()
                }
            }
        }
    }
}
