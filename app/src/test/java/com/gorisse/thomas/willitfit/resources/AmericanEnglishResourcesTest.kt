package com.gorisse.thomas.willitfit.resources

import java.io.File
import javax.xml.parsers.DocumentBuilderFactory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.w3c.dom.Element

class AmericanEnglishResourcesTest {
    @Test fun regionalOverridesKeepDefaultNamesAttributesQuantitiesAndPlaceholders() {
        val defaults = entries(File(resourceRoot(), "values/strings.xml"))
        val overrides = entries(File(resourceRoot(), "values-en-rUS/strings.xml"))
        assertTrue("US overrides must not be empty", overrides.isNotEmpty())
        overrides.forEach { (name, us) ->
            assertTrue("Unknown US resource: $name", name in defaults)
            val uk = defaults.getValue(name)
            assertEquals("$name resource type", uk.tagName, us.tagName)
            assertEquals("$name attributes", attributes(uk), attributes(us))
            val original = variants(uk)
            val localized = variants(us)
            assertEquals("$name plural quantities", original.keys, localized.keys)
            assertNotEquals("$name should fall back instead of duplicating UK text", original, localized)
            original.forEach { (quantity, text) ->
                val value = localized.getValue(quantity)
                assertTrue("$name/$quantity must not be blank", value.isNotBlank())
                assertEquals("$name/$quantity placeholders", placeholders(text), placeholders(value))
                assertEquals("$name/$quantity escapes", escapes(text), escapes(value))
            }
        }
        // Android inherits unchanged text from the default English resources.
        val resolved = defaults + overrides
        assertEquals("Car trunk", resolved.getValue("space_boot").textContent)
        assertEquals("Elevator", resolved.getValue("space_lift").textContent)
        assertFalse("Unchanged strings must use fallback", "space_door" in overrides)
        assertEquals("Door", resolved.getValue("space_door").textContent)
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
        val factory = DocumentBuilderFactory.newInstance().apply {
            setFeature("http://apache.org/xml/features/disallow-doctype-decl", true)
        }
        val root = factory.newDocumentBuilder().parse(file).documentElement
        val elements = (0 until root.childNodes.length).mapNotNull { root.childNodes.item(it) as? Element }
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

    private fun variants(element: Element): Map<String, String> {
        if (element.tagName == "string") return mapOf("string" to element.textContent)
        val items = element.getElementsByTagName("item")
        return (0 until items.length).associate { index ->
            val item = items.item(index) as Element
            item.getAttribute("quantity") to item.textContent
        }
    }

    // Keep repeated arguments as separate occurrences, including unnumbered %d and %s.
    private fun placeholders(text: String) =
        Regex("""%(?:\d+[$])?[-#+ 0,(<]*\d*(?:\.\d+)?[tT]?[a-zA-Z%]""")
            .findAll(text).map { it.value }.toList()

    private fun escapes(text: String) = Regex("""\\(?:u[0-9a-fA-F]{4}|.)""")
        .findAll(text).map { it.value }.toList()
}
