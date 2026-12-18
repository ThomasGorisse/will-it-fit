package com.gorisse.thomas.willitfit.fit

import org.json.JSONObject
import java.text.Normalizer
import java.util.Locale
import java.util.concurrent.Executor
import java.util.concurrent.Executors
import kotlin.math.abs
import kotlin.math.roundToInt

enum class BootOrigin { CATALOGUE, ESTIMATED, TYPED, MEASURED_AR, UNKNOWN }

/** Body style exposed by the catalogue and mapped onto legacy presets for grouping. */
enum class CarBody(val jsonKey: String) {
    HATCHBACK("hatchback"),
    ESTATE("estate"),
    SUV("suv"),
    SEDAN("sedan"),
    MPV("mpv"),
    VAN("van"),
    COUPE("coupe"),
    PICKUP("pickup");

    companion object {
        fun fromJson(raw: String?): CarBody? = raw?.lowercase(Locale.ROOT)?.let { key ->
            entries.firstOrNull { it.jsonKey == key }
        }
    }
}

/** Catalogue dimension coverage out of the six boot measurements. */
data class BootCoverage(
    val published: Int,
    val estimated: Int,
    val unknown: Int,
    val yours: Int = 0,
    val total: Int = BootMeasure.entries.size,
) {
    val missing: Int get() = unknown
    val nonPublished: Int get() = (total - published).coerceAtLeast(0)
    val allPublished: Boolean get() = published >= total
}

/** Grouped search section, preserving CarCatalogue.search order across and inside groups. */
data class VehicleGroup(
    val id: String,
    val title: String,
    val body: CarBody?,
    val entries: List<BootCar>,
    val generic: Boolean = false,
)

/** A published estimate can have a source of its own. */
data class BootProvenance(val origin: BootOrigin, val source: CarSource? = null)

internal fun Boot.cm(field: BootMeasure): Float? = when (field) {
    BootMeasure.OPENING_WIDTH -> openingWidthCm
    BootMeasure.OPENING_HEIGHT -> openingHeightCm
    BootMeasure.LENGTH -> lengthCm
    BootMeasure.WIDTH -> widthCm
    BootMeasure.HEIGHT -> heightCm
    BootMeasure.SEATS_DOWN_LENGTH -> seatsDownLengthCm
}

/** A selectable car; legacy presets retain their public keys and exact figures. */
data class BootCar(
    val id: String,
    val name: String,
    val years: String,
    val boot: Boot,
    val estimated: Set<BootMeasure>,
    private val catalogueSources: Map<BootMeasure, CarSource>,
    val preset: BootPreset? = null,
    val aliases: List<String> = emptyList(),
    val yours: Set<BootMeasure> = emptySet(),
    val provenance: Map<BootMeasure, BootProvenance> = BootMeasure.entries.associateWith { field ->
        val source = catalogueSources[field]
        when {
            field in yours || boot.cm(field) == null -> BootProvenance(BootOrigin.UNKNOWN)
            field.target in boot.fallback && preset?.generic != true -> BootProvenance(BootOrigin.UNKNOWN)
            field in estimated -> BootProvenance(BootOrigin.ESTIMATED, source)
            source != null -> BootProvenance(BootOrigin.CATALOGUE, source)
            else -> BootProvenance(BootOrigin.UNKNOWN)
        }
    },
    val make: String = "",
    val model: String = "",
    val body: CarBody? = null,
) {
    // Keep every original link, but cite only the figures it still describes.
    val sourceByMeasure = provenance.mapNotNull { (field, record) ->
        record.source?.takeIf { field !in yours && field.target !in boot.fallback }?.let { field to it }
    }.toMap()
    val sources: List<CarSource> = (catalogueSources.values + sourceByMeasure.values).distinct()
    val title: String get() = listOf(name, years).filter { it.isNotBlank() }.joinToString(" · ")
    val coverage: BootCoverage
        get() {
            var published = 0
            var est = 0
            var missing = 0
            var own = 0
            for ((field, record) in provenance) {
                when {
                    field in yours || record.origin == BootOrigin.TYPED || record.origin == BootOrigin.MEASURED_AR -> own++
                    record.origin == BootOrigin.CATALOGUE -> published++
                    record.origin == BootOrigin.ESTIMATED -> est++
                    else -> missing++
                }
            }
            return BootCoverage(published = published, estimated = est, unknown = missing, yours = own)
        }

    /** Opening width × height formatted to 1 decimal in [unit]; uses "—" for unknown catalogue sides. */
    fun openingPreviewDimensions(unit: LengthUnit, locale: Locale): String? {
        val generic = preset?.generic == true
        val widthKnown = generic || TapeTarget.BOOT_OPENING_WIDTH !in boot.fallback
        val heightKnown = generic || TapeTarget.BOOT_OPENING_HEIGHT !in boot.fallback
        if (!widthKnown && !heightKnown) return null
        fun fmt(cm: Float): String {
            val tenths = (unit.fromCm(cm) * 10f).roundToInt()
            val raw = if (tenths % 10 == 0) (tenths / 10).toString()
            else "${tenths / 10}.${abs(tenths % 10)}"
            return raw.withDecimalSeparator(locale)
        }
        val w = if (widthKnown) fmt(boot.openingWidthCm) else "—"
        val h = if (heightKnown) fmt(boot.openingHeightCm) else "—"
        return "$w × $h ${unit.symbol}"
    }
}

