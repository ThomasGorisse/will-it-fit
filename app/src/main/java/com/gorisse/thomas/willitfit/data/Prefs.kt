package com.gorisse.thomas.willitfit.data

import android.content.Context
import android.content.SharedPreferences
import android.os.Build
import androidx.core.content.edit
import com.gorisse.thomas.willitfit.fit.Boot
import com.gorisse.thomas.willitfit.fit.BootCar
import com.gorisse.thomas.willitfit.fit.BootMeasure
import com.gorisse.thomas.willitfit.fit.BootOrigin
import com.gorisse.thomas.willitfit.fit.BootPreset
import com.gorisse.thomas.willitfit.fit.BootProvenance
import com.gorisse.thomas.willitfit.fit.CarCatalogue
import com.gorisse.thomas.willitfit.fit.CarSource
import com.gorisse.thomas.willitfit.fit.DimensionSource
import com.gorisse.thomas.willitfit.fit.Dimensions
import com.gorisse.thomas.willitfit.fit.Door
import com.gorisse.thomas.willitfit.fit.Hall
import com.gorisse.thomas.willitfit.fit.Home
import com.gorisse.thomas.willitfit.fit.LengthUnit
import com.gorisse.thomas.willitfit.fit.Lift
import com.gorisse.thomas.willitfit.fit.Preset
import com.gorisse.thomas.willitfit.fit.SavedStairs
import com.gorisse.thomas.willitfit.fit.SharedCheck
import com.gorisse.thomas.willitfit.fit.Space
import com.gorisse.thomas.willitfit.fit.Stairs
import com.gorisse.thomas.willitfit.fit.TapeTarget
import com.gorisse.thomas.willitfit.fit.cm
import com.gorisse.thomas.willitfit.fit.dimensionsIn
import com.gorisse.thomas.willitfit.fit.savedStairs
import com.gorisse.thomas.willitfit.fit.side
import com.gorisse.thomas.willitfit.fit.standing
import com.gorisse.thomas.willitfit.fit.withMatchingPreset
import java.time.LocalDate
import java.util.Locale

