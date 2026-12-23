package com.gorisse.thomas.willitfit.fit

import kotlin.math.roundToInt

/**
 * The oldest trick in furniture delivery: the legs come off, and the object is that much lower.
 *
 * Tilting a sofa is not offered: worked out on its real outline (arms 60 cm, back 20 cm thick), a
 * 95 × 85 cm sofa still needs 85 cm however it is turned. Without 12 cm of legs it needs 73.
 */
object Legs {
    /** What a sofa usually stands on, and what the 3D sofas do. Always shown as typical, to be changed. */
    const val TYPICAL_CM = 12f

    /** [TYPICAL_CM] as [unit] says it: 12 cm, or 5 in. */
    fun typicalCm(unit: LengthUnit): Float =
        if (unit == LengthUnit.CM) TYPICAL_CM else unit.toCm(kotlin.math.round(unit.fromCm(TYPICAL_CM)))

    /**
     * The whole number shown for [cm] of legs. A guess is the least that makes the answer a yes: it is
     * never rounded down, or 24 cm would read "9 in or taller" when 9 in are not enough.
     */
    fun shown(cm: Float, unit: LengthUnit, guessed: Boolean): Int = unit.fromCm(cm).let {
        if (guessed) kotlin.math.ceil(it - 0.01f).toInt() else it.roundToInt()
    }

    /** Legs outside this are not legs: under it nothing changes, over it it is a base or a frame. */
    val RANGE_CM = 1f..25f
}

/** The object as it is carried once [cm] of legs are off. It keeps its name and its other sides. */
fun Dimensions.withoutLegs(cm: Float, guessed: Boolean = false): Dimensions = standing().let { whole ->
    if (cm !in Legs.RANGE_CM || whole.heightCm - cm < Dimensions.MIN_CM) whole
    else whole.copy(heightCm = whole.heightCm - cm, legsOffCm = cm, legsGuessed = guessed)
}

/** The object on its legs again: itself when none were taken off. */
fun Dimensions.standing(): Dimensions =
    if (legsOffCm == 0f) this else copy(heightCm = heightCm + legsOffCm, legsOffCm = 0f, legsGuessed = false)

/**
 * The legs taken off when the person accepts an offer made for [offeredCm]: the usual height when it
 * does at least as well, else the one offered, so that the answer is never worse than what was said.
 */
fun Dimensions.legsTakenOff(offeredCm: Float, unit: LengthUnit): Float {
    // A low object may not be able to lose the typical height.
    val typical = Legs.typicalCm(unit)
    return if (withoutLegs(typical).legsOffCm > 0f) maxOf(offeredCm, typical) else offeredCm
}

/** Objects that may stand on legs that come off: sofas, and what someone typed or shared. */
val Dimensions.mayHaveLegs: Boolean get() = shape == Shape.SOFA || shape == Shape.BOX

/**
 * The least height of legs, in whole [unit]s, whose removal turns a "no" into a "yes" for [fits].
 * Null when it already fits, when the object has no legs to take off, or when no legs are that tall:
 * the app then says no, and nothing more.
 */
fun Dimensions.legsToRemove(unit: LengthUnit = LengthUnit.CM, fits: (Dimensions) -> Boolean): Float? {
    val whole = standing()
    if (!whole.isValid || !whole.mayHaveLegs || fits(whole)) return null
    // Lower is never harder: when the tallest legs are not enough, no others are.
    val tallest = whole.withoutLegs(minOf(Legs.RANGE_CM.endInclusive, whole.heightCm - Dimensions.MIN_CM))
    if (tallest.legsOffCm == 0f || !fits(tallest)) return null
    val step = unit.toCm(1f)
    return generateSequence(1) { it + 1 }.map { it * step }
        .takeWhile { it <= Legs.RANGE_CM.endInclusive && whole.heightCm - it >= Dimensions.MIN_CM }
        .firstOrNull { it >= Legs.RANGE_CM.start && fits(whole.withoutLegs(it)) }
}