data class CarSource(val name: String, val url: String)

object CarCatalogue {
    // Installed by Application without opening the asset. The JVM tests use the same source file.
    internal var readJson: () -> String = {
        CarCatalogue::class.java.getResourceAsStream("/cars.json")!!.bufferedReader().use { it.readText() }
    }
    private val loadLock = Any()
    @Volatile private var loadedCars: List<BootCar>? = null
    @Volatile private var preloadStarted = false
    private val defaultPreloadExecutor: Executor by lazy {
        Executors.newSingleThreadExecutor { runnable ->
            Thread(runnable, "car-catalogue-loader").apply { isDaemon = true }
        }
    }

    /** True once cars.json has been parsed into memory. */
    val isLoaded: Boolean get() = loadedCars != null

    val cars: List<BootCar>
        get() = loadedCars ?: synchronized(loadLock) {
            loadedCars ?: parse(readJson()).also { loadedCars = it }
        }

    /** Parse cars.json on a background executor so the UI thread never blocks on catalogue I/O. */
    fun preloadAsync(executor: Executor = defaultPreloadExecutor) {
        if (loadedCars != null || preloadStarted) return
        preloadStarted = true
        executor.execute {
            try {
                ensureLoaded()
            } catch (_: Throwable) {
                preloadStarted = false
            }
        }
    }

    /** Load the catalogue synchronously; call from a background dispatcher on Android. */
    fun ensureLoaded(): List<BootCar> = cars

    internal fun resetForTest() {
        synchronized(loadLock) {
            loadedCars = null
            preloadStarted = false
        }
    }

    val presets: List<BootCar> by lazy {
        BootPreset.entries.map { preset ->
            val sources = preset.sourceUrl?.let { url ->
                val source = CarSource(when (preset) {
                    BootPreset.F150 -> "Ford"
                    BootPreset.VAN_6M3 -> "Renault"
                    else -> "RiDC"
                }, url)
                (BootMeasure.entries - preset.estimated)
                    .filter { it != BootMeasure.SEATS_DOWN_LENGTH || preset.boot.seatsDownLengthCm != null }
                    .associateWith { source }
            }.orEmpty()
            BootCar(
                id = preset.id,
                name = preset.name,
                years = "",
                boot = preset.boot,
                estimated = preset.estimated,
                catalogueSources = sources,
                preset = preset,
                body = presetBody(preset),
            )
        }
    }
    fun byId(id: String?): BootCar? = id?.let { key ->
        presets.firstOrNull { it.id == key } ?: cars.firstOrNull { it.id == key }
    }
    fun matching(boot: Boot?): BootCar? = boot?.let { value ->
        presets.firstOrNull { it.boot == value } ?: cars.firstOrNull { it.boot == value }
    }

