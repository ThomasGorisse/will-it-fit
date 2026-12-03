package com.gorisse.thomas.willitfit.ui

import androidx.compose.ui.graphics.Color
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SelectionContrastTest {
    @Test fun inverseSelectionMeetsTextAndEdgeContrastInBothThemes() {
        listOf(false, true).forEach { dark ->
            val c = WifPalette.forTheme(dark)
            val material = c.toMaterialColorScheme(dark)
            assertEquals(c.inverseSurface, material.inverseSurface)
            assertEquals(c.inverseOnSurface, material.inverseOnSurface)
            assertEquals(c.inverseSurface, c.navActivePill)
            assertEquals(c.inverseSurface, c.selectedBorder.brush.let {
                (it as androidx.compose.ui.graphics.SolidColor).value
            })
            listOf(c.background, c.surface, c.surfaceHigh).forEach { unselected ->
                assertTrue("selected edge against $unselected (dark=$dark)", contrast(c.inverseSurface, unselected) >= 3.0)
                assertTrue("unselected text (dark=$dark)", contrast(c.text, unselected) >= 4.5)
                assertTrue("unselected secondary text (dark=$dark)", contrast(c.textSecondary, unselected) >= 4.5)
            }
            assertTrue("selected text / radio / thumb (dark=$dark)", contrast(c.inverseOnSurface, c.inverseSurface) >= 4.5)
            assertTrue("unchecked switch edge (dark=$dark)", contrast(c.textSecondary, c.surfaceHigh) >= 3.0)
        }
    }

    // WCAG relative luminance from the actual sRGB palette, independent of Android rendering.
    private fun contrast(a: Color, b: Color): Double {
        fun luminance(c: Color): Double {
            fun linear(v: Float): Double = v.toDouble().let { if (it <= 0.04045) it / 12.92 else ((it + 0.055) / 1.055).pow(2.4) }
            return 0.2126 * linear(c.red) + 0.7152 * linear(c.green) + 0.0722 * linear(c.blue)
        }
        val x = luminance(a)
        val y = luminance(b)
        return (max(x, y) + 0.05) / (min(x, y) + 0.05)
    }
}
