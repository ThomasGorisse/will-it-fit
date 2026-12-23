package com.gorisse.thomas.willitfit.fit

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LegsTest {
    private val sofa = Preset.SOFA_3.dimensions
    private fun through(door: Door): (Dimensions) -> Boolean = { checkDoor(it, door).fits }

    @Test
    fun `the opening sofa goes through the typical door once its legs are off`() {
        assertEquals(-7f, checkDoor(sofa, Door.TYPICAL).marginCm, 0.001f)
        assertEquals(7f, sofa.legsToRemove(fits = through(Door.TYPICAL))!!, 0.001f)
        val without = checkDoor(sofa.withoutLegs(Legs.TYPICAL_CM), Door.TYPICAL)
        assertTrue(without.fits)
        assertEquals(5f, without.marginCm, 0.001f)
    }

    @Test
    fun `the least legs are enough and one centimetre less is not`() {
        for (width in 60..90) {
            val door = Door(width.toFloat(), 200f)
            val needed = sofa.legsToRemove(fits = through(door)) ?: continue
            assertTrue("$width", checkDoor(sofa.withoutLegs(needed), door).fits)
            if (needed > 1f) assertFalse("$width", checkDoor(sofa.withoutLegs(needed - 1f), door).fits)
        }
    }

    @Test
    fun `nothing is offered when it already fits, when legs cannot help, or without legs`() {
        assertNull(sofa.legsToRemove(fits = through(Door(90f, 200f))))
        assertNull(sofa.legsToRemove(fits = through(Door(50f, 200f))))
        assertNull(Preset.WASHER.dimensions.legsToRemove(fits = through(Door(55f, 200f))))
        // A wide, deep object stopped by its depth: lower or not, it stays stopped.
        assertNull(Dimensions(120f, 100f, 100f).legsToRemove(fits = through(Door(70f, 90f))))
    }

    @Test
    fun `what is taken off keeps the room that was offered`() {
        val door = Door(80f, 200f)
        val cabinet = Dimensions(100f, 90f, 93f)
        val offered = cabinet.legsToRemove { checkDoor(it, door).marginCm >= DoorVerdict.TIGHT_CM }!!
        assertEquals(13f, cabinet.legsToRemove(fits = through(door))!!, 0.001f)
        assertEquals(15f, offered, 0.001f)
        val taken = cabinet.legsTakenOff(offered, LengthUnit.CM)
        assertEquals(15f, taken, 0.001f)
        assertEquals(2f, checkDoor(cabinet.withoutLegs(taken), door).marginCm, 0.001f)
        // The usual height when it does at least as well, and only what a low object can lose.
        assertEquals(12f, cabinet.legsTakenOff(9f, LengthUnit.CM), 0.001f)
        assertEquals(3f, Dimensions(100f, 90f, 10f).legsTakenOff(3f, LengthUnit.CM), 0.001f)
    }

    @Test
    fun `inches come in whole inches`() {
        val inches = Preset.SOFA_3.dimensionsIn(LengthUnit.INCH)
        val needed = inches.legsToRemove(LengthUnit.INCH, through(Door.TYPICAL_INCH))!!
        assertEquals(3f, LengthUnit.INCH.fromCm(needed), 0.001f)
        assertEquals(5f, LengthUnit.INCH.fromCm(Legs.typicalCm(LengthUnit.INCH)), 0.001f)
        assertEquals(12f, Legs.typicalCm(LengthUnit.CM), 0f)
    }

    @Test
    fun `taking the legs off twice, then putting them back, is the same sofa`() {
        val off = sofa.withoutLegs(12f)
        assertEquals(73f, off.heightCm, 0.001f)
        assertEquals("sofa3", off.presetId)
        assertEquals(Shape.SOFA, off.shape)
        assertEquals(80f, off.withoutLegs(5f).heightCm, 0.001f)
        assertEquals(sofa, off.standing())
        assertEquals(sofa, sofa.withoutLegs(0f))
        assertEquals(sofa, sofa.withoutLegs(40f))
    }

    @Test
    fun `the link carries the legs and older readers get the same answer`() {
        val sent = SharedCheck(sofa.withoutLegs(12f), Space.DOOR, door = Door.TYPICAL)
        assertEquals("o=220x95x73&p=sofa3&legs=12&door=78x200", sent.query())
        val read = SharedCheck.parse(sent.query())!!
        assertEquals(12f, read.dims.legsOffCm, 0f)
        assertEquals(73f, read.dims.heightCm, 0f)
        assertEquals("sofa3", read.dims.presetId)
        assertEquals(85f, read.dims.standing().heightCm, 0f)
        // Without "legs", as an older app reads it: a lower object, the same yes.
        val older = SharedCheck.parse("o=220x95x73&door=78x200")!!
        assertEquals(checkDoor(read.dims, read.door!!), checkDoor(older.dims, older.door!!))
    }

    @Test
    fun `a typical leg height nobody measured stays a guess for whoever gets the link`() {
        val sent = SharedCheck(sofa.withoutLegs(12f, guessed = true), Space.DOOR, door = Door.TYPICAL)
        assertEquals("o=220x95x73&p=sofa3&legs=12&legsGuess=1&door=78x200", sent.query())
        assertEquals(true, SharedCheck.parse(sent.query())!!.dims.legsGuessed)
        assertEquals(false, SharedCheck.parse("o=220x95x73&legs=12&door=78x200")!!.dims.legsGuessed)
        assertEquals(false, SharedCheck.parse("o=220x95x73&legsGuess=1&door=78x200")!!.dims.legsGuessed)
        assertEquals(sofa, sent.dims.standing())
    }

    @Test
    fun `a link with impossible legs still opens as the object it carries`() {
        for (legs in listOf("0", "26", "-3", "x", "")) {
            val read = SharedCheck.parse("o=220x95x73&legs=$legs&door=78x200")!!
            assertEquals(legs, 0f, read.dims.legsOffCm, 0f)
            assertEquals(legs, 73f, read.dims.heightCm, 0f)
        }
    }

    @Test
    fun `fractional legs survive the link`() {
        val sent = SharedCheck(sofa.withoutLegs(4.5f * LengthUnit.CM_PER_INCH), Space.DOOR, door = Door.TYPICAL_INCH, unit = LengthUnit.INCH)
        val read = SharedCheck.parse(sent.query())!!
        assertEquals(sent.dims.legsOffCm, read.dims.legsOffCm, 0.001f)
        assertEquals("sofa3", read.dims.presetId)
    }

    @Test
    fun `a guess is never shown shorter than what the answer needs`() {
        // 24 cm are needed: 9 in would still be a no.
        val box = Dimensions(100f, 100f, 103.2f)
        assertEquals(24f, box.legsToRemove { checkDoor(it, Door(80f, 200f)).fits })
        assertEquals(10, Legs.shown(24f, LengthUnit.INCH, guessed = true))
        assertEquals(9, Legs.shown(24f, LengthUnit.INCH, guessed = false))
        for (from in LengthUnit.entries) for (unit in LengthUnit.entries) for (n in 1..25) {
            val cm = from.toCm(n.toFloat())
            if (cm !in Legs.RANGE_CM) continue
            val shown = Legs.shown(cm, unit, guessed = true)
            assertTrue("$n $from in $unit: $shown", unit.toCm(shown.toFloat()) >= cm - 0.03f)
            if (from == unit) assertEquals(n, shown)
        }
    }
}
