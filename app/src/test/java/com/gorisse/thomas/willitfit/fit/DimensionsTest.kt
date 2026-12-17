package com.gorisse.thomas.willitfit.fit

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Locale

class DimensionsTest {
    @Test fun fieldsKeepShortTypedNumbersAndRoundLongerMeasurements() {
        for ((text, unit) in listOf("13.5" to LengthUnit.INCH, "34.29" to LengthUnit.CM, "30.75" to LengthUnit.INCH)) {
            assertEquals(text, formatFieldNumber(parseUsableLength(text, unit)!!, unit))
        }
        assertEquals("50.6", formatFieldNumber(128.524f, LengthUnit.INCH))
        assertEquals("41.54", formatFieldNumber(BootPreset.ESTATE.boot.lengthCm, LengthUnit.INCH))
        assertEquals("79.61", formatFieldNumber(79.61234f, LengthUnit.CM))
    }

    @Test fun bootCentimetreFieldsShowTheWholeStoredMeasurement() {
        // Boot fields pass preserveCm: retyping what they show must keep an exact fit.
        for (cm in listOf(77.504f, 128.524f, 79.61234f, 100f)) {
            val shown = formatMeasurementNumber(cm, LengthUnit.CM)
            assertEquals(cm, parseUsableLength(shown, LengthUnit.CM)!!, 0f)
        }
        assertEquals("77.504", formatMeasurementNumber(77.504f, LengthUnit.CM))
        assertEquals("100", formatMeasurementNumber(100f, LengthUnit.CM))
    }

    @Test fun readingBackPhotoDimensionsPreservesAMissAnExactFitAndATightFit() {
        val boot = Boot(100f, 77.5f, 110f, 100f, 100f)
        for (unit in LengthUnit.entries) {
            fun read(cm: Float) = parseUsableLength(bootPhotoDimensions(unit, Locale.US, cm), unit)!!
            fun cube(side: Float) = Dimensions(side, side, side)
            val displayed = boot.copy(openingHeightCm = read(boot.openingHeightCm))
            for (side in listOf(77.51f, 77.5f, 77.49f, 75.5f)) {
                val expected = checkCarBoot(cube(side), boot)
                assertEquals("$side in $unit", expected, checkCarBoot(cube(read(side)), displayed))
            }
            for (cm in listOf(Dimensions.MIN_CM, 79.61234f)) {
                assertEquals(cm, read(cm), 0f)
            }
            // No Float inch value maps to exactly 1000 cm. The closest usable value is one step below.
            val maximum = if (unit == LengthUnit.INCH) Math.nextDown(Dimensions.MAX_CM) else Dimensions.MAX_CM
            assertEquals(maximum, read(Dimensions.MAX_CM), 0f)
        }
    }

    @Test fun localizedFieldsKeepPrecisionAndAcceptEitherSeparator() {
        for (cm in listOf(139.7f, 124.46f, 128.52f)) {
            val number = formatFieldNumber(cm, LengthUnit.CM)
            val french = number.withDecimalSeparator(Locale.FRANCE)
            assertEquals(number.replace('.', ','), french)
            assertEquals(number, french.withDecimalSeparator(Locale.US))
            for (input in listOf(number, french)) assertEquals(cm, parseUsableLength(input, LengthUnit.CM))
        }
        assertEquals("32,6", formatFieldNumber(82.8f, LengthUnit.INCH).withDecimalSeparator(Locale.FRENCH))
        assertEquals("12,00", "12.00".withDecimalSeparator(Locale.FRENCH))
        assertEquals("12.", "12,".withDecimalSeparator(Locale.US))
        assertNull(parseLength("12,3.4", LengthUnit.CM))
    }

    @Test
    fun `parses centimetres with a comma, a point, spaces and a unit`() {
        assertEquals(220f, parseLength("220", LengthUnit.CM)!!, 0.001f)
        assertEquals(86.5f, parseLength("86,5", LengthUnit.CM)!!, 0.001f)
        assertEquals(86.5f, parseLength(" 86.5 cm ", LengthUnit.CM)!!, 0.001f)
        assertEquals(1200f, parseLength("1 200", LengthUnit.CM)!!, 0.001f)
    }

    @Test
    fun `parses inches into centimetres`() {
        assertEquals(254f, parseLength("100", LengthUnit.INCH)!!, 0.01f)
        assertEquals(87.63f, parseLength("34.5\"", LengthUnit.INCH)!!, 0.01f)
    }

