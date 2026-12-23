package com.gorisse.thomas.willitfit.ui

import android.app.LocaleManager
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.os.LocaleList
import android.os.ParcelFileDescriptor
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.text.AnnotatedString
import androidx.test.core.app.ActivityScenario
import androidx.test.filters.SdkSuppress
import androidx.test.platform.app.InstrumentationRegistry
import com.gorisse.thomas.willitfit.MainActivity
import com.gorisse.thomas.willitfit.R
import com.gorisse.thomas.willitfit.data.Prefs
import com.gorisse.thomas.willitfit.data.ReviewState
import com.gorisse.thomas.willitfit.data.Thing
import com.gorisse.thomas.willitfit.fit.*
import com.gorisse.thomas.willitfit.instrumentedTestRule
import org.junit.After
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import java.time.LocalDate

/** Exercise the real navigation and saved instance state without waiting for Filament models. */
@SdkSuppress(minSdkVersion = 33)
class NothingIsLostTest {
    private val compose = createEmptyComposeRule()
    @get:Rule val rules = instrumentedTestRule(compose)
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context = instrumentation.targetContext
    private val localeManager get() = checkNotNull(context.getSystemService(LocaleManager::class.java))
    private val strings: Context get() {
        val locales = localeManager.applicationLocales
        if (locales.isEmpty) return context
        return context.createConfigurationContext(Configuration(context.resources.configuration).apply { setLocales(locales) })
    }
    private val file = context.getSharedPreferences("will_it_fit", Context.MODE_PRIVATE)
    private val dates = context.getSharedPreferences("moving_day", Context.MODE_PRIVATE)
    private val prefs = Prefs(context)
    private val sofa = Dimensions(219.71f, 95.4f, 85.2f, presetId = "sofa3")
    private lateinit var expected: Map<String, *>
    private lateinit var expectedDates: Map<String, *>

    private fun seed() {
        file.edit().clear().commit()
        dates.edit().clear().commit()
        prefs.apply {
            unit = LengthUnit.CM
            dimensions = sofa
            myThings = listOf(Thing("Canapé | 100% 🛋", sofa), Thing("Étagère haute", Dimensions(78.4f, 32.5f, 219.71f)))
            recentSizes = listOf(sofa, Dimensions(78.4f, 32.5f, 219.71f))
            door = Door(79.4f, 203.71f)
            hall = Hall(110.4f, 120.71f, 241.2f)
            stairs = Stairs(94.4f, 209.71f, 18.4f, 27.2f, true)
            lift = Lift(89.4f, 201.71f, 112.4f, 243.71f, 221.2f)
            boot = Boot(108.4f, 80.2f, 101.71f, 104.4f, 79.2f, 239.71f)
            movingDayDate = LocalDate.now().plusDays(30)
            movingDayReminded = movingDayDate
            referrerRead = true
            newsOffered = true
            newsOn = false
            newsSentAt = listOf(1795800000000L, 1795900000000L)
            updatedAt = 1795900000000L
            answers = 9
            review = ReviewState(9, 2, 1795900000000L, 8)
            onboardingDone = true
            onboardingSpaces = setOf("DOOR", "HALL")
            carBoot = false
            hallway = false
            stairsSelected = false
            liftSelected = false
        }
        expected = file.all
        expectedDates = dates.all
        compose.mainClock.autoAdvance = false
    }

    @After fun clearTestData() {
        file.edit().clear().commit()
        dates.edit().clear().commit()
    }

    private fun open() = ActivityScenario.launch<MainActivity>(
        Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
    )

    private fun frame() = compose.mainClock.advanceTimeByFrame()

    private fun await(matcher: SemanticsMatcher): SemanticsNodeInteraction {
        compose.waitUntil("semantics: $matcher", 15_000) {
            frame()
            compose.onAllNodes(matcher).fetchSemanticsNodes().size == 1
        }
        return compose.onNode(matcher)
    }

