package com.gorisse.thomas.willitfit.data

import com.gorisse.thomas.willitfit.fit.Boot
import com.gorisse.thomas.willitfit.fit.BootMeasure
import com.gorisse.thomas.willitfit.fit.BootPreset
import com.gorisse.thomas.willitfit.fit.CarCatalogue
import com.gorisse.thomas.willitfit.fit.Dimensions
import com.gorisse.thomas.willitfit.fit.LengthUnit
import com.gorisse.thomas.willitfit.fit.Lift
import com.gorisse.thomas.willitfit.fit.checkCarBoot
import com.gorisse.thomas.willitfit.fit.checkLift
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import com.gorisse.thomas.willitfit.fit.Door
import com.gorisse.thomas.willitfit.fit.Preset
import com.gorisse.thomas.willitfit.fit.checkDoor
import com.gorisse.thomas.willitfit.fit.dimensionsIn
import com.gorisse.thomas.willitfit.fit.sizesFromText
import com.gorisse.thomas.willitfit.fit.Hall
import com.gorisse.thomas.willitfit.fit.SharedCheck
import com.gorisse.thomas.willitfit.fit.Space
import com.gorisse.thomas.willitfit.fit.homeVerdict
import com.gorisse.thomas.willitfit.fit.movingDay
import com.gorisse.thomas.willitfit.fit.TapeTarget
import com.gorisse.thomas.willitfit.ui.validField
import org.junit.Test

class PrefsSpacesTest {
    private val file = MemoryPreferences()
    private fun open(unit: LengthUnit = LengthUnit.CM) = Prefs(file, MemoryPreferences()).also { it.unit = unit }
    private val boot = Boot(65f, 66f, 95f, 96f, 67f, 150f)
    private val lift = Lift(65f, 190f, 95f, 115f, 205f)
    private val cube = Dimensions(70f, 70f, 70f)
    private val invalid = listOf(0f, 1001f, Float.NaN, Float.POSITIVE_INFINITY, Float.NEGATIVE_INFINITY)

    @Test fun changingPassageReplacesAnyPreviousSelectionAfterReopening() {
        for (previous in Space.entries) {
            for (next in Space.entries) {
                open().selectedSpace = previous
                open().selectedSpace = next
                assertEquals(next, open().selectedSpace)
            }
        }
    }

    @Test fun olderSelectionsMayHaveSeveralFlagsSet() {
        assertEquals(Space.DOOR, open().selectedSpace)
        for ((key, expected) in listOf(
            "car_boot" to Space.BOOT, "hallway" to Space.HALL,
            "lift_selected" to Space.LIFT, "stairs_selected" to Space.STAIRS,
        )) {
            file.edit().putBoolean(key, true).apply()
            assertEquals(expected, open().selectedSpace)
        }
    }

    @Test fun aUsualHallwaySizeSavedByAnOlderVersionMayNeverHaveBeenGiven() {
        assertEquals(emptySet<TapeTarget>(), open().missingHallFields)
        // Up to 3.8.1, typing the width alone saved the three sides.
        file.edit().putFloat("hall_w", 100f).putFloat("hall_t", 90f).putFloat("hall_c", 240f).apply()
        assertEquals(setOf(TapeTarget.HALL_TURN_WIDTH, TapeTarget.HALL_CEILING), open().missingHallFields)
        // The usual size of the other unit too, and only until it is typed.
        file.edit().putFloat("hall_t", 36 * LengthUnit.CM_PER_INCH).apply()
        assertEquals(setOf(TapeTarget.HALL_TURN_WIDTH, TapeTarget.HALL_CEILING), open().missingHallFields)
        open().run { setHallField(hall, TapeTarget.HALL_TURN_WIDTH) }
        assertEquals(setOf(TapeTarget.HALL_CEILING), open().missingHallFields)
        assertEquals(setOf(TapeTarget.HALL_CEILING), open()
            .openWorkingCopy(MemoryPreferences(), SharedCheck(cube, Space.DOOR, door = Door(80f, 200f))).missingHallFields)
    }