    @Test
    fun `written units keep their verdict when the field is reparsed`() {
        val door = Door(82f, 200f)
        for (unit in LengthUnit.entries) {
            val inches = parseUsableLength("34\"", unit)!!
            val cm = parseUsableLength("80 cm", unit)!!
            assertEquals(86.36f, inches, 0.001f)
            assertEquals(inches, parseLength("34 in", unit)!!, 0f)
            assertEquals(80f, cm, 0f)
            assertFalse(checkDoor(Dimensions(inches, 110f, 120f), door).fits)
            assertTrue(checkDoor(Dimensions(cm, 110f, 120f), door).fits)
        }
    }

    @Test
    fun `refuses what is not a positive length`() {
        listOf("", " ", "abc", "-3", "0", "1.2.3", "12a", ",").forEach {
            assertNull("\"$it\" should not parse", parseLength(it, LengthUnit.CM))
        }
    }

    @Test
    fun `formats whole centimetres and whole inches`() {
        assertEquals("220 cm", formatLength(219.6f, LengthUnit.CM))
        assertEquals("87 in", formatLength(220f, LengthUnit.INCH))
        assertEquals("35 in", formatLength(88.9f, LengthUnit.INCH))
        assertEquals("220 × 95 × 85 cm", formatDimensions(Preset.SOFA_3.dimensions, LengthUnit.CM))
    }

    @Test
    fun `a typed value survives a round trip through the text field`() {
        for (unit in LengthUnit.entries) {
            val cm = parseLength("72", unit)!!
            assertEquals("72", formatNumber(cm, unit))
        }
    }

    @Test
    fun `a field takes only a length some object or door can have`() {
        assertEquals(220f, parseUsableLength("220", LengthUnit.CM))
        assertEquals(1f, parseUsableLength("1", LengthUnit.CM))
        assertEquals(1000f, parseUsableLength("1000", LengthUnit.CM))
        listOf("0.1", "0,5", "1001", "5000").forEach {
            assertNull("\"$it\" cm is out of range", parseUsableLength(it, LengthUnit.CM))
        }
        assertNull(parseUsableLength("400", LengthUnit.INCH)) // 1016 cm
    }

    @Test
    fun `a door margin under a centimetre keeps its tenth`() {
        assertEquals("0.4 cm", formatMargin(-0.4f, LengthUnit.CM))
        assertEquals("0.4 cm", formatMargin(0.4f, LengthUnit.CM))
        assertEquals("0.1 cm", formatMargin(0.06f, LengthUnit.CM))
        assertEquals("< 0.1 cm", formatMargin(0.04f, LengthUnit.CM))
        assertEquals("1 cm", formatMargin(0.96f, LengthUnit.CM))
        assertEquals("12 cm", formatMargin(-12.3f, LengthUnit.CM))
        assertEquals("0.2 in", formatMargin(0.4f, LengthUnit.INCH))
        // The 78.4 cm object at a 78 cm door: the margin no longer reads "0 cm".
        val verdict = checkDoor(Dimensions(78.4f, 80f, 210f), Door(78f, 200f))
        assertFalse(verdict.fits)
        assertEquals("0.4 cm", formatMargin(verdict.marginCm, LengthUnit.CM))
    }

    @Test
    fun `every nonzero margin stays visible in centimetres and inches`() {
        for (unit in LengthUnit.entries) {
            assertEquals("0 ${unit.symbol}", formatMargin(0f, unit))
            for (sign in listOf(-1f, 1f)) {
                // Not "0.1": that would be ten times the gap.
                assertEquals("< 0.1 ${unit.symbol}", formatMargin(unit.toCm(sign * 0.01f), unit))
                assertEquals("< 0.1 ${unit.symbol}", formatMargin(unit.toCm(sign * 0.04f), unit))
                assertEquals("< 0.1 ${unit.symbol}", formatMargin(sign * Float.MIN_VALUE, unit))
                assertEquals("0.1 ${unit.symbol}", formatMargin(unit.toCm(sign * 0.06f), unit))
                assertEquals("0.1 ${unit.symbol}", formatMargin(unit.toCm(sign * 0.1f), unit))
                assertEquals("0.4 ${unit.symbol}", formatMargin(unit.toCm(sign * 0.4f), unit))
                assertEquals("0.9 ${unit.symbol}", formatMargin(unit.toCm(sign * 0.9f), unit))
                assertEquals("1 ${unit.symbol}", formatMargin(unit.toCm(sign), unit))
                for (n in 1..1000) {
                    assertTrue(formatMargin(sign * n / 1000f, unit) != "0 ${unit.symbol}")
                }
            }
        }
    }

