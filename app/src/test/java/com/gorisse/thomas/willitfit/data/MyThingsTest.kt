package com.gorisse.thomas.willitfit.data

import com.gorisse.thomas.willitfit.fit.DimensionSource
import com.gorisse.thomas.willitfit.fit.Dimensions
import com.gorisse.thomas.willitfit.fit.Door
import com.gorisse.thomas.willitfit.fit.checkDoor
import com.gorisse.thomas.willitfit.fit.withoutLegs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MyThingsTest {
    private val sofa = Dimensions(220f, 95f, 85f, presetId = "sofa3")

    @Test fun onlyTheEditorTakesOffTheSavedLegsAndAGuessStaysAGuess() {
        val standing = Thing("Sofa", sofa)
        val guessed = Thing("Sofa", sofa, 12.34567f, legsGuessed = true)
        val measured = Thing("Sofa", sofa, 12.34567f, legsGuessed = false)
        val saved = MyThings.add(emptyList(), guessed)
        assertTrue(MyThings.contains(saved, guessed))
        assertFalse(MyThings.contains(saved, standing))
        assertFalse(MyThings.contains(saved, measured))
        val renamed = MyThings.rename(saved, "Sofa", "Sofa | 2")
        val restored = MyThings.decode(MyThings.encode(renamed + measured))
        assertEquals(renamed + measured, restored)
        for (thing in restored) {
            assertEquals(sofa, thing.dims)
            assertFalse(checkDoor(thing.dims, Door(78f, 200f)).fits)
            val legs = checkNotNull(thing.legs)
            val carried = thing.dims.withoutLegs(legs.cm, legs.guessed)
            assertEquals(thing == renamed.single(), carried.legsGuessed)
            assertTrue(checkDoor(carried, Door(78f, 200f)).fits)
            assertFalse(checkDoor(carried, Door(72.654f, 200f)).fits)
        }
    }

    @Test fun badOrDetachedLegsLeaveTheWholeObject() {
        val whole = Thing("Box", Dimensions(20f, 30f, 10f))
        for (record in listOf("5:unknown", "NaN:measured", "26:guess", "-1:guess", "5", "10:measured")) {
            val text = "Box|20,30,10\nlegs:Box:20,30,10:$record\nOther|20,30,10"
            assertEquals(listOf(whole, whole.copy(name = "Other")), MyThings.decode(text))
        }
        assertEquals(whole, MyThings.decode("Box|20,30,10\nlegs:Other:20,30,10:5:measured").single())
        assertEquals(whole, MyThings.decode("Box|20,30,10\nlegs:Box:20,30,40:5:measured").single())
    }

    @Test fun namesWithSeparatorsSurviveTheRoundTrip() {
        val things = listOf(Thing("Grandma's sofa | big, old\none", sofa), Thing("Frigo", Dimensions(60f, 66f, 186f)))
        val back = MyThings.decode(MyThings.encode(things))
        assertEquals(listOf("Grandma's sofa | big, old one", "Frigo"), back.map { it.name })
        assertEquals(220f, back[0].dims.widthCm)
        assertEquals("sofa3", back[0].dims.presetId)
    }

    @Test fun sameNameReplacesWhateverTheCase() {
        val one = MyThings.add(emptyList(), Thing("Sofa", sofa))
        val two = MyThings.add(one, Thing("sofa", Dimensions(200f, 90f, 80f)))
        assertEquals(1, two.size)
        assertEquals(200f, two[0].dims.widthCm)
    }

    @Test fun aListingIsKeptBesideAThingOfTheSameNameNeverOverIt() {
        val mine = MyThings.add(emptyList(), Thing("KIVIK sofa", sofa))
        val other = Dimensions(228f, 95f, 83f)
        val kept = MyThings.keep(mine, "kivik sofa", other)!!
        assertEquals(listOf("KIVIK sofa", "kivik sofa (2)"), kept.map { it.name })
        assertEquals(220f, kept[0].dims.widthCm)
        // The same listing again is already kept: nothing added.
        assertEquals(mine, MyThings.keep(mine, "KIVIK sofa", sofa.copy(presetId = null)))
        assertEquals(kept, MyThings.keep(kept, "KIVIK sofa", other))
        // A third name is needed only for different sides.
        val third = MyThings.keep(kept, "KIVIK sofa", other.copy(widthCm = other.widthCm + 1f))!!
        assertEquals("KIVIK sofa (3)", third.last().name)
        // A long name keeps its tag within the limit.
        val long = "A".repeat(MyThings.MAX_NAME)
        val twice = MyThings.keep(MyThings.keep(emptyList(), long, sofa)!!, long, other)!!
        assertEquals(MyThings.MAX_NAME, twice[1].name.length)
        assertTrue(twice[1].name.endsWith(" (2)"))
        assertEquals(twice, MyThings.keep(twice, long, other))
    }

    @Test fun aFullHomeKeepsNoListing() {
        val full = (1..MyThings.MAX).fold(emptyList<Thing>()) { acc, i -> MyThings.add(acc, Thing("Box $i", sofa)) }
        assertEquals(null, MyThings.keep(full, "New sofa", sofa))
        assertEquals(full, MyThings.keep(full, "BOX 1", sofa))
        val suffixed = full.dropLast(1) + Thing("Box 1 (2)", sofa.copy(widthCm = 221f))
        assertEquals(suffixed, MyThings.keep(suffixed, "Box 1", sofa.copy(widthCm = 221f)))
        assertEquals(null, MyThings.keep(emptyList(), "Box", Dimensions(0f, 10f, 10f)))
    }

    @Test fun blankNamesAndInvalidSizesAreRefused() {
        assertTrue(MyThings.add(emptyList(), Thing("   ", sofa)).isEmpty())
        assertTrue(MyThings.add(emptyList(), Thing("Box", Dimensions(0f, 10f, 10f))).isEmpty())
        assertEquals(null, MyThings.keep(emptyList(), " \n ", sofa))
    }

    @Test fun blankInputSuggestsAFreeNameWithoutAConflict() {
        val things = listOf(Thing("Sofa", sofa), Thing("Sofa (2)", Dimensions(20f, 30f, 40f)))
        for (blank in listOf("", " ", " \n ")) {
            assertFalse(MyThings.hasNameConflict(things, blank))
            assertEquals("sofa (3)", MyThings.proposedName(things, blank, defaultName = " sofa "))
        }
        assertTrue(MyThings.hasNameConflict(things, " SOFA "))
        assertEquals("SOFA", MyThings.proposedName(things, " SOFA ", defaultName = "Box"))
        assertFalse(MyThings.hasNameConflict(things, "New sofa"))
        assertEquals("New sofa", MyThings.proposedName(things, " New   sofa ", defaultName = "Box"))
        val suggested = MyThings.proposedName(things, "", defaultName = "Sofa")
        assertTrue(MyThings.canName(things, suggested))
        val added = MyThings.add(things, Thing(suggested, sofa))
        assertEquals(3, added.size)
        assertEquals(things, added.take(2))
        assertEquals("Sofa (4)", MyThings.proposedName(added, "", defaultName = "Sofa"))
    }

    @Test fun suggestionsCleanAndTruncateBeforeCheckingEverySuffix() {
        val long = "A".repeat(MyThings.MAX_NAME)
        val second = long.take(36) + " (2)"
        val things = listOf(Thing(long, sofa), Thing(second, sofa))
        assertEquals(long.take(36) + " (3)", MyThings.suggestedName(things, " $long "))
        assertEquals("New sofa", MyThings.suggestedName(emptyList(), " New   sofa "))
        assertEquals("", MyThings.suggestedName(emptyList(), " "))
    }

    @Test fun alreadyKeptUsesCleanedNameAndExactSidesAfterReload() {
        val things = MyThings.decode(MyThings.encode(listOf(Thing(" Big   sofa ", sofa))))
        val sameSides = sofa.copy(source = DimensionSource.PRESET, presetId = null)
        assertTrue(MyThings.contains(things, " BIG \n SOFA ", sameSides))
        assertFalse(MyThings.contains(things, "Other sofa", sofa))
        for (changed in listOf(
            sofa.copy(widthCm = sofa.widthCm + 0.01f),
            sofa.copy(depthCm = sofa.depthCm + 0.01f),
            sofa.copy(heightCm = sofa.heightCm + 0.01f),
            sofa.copy(widthCm = sofa.depthCm, depthCm = sofa.widthCm),
        )) {
            assertFalse(MyThings.contains(things, "Big sofa", changed))
        }
        assertFalse(MyThings.contains(emptyList(), "Big sofa", sofa))
        assertFalse(MyThings.contains(listOf(Thing(" ", sofa)), " ", sofa))
        assertFalse(MyThings.contains(listOf(Thing("Box", Dimensions(0f, 10f, 10f))), "Box", Dimensions(0f, 10f, 10f)))
        assertFalse(MyThings.contains(MyThings.rename(things, "Big sofa", "New sofa"), "Big sofa", sofa))
        assertFalse(MyThings.contains(MyThings.remove(things, "Big sofa"), "Big sofa", sofa))
    }

    @Test fun aThingKeptUnderAFreeNameStaysKeptAfterReload() {
        val small = Dimensions(100f, 50f, 40f)
        val mine = listOf(Thing("Sofa", small))
        assertFalse(MyThings.contains(mine, "Sofa", sofa))
        val kept = MyThings.keep(mine, "Sofa", sofa)!!
        val reloaded = MyThings.decode(MyThings.encode(kept))
        assertEquals(listOf("Sofa", "Sofa (2)"), reloaded.map { it.name })
        assertTrue(MyThings.contains(reloaded, "SOFA", sofa))
        assertTrue(MyThings.contains(reloaded, " sofa (2) ", sofa))
        assertEquals(reloaded, MyThings.keep(reloaded, "Sofa", sofa))
        assertFalse(MyThings.contains(reloaded, "Sofa bed", sofa))
        assertFalse(MyThings.contains(reloaded, "So", sofa))
        assertFalse(MyThings.contains(listOf(Thing("Sofa bed (2)", sofa)), "Sofa", sofa))
    }

    @Test fun aThingWithATruncatedFreeNameStaysKept() {
        val small = Dimensions(100f, 50f, 40f)
        // The second name needs a two-digit suffix; a cut at a space also trims that space.
        for (long in listOf("x".repeat(MyThings.MAX_NAME), "x".repeat(34) + " abcde")) {
            val mine = listOf(Thing(long, small)) + (2..9).map { n ->
                Thing(long.take(36).trimEnd() + " ($n)", small)
            }
            val kept = MyThings.keep(mine, long, sofa)!!
            assertEquals(long.take(35).trimEnd() + " (10)", kept.last().name)
            assertTrue(kept.last().name.length <= MyThings.MAX_NAME)
            val reloaded = MyThings.decode(MyThings.encode(kept))
            assertTrue(MyThings.contains(reloaded, long.uppercase(), sofa))
            assertEquals(reloaded, MyThings.keep(reloaded, long, sofa))
            assertFalse(MyThings.contains(reloaded, "x", sofa))
        }
    }

    @Test fun anotherNameThatStartsLikeAFreeNameIsNotKept() {
        val saved = listOf(Thing("A".repeat(35) + " (2)", sofa))
        assertTrue(MyThings.contains(saved, "A".repeat(35), sofa))
        assertFalse(MyThings.contains(saved, "A".repeat(35) + "B", sofa))
        assertEquals(2, MyThings.keep(saved, "A".repeat(35) + "B", sofa)!!.size)
    }

    @Test fun aDamagedLineKeepsTheOthers() {
        val stored = MyThings.encode(listOf(Thing("A", sofa))) + "\ngarbage\nB|1,2\n" + MyThings.encode(listOf(Thing("C", sofa)))
        assertEquals(listOf("A", "C"), MyThings.decode(stored).map { it.name })
    }

    @Test fun theListStopsAtItsMaximum() {
        var things = emptyList<Thing>()
        repeat(MyThings.MAX + 5) { things = MyThings.add(things, Thing("Thing $it", sofa)) }
        assertEquals(MyThings.MAX, things.size)
    }

    @Test fun removeTakesOnlyThatName() {
        val things = listOf(Thing("A", sofa), Thing("B", sofa))
        assertEquals(listOf("B"), MyThings.remove(things, "A").map { it.name })
    }

    @Test fun renameKeepsPositionAndDimensionsAndSurvivesStorage() {
        val things = listOf(Thing("Sofa", sofa), Thing("Box", Dimensions(20f, 30f, 40f)))
        val renamed = MyThings.rename(things, "Sofa", "  Grandma's   sofa  ")
        assertEquals(listOf("Grandma's sofa", "Box"), renamed.map { it.name })
        assertEquals(sofa, renamed.first().dims)
        assertEquals(renamed.map { it.name }, MyThings.decode(MyThings.encode(renamed)).map { it.name })
    }

    @Test fun renameRefusesBlankAndDuplicateNamesButAllowsChangingCase() {
        val things = listOf(Thing("Sofa", sofa), Thing("Box", sofa))
        assertEquals(things, MyThings.rename(things, "Sofa", "  "))
        assertEquals(things, MyThings.rename(things, "Sofa", " box "))
        assertEquals("SOFA", MyThings.rename(things, "Sofa", "SOFA").first().name)
        assertEquals(things, MyThings.rename(things, "Missing", "New"))
        assertTrue(!MyThings.canName(things, " sofa "))
    }

    @Test fun namesAreLimitedAfterCleaningForBothAddAndRename() {
        val longName = "a".repeat(MyThings.MAX_NAME + 10)
        val things = MyThings.add(emptyList(), Thing("Original", sofa))
        val renamed = MyThings.rename(things, "Original", "  $longName  ")
        assertEquals(MyThings.MAX_NAME, renamed.single().name.length)
        assertEquals(renamed.single().name, MyThings.add(emptyList(), Thing(longName, sofa)).single().name)
        assertTrue(!MyThings.canName(renamed, longName.uppercase()))
    }
}
