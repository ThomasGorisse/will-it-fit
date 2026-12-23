package com.gorisse.thomas.willitfit.fit

import java.net.URLDecoder
import java.util.Locale

/** The space a check was about. */
enum class Space(val key: String) { DOOR("door"), BOOT("boot"), HALL("hall"), LIFT("lift"), STAIRS("stairs") }

/**
 * A check, as a link carries it: the object, and the door, boot, hallway, lift or stairs it was checked
 * against. Sizes travel as centimetres with at most three decimals, readable by older apps;
 * the receiver reads them in their own unit.
 * [unit] is the sender's, only for the web page that shows the sizes as they were typed.
 *
 * The link is the share text's: `https://thomasgorisse.github.io/willitfit/check/#o=220x95x85&door=80x204`.
 * The sizes ride after the "#", which a browser never sends: opening the page tells the site
 * nothing about them. The app opens the link straight into the same check. Without the app, the
 * page offers Play, whose install referrer brings the same sizes to the first launch.
 */
data class SharedCheck(
    val dims: Dimensions,
    val space: Space? = null,
    val door: Door? = null,
    val boot: Boot? = null,
    val hall: Hall? = null,
    val lift: Lift? = null,
    val stairs: Stairs? = null,
    val unit: LengthUnit = LengthUnit.CM,
    val bootPresetId: String? = CarCatalogue.matching(boot)?.id,
) {
    /** The sizes as the link carries them, without "#". Keys are short: the link goes into a chat message. */
    fun query(): String = buildList {
        val precise = mutableListOf<String>()
        fun addSizes(key: String, vararg cm: Float) {
            val rounded = join(*cm)
            add("$key=$rounded")
            if (rounded.split('x').map { it.toFloat() } != cm.toList()) {
                precise += "$key:" + cm.joinToString("x") { it.toString() }
            }
        }
        addSizes("o", dims.widthCm, dims.depthCm, dims.heightCm)
        dims.presetId?.let { add("p=$it") }
        // "o" is the object as carried, so an app or a page that does not know "legs" gives the same answer.
        if (dims.legsOffCm > 0f) {
            addSizes("legs", dims.legsOffCm)
            if (dims.legsGuessed) add("legsGuess=1")
        }
        when (space) {
            Space.DOOR -> door?.let { addSizes("door", it.widthCm, it.heightCm) }
            Space.BOOT -> boot?.let {
                addSizes("boot", it.openingWidthCm, it.openingHeightCm, it.lengthCm, it.widthCm, it.heightCm)
                it.seatsDownLengthCm?.let { length -> addSizes("bootDown", length) }
                CarCatalogue.byId(bootPresetId)?.takeIf { preset -> preset.boot == it }?.let { preset ->
                    add("bootId=${preset.id}")
                }
            }
            Space.HALL -> hall?.let { addSizes("hall", it.widthCm, it.turnWidthCm, it.ceilingCm) }
            Space.LIFT -> lift?.let { addSizes("lift", it.doorWidthCm, it.doorHeightCm, it.cabinWidthCm, it.cabinDepthCm, it.cabinHeightCm) }
            Space.STAIRS -> stairs?.let { addSizes("stairs", it.widthCm, it.headroomCm, it.riseCm, it.goingCm, if (it.turn) 1f else 0f) }
            null -> Unit
        }
        if (precise.isNotEmpty()) add("exact=" + precise.joinToString("~"))
        if (unit == LengthUnit.INCH) add("u=in")
    }.joinToString("&")

    fun link(exampleSpace: Boolean = false): String {
        val payload = if (exampleSpace) SharedCheck(dims, unit = unit) else this
        return "$LINK_BASE#${payload.query()}"
    }

    companion object {
        const val HOST = "thomasgorisse.github.io"
        const val PATH = "/willitfit/check/"
        const val LINK_BASE = "https://$HOST$PATH"

        /** At most this many characters are read: a link is short, anything longer is not ours. */
        private const val MAX_QUERY = 512

        /**
         * Reads a link's sizes ("o=…&door=…", with or without its "#" or "?"), or Play's install
         * referrer, where it sits next to utm_source. Null when it carries no valid object; a
         * space that does not read is left out, the object alone still opens.
         */
        fun parse(query: String?): SharedCheck? {
            if (query.isNullOrBlank() || query.length > MAX_QUERY) return null
            val params = query.removePrefix("#").removePrefix("?").split('&').mapNotNull { pair ->
                val i = pair.indexOf('=')
                if (i <= 0) return@mapNotNull null
                val key = pair.substring(0, i)
                val value = runCatching { URLDecoder.decode(pair.substring(i + 1), "UTF-8") }.getOrNull()
                    ?: return@mapNotNull null
                key to value
            }.toMap().toMutableMap()
            val exactKeys = restorePrecision(params)
            val o = numbers(params["o"], 3) ?: return null
            val preset = Preset.byId(params["p"])
            val carried = Dimensions(o[0], o[1], o[2])
            if (!carried.isValid) return null
            // Recognised on its legs, as the preset is, then carried without them again.
            val legs = numbers(params["legs"], 1)?.first()?.takeIf {
                it in Legs.RANGE_CM && carried.heightCm + it <= Dimensions.MAX_CM
            }
            val typed = if (legs == null) carried else carried.copy(heightCm = carried.heightCm + legs)
            // The preset's name comes along only while the sizes are still the preset's.
            // Older links rounded to the tenth: keep their preset names readable too.
            fun near(a: Float, b: Float) = kotlin.math.abs(a - b) < 0.06f
            val isPreset = preset != null && LengthUnit.entries.map { preset.dimensionsIn(it) }.any {
                near(it.widthCm, typed.widthCm) && near(it.depthCm, typed.depthCm) && near(it.heightCm, typed.heightCm)
            }
            // Its name only, and always one: as PRESET, or nameless sizes that happen to be a
            // preset's, the receiver's unit would round them again (87 in is not 220 cm) and the
            // check would no longer be the one that was sent.
            val name = if (preset != null && isPreset) preset.id else typed.withMatchingPreset().presetId
            val dims = carried.copy(presetId = name, legsOffCm = legs ?: 0f, legsGuessed = legs != null && params["legsGuess"] == "1")
            val unit = if (params["u"] == "in") LengthUnit.INCH else LengthUnit.CM
            numbers(params["door"], 2)?.let { Door(it[0], it[1]) }?.takeIf { it.isValid }?.let {
                return SharedCheck(dims, Space.DOOR, door = it, unit = unit)
            }
            numbers(params["boot"], 5)?.let {
                // A malformed optional extension must not discard an otherwise valid old check.
                val down = numbers(params["bootDown"], 1)?.firstOrNull()
                    ?.takeIf { cm -> cm in Dimensions.MIN_CM..Dimensions.MAX_CM }
                Boot(it[0], it[1], it[2], it[3], it[4], down)
            }?.takeIf { it.isValid }?.let { received ->
                // Restore catalog Float precision only when its sizes serialize to this same link.
                // A revised vehicle or an old tenth-rounded link keeps its own dimensions.
                val preset = CarCatalogue.byId(params["bootId"])?.takeIf { candidate ->
                    fun sameSizes(boot: Boot) = if ("boot" in exactKeys || "bootDown" in exactKeys)
                        boot.copy(fallback = emptySet()) == received else boot.linkSizes() == received.linkSizes()
                    val original = candidate.boot
                    if (sameSizes(original)) return@takeIf true
                    // Older Android links carried the estate lengths for missing catalogue values.
                    // Only recognise that exact record, never discard an unrelated personal edit.
                    candidate.preset == null && original.fallback.isNotEmpty() && sameSizes(original.copy(
                        lengthCm = if (TapeTarget.BOOT_LENGTH in original.fallback) 105.5f else original.lengthCm,
                        seatsDownLengthCm = original.seatsDownLengthCm ?: 183.6f,
                    ))
                } ?: CarCatalogue.matching(received)
                return SharedCheck(dims, Space.BOOT, boot = preset?.boot ?: received, unit = unit, bootPresetId = preset?.id)
            }
            numbers(params["hall"], 3)?.let { Hall(it[0], it[1], it[2]) }?.takeIf { it.isValid }?.let {
                return SharedCheck(dims, Space.HALL, hall = it, unit = unit)
            }
            numbers(params["lift"], 5)?.let { Lift(it[0], it[1], it[2], it[3], it[4]) }?.takeIf { it.isValid }?.let {
                return SharedCheck(dims, Space.LIFT, lift = it, unit = unit)
            }
            numbers(params["stairs"], 5)?.takeIf { it[4] == 0f || it[4] == 1f }
                ?.let { Stairs(it[0], it[1], it[2], it[3], it[4] == 1f) }?.takeIf { it.isValid }?.let {
                    return SharedCheck(dims, Space.STAIRS, stairs = it, unit = unit)
                }
            return SharedCheck(dims, unit = unit)
        }

        /** Accept extra digits only for fields present in the old link and rounding back to those sizes. */
        private fun restorePrecision(params: MutableMap<String, String>): Set<String> {
            val counts = mapOf("o" to 3, "legs" to 1, "door" to 2, "boot" to 5, "bootDown" to 1,
                "hall" to 3, "lift" to 5, "stairs" to 5)
            val exact = mutableMapOf<String, String>()
            for (group in params["exact"]?.split('~') ?: return emptySet()) {
                val key = group.substringBefore(':')
                val count = counts[key] ?: return emptySet()
                if (key in exact) return emptySet()
                val value = group.substringAfter(':', "")
                val sizes = numbers(value, count) ?: return emptySet()
                val lengths = if (key == "stairs") sizes.dropLast(1) else sizes
                if (lengths.any { it !in Dimensions.MIN_CM..Dimensions.MAX_CM }) return emptySet()
                if (key == "stairs" && sizes.last() !in listOf(0f, 1f)) return emptySet()
                if (key == "stairs" && !Stairs(sizes[0], sizes[1], sizes[2], sizes[3], false).isValid) return emptySet()
                if (join(*sizes.toFloatArray()) != params[key]) return emptySet()
                exact[key] = value
            }
            params.putAll(exact)
            return exact.keys
        }

        private fun numbers(text: String?, count: Int): List<Float>? {
            val parts = text?.split('x') ?: return null
            if (parts.size != count) return null
            val values = parts.map { part ->
                if (part.isEmpty() || part.length > 16 || !part.all { it.isDigit() || it == '.' }) return null
                part.toFloatOrNull()?.takeIf { it.isFinite() } ?: return null
            }
            return values
        }

        private fun Boot.linkSizes(): String =
            join(openingWidthCm, openingHeightCm, lengthCm, widthCm, heightCm) +
                (seatsDownLengthCm?.let { "&" + join(it) } ?: "")

        /** 3.6.0 accepts at most seven characters per size: 999.999 is the longest below 1000. */
        private fun join(vararg cm: Float): String = cm.joinToString("x") {
            String.format(Locale.ROOT, "%.3f", it).trimEnd('0').trimEnd('.')
        }
    }
}
