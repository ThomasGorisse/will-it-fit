package com.gorisse.thomas.willitfit.fit

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ListingVerdictTest {
    private val clear = Pass(true, false, 20f)

    @Test fun anUnverifiedLiftEntranceIsNeitherARefusalNorASuccess() {
        val home = Home(Door(250f, 250f), Hall(250f, 250f, 250f), Boot.ESTATE,
            lift = Lift(82f, 200f, 205f, 90f, 210f))
        val row = movingDay(Dimensions(200f, 78f, 190f), home)
        assertFalse(row.getsIn)
        val lift = row.lift!!
        assertEquals(LiftLimit.ENTRY, lift.liftLimit)
        assertEquals(0f, lift.marginCm, 0f)
        val verdict = homeVerdict(row, false)
        assertNull(verdict.blockedAt)
        assertTrue(verdict.needsEntryCheck)
        assertFalse(verdict.tight)
        assertEquals(Space.LIFT, verdict.worst)
    }

    @Test fun aCertainBlockBeforeOrAfterTheUnverifiedEntranceWins() {
        val uncertain = Pass(false, false, 0f, LiftLimit.ENTRY)
        val row = MovingDayRow(door = clear, hall = clear, boot = clear, lift = uncertain)
        val blocked = Pass(false, false, -3f)
        for ((space, changed) in listOf(
            Space.DOOR to row.copy(door = blocked),
            Space.STAIRS to row.copy(stairs = blocked),
            Space.HALL to row.copy(hall = blocked),
            Space.BOOT to row.copy(boot = blocked),
        )) {
            val verdict = homeVerdict(changed, true)
            assertEquals(space, verdict.blockedAt?.first)
            assertEquals(space, verdict.worst)
            assertFalse(verdict.needsEntryCheck)
            assertFalse(verdict.tight)
        }
        val tight = homeVerdict(row.copy(door = Pass(true, true, 1f)), false)
        assertTrue(tight.needsEntryCheck)
        assertFalse(tight.tight)
        assertEquals(Space.LIFT, tight.worst)
    }

    @Test fun sizesNobodyGaveMakeAnExample() {
        val blocked = Pass(false, false, -3f)
        val row = MovingDayRow(door = clear, hall = clear, boot = clear)
        val entry = setOf(Space.DOOR, Space.HALL)
        assertFalse(homeVerdict(row, false).isExample)
        assertTrue(homeVerdict(row, false, entry).isExample)
        assertTrue(homeVerdict(row, false, setOf(Space.HALL)).isExample)
        assertTrue(homeVerdict(row.copy(door = blocked), false, entry).isExample)
        // A measured space that blocks is a plain no, wherever the usual sizes stop it first.
        val stairs = homeVerdict(row.copy(door = blocked, stairs = blocked), false, entry)
        assertEquals(Space.STAIRS, stairs.blockedAt?.first)
        assertFalse(stairs.isExample)
    }

    @Test fun onlyAnUnsuccessfulEntryLimitNeedsChecking() {
        val tight = homeVerdict(MovingDayRow(clear, clear, clear,
            lift = Pass(true, true, 0f, LiftLimit.ENTRY)), false)
        assertFalse(tight.needsEntryCheck)
        assertTrue(tight.tight)
        val blocked = homeVerdict(MovingDayRow(clear, clear, clear,
            lift = Pass(false, false, 0f, LiftLimit.DOOR_WIDTH)), false)
        assertFalse(blocked.needsEntryCheck)
        assertEquals(Space.LIFT, blocked.blockedAt?.first)
    }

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