    @Test fun importedWasherStaysMetricWhenReopenedInInches() {
        val prefs = open(LengthUnit.INCH)
        val listed = sizesFromText("60 × 60 × 85 cm", prefs.unit)!!.applyTo(prefs.dimensions)
        prefs.dimensions = listed
        val door = Door(60.5f, 200f)
        repeat(2) {
            val restored = open(LengthUnit.INCH).dimensions
            assertEquals(listed, restored)
            assertEquals(0.5f, checkDoor(restored, door).marginCm, 0.00001f)
        }
        prefs.dimensions = Preset.WASHER.dimensions
        assertEquals(-0.46f, checkDoor(open(LengthUnit.INCH).dimensions, door).marginCm, 0.00001f)
        file.edit().remove("src").remove("preset").apply()
        assertEquals(Preset.WASHER.dimensionsIn(LengthUnit.INCH), open(LengthUnit.INCH).dimensions)
    }

    @Test fun aSingleMeasuredLiftWidthCanBlockTheHome() {
        file.edit().putFloat("lift_dw", 65f).apply()
        assertTrue(open().hasLiftMeasurements)
        val home = open().savedHome().copy(door = Door(250f, 250f), hall = Hall(250f, 250f, 250f))
        val row = movingDay(cube, home)
        assertFalse(row.getsIn)
        assertEquals(-5f, row.lift!!.marginCm, 0f)
        assertEquals(Space.LIFT to row.lift, homeVerdict(row, false).blockedAt)
    }

    @Test fun everyCatalogueCarPassesTheEditorAndBootCheckAfterReopening() {
        val prefs = open()
        val load = Dimensions(170f, 40f, 40f)
        for (car in CarCatalogue.cars) {
            prefs.chooseCar(car)
            val restored = open()
            val space = restored.boot
            assertEquals(car.id, car.boot, space)
            assertTrue(car.id, space.isValid)
            assertTrue(car.id, space.seatsDownLengthCm?.let { it >= space.lengthCm } != false)
            for (unit in LengthUnit.entries) {
                assertTrue(car.id, validField(null, restored.foldedLengthForEditor, unit, restored.foldedLengthRange))
            }
            val verdict = checkCarBoot(load, space, restored.missingBootFields)
            assertTrue(car.id, verdict.marginCm.isFinite())
            val down = TapeTarget.BOOT_SEATS_DOWN_LENGTH
            if ((car.boot.fallback - down).isNotEmpty()) {
                assertFalse(car.id, verdict.fits)
                val needed = verdict.missing
                if (needed == null) {
                    assertTrue(car.id, verdict.marginCm < 0f)
                } else {
                    assertTrue(car.id, needed in car.boot.fallback)
                    assertEquals(car.id, 0f, verdict.marginCm, 0f)
                }
            } else if (down in car.boot.fallback) {
                assertFalse(car.id, verdict.rearSeatsDown)
            }
            assertFalse(car.id, verdict.rearSeatsDown && space.seatsDownLengthCm == null)
        }
    }

