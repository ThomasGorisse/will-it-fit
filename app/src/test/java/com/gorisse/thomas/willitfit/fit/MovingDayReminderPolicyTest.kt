package com.gorisse.thomas.willitfit.fit

import com.gorisse.thomas.willitfit.data.Thing
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import org.junit.Assert.*
import org.junit.Test

class MovingDayReminderPolicyTest {
    private val paris = ZoneId.of("Europe/Paris")
    private fun at(date: String?, now: String, zone: ZoneId = paris) =
        movingDayReminderAt(date?.let(LocalDate::parse), Instant.parse(now), zone)

    @Test fun `no date or today or a past day never schedules a reminder`() {
        assertNull(at(null, "2026-12-18T12:00:00Z"))
        assertNull(at("2026-12-18", "2026-12-18T12:00:00Z"))
        assertNull(at("2026-12-17", "2026-12-18T12:00:00Z"))
        // Already moving day in Paris, although UTC is still on the previous date.
        assertNull(at("2026-12-19", "2026-12-18T23:01:00Z"))
    }

    @Test fun `reminder falls on the previous calendar day at eighteen local time`() {
        assertEquals(Instant.parse("2026-12-18T17:00:00Z"), at("2026-12-19", "2026-12-08T12:00:00Z"))
        val ny = ZoneId.of("America/New_York")
        assertEquals(Instant.parse("2026-12-18T23:00:00Z"), at("2026-12-19", "2026-12-08T12:00:00Z", ny))
        assertEquals(Instant.parse("2026-12-18T17:00:00Z"), at("2026-12-19", "2026-12-18T17:00:00Z"))
    }

    @Test fun `tomorrow chosen after eighteen reminds within the hour even just before midnight`() {
        listOf("2026-12-18T17:01:00Z", "2026-12-18T22:59:59Z").forEach { now ->
            assertEquals(Instant.parse(now), at("2026-12-19", now))
        }
        // A later date must still wait for its own eve.
        assertEquals(Instant.parse("2026-12-19T17:00:00Z"), at("2026-12-20", "2026-12-18T20:00:00Z"))
    }

    @Test fun `spring and autumn use the offset of the reminder evening`() {
        assertEquals(Instant.parse("2026-03-29T16:00:00Z"), at("2026-03-30", "2026-03-27T12:00:00Z"))
        assertEquals(Instant.parse("2026-10-25T17:00:00Z"), at("2026-10-26", "2026-10-23T12:00:00Z"))
        // The eve is before the DST change, not 24 hours before 18:00 on moving day.
        assertEquals(Instant.parse("2026-03-28T17:00:00Z"), at("2026-03-29", "2026-03-27T12:00:00Z"))
        assertEquals(Instant.parse("2026-10-24T16:00:00Z"), at("2026-10-25", "2026-10-23T12:00:00Z"))
    }

    @Test fun `calendar boundaries and distant time zones stay local`() {
        assertEquals(Instant.parse("2026-12-31T17:00:00Z"), at("2027-01-01", "2026-12-08T12:00:00Z"))
        assertEquals(Instant.parse("2028-02-29T17:00:00Z"), at("2028-03-01", "2028-02-01T12:00:00Z"))
        assertEquals(Instant.parse("2026-12-18T04:00:00Z"),
            at("2026-12-19", "2026-12-08T12:00:00Z", ZoneId.of("Pacific/Kiritimati")))
    }

    private val thing = Thing("Washer", Dimensions(60f, 60f, 85f))
    private val clearHome = Home(Door(200f, 250f), Hall(300f, 300f, 300f), Boot.ESTATE)
    private val measured = Space.entries.toSet()
    private fun text(things: List<Thing>, home: Home = clearHome, spaces: Set<Space> = measured) =
        movingDayReminderText(things, home, spaces,
            allFit = { "All $it things fit" }, total = { "$it things" },
            blocked = { count, space -> "$count won't pass ${space.key}" }, verify = { pass ->
                when {
                    pass.missing != null -> "Measure ${pass.missing}"
                    pass.needsEntryCheck -> "Check the entrance"
                    else -> error("Unexpected verification request for $pass")
                }
            })

