package com.gorisse.thomas.willitfit.data

import android.content.SharedPreferences
import androidx.lifecycle.SavedStateHandle
import com.gorisse.thomas.willitfit.fit.*
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.Parameterized
import java.time.LocalDate

/** The fixtures are snapshots of the old writers, not exports from the current Prefs. */
@RunWith(Parameterized::class)
class SavedByOlderVersionsTest(private val version: String) {
    companion object {
        @JvmStatic
        @Parameterized.Parameters(name = "{0}")
        fun versions() = listOf("3.0.2", "3.0.10", "3.1.0", "3.3.0", "3.6.3", "3.7.6", "3.7.7")
    }

    private val lastObject = Dimensions(219.71f, 95.4f, 85.2f, presetId = "sofa3")
    private val shelf = Dimensions(78.4f, 32.5f, 219.71f)
    private val named = listOf(
        Thing("Canapé | 100% 🛋", Dimensions(220f, 95f, 85f, presetId = "sofa3")),
        Thing("Étagère haute", shelf),
    )
    private val extra = Thing("Another chair", Dimensions(51.2f, 62.3f, 81.4f))

    private fun load(file: SharedPreferences, entries: JSONObject) {
        val edit = file.edit()
        for (key in entries.keys()) {
            val entry = entries.getJSONObject(key)
            when (entry.getString("type")) {
                "float" -> edit.putFloat(key, entry.getDouble("value").toFloat())
                "int" -> edit.putInt(key, entry.getInt("value"))
                "long" -> edit.putLong(key, entry.getLong("value"))
                "boolean" -> edit.putBoolean(key, entry.getBoolean("value"))
                "string" -> edit.putString(key, entry.getString("value"))
                else -> error("Unknown preference type: $entry")
            }
        }
        edit.commit()
    }

    @Test fun readThenWriteUnrelatedValuesAndReadAgain() {
        val fixture = JSONObject(checkNotNull(javaClass.getResourceAsStream("/saved/$version.json"))
            .bufferedReader().use { it.readText() })
        val file = MemoryPreferences()
        val moving = MemoryPreferences()
        load(file, fixture.getJSONObject("will_it_fit"))
        load(moving, fixture.getJSONObject("moving_day"))
        val before = file.all
        val dates = moving.all
        val prefs = Prefs(file, moving)
        val start = System.currentTimeMillis()
        val review = prefs.review
        val expected = before.toMutableMap()
        if (version == "3.0.2") {
            assertEquals(9, review.answers)
            assertEquals(1, review.requests)
            assertEquals(9, review.answersAtLastRequest)
            assertTrue(review.lastRequestAt in start..System.currentTimeMillis())
            expected.remove("review_asked")
            expected["review_requests"] = 1
            expected["review_last_at"] = review.lastRequestAt
            expected["review_answers_at_last"] = 9
        } else {
            assertEquals(ReviewState(9, 2, 1795900000000L, 8), review)
        }
        val things = if ("my_things_v1" in before) named else emptyList()
        assertPersonalValues(prefs, things, review)
        assertEquals("Reading may only perform the documented rating migration", expected, file.all)
        assertEquals(dates, moving.all)

        prefs.unit = LengthUnit.INCH
        assertEquals(lastObject, prefs.dimensions)
        assertEquals(things, prefs.myThings)
        assertEquals(Door(78.4f, 203.71f), prefs.door)
        assertEquals(expected + ("unit" to "INCH"), file.all)
        prefs.unit = LengthUnit.CM
        prefs.myThings = MyThings.add(prefs.myThings, extra)
        expected["my_things_v1"] = if (things.isEmpty()) "Another+chair|51.2,62.3,81.4"
            else before.getValue("my_things_v1").toString() + "\nAnother+chair|51.2,62.3,81.4"
        assertEquals(expected, file.all)
        val reopened = Prefs(file, moving)
        assertPersonalValues(reopened, things + extra, review)
        // A new ViewModel has no surviving in-memory editedDoor. It must read the same
        // door from the personal file when Android reconstructs it with an empty handle.
        val editor = CheckEditorViewModel(reopened, MemoryPreferences(), SavedStateHandle())
        assertEquals(Door(78.4f, 203.71f), editor.door)
        assertNull(editor.shared)
        assertEquals(expected, file.all)
        assertEquals(dates, moving.all)

        // Taking off the chair's legs adds one optional line. The old reader still gets 81.4 cm.
        val chair = Thing(extra.name, extra.dims, 12f, legsGuessed = true)
        reopened.myThings = MyThings.add(reopened.myThings, chair)
        val oldLines = expected.getValue("my_things_v1").toString()
        val stored = checkNotNull(file.getString("my_things_v1", null))
        assertEquals(oldLines + "\nlegs:Another+chair:51.2,62.3,81.4:12.0:guess", stored)
        assertEquals(oldLines.lines(), stored.lines().filter { it.indexOf('|') > 0 })
        assertPersonalValues(Prefs(file, moving), things + chair, review)

        if (version == "3.6.3") {
            // Completing the remaining fields must not make the older, explicitly entered
            // folded measurement suddenly look like a copied example.
            reopened.setBootField(TapeTarget.BOOT_OPENING_HEIGHT, 80.2f)
            reopened.setBootField(TapeTarget.BOOT_WIDTH, 104.4f)
            reopened.setBootField(TapeTarget.BOOT_HEIGHT, 69.2f)
            val completed = Prefs(file, moving)
            assertEquals(Boot(108.4f, 80.2f, 101.71f, 104.4f, 69.2f, 183.6f), completed.boot)
            assertEquals(183.6f, completed.foldedLengthForEditor)
            assertEquals(emptySet<TapeTarget>(), completed.missingBootFields)
        }
    }

