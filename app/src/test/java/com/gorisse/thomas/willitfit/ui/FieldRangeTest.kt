package com.gorisse.thomas.willitfit.ui

import com.gorisse.thomas.willitfit.fit.BootPreset
import com.gorisse.thomas.willitfit.fit.LengthUnit
import com.gorisse.thomas.willitfit.fit.Stairs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.assertFalse
import com.gorisse.thomas.willitfit.fit.Door
import com.gorisse.thomas.willitfit.fit.Dimensions
import com.gorisse.thomas.willitfit.fit.TapeTarget
import com.gorisse.thomas.willitfit.fit.withTape
import com.gorisse.thomas.willitfit.fit.checkCarBoot
import com.gorisse.thomas.willitfit.fit.checkDoor
import com.gorisse.thomas.willitfit.fit.formatFieldNumber
import com.gorisse.thomas.willitfit.fit.parseUsableLength
import com.gorisse.thomas.willitfit.resources.readStrings
import com.gorisse.thomas.willitfit.resources.resourceRoot
import org.junit.Test

class FieldRangeTest {
    @Test fun columnsFollowAvailableWidthAndFontScale() {
        // Pixel 4a with the sheet gutters removed.
        assertEquals(3, fieldColumns(361f, 1f))
        assertEquals(2, fieldColumns(361f, 1.3f))
        assertEquals(1, fieldColumns(361f, 2f))
        assertEquals(2, fieldColumns(288f, 1f))
        assertEquals(3, fieldColumns(520f, 1.3f))
    }

    @Test fun longestFrenchAndGermanBootLabelsNeedTwoColumnsAtNormalScale() {
        // java.awt is not on the Android unit-test classpath: estimate an average sans-serif
        // glyph at 0.55 em, at the same floor as the Compose label (1 sp = 1 dp at scale 1).
        fun width(label: String) = label.length * MIN_FIELD_LABEL_SP * 0.55f
        for (locale in listOf("fr", "de")) {
            val strings = readStrings(resourceRoot().resolve("values-$locale"))
            val names = listOf("boot_length", "boot_width", "boot_height").map(strings::getValue)
            val labels = names.flatMap { name ->
                listOf(
                    "$name [2] · ${strings.getValue("boot_estimated")}",
                    "$name · ${strings.getValue("boot_unverified")}",
                    "$name · ${strings.getValue("boot_yours")}",
                )
            }
            val widest = labels.maxBy(::width)
            assertEquals(widest, 2, fieldColumns(361f, 1f, width(widest)))
            assertEquals(locale, 3, fieldColumns(361f, 1f, names.maxOf(::width)))
        }
    }

    @Test fun catalogueFieldsKeepTenthsAndRoundToAtMostHundredths() {
        fun display(cm: Float) = formatFieldNumber(cm, LengthUnit.CM)
        val boot = BootPreset.PEUGEOT_3008.boot
        assertEquals("82.8", display(boot.openingHeightCm))
        assertEquals("92.5", display(boot.lengthCm))
        assertEquals("105", display(boot.widthCm))
        assertEquals("128.52", display(BootPreset.F150.boot.widthCm))
        // A 92.6 cm square needs the seats down. Rounding the floor to 93 would say otherwise.
        val item = Dimensions(92.6f, 92.6f, 60f)
        assertTrue(checkCarBoot(item, boot).rearSeatsDown)
        assertFalse(checkCarBoot(item, boot.copy(lengthCm = 93f)).rearSeatsDown)
        assertEquals(boot.lengthCm, fieldLength(display(boot.lengthCm), LengthUnit.CM, null))
    }

    @Test fun untouchedFieldsValidateTheStoredCentimetresEvenWhenTheDisplayRounds() {
        for ((cm, unit) in listOf(
            BootPreset.F150.boot.widthCm to LengthUnit.CM,
            BootPreset.ESTATE.boot.lengthCm to LengthUnit.INCH,
        )) {
            val exact = cm..cm
            val display = formatFieldNumber(cm, unit)
            assertTrue(validField(null, cm, unit, exact))
            assertFalse(validField(display, cm, unit, exact))
            val rounded = fieldLength(display, unit, null)!!
            assertFalse(validField(null, cm, unit, rounded..rounded))
            assertEquals(cm, fieldLength(formatFieldNumber(cm, unit, exact), unit, exact))
        }
    }