    @Test fun `empty delivery list produces no notification text`() {
        assertNull(text(emptyList()))
    }

    @Test fun `all fit includes the number kept and checks fresh dimensions`() {
        assertEquals("All 12 things fit", text(List(12) { thing }))
        val home = clearHome.copy(door = Door(40f, 200f))
        assertEquals("1 things · 1 won't pass door", text(listOf(thing), home))
        assertEquals("All 1 things fit", text(listOf(thing), clearHome))
    }

    @Test fun `nothing is said to fit through a door or hallway nobody measured`() {
        assertEquals("1 things", text(listOf(thing), clearHome, setOf(Space.STAIRS)))
        assertEquals("1 things", text(listOf(thing), clearHome, setOf(Space.DOOR, Space.BOOT)))
    }

    @Test fun `first measured blocking space counts each thing once`() {
        val home = clearHome.copy(door = Door(40f, 200f), hall = Hall(40f, 40f, 200f),
            stairs = Stairs.TYPICAL.copy(widthCm = 40f))
        assertEquals("2 things · 2 won't pass door", text(listOf(thing, thing), home))
        assertEquals("2 things · 2 won't pass stairs", text(listOf(thing, thing), home, setOf(Space.HALL, Space.STAIRS)))
        assertEquals("2 things · 2 won't pass stairs", text(listOf(thing, thing), home, setOf(Space.STAIRS)))
        assertEquals("2 things", text(listOf(thing, thing), home, emptySet()))
    }

    @Test fun `mixed objects are grouped by their own first blocker`() {
        val small = Thing("Box", Dimensions(30f, 30f, 30f))
        val home = clearHome.copy(door = Door(40f, 200f), stairs = Stairs.TYPICAL.copy(widthCm = 20f))
        assertEquals("3 things · 1 won't pass door · 2 won't pass stairs", text(listOf(thing, small, small), home))
    }

    @Test fun `unmeasured car is ignored and a measured car contributes its own blocker`() {
        val home = clearHome.copy(boot = Boot.ESTATE.copy(openingWidthCm = 40f, openingHeightCm = 40f))
        assertEquals("All 1 things fit", text(listOf(thing), home, setOf(Space.DOOR, Space.HALL)))
        assertEquals("1 things · 1 won't pass boot", text(listOf(thing), home, setOf(Space.BOOT)))
    }

    @Test fun `uncertain entrance prompts a check and a measured stair obstruction takes priority`() {
        val box = Thing("Box", Dimensions(200f, 78f, 190f))
        val home = Home(Door(250f, 250f), Hall(250f, 250f, 250f), Boot.ESTATE,
            lift = Lift(82f, 200f, 205f, 90f, 210f))
        val route = measured - Space.BOOT
        assertEquals("1 things · Check the entrance", text(listOf(box), home, route))
        assertEquals("1 things · 1 won't pass stairs", text(listOf(box),
            home.copy(stairs = Stairs.TYPICAL.copy(widthCm = 65f)), route))
    }

    @Test fun `a missing lift measurement names the field to verify`() {
        val home = clearHome.copy(lift = Lift.TYPICAL, missingLift = setOf(TapeTarget.CABIN_WIDTH))
        assertEquals("1 things · Measure CABIN_WIDTH", text(listOf(thing), home, setOf(Space.LIFT)))
    }

    @Test fun `reminder uses the listing order for multiple certain blockers`() {
        val home = clearHome.copy(lift = Lift(40f, 200f, 100f, 125f, 210f),
            stairs = Stairs.TYPICAL.copy(widthCm = 40f))
        assertEquals("1 things · 1 won't pass stairs", text(listOf(thing), home))
        assertEquals("1 things · 1 won't pass stairs", text(listOf(thing), home, setOf(Space.STAIRS)))
    }
}