    private fun assertPersonalValues(prefs: Prefs, things: List<Thing>, review: ReviewState) {
        assertEquals(LengthUnit.CM, prefs.unit)
        assertEquals(lastObject, prefs.dimensions)
        assertEquals(things, prefs.myThings)
        assertEquals(if (version == "3.0.2") emptyList<Dimensions>() else listOf(lastObject, shelf), prefs.recentSizes)
        val door = Door(78.4f, 203.71f)
        assertEquals(door, prefs.door)
        assertTrue(prefs.doorTyped)
        val hall = if (version == "3.0.2") Hall.typicalFor(LengthUnit.CM) else Hall(91.4f, 103.71f, 241.2f)
        assertEquals(hall, prefs.hall)
        assertEquals(version != "3.0.2", prefs.hallTyped)
        assertEquals(if (version == "3.0.2") Space.DOOR else Space.HALL, prefs.selectedSpace)

        val hasStairs = version in listOf("3.3.0", "3.6.3", "3.7.6", "3.7.7")
        // The invalid 3.3.0 rise is repaired for checking; its raw value must survive.
        val stairs = Stairs(78.4f, 209.71f, if (version == "3.3.0") 18f else 18.4f, 27.2f, true)
        assertEquals(if (hasStairs) stairs else Stairs.TYPICAL, prefs.stairs)
        assertEquals(hasStairs, prefs.stairsTyped)
        val hasLift = version !in listOf("3.0.2", "3.0.10")
        val partial = version in listOf("3.6.3", "3.7.6", "3.7.7")
        val typicalLift = Lift.typicalFor(LengthUnit.CM)
        val lift = Lift(81.4f, 201.71f, 112.4f,
            if (partial) typicalLift.cabinDepthCm else 143.71f,
            if (partial) typicalLift.cabinHeightCm else 221.2f)
        val missingLift = when {
            !hasLift -> TapeTarget.LIFT.toSet()
            partial -> setOf(TapeTarget.CABIN_DEPTH, TapeTarget.CABIN_HEIGHT)
            else -> emptySet()
        }
        assertEquals(if (hasLift) lift else typicalLift, prefs.lift)
        assertEquals(hasLift, prefs.hasLiftMeasurements)
        assertEquals(missingLift, prefs.missingLiftFields)

        val boot = when (version) {
            "3.0.2" -> BootPreset.ESTATE.boot.copy(seatsDownLengthCm = null)
            "3.6.3" -> Boot(108.4f, 72.9f, 101.71f, 104.3f, 68f, 183.6f)
            "3.7.6" -> Boot(101.2f, 74f, 64.5f, 98.4f, 60f, 130.71f)
            "3.7.7" -> Boot(107.4f, 72.9f, 105.5f, 104.3f, 68f, 183.6f)
            else -> Boot(108.4f, 80.2f, 101.71f, 104.4f, 69.2f,
                if (hasStairs) 219.71f else null)
        }
        val missingBoot = when (version) {
            "3.0.2" -> TapeTarget.BOOT.toSet()
            "3.6.3" -> setOf(TapeTarget.BOOT_OPENING_HEIGHT, TapeTarget.BOOT_WIDTH, TapeTarget.BOOT_HEIGHT)
            else -> emptySet()
        }
        assertEquals(boot, prefs.boot)
        assertEquals(boot.seatsDownLengthCm, prefs.foldedLengthForEditor)
        assertEquals(missingBoot.isEmpty(), prefs.bootTyped)
        assertEquals(version != "3.0.2", prefs.hasBootMeasurements)
        assertEquals(missingBoot, prefs.missingBootFields)
        assertEquals(Home(door, hall, boot, lift.takeIf { hasLift }, stairs.takeIf { hasStairs },
            missingLift, missingBoot), prefs.savedHome())
        val carId = when (version) {
            "3.7.6" -> "clio"
            "3.7.7" -> "estate"
            else -> null
        }
        assertEquals(carId, prefs.bootCarId)
        if (carId == null) {
            assertNull(prefs.selectedCar)
            assertTrue(prefs.bootProvenance.values.all { it == BootProvenance(BootOrigin.UNKNOWN) })
        } else {
            val car = checkNotNull(prefs.selectedCar)
            val yours = if (version == "3.7.6") setOf(BootMeasure.WIDTH, BootMeasure.SEATS_DOWN_LENGTH) else emptySet()
            assertEquals(carId, car.id)
            assertEquals(boot, car.boot)
            assertEquals(yours, car.yours)
            val url = if (version == "3.7.6")
                "https://ridc.org.uk/features-reviews/out-and-about/choosing-car/car/clio-tce-5dr-hatch-2020"
                else "https://ridc.org.uk/features-reviews/out-and-about/choosing-car/car/peugeot-308sw-puretech-130-stop-start-allure-5dr"
            for (field in BootMeasure.entries) {
                val provenance = when (field) {
                    in yours -> BootProvenance(BootOrigin.UNKNOWN)
                    BootMeasure.HEIGHT -> BootProvenance(BootOrigin.ESTIMATED)
                    else -> BootProvenance(BootOrigin.CATALOGUE, CarSource("RiDC", url))
                }
                assertEquals(field.name, provenance, prefs.bootProvenance[field])
            }
        }
        assertEquals(9, prefs.answers)
        assertEquals(review, prefs.review)
        val hasNews = version != "3.0.2"
        assertEquals(hasNews, prefs.referrerRead)
        assertEquals(hasNews, prefs.newsOffered)
        if (hasNews) assertFalse(prefs.newsOn)
        assertEquals(if (hasNews) 1796000000000L else 0L, prefs.lastOpenAt)
        assertEquals(if (hasNews) 1795900000000L else 0L, prefs.updatedAt)
        assertEquals(if (hasNews) listOf(1795800000000L, 1795900000000L) else emptyList<Long>(), prefs.newsSentAt)
        assertEquals(hasLift, prefs.onboardingDone)
        assertEquals(if (hasLift) setOf("DOOR", "HALL") else emptySet<String>(), prefs.onboardingSpaces)
        val date = if (partial) LocalDate.of(2099, 12, 30) else null
        assertEquals(date, prefs.movingDayDate)
        assertEquals(date, prefs.movingDayReminded)
    }
}