    /** Group search matches by model and body style, isolating generic templates at the bottom. */
    fun groupResults(
        matches: List<BootCar>,
        genericGroupTitle: String = "Generic templates",
        presetNames: Map<String, String> = emptyMap(),
    ): List<VehicleGroup> {
        if (matches.isEmpty()) return emptyList()
        val buckets = LinkedHashMap<String, MutableList<BootCar>>()
        val meta = LinkedHashMap<String, Pair<String, CarBody?>>()
        val genericEntries = mutableListOf<BootCar>()
        for (car in matches) {
            if (car.preset?.generic == true) {
                genericEntries += car
                continue
            }
            val (key, title, body) = groupIdentity(car, presetNames)
            buckets.getOrPut(key) {
                meta[key] = title to body
                mutableListOf()
            }.add(car)
        }
        val result = ArrayList<VehicleGroup>(buckets.size + if (genericEntries.isNotEmpty()) 1 else 0)
        for ((key, entries) in buckets) {
            val (title, body) = meta.getValue(key)
            result += VehicleGroup(id = "group:$key", title = title, body = body, entries = entries)
        }
        if (genericEntries.isNotEmpty()) {
            result += VehicleGroup(
                id = "group:generic",
                title = genericGroupTitle,
                body = null,
                entries = genericEntries,
                generic = true,
            )
        }
        return result
    }

    private fun groupIdentity(car: BootCar, presetNames: Map<String, String>): Triple<String, String, CarBody?> {
        if (car.id == "saved" && car.preset == null && car.sources.isEmpty() && car.make.isBlank()) {
            return Triple("saved", car.name, null)
        }
        val preset = car.preset
        val title = when {
            preset != null -> presetGroupName(preset) ?: presetNames[preset.id]?.substringBefore(" · ")?.substringBefore(" (")?.trim() ?: car.name
            else -> car.name
        }
        val body = car.body ?: preset?.let(::presetBody)
        val key = "${normalize(title)}|${body?.name.orEmpty()}"
        return Triple(key, title, body)
    }

    private fun presetGroupName(preset: BootPreset): String? = when (preset) {
        BootPreset.ESTATE -> "Peugeot 308 SW"
        BootPreset.PEUGEOT_2008 -> "Peugeot 2008"
        BootPreset.PEUGEOT_3008 -> "Peugeot 3008"
        BootPreset.CLIO -> "Renault Clio"
        BootPreset.CAPTUR -> "Renault Captur"
        BootPreset.KANGOO -> "Renault Kangoo"
        BootPreset.GOLF -> "Volkswagen Golf"
        BootPreset.TIGUAN -> "Volkswagen Tiguan"
        BootPreset.MODEL_Y -> "Tesla Model Y"
        BootPreset.MODEL_3 -> "Tesla Model 3"
        BootPreset.DUSTER -> "Dacia Duster"
        BootPreset.YARIS -> "Toyota Yaris"
        BootPreset.RAV4 -> "Toyota RAV4"
        BootPreset.BERLINGO -> "Citroën Berlingo"
        BootPreset.X1 -> "BMW X1"
        BootPreset.OCTAVIA -> "Škoda Octavia Estate"
        BootPreset.CRV -> "Honda CR-V"
        BootPreset.TUCSON -> "Hyundai Tucson"
        BootPreset.F150 -> "Ford F-150"
        BootPreset.VAN_6M3 -> "Renault Trafic Van"
        else -> null
    }

    private fun presetBody(preset: BootPreset): CarBody? = when (preset) {
        BootPreset.ESTATE, BootPreset.OCTAVIA -> CarBody.ESTATE
        BootPreset.PEUGEOT_2008, BootPreset.PEUGEOT_3008, BootPreset.CAPTUR, BootPreset.TIGUAN,
        BootPreset.MODEL_Y, BootPreset.DUSTER, BootPreset.RAV4, BootPreset.X1, BootPreset.CRV,
        BootPreset.TUCSON -> CarBody.SUV
        BootPreset.CLIO, BootPreset.GOLF, BootPreset.YARIS -> CarBody.HATCHBACK
        BootPreset.KANGOO, BootPreset.BERLINGO -> CarBody.MPV
        BootPreset.MODEL_3 -> CarBody.SEDAN
        BootPreset.F150 -> CarBody.PICKUP
        BootPreset.VAN_6M3 -> CarBody.VAN
        BootPreset.CITY, BootPreset.COMPACT, BootPreset.GENERIC_ESTATE, BootPreset.SUV, BootPreset.VAN -> null
    }

