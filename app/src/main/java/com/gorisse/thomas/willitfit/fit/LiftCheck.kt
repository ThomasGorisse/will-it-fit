package com.gorisse.thomas.willitfit.fit

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.nextDown
import kotlin.math.nextUp
import kotlin.math.sin

/** Clear door opening and usable cabin dimensions, in centimetres. */
data class Lift(
    val doorWidthCm: Float,
    val doorHeightCm: Float,
    val cabinWidthCm: Float,
    val cabinDepthCm: Float,
    val cabinHeightCm: Float,
) {
    val isValid: Boolean
        get() = listOf(doorWidthCm, doorHeightCm, cabinWidthCm, cabinDepthCm, cabinHeightCm)
            .all { it.isFinite() && it in Dimensions.MIN_CM..Dimensions.MAX_CM }

    companion object {
        // Residential example, not an accessibility minimum: EN 81-70 type 2 is 110 × 140 cm.
        val TYPICAL = Lift(80f, 200f, 100f, 125f, 210f)
        // Common US passenger elevator dimensions, expressed in whole inches (36 × 84 opening).
        val TYPICAL_INCH = LengthUnit.CM_PER_INCH.let { i -> Lift(36 * i, 84 * i, 51 * i, 80 * i, 96 * i) }
        fun typicalFor(unit: LengthUnit): Lift = if (unit == LengthUnit.INCH) TYPICAL_INCH else TYPICAL
    }
}

enum class LiftLimit { DOOR_WIDTH, DOOR_HEIGHT, CABIN_FLOOR, CABIN_HEIGHT, ENTRY }

data class LiftVerdict(
    val fits: Boolean,
    val carry: Carry,
    val marginCm: Float,
    val limit: LiftLimit,
    val diagonal: Boolean,
    val angleDeg: Float = 0f,
    val missing: TapeTarget? = null,
) {
    val isTight: Boolean get() = fits && marginCm < DoorVerdict.TIGHT_CM
}

/** Best floor clearance and angle, measured from the object's across side to cabin width. */
internal fun liftFloor(
    across: Float, along: Float, width: Float, depth: Float, opening: Float = Float.POSITIVE_INFINITY,
): Pair<Float, Float> {
    fun gap(deg: Double): Float {
        val t = deg * PI / 180
        val c = cos(t)
        val s = sin(t)
        val floor = minOf(width - across * c - along * s, depth - across * s - along * c)
        if (opening == Float.POSITIVE_INFINITY) return floor.toFloat()
        // Slide along the long axis until the near side corner crosses the sill, then push
        // straight in. The remaining tail crosses within the same strip of width across/c.
        // A broad opening also admits the entire projected width in a single straight push.
        return minOf(floor, opening - minOf(across / c, across * c + along * s)).toFloat()
    }
    val straight = fitGap(minOf(width - across, depth - along, opening - across))
    val turned = fitGap(minOf(width - along, depth - across, opening - along))
    // A straight placement is easier to carry and explain, even if a diagonal has more clearance.
    if (maxOf(straight, turned) >= 0f) return if (straight >= turned) straight to 0f else turned to 90f
    var bestAngle = 0.0
    var best = straight
    for (i in 1..900) {
        val angle = i / 10.0
        val margin = gap(angle)
        if (margin > best) { best = margin; bestAngle = angle }
    }
    // Refine around the sweep's maximum to resolve near-touching corners.
    val start = maxOf(0.0, bestAngle - 0.1)
    val end = minOf(90.0, bestAngle + 0.1)
    for (i in 0..200) {
        val angle = start + (end - start) * i / 200
        val margin = gap(angle)
        if (margin > best) { best = margin; bestAngle = angle }
    }
    return fitGap(best) to bestAngle.toFloat()
}

