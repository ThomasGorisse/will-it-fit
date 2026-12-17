package com.gorisse.thomas.willitfit.fit

import kotlin.math.atan
import kotlin.math.cos

/**
 * Clear staircase dimensions in centimetres, with headroom measured vertically from a step nose.
 * Straight flights and quarter landings only: winders and spiral stairs are not covered.
 * A removable banister provides extra width only once removed. The landing uses the same
 * headroom as the flight, conservatively, and the hall turn model for two equal-width passages.
 */
data class Stairs(
    val widthCm: Float,
    val headroomCm: Float,
    val riseCm: Float,
    val goingCm: Float,
    val turn: Boolean,
) {
    val isValid: Boolean get() = listOf(widthCm, headroomCm, riseCm, goingCm)
        .all { it.isFinite() && it in Dimensions.MIN_CM..Dimensions.MAX_CM } &&
        riseCm in RISE_CM && goingCm in GOING_CM
    val pitchDeg: Float get() = Math.toDegrees(atan((riseCm / goingCm).toDouble())).toFloat()

    companion object {
        /** A step a person can climb: lower or higher, deeper or shallower, it is not a stair. */
        val RISE_CM = 10f..30f
        val GOING_CM = 15f..40f

        val TYPICAL = Stairs(80f, 200f, 18f, 25f, turn = false)
        val TYPICAL_INCH = LengthUnit.CM_PER_INCH.let { Stairs(36 * it, 80 * it, 8 * it, 10 * it, turn = false) }
        fun typicalFor(unit: LengthUnit): Stairs = if (unit == LengthUnit.INCH) TYPICAL_INCH else TYPICAL
    }
}

/** Stairs as they were saved, and whether their width and headroom are the person's own. */
data class SavedStairs(val stairs: Stairs, val measured: Boolean)

/**
 * Reads saved stairs back: each size as it was stored, or null when it never was.
 *
 * Before 3.3.2 a step outside its range was saved as typed. Such stairs are not thrown away for
 * the typical ones, which would trade a narrow measured width for a wider one and let through
 * what does not pass: every size that still stands is kept, only the ones that cannot be are
 * replaced by [typical]'s.
 *
 * They still count as measured while the width and the headroom are the ones typed, which is
 * what stops an object: unmeasured stairs are left out of My home and of a listing's answer,
 * and a 70 cm cube would get into a home whose stairs are 65 cm wide. Only a step that could
 * not be is then the typical one.
 */
fun savedStairs(
    widthCm: Float?, headroomCm: Float?, riseCm: Float?, goingCm: Float?, turn: Boolean, typical: Stairs,
): SavedStairs {
    if (widthCm == null) return SavedStairs(typical, measured = false)
    val stored = Stairs(widthCm, headroomCm ?: typical.headroomCm, riseCm ?: typical.riseCm, goingCm ?: typical.goingCm, turn)
    if (stored.isValid) return SavedStairs(stored, measured = true)
    fun length(cm: Float, fallback: Float) =
        cm.takeIf { it.isFinite() && it in Dimensions.MIN_CM..Dimensions.MAX_CM } ?: fallback
    val flightStands = length(stored.widthCm, Float.NaN) == stored.widthCm && length(stored.headroomCm, Float.NaN) == stored.headroomCm
    return SavedStairs(
        Stairs(
            widthCm = length(stored.widthCm, typical.widthCm),
            headroomCm = length(stored.headroomCm, typical.headroomCm),
            riseCm = stored.riseCm.takeIf { it in Stairs.RISE_CM } ?: typical.riseCm,
            goingCm = stored.goingCm.takeIf { it in Stairs.GOING_CM } ?: typical.goingCm,
            turn = turn,
        ),
        measured = flightStands,
    )
}

enum class StairsLimit { WIDTH, HEADROOM, TURN }

data class StairsVerdict(
    val fits: Boolean,
    val carry: Carry,
    val marginCm: Float,
    val limit: StairsLimit,
    val pitchDeg: Float,
    val turnAngleDeg: Float,
) {
    val isTight: Boolean get() = fits && marginCm < DoorVerdict.TIGHT_CM
}

/** Resting on the step noses, tilted along the flight; carried level around a landing. */
fun checkStairs(obj: Dimensions, stairs: Stairs): StairsVerdict {
    // Checking continues during typing: invalid and half-entered sizes never pass or throw.
    if (!obj.isValid || !stairs.isValid) return StairsVerdict(false, Carry.entries.first(), 0f, StairsLimit.WIDTH, 0f, 0f)
    val pitch = stairs.pitchDeg
    val clearance = stairs.headroomCm * cos(Math.toRadians(pitch.toDouble())).toFloat()
    val all = Carry.entries.map { carry ->
        val across = obj.side(carry.across)
        val widthGap = fitGap(stairs.widthCm - across)
        val headGap = fitGap(minOf(clearance, if (stairs.turn) stairs.headroomCm else clearance) - obj.side(carry.up))
        val landing = if (stairs.turn) turn(stairs.widthCm, stairs.widthCm, minOf(across, stairs.widthCm)) else null
        val turnGap = landing?.let { fitGap(it.longestCm - obj.side(carry.along)) }
        val gaps = listOfNotNull(
            StairsLimit.HEADROOM to headGap,
            StairsLimit.WIDTH to widthGap,
            if (widthGap >= 0f) turnGap?.let { StairsLimit.TURN to it } else null,
        )
        val (limit, margin) = gaps.minBy { it.second }
        val missing = listOfNotNull(widthGap, headGap, turnGap)
            .sumOf { minOf(it, 0f).toDouble() }
        StairsVerdict(margin >= 0f, carry, margin, limit, pitch, landing?.angleDeg ?: 0f) to missing
    }
    val fitting = all.map { it.first }.filter { it.fits }
    return if (fitting.isNotEmpty()) fitting.sortedWith(
        compareByDescending<StairsVerdict> { it.carry.isUpright }.thenByDescending { it.marginCm }.thenBy { it.carry.ordinal },
    ).first() else all.sortedWith(
        compareByDescending<Pair<StairsVerdict, Double>> { it.second }.thenBy { it.first.carry.ordinal },
    ).first().first
}