    internal fun parse(json: String): List<BootCar> {
        val entries = JSONObject(json).getJSONArray("cars")
        return (0 until entries.length()).map { i ->
            val car = entries.getJSONObject(i)
            val dims = car.getJSONObject("dims")
            val estimated = mutableSetOf<BootMeasure>()
            val sources = mutableMapOf<BootMeasure, CarSource>()
            val missing = mutableSetOf<TapeTarget>()
            fun figure(key: String, field: BootMeasure): Float? {
                val value = dims.optJSONObject(key)
                if (value == null || value.optBoolean("estimated", false)) estimated += field
                if (value == null) missing += field.target
                else sources[field] = CarSource(value.getString("source"), value.getString("url"))
                return value?.getDouble("cm")?.toFloat()
            }
            // The scene needs five positive dimensions. Track stand-ins separately from published estimates.
            val typical = BootPreset.ESTATE.boot
            val openingWidth = figure("openingWidth", BootMeasure.OPENING_WIDTH)
            val openingHeight = figure("openingHeight", BootMeasure.OPENING_HEIGHT)
            val length = figure("floorLengthSeatsUp", BootMeasure.LENGTH)
            val width = figure("floorWidth", BootMeasure.WIDTH)
            val height = figure("height", BootMeasure.HEIGHT)
            val folded = figure("floorLengthSeatsDown", BootMeasure.SEATS_DOWN_LENGTH)
            val boot = Boot(
                openingWidth ?: typical.openingWidthCm,
                openingHeight ?: typical.openingHeightCm,
                // On short cars even the folded floor can be shorter than the estate example.
                length ?: minOf(typical.lengthCm, folded ?: typical.lengthCm),
                width ?: typical.widthCm,
                height ?: typical.heightCm,
                folded,
                fallback = missing,
            )
            val aliases = car.optJSONArray("aliases")
            val make = car.getString("make")
            val model = car.getString("model")
            val body = CarBody.fromJson(car.optString("body", "").takeIf { it.isNotBlank() })
            BootCar(
                id = car.getString("id"),
                name = "$make $model",
                years = car.getString("years"),
                boot = boot,
                estimated = estimated,
                catalogueSources = sources,
                aliases = (0 until (aliases?.length() ?: 0)).map { aliases!!.getString(it) },
                make = make,
                model = model,
                body = body,
            )
        }
    }