/** A level entry path valid for any position of the opening on the front wall. */
private fun liftEntry(across: Float, along: Float, lift: Lift): Pair<Float, Float> {
    val door = minOf(lift.doorWidthCm, lift.cabinWidthCm)
    val depth = lift.cabinDepthCm
    val straight = fitGap(minOf(door - across, depth - along))
    if (straight >= 0f) return straight to 0f

    // From the nearer jamb towards the far wall, at least this much width is available.
    val run = (lift.cabinWidthCm.toDouble() + door) / 2
    val sweepGap = fitGap((run - hypot(across.toDouble(), along.toDouble())).toFloat())
    if (sweepGap >= 0f && fitGap(minOf(door, depth) - across) >= 0f) {
        // In turn(), the corner constraint is F = door*sin + depth*cos - across - along*sin*cos.
        // Between 0.1° samples linear interpolation errs by at most max|F''| * step² / 8.
        val step = PI / 1800
        val padded = (across + (door + depth + 2 * along) * step * step / 8).toFloat().nextUp()
        val turnGap = turn(door, depth, padded).longestCm.nextDown() - along
        val pivot = fitGap(minOf(sweepGap, door - padded, depth - padded, turnGap))
        if (pivot >= 0f) return pivot to 90f
    }
    val width = run.toFloat()
    return liftFloor(across, along, if (width > run) width.nextDown() else width, depth, door)
}

/** Relax unknown constraints to the largest supported cabin. Only a certain obstruction survives. */
fun checkLift(obj: Dimensions, lift: Lift, missing: Set<TapeTarget>): LiftVerdict {
    if (missing.isEmpty()) return checkLift(obj, lift)
    val largest = missing.fold(lift) { cabin, field -> cabin.withTape(field, Dimensions.MAX_CM) }
    val possible = checkLift(obj, largest)
    return if (!possible.fits && possible.limit != LiftLimit.ENTRY) possible
        else possible.copy(fits = false, marginCm = 0f, missing = missing.first())
}

fun checkLift(obj: Dimensions, lift: Lift): LiftVerdict {
    // No require(): the screen checks while the person types, and a check never crashes the app.
    // A half-typed size never fits (a NaN would otherwise lose every comparison and pass).
    if (!obj.isValid || !lift.isValid) return LiftVerdict(false, Carry.entries.first(), 0f, LiftLimit.DOOR_WIDTH, false)
    val all = Carry.entries.map { carry ->
        val across = obj.side(carry.across)
        val up = obj.side(carry.up)
        val along = obj.side(carry.along)
        val (floor, floorAngle) = liftFloor(across, along, lift.cabinWidthCm, lift.cabinDepthCm)
        val gaps = listOf(
            LiftLimit.DOOR_WIDTH to fitGap(lift.doorWidthCm - across),
            LiftLimit.DOOR_HEIGHT to fitGap(lift.doorHeightCm - up),
            LiftLimit.CABIN_HEIGHT to fitGap(lift.cabinHeightCm - up),
            LiftLimit.CABIN_FLOOR to floor,
        )
        val (staticLimit, staticMargin) = gaps.minBy { it.second }
        val (entry, entryAngle) = if (staticMargin >= 0f) liftEntry(across, along, lift) else staticMargin to floorAngle
        val limit = if (entry < staticMargin) LiftLimit.ENTRY else staticLimit
        val margin = if (limit == LiftLimit.ENTRY && entry < 0f) 0f else minOf(entry, staticMargin)
        val angle = if (entry < 0f) floorAngle else entryAngle
        LiftVerdict(entry >= 0f, carry, margin, limit, angle > 0f && angle < 90f, angle) to
            gaps.sumOf { minOf(it.second, 0f).toDouble() }
    }
    val fitting = all.map { it.first }.filter { it.fits }
    return if (fitting.isNotEmpty()) fitting.sortedWith(
        compareByDescending<LiftVerdict> { it.carry.isUpright }.thenByDescending { it.marginCm }.thenBy { it.carry.ordinal },
    ).first() else all.sortedWith(
        compareByDescending<Pair<LiftVerdict, Double>> { it.second }.thenBy { it.first.carry.ordinal },
    ).first().first
}
