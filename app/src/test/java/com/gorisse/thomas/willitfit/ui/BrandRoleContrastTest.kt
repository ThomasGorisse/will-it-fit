package com.gorisse.thomas.willitfit.ui

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Cancel
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.unit.dp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** WCAG measurements from the live roles: no copied palette constants or Android renderer. */
class BrandRoleContrastTest {
    @Test fun textAndControlEdgesMeetContrastInBothThemes() {
        listOf(false, true).forEach { dark ->
            val c = WifPalette.forTheme(dark)
            val material = c.toMaterialColorScheme(dark)
            // Defaults cannot leak brand into text buttons, field focus or progress.
            assertNotEquals(c.accent, material.primary)
            assertEquals(c.text, material.primary)
            assertEquals(c.surface, material.onPrimary)
            assertEquals(c.text, material.onPrimaryContainer)
            assertEquals(c.textSecondary, material.tertiary)
            assertEquals(c.inverseSurface, material.inverseSurface)
            assertEquals(c.inverseOnSurface, material.inverseOnSurface)
            val edge = (c.outlineUseful.brush as SolidColor).value
            listOf(c.background, c.surface, c.surfaceHigh).forEach { background ->
                assertContrast(c.text, background, 4.5, "strong text (dark=$dark)")
                assertContrast(c.textSecondary, background, 4.5, "secondary text (dark=$dark)")
                assertContrast(edge, background, 3.0, "secondary control edge (dark=$dark)")
                assertContrast(c.warning, background, 3.0, "attention icon (dark=$dark)")
                assertContrast(c.success, background, 3.0, "success icon (dark=$dark)")
                assertContrast(c.error, background, 4.5, "failure text/icon (dark=$dark)")
            }
            assertContrast(c.onAccent, c.accent, 4.5, "main action text (dark=$dark)")
        }
    }

    @Test fun usefulOutlinesAndTonalBrandContainerMeetContrastInBothThemes() {
        listOf(false, true).forEach { dark ->
            val c = WifPalette.forTheme(dark)
            val material = c.toMaterialColorScheme(dark)
            assertEquals(1.5.dp, c.outlineUseful.width)
            assertEquals(c.borderField, (c.outlineUseful.brush as SolidColor).value)
            assertEquals(1.dp, c.outlineDecorative.width)
            assertEquals(c.borderSubtle, (c.outlineDecorative.brush as SolidColor).value)
            assertEquals(c.borderField, material.outline)
            assertEquals(c.borderSubtle, material.outlineVariant)
            assertEquals(c.surfaceHighest, material.surfaceContainerHighest)
            listOf(c.canvas, c.surface, c.surfaceHigh, c.surfaceHighest).forEach { fill ->
                assertContrast(c.borderField, fill, 3.0, "useful outline on $fill (dark=$dark)")
                assertContrast(c.borderStrong, fill, 4.5, "strong border on $fill (dark=$dark)")
                assertContrast(c.textPrimary, fill, 4.5, "primary text on $fill (dark=$dark)")
                assertContrast(c.textSecondary, fill, 4.5, "secondary text on $fill (dark=$dark)")
                assertContrast(c.textMuted, fill, 4.5, "muted text on $fill (dark=$dark)")
            }
            assertContrast(c.onBrandContainer, c.brandContainer, 4.5, "tonal brand text (dark=$dark)")
            assertContrast(c.textSecondary, c.brandContainer, 4.5, "tonal brand subtitle (dark=$dark)")
            assertContrast(c.accent, c.brandContainer, 3.0, "tonal brand edge (dark=$dark)")
            assertContrast(c.accentOnBg, c.surface, 4.5, "brand link on surface (dark=$dark)")
            assertContrast(c.accentOnBg, c.surfaceHigh, 4.5, "brand link on surfaceHigh (dark=$dark)")
            assertContrast(c.onOkContainer, c.okContainer, 4.5, "published badge text (dark=$dark)")
            assertContrast(c.success, c.surface, 3.0, "published badge edge on surface (dark=$dark)")
            assertContrast(c.onEstContainer, c.estContainer, 4.5, "estimated badge text (dark=$dark)")
            assertContrast(c.estBorder, c.surface, 3.0, "estimated badge edge on surface (dark=$dark)")
            assertContrast(c.estBorder, c.surfaceHigh, 3.0, "estimated badge edge on surfaceHigh (dark=$dark)")
        }
    }