    private fun selectSpace(space: Space) {
        expected = expected + mapOf(
            "car_boot" to (space == Space.BOOT), "hallway" to (space == Space.HALL),
            "stairs_selected" to (space == Space.STAIRS), "lift_selected" to (space == Space.LIFT),
        )
        tab(space).performSemanticsAction(SemanticsActions.OnClick)
        await(tabMatcher(space) and isSelected())
        compose.mainClock.advanceTimeBy(320) // let the outgoing verdict finish its transition
    }

    private fun tabMatcher(space: Space) = hasText(strings.getString(space.label())) and
        hasAnyAncestor(hasTestTag("answer_tabs"))

    private fun tab(space: Space) = await(tabMatcher(space))

    private fun assertSaved() {
        // onStart records the latest opening by design. All other keys (including absent keys)
        // must agree bit for bit with the seed and with the edits this test actually made.
        assertEquals(expected - "last_open_at", file.all - "last_open_at")
        assertEquals(expectedDates, dates.all)
        assertEquals(sofa, Prefs(context).dimensions)
    }

    private fun openPersonalCheck() {
        val label = strings.getString(R.string.action_door,
            strings.getString(R.string.space_door), strings.getString(R.string.space_hall),
            strings.getString(R.string.space_stairs), strings.getString(R.string.space_lift),
            strings.getString(R.string.space_boot))
        await(hasText(label) and hasClickAction()).performSemanticsAction(SemanticsActions.OnClick)
        await(hasTestTag("answer_verdict"))
    }

    private fun doorWidth() = await(hasSetTextAction() and hasText(strings.getString(R.string.door_width)))

    private fun typeWidth(text: String) {
        doorWidth().performSemanticsAction(SemanticsActions.SetText) { it(AnnotatedString(text)) }
        frame()
    }

    private fun takeLegsOff() {
        typeWidth("78")
        expected = expected + ("door_w" to 78f)
        await(hasTestTag("legs_off")).performSemanticsAction(SemanticsActions.OnClick)
        val higher = await(hasContentDescription(strings.getString(R.string.legs_higher)))
        higher.performSemanticsAction(SemanticsActions.OnClick)
        frame()
        assertDoor()
    }

    private fun assertDoor(unit: LengthUnit = LengthUnit.CM) {
        await(tabMatcher(Space.DOOR) and isSelected()).assertIsSelected()
        val width = formatFieldNumber(78f, unit)
        val localizedWidth = width.withDecimalSeparator(strings.resources.configuration.locales[0])
        doorWidth().assert(hasText(width) or hasText(localizedWidth))
        await(hasText("${formatNumber(13f, unit)} ${unit.symbol}"))
        await(hasTestTag("answer_verdict") and hasText(strings.getString(R.string.legs_yes)))
        assertSaved()
    }

    @Test fun allFivePassagesKeepTheirVerdictAndLegsAcrossActivityRecreation() {
        seed()
        open().use { activity ->
            openPersonalCheck()
            takeLegsOff()
            for (space in listOf(Space.DOOR, Space.HALL, Space.STAIRS, Space.LIFT, Space.BOOT)) {
                if (space != Space.DOOR) selectSpace(space)
                compose.mainClock.advanceTimeBy(320)
                val verdict = await(hasTestTag("answer_verdict")).fetchSemanticsNode().config[SemanticsProperties.Text]
                assertTrue(verdict.isNotEmpty())
                assertSaved()
                activity.recreate()
                await(tabMatcher(space) and isSelected()).assertIsSelected()
                await(hasText("13 cm"))
                assertEquals(verdict,
                    await(hasTestTag("answer_verdict")).fetchSemanticsNode().config[SemanticsProperties.Text])
                assertSaved()
            }
            selectSpace(Space.DOOR)
            assertDoor()
            // An empty or half-typed invalid field must not replace the committed measurement.
            for (invalid in listOf("", "0", ".")) {
                typeWidth(invalid)
                doorWidth().assert(SemanticsMatcher.keyIsDefined(SemanticsProperties.Error))
                await(hasText(strings.getString(R.string.door_enter)))
                assertSaved()
            }
            activity.recreate()
            doorWidth().assert(hasText(".") or hasText(".".withDecimalSeparator(strings.resources.configuration.locales[0])))
                .assert(SemanticsMatcher.keyIsDefined(SemanticsProperties.Error))
            await(hasText(strings.getString(R.string.door_enter)))
            assertSaved()
            typeWidth("78")
            assertDoor()
        }
    }

