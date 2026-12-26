package com.gorisse.thomas.willitfit.data

import com.gorisse.thomas.willitfit.fit.DimensionSource
import com.gorisse.thomas.willitfit.fit.Dimensions
import com.gorisse.thomas.willitfit.fit.mayHaveLegs
import com.gorisse.thomas.willitfit.fit.standing
import com.gorisse.thomas.willitfit.fit.withoutLegs
import java.net.URLDecoder
import java.net.URLEncoder

/** Only the editor can explain a fit that depends on taking the legs off.
 * The checklist, reminders and older apps always see the full standing height in [dims]. */
data class Thing(val name: String, val dims: Dimensions, val legs: SavedLegs?) {
    constructor(name: String, dims: Dimensions, legsOffCm: Float = dims.legsOffCm, legsGuessed: Boolean = dims.legsGuessed) :
        this(name, dims.standing(), SavedLegs(legsOffCm, legsGuessed).takeIf {
            dims.mayHaveLegs && dims.withoutLegs(legsOffCm).legsOffCm > 0f
        })
}

data class SavedLegs(val cm: Float, val guessed: Boolean)

/**
 * The things the person keeps for moving day, in the order they were added. On the phone only.
 * The name, URL-encoded so no name can break the line, then the sides. Optional legs follow.
 */
object MyThings {
    const val MAX = 30
    const val MAX_NAME = 40

    fun cleanName(name: String): String = name.trim().replace(Regex("\\s+"), " ").take(MAX_NAME)

    /** Adds [thing] at the end, or replaces the one of the same name (case aside). */
    fun add(things: List<Thing>, thing: Thing): List<Thing> {
        val name = cleanName(thing.name)
        if (name.isEmpty() || !thing.dims.isValid) return things
        val entry = thing.copy(name = name, dims = thing.dims.copy(source = DimensionSource.TYPED))
        val i = things.indexOfFirst { it.name.equals(name, ignoreCase = true) }
        return if (i >= 0) things.toMutableList().also { it[i] = entry } else (things + entry).take(MAX)
    }

    fun contains(things: List<Thing>, name: String, dims: Dimensions): Boolean = contains(things, Thing(name, dims))

    /** Keep different ways of carrying the same object distinct, including guesses. */
    fun contains(things: List<Thing>, thing: Thing): Boolean {
        val cleaned = cleanName(thing.name)
        val dims = thing.dims
        return dims.isValid && cleaned.isNotEmpty() && things.any {
            named(cleanName(it.name), cleaned) && it.legs == thing.legs && it.dims.widthCm == dims.widthCm &&
                it.dims.depthCm == dims.depthCm && it.dims.heightCm == dims.heightCm
        }
    }

    /** Recognises the free name keep() gave this object: exactly its shortened name plus " (n)". */
    private fun named(saved: String, name: String): Boolean {
        if (saved.equals(name, ignoreCase = true)) return true
        val tag = Regex(" \\(\\d+\\)$").find(saved)?.value ?: return false
        return saved.equals(name.take(MAX_NAME - tag.length).trimEnd() + tag, ignoreCase = true)
    }

    /**
     * Keeps an object that came with a name it did not choose (a listing's): never over another
     * thing. The same name with the same sides is already kept; a name taken by other sides gets
     * " (2)", " (3)"… Null when it cannot be kept: the list is full, or the sides are not valid.
     */
    fun keep(things: List<Thing>, name: String, dims: Dimensions): List<Thing>? {
        if (!dims.isValid || !dims.standing().isValid) return null
        val base = cleanName(name).ifEmpty { return null }
        if (contains(things, base, dims)) return things
        if (things.size >= MAX) return null
        val free = suggestedName(things, base).ifEmpty { return null }
        return add(things, Thing(free, dims))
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
        val name = URLEncoder.encode(t.name, "UTF-8")
        val sides = StoredSides.encode(t.dims)
        val line = "$name|$sides"
        // Old readers skip lines without a bar. Bind the extra line to this exact object.
        val legs = t.legs ?: return@joinToString line
        "$line\nlegs:$name:$sides:${legs.cm}:${if (legs.guessed) "guess" else "measured"}"
    }

    /** A damaged line does not hide the other things. */
    fun decode(stored: String?): List<Thing> {
        var things = emptyList<Thing>()
        val lines = stored?.lines() ?: return emptyList()
        lines.forEachIndexed { index, line ->
            val bar = line.indexOf('|')
            if (bar <= 0) return@forEachIndexed
            val encoded = line.substring(0, bar)
            val name = runCatching { URLDecoder.decode(encoded, "UTF-8") }.getOrNull() ?: return@forEachIndexed
            val sides = line.substring(bar + 1)
            val dims = StoredSides.decode(sides) ?: return@forEachIndexed
            val fields = lines.getOrNull(index + 1)?.split(':')
            val cm = if (fields?.size == 5 && fields[0] == "legs" && fields[1] == encoded && fields[2] == sides &&
                (fields[4] == "guess" || fields[4] == "measured")) fields[3].toFloatOrNull() else null
            things = add(things, Thing(name, dims, cm ?: 0f, legsGuessed = fields?.getOrNull(4) == "guess"))
        }
        return things
    }
}