    @Test fun aTypedCorrectionKeepsTheCarSourcesAndEveryOtherEstimateAcrossReopen() {
        val car = CarCatalogue.byId("audi-a4-sedan-2009")!!
        val prefs = open()
        prefs.chooseCar(car)
        prefs.setBootField(TapeTarget.BOOT_OPENING_HEIGHT, 55f)
        val edited = prefs.selectedCar!!
        assertEquals(car.id, edited.id)
        assertEquals(car.boot.copy(openingHeightCm = 55f), edited.boot)
        assertEquals(setOf(BootMeasure.OPENING_HEIGHT), edited.yours)
        assertEquals(car.estimated - BootMeasure.OPENING_HEIGHT, edited.estimated)
        assertTrue(edited.sources.size > 1)
        assertEquals(car.sources, edited.sources)
        assertEquals(car.sourceByMeasure - BootMeasure.OPENING_HEIGHT, edited.sourceByMeasure)
        assertEquals(edited, open().selectedCar)
        assertEquals(TapeTarget.BOOT_HEIGHT, movingDay(Dimensions(40f, 40f, 40f), open().savedHome()).boot.missing)

        // Confirming the same number is also an edit.
        prefs.setBootField(TapeTarget.BOOT_HEIGHT, car.boot.heightCm)
        val confirmed = open().selectedCar!!
        assertEquals(edited.yours + BootMeasure.HEIGHT, confirmed.yours)
        assertEquals(edited.estimated - BootMeasure.HEIGHT, confirmed.estimated)
        assertTrue(movingDay(Dimensions(40f, 40f, 40f), open().savedHome()).boot.fits)
        prefs.chooseCar(car)
        assertEquals(car, open().selectedCar)
    }

    @Test fun anUnknownNormalLengthCannotInvalidateAShorterMeasuredFoldedFloor() {
        val prefs = open()
        prefs.chooseCar(CarCatalogue.byId("toyota-iq-2008")!!)
        prefs.setFoldedLength(69f)
        val restored = open()
        assertEquals(69f, restored.boot.seatsDownLengthCm)
        assertTrue(TapeTarget.BOOT_LENGTH in restored.boot.fallback)
        assertTrue(validField(null, restored.foldedLengthForEditor, restored.unit, restored.foldedLengthRange))
    }

    @Test fun oldSelectionCannotCiteNewCatalogueFiguresForStoredValues() {
        val car = CarCatalogue.byId("peugeot-3008-2009")!!
        open().chooseCar(car)
        file.edit().remove("boot_fallback").putFloat("boot_oh", 72.9f)
            .putFloat("boot_down_l", 183.6f).apply()

        val restored = open().selectedCar!!
        val changed = setOf(BootMeasure.OPENING_HEIGHT, BootMeasure.SEATS_DOWN_LENGTH)
        assertEquals(changed.map { it.target }.toSet(), restored.boot.fallback)
        assertEquals(72.9f, restored.boot.openingHeightCm, 0f)
        assertNull(restored.boot.seatsDownLengthCm)
        assertEquals(car.sourceByMeasure - changed, restored.sourceByMeasure)
        assertTrue(restored.yours.isEmpty())
        assertEquals(TapeTarget.BOOT_OPENING_HEIGHT, checkCarBoot(Dimensions(40f, 40f, 40f), restored.boot).missing)
        assertEquals(car, CarCatalogue.search("", saved = restored).single { it.id == car.id })

        open().setBootField(TapeTarget.BOOT_OPENING_HEIGHT, 72.9f)
        val load = Dimensions(170f, 40f, 40f)
        assertEquals(TapeTarget.BOOT_SEATS_DOWN_LENGTH, checkCarBoot(load, open().boot).missing)
        open().setFoldedLength(183.6f)
        assertEquals(changed, open().selectedCar!!.yours)
        assertTrue(checkCarBoot(load, open().boot).fits)
    }

    @Test fun legacyManualEditWithNoCarIdCannotConfirmTheExampleFoldedLength() {
        val load = Dimensions(170f, 40f, 40f)
        open().boot = boot.copy(seatsDownLengthCm = 183.6f)
        file.edit().remove("boot_fallback").putBoolean("boot_down_confirmed", true).apply()
        val prefs = open()
        assertNull(prefs.bootCarId)
        assertNull(prefs.foldedLengthForEditor)
        assertFalse(movingDay(load, prefs.savedHome()).boot.fits)
        prefs.setBootField(TapeTarget.BOOT_WIDTH, 97f)
        assertEquals(TapeTarget.BOOT_SEATS_DOWN_LENGTH, movingDay(load, open().savedHome()).boot.missing)
        prefs.setFoldedLength(183.6f)
        val confirmed = movingDay(load, open().savedHome()).boot
        assertTrue(confirmed.fits && confirmed.rearSeatsDown)
    }

