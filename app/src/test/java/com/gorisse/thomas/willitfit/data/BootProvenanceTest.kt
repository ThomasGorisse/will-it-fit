package com.gorisse.thomas.willitfit.data

import androidx.lifecycle.SavedStateHandle
import com.gorisse.thomas.willitfit.fit.Boot
import com.gorisse.thomas.willitfit.fit.BootMeasure
import com.gorisse.thomas.willitfit.fit.BootOrigin
import com.gorisse.thomas.willitfit.fit.BootProvenance
import com.gorisse.thomas.willitfit.fit.CarCatalogue
import com.gorisse.thomas.willitfit.fit.CarSource
import com.gorisse.thomas.willitfit.fit.TapeSet
import com.gorisse.thomas.willitfit.fit.TapeTarget
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BootProvenanceTest {
    private val file = MemoryPreferences()
    private fun open() = Prefs(file, MemoryPreferences())
    private val unknown = BootProvenance(BootOrigin.UNKNOWN)
    private val typed = BootProvenance(BootOrigin.TYPED)
    private val measured = BootProvenance(BootOrigin.MEASURED_AR)

    @Test fun migrate376SelectedCarWithAConfirmedEstimateWithoutGuessingItsInputMethod() {
        // 47208ed: saveBoot for the A4, then setBootField for width at the same value.
        // Missing height used the estate stand-in. The optional folded length had no key.
        file.edit()
            .putString("boot_car_id", "audi-a4-sedan-2009")
            .putString("boot_fallback", "BOOT_HEIGHT,BOOT_SEATS_DOWN_LENGTH")
            .putBoolean("boot_example", false)
            .putFloat("boot_ow", 97.7f).putFloat("boot_oh", 50.3f)
            .putFloat("boot_l", 105.8f).putFloat("boot_w", 100f).putFloat("boot_h", 68f)
            .putBoolean("boot_typed", true).putBoolean("boot_down_confirmed", true)
            .putBoolean("boot_own_BOOT_WIDTH", true)
            .apply()
        val before = file.all
        val car = open().selectedCar!!
        assertEquals("audi-a4-sedan-2009", car.id)
        assertEquals(Boot(97.7f, 50.3f, 105.8f, 100f, 68f,
            fallback = setOf(TapeTarget.BOOT_HEIGHT, TapeTarget.BOOT_SEATS_DOWN_LENGTH)), car.boot)
        assertEquals(setOf(BootMeasure.WIDTH), car.yours)
        assertEquals(setOf(BootMeasure.OPENING_HEIGHT, BootMeasure.LENGTH, BootMeasure.HEIGHT,
            BootMeasure.SEATS_DOWN_LENGTH), car.estimated)
        val original = CarCatalogue.byId(car.id)!!
        assertEquals(original.sourceByMeasure - BootMeasure.WIDTH, car.sourceByMeasure)
        assertEquals(BootOrigin.CATALOGUE, car.provenance.getValue(BootMeasure.OPENING_WIDTH).origin)
        assertEquals(BootProvenance(BootOrigin.ESTIMATED, original.sourceByMeasure.getValue(BootMeasure.LENGTH)),
            car.provenance[BootMeasure.LENGTH])
        assertEquals(unknown, car.provenance[BootMeasure.WIDTH])
        assertEquals(unknown, car.provenance[BootMeasure.HEIGHT])
        assertEquals(unknown, car.provenance[BootMeasure.SEATS_DOWN_LENGTH])
        assertEquals(before, file.all)

        open().setBootField(TapeTarget.BOOT_HEIGHT, 64.5f)
        val expected = car.provenance + (BootMeasure.HEIGHT to typed)
        val snapshot = file.all
        for (field in BootMeasure.entries) {
            val key = "boot_origin_${field.target.name}"
            assertEquals(key, expected.getValue(field).origin.name, snapshot[key])
        }
        for (field in listOf(BootMeasure.OPENING_WIDTH, BootMeasure.OPENING_HEIGHT, BootMeasure.LENGTH)) {
            val key = "boot_origin_${field.target.name}"
            val source = original.sourceByMeasure.getValue(field)
            assertEquals(source.name, snapshot["${key}_name"])
            assertEquals(source.url, snapshot["${key}_url"])
        }
        val reopened = open().selectedCar!!
        assertEquals(expected, reopened.provenance)
        assertEquals(car.yours + BootMeasure.HEIGHT, reopened.yours)
        assertEquals(car.estimated - BootMeasure.HEIGHT, reopened.estimated)
        assertEquals(car.sourceByMeasure, reopened.sourceByMeasure)
        assertEquals(car.id, reopened.id)

        file.edit().remove("boot_car_id").apply()
        assertEquals(expected, open().bootProvenance)
    }

    @Test fun migrate376PartialBootWithoutCarOrFoldedLength() {
        // 3.7.6 setBootField on an empty file wrote only these four keys.
        file.edit().putBoolean("boot_own_BOOT_OPENING_WIDTH", true)
            .putBoolean("boot_example", false).putFloat("boot_ow", 107.4f)
            .putBoolean("boot_typed", true).apply()
        val prefs = open()
        assertTrue(prefs.bootProvenance.values.all { it == unknown })
        assertNull(prefs.bootCarId)
        assertEquals(107.4f, prefs.boot.openingWidthCm, 0f)
        assertEquals(TapeTarget.BOOT.toSet() - TapeTarget.BOOT_OPENING_WIDTH, prefs.missingBootFields)
        assertNull(prefs.foldedLengthForEditor)
        prefs.setFoldedLength(180.25f)
        assertEquals(180.25f, open().foldedLengthForEditor)
        assertEquals(typed, open().bootProvenance[BootMeasure.SEATS_DOWN_LENGTH])
        assertEquals(unknown, open().bootProvenance[BootMeasure.OPENING_WIDTH])
        assertNull(open().selectedCar)
    }

    @Test fun everySelectionReplacesAllSixRecordsIncludingMissingFields() {
        for (car in CarCatalogue.presets + CarCatalogue.cars) {
            open().chooseCar(car)
            assertEquals(car.id, car, open().selectedCar)
        }
    }

    @Test fun aLegacyCarIdCannotCreditAChangedFigureOrARepairedDefault() {
        // A 3.7.6 selection with a different published length and a missing height key.
        file.edit().putString("boot_car_id", "estate").putString("boot_fallback", "")
            .putFloat("boot_ow", 107.4f).putFloat("boot_oh", 72.9f)
            .putFloat("boot_l", 105.51f).putFloat("boot_w", 104.3f)
            .putFloat("boot_down_l", 183.6f).putBoolean("boot_down_confirmed", true)
            .putBoolean("boot_example", false).putBoolean("boot_typed", true).apply()
        val saved = open().selectedCar!!
        assertEquals(105.51f, saved.boot.lengthCm, 0f)
        assertEquals(unknown, saved.provenance[BootMeasure.LENGTH])
        assertEquals(unknown, saved.provenance[BootMeasure.HEIGHT])
        assertNull(saved.sourceByMeasure[BootMeasure.LENGTH])
        assertEquals(BootOrigin.CATALOGUE, saved.provenance.getValue(BootMeasure.SEATS_DOWN_LENGTH).origin)
        assertEquals(183.6f, saved.boot.seatsDownLengthCm)
    }

    @Test fun typingAndMeasuringOnlyReplaceTheConfirmedFieldEvenAtTheSameValue() {
        val car = CarCatalogue.byId("alfa-romeo-tonale-2022")!!
        val prefs = open()
        prefs.chooseCar(car)
        assertEquals(6, car.provenance.size)
        assertEquals(BootOrigin.ESTIMATED, car.provenance.getValue(BootMeasure.OPENING_WIDTH).origin)
        prefs.setBootField(TapeTarget.BOOT_OPENING_WIDTH, car.boot.openingWidthCm)
        val first = car.provenance + (BootMeasure.OPENING_WIDTH to typed)
        assertEquals(first, open().selectedCar!!.provenance)

        val editor = CheckEditorViewModel(open(), MemoryPreferences(), SavedStateHandle())
        editor.tapeSpace(TapeSet.BOOT, TapeTarget.BOOT_WIDTH, 97.2f)
        val second = first + (BootMeasure.WIDTH to measured)
        assertEquals(second, open().bootProvenance)
        open().setFoldedLength(155.25f)
        val restored = open().selectedCar!!
        assertEquals(car.id, restored.id)
        assertEquals(car.boot.copy(widthCm = 97.2f, seatsDownLengthCm = 155.25f), restored.boot)
        assertEquals(second + (BootMeasure.SEATS_DOWN_LENGTH to typed), restored.provenance)
        assertEquals(car.sourceByMeasure - restored.yours, restored.sourceByMeasure)
        assertEquals(car.sources, restored.sources)
        assertEquals(restored, open().selectedCar)

        open().setBootField(TapeTarget.BOOT_WIDTH, 97.2f)
        assertEquals(restored.provenance + (BootMeasure.WIDTH to typed), open().bootProvenance)
        open().chooseCar(car)
        assertEquals(car, open().selectedCar)
    }

    @Test fun aSavedCitationAndEstimateSurviveAChangedCatalogueEntry() {
        val car = CarCatalogue.byId("estate")!!
        val field = BootMeasure.LENGTH
        val earlier = BootProvenance(BootOrigin.ESTIMATED, CarSource("Earlier edition", "https://example.org/boot"))
        open().chooseCar(car.copy(estimated = car.estimated + field, provenance = car.provenance + (field to earlier)))
        open().setBootField(TapeTarget.BOOT_HEIGHT, 70f)
        val saved = open().selectedCar!!
        assertEquals(earlier, saved.provenance[field])
        assertEquals(earlier.source, saved.sourceByMeasure[field])
        assertTrue(field in saved.estimated)
        assertTrue(earlier.source in saved.sources)
    }

    @Test fun factoryRestoreSnapshotRestoresPersonalCopyAndAllProvenancesLosslessly() {
        val golf = CarCatalogue.byId("volkswagen-golf-2019")!!
        val clio = CarCatalogue.byId("clio")!!
        val prefs = open()
        prefs.chooseCar(golf)
        assertNull("Untouched car has no edits to restore", prefs.factoryRestoreSnapshot(golf))

        prefs.setBootField(TapeTarget.BOOT_OPENING_WIDTH, 111f)
        prefs.setBootField(TapeTarget.BOOT_WIDTH, 102.5f, measuredByAr = true)
        prefs.setFoldedLength(158f)
        val editedCar = open().selectedCar!!
        val editedProvenance = open().bootProvenance
        val editedKeys = file.all

        assertNull("Picking another car must not trigger factory restore", prefs.factoryRestoreSnapshot(clio))
        assertNull("Picking the saved row must not trigger factory restore", prefs.factoryRestoreSnapshot(editedCar.copy(id = "saved")))

        val snapshot = prefs.factoryRestoreSnapshot(golf)!!
        prefs.chooseCar(golf)
        assertEquals(103.5f, open().boot.openingWidthCm, 0f)
        assertTrue(open().selectedCar!!.yours.isEmpty())

        val commitsBefore = file.commits
        prefs.restoreBoot(snapshot)
        assertEquals("Undo is written synchronously", commitsBefore + 1, file.commits)
        assertEquals(editedCar, open().selectedCar)
        assertEquals(editedProvenance, open().bootProvenance)
        assertEquals(111f, open().boot.openingWidthCm, 0f)
        assertEquals(102.5f, open().boot.widthCm, 0f)
        assertEquals(158f, open().foldedLengthForEditor)
        assertEquals(typed, open().bootProvenance[BootMeasure.OPENING_WIDTH])
        assertEquals(measured, open().bootProvenance[BootMeasure.WIDTH])
        assertEquals(typed, open().bootProvenance[BootMeasure.SEATS_DOWN_LENGTH])
        assertEquals(BootOrigin.CATALOGUE, open().bootProvenance.getValue(BootMeasure.OPENING_HEIGHT).origin)
        assertEquals(unknown, open().bootProvenance[BootMeasure.HEIGHT])
        assertEquals(editedKeys, file.all)
    }

    @Test fun factoryRestoreSnapshotCapturesSameValueConfirmation() {
        val estate = CarCatalogue.byId("estate")!!
        val prefs = open()
        prefs.chooseCar(estate)
        prefs.setBootField(TapeTarget.BOOT_HEIGHT, estate.boot.heightCm)
        val confirmed = open().selectedCar!!
        val snapshot = prefs.factoryRestoreSnapshot(estate)!!

        prefs.chooseCar(estate)
        assertTrue(open().selectedCar!!.yours.isEmpty())

        prefs.restoreBoot(snapshot)
        assertEquals(confirmed, open().selectedCar)
        assertEquals(typed, open().bootProvenance[BootMeasure.HEIGHT])
    }
}
