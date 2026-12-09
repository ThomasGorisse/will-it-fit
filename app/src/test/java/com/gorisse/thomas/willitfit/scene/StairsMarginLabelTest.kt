package com.gorisse.thomas.willitfit.scene

import com.gorisse.thomas.willitfit.fit.Dimensions
import com.gorisse.thomas.willitfit.fit.LengthUnit
import com.gorisse.thomas.willitfit.fit.Stairs
import com.gorisse.thomas.willitfit.fit.checkStairs
import org.junit.Assert.assertEquals
import org.junit.Test

class StairsMarginLabelTest {
    @Test fun labelShowsWhetherTheObjectFitsAtEveryMargin() {
        val box = Dimensions(80f, 80f, 80f)
        for (unit in LengthUnit.entries) {
            fun label(gap: Float): String {
                val stairs = Stairs.TYPICAL.copy(widthCm = box.widthCm + unit.toCm(gap))
                return stairsMarginLabel("Width", checkStairs(box, stairs), unit)
            }

            assertEquals("Width ✓ < 0.1 ${unit.symbol}", label(0.01f))
            assertEquals("Width ✗ < 0.1 ${unit.symbol}", label(-0.01f))
            assertEquals("Width ✓ +0 ${unit.symbol}", label(0f))
            assertEquals("Width ✓ +2 ${unit.symbol}", label(2f))
            assertEquals("Width ✗ −2 ${unit.symbol}", label(-2f))
        }
    }
}
