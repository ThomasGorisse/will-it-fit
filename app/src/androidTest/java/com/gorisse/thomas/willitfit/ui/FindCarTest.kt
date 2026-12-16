package com.gorisse.thomas.willitfit.ui

import android.content.Context
import android.view.ViewGroup
import android.view.inspector.WindowInspector
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.UriHandler
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.descendants
import androidx.test.filters.SdkSuppress
import androidx.test.platform.app.InstrumentationRegistry
import com.gorisse.thomas.willitfit.R
import com.gorisse.thomas.willitfit.data.Prefs
import com.gorisse.thomas.willitfit.fit.*
import com.gorisse.thomas.willitfit.instrumentedTestRule
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

/** Runs in first-launch CI without loading a 3D scene or requiring AR. */
class FindCarTest {
    private val compose = createComposeRule()
    @get:Rule val rules = instrumentedTestRule(compose)

    @SdkSuppress(minSdkVersion = 29)
    @Test fun pickingAPeugeotRemovesTheResultsWindowWithoutAnExitFade() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        var picked: BootCar? = null
        compose.setContent {
            WillItFitTheme {
                BootPresetPicker(BootPreset.CLIO.boot, onEnterMeasurements = {}, onPick = { picked = it })
            }
        }
        compose.onNodeWithText(context.getString(BootPreset.CLIO.label())).performClick()
        compose.onNode(hasSetTextAction()).performTextReplacement("Peugeot 3008 2025")
        val row = compose.onNodeWithTag("find_car_row_peugeot-3008-2024")
        row.assertExists()
        // The semantics disappear at dismissal even when WindowManager still draws
        // the outgoing rows. Inspect the actual dialog window before choosing.
        compose.runOnIdle {
            val dialog = WindowInspector.getGlobalWindowViews().asSequence()
                .filterIsInstance<ViewGroup>().flatMap { it.descendants }
                .filterIsInstance<DialogWindowProvider>().single()
            assertEquals(0, dialog.window.attributes.windowAnimations)
        }
        row.performClick()
        compose.onNode(isDialog()).assertDoesNotExist()
        compose.runOnIdle { assertEquals("peugeot-3008-2024", picked?.id) }
    }

    @Test fun searchPickSaveAndOpenSource() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val store = context.getSharedPreferences("find_car_test", Context.MODE_PRIVATE)
        store.edit().clear().commit()
        val prefs = Prefs(context).openWorkingCopy(store,
            SharedCheck(Dimensions(40f, 40f, 40f), Space.BOOT, boot = BootPreset.CLIO.boot))
        val chosen = mutableStateOf(CarCatalogue.matching(prefs.boot))
        var picked: BootCar? = null
        val opened = mutableListOf<String>()
        compose.setContent {
            WillItFitTheme {
                CompositionLocalProvider(LocalUriHandler provides object : UriHandler {
                    override fun openUri(uri: String) { opened += uri }
                }) {
                    BootPresetPicker(
                        chosen.value?.boot ?: prefs.boot, selected = chosen.value,
                        onEnterMeasurements = { fail("Unexpected manual entry") },
                    ) {
                        prefs.chooseCar(it)
                        picked = it
                        chosen.value = it
                    }
                }
            }
        }
        compose.onNodeWithText(context.getString(BootPreset.CLIO.label())).performClick()
        compose.onNode(hasSetTextAction()).performTextInput("golf 2015")
        val car = CarCatalogue.byId("volkswagen-golf-2012")!!
        compose.onNodeWithText(car.title).assertIsDisplayed()
        // Several generations can match (Golf, Golf Estate): check the mark on the Golf's own row.
        compose.onNode(hasTestTag("find_car_row_${car.id}") and
            hasText(context.getString(R.string.boot_estimated))).assertExists()
        compose.onNodeWithText(CarCatalogue.byId("volkswagen-golf-2019")!!.title).assertDoesNotExist()
        val source = car.sources.first()
        val sourceTag = "car_source:${car.id}:${source.url}"
        compose.onNodeWithTag(sourceTag).assertDoesNotExist()
        compose.onNodeWithContentDescription(context.getString(R.string.boot_catalogue_show_sources, car.title))
            .assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp).performTouchInput { click() }
        compose.onNodeWithTag(sourceTag).assertTextContains(source.name)
        compose.onNodeWithTag(sourceTag).assertHasClickAction().performScrollTo().performClick()
        compose.runOnIdle {
            assertEquals(listOf(source.url), opened)
            assertNull(picked)
            assertEquals(BootPreset.CLIO.boot, prefs.boot)
        }
        // Opening a source must leave the search available without choosing the result.
        compose.onNode(hasSetTextAction()).assertIsDisplayed()
        val rowTag = "find_car_row_${car.id}"
        // A real centre touch must still pick the car with the references expanded.
        compose.onNodeWithTag(rowTag).assertHasClickAction().assertIsEnabled()
            .performScrollTo().performTouchInput { click(center) }
        compose.onNode(hasSetTextAction()).assertDoesNotExist()
        compose.onNodeWithTag(rowTag).assertDoesNotExist()
        compose.onNodeWithText(car.title).assertIsDisplayed().assertHasClickAction()
        compose.runOnIdle {
            assertEquals(listOf(source.url), opened)
            assertEquals(car, picked)
            assertEquals(car.boot, prefs.boot)
            assertEquals(car.id, prefs.bootCarId)
            val reopened = Prefs(store, context.getSharedPreferences("find_car_moving_test", Context.MODE_PRIVATE))
            assertEquals(car.boot, reopened.boot)
            assertEquals(car.id, reopened.bootCarId)
            // Reopen the actual disk store, as an activity/process recreation does.
            assertEquals(car.id, store.getString("boot_car_id", null))
            assertEquals(car.boot.openingWidthCm, store.getFloat("boot_ow", 0f))
            assertEquals(car.boot.heightCm, store.getFloat("boot_h", 0f))
        }
        // The same source action also works after the car has been selected.
        compose.onNodeWithTag(sourceTag).assertHasClickAction().performClick()
        compose.runOnIdle { assertEquals(listOf(source.url, source.url), opened) }

        // The short reference on the 3008 is part of the selection target too.
        compose.onNodeWithText(car.title).performClick()
        compose.onNode(hasSetTextAction()).assertTextContains("golf 2015").performTextReplacement("Peugeot 3008 2025")
        val peugeot = CarCatalogue.byId("peugeot-3008-2024")!!
        compose.onNode(hasText("RiDC") and hasAnyAncestor(hasTestTag("find_car_row_${peugeot.id}")),
            useUnmergedTree = true).performTouchInput { click() }
        compose.runOnIdle {
            assertEquals(peugeot, picked)
            assertEquals(listOf(source.url, source.url), opened)
        }
    }

    @Test fun noResultsKeepTheQueryAndOfferRetryClearAndManualEntry() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        var manual = false
        compose.setContent {
            WillItFitTheme {
                BootPresetPicker(BootPreset.CLIO.boot, onEnterMeasurements = { manual = true },
                    onPick = { fail("Unexpected selection") })
            }
        }
        val picker = compose.onNodeWithText(context.getString(BootPreset.CLIO.label()))
        val search = compose.onNode(hasSetTextAction())
        val retry = compose.onNodeWithText(context.getString(R.string.boot_catalogue_without_year))
        picker.performClick()
        search.performTextReplacement("Golf 1901")
        compose.onNodeWithText(context.getString(R.string.boot_catalogue_empty)).assertIsDisplayed()
        compose.onNodeWithText(context.getString(R.string.boot_catalogue_close)).performClick()
        picker.performClick()
        search.assertTextContains("Golf 1901")
        retry.performScrollTo().performClick()
        search.assertTextContains("Golf")
        compose.onNodeWithTag("find_car_row_${CarCatalogue.search("Golf").first().id}").assertIsDisplayed()
        search.performTextReplacement("no such car")
        retry.assertDoesNotExist()
        compose.onNodeWithText(context.getString(R.string.boot_catalogue_clear)).performScrollTo().performClick()
        search.assertTextContains("")
        compose.onNodeWithTag("find_car_row_${BootPreset.CLIO.id}").assertExists()
        search.performTextReplacement("no such car")
        compose.onNodeWithText(context.getString(R.string.boot_catalogue_manual)).performScrollTo().performClick()
        search.assertDoesNotExist()
        compose.runOnIdle { assertTrue(manual) }
    }
}
