package com.gorisse.thomas.willitfit.data

import com.gorisse.thomas.willitfit.fit.Dimensions
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MyThingsTest {
    private val sofa = Dimensions(220f, 95f, 85f, presetId = "sofa3")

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
        // A long name keeps its tag within the limit.
        val long = "A".repeat(MyThings.MAX_NAME)
        val twice = MyThings.keep(MyThings.keep(emptyList(), long, sofa)!!, long, other)!!
        assertEquals(MyThings.MAX_NAME, twice[1].name.length)
        assertTrue(twice[1].name.endsWith(" (2)"))
    }

    @Test fun aFullHomeKeepsNoListing() {
        val full = (1..MyThings.MAX).fold(emptyList<Thing>()) { acc, i -> MyThings.add(acc, Thing("Box $i", sofa)) }
        assertEquals(null, MyThings.keep(full, "New sofa", sofa))
        assertEquals(null, MyThings.keep(emptyList(), "Box", Dimensions(0f, 10f, 10f)))
    }

    @Test fun blankNamesAndInvalidSizesAreRefused() {
        assertTrue(MyThings.add(emptyList(), Thing("   ", sofa)).isEmpty())
        assertTrue(MyThings.add(emptyList(), Thing("Box", Dimensions(0f, 10f, 10f))).isEmpty())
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
