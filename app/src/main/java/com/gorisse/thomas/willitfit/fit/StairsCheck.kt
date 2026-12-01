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
        riseCm in 10f..30f && goingCm in 15f..40f
    val pitchDeg: Float get() = Math.toDegrees(atan((riseCm / goingCm).toDouble())).toFloat()

    companion object {
        val TYPICAL = Stairs(80f, 200f, 18f, 25f, turn = false)
        val TYPICAL_INCH = LengthUnit.CM_PER_INCH.let { Stairs(36 * it, 80 * it, 8 * it, 10 * it, turn = false) }
        fun typicalFor(unit: LengthUnit): Stairs = if (unit == LengthUnit.INCH) TYPICAL_INCH else TYPICAL
    }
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
        val widthGap = stairs.widthCm - across
        val headGap = minOf(clearance, if (stairs.turn) stairs.headroomCm else clearance) - obj.side(carry.up)
        val landing = if (stairs.turn) turn(stairs.widthCm, stairs.widthCm, minOf(across, stairs.widthCm)) else null
        val turnGap = landing?.let { it.longestCm - obj.side(carry.along) }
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