    @Test fun oldCatalogueFallbackIsDroppedUntilTheFoldedLengthIsConfirmed() {
        val car = CarCatalogue.byId("citroen-berlingo-van-xl-2018")!!
        val prefs = open()
        prefs.chooseCar(car)
        file.edit().remove("boot_fallback").putFloat("boot_down_l", 183.6f).apply()
        assertNull(open().foldedLengthForEditor)
        prefs.setFoldedLength(240f)
        val edited = open().selectedCar!!
        assertEquals(car.id, edited.id)
        assertEquals(setOf(BootMeasure.SEATS_DOWN_LENGTH), edited.yours)
        assertEquals(car.estimated - BootMeasure.SEATS_DOWN_LENGTH, edited.estimated)
        assertEquals(240f, edited.boot.seatsDownLengthCm)
        assertTrue(edited.boot.fallback.isEmpty())
    }

    @Test fun invalidBootFieldsNeverReplaceAStoredBoot() {
        for (bad in invalid) for (value in listOf(
            boot.copy(openingWidthCm = bad), boot.copy(openingHeightCm = bad),
            boot.copy(lengthCm = bad), boot.copy(widthCm = bad), boot.copy(heightCm = bad),
            boot.copy(seatsDownLengthCm = bad),
        )) {
            open().boot = boot
            open().boot = value
            assertEquals(boot, open().boot)
            assertTrue(open().bootTyped)
            assertFalse(checkCarBoot(cube, open().boot).fits)
        }
    }

    @Test fun invalidLiftFieldsNeverReplaceAStoredLift() {
        for (bad in invalid) for (value in listOf(
            lift.copy(doorWidthCm = bad), lift.copy(doorHeightCm = bad),
            lift.copy(cabinWidthCm = bad), lift.copy(cabinDepthCm = bad), lift.copy(cabinHeightCm = bad),
        )) {
            open().lift = lift
            open().lift = value
            assertEquals(lift, open().lift)
            assertTrue(open().missingLiftFields.isEmpty())
            assertFalse(checkLift(cube, open().lift).fits)
        }
    }

    @Test fun oldBootDataKeepsEveryValidField() {
        val keys = listOf("boot_ow", "boot_oh", "boot_l", "boot_w", "boot_h")
        val saved = listOf(65f, 66f, 95f, 96f, 67f)
        val example = BootPreset.ESTATE.boot
        val fallback = listOf(example.openingWidthCm, example.openingHeightCm, example.lengthCm, example.widthCm, example.heightCm)
        for (key in keys) for (bad in invalid) {
            open().boot = boot
            file.edit().putFloat(key, bad).apply()
            val read = open()
            val expected = saved.mapIndexed { i, cm -> if (keys[i] == key) fallback[i] else cm }
            assertEquals(Boot(expected[0], expected[1], expected[2], expected[3], expected[4], 150f), read.boot)
            assertFalse(read.bootTyped)
        }
        // A corrupt height must never widen the measured opening from 65 cm to the example's.
        open().boot = boot
        file.edit().putFloat("boot_h", 0f).apply()
        assertFalse(open().bootTyped)
        assertFalse(checkCarBoot(cube, open().boot).fits)
    }

    @Test fun oldLiftDataKeepsEveryValidFieldInEitherUnit() {
        val keys = listOf("lift_dw", "lift_dh", "lift_cw", "lift_cd", "lift_ch")
        val saved = listOf(65f, 190f, 95f, 115f, 205f)
        for (unit in LengthUnit.entries) {
            val example = Lift.typicalFor(unit)
            val fallback = listOf(example.doorWidthCm, example.doorHeightCm, example.cabinWidthCm, example.cabinDepthCm, example.cabinHeightCm)
            for (key in keys) for (bad in invalid) {
                open(unit).lift = lift
                file.edit().putFloat(key, bad).apply()
                val read = open(unit)
                val expected = saved.mapIndexed { i, cm -> if (keys[i] == key) fallback[i] else cm }
                assertEquals(Lift(expected[0], expected[1], expected[2], expected[3], expected[4]), read.lift)
                assertFalse(read.missingLiftFields.isEmpty())
            }
        }
        open().lift = lift
        file.edit().putFloat("lift_ch", 0f).apply()
        assertFalse(open().missingLiftFields.isEmpty())
        assertFalse(checkLift(cube, open().lift).fits)
    }

