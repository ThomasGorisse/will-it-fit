package com.gorisse.thomas.willitfit.fit

/** One answer of moving day, whatever the space: through, tight, or blocked, and by how much. */
data class Pass(val fits: Boolean, val isTight: Boolean, val marginCm: Float, val liftLimit: LiftLimit? = null, val rearSeatsDown: Boolean = false, val missing: TapeTarget? = null) {
    val needsCheck: Boolean get() = missing != null || needsEntryCheck

    /** The cabin fits, but the landing manoeuvre has not been established. */
    val needsEntryCheck: Boolean get() = !fits && liftLimit == LiftLimit.ENTRY
}

/** The home's spaces; lifts and stairs are included only once measured. */
data class Home(val door: Door, val hall: Hall, val boot: Boot, val lift: Lift? = null, val stairs: Stairs? = null,
    val missingLift: Set<TapeTarget> = emptySet(), val missingBoot: Set<TapeTarget> = emptySet(),
    val missingHall: Set<TapeTarget> = emptySet())

/** One object against every space of the home. */
data class MovingDayRow(val door: Pass, val hall: Pass, val boot: Pass, val lift: Pass? = null, val stairs: Pass? = null) {
    /** Into the home, including lifts and stairs when measured. The car is a separate trip. */
    val getsIn: Boolean get() = door.fits && hall.fits && (lift?.fits != false) && (stairs?.fits != false)
}

fun movingDay(obj: Dimensions, home: Home): MovingDayRow = MovingDayRow(
    door = checkDoor(obj, home.door).let { Pass(it.fits, it.isTight, it.marginCm) },
    hall = hallSideToGive(obj, home.hall, home.missingHall)?.let { Pass(false, false, 0f, missing = it) }
        ?: checkHall(obj, home.hall).let { Pass(it.fits, it.isTight, it.marginCm) },
    lift = home.lift?.let { checkLift(obj, it, home.missingLift) }?.let { Pass(it.fits, it.isTight, it.marginCm, it.limit, missing = it.missing) },
    stairs = home.stairs?.let { checkStairs(obj, it) }?.let { Pass(it.fits, it.isTight, it.marginCm) },
    boot = checkCarBoot(obj, home.boot, home.missingBoot).let {
        // The checklist only uses this flag to recommend folding the seats.
        Pass(it.fits, it.isTight, it.marginCm, rearSeatsDown = it.fits && it.rearSeatsDown, missing = it.missing)
    },
)

/** Stable groups keep the person's insertion order while bringing problems to the top. */
fun <T> orderMovingDay(rows: List<Pair<T, MovingDayRow>>, bootTyped: Boolean): List<Pair<T, MovingDayRow>> =
    rows.sortedBy { (_, row) ->
        when {
            !row.getsIn -> 0
            row.door.isTight || row.hall.isTight || row.lift?.isTight == true || row.stairs?.isTight == true || (bootTyped && row.boot.isTight) -> 1
            else -> 2
        }
    }
