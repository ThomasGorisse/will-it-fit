package com.gorisse.thomas.willitfit.fit

/** One side of the object. */
enum class Side { WIDTH, DEPTH, HEIGHT }

/**
 * How the object is carried through the opening: which side goes [across] the door, which one
 * stands [up], and which one goes [along] the way you walk. Listed from the most natural to the
 * least: standing on its feet first, then on its back or its side.
 */
enum class Carry(val across: Side, val up: Side, val along: Side) {
    UPRIGHT(Side.WIDTH, Side.HEIGHT, Side.DEPTH),
    UPRIGHT_SIDEWAYS(Side.DEPTH, Side.HEIGHT, Side.WIDTH),
    ON_ITS_SIDE(Side.HEIGHT, Side.WIDTH, Side.DEPTH),
    ON_ITS_SIDE_SIDEWAYS(Side.DEPTH, Side.WIDTH, Side.HEIGHT),
    ON_ITS_BACK(Side.WIDTH, Side.DEPTH, Side.HEIGHT),
    ON_ITS_BACK_SIDEWAYS(Side.HEIGHT, Side.DEPTH, Side.WIDTH);

    val isUpright: Boolean get() = up == Side.HEIGHT
}

fun Dimensions.side(side: Side): Float = when (side) {
    Side.WIDTH -> widthCm
    Side.DEPTH -> depthCm
    Side.HEIGHT -> heightCm
}

sealed interface CarryVerdict {
    val fits: Boolean
    val carry: Carry
    val marginCm: Float
    val isTight: Boolean get() = fits && marginCm < DoorVerdict.TIGHT_CM
}

/**
 * Prefer upright fits, then clearance. Each passage scores its own misses.
 * The first maximum keeps the declared carry order on ties.
 */
internal inline fun <V : CarryVerdict, S : Comparable<S>> bestIndoorCarry(
    evaluate: (Carry) -> Pair<V, S>,
): V = Carry.entries.map(evaluate).maxWith { (a, scoreA), (b, scoreB) ->
    when {
        a.fits != b.fits -> a.fits.compareTo(b.fits)
        !a.fits -> scoreA.compareTo(scoreB)
        a.carry.isUpright != b.carry.isUpright -> a.carry.isUpright.compareTo(b.carry.isUpright)
        else -> a.marginCm.compareTo(b.marginCm)
    }
}.first
