package com.gorisse.thomas.willitfit.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.text.AnnotatedString
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import com.gorisse.thomas.willitfit.MainActivity
import com.gorisse.thomas.willitfit.R
import com.gorisse.thomas.willitfit.data.Prefs
import com.gorisse.thomas.willitfit.data.Thing
import com.gorisse.thomas.willitfit.fit.*
import com.gorisse.thomas.willitfit.instrumentedTestRule
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test

class IncomingCheckTest {
    private val compose = createEmptyComposeRule()
    @get:Rule val rules = instrumentedTestRule(compose)

    // Home and the check draw a live 3D scene, which never lets Compose settle on a software GPU.
    @Before fun driveTheClock() { compose.mainClock.autoAdvance = false }

    private fun type(field: SemanticsMatcher, text: String) {
        compose.await(field).performSemanticsAction(SemanticsActions.SetText) { it(AnnotatedString(text)) }
        compose.mainClock.advanceTimeByFrame()
    }

    private fun tap(matcher: SemanticsMatcher) =
        compose.await(matcher and hasClickAction()).performSemanticsAction(SemanticsActions.OnClick)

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
        prefs.selectedSpace = Space.DOOR
        val launch = Intent(context, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        ActivityScenario.launch<MainActivity>(launch).use { activity ->
            val checkSpaces = hasText(context.getString(R.string.action_door,
                context.getString(R.string.space_door), context.getString(R.string.space_hall),
                context.getString(R.string.space_stairs), context.getString(R.string.space_lift),
                context.getString(R.string.space_boot)))
            compose.await(checkSpaces)
            activity.onActivity {
                it.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(SharedCheck.LINK_BASE + "#o=80x80x80"),
                    context, MainActivity::class.java))
            }
            compose.waitUntil("the incoming object to replace the home dimensions", 30_000) {
                compose.mainClock.advanceTimeByFrame()
                prefs.dimensions == cube
            }
            tap(checkSpaces)
            type(hasSetTextAction() and hasText(context.getString(R.string.door_width)), "90")
            tap(hasContentDescription(context.getString(R.string.action_back)))
            tap(hasContentDescription(context.getString(R.string.home_my_title)))
            val pass = context.getString(R.string.home_my_pass_yes, context.getString(R.string.space_door),
                formatMargin(10f, LengthUnit.CM))
            compose.waitUntil("My home to show '$pass'", 30_000) {
                compose.mainClock.advanceTimeByFrame()
                compose.onAllNodesWithContentDescription(pass, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
            }
            assertEquals(Door(90f, 200f), Prefs(context).door)
            // The scenario only follows an activity that still holds the intent it was launched with.
            activity.onActivity { it.intent = launch }
        }
    }

    @Test fun aHomeNobodyMeasuredGivesAnExampleForAListingAndOnMovingDay() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val file = context.getSharedPreferences("will_it_fit", Context.MODE_PRIVATE)
        val prefs = Prefs(context)
        prefs.onboardingDone = true
        prefs.referrerRead = true
        prefs.unit = LengthUnit.CM
        prefs.myThings = emptyList()
        file.edit().apply { file.all.keys.filter { it.startsWith("door_") || it.startsWith("hall_") }.forEach(::remove) }
            .remove("lift_dw").remove("stairs_w").apply()
        val listing = Intent(Intent.ACTION_SEND, null, context, MainActivity::class.java)
            .setType("text/plain").putExtra(Intent.EXTRA_TEXT, "Cube 60 x 60 x 60 cm")
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        val example = hasText(context.getString(R.string.result_example,
            context.getString(R.string.space_door) + ", " + context.getString(R.string.space_hall)))
        ActivityScenario.launch<MainActivity>(listing).use {
            compose.await(hasText(context.getString(R.string.listing_from)))
            compose.await(example)
            compose.await(hasText(context.getString(R.string.listing_gets_in)))
            tap(hasText(context.getString(R.string.listing_keep)))
        }
        ActivityScenario.launch<MainActivity>(Intent(context, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)).use {
            tap(hasContentDescription(context.getString(R.string.home_my_title)))
            compose.await(example)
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
            compose.await(hasText(context.getString(R.string.listing_from)))
            compose.await(hasText(context.getString(R.string.home_my_pass_no, lift, formatMargin(-5f, LengthUnit.CM))))
            compose.await(hasText(context.getString(R.string.listing_see, lift)))
        }
    }

    @Test fun consecutiveIntentsReplaceTheEditedLiftWithAndWithoutRecreation() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val url = SharedCheck.LINK_BASE + "#o=80.02x80.02x80.02&lift=80x200x110x140x220"
        fun opening() = Intent(Intent.ACTION_VIEW, Uri.parse(url), context, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        ActivityScenario.launch<MainActivity>(opening()).use { activity ->
            val tight = hasText(context.getString(R.string.lift_tight))
            val blocked = hasText(context.getString(R.string.lift_no))
            for (rotate in listOf(false, true)) {
                type(hasSetTextAction() and hasText(context.getString(R.string.tape_side_door_width)), "80.04cm")
                compose.await(tight, replaced = blocked)
                if (rotate) {
                    activity.recreate()
                    compose.await(tight, replaced = blocked)
                }
                activity.onActivity { it.startActivity(opening()) }
                compose.await(blocked, replaced = tight)
                if (rotate) {
                    activity.recreate()
                    compose.await(blocked, replaced = tight)
                }
            }
        }
    }
}
