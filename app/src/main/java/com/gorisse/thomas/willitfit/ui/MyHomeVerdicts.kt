package com.gorisse.thomas.willitfit.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import com.gorisse.thomas.willitfit.data.Thing
import com.gorisse.thomas.willitfit.fit.orderMovingDay
import com.gorisse.thomas.willitfit.fit.Dimensions
import com.gorisse.thomas.willitfit.fit.Home
import com.gorisse.thomas.willitfit.fit.MovingDayRow

/** Last completed calculation, retained across rotation while the next one is prepared. */
class MyHomeVerdicts : ViewModel() {
    var result by mutableStateOf<Answers?>(null)
        internal set

    /** Reuse a row only for the same home. An object without a current row stays on screen. */
    fun rowsFor(home: Home): Map<Dimensions, MovingDayRow> = result?.takeIf { it.home == home }?.rows.orEmpty()

    internal fun cardsFor(home: Home, things: List<Thing>, bootTyped: Boolean): List<Pair<Thing, MovingDayRow?>> {
        val bySize = rowsFor(home)
        val current = things.mapNotNull { thing -> bySize[thing.dims]?.let { thing to it } }
        return orderMovingDay(current, bootTyped) + things.filter { it.dims !in bySize }.map { it to null }
    }

    internal suspend fun refresh(home: Home, sizes: Set<Dimensions>, calculate: suspend () -> Map<Dimensions, MovingDayRow>) {
        if (result?.let { it.home == home && it.sizes == sizes } != true) {
            result = Answers(home, sizes, calculate())
        }
    }

    data class Answers(val home: Home, val sizes: Set<Dimensions>, val rows: Map<Dimensions, MovingDayRow>)
}