    @Test
    fun `a hundredth of spare room or of oversize is not shown as a tenth`() {
        for (unit in LengthUnit.entries) {
            fun cube(side: Float) = unit.toCm(side).let { Dimensions(it, it, it) }
            // An 80 cm door, a 32 in one: just under, just over, and an exact touch.
            val width = if (unit == LengthUnit.CM) 80f else 32f
            val door = Door(unit.toCm(width), unit.toCm(width) * 3f)
            val spare = checkDoor(cube(width - 0.01f), door)
            assertTrue(spare.fits)
            assertTrue(spare.marginCm > 0f)
            assertEquals("< 0.1 ${unit.symbol}", formatMargin(spare.marginCm, unit))
            val over = checkDoor(cube(width + 0.01f), door)
            assertFalse(over.fits)
            assertTrue(over.marginCm < 0f)
            assertEquals("< 0.1 ${unit.symbol}", formatMargin(over.marginCm, unit))
            assertEquals("0 ${unit.symbol}", formatMargin(checkDoor(cube(width), door).marginCm, unit))
        }
    }

    @Test
    fun `validity bounds`() {
        assertTrue(Dimensions(60f, 60f, 85f).isValid)
        assertFalse(Dimensions(0f, 60f, 85f).isValid)
        assertFalse(Dimensions(60f, 60f, 1001f).isValid)
        assertFalse(Dimensions(Float.NaN, 60f, 85f).isValid)
    }

    @Test
    fun `editing a preset keeps its silhouette and marks the size as typed`() {
        val edited = Preset.SOFA_3.dimensions.withWidth(240f)
        assertEquals(Shape.SOFA, edited.shape)
        assertEquals(DimensionSource.TYPED, edited.source)
        assertEquals(Shape.BOX, Dimensions(50f, 40f, 30f).shape)
    }

    @Test
    fun `default unit follows the country`() {
        assertEquals(LengthUnit.INCH, LengthUnit.defaultFor(Locale.US))
        assertEquals(LengthUnit.CM, LengthUnit.defaultFor(Locale.FRANCE))
        assertEquals(LengthUnit.CM, LengthUnit.defaultFor(Locale.UK))
    }

    @Test
    fun `every preset is valid and has a unique id`() {
        assertTrue(Preset.entries.all { it.dimensions.isValid && it.dimensions.presetId == it.id })
        assertEquals(Preset.entries.size, Preset.entries.map { it.id }.toSet().size)
    }

    @Test
    fun `a saved size equal to a preset becomes that preset again`() {
        val saved = Dimensions(60f, 90f, 105f, DimensionSource.TYPED, null)
        assertEquals("stroller", saved.withMatchingPreset().presetId)
        assertEquals(DimensionSource.PRESET, saved.withMatchingPreset().source)
        val own = Dimensions(61f, 90f, 105f, DimensionSource.TYPED, null)
        assertNull(own.withMatchingPreset().presetId)
        val edited = Dimensions(60f, 90f, 105f, DimensionSource.TYPED, "sofa3")
        assertEquals("sofa3", edited.withMatchingPreset().presetId)
    }

    @Test
    fun `typical sizes read in whole inches where people measure in inches`() {
        val sofa = Preset.SOFA_3.dimensionsIn(LengthUnit.INCH)
        assertEquals("87 × 37 × 33 in", formatDimensions(sofa, LengthUnit.INCH))
        assertEquals(DimensionSource.PRESET, sofa.source)
        assertEquals("sofa3", sofa.presetId)
        Preset.entries.forEach { preset ->
            val d = preset.dimensionsIn(LengthUnit.INCH)
            listOf(d.widthCm, d.depthCm, d.heightCm).forEach {
                assertFalse("${preset.id}: $it cm is not whole inches", formatFieldNumber(it, LengthUnit.INCH).contains('.'))
            }
        }
        // Centimetres are the source and stay as they are.
        assertEquals(Preset.SOFA_3.dimensions, Preset.SOFA_3.dimensionsIn(LengthUnit.CM))
    }

    @Test
    fun `a saved size equal to a preset in whole inches becomes that preset again`() {
        val saved = Preset.STROLLER.dimensionsIn(LengthUnit.INCH).copy(source = DimensionSource.TYPED, presetId = null)
        assertEquals("stroller", saved.withMatchingPreset().presetId)
    }

    @Test
    fun `the typical door follows the unit`() {
        assertEquals(Door.TYPICAL, Door.typicalFor(LengthUnit.CM))
        val us = Door.typicalFor(LengthUnit.INCH)
        assertEquals("30", formatNumber(us.widthCm, LengthUnit.INCH))
        assertEquals("80", formatNumber(us.heightCm, LengthUnit.INCH))
        assertTrue(us.isValid)
    }
}
