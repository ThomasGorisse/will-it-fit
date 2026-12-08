package com.gorisse.thomas.willitfit.fit

import com.gorisse.thomas.willitfit.data.Thing
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** Local calendar arithmetic, never a fixed 24-hour subtraction across daylight saving. */
fun movingDayReminderAt(date: LocalDate?, now: Instant, zone: ZoneId): Instant? {
    if (date == null || date <= now.atZone(zone).toLocalDate()) return null
    val evening = date.minusDays(1).atTime(18, 0).atZone(zone).toInstant()
    // Choosing tomorrow after 18:00 reminds immediately, even at 23:59.
    return if (evening < now) now else evening
}

/** Each object is counted once, at its first measured blocking space in checklist order. */
fun movingDayReminderText(
    things: List<Thing>,
    home: Home,
    measured: Set<Space>,
    allFit: (Int) -> String,
    total: (Int) -> String,
    blocked: (Int, Space) -> String,
): String? {
    if (things.isEmpty()) return null
    val counts = linkedMapOf<Space, Int>()
    things.forEach { thing ->
        val row = movingDay(thing.dims, home)
        val first = listOf(
            Space.DOOR to row.door, Space.HALL to row.hall,
            Space.LIFT to row.lift, Space.STAIRS to row.stairs, Space.BOOT to row.boot,
        ).firstOrNull { (space, pass) -> space in measured && pass?.fits == false }?.first
        if (first != null) counts[first] = (counts[first] ?: 0) + 1
    }
    if (counts.isEmpty()) return allFit(things.size)
    return (listOf(total(things.size)) + counts.map { (space, count) -> blocked(count, space) }).joinToString(" · ")
}