    private fun shell(command: String): String =
        ParcelFileDescriptor.AutoCloseInputStream(instrumentation.uiAutomation.executeShellCommand(command))
            .bufferedReader().use { it.readText() }

    private fun awaitConfig(activity: ActivityScenario<MainActivity>, condition: String, matches: (Configuration) -> Boolean) {
        compose.waitUntil(condition, 20_000) {
            frame()
            var ready = false
            activity.onActivity { ready = matches(it.resources.configuration) }
            ready
        }
    }

    @Test fun foldedWindowRotationLocaleAndSettingsKeepThePersonalCheck() {
        seed()
        val manager = localeManager
        val oldLocales = manager.applicationLocales
        val oldOverride = Regex("Override size: (\\d+x\\d+)").find(shell("wm size"))?.groupValues?.get(1)
        val oldRotation = shell("wm user-rotation").trim()
        try {
            open().use { activity ->
                openPersonalCheck()
                takeLegsOff()
                // An unfolded window crosses the 600dp boundary. The phone orientation lock
                // is released there, so exercise rotation only after crossing that boundary.
                val density = context.resources.displayMetrics.density
                val width = (720 * density).toInt()
                val height = (900 * density).toInt()
                shell("wm size ${width}x${height}")
                awaitConfig(activity, "unfolded window") { it.smallestScreenWidthDp >= 600 }
                assertDoor()
                shell("wm user-rotation lock 1")
                awaitConfig(activity, "landscape window") { it.orientation == Configuration.ORIENTATION_LANDSCAPE }
                assertDoor()
                shell("wm size ${oldOverride ?: "reset"}")
                awaitConfig(activity, "folded window") { it.smallestScreenWidthDp < 600 }
                assertDoor()

                val language = if (strings.resources.configuration.locales[0].language == "fr") "en" else "fr"
                activity.onActivity { manager.applicationLocales = LocaleList.forLanguageTags(language) }
                awaitConfig(activity, "new app language") { it.locales[0].language == language }
                assertDoor()

                for (unit in listOf(LengthUnit.INCH, LengthUnit.CM)) {
                    await(hasContentDescription(strings.getString(R.string.action_back)))
                        .performSemanticsAction(SemanticsActions.OnClick)
                    await(hasContentDescription(strings.getString(R.string.settings_title)))
                        .performSemanticsAction(SemanticsActions.OnClick)
                    // Leaving a viewed verdict counts an answer, and records the same first recent size.
                    val previousAnswers = expected.getValue("answers") as Int
                    assertTrue(prefs.answers in previousAnswers..previousAnswers + 1)
                    expected = expected + ("answers" to prefs.answers)
                    val label = if (unit == LengthUnit.INCH) R.string.unit_in else R.string.unit_cm
                    await(hasText(strings.getString(label)) and hasClickAction()).performSemanticsAction(SemanticsActions.OnClick)
                    expected = expected + ("unit" to unit.name)
                    await(hasText(strings.getString(label)) and isSelected())
                    assertSaved()
                    await(hasContentDescription(strings.getString(R.string.action_back)))
                        .performSemanticsAction(SemanticsActions.OnClick)
                    openPersonalCheck()
                    assertDoor(unit)
                }
            }
        } finally {
            shell("wm size ${oldOverride ?: "reset"}")
            val rotation = oldRotation.takeIf { it == "free" || Regex("lock [0-3]").matches(it) } ?: "free"
            shell("wm user-rotation $rotation")
            instrumentation.runOnMainSync { manager.applicationLocales = oldLocales }
        }
    }
}
