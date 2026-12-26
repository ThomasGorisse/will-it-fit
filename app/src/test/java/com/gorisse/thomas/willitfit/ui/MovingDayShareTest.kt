package com.gorisse.thomas.willitfit.ui

import com.gorisse.thomas.willitfit.data.Thing
import com.gorisse.thomas.willitfit.fit.Boot
import com.gorisse.thomas.willitfit.fit.Dimensions
import com.gorisse.thomas.willitfit.fit.Door
import com.gorisse.thomas.willitfit.fit.Hall
import com.gorisse.thomas.willitfit.fit.Home
import com.gorisse.thomas.willitfit.fit.LengthUnit
import com.gorisse.thomas.willitfit.fit.Lift
import com.gorisse.thomas.willitfit.fit.MovingDayRow
import com.gorisse.thomas.willitfit.fit.Pass
import com.gorisse.thomas.willitfit.fit.Space
import com.gorisse.thomas.willitfit.fit.formatMargin
import com.gorisse.thomas.willitfit.fit.formatSignedMargin
import com.gorisse.thomas.willitfit.fit.movingDay
import com.gorisse.thomas.willitfit.resources.readStrings
import com.gorisse.thomas.willitfit.resources.resourceRoot
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MovingDayShareTest {
    @Test fun anUnverifiedEntranceIsAQuestionWithoutAZeroMargin() {
        val lift = Lift(82f, 200f, 205f, 90f, 210f)
        val obj = Dimensions(200f, 78f, 190f)
        val home = Home(
            Door(250f, 250f),
            Hall(250f, 250f, 250f),
            Boot.ESTATE, lift = lift)
        val row = movingDay(obj, home)
        val text = movingDayChecklist(listOf(Thing("Box", obj) to row), LengthUnit.CM,
            "Porte", "Couloir", "Coffre", false, lift = "Ascenseur")
        assertTrue(text.contains("Ascenseur ?"))
        assertTrue(!text.contains("Ascenseur ✗"))
        assertTrue(!text.contains("Ascenseur ? +0"))
    }

    @Test fun aDoorOrHallwayNobodyMeasuredIsAQuestion() {
        val things = listOf(Thing("Box", Dimensions(40f, 30f, 20f)) to row)
        fun text(vararg typical: Space) = movingDayChecklist(things, LengthUnit.CM, "Porte", "Couloir", "Coffre", false,
            typical = typical.toSet())
        assertTrue(text(Space.DOOR, Space.HALL).contains("· Porte ? · Couloir ?"))
        assertTrue(text(Space.HALL).contains("· Porte ✓ +4 cm · Couloir ?"))
    }

    @Test fun foldedSeatsStayInTheLocalizedChecklist() {
        val folded = row.copy(boot = Pass(true, false, 3f, rearSeatsDown = true))
        val things = listOf(Thing("Box", Dimensions(160f, 40f, 50f)) to folded)
        val text = movingDayChecklist(things, LengthUnit.CM, "Porte", "Couloir", "Coffre", true,
            seatsDown = "Rentre avec les sièges arrière rabattus")
        assertTrue(text.contains("Coffre ✓ +3 cm · Rentre avec les sièges arrière rabattus"))
        assertTrue(!movingDayChecklist(things, LengthUnit.CM, "Door", "Hallway", "Car boot", false).contains("rear seats"))
    }

    @Test fun measuredLiftAppearsInLocalizedChecklist() {
        val measured = row.copy(lift = Pass(false, false, -5f))
        val text = movingDayChecklist(listOf(Thing("Box", Dimensions(40f, 30f, 20f)) to measured), LengthUnit.CM,
            "Porte", "Couloir", "Coffre", false, lift = "Ascenseur")
        assertTrue(text.contains("Ascenseur ✗ −5 cm"))
        val unmeasured = movingDayChecklist(listOf(Thing("Box", Dimensions(40f, 30f, 20f)) to row), LengthUnit.CM,
            "Porte", "Couloir", "Coffre", false, lift = "Ascenseur")
        assertTrue(!unmeasured.contains("Ascenseur"))
    }

    private val row = MovingDayRow(Pass(true, false, 4f), Pass(false, false, -12f), Pass(true, false, 3f))

    @Test fun checklistIncludesNamesSizesSignedAnswersAndPlayLink() {
        val rows = listOf(
            Thing("Grandma's sofa", Dimensions(220f, 95f, 85f)) to row,
            Thing("Box", Dimensions(40f, 30f, 20f)) to row,
        )
        val lines = movingDayChecklist(rows, LengthUnit.CM, "Door", "Hallway", "Car boot", bootTyped = true).lines()
        assertEquals("Grandma's sofa — 220 × 95 × 85 cm · Door ✓ +4 cm · Hallway ✗ −12 cm · Car boot ✓ +3 cm", lines[0])
        assertTrue(lines[1].startsWith("Box — 40 × 30 × 20 cm"))
        assertEquals("", lines[2])
        assertEquals("https://play.google.com/store/apps/details?id=com.gorisse.thomas.willitfit", lines[3])
    }

    @Test fun checklistOmitsTheCarUntilItsBootIsMeasured() {
        val text = movingDayChecklist(
            listOf(Thing("Box", Dimensions(40f, 30f, 20f)) to row),
            LengthUnit.CM, "Door", "Hallway", "Car boot", bootTyped = false,
        )
        assertEquals(
            "Box — 40 × 30 × 20 cm · Door ✓ +4 cm · Hallway ✗ −12 cm\n\n" +
                "https://play.google.com/store/apps/details?id=com.gorisse.thomas.willitfit",
            text,
        )
    }

    @Test fun checklistUsesThePersonsUnitAndLocalizedWords() {
        val inchRow = MovingDayRow(Pass(true, false, 5.08f), Pass(false, false, -2.54f), Pass(true, true, 0f))
        val text = movingDayChecklist(
            listOf(Thing("Carton", Dimensions(25.4f, 50.8f, 76.2f)) to inchRow),
            LengthUnit.INCH, "Porte", "Couloir", "Coffre", bootTyped = true,
        )
        assertTrue(text.startsWith("Carton — 10 × 20 × 30 in · Porte ✓ +2 in · Couloir ✗ −1 in · Coffre ✓ +0 in"))
    }

    @Test fun measuredStairsAppearInThePersonsUnitAndLocale() {
        val thing = Thing("Box", Dimensions(40f, 30f, 20f))
        val measured = row.copy(stairs = Pass(false, false, -5.08f))
        val text = movingDayChecklist(listOf(thing to measured), LengthUnit.INCH,
            "Porte", "Couloir", "Coffre", false, stairs = "Escalier")
        assertTrue(text.contains("Escalier ✗ −2 in"))
        assertTrue(!movingDayChecklist(listOf(thing to row), LengthUnit.CM,
            "Porte", "Couloir", "Coffre", false, stairs = "Escalier").contains("Escalier"))
    }

    @Test fun aHundredthOfMarginReadsUnderATenthOnScreenAndInTheShare() {
        for (unit in LengthUnit.entries) {
            val under = "< 0.1 ${unit.symbol}"
            // 0.01 of the unit, to spare and too big.
            val spare = Pass(true, true, unit.toCm(0.01f))
            val over = Pass(false, false, unit.toCm(-0.01f))
            // My home, the chip beside the tick or the cross: no sign before "<".
            assertEquals(under, passMarginText(spare, unit))
            assertEquals(under, passMarginText(over, unit))
            // My home, the sentence read aloud for the chip.
            val strings = readStrings(File(resourceRoot(), "values"))
            assertEquals("Door: just, $under to spare",
                String.format(strings.getValue("home_my_pass_tight"), "Door", formatMargin(spare.marginCm, unit)))
            assertEquals("Door: blocked, $under too big",
                String.format(strings.getValue("home_my_pass_no"), "Door", formatMargin(over.marginCm, unit)))
            // The shared list.
            val text = movingDayChecklist(listOf(Thing("Box", Dimensions(40f, 30f, 20f)) to row.copy(door = spare, hall = over)),
                unit, "Porte", "Couloir", "Coffre", true)
            assertTrue(text, text.contains("Porte ✓ $under · Couloir ✗ $under · Coffre ✓ +"))
            assertTrue(text, !text.contains("+<") && !text.contains("−<"))
        }
        // Any other margin keeps its sign, and zero is a plus.
        assertEquals("+3 cm", passMarginText(Pass(true, false, 3f), LengthUnit.CM))
        assertEquals("+0.4 cm", passMarginText(Pass(true, true, 0.4f), LengthUnit.CM))
        assertEquals("−5 cm", passMarginText(Pass(false, false, -5f), LengthUnit.CM))
        assertEquals("+0 cm", passMarginText(Pass(true, true, 0f), LengthUnit.CM))
        assertEquals("+12 cm", formatSignedMargin(12f, LengthUnit.CM))
        assertEquals("−0.4 cm", formatSignedMargin(-0.4f, LengthUnit.CM))
        assertEquals("< 0.1 in", formatSignedMargin(-0.01f, LengthUnit.INCH))
    }
}