    @Test fun foldedLengthRoundsInwardWhenNoFloatInchesRepresentTheMinimum() {
        val minimum = 86.6f
        val range = minimum..Dimensions.MAX_CM
        val text = formatFieldNumber(minimum, LengthUnit.INCH, range)
        assertEquals(Math.nextUp(minimum), fieldLength(text, LengthUnit.INCH, range))
    }

    @Test fun aStepOutsideItsRangeIsNotHandedOn() {
        assertNull(fieldLength("9", LengthUnit.CM, Stairs.RISE_CM))
        assertNull(fieldLength("31", LengthUnit.CM, Stairs.RISE_CM))
        assertNull(fieldLength("45", LengthUnit.CM, Stairs.GOING_CM))
        assertEquals(10f, fieldLength("10", LengthUnit.CM, Stairs.RISE_CM))
        assertEquals(30f, fieldLength("30", LengthUnit.CM, Stairs.RISE_CM))
        assertEquals(40f, fieldLength("40", LengthUnit.CM, Stairs.GOING_CM))
    }

    @Test fun stairLimitsRemainValidInTheFieldsAfterUnitChangeAndRecreation() {
        for ((range, cm) in listOf(Stairs.RISE_CM to 10f, Stairs.GOING_CM to 15f,
            Stairs.RISE_CM to 30f, Stairs.GOING_CM to 40f)) {
            for (unit in listOf(LengthUnit.CM, LengthUnit.INCH, LengthUnit.INCH)) {
                assertTrue(validField(null, cm, unit, range))
                val display = formatFieldNumber(cm, unit, range)
                assertNotNull(display, fieldLength(display, unit, range))
            }
        }
        // At a limit the text keeps the exact stored measurement, not a value next to it.
        assertEquals(40f, fieldLength(formatFieldNumber(40f, LengthUnit.INCH, Stairs.GOING_CM), LengthUnit.INCH, Stairs.GOING_CM))
        assertFalse(validField("3.9", 10f, LengthUnit.INCH, Stairs.RISE_CM))
        assertFalse(validField("5.9", 15f, LengthUnit.INCH, Stairs.GOING_CM))
    }

    @Test fun tapedWidthReplacesItsDraftWhileAnotherInvalidFieldSurvives() {
        val unit = LengthUnit.CM
        val width = FieldDraft("80,4", 80.4f, unit, 0)
        val height = FieldDraft("0", 200f, unit, 0)
        val door = Door(80.4f, 200f).withTape(TapeTarget.DOOR_WIDTH, 79.6f)
        assertEquals("80.4", formatFieldNumber(width.cm!!, unit))
        assertEquals("79.6", formatFieldNumber(door.widthCm, unit))
        assertEquals("80,4", width.forField(80.4f, unit, 0))
        assertNull(width.forField(door.widthCm, unit, 0))
        assertNull(width.forField(80.4f, unit, 1))
        assertNull(width.forField(door.widthCm, unit, 1))
        assertEquals(-0.4f, checkDoor(Dimensions(80f, 80f, 80f), door).marginCm, 0.00001f)
        assertEquals("0", height.forField(door.heightCm, unit, 0))
        assertFalse(validField(height.text, door.heightCm, unit, null))
        assertNull(height.forField(200f, unit, 1))
    }

    @Test fun aFieldWithoutItsOwnRangeTakesAnyUsableLength() {
        val minimum = formatFieldNumber(Dimensions.MIN_CM, LengthUnit.INCH)
        assertEquals("0.4", minimum)
        assertNotNull(parseUsableLength(minimum, LengthUnit.INCH))
        assertEquals("393.7", formatFieldNumber(Dimensions.MAX_CM, LengthUnit.INCH))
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