    @Test fun aMissingCabinWidthStaysUnknownAcrossMetricAndInchDisplays() {
        open().lift = Lift(150f, 200f, 150f, 200f, 210f)
        file.edit().remove("lift_cw").apply()
        val box = Dimensions(120f, 120f, 120f)
        for (unit in listOf(LengthUnit.CM, LengthUnit.INCH, LengthUnit.CM)) {
            val prefs = open(unit)
            prefs.setLiftField(TapeTarget.DOOR_HEIGHT, 200f)
            val row = movingDay(box, prefs.savedHome())
            assertFalse(prefs.missingLiftFields.isEmpty())
            assertFalse(row.lift!!.fits)
            assertEquals(TapeTarget.CABIN_WIDTH, row.lift.missing)
        }
        open().setLiftField(TapeTarget.CABIN_WIDTH, 140f)
        assertTrue(movingDay(box, open().savedHome()).lift!!.fits)
    }

    @Test fun aPersonalBootWithoutLengthsCannotRecommendFoldingSeats() {
        file.edit().putBoolean("boot_typed", true).putFloat("boot_ow", 107.4f).putFloat("boot_oh", 72.9f).apply()
        val prefs = open()
        val row = movingDay(Dimensions(160f, 40f, 50f), prefs.savedHome())
        assertNull(prefs.boot.seatsDownLengthCm)
        assertFalse(row.boot.rearSeatsDown)
        assertFalse(row.boot.fits)
        assertEquals(TapeTarget.BOOT_LENGTH, row.boot.missing)
        assertTrue(prefs.hasBootMeasurements)
        prefs.setBootField(TapeTarget.BOOT_OPENING_WIDTH, 35f)
        assertEquals(-5f, movingDay(Dimensions(160f, 40f, 50f), prefs.savedHome()).boot.marginCm, 0f)
    }

    @Test fun anOpeningEditedIn361DoesNotSupplyTheExampleFoldedLength() {
        file.edit().putBoolean("boot_typed", true)
            .putFloat("boot_ow", 108f).putFloat("boot_oh", 72.9f)
            .putFloat("boot_l", 105.5f).putFloat("boot_w", 104.3f).putFloat("boot_h", 68f)
            .putFloat("boot_down_l", 183.6f).apply()
        val load = Dimensions(160f, 40f, 50f)
        repeat(2) {
            val prefs = open()
            assertNull(prefs.boot.seatsDownLengthCm)
            assertEquals(108f, prefs.boot.openingWidthCm, 0f)
            assertFalse(movingDay(load, prefs.savedHome()).boot.fits)
        }
        assertEquals(183.6f, file.getFloat("boot_down_l", 0f), 0f)
        open().setBootField(TapeTarget.BOOT_OPENING_WIDTH, 107.4f)
        assertNull(open().boot.seatsDownLengthCm)
        open().setFoldedLength(183.6f)
        assertTrue(movingDay(load, open().savedHome()).boot.rearSeatsDown)
    }

    @Test fun legacyEstateAndANearbyPersonalMeasurementKeepTheirFoldedLengths() {
        val example = BootPreset.ESTATE.boot
        open().chooseCar(CarCatalogue.byId(BootPreset.ESTATE.id)!!)
        file.edit().remove("boot_fallback").remove("boot_down_confirmed").apply()
        assertEquals(example, open().boot)
        file.edit().remove("boot_car_id").putFloat("boot_ow", 108f)
            .putFloat("boot_down_l", 183.61f).apply()
        assertEquals(183.61f, open().boot.seatsDownLengthCm)
    }

