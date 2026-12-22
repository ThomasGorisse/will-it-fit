package com.gorisse.thomas.willitfit.fit

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * The vectors in testdata/ at the root of the repository, read here and by
 * ios/WillItFitCore/Tests/WillItFitCoreTests/SharedVectorsTest.swift: the same inputs must give
 * the same answers on Android and on iOS. A change to one platform that the other does not make
 * fails one of the two.
 */
class SharedVectorsTest {

    @Test
    fun `size text vectors`() {
        val file = vectors("size-text.json")
        val tolerance = (file["toleranceCm"] as Double).toFloat()
        val cases = file.list("cases")
        assertTrue(cases.isNotEmpty())
        for (case in cases) {
            val text = case["text"] as String
            val unit = if (case["unit"] == "in") LengthUnit.INCH else LengthUnit.CM
            val got = sizesFromText(text, unit)
            val expected = case["expected"] as Map<*, *>?
            if (expected == null) {
                assertNull("nothing in: $text", got)
                continue
            }
            assertNotNull("sides in: $text", got)
            val sides = listOf("widthCm" to got!!.widthCm, "depthCm" to got.depthCm, "heightCm" to got.heightCm)
            for ((key, have) in sides) {
                val want = expected[key] as Double?
                if (want == null) assertNull("$key of: $text", have)
                else assertEquals("$key of: $text", want.toFloat(), have ?: Float.NaN, tolerance)
            }
        }
        println("SharedVectorsTest: ${cases.size} size-text vectors")
    }

    @Test
    fun `door vectors`() {
        val file = vectors("door.json")
        val tolerance = (file["toleranceCm"] as Double).toFloat()
        val cases = file.list("cases")
        assertTrue(cases.isNotEmpty())
        for (case in cases) {
            val o = case["object"] as Map<*, *>
            val d = case["door"] as Map<*, *>
            val e = case["expected"] as Map<*, *>
            val obj = Dimensions(o.cm("widthCm"), o.cm("depthCm"), o.cm("heightCm"))
            val v = checkDoor(obj, Door(d.cm("widthCm"), d.cm("heightCm")))
            val name = "$o through $d"
            assertEquals("fits: $name", e["fits"], v.fits)
            assertEquals("carry: $name", e["carry"], v.carry.name)
            assertEquals("margin: $name", e.cm("marginCm"), v.marginCm, tolerance)
            assertEquals("tight: $name", e["isTight"], v.isTight)
        }
        println("SharedVectorsTest: ${cases.size} door vectors")
    }

    @Test
    fun `stairs vectors`() {
        val file = vectors("stairs.json")
        val tolerance = (file["toleranceCm"] as Double).toFloat()
        val cases = file.list("cases")
        assertTrue(cases.isNotEmpty())
        for (case in cases) {
            val o = case["object"] as Map<*, *>
            val s = case["stairs"] as Map<*, *>
            val e = case["expected"] as Map<*, *>
            val obj = Dimensions(o.cm("widthCm"), o.cm("depthCm"), o.cm("heightCm"))
            val stairs = Stairs(s.cm("widthCm"), s.cm("headroomCm"), s.cm("riseCm"), s.cm("goingCm"), s["turn"] as Boolean)
            val v = checkStairs(obj, stairs)
            val name = case["name"] as String
            assertEquals("fits: $name", e["fits"], v.fits)
            assertEquals("carry: $name", e["carry"], v.carry.name)
            assertEquals("margin: $name", e.cm("marginCm"), v.marginCm, tolerance)
            assertEquals("limit: $name", e["limit"], v.limit.name)
            assertEquals("tight: $name", e["isTight"], v.isTight)
        }
        println("SharedVectorsTest: ${cases.size} stairs vectors")
    }

    private fun Map<*, *>.cm(key: String): Float = (this[key] as Double).toFloat()

    @Suppress("UNCHECKED_CAST")
    private fun Map<*, *>.list(key: String): List<Map<*, *>> = this[key] as List<Map<*, *>>

    /** testdata/[name], found from the working directory (app/ under Gradle) up to the root. */
    private fun vectors(name: String): Map<*, *> {
        var dir: File? = File("").absoluteFile
        while (dir != null && !File(dir, "testdata/$name").isFile) dir = dir.parentFile
        requireNotNull(dir) { "testdata/$name not found above ${File("").absolutePath}" }
        val file = File(dir, "testdata/$name")
        return Json(file.readText(Charsets.UTF_8)).read() as Map<*, *>
    }

    /** Just enough JSON for the vectors, without a dependency: numbers come back as Double. */
    private class Json(private val s: String) {
        private var i = 0

        fun read(): Any? {
            val value = value()
            space()
            check(i == s.length) { "trailing text at $i" }
            return value
        }

        private fun space() { while (i < s.length && s[i].isWhitespace()) i++ }

        private fun value(): Any? {
            space()
            return when (val c = s[i]) {
                '{' -> obj()
                '[' -> array()
                '"' -> string()
                't' -> literal("true", true)
                'f' -> literal("false", false)
                'n' -> literal("null", null)
                else -> {
                    check(c == '-' || c.isDigit()) { "unexpected '$c' at $i" }
                    val start = i
                    while (i < s.length && (s[i].isDigit() || s[i] in "+-.eE")) i++
                    s.substring(start, i).toDouble()
                }
            }
        }

        private fun obj(): Map<String, Any?> {
            expect('{')
            val map = LinkedHashMap<String, Any?>()
            space()
            if (s[i] == '}') { i++; return map }
            do {
                space()
                val key = string()
                space()
                expect(':')
                map[key] = value()
                space()
            } while (s[i++] == ',')
            check(s[i - 1] == '}') { "expected '}' at ${i - 1}" }
            return map
        }

        private fun array(): List<Any?> {
            expect('[')
            val list = ArrayList<Any?>()
            space()
            if (s[i] == ']') { i++; return list }
            do {
                list += value()
                space()
            } while (s[i++] == ',')
            check(s[i - 1] == ']') { "expected ']' at ${i - 1}" }
            return list
        }

        private fun string(): String {
            expect('"')
            val out = StringBuilder()
            while (true) {
                val c = s[i++]
                when (c) {
                    '"' -> return out.toString()
                    '\\' -> when (val e = s[i++]) {
                        'n' -> out.append('\n')
                        't' -> out.append('\t')
                        'r' -> out.append('\r')
                        'b' -> out.append('\b')
                        'f' -> out.append('\u000C')
                        'u' -> { out.append(s.substring(i, i + 4).toInt(16).toChar()); i += 4 }
                        else -> out.append(e)
                    }
                    else -> out.append(c)
                }
            }
        }

        private fun literal(word: String, value: Any?): Any? {
            check(s.startsWith(word, i)) { "unexpected text at $i" }
            i += word.length
            return value
        }

        private fun expect(c: Char) { check(s[i++] == c) { "expected '$c' at ${i - 1}" } }
    }
}
