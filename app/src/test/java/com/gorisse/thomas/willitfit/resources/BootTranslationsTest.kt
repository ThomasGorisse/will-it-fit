package com.gorisse.thomas.willitfit.resources

import java.io.File
import javax.xml.parsers.DocumentBuilderFactory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Read real resources so a new key or a newly shipped locale cannot silently fall back. */
class BootTranslationsTest {
    @Test fun everyFeatureStringExistsInEveryShippedLocaleWithMatchingFormatArguments() {
        val resources = resourceRoot()
        val defaults = readStrings(File(resources, "values"))
        val feature = defaults.filterKeys { key ->
            key.startsWith("boot_") || key.startsWith("carry_") || key.startsWith("space_boot") ||
                key.startsWith("tape_side_boot") || key.startsWith("photo_boot") ||
                key.startsWith("photo_failed") || key in setOf("door_share", "preset_custom", "action_back")
        }
        assertTrue("Feature resource selection must not be empty", feature.size > 80)
        // values-en-rUS and the like only override a few English words: Android takes every other
        // string from values/, so a regional English folder is an overlay, not a translation.
        val locales = resources.listFiles()!!.filter {
            it.isDirectory && it.name.startsWith("values-") && !it.name.startsWith("values-en-r") &&
                File(it, "strings.xml").isFile
        }
        assertTrue("No shipped locales found", locales.isNotEmpty())
        for (locale in locales) {
            val translated = readStrings(locale)
            assertEquals("${locale.name}: missing translations", emptySet<String>(), feature.keys - translated.keys)
            for ((key, english) in feature) {
                val value = translated.getValue(key)
                assertTrue("${locale.name}: empty $key", value.isNotBlank())
                assertEquals("${locale.name}: format arguments in $key", arguments(english), arguments(value))
            }
        }
    }

    @Test fun estimateAndMeasurementLabelsCoverEveryPlayLocale() {
        val resources = resourceRoot()
        val locales = resources.absoluteFile.parentFile.parentFile.parentFile.parentFile
            .resolve("store/play/locales.json").readText()
        val keys = listOf(
            "boot_verify_estimate", "boot_to_check", "boot_length_seats_down",
            "boot_estimated", "boot_unverified", "boot_yours", "boot_opening", "boot_inside",
            "tape_side_boot_opening_width", "tape_side_boot_opening_height",
            "tape_side_boot_length", "tape_side_boot_width", "tape_side_boot_height",
            "tape_side_door_width", "tape_side_door_height",
            "tape_side_cabin_width", "tape_side_cabin_depth", "tape_side_cabin_height",
        )
        val defaults = readStrings(File(resources, "values"))
        val tags = org.json.JSONArray(locales)
        for (i in 0 until tags.length()) {
            val tag = tags.getString(i)
            val folder = when (tag) {
                "id" -> "values-in"
                "pt-BR", "zh-TW" -> "values-" + tag.replace("-", "-r")
                else -> if (tag.startsWith("en-")) "values" else "values-" + tag.substringBefore('-')
            }
            val strings = readStrings(File(resources, folder))
            for (key in keys) {
                val value = strings.getValue(key)
                assertTrue("$tag/$key", value.isNotBlank())
                assertEquals("$tag/$key", arguments(defaults.getValue(key)), arguments(value))
            }
        }
    }

    private fun arguments(text: String) = Regex("%[0-9]+\\\$[a-zA-Z]").findAll(text).map { it.value }.sorted().toList()
}

internal fun resourceRoot(): File = listOf(File("src/main/res"), File("app/src/main/res"))
    .firstOrNull { File(it, "values/strings.xml").isFile } ?: error("Cannot locate app resource sources")

internal fun readStrings(folder: File): Map<String, String> {
    val factory = DocumentBuilderFactory.newInstance().apply {
        setFeature("http://apache.org/xml/features/disallow-doctype-decl", true)
    }
    return folder.listFiles()!!.filter { it.extension == "xml" }.flatMap { file ->
        val strings = factory.newDocumentBuilder().parse(file).getElementsByTagName("string")
        (0 until strings.length).map { i ->
            val node = strings.item(i)
            node.attributes.getNamedItem("name").nodeValue to node.textContent.replace("\\'", "'")
        }
    }.toMap()
}