/** The last object, recent sizes, the spaces and the unit. On the phone only; nothing leaves it. */
class Prefs internal constructor(
    private val p: SharedPreferences,
    // Separate file, excluded from cloud backup and device transfer.
    private val moving: SharedPreferences,
) {
    constructor(context: Context) : this(
        context.getSharedPreferences("will_it_fit", Context.MODE_PRIVATE),
        context.getSharedPreferences("moving_day", Context.MODE_PRIVATE),
    )

    /** Seed the check editor's private scratch file from the saved spaces on each new link. */
    internal fun openWorkingCopy(file: SharedPreferences, check: SharedCheck): Prefs {
        file.edit {
            clear()
            for ((key, value) in p.all) {
                if (listOf("door_", "boot_", "hall_", "stairs_", "lift_").none(key::startsWith)) continue
                when (value) {
                    is Float -> putFloat(key, value)
                    is Boolean -> putBoolean(key, value)
                    is String -> putString(key, value)
                }
            }
            putString(KEY_UNIT, unit.name)
            check.space?.let { putSelectedSpace(it, draft = true) }
        }
        return Prefs(file, moving).also { draft ->
            draft.dimensions = check.dims.standing()
            check.lift?.let { draft.lift = it }
            check.boot?.let { draft.saveBoot(it, example = false, carId = check.bootPresetId) }
        }
    }

    /** Includes edits that confirm the displayed number without changing its value. */
    internal fun observeEdits(onEdit: () -> Unit): () -> Unit {
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, _ -> onEdit() }
        p.registerOnSharedPreferenceChangeListener(listener)
        return { p.unregisterOnSharedPreferenceChangeListener(listener) }
    }

    var movingDayDate: LocalDate?
        get() {
            val date = moving.getString("date", null)?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
            if (date != null && date.isBefore(LocalDate.now())) {
                moving.edit { remove("date") }
                return null
            }
            return date
        }
        set(value) = moving.edit { putString("date", value?.toString()) }

    var movingDayReminded: LocalDate?
        get() = moving.getString("reminded", null)?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
        set(value) = moving.edit(commit = true) { putString("reminded", value?.toString()) }

    var unit: LengthUnit
        get() = p.getString(KEY_UNIT, null)?.let { runCatching { LengthUnit.valueOf(it) }.getOrNull() }
            ?: LengthUnit.defaultFor(Locale.getDefault())
        set(value) = p.edit().putString(KEY_UNIT, value.name).apply()

    var dimensions: Dimensions
        get() {
            val u = unit
            if (!p.contains("w")) return Preset.DEFAULT.dimensionsIn(u)
            val d = Dimensions(
                widthCm = p.getFloat("w", 0f), depthCm = p.getFloat("d", 0f), heightCm = p.getFloat("h", 0f),
                source = p.getString("src", null)?.let { runCatching { DimensionSource.valueOf(it) }.getOrNull() }
                    ?: DimensionSource.TYPED,
                presetId = p.getString("preset", null),
            )
            if (!d.isValid) return Preset.DEFAULT.dimensionsIn(u)
            // A typical size untouched since it was picked reads in the unit of the day: 3.0.x
            // kept the centimetre size for everyone, so inches showed 86.6 × 37.4 × 33.5.
            val matched = if (p.contains("src")) d else d.withMatchingPreset()
            val preset = Preset.byId(matched.presetId)
            return if (matched.source == DimensionSource.PRESET && preset != null) preset.dimensionsIn(u) else matched
        }
        set(d) = p.edit().putFloat("w", d.widthCm).putFloat("d", d.depthCm).putFloat("h", d.heightCm)
            .putString("src", d.source.name).putString("preset", d.presetId).apply()

    var recentSizes: List<Dimensions>
        get() = RecentSizes.decode(runCatching { p.getString(KEY_RECENT_SIZES, null) }.getOrNull())
        set(value) = p.edit().putString(KEY_RECENT_SIZES, RecentSizes.encode(value)).apply()

    /** The person's own things, by name, for moving day (see [MyThings]). */
    var myThings: List<Thing>
        get() = MyThings.decode(runCatching { p.getString(KEY_MY_THINGS, null) }.getOrNull())
        set(value) = p.edit().putString(KEY_MY_THINGS, MyThings.encode(value)).apply()

    var door: Door
        get() {
            val typical = Door.typicalFor(unit)
            return Door(p.getFloat("door_w", typical.widthCm), p.getFloat("door_h", typical.heightCm))
                .takeIf { it.isValid } ?: typical
        }
        set(d) = p.edit().putFloat("door_w", d.widthCm).putFloat("door_h", d.heightCm).apply()

    /** The person typed a door in. Until then the door is the typical one for the unit. */
    val doorTyped: Boolean get() = p.contains("door_w")

    var selectedSpace: Space
        get() = spaceKeys.entries.firstOrNull { (_, key) -> p.getBoolean(key, false) }?.key ?: Space.DOOR
        set(value) = p.edit { putSelectedSpace(value, draft = false) }

    private fun SharedPreferences.Editor.putSelectedSpace(space: Space, draft: Boolean) {
        for ((passage, key) in spaceKeys) {
            putBoolean(key, space == passage)
            // Lift and hallway drafts omit lower-priority flags from the working file.
            if (draft && space == passage && (space == Space.LIFT || space == Space.HALL)) break
        }
    }

    /** The person typed a hallway in. Until then it is the typical one. */
    val hallTyped: Boolean get() = p.contains("hall_w")

    private val givenHallFields get() = p.getString("hall_given", null).orEmpty().split(',').toSet()

    /**
     * The sides of a typed hallway still at their usual size. Up to 3.8.1 one typed side saved all
     * three: a usual size saved then may never have been measured.
     */
    internal val missingHallFields: Set<TapeTarget> get() {
        if (!hallTyped) return emptySet()
        val given = givenHallFields
        val usual = LengthUnit.entries.map(Hall::typicalFor)
        return TapeTarget.HALL.filterTo(linkedSetOf()) { side ->
            side.name !in given && usual.any { it.side(side) == hall.side(side) }
        }
    }

    /** [value] with one side just typed or measured, even at the size it already had. */
    fun setHallField(value: Hall, side: TapeTarget) {
        hall = value
        p.edit { putString("hall_given", (givenHallFields + side.name - "").joinToString(",")) }
    }

    var hall: Hall
        get() {
            val typical = Hall.typicalFor(unit)
            return Hall(
                p.getFloat("hall_w", typical.widthCm), p.getFloat("hall_t", typical.turnWidthCm),
                p.getFloat("hall_c", typical.ceilingCm),
            ).takeIf { it.isValid } ?: typical
        }
        set(h) = p.edit().putFloat("hall_w", h.widthCm).putFloat("hall_t", h.turnWidthCm)
            .putFloat("hall_c", h.ceilingCm).apply()

    /** The person measured their stairs: a width and a headroom that stand (see [savedStairs]). */
    val stairsTyped: Boolean get() = readStairs().measured

    /** Only stairs that can be checked are kept: a half-typed step stays in its field. */
    var stairs: Stairs
        get() = readStairs().stairs
        set(value) {
            if (!value.isValid) return
            p.edit {
                putFloat("stairs_w", value.widthCm); putFloat("stairs_h", value.headroomCm)
                putFloat("stairs_r", value.riseCm); putFloat("stairs_g", value.goingCm)
                putBoolean("stairs_turn", value.turn)
            }
        }

    private fun readStairs(): SavedStairs {
        fun stored(key: String) = if (p.contains(key)) p.getFloat(key, 0f) else null
        return savedStairs(
            stored("stairs_w"), stored("stairs_h"), stored("stairs_r"), stored("stairs_g"),
            p.getBoolean("stairs_turn", false), Stairs.typicalFor(unit),
        )
    }

    fun setLiftField(target: TapeTarget, cm: Float) {
        val key = liftKeys[target] ?: return
        if (cm in Dimensions.RANGE_CM) p.edit { putFloat(key, cm) }
    }

    val hasLiftMeasurements: Boolean get() = missingLiftFields.size < liftKeys.size

    internal val missingLiftFields get() = liftKeys.filterValues { storedLength(it) == null }.keys

    internal fun savedHome(): Home {
        val missing = missingLiftFields
        return Home(door, hall, boot, lift.takeIf { missing.size < liftKeys.size },
            stairs.takeIf { stairsTyped }, missingLift = missing, missingBoot = missingBootFields,
            missingHall = missingHallFields)
    }

    var lift: Lift
        get() = readLift()
        set(value) {
            if (!value.isValid) return
            p.edit {
                putFloat("lift_dw", value.doorWidthCm); putFloat("lift_dh", value.doorHeightCm)
                putFloat("lift_cw", value.cabinWidthCm); putFloat("lift_cd", value.cabinDepthCm)
                putFloat("lift_ch", value.cabinHeightCm)
            }
        }

    private fun readLift(): Lift {
        val t = Lift.typicalFor(unit)
        val value = Lift(
            storedLength("lift_dw") ?: t.doorWidthCm,
            storedLength("lift_dh") ?: t.doorHeightCm,
            storedLength("lift_cw") ?: t.cabinWidthCm,
            storedLength("lift_cd") ?: t.cabinDepthCm,
            storedLength("lift_ch") ?: t.cabinHeightCm,
        )
        return value
    }

    /** Identity is separate from dimensions: two generations may share the same figures. */
    val bootCarId: String? get() = p.getString("boot_car_id", null)

    // 3.7.6 recorded confirmations, including unchanged values, without recording the input method.
    private val editedMeasures: Set<BootMeasure> get() =
        BootMeasure.entries.filterTo(mutableSetOf()) { p.getBoolean("boot_own_${it.target.name}", false) }

    internal val bootProvenance: Map<BootMeasure, BootProvenance> get() =
        readProvenance(CarCatalogue.byId(bootCarId), bootFallback, editedMeasures)

    private fun originKey(target: TapeTarget) = "boot_origin_${target.name}"

    private fun readProvenance(car: BootCar?, fallback: Set<TapeTarget>, yours: Set<BootMeasure>) =
        BootMeasure.entries.associateWith { field ->
            val target = field.target
            val cm = storedLength(bootKeys[target] ?: "boot_down_l")
            val saved = storedProvenance(target)
            when {
                cm == null -> unknown
                // A stand-in cannot cite a published figure, even for an older car selection.
                target in fallback && car?.preset?.generic != true -> unknown
                saved != null -> saved
                // Legacy file. A matching number alone cannot establish identity or input method.
                field in yours || car == null || cm != car.boot.cm(field) -> unknown
                else -> car.provenance.getValue(field)
            }
        }

    private fun storedProvenance(target: TapeTarget): BootProvenance? {
        val key = originKey(target)
        val saved = p.getString(key, null) ?: return null
        val origin = BootOrigin.entries.find { it.name == saved } ?: return unknown
        if (origin != BootOrigin.CATALOGUE && origin != BootOrigin.ESTIMATED) return BootProvenance(origin)
        val name = p.getString("${key}_name", null)
        val url = p.getString("${key}_url", null)
        val source = if (name != null && url != null) CarSource(name, url) else null
        if (origin == BootOrigin.CATALOGUE && source == null) return unknown
        return BootProvenance(origin, source)
    }

    private fun SharedPreferences.Editor.putProvenance(target: TapeTarget, record: BootProvenance) {
        val key = originKey(target)
        putString(key, record.origin.name)
        putString("${key}_name", record.source?.name)
        putString("${key}_url", record.source?.url)
    }

    internal val selectedCar: BootCar? get() {
        val car = CarCatalogue.byId(bootCarId) ?: return null
        val yours = editedMeasures
        val space = boot
        val provenance = readProvenance(car, space.fallback, yours)
        val estimated = BootMeasure.entries.filterTo(mutableSetOf()) { field ->
            val origin = provenance.getValue(field).origin
            field !in yours && (field.target in space.fallback || origin == BootOrigin.ESTIMATED ||
                (origin == BootOrigin.UNKNOWN && field in car.estimated))
        }
        return car.copy(boot = space, estimated = estimated, yours = yours, provenance = provenance)
    }

    fun chooseCar(car: BootCar) {
        if (car.id == "saved") return // Already in the editor, possibly with missing fields.
        saveBoot(car.boot, example = false, carId = car.id, car = car)
    }

    /**
     * Snapshot the personal boot state before [chooseCar] overwrites it when re-selecting the
     * factory row of the same edited car; returns null for untouched cars or different cars.
     */
    internal fun factoryRestoreSnapshot(picked: BootCar): BootSnapshot? {
        if (picked.id == "saved") return null
        val current = selectedCar ?: return null
        if (current.id != picked.id || current == picked) return null
        return snapshotBoot()
    }

    internal fun snapshotBoot(): BootSnapshot = BootSnapshot(
        p.all.entries.mapNotNull { (key, value) ->
            if (key.startsWith("boot_") && value != null) key to value else null
        }.toMap(),
    )

    internal fun restoreBoot(snapshot: BootSnapshot) {
        // Synchronous and on the caller thread: an Undo must survive an immediate kill, and stay ordered
        // with the edits that follow it (an IO write raced with them). A few keys, once per explicit tap.
        p.edit(commit = true) {
            for (key in p.all.keys) {
                if (key.startsWith("boot_") && key !in snapshot.entries) remove(key)
            }
            for ((key, value) in snapshot.entries) {
                when (value) {
                    is Float -> putFloat(key, value)
                    is Boolean -> putBoolean(key, value)
                    is String -> putString(key, value)
                    is Int -> putInt(key, value)
                    is Long -> putLong(key, value)
                }
            }
        }
    }

    var boot: Boot
        get() = readBoot()
        set(value) = saveBoot(value, example = false)

    private fun saveBoot(
        value: Boot, example: Boolean, carId: String? = null, car: BootCar? = CarCatalogue.byId(carId),
    ) {
        if (!value.isValid) return
        p.edit {
            putString("boot_car_id", carId)
            for (field in BootMeasure.entries) {
                val key = "boot_own_${field.target.name}"
                if (field in car?.yours.orEmpty()) putBoolean(key, true) else remove(key)
                val record = car?.takeIf { it.boot.cm(field) == value.cm(field) }?.provenance?.get(field)
                putProvenance(field.target, record ?: unknown)
            }
            putString("boot_fallback", value.fallback.joinToString(",") { it.name })
            putBoolean("boot_example", example)
            putFloat("boot_ow", value.openingWidthCm); putFloat("boot_oh", value.openingHeightCm)
            putFloat("boot_l", value.lengthCm); putFloat("boot_w", value.widthCm)
            putFloat("boot_h", value.heightCm); putBoolean("boot_typed", true)
            putBoolean(FOLDED_CONFIRMED, true)
            value.seatsDownLengthCm?.let { putFloat("boot_down_l", it) } ?: remove("boot_down_l")
        }
    }

    internal val missingBootFields: Set<TapeTarget> get() =
        bootKeys.filterValues { storedLength(it) == null }.keys
    val bootTyped: Boolean get() = missingBootFields.isEmpty()
    val hasBootMeasurements: Boolean get() = missingBootFields.size < bootKeys.size && !bootExample
    private val bootExample: Boolean get() = p.getBoolean("boot_example", false)

    private fun SharedPreferences.Editor.confirmField(target: TapeTarget, origin: BootOrigin) {
        // Preserve the interpretation of a confirmed partial legacy boot when the
        // last missing normal dimension is filled in.
        if (confirmedPartialLegacyFolded()) putString("boot_fallback", "")
        // Snapshot the remaining 3.7.6 records once, in the same edit as the correction.
        if (!p.contains(originKey(target))) {
            for ((field, record) in bootProvenance) {
                if (field.target != target) putProvenance(field.target, record)
            }
        }
        putProvenance(target, BootProvenance(origin))
        putBoolean("boot_own_${target.name}", true)
        putBoolean("boot_example", false)
    }

    fun setBootField(target: TapeTarget, cm: Float, measuredByAr: Boolean = false) {
        val key = bootKeys[target] ?: return
        if (cm !in Dimensions.RANGE_CM) return
        p.edit {
            confirmField(target, if (measuredByAr) BootOrigin.MEASURED_AR else BootOrigin.TYPED)
            putFloat(key, cm)
            putBoolean("boot_typed", true)
        }
    }

    fun setFoldedLength(cm: Float) {
        if (cm !in foldedLengthRange) return
        p.edit {
            confirmField(TapeTarget.BOOT_SEATS_DOWN_LENGTH, BootOrigin.TYPED)
            putFloat("boot_down_l", cm)
            putBoolean(FOLDED_CONFIRMED, true)
        }
    }

    internal val foldedLengthRange: ClosedFloatingPointRange<Float> get() {
        val space = boot
        // A missing catalogue length must not prevent correcting a published folded floor.
        val unknownLength = TapeTarget.BOOT_LENGTH in space.fallback &&
            TapeTarget.BOOT_SEATS_DOWN_LENGTH !in space.fallback
        return (if (unknownLength) Dimensions.MIN_CM else space.lengthCm)..Dimensions.MAX_CM
    }

    private val bootFallback: Set<TapeTarget> get() {
        val saved = p.getString("boot_fallback", null)
        if (saved == "") return emptySet()
        val fields = if (saved == null) legacyBootFallback()
            else saved.split(',').mapNotNull { name -> TapeTarget.entries.find { it.name == name } }.toSet()
        return fields.filterNotTo(mutableSetOf()) { p.getBoolean("boot_own_${it.name}", false) }
    }

    // 3.6.2 and later could write the folded length on its own. Unlike a complete
    // legacy boot, a partial boot with an explicit confirmation cannot be the
    // 3.6.1 example copied wholesale on the first edit.
    private fun confirmedPartialLegacyFolded(): Boolean =
        !p.contains("boot_fallback") && bootCarId == null && !bootExample &&
            p.getBoolean(FOLDED_CONFIRMED, false) && storedLength("boot_down_l") == 183.6f &&
            bootKeys.values.any { !p.contains(it) }

    // Older selections predate field provenance. A current source only covers the same figure.
    private fun legacyBootFallback(): Set<TapeTarget> = buildSet {
        val current = CarCatalogue.byId(bootCarId)?.boot
        val folded = storedLength("boot_down_l")
        if (current == null) {
            // A manual edit used to clear the ID but keep the example marked as confirmed.
            if (folded == 183.6f && !confirmedPartialLegacyFolded()) add(TapeTarget.BOOT_SEATS_DOWN_LENGTH)
            return@buildSet
        }
        addAll(current.fallback)
        if (storedLength("boot_ow") != current.openingWidthCm) add(TapeTarget.BOOT_OPENING_WIDTH)
        if (storedLength("boot_oh") != current.openingHeightCm) add(TapeTarget.BOOT_OPENING_HEIGHT)
        if (storedLength("boot_l") != current.lengthCm) add(TapeTarget.BOOT_LENGTH)
        if (storedLength("boot_w") != current.widthCm) add(TapeTarget.BOOT_WIDTH)
        if (storedLength("boot_h") != current.heightCm) add(TapeTarget.BOOT_HEIGHT)
        if (folded != current.seatsDownLengthCm) add(TapeTarget.BOOT_SEATS_DOWN_LENGTH)
    }

    /** Keep a confirmed measurement editable even when a longer normal length invalidates it. */
    internal val foldedLengthForEditor: Float? get() = foldedLength(bootFallback)

    private fun foldedLength(fallback: Set<TapeTarget>): Float? {
        // Keep the original value on disk until the user confirms or replaces it.
        if (!p.contains("boot_fallback") && TapeTarget.BOOT_SEATS_DOWN_LENGTH in fallback &&
            BootPreset.byId(bootCarId)?.generic != true) return null
        return storedLength("boot_down_l")?.takeIf { p.getBoolean(FOLDED_CONFIRMED, true) }
    }

    private fun readBoot(): Boot {
        val example = BootPreset.ESTATE.boot
        val fallback = bootFallback
        val folded = foldedLength(fallback)
        val stored = storedLength("boot_l") ?: example.lengthCm
        val length = if (TapeTarget.BOOT_LENGTH in fallback && folded != null) minOf(stored, folded) else stored
        return Boot(
            storedLength("boot_ow") ?: example.openingWidthCm,
            storedLength("boot_oh") ?: example.openingHeightCm,
            length,
            storedLength("boot_w") ?: example.widthCm,
            storedLength("boot_h") ?: example.heightCm,
            folded?.takeIf { it >= length },
            fallback = fallback,
        )
    }

    /** Keep every usable stored field when repairing data written by an older version. */
    private fun storedLength(key: String): Float? =
        if (p.contains(key)) p.getFloat(key, 0f)
            .takeIf { it in Dimensions.RANGE_CM }
        else null

    fun useExampleBoot() {
        saveBoot(BootPreset.ESTATE.boot, example = true, carId = BootPreset.ESTATE.id)
    }

    /** Play's install referrer was read: it is read once, on the first launch that reaches Play. */
    var referrerRead: Boolean
        get() = p.getBoolean("referrer_read", false)
        set(value) = p.edit().putBoolean("referrer_read", value).apply()

    /**
     * News and tips (see [News]). Android 13 and later ask the person first, so it starts off
     * there; before 13 there is no such question, and every note carries its Turn off.
     */
    var newsOn: Boolean
        get() = p.getBoolean("news_on", Build.VERSION.SDK_INT < 33)
        set(value) = p.edit().putBoolean("news_on", value).apply()

    /** The offer card was shown once: it never comes back, whatever the answer. */
    var newsOffered: Boolean
        get() = p.getBoolean("news_offered", false)
        set(value) = p.edit().putBoolean("news_offered", value).apply()

    var lastOpenAt: Long
        get() = p.getLong("last_open_at", 0L)
        set(value) = p.edit().putLong("last_open_at", value).apply()

    var updatedAt: Long
        get() = p.getLong("updated_at", 0L)
        set(value) = p.edit().putLong("updated_at", value).apply()

    var newsSentAt: List<Long>
        get() = p.getString("news_sent_at", null)?.split(',')?.mapNotNull { it.toLongOrNull() } ?: emptyList()
        set(value) = p.edit().putString("news_sent_at", value.joinToString(",")).apply()

    /** Answers the person got: a door verdict seen, an AR photo taken. Counted on the way back home. */
    var answers: Int
        get() = p.getInt("answers", 0)
        set(value) = p.edit().putInt("answers", value).apply()

    /** Where the app stands with Play's rating sheet: see [ReviewPolicy]. */
    var review: ReviewState
        get() {
            if (!p.contains(KEY_REVIEW_REQUESTS)) {
                // First read since 3.0.2: carry its one-shot flag over, once.
                val migrated = ReviewPolicy.migrated(answers, p.getBoolean(KEY_LEGACY_REVIEW_ASKED, false), System.currentTimeMillis())
                review = migrated
                return migrated
            }
            return ReviewState(
                answers = answers,
                requests = p.getInt(KEY_REVIEW_REQUESTS, 0),
                lastRequestAt = p.getLong(KEY_REVIEW_LAST_AT, 0L),
                answersAtLastRequest = p.getInt(KEY_REVIEW_ANSWERS_AT_LAST, 0),
            )
        }
        set(value) = p.edit()
            .putInt(KEY_REVIEW_REQUESTS, value.requests)
            .putLong(KEY_REVIEW_LAST_AT, value.lastRequestAt)
            .putInt(KEY_REVIEW_ANSWERS_AT_LAST, value.answersAtLastRequest)
            .remove(KEY_LEGACY_REVIEW_ASKED)
            .apply()

    /** Someone who used the app before the onboarding shipped goes straight home: see [earlyUser]. */
    fun isEarlyUser(firstInstall: Long, lastUpdate: Long): Boolean =
        earlyUser(firstInstall, lastUpdate, answers, myThings.isNotEmpty(),
            p.getInt(KEY_REVIEW_REQUESTS, 0).coerceAtLeast(if (p.getBoolean(KEY_LEGACY_REVIEW_ASKED, false)) 1 else 0),
            recentSizes.isNotEmpty())

    var onboardingDone: Boolean
        get() = p.getBoolean("onboarding_done", false)
        set(value) = p.edit { putBoolean("onboarding_done", value) }

    var onboardingSpaces: Set<String>
        get() = p.getString("onboarding_spaces", null)?.split(',')?.filter { it.isNotBlank() }?.toSet() ?: emptySet()
        set(value) = p.edit { putString("onboarding_spaces", value.joinToString(",")) }

    private companion object {
        // Several flags can be set in older files. The first true flag selects the passage.
        val spaceKeys = mapOf(
            Space.STAIRS to "stairs_selected", Space.LIFT to "lift_selected",
            Space.HALL to "hallway", Space.BOOT to "car_boot",
        )
        val unknown = BootProvenance(BootOrigin.UNKNOWN)
        const val FOLDED_CONFIRMED = "boot_down_confirmed"
        val bootKeys = mapOf(
            TapeTarget.BOOT_OPENING_WIDTH to "boot_ow", TapeTarget.BOOT_OPENING_HEIGHT to "boot_oh",
            TapeTarget.BOOT_LENGTH to "boot_l", TapeTarget.BOOT_WIDTH to "boot_w", TapeTarget.BOOT_HEIGHT to "boot_h",
        )
        val liftKeys = mapOf(
            TapeTarget.DOOR_WIDTH to "lift_dw", TapeTarget.DOOR_HEIGHT to "lift_dh",
            TapeTarget.CABIN_WIDTH to "lift_cw", TapeTarget.CABIN_DEPTH to "lift_cd", TapeTarget.CABIN_HEIGHT to "lift_ch",
        )
        const val KEY_RECENT_SIZES = "recent_sizes_v1"
        const val KEY_MY_THINGS = "my_things_v1"
        const val KEY_UNIT = "unit"
        const val KEY_LEGACY_REVIEW_ASKED = "review_asked"
        const val KEY_REVIEW_REQUESTS = "review_requests"
        const val KEY_REVIEW_LAST_AT = "review_last_at"
        const val KEY_REVIEW_ANSWERS_AT_LAST = "review_answers_at_last"
    }
}

/** Lossless snapshot of all persisted boot keys, including field provenances and flags. */
internal data class BootSnapshot(internal val entries: Map<String, Any>)

/**
 * The date set for the 3.1.0 launch, when the onboarding arrived. Data written by an earlier version
 * always counts. Without data, an install from before this date that was updated since is an early
 * user; a later install that only met an update before its first opening is not.
 */
const val EARLY_USER_CUTOFF_MS = 1_795_910_400_000L // 2026-11-29T00:00:00Z

fun earlyUser(firstInstallTime: Long, lastUpdateTime: Long, answers: Int,
    hasThings: Boolean, reviewRequests: Int, hasRecentSizes: Boolean): Boolean =
    answers > 0 || hasThings || reviewRequests > 0 || hasRecentSizes ||
        firstInstallTime < EARLY_USER_CUTOFF_MS && firstInstallTime < lastUpdateTime - 60_000L
