package com.gorisse.thomas.willitfit.ui

import android.content.Intent
import android.net.Uri
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import com.gorisse.thomas.willitfit.MainActivity
import com.gorisse.thomas.willitfit.R
import com.gorisse.thomas.willitfit.fit.SharedCheck
import org.junit.Rule
import org.junit.Test

class IncomingCheckTest {
    @get:Rule val compose = createEmptyComposeRule()

    @Test fun consecutiveIntentsReplaceTheEditedLiftWithAndWithoutRecreation() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val url = SharedCheck.LINK_BASE + "#o=80.02x80.02x80.02&lift=80x200x110x140x220"
        fun opening() = Intent(Intent.ACTION_VIEW, Uri.parse(url), context, MainActivity::class.java)
            .putExtra("qa_premium", "on").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        ActivityScenario.launch<MainActivity>(opening()).use { activity ->
            for (rotate in listOf(false, true)) {
                val width = compose.onNode(hasSetTextAction() and hasText(context.getString(R.string.door_width)))
                width.performScrollTo().performTextReplacement("80.04cm")
                compose.onNodeWithText(context.getString(R.string.lift_tight)).assertExists()
                if (rotate) {
                    activity.recreate()
                    compose.onNodeWithText(context.getString(R.string.lift_tight)).assertExists()
                }
                activity.onActivity { it.startActivity(opening()) }
                compose.onNodeWithText(context.getString(R.string.lift_no)).assertExists()
            }
        }
    }
}
