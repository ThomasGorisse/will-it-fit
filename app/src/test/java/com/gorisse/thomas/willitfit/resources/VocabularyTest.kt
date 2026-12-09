package com.gorisse.thomas.willitfit.resources

import com.gorisse.thomas.willitfit.fit.*
import java.io.File
import java.util.Locale
import org.junit.Assert.*
import org.junit.Test

/** Product vocabulary shared by onboarding, selectors, My home, shares and notifications. */
class VocabularyTest {
    private val names = linkedMapOf(
        "values" to listOf("Door", "Hallway", "Stairs", "Lift", "Car boot"),
        "values-fr" to listOf("Porte", "Couloir", "Escalier", "Ascenseur", "Coffre"),
        "values-de" to listOf("Tür", "Flur", "Treppe", "Aufzug", "Kofferraum"),
        "values-es" to listOf("Puerta", "Pasillo", "Escalera", "Ascensor", "Maletero"),
        "values-it" to listOf("Porta", "Corridoio", "Scale", "Ascensore", "Bagagliaio"),
        "values-pt-rBR" to listOf("Porta", "Corredor", "Escada", "Elevador", "Porta-malas"),
    )
    private val keys = listOf("space_door", "space_hall", "space_stairs", "space_lift", "space_boot")
    private fun source(name: String) = File(resourceRoot().parentFile, "java/com/gorisse/thomas/willitfit/ui/$name.kt").readText()

    @Test fun oneNamePerPassageInEveryLanguage() {
        names.forEach { (folder, expected) ->
            val strings = readStrings(File(resourceRoot(), folder))
            assertEquals(folder, expected, keys.map { strings.getValue(it) })
            listOf("space_boot_short", "space_hall_short", "onboarding_hall",
                "home_my_share_door", "home_my_share_turn", "home_my_share_car").forEach {
                assertFalse("$folder must use canonical names instead of $it", it in strings)
            }
            // Prose may inflect a noun, but a list of passages must name all five.
            listOf("home_my_empty", "whats_new_body").forEach { key ->
                expected.forEach { name -> assertTrue("$folder/$key: $name", strings.getValue(key).contains(name, ignoreCase = true)) }
            }
            listOf("preset_bed140", "preset_bed160").forEach {
                assertFalse("$folder/$it leaks centimetres", Regex("140|160|\\bcm\\b").containsMatchIn(strings.getValue(it)))
            }
            assertTrue("$folder explains RiDC", strings.getValue("boot_source_ridc").length > 100)
        }
        val consumers = listOf("DoorScreen", "OnboardingScreen", "MyHomeScreen", "ListingSheet")
        consumers.forEach { file -> keys.forEach { assertTrue("$file: $it", source(file).contains("R.string.$it")) } }
        val onboarding = source("OnboardingScreen")
        // The fifth passage is offered too, as a compact band until it has its miniature.
        assertTrue(onboarding.contains("SpaceBand(stringResource(R.string.space_stairs)"))
    }

    @Test fun homeQuestionNamesEachPassageExactlyOnce() {
        names.forEach { (folder, expected) ->
            val strings = readStrings(File(resourceRoot(), folder))
            val question = String.format(Locale.ROOT, strings.getValue("action_door"), *expected.toTypedArray())
            expected.forEach { name -> assertEquals("$folder/$name", 1, question.removePrefix("¿").removeSuffix("?").trim().split(", ").count { it == name }) }
        }
        keys.forEach { assertTrue(source("HomeScreen").contains("stringResource(R.string.$it)")) }
    }

    @Test fun estimationIsOutsideCatalogueRowsAndHiddenBehindDialog() {
        val picker = source("DoorScreen").substringAfter("private fun BootPresetPicker").substringBefore("private fun BootPreset?.provenanceLabel")
        assertTrue(picker.contains("if (!expanded) Text(stringResource(preset.provenanceLabel())"))
        val listStart = picker.indexOf("LazyColumn")
        assertTrue(picker.indexOf("Text(stringResource(R.string.boot_preset_typical)") in 0 until listStart)
        assertFalse(picker.substring(listStart).contains("R.string.boot_preset_typical"))
        assertTrue(picker.substring(listStart).contains("if (!entry.generic) Text(stringResource(entry.provenanceLabel())"))
        assertTrue(picker.substringBefore("LazyColumn").substringAfter("R.string.boot_preset_typical").contains("onSurfaceVariant"))
        names.keys.forEach { folder ->
            val strings = readStrings(File(resourceRoot(), folder))
            val caveat = strings.getValue("boot_preset_typical")
            assertEquals(folder, 1, strings.values.count { it == caveat })
        }
    }

    @Test fun inchesAreWholeInDimensionsLengthsAndMarginsWithoutChangingMeasurements() {
        val dimensions = Dimensions(220f, 95f, 85f)
        assertEquals("87 × 37 × 33 in", formatDimensions(dimensions, LengthUnit.INCH))
        assertEquals("31", formatNumber(80f, LengthUnit.INCH))
        assertEquals("80 in", formatLength(204f, LengthUnit.INCH))
        assertEquals("3 in", formatMargin(-8f, LengthUnit.INCH))
        (-1000..1000).forEach { n ->
            assertTrue(formatNumber(n / 10f, LengthUnit.INCH).matches(Regex("-?\\d+")))
            // A gap under one inch keeps its tenth; a negative gap (a cross) never reads "0 in".
            val margin = formatMargin(n / 10f, LengthUnit.INCH)
            if (n == 0) assertEquals("0 in", margin)
            else assertTrue(margin, margin.matches(Regex("([1-9]\\d*|0\\.[1-9]|< 0\\.1) in")))
        }
        assertEquals("0.2 in", formatMargin(-0.4f, LengthUnit.INCH))
        // 31.5 in against an 80 cm door: 0.01 cm too big still reads as a gap, never "0", and
        // never as the tenth it is not.
        assertEquals("< 0.1 in", formatMargin(-0.01f, LengthUnit.INCH))
        assertEquals("< 0.1 cm", formatMargin(-0.01f, LengthUnit.CM))
        // A field gets the user's own number back, to the tenth: editing never rounds a measurement.
        assertEquals("34.5", formatFieldNumber(87.63f, LengthUnit.INCH))
        assertEquals(87.63f, parseLength(formatFieldNumber(87.63f, LengthUnit.INCH), LengthUnit.INCH)!!, 0.01f)
        assertEquals(87.63f, parseLength("34.5", LengthUnit.INCH)!!, 0.001f)
    }

    @Test fun sofaAdviceNamesTheObjectAndDoesNotPromiseAnotherCarry() {
        val sofaWords = listOf("sofa", "canapé", "Sofa", "sofá", "divano", "sofá")
        names.keys.zip(sofaWords).forEach { (folder, sofa) ->
            val hint = readStrings(File(resourceRoot(), folder)).getValue("door_sofa_hint")
            assertTrue("$folder names the sofa", hint.contains(sofa, ignoreCase = true))
            assertFalse(Regex("box|boîte|Box|caja|scatola|caixa|tilt|inclin|kipp", RegexOption.IGNORE_CASE).containsMatchIn(hint))
        }
    }
}
