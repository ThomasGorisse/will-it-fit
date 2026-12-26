package com.gorisse.thomas.willitfit.ui

import com.gorisse.thomas.willitfit.data.Thing
import com.gorisse.thomas.willitfit.fit.LengthUnit
import com.gorisse.thomas.willitfit.fit.MovingDayRow
import com.gorisse.thomas.willitfit.fit.Pass
import com.gorisse.thomas.willitfit.fit.Space
import com.gorisse.thomas.willitfit.fit.formatDimensions
import com.gorisse.thomas.willitfit.fit.formatSignedMargin

/** Labels come from the current locale; the checklist follows the order shown on screen. */
fun movingDayChecklist(
    rows: List<Pair<Thing, MovingDayRow>>,
    unit: LengthUnit,
    door: String,
    turn: String,
    car: String,
    bootTyped: Boolean,
    lift: String = "Lift",
    stairs: String = "Stairs",
    seatsDown: String = "Fits with rear seats down",
    typical: Set<Space> = emptySet(),
): String {
    fun answer(name: String, pass: Pass, measured: Boolean = true): String =
        if (pass.needsCheck || !measured) "$name ?"
        else "$name ${if (pass.fits) "✓" else "✗"} ${formatSignedMargin(pass.marginCm, unit)}" +
            (if (pass.rearSeatsDown) " · $seatsDown" else "")

    return rows.joinToString("\n") { (thing, row) ->
        "${thing.name} — ${formatDimensions(thing.dims, unit)} · " +
            listOfNotNull(
                answer(door, row.door, Space.DOOR !in typical), answer(turn, row.hall, Space.HALL !in typical),
                row.lift?.let { answer(lift, it) },
                row.stairs?.let { answer(stairs, it) },
                if (bootTyped) answer(car, row.boot) else null,
            ).joinToString(" · ")
    } + "\n\nhttps://play.google.com/store/apps/details?id=com.gorisse.thomas.willitfit"
}
