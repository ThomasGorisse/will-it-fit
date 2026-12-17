package com.gorisse.thomas.willitfit.resources

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.w3c.dom.Element

class AmericanEnglishResourcesTest {
    @Test fun americanEnglishKeepsDefaultNamesAttributesQuantitiesAndPlaceholders() {
        val defaults = entries(File(resourceRoot(), "values/strings.xml"))
        val american = entries(File(resourceRoot(), "values-en-rUS/strings.xml"))
        assertEquals(defaults.filterValues { it.getAttribute("translatable") != "false" }.keys, american.keys)
        american.forEach { (name, us) ->
            assertTrue("Unknown US resource: $name", name in defaults)
            val uk = defaults.getValue(name)
            assertEquals("$name resource type", uk.tagName, us.tagName)
            assertEquals("$name attributes", attributes(uk), attributes(us))
            val original = variants(uk)
            val localized = variants(us)
            assertEquals("$name plural quantities", original.keys, localized.keys)
            original.forEach { (quantity, text) ->
                val value = localized.getValue(quantity)
                assertTrue("$name/$quantity must not be blank", value.isNotBlank())
                assertEquals("$name/$quantity placeholders", placeholders(text), placeholders(value))
                assertEquals("$name/$quantity escapes", escapes(text), escapes(value))
            }
        }
        assertEquals("Car trunk", american.getValue("space_boot").textContent)
        assertEquals("Elevator", american.getValue("space_lift").textContent)
        assertEquals("Door", american.getValue("space_door").textContent)
    }

    @Test fun americanPlayListingStaysWithinCharacterLimits() {
        val root = resourceRoot().absoluteFile.parentFile.parentFile.parentFile.parentFile
        val listing = File(root, "store/play/en-US")
        mapOf("title.txt" to 30, "short_description.txt" to 80, "full_description.txt" to 4000)
            .forEach { (name, limit) ->
                val text = File(listing, name).readText()
                assertTrue("$name must not be blank", text.isNotBlank())
                assertTrue("$name exceeds $limit characters", text.codePointCount(0, text.length) <= limit)
            }
    }

    private fun entries(file: File): Map<String, Element> {
        val elements = resourceElements(file)
        assertTrue("Only strings and plurals expected", elements.all { it.tagName in setOf("string", "plurals") })
        val result = elements.associateBy { it.getAttribute("name") }
        assertEquals("Duplicate resource names in $file", elements.size, result.size)
        return result
    }

    private fun attributes(element: Element): Map<String, String> =
        (0 until element.attributes.length).associate { index ->
            val attribute = element.attributes.item(index)
            attribute.nodeName to attribute.nodeValue
        }

    // Keep repeated arguments as separate occurrences, including unnumbered %d and %s.
    private fun placeholders(text: String) =
        Regex("""%(?:\d+[$])?[-#+ 0,(<]*\d*(?:\.\d+)?[tT]?[a-zA-Z%]""")
            .findAll(text).map { it.value }.toList()

    private fun escapes(text: String) = Regex("""\\(?:u[0-9a-fA-F]{4}|.)""")
        .findAll(text).map { it.value }.toList()
}
