package com.gorisse.thomas.willitfit.fit

/** The clear opening of a door, frame to frame, in centimetres. */
data class Door(val widthCm: Float, val heightCm: Float) {
    val isValid: Boolean
        get() = validLengths(widthCm, heightCm)

    companion object {
        /** A common interior door in Europe: 83 cm leaf, about 78 × 200 cm of clear opening. */
        val TYPICAL = Door(widthCm = 78f, heightCm = 200f)

        /**
         * A common interior door in the US: 32 in leaf, about 30 × 80 in of clear opening. Typed
         * in whole inches, as people there measure it.
         */
        val TYPICAL_INCH = Door(widthCm = 30 * LengthUnit.CM_PER_INCH, heightCm = 80 * LengthUnit.CM_PER_INCH)

        /** The typical door where people measure in [unit]. */
        fun typicalFor(unit: LengthUnit): Door = if (unit == LengthUnit.INCH) TYPICAL_INCH else TYPICAL
    }
}

enum class DoorLimit { WIDTH, HEIGHT }

data class DoorVerdict(
    override val fits: Boolean,
    override val carry: Carry,
    override val marginCm: Float,
    val limit: DoorLimit = DoorLimit.WIDTH,
) : CarryVerdict {
    companion object {
        const val TIGHT_CM = 2f
    }
}

/** Straight through without tilting. The width wins a tie between the two clearances. */
fun checkDoor(obj: Dimensions, door: Door): DoorVerdict = bestIndoorCarry { carry ->
    val width = door.widthCm - obj.side(carry.across)
    val height = door.heightCm - obj.side(carry.up)
    val margin = minOf(width, height)
    val limit = if (width <= height) DoorLimit.WIDTH else DoorLimit.HEIGHT
    DoorVerdict(margin >= 0f, carry, margin, limit) to margin
}
