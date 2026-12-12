package com.gorisse.thomas.willitfit.fit

import org.json.JSONObject
import java.text.Normalizer
import java.util.Locale

/** A selectable car; legacy presets retain their public keys and exact figures. */
data class BootCar(
    val id: String,
    val name: String,
    val years: String,
    val boot: Boot,
    val estimated: Set<BootMeasure>,
    val sources: List<CarSource>,
    val preset: BootPreset? = null,
    val aliases: List<String> = emptyList(),
) {
    val title: String get() = listOf(name, years).filter { it.isNotBlank() }.joinToString(" · ")
}

data class CarSource(val name: String, val url: String)

object CarCatalogue {
    // Installed by Application without opening the asset. The JVM tests use the same source file.
    internal var readJson: () -> String = {
        CarCatalogue::class.java.getResourceAsStream("/cars.json")!!.bufferedReader().use { it.readText() }
    }
    val cars: List<BootCar> by lazy { parse(readJson()) }
    val presets: List<BootCar> by lazy {
        BootPreset.entries.map { BootCar(it.id, it.name, "", it.boot, it.estimated,
            it.sourceUrl?.let { url -> listOf(CarSource(when (it) {
                BootPreset.F150 -> "Ford"
                BootPreset.VAN_6M3 -> "Renault"
                else -> "RiDC"
            }, url)) } ?: emptyList(), preset = it) }
    }
    fun byId(id: String?): BootCar? = id?.let { key ->
        presets.firstOrNull { it.id == key } ?: cars.firstOrNull { it.id == key }
    }
    fun matching(boot: Boot?): BootCar? = boot?.let { value ->
        presets.firstOrNull { it.boot == value } ?: cars.firstOrNull { it.boot == value }
    }

    internal fun parse(json: String): List<BootCar> {
        val entries = JSONObject(json).getJSONArray("cars")
        return (0 until entries.length()).map { i ->
            val car = entries.getJSONObject(i)
            val dims = car.getJSONObject("dims")
            val estimated = mutableSetOf<BootMeasure>()
            val sources = mutableListOf<CarSource>()
            fun figure(key: String, field: BootMeasure, fallback: Float?): Float? {
                val value = dims.optJSONObject(key)
                if (value == null || value.optBoolean("estimated", false)) estimated += field
                if (value != null) sources += CarSource(value.getString("source"), value.getString("url"))
                return value?.getDouble("cm")?.toFloat() ?: fallback
            }
            // Same typical estate used by the existing boot editor; never invent a measured figure.
            val typical = BootPreset.ESTATE.boot
            val boot = Boot(
                figure("openingWidth", BootMeasure.OPENING_WIDTH, typical.openingWidthCm)!!,
                figure("openingHeight", BootMeasure.OPENING_HEIGHT, typical.openingHeightCm)!!,
                figure("floorLengthSeatsUp", BootMeasure.LENGTH, typical.lengthCm)!!,
                figure("floorWidth", BootMeasure.WIDTH, typical.widthCm)!!,
                figure("height", BootMeasure.HEIGHT, typical.heightCm)!!,
                figure("floorLengthSeatsDown", BootMeasure.SEATS_DOWN_LENGTH, typical.seatsDownLengthCm),
            )
            val aliases = car.optJSONArray("aliases")
            BootCar(car.getString("id"), "${car.getString("make")} ${car.getString("model")}",
                car.getString("years"), boot, estimated, sources.distinct(),
                aliases = (0 until (aliases?.length() ?: 0)).map { aliases!!.getString(it) })
        }
    }

    /** All tokens must match. A year matches the generation's inclusive range. */
    fun search(query: String, presetNames: Map<String, String> = emptyMap(), saved: BootCar? = null): List<BootCar> {
        val tokens = normalize(query).split(' ').filter { it.isNotBlank() }.map { when (it) {
            "vw" -> "volkswagen"
            "chevy" -> "chevrolet"
            "merc" -> "mercedes"
            "beemer", "bimmer" -> "bmw"
            else -> it
        } }
        if (tokens.isEmpty()) return (listOfNotNull(saved) + presets + cars).distinctBy { it.id }
        fun score(car: BootCar): Int? {
            val key = searchKey(car, presetNames[car.id] ?: car.name)
            val words = key.words
            val compact = key.compact
            val alias = key.aliases
            val years = key.years
            var score = 0
            for (token in tokens) {
                score += when {
                    token.length == 4 && token.toIntOrNull() != null && years.isNotEmpty() ->
                        if (token.toInt() in years.first()..years.last()) 8 else return null
                    token in words || token in alias -> 10
                    words.any { it.startsWith(token) } -> 6
                    compact.contains(token) || alias.any { it.replace(" ", "").contains(token) } -> 3
                    else -> return null
                }
            }
            // Exact generations take priority over the legacy shortcut rows.
            return score + if (car.preset == null) 20 else 0
        }
        return (cars + presets).mapNotNull { car -> score(car)?.let { car to it } }
            .sortedWith(compareByDescending<Pair<BootCar, Int>> { it.second }
                .thenBy { if (it.first.preset == null) 0 else 1 }
                // Equal matches: the name with the fewest extra words first ("golf" → Golf before Golf Estate).
                .thenBy { searchKey(it.first, presetNames[it.first.id] ?: it.first.name).words.size }
                .thenBy { it.first.title })
            .map { it.first }
    }

    internal fun normalize(text: String): String = Normalizer.normalize(text, Normalizer.Form.NFD)
        .replace(MARKS, "").lowercase(Locale.ROOT)
        .replace(NON_WORD, " ").trim()

    // Search runs on every keystroke over more than 1,000 cars: compile the patterns once and keep
    // each car's normalised words, aliases and years, keyed by id and displayed name.
    private val MARKS = Regex("\\p{M}+")
    private val NON_WORD = Regex("[^\\p{L}\\p{N}]+")
    private val VW = Regex("\\bvw\\b")
    private val YEAR = Regex("\\d{4}")

    private class SearchKey(val words: List<String>, val compact: String, val aliases: List<String>, val years: List<Int>)

    private val searchKeys = java.util.concurrent.ConcurrentHashMap<String, SearchKey>()

    private fun searchKey(car: BootCar, name: String): SearchKey = searchKeys.getOrPut(car.id + "\u0000" + name) {
        val text = normalize(name).replace(VW, "volkswagen")
        SearchKey(text.split(' '), text.replace(" ", ""), car.aliases.map(::normalize),
            YEAR.findAll(car.years).map { it.value.toInt() }.toList())
    }
}
