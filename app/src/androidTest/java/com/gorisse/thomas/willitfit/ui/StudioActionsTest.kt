package com.gorisse.thomas.willitfit.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.UriHandler
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.platform.app.InstrumentationRegistry
import com.gorisse.thomas.willitfit.R
import com.gorisse.thomas.willitfit.fit.LengthUnit
import com.gorisse.thomas.willitfit.instrumentedTestRule
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class StudioActionsTest {
    private val compose = createComposeRule()
    @get:Rule val rules = instrumentedTestRule(compose)

    @Test fun onlyTheEnabledPrimaryActionUsesTheAccent() {
        lateinit var palette: StudioColorScheme
        compose.setContent {
            WillItFitTheme {
                palette = StudioTheme.colors
                Column {
                    StudioPrimaryButton("Continue", onClick = {})
                    StudioPrimaryButton("Wait", onClick = {}, enabled = false)
                    StudioSecondaryButton("Edit", onClick = {})
                    TextAction("Skip", onClick = {})
                }
            }
        }
        compose.waitForIdle()
        assertTrue(compose.onNodeWithText("Continue").containsColor(palette.accent))
        compose.onNodeWithText("Wait").assertIsNotEnabled()
        for (label in listOf("Wait", "Edit", "Skip")) {
            assertFalse(label, compose.onNodeWithText(label).containsColor(palette.accent))
        }
    }

    @Test fun changingUnitsMovesTheNeutralSelectionAndPrivacyOpensThePolicy() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val unit = mutableStateOf(LengthUnit.CM)
        val opened = mutableListOf<String>()
        val browser = object : UriHandler {
            override fun openUri(uri: String) { opened += uri }
        }
        lateinit var palette: StudioColorScheme
        compose.setContent {
            WillItFitTheme {
                palette = StudioTheme.colors
                CompositionLocalProvider(LocalUriHandler provides browser) {
                    SettingsScreen(unit.value, onUnit = { unit.value = it }, onBack = {})
                }
            }
        }
        val cm = compose.onNodeWithText(context.getString(R.string.unit_cm))
        val inch = compose.onNodeWithText(context.getString(R.string.unit_in))
        cm.assertIsSelected()
        inch.assertIsNotSelected().performClick()
        cm.assertIsNotSelected()
        inch.assertIsSelected()
        assertTrue(inch.containsColor(palette.inverseSurface))
        assertFalse(inch.containsColor(palette.accent))
        compose.onNodeWithText(context.getString(R.string.settings_privacy_policy)).performScrollTo().performClick()
        compose.runOnIdle { assertEquals(listOf(PRIVACY_POLICY_URL), opened) }
    }

    private fun SemanticsNodeInteraction.containsColor(color: Color): Boolean {
        val pixels = captureToImage().toPixelMap()
        val expected = color.toArgb()
        return (0 until pixels.height).any { y ->
            (0 until pixels.width).any { x -> pixels[x, y].toArgb() == expected }
        }
    }
}