    @Test fun theFirstEditOfAnEstateChosenIn361KeepsItsProfileLengths() {
        val example = BootPreset.ESTATE.boot
        open().boot = example
        file.edit().putBoolean("boot_typed", false).remove("boot_down_confirmed").apply()
        open().setBootField(TapeTarget.BOOT_OPENING_WIDTH, 108f)
        assertTrue(open().hasBootMeasurements)
        assertEquals(example.copy(openingWidthCm = 108f), open().boot)
        assertEquals(example.seatsDownLengthCm, file.getFloat("boot_down_l", 0f))
    }

    @Test fun aPersonalBootCanAddAFoldedLengthBeforeOrAfterItsNormalLength() {
        for (foldedFirst in listOf(false, true)) {
            file.edit().clear().apply()
            val prefs = open()
            if (foldedFirst) prefs.setFoldedLength(180f)
            prefs.setBootField(TapeTarget.BOOT_LENGTH, 150f)
            if (!foldedFirst) prefs.setFoldedLength(180f)
            for (bad in listOf(1f, 17f, 140f, Float.NaN)) {
                prefs.setFoldedLength(bad)
                assertEquals(180f, open().boot.seatsDownLengthCm)
            }
            prefs.setFoldedLength(175f)
            assertEquals(175f, open().boot.seatsDownLengthCm)
        }
    }

    @Test fun foldedLengthUsesTheDisplayedCityVanOrExampleLength() {
        val prefs = open()
        assertEquals(BootPreset.ESTATE.boot.lengthCm, prefs.foldedLengthRange.start, 0f)
        prefs.setFoldedLength(100f)
        assertNull(prefs.foldedLengthForEditor)
        prefs.setFoldedLength(prefs.boot.lengthCm)
        assertEquals(prefs.boot.lengthCm, open().boot.seatsDownLengthCm)

        prefs.boot = BootPreset.CITY.boot
        assertTrue(validField("100", null, prefs.unit, prefs.foldedLengthRange))
        prefs.setFoldedLength(100f)
        assertEquals(100f, open().boot.seatsDownLengthCm)

        prefs.boot = BootPreset.VAN.boot
        assertFalse(validField("180", null, prefs.unit, prefs.foldedLengthRange))
        prefs.setFoldedLength(180f)
        assertNull(open().foldedLengthForEditor)
        prefs.setFoldedLength(prefs.boot.lengthCm)
        assertEquals(prefs.boot.lengthCm, open().boot.seatsDownLengthCm)
    }

    @Test fun aLongerNormalLengthLeavesTheFoldedMeasurementVisibleInError() {
        val prefs = open()
        assertEquals(105.5f, prefs.foldedLengthRange.start, 0f)
        assertFalse(validField("90", null, LengthUnit.CM, prefs.foldedLengthRange))
        prefs.setFoldedLength(90f)
        assertNull(prefs.foldedLengthForEditor)

        prefs.setFoldedLength(120f)
        prefs.setBootField(TapeTarget.BOOT_LENGTH, 130f)
        for (unit in LengthUnit.entries) {
            val restored = open(unit)
            assertEquals(120f, restored.foldedLengthForEditor)
            assertFalse(validField(null, restored.foldedLengthForEditor, unit, restored.foldedLengthRange))
            assertNull(restored.boot.seatsDownLengthCm)
        }
        prefs.setBootField(TapeTarget.BOOT_LENGTH, 110f)
        assertEquals(120f, prefs.boot.seatsDownLengthCm)
        assertTrue(validField(null, prefs.foldedLengthForEditor, prefs.unit, prefs.foldedLengthRange))
    }

