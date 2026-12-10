package com.gorisse.thomas.willitfit.data

import com.gorisse.thomas.willitfit.fit.DimensionSource
import com.gorisse.thomas.willitfit.fit.Dimensions
import com.gorisse.thomas.willitfit.fit.Preset

/**
 * Sides as recent sizes and the person's things store them: width, depth and height in
 * centimetres, then the id of the object they started from, if any, separated by commas.
 */
internal object StoredSides {
    fun encode(dims: Dimensions): String =
        listOfNotNull(dims.widthCm, dims.depthCm, dims.heightCm, dims.presetId).joinToString(",")

    /** Typed sides, or null for a damaged entry. An id no object has any more is dropped. */
    fun decode(stored: String): Dimensions? {
        val sides = stored.split(',')
        if (sides.size !in 3..4) return null
        val w = sides[0].toFloatOrNull() ?: return null
        val d = sides[1].toFloatOrNull() ?: return null
        val h = sides[2].toFloatOrNull() ?: return null
        val preset = sides.getOrNull(3)?.takeIf { Preset.byId(it) != null }
        return Dimensions(w, d, h, source = DimensionSource.TYPED, presetId = preset)
    }
}
