package com.gorisse.thomas.willitfit.fit

import com.gorisse.thomas.willitfit.resources.readStrings
import com.gorisse.thomas.willitfit.resources.resourceRoot
import java.io.File
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BootShareTextTest {
    private val straight = BootVerdict(true, Carry.UPRIGHT, 14f, BootLimit.WIDTH)
    private val car = "Peugeot 308 SW"
    private fun labels(folder: String = "values"): BootShareLabels {
        val strings = readStrings(File(resourceRoot(), folder))
        return BootShareLabels(
            strings.getValue("boot_share_fits"), strings.getValue("boot_share_misses"),
            strings.getValue("boot_share_diagonal"), strings.getValue("boot_share_seats_down"),
            strings.getValue("boot_share_seats_down_diagonal"), strings.getValue("boot_share_spare"),
            strings.getValue("boot_share_over"), strings.getValue("boot_share_signature"),
            strings.getValue("boot_just"), strings.getValue("boot_just_seats_down"),
            strings.getValue("boot_just_diagonal"), strings.getValue("boot_just_seats_down_diagonal"),
        )
    }
    private fun text(verdict: BootVerdict, unit: LengthUnit = LengthUnit.CM) =
        bootShareText(car, verdict, unit, labels(), Locale.ENGLISH)

    @Test fun editedFiguresAddALocalizedMarkEvenWithNoSources() {
        val edited = setOf(BootMeasure.WIDTH)
        val sourced = CarCatalogue.byId("estate")!!.copy(yours = edited)
        assertEquals("RiDC · estimé · vous", sourced.shareProvenance("estimé", "vous"))
        val generic = CarCatalogue.byId("city")!!.copy(yours = edited)
        assertEquals("estimated · yours", generic.shareProvenance("estimated", "yours"))
        assertEquals("yours", generic.copy(estimated = emptySet()).shareProvenance("estimated", "yours"))
    }

    @Test fun fitNamesTheLimitingEstimateFirstAndOnlyTheFloorInUse() {
        val car = CarCatalogue.byId("estate")!!.copy(
            estimated = setOf(BootMeasure.LENGTH, BootMeasure.HEIGHT, BootMeasure.SEATS_DOWN_LENGTH),
        )
        val item = Dimensions(67.3f, 67.3f, 67.3f)
        val tight = checkCarBoot(item, car.boot)
        assertEquals(listOf(BootMeasure.HEIGHT, BootMeasure.LENGTH), car.estimatesToCheck(tight, item))
        val longBox = Dimensions(183f, 40f, 40f)
        val folded = checkCarBoot(longBox, car.boot)
        assertEquals(listOf(BootMeasure.SEATS_DOWN_LENGTH, BootMeasure.HEIGHT), car.estimatesToCheck(folded, longBox))
        val confirmed = car.copy(yours = setOf(BootMeasure.HEIGHT, BootMeasure.SEATS_DOWN_LENGTH))
        assertTrue(confirmed.estimatesToCheck(folded, longBox).isEmpty())
    }

    @Test fun c8ClearanceNamesOpeningWidthAndAsksToCheckItWithTheHeight() {
        val c8 = CarCatalogue.byId("citroen-c8-2002")!!
        val item = Dimensions(114f, 20f, 20f)
        val verdict = checkCarBoot(item, c8.boot)
        assertTrue(verdict.fits)
        assertEquals(BootLimit.OPENING_WIDTH, verdict.limit)
        val strings = readStrings(File(resourceRoot(), "values"))
        val detail = verdict.bootDetail(
            limitLabel = strings.getValue("boot_limit_opening_width"),
            estimates = c8.estimatesToCheck(verdict, item).associateWith {
                strings.getValue("tape_side_boot_${it.name.lowercase()}")
            },
            estimatedLabel = strings.getValue("boot_estimated"),
        ) { names -> strings.getValue("boot_verify_estimate").format(names.joinToString(" and ")) }
        val result = bootShareText(c8.name, verdict, LengthUnit.CM, labels(), Locale.ENGLISH)
        assertEquals("Fits, just · 1.3 cm · Citroën C8 · opening width (estimated) · " +
            "Check the estimate · opening width and opening height · Checked with Will It Fit", result.caption(detail))
    }

    @Test fun estimatedHeightCanRescueA308SwMissWithTheSeatsDown() {
        val estate = CarCatalogue.byId("estate")!!
        val item = Dimensions(150f, 70f, 70f)
        val miss = checkCarBoot(item, estate.boot)
        assertFalse(miss.fits)
        assertFalse(miss.rearSeatsDown)
        assertEquals(BootLimit.LENGTH, miss.limit)
        val possible = checkCarBoot(item, estate.boot.copy(heightCm = 71f))
        assertTrue(possible.fits && possible.rearSeatsDown)
        val estimates = estate.estimatesToCheck(miss, item)
        assertEquals(listOf(BootMeasure.HEIGHT), estimates)
        val detail = miss.bootDetail("length", estimates.associateWith { it.name.lowercase() }, "estimated") {
            "check ${it.single()}"
        }
        assertEquals("length · check height", detail)
        assertTrue(estate.copy(yours = setOf(BootMeasure.HEIGHT)).estimatesToCheck(miss, item).isEmpty())
    }

    @Test fun missOnlyWarnsAboutIndividualChangesWithinFivePercent() {
        val estate = CarCatalogue.byId("estate")!!
        fun warnings(side: Float): List<BootMeasure> {
            val cube = Dimensions(side, side, side)
            val miss = checkCarBoot(cube, estate.boot)
            assertFalse(miss.fits)
            assertEquals(BootLimit.HEIGHT, miss.limit)
            return estate.estimatesToCheck(miss, cube)
        }
        assertEquals(listOf(BootMeasure.HEIGHT), warnings(71.4f))
        assertTrue(warnings(71.5f).isEmpty())
    }

    @Test fun missChecksBothFloorLengthsAndNeverUsesAStandInToProveAFit() {
        val car = CarCatalogue.byId("estate")!!.copy(
            boot = Boot(100f, 80f, 120f, 100f, 80f, 121f),
            estimated = setOf(BootMeasure.LENGTH, BootMeasure.SEATS_DOWN_LENGTH, BootMeasure.HEIGHT),
        )
        val item = Dimensions(125f, 70f, 70f)
        val miss = checkCarBoot(item, car.boot)
        assertFalse(miss.fits)
        assertEquals(listOf(BootMeasure.LENGTH, BootMeasure.SEATS_DOWN_LENGTH), car.estimatesToCheck(miss, item))
        val missing = setOf(TapeTarget.BOOT_HEIGHT)
        val blocked = checkCarBoot(item, car.boot, missing)
        assertEquals(null, blocked.missing)
        assertTrue(car.estimatesToCheck(blocked, item, missing).isEmpty())
        val generic = CarCatalogue.byId("city")!!
        val pending = checkCarBoot(item, generic.boot)
        assertEquals(TapeTarget.BOOT_OPENING_WIDTH, pending.missing)
        assertTrue(generic.estimatesToCheck(pending, item).isEmpty())
    }

    @Test fun frenchShareKeepsTheConditionClearanceAndEstimateTogether() {
        val strings = readStrings(File(resourceRoot(), "values-fr"))
        val warning = String.format(Locale.FRENCH, strings.getValue("boot_verify_estimate"),
            strings.getValue("tape_side_boot_height"))
        val folded = straight.copy(marginCm = 0.7f, rearSeatsDown = true, limit = BootLimit.HEIGHT)
        val result = bootShareText(car, folded, LengthUnit.CM, labels("values-fr"), Locale.FRENCH)
        assertEquals("Rentre de justesse, sièges rabattus · 0,7 cm · Peugeot 308 SW · " +
            "Estimation à vérifier · hauteur du coffre · Vérifié avec Will It Fit", result.caption(warning))
    }

    @Test fun straightFitCaptionNamesTheCarAndClearance() {
        assertEquals("Fits in Peugeot 308 SW · 14 cm to spare · Checked with Will It Fit", text(straight).caption)
    }
    @Test fun missUsesAbsoluteExcessAndNeverClaimsSpareRoomOrFolding() {
        val result = text(straight.copy(fits = false, marginCm = -14f, angleDeg = 25f, rearSeatsDown = true))
        assertEquals("Does not fit in Peugeot 308 SW · 14 cm too big · Checked with Will It Fit", result.caption)
    }
    @Test fun diagonalAndFoldedConditionsSurviveIndividuallyAndTogether() {
        assertEquals("Fits diagonally in Peugeot 308 SW", text(straight.copy(angleDeg = 25f)).title)
        assertEquals("Fits in Peugeot 308 SW with rear seats down", text(straight.copy(rearSeatsDown = true)).title)
        assertEquals("Fits diagonally in Peugeot 308 SW with rear seats down", text(straight.copy(angleDeg = 25f, rearSeatsDown = true)).title)
    }
    @Test fun tightHeadlineKeepsTheClearanceAndBothLoadingConditions() {
        val tight = straight.copy(marginCm = 1f)
        assertEquals("Fits, just · 1 cm", text(tight).title)
        assertEquals("Fits, just — diagonally · 1 cm", text(tight.copy(angleDeg = 25f)).title)
        val folded = tight.copy(rearSeatsDown = true)
        assertEquals("Fits, just — seats down · 1 cm · Peugeot 308 SW · Checked with Will It Fit", text(folded).caption)
        assertEquals("Fits, just — diagonally with seats down · 1 cm", text(folded.copy(angleDeg = 25f)).title)
        assertEquals("Fits, just — seats down · 0.4 in", text(folded, LengthUnit.INCH).title)
        assertEquals("Fits, just — seats down · 1.8 cm", text(folded.copy(marginCm = 1.8f)).title)
        assertEquals("Fits, just — seats down · < 2 cm", text(folded.copy(marginCm = 1.99f)).title)
        assertEquals("Fits in Peugeot 308 SW with rear seats down", text(folded.copy(marginCm = 2f)).title)
    }

    @Test fun frenchCustomShareUsesSentenceCaseAndNoPickerInstructions() {
        val strings = readStrings(File(resourceRoot(), "values-fr"))
        val result = bootShareText(strings.getValue("boot_share_custom_inline"), straight,
            LengthUnit.CM, labels("values-fr"), Locale.FRENCH)
        assertEquals("Rentre dans votre coffre", result.title)
        assertEquals("Les mesures de votre coffre", strings.getValue("boot_share_measurements"))
    }

    @Test fun frenchGenericShareUsesAnArticleButKeepsTheStandaloneName() {
        val strings = readStrings(File(resourceRoot(), "values-fr"))
        val van = strings.getValue("boot_share_van_inline")
        val french = labels("values-fr")
        assertEquals("Rentre dans un fourgon", bootShareText(van, straight, LengthUnit.CM, french, Locale.FRENCH).title)
        assertEquals("Ne rentre pas dans un fourgon", bootShareText(van, straight.copy(fits = false, marginCm = -7f),
            LengthUnit.CM, french, Locale.FRENCH).title)
        assertEquals("Fourgon", strings.getValue("boot_preset_van"))
    }

    @Test fun zeroClearanceAndInchesUseTheExistingMarginPrecision() {
        assertEquals("Fits, just · 0 cm", text(straight.copy(marginCm = 0f)).title)
        assertEquals("2 in to spare", text(straight.copy(marginCm = 5.08f), LengthUnit.INCH).subtitle)
        assertEquals("0.4 cm too big", text(straight.copy(fits = false, marginCm = -0.4f)).subtitle)
    }
    @Test fun localizedDecimalAndNonEnglishTemplatesAreUsed() {
        val result = bootShareText(car, straight.copy(marginCm = 0.4f), LengthUnit.CM, labels("values-fr"), Locale.FRENCH)
        assertEquals("Rentre de justesse · 0,4 cm · Peugeot 308 SW · Vérifié avec Will It Fit", result.caption)
    }
    @Test fun photoDimensionsKeepCataloguePrecisionWithTheLocalDecimalSeparator() {
        assertEquals("105 × 82,8", bootPhotoDimensions(LengthUnit.CM, Locale.FRENCH, 105f, 82.8f))
        assertEquals("92,5 × 128,524 × 60", bootPhotoDimensions(LengthUnit.CM, Locale.GERMAN, 92.5f, 128.524f, 60f))
        assertEquals("105 × 82.8", bootPhotoDimensions(LengthUnit.CM, Locale.US, 105f, 82.8f))
        assertEquals("32,6", bootPhotoDimensions(LengthUnit.INCH, Locale.FRENCH, 82.8f))
    }
    @Test fun everyShippedLocaleFormatsEveryOutcomeWithoutUnresolvedArguments() {
        val locales = mapOf("values" to "en", "values-de" to "de", "values-es" to "es", "values-fr" to "fr", "values-it" to "it", "values-pt-rBR" to "pt-BR")
        val outcomes = listOf(straight, straight.copy(fits = false, marginCm = -7f), straight.copy(angleDeg = 25f),
            straight.copy(rearSeatsDown = true), straight.copy(rearSeatsDown = true, angleDeg = 25f))
        val tight = outcomes.filter { it.fits }.map { it.copy(marginCm = 1f) }
        locales.forEach { (folder, tag) ->
            (outcomes + tight).forEach { verdict ->
                val result = bootShareText(car, verdict, LengthUnit.CM, labels(folder), Locale.forLanguageTag(tag))
                assertTrue(result.caption.contains(car))
                assertFalse(result.caption.contains("%1\$s"))
                if (folder != "values") assertFalse(result.caption.contains("Checked with"))
            }
        }
    }
}