    @Test fun selectionStandsOutFromEverySurfaceAndKeepsItsLabelLegible() {
        for (c in listOf(WifPalette.Light, WifPalette.Dark)) {
            val edge = (c.selectedBorder.brush as SolidColor).value
            assertNotEquals(c.accent, c.inverseSurface)
            for (background in listOf(c.background, c.surface, c.surfaceHigh)) {
                assertContrast(edge, background, 3.0, "selection outline")
                assertContrast(c.navActivePill, background, 3.0, "active segment")
            }
            assertContrast(c.inverseOnSurface, c.inverseSurface, 4.5, "selected text")
            assertContrast(c.inverseOnSurface, c.navActivePill, 4.5, "selected tab")
            assertContrast(c.textSecondary, c.surfaceHigh, 3.0, "unchecked switch")
        }
    }

    @Test fun everyVerdictUsesOneRoleAndOneGlyphRegardlessOfScreen() {
        listOf(WifPalette.Light, WifPalette.Dark).forEach { c ->
            assertEquals(c.success, c.verdictColor(fits = true, tight = false))
            assertEquals(c.warning, c.verdictColor(fits = true, tight = true))
            assertEquals(c.error, c.verdictColor(fits = false, tight = false))
            assertEquals(c.error, c.verdictColor(fits = false, tight = true))
        }
        assertEquals(Icons.Outlined.CheckCircle, fitVerdictIcon(fits = true, tight = false))
        assertEquals(Icons.Outlined.WarningAmber, fitVerdictIcon(fits = true, tight = true))
        assertEquals(Icons.Outlined.Cancel, fitVerdictIcon(fits = false, tight = false))
    }

    @Test fun neutralWaitingAndSuccessRemainLegibleOnWhiteAndBlackCameraFrames() {
        // The AR overlay is deliberately identical in light and dark app themes.
        listOf(Color.Black, Color.White).forEach { camera ->
            listOf(ArOverlay.Scrim, ArOverlay.Card).forEach { fill ->
                val background = fill.compositeOver(camera)
                assertContrast(ArOverlay.Content, background, 4.5, "overlay text")
                assertContrast(ArOverlay.ContentMuted.compositeOver(background), background, 4.5, "overlay muted text")
                assertContrast(ArOverlay.Success, background, 3.0, "surface-found icon")
            }
        }
        assertContrast(WifPalette.Dark.background, ArOverlay.Success, 3.0, "surface-found check ink")
        assertContrast(WifPalette.Dark.background, ArOverlay.Content, 3.0, "tape point / white ring")
        assertContrast(WifPalette.Dark.onAccent, WifPalette.Dark.accent, 4.5, "overlay main action")
    }

    private fun assertContrast(ink: Color, fill: Color, minimum: Double, role: String) {
        val measured = contrast(ink, fill)
        assertTrue("$role: $measured < $minimum", measured >= minimum)
    }

    private fun contrast(a: Color, b: Color): Double {
        fun luminance(c: Color): Double {
            fun linear(v: Float) = v.toDouble().let { if (it <= 0.04045) it / 12.92 else ((it + 0.055) / 1.055).pow(2.4) }
            return 0.2126 * linear(c.red) + 0.7152 * linear(c.green) + 0.0722 * linear(c.blue)
        }
        val x = luminance(a)
        val y = luminance(b)
        return (max(x, y) + 0.05) / (min(x, y) + 0.05)
    }
}
