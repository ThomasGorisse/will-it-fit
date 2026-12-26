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
    verify: (Pass) -> String,
): String? {
    if (things.isEmpty()) return null
    val counts = linkedMapOf<Space, Int>()
    val checks = linkedSetOf<String>()
    things.forEach { thing ->
        val passes = homeVerdict(movingDay(thing.dims, home), Space.BOOT in measured).passes
        val verdict = HomeVerdict(passes.filter { it.first in measured })
        val blocker = verdict.blockedAt?.first
        if (blocker != null) counts[blocker] = (counts[blocker] ?: 0) + 1
        else verdict.toVerify?.let { checks += verify(it.second) }
    }
    // Everything goes through a door and a hallway: until both are measured, nothing is said to fit.
    if (counts.isEmpty() && checks.isEmpty() && Space.DOOR in measured && Space.HALL in measured) return allFit(things.size)
    return (listOf(total(things.size)) + counts.map { (space, count) -> blocked(count, space) } + checks)
        .joinToString(" · ")
}
