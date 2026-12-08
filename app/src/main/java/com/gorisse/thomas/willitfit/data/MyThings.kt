package com.gorisse.thomas.willitfit.data

import com.gorisse.thomas.willitfit.fit.DimensionSource
import com.gorisse.thomas.willitfit.fit.Dimensions
import com.gorisse.thomas.willitfit.fit.Preset
import java.net.URLDecoder
import java.net.URLEncoder

/** One of the person's own things, by the name they gave it ("Grandma's sofa"). Sides in centimetres. */
data class Thing(val name: String, val dims: Dimensions)

/**
 * The things the person keeps for moving day, in the order they were added. On the phone only.
 * Stored one per line: the name, URL-encoded so no name can break the line, then the sides.
 */
object MyThings {
    const val MAX = 30
    const val MAX_NAME = 40

    fun cleanName(name: String): String = name.trim().replace(Regex("\\s+"), " ").take(MAX_NAME)

    /** Adds [thing] at the end, or replaces the one of the same name (case aside). */
    fun add(things: List<Thing>, thing: Thing): List<Thing> {
        val name = cleanName(thing.name)
        if (name.isEmpty() || !thing.dims.isValid) return things
        val entry = Thing(name, thing.dims.copy(source = DimensionSource.TYPED))
        val i = things.indexOfFirst { it.name.equals(name, ignoreCase = true) }
        return if (i >= 0) things.toMutableList().also { it[i] = entry } else (things + entry).take(MAX)
    }

    /** A saved object has the same name (or its free suffix) and all three exact sides. */
    fun contains(things: List<Thing>, name: String, dims: Dimensions): Boolean {
        val cleaned = cleanName(name)
        return dims.isValid && cleaned.isNotEmpty() && things.any {
            named(cleanName(it.name), cleaned) && it.dims.widthCm == dims.widthCm &&
                it.dims.depthCm == dims.depthCm && it.dims.heightCm == dims.heightCm
        }
    }

    /** Recognises the free name keep() gave this object, shortened for the suffix if needed. */
    private fun named(saved: String, name: String): Boolean {
        if (saved.equals(name, ignoreCase = true)) return true
        val suffix = Regex(" \\(\\d+\\)$").find(saved) ?: return false
        val base = saved.substring(0, suffix.range.first)
        return base.isNotEmpty() && name.startsWith(base, ignoreCase = true) &&
            (base.equals(name, ignoreCase = true) || saved.length >= MAX_NAME - 1)
    }

    /**
     * Keeps an object that came with a name it did not choose (a listing's): never over another
     * thing. The same name with the same sides is already kept; a name taken by other sides gets
     * " (2)", " (3)"… Null when it cannot be kept: the list is full, or the sides are not valid.
     */
    fun keep(things: List<Thing>, name: String, dims: Dimensions): List<Thing>? {
        if (!dims.isValid) return null
        val base = cleanName(name).ifEmpty { return null }
        if (contains(things, base, dims)) return things
        if (things.size >= MAX) return null
        val free = suggestedName(things, base).ifEmpty { return null }
        return add(things, Thing(free, dims.copy(source = DimensionSource.TYPED)))
    }

    /** A default name must never replace another thing, even when shortened for a suffix. */
    fun suggestedName(things: List<Thing>, name: String): String {
        val base = cleanName(name).ifEmpty { return "" }
        if (canName(things, base)) return base
        for (n in 2..MAX + 1) {
            val tag = " ($n)"
            val candidate = base.take(MAX_NAME - tag.length).trimEnd() + tag
            if (canName(things, candidate)) return candidate
        }
        return ""
    }

    fun proposedName(things: List<Thing>, typedName: String, defaultName: String): String =
        cleanName(typedName).ifEmpty { suggestedName(things, defaultName) }

    fun hasNameConflict(things: List<Thing>, typedName: String): Boolean =
        cleanName(typedName).isNotEmpty() && !canName(things, typedName)

    fun remove(things: List<Thing>, name: String): List<Thing> = things.filterNot { it.name == name }

    fun canName(things: List<Thing>, name: String, exceptName: String? = null): Boolean {
        val cleaned = cleanName(name)
        return cleaned.isNotEmpty() && things.none {
            it.name != exceptName && it.name.equals(cleaned, ignoreCase = true)
        }
    }

    /** Renaming keeps the dimensions and insertion position, without replacing another thing. */
    fun rename(things: List<Thing>, oldName: String, name: String): List<Thing> {
        if (!canName(things, name, exceptName = oldName)) return things
        return things.map { if (it.name == oldName) it.copy(name = cleanName(name)) else it }
    }

    fun encode(things: List<Thing>): String = things.joinToString("\n") { t ->
        val sides = listOfNotNull(t.dims.widthCm, t.dims.depthCm, t.dims.heightCm, t.dims.presetId).joinToString(",")
        URLEncoder.encode(t.name, "UTF-8") + "|" + sides
    }

    /** A damaged line does not hide the other things. */
    fun decode(stored: String?): List<Thing> {
        var things = emptyList<Thing>()
        stored?.lineSequence()?.forEach { line ->
            val bar = line.indexOf('|')
            if (bar <= 0) return@forEach
            val name = runCatching { URLDecoder.decode(line.substring(0, bar), "UTF-8") }.getOrNull() ?: return@forEach
            val sides = line.substring(bar + 1).split(',')
            if (sides.size !in 3..4) return@forEach
            val w = sides[0].toFloatOrNull() ?: return@forEach
            val d = sides[1].toFloatOrNull() ?: return@forEach
            val h = sides[2].toFloatOrNull() ?: return@forEach
            val preset = sides.getOrNull(3)?.takeIf { Preset.byId(it) != null }
            things = add(things, Thing(name, Dimensions(w, d, h, source = DimensionSource.TYPED, presetId = preset)))
        }
        return things
    }
}
