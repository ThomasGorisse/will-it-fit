package com.gorisse.thomas.willitfit.ui

import android.content.Context
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.UriHandler
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.platform.app.InstrumentationRegistry
import com.gorisse.thomas.willitfit.R
import com.gorisse.thomas.willitfit.data.Prefs
import com.gorisse.thomas.willitfit.fit.*
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

/** Runs in first-launch CI without loading a 3D scene or requiring AR. */
class FindCarTest {
    @get:Rule val compose = createComposeRule()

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
                    BootPresetPicker(chosen.value?.boot ?: prefs.boot, selected = chosen.value, onPick = {
                        prefs.chooseCar(it)
                        picked = it
                        chosen.value = it
                    })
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
        // Target the source button itself, independent of merged row/text semantics.
        compose.onNodeWithTag(sourceTag).assertHasClickAction().performScrollTo().performClick()
        compose.runOnIdle {
            assertEquals(listOf(source.url), opened)
            assertNull(picked)
            assertEquals(BootPreset.CLIO.boot, prefs.boot)
        }
        // Opening a source must leave the search available without choosing the result.
        compose.onNode(hasSetTextAction()).assertIsDisplayed()
        val rowTag = "find_car_row_${car.id}"
        // The title is merged into the clickable row, whose centre can hit its nested
        // source button. Invoke the row's own pick action instead of a centre touch.
        compose.onNodeWithTag(rowTag).assertHasClickAction().assertIsEnabled()
            .performScrollTo().performSemanticsAction(SemanticsActions.OnClick) { it() }
        compose.onNode(hasSetTextAction()).assertDoesNotExist()
        compose.onNodeWithTag(rowTag).assertDoesNotExist()
        compose.onNodeWithText(car.title).assertIsDisplayed().assertHasClickAction()
        compose.runOnIdle {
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
    }
}
