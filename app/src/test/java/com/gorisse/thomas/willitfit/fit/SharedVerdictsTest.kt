package com.gorisse.thomas.willitfit.fit

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * testdata/verdicts.txt: thousands of sizes, half of them at the limit, answered by
 * tools/verdicts/oracle.cpp, which shares no line with the app. Read here and by
 * ios/WillItFitCore/Tests/WillItFitCoreTests/SharedVerdictsTest.swift.
 *
 * "It fits" when the oracle says it cannot is a failure: someone would carry a sofa for nothing.
 * The last two columns are the app's own answer, recorded on iOS: Android must give the same one.
 */
class SharedVerdictsTest {
    private data class Answer(val fits: Boolean, val margin: Float, val entry: Boolean = false)

    private fun answer(space: String, o: Dimensions, k: List<Float>): Answer = when (space) {
        "door" -> checkDoor(o, Door(k[0], k[1])).let { Answer(it.fits, it.marginCm) }
        "hall" -> checkHall(o, Hall(k[0], k[1], k[2])).let { Answer(it.fits, it.marginCm) }
        "stairs" -> checkStairs(o, Stairs(k[0], k[1], k[2], k[3], k[4] != 0f)).let { Answer(it.fits, it.marginCm) }
        "boot" -> checkCarBoot(o, Boot(k[0], k[1], k[2], k[3], k[4], k[5].takeIf { it > 0f })).let { Answer(it.fits, it.marginCm) }
        "lift" -> checkLift(o, Lift(k[0], k[1], k[2], k[3], k[4])).let { Answer(it.fits, it.marginCm, it.limit == LiftLimit.ENTRY) }
        else -> error("unknown space $space")
    }

    @Test
    fun `the verdict never promises what cannot pass`() {
        val wrong = mutableListOf<String>()
        val count = sortedMapOf<String, Int>()
        for (line in verdicts()) {
            val f = line.split(' ')
            val space = f[0]
            val unit = if (f[1] == "in") LengthUnit.INCH else LengthUnit.CM
            val sizes = when (space) { "door" -> 2; "hall" -> 3; "boot" -> 6; else -> 5 }
            fun cm(i: Int) = unit.toCm(f[i].toFloat())
            val obj = Dimensions(cm(2), cm(3), cm(4))
            val passage = List(sizes) { if (space == "stairs" && it == 4) f[5 + it].toFloat() else cm(5 + it) }
            val possible = f[5 + sizes]
            val legs = f[6 + sizes].toInt()
            val got = answer(space, obj, passage)
            count.merge(space, 1, Int::plus)
            fun fail(why: String) { wrong += "$why: $line -> $got" }

            if (got.fits && possible == "0") fail("says it fits, it cannot")
            // A lift is entered by three known manoeuvres: a fourth may exist, the app then asks to check.
            if (!got.fits && possible == "1" && space != "lift") fail("says no, it passes")
            if ((f[7 + sizes] == "yes") != got.fits || abs(f[8 + sizes].toFloat() - got.margin) > 0.01f) fail("not the iPhone's answer")

            // The number next to the tick or the cross, in both units.
            if (!got.entry) {
                if (got.fits != (got.margin >= 0f)) fail("margin against the verdict")
                for (shown in LengthUnit.entries) {
                    val text = formatSignedMargin(got.margin, shown, over = !got.fits)
                    val zero = text.drop(1).substringBefore(' ').toFloatOrNull() == 0f
                    if (!text.startsWith("<") && (!text.startsWith(if (got.fits) "+" else "−") || zero && got.margin != 0f)) fail("shown as $text")
                }
            }

            // Without its legs: never fewer than it takes, and what the button takes off does pass.
            val fits = { d: Dimensions -> answer(space, d, passage).fits }
            val needed = obj.legsToRemove(unit, fits)
            if (needed != null) {
                val units = unit.fromCm(needed).roundToInt()
                if (legs < 0 || units < legs) fail("legs: $units offered, $legs needed")
                if (!fits(obj.withoutLegs(obj.legsTakenOff(needed, unit)))) fail("legs: does not pass without them")
            } else if (legs > 0 && !got.fits && space != "lift") fail("legs: not offered, $legs are enough")
        }
        println("SharedVerdictsTest: $count")
        assertEquals(setOf("boot", "door", "hall", "lift", "stairs"), count.keys)
        assertTrue("${wrong.size} wrong:\n" + wrong.take(25).joinToString("\n"), wrong.isEmpty())
    }

    /** The cases, found from the working directory (app/ under Gradle) up to the root. */
    private fun verdicts(): List<String> {
        val name = "testdata/verdicts.txt"
        val root = generateSequence(File("").absoluteFile) { it.parentFile }.first { File(it, name).isFile }
        return File(root, name).readLines().filter { it.isNotEmpty() && !it.startsWith("#") }
    }
}
