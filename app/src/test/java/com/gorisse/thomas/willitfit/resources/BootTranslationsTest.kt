package com.gorisse.thomas.willitfit.resources

import java.io.File
import javax.xml.parsers.DocumentBuilderFactory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.w3c.dom.Element

/** Read real resources so a new key or a newly shipped locale cannot silently fall back. */
class BootTranslationsTest {
    @Test fun everyLocaleDefinesAllTranslatableStringsAndPluralsWithMatchingArguments() {
        val resources = resourceRoot()
        val defaults = valueElements(resources.resolve("values"))
            .filter { it.tagName in setOf("string", "plurals") && it.getAttribute("translatable") != "false" }
        assertTrue(
            "Missing SceneView camera permission fallback override",
            defaults.any { it.tagName == "string" && it.getAttribute("name") == "sceneview_camera_permission_body_fallback" },
        )
        // Include locales split across files, even if they have no strings.xml yet.
        val localeName = Regex("values-([a-z]{2,3}(-r[A-Z]{2})?|b[+].+)")
        val locales = resources.listFiles()!!.filter { it.isDirectory && localeName.matches(it.name) }
        assertTrue(locales.isNotEmpty())
        val missing = mutableListOf<String>()
        for (locale in locales) {
            val translated = valueElements(locale).associateBy { it.tagName to it.getAttribute("name") }
            for (entry in defaults) {
                val name = entry.getAttribute("name")
                val label = "${locale.name}/$name"
                val local = translated[entry.tagName to name]
                if (local == null) {
                    missing += label
                    continue
                }
                val original = variants(entry).getValue("other")
                val translatedForms = variants(local)
                assertTrue("$label needs a default form", "other" in translatedForms)
                for ((quantity, text) in translatedForms) {
                    assertTrue("$label/$quantity is blank", text.isNotBlank())
                    assertEquals("$label/$quantity", arguments(original), arguments(text))
                }
            }
        }
        assertEquals("Missing translations", emptyList<String>(), missing)
    }

    @Test fun estimateAndMeasurementLabelsCoverEveryPlayLocale() {
        val resources = resourceRoot()
        val locales = playListings().resolve("locales.json").readText()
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
                "en-US" -> "values"
                "pt-BR", "zh-TW" -> "values-" + tag.replace("-", "-r")
                else -> if (tag.startsWith("en-")) "values-en-rGB" else "values-" + tag.substringBefore('-')
            }
            val strings = readStrings(File(resources, folder))
            for (key in keys) {
                val value = strings.getValue(key)
                assertTrue("$tag/$key", value.isNotBlank())
                assertEquals("$tag/$key", arguments(defaults.getValue(key)), arguments(value))
            }
        }
    }

    // Every java.util.Formatter specifier with its argument index: unnumbered ones take their
    // position and "%<" reuses the previous one, so a translation cannot swap arguments.
    // "%%" and "%n" consume no argument.
    private fun arguments(text: String): List<String> {
        var position = 0
        var previous = 0
        // Any letter after % is captured, so an invalid conversion still fails the comparison.
        return Regex(
            """%(\d+[$])?([-#+ 0,(<]*)(\d*(?:\.\d+)?)""" +
                """([tT][HIklMSLNpzZsQBbhAaCYyjmdeRTrDFc]|[a-zA-Z%])""",
        ).findAll(text)
            .filter { it.value != "%%" && it.value != "%n" }
            .map { match ->
                val (number, flags, size, conversion) = match.destructured
                val index = when {
                    '<' in flags -> previous
                    number.isNotEmpty() -> number.removeSuffix("$").toInt()
                    else -> ++position
                }
                previous = index
                "$index:${flags.replace("<", "")}$size$conversion"
            }
            .sorted().toList()
    }
}

private val repositoryRoot = listOf(File("."), File("..")).firstOrNull {
    it.resolve("app/src/main/res/values/strings.xml").isFile
} ?: error("Cannot locate app resource sources")

internal fun resourceRoot(): File = repositoryRoot.resolve("app/src/main/res")
internal fun playListings(): File = repositoryRoot.resolve("store/play")

private fun valueElements(folder: File): List<Element> =
    folder.listFiles()!!.filter { it.extension == "xml" }.flatMap(::resourceElements)

internal fun resourceElements(file: File): List<Element> {
    val factory = DocumentBuilderFactory.newInstance().apply {
        setFeature("http://apache.org/xml/features/disallow-doctype-decl", true)
    }
    val nodes = factory.newDocumentBuilder().parse(file).documentElement.childNodes
    return (0 until nodes.length).mapNotNull { nodes.item(it) as? Element }
}

internal fun variants(element: Element): Map<String, String> {
    if (element.tagName == "string") return mapOf("other" to element.textContent)
    val items = element.getElementsByTagName("item")
    return (0 until items.length).associate { index ->
        val item = items.item(index) as Element
        item.getAttribute("quantity") to item.textContent
    }
}

internal fun readStrings(folder: File): Map<String, String> =
    valueElements(folder)
        .filter { it.tagName == "string" }
        .associate { it.getAttribute("name") to it.textContent.replace("\\'", "'") }