    @Test fun anInvalidFoldedLengthDoesNotDiscardTheMeasuredBoot() {
        for (bad in invalid) {
            open().boot = boot
            file.edit().putFloat("boot_down_l", bad).apply()
            assertEquals(boot.copy(seatsDownLengthCm = null), open().boot)
            assertTrue(open().bootTyped)
        }
        file.edit().remove("boot_down_l").apply()
        assertNull(open().boot.seatsDownLengthCm)
    }

    @Test fun aFoldedLengthShorterThanTheNormalLengthIsUnknownAndTheMeasuredBootStillCounts() {
        for (unit in LengthUnit.entries) {
            open(unit).boot = boot
            // The old normal length is corrupt. Its example fallback is longer than 100 cm.
            file.edit().putFloat("boot_l", 0f).putFloat("boot_down_l", 100f).apply()
            val read = open(unit)
            assertTrue(read.boot.isValid)
            assertEquals(boot.openingWidthCm, read.boot.openingWidthCm, 0f)
            assertEquals(boot.openingHeightCm, read.boot.openingHeightCm, 0f)
            assertEquals(boot.widthCm, read.boot.widthCm, 0f)
            assertEquals(BootPreset.ESTATE.boot.lengthCm, read.boot.lengthCm, 0f)
            assertNull(read.boot.seatsDownLengthCm)
            assertEquals(100f, read.foldedLengthForEditor)
            assertFalse(read.bootTyped)
        }
        open().boot = boot
        file.edit().putFloat("boot_down_l", boot.lengthCm - 1f).apply()
        assertNull(open().boot.seatsDownLengthCm)
        assertEquals(boot.lengthCm, open().boot.lengthCm, 0f)
        assertTrue(open().bootTyped)
    }

    @Test fun incompleteOldSpacesPreserveWhatWasMeasuredWithoutClaimingToBeMeasured() {
        file.edit().putFloat("boot_ow", 65f).putBoolean("boot_typed", true).putFloat("lift_dw", 65f).apply()
        assertEquals(65f, open().boot.openingWidthCm)
        assertEquals(65f, open().lift.doorWidthCm)
        assertFalse(open().bootTyped)
        assertFalse(open().missingLiftFields.isEmpty())
    }

    @Test fun invalidFirstEntriesLeaveTheExamplesUnmeasured() {
        open().boot = boot.copy(heightCm = 0f)
        open().lift = lift.copy(cabinHeightCm = 0f)
        assertEquals(BootPreset.ESTATE.boot.copy(seatsDownLengthCm = null), open().boot)
        assertEquals(Lift.TYPICAL, open().lift)
        assertFalse(open().bootTyped)
        assertFalse(open().missingLiftFields.isEmpty())
    }

    @Test fun aCatalogueBootSavedIn362StillCountsAsPersonal() {
        val car = BootPreset.PEUGEOT_3008.boot
        open().boot = car
        file.edit().remove("boot_example").apply()
        val restored = open()
        assertTrue(restored.hasBootMeasurements)
        assertEquals(car, restored.savedHome().boot)
        assertEquals(checkCarBoot(cube, car).marginCm, movingDay(cube, restored.savedHome()).boot.marginCm, 0f)
    }

    @Test fun validSpacesAndExamplesKeepTheirMeasuredStatus() {
        open().boot = boot
        open().lift = lift
        assertEquals(boot, open().boot)
        assertEquals(lift, open().lift)
        assertTrue(open().bootTyped)
        assertTrue(open().missingLiftFields.isEmpty())
        open().useExampleBoot()
        assertFalse(open().hasBootMeasurements)
        val example = BootPreset.ESTATE.boot
        assertEquals(example, open().boot)
        assertTrue(open().missingBootFields.isEmpty())
        open().setBootField(TapeTarget.BOOT_OPENING_WIDTH, 108f)
        assertTrue(open().hasBootMeasurements)
        assertEquals(example.copy(openingWidthCm = 108f), open().boot)
        assertEquals(example.seatsDownLengthCm, file.getFloat("boot_down_l", 0f))
    }
}
