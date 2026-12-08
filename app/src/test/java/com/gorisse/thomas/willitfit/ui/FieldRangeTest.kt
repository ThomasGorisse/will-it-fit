package com.gorisse.thomas.willitfit.ui

import com.gorisse.thomas.willitfit.fit.LengthUnit
import com.gorisse.thomas.willitfit.fit.Stairs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class FieldRangeTest {
    @Test fun aStepOutsideItsRangeIsNotHandedOn() {
        assertNull(fieldLength("9", LengthUnit.CM, Stairs.RISE_CM))
        assertNull(fieldLength("31", LengthUnit.CM, Stairs.RISE_CM))
        assertNull(fieldLength("45", LengthUnit.CM, Stairs.GOING_CM))
        assertEquals(10f, fieldLength("10", LengthUnit.CM, Stairs.RISE_CM))
        assertEquals(30f, fieldLength("30", LengthUnit.CM, Stairs.RISE_CM))
        assertEquals(40f, fieldLength("40", LengthUnit.CM, Stairs.GOING_CM))
    }

    @Test fun aFieldWithoutItsOwnRangeTakesAnyUsableLength() {
        assertEquals(9f, fieldLength("9", LengthUnit.CM, null))
        assertNull(fieldLength("5000", LengthUnit.CM, null))
        assertNull(fieldLength("", LengthUnit.CM, Stairs.RISE_CM))
    }

    @Test fun theRangeShownIsInTheUnitTypedAndBothEndsAreAccepted() {
        assertEquals("10–30 cm", rangeText(Stairs.RISE_CM, LengthUnit.CM))
        assertEquals("15–40 cm", rangeText(Stairs.GOING_CM, LengthUnit.CM))
        assertEquals("4–11.8 in", rangeText(Stairs.RISE_CM, LengthUnit.INCH))
        assertEquals("6–15.7 in", rangeText(Stairs.GOING_CM, LengthUnit.INCH))
        for (end in listOf("4", "11.8")) assertNotNull(fieldLength(end, LengthUnit.INCH, Stairs.RISE_CM))
        for (end in listOf("6", "15.7")) assertNotNull(fieldLength(end, LengthUnit.INCH, Stairs.GOING_CM))
        // The typical US step, 8 in by 10 in, is inside.
        assertNotNull(fieldLength("8", LengthUnit.INCH, Stairs.RISE_CM))
        assertNotNull(fieldLength("10", LengthUnit.INCH, Stairs.GOING_CM))
    }
}
