package com.gorisse.thomas.willitfit.fit

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ListingVerdictTest {
    private val clear = Pass(true, false, 20f)

    @Test fun spacesComeInTheOrderTheyAreMetAndTheCarOnlyOnceMeasured() {
        val row = MovingDayRow(door = clear, hall = clear, boot = clear, lift = clear, stairs = clear)
        assertEquals(listOf(Space.DOOR, Space.STAIRS, Space.LIFT, Space.HALL), homeVerdict(row, bootTyped = false).passes.map { it.first })
        assertEquals(Space.BOOT, homeVerdict(row, bootTyped = true).passes.last().first)
        assertEquals(listOf(Space.DOOR, Space.HALL), homeVerdict(MovingDayRow(clear, clear, clear), false).passes.map { it.first })
    }

    @Test fun theFirstSpaceThatStopsItIsTheAnswerAndWhereToLook() {
        val row = MovingDayRow(door = clear, hall = Pass(false, false, -12f), boot = clear, stairs = Pass(false, false, -3f))
        val verdict = homeVerdict(row, false)
        assertEquals(Space.STAIRS, verdict.blockedAt?.first)
        assertEquals(Space.STAIRS, verdict.worst)
        assertFalse(verdict.tight)
    }

    @Test fun throughEverywhereButJustShowsTheTightestSpace() {
        val row = MovingDayRow(door = Pass(true, true, 4f), hall = Pass(true, true, 1.5f), boot = clear)
        val verdict = homeVerdict(row, false)
        assertNull(verdict.blockedAt)
        assertTrue(verdict.tight)
        assertEquals(Space.HALL, verdict.worst)
        assertEquals(Space.DOOR, homeVerdict(MovingDayRow(clear, clear, clear), false).worst)
    }

    @Test fun theSofaSharedBecomesItsNameWithoutTheShopOrTheLink() {
        assertEquals("KIVIK 3-seat sofa, Tibbleby beige/grey", listingName("KIVIK 3-seat sofa, Tibbleby beige/grey - IKEA\nhttps://www.ikea.com/gb/en/p/kivik-123/"))
        assertEquals("Canapé d'angle Oslo", listingName("https://example.fr/p/42\nCanapé d'angle Oslo | Maison"))
        assertEquals("Sofa - three seats, grey velvet", listingName("Sofa - three seats, grey velvet"))
    }

    @Test fun aSelectionOfSizesAloneHasNoName() {
        assertNull(listingName("220 x 95 x 85 cm"))
        assertNull(listingName("W 220 cm, D 95 cm, H 85 cm"))
        assertNull(listingName("https://example.com/sofa"))
        assertNull(listingName("Width: 220 cm, Depth: 95 cm, Height: 85 cm"))
        assertNull(listingName("Largeur 220 cm × profondeur 95 cm × hauteur 85 cm"))
    }
}
