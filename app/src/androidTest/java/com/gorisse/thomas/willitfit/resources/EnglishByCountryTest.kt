package com.gorisse.thomas.willitfit.resources

import android.content.res.Configuration
import androidx.test.platform.app.InstrumentationRegistry
import com.gorisse.thomas.willitfit.R
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Test

/** The words a phone really shows: only Android decides which English folder a country gets. */
class EnglishByCountryTest {
    @Test fun carBootAndLiftOutsideAmericaCarTrunkAndElevatorInAmerica() {
        val app = InstrumentationRegistry.getInstrumentation().targetContext
        val shown = listOf("en-US", "en-CA", "en-GB", "en-AU", "en-NZ", "en-IE", "en-IN", "el-GR").associateWith { tag ->
            val phone = Configuration(app.resources.configuration).apply { setLocale(Locale.forLanguageTag(tag)) }
            app.createConfigurationContext(phone).run { getString(R.string.space_boot) + ", " + getString(R.string.space_lift) }
        }
        val expected = shown.mapValues { (tag, _) ->
            if (tag in listOf("en-US", "en-CA", "el-GR")) "Car trunk, Elevator" else "Car boot, Lift"
        }
        assertEquals(expected, shown)
    }
}