    /** A retry suggestion only. Leave model numbers and partial dates alone while typing. */
    fun withoutYear(query: String): String? {
        val year = QUERY_YEAR.findAll(query).lastOrNull { candidate ->
            // Preserve a named model ("Peugeot 2008") even when the year comes first.
            val prefix = normalize(query.take(candidate.range.last + 1))
            val suffix = " " + candidate.value
            cars.none { it.name.endsWith(suffix) && prefix.endsWith(normalize(it.name)) }
        } ?: return null
        val before = query.take(year.range.first).trimEnd()
        val after = query.drop(year.range.last + 1).trimStart()
        return if (before.endsWith('(') && after.startsWith(')')) {
            (before.dropLast(1) + after.drop(1)).trim()
        } else "$before $after".trim()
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
        if (tokens.isEmpty()) {
            // An edited or outdated selection must leave the original available for re-selection.
            val first = saved?.let { if (it.id == "saved" || it == byId(it.id)) it else it.copy(id = "saved") }
            return (listOfNotNull(first) + presets + cars).distinctBy { it.id }
        }
        // A partial year denotes a range, e.g. 201 → 2010..2019. Parse once per keystroke.
        val yearRanges = tokens.associateWith { token ->
            if (token.length <= 4 && token.all(Char::isDigit))
                token.padEnd(4, '0').toInt()..token.padEnd(4, '9').toInt() else null
        }
        fun score(car: BootCar, allowTypo: Boolean): Int? {
            val key = searchKey(car, presetNames[car.id] ?: car.name)
            var score = 0
            var usedYear = false
            var usedTypo = false
            for (token in tokens) {
                val range = yearRanges[token]
                score += when {
                    // Even a model shortcut should precede cars matching just that year.
                    token in key.words || token in key.aliases -> if (range != null && token.length == 4) 32 else 10
                    key.words.any { it.startsWith(token) } -> 6
                    key.compact.contains(token) || key.aliases.any { it.replace(" ", "").contains(token) } -> 3
                    !usedYear && range != null && key.years.isNotEmpty() &&
                        range.first <= key.years.last() && range.last >= key.years.first() -> {
                        usedYear = true
                        if (token.length == 4) 8 else 4
                    }
                    allowTypo && !usedTypo && token.length >= 4 && token.all(Char::isLetter) &&
                        key.words.any { oneEditAway(token, it) } -> {
                        usedTypo = true
                        1
                    }
                    else -> return null
                }
            }
            return score + if (car.preset == null) 20 else 0
        }
        fun matches(allowTypo: Boolean) = (cars + presets).mapNotNull { car ->
            score(car, allowTypo)?.let { car to it }
        }
        val ranked = matches(false).ifEmpty { matches(true) }
            .sortedWith(compareByDescending<Pair<BootCar, Int>> { it.second }
                .thenBy { if (it.first.preset == null) 0 else 1 }
                // Equal matches: the name with the fewest extra words first ("golf" → Golf before Golf Estate).
                .thenBy { searchKey(it.first, presetNames[it.first.id] ?: it.first.name).words.size }
                .thenBy { it.first.title })
            .map { it.first }
        // An edited selection stays findable while filtering: right before its factory original,
        // or first when it has no original but its own name matches.
        val edited = saved?.takeIf { it.id == "saved" || it != byId(it.id) }
            ?.let { if (it.id == "saved") it else it.copy(id = "saved") } ?: return ranked
        val original = ranked.indexOfFirst { it.id == saved?.id }
        return when {
            original >= 0 -> ranked.take(original) + edited + ranked.drop(original)
            score(edited, allowTypo = true) != null -> listOf(edited) + ranked
            else -> ranked
        }
    }

    /** One insertion, deletion, substitution or adjacent transposition, without a distance matrix. */
    private fun oneEditAway(a: String, b: String): Boolean {
        if (kotlin.math.abs(a.length - b.length) > 1) return false
        val n = minOf(a.length, b.length)
        var i = 0
        while (i < n && a[i] == b[i]) i++
        if (i == n) return true
        if (a.length != b.length) return a.regionMatches(i + (a.length - n), b, i + (b.length - n), n - i)
        return a.regionMatches(i + 1, b, i + 1, n - i - 1) ||
            (i + 1 < n && a[i] == b[i + 1] && a[i + 1] == b[i] &&
                a.regionMatches(i + 2, b, i + 2, n - i - 2))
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
    private val QUERY_YEAR = Regex("""(?<![\p{L}\p{N}])(?:19|20)[0-9]{2}(?![\p{L}\p{N}])""")

    private class SearchKey(val words: List<String>, val compact: String, val aliases: List<String>, val years: List<Int>)

    private val searchKeys = java.util.concurrent.ConcurrentHashMap<String, SearchKey>()

    private fun searchKey(car: BootCar, name: String): SearchKey = searchKeys.getOrPut(car.id + "\u0000" + name) {
        val text = normalize(if (car.preset != null) name.substringBefore('(') else name).replace(VW, "volkswagen")
        SearchKey(text.split(' '), text.replace(" ", ""), car.aliases.map(::normalize),
            YEAR.findAll(if (car.preset != null) name.substringAfter('(', "") else car.years).map { it.value.toInt() }.toList())
    }
}
