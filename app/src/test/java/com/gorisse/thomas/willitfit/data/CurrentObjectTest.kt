package com.gorisse.thomas.willitfit.data

import androidx.lifecycle.SavedStateHandle
import com.gorisse.thomas.willitfit.fit.DimensionSource
import com.gorisse.thomas.willitfit.fit.Door
import com.gorisse.thomas.willitfit.fit.LengthUnit
import com.gorisse.thomas.willitfit.fit.Preset
import com.gorisse.thomas.willitfit.fit.SharedCheck
import com.gorisse.thomas.willitfit.fit.checkDoor
import com.gorisse.thomas.willitfit.fit.parseUsableLength
import com.gorisse.thomas.willitfit.fit.withoutLegs
import org.junit.Assert.*
import org.junit.Test

class CurrentObjectTest {
    private val home = Prefs(MemoryPreferences(), MemoryPreferences()).apply { unit = LengthUnit.CM }
    private val current = CurrentObject(home)
    private val sofa = Preset.SOFA_3.dimensions
    private val saved = Thing("Canapé du salon", sofa.copy(source = DimensionSource.TYPED), 13f)

    @Test fun savingAPresetKeepsTheSameNoBeforeReopening() {
        home.door = Door(71.5f, 200f)
        current.select(sofa)
        current.legsOff.floatValue = 13f
        current.legsTyped.value = true
        fun margin() = checkDoor(home.dimensions.withoutLegs(current.legsOff.floatValue), home.door).marginCm
        assertEquals(-0.5f, margin(), 0f)
        current.add(emptyList(), current.thing(saved.name))
        assertEquals(saved, home.myThings.single())
        assertEquals(saved, current.thing("Sofa"))
        home.unit = LengthUnit.INCH
        assertEquals(-0.5f, margin(), 0f)
        assertEquals(saved.dims, home.dimensions)
    }

    @Test fun aRejectedSaveLeavesTheCatalogueSelectionAlone() {
        home.myThings = listOf(saved)
        current.select(sofa)
        assertEquals(listOf(saved), current.add(home.myThings, current.thing(saved.name)))
        assertEquals(listOf(saved), home.myThings)
        assertEquals(sofa, current.dims)
    }

    @Test fun onlyARealChangeOrAnotherSelectionPutsTheLegsBack() {
        current.select(saved)
        val width = parseUsableLength("220,0", home.unit)!!
        current.edit(current.dims.withWidth(width))
        assertEquals(saved, current.thing("Sofa"))
        assertEquals(6f, checkDoor(current.dims.withoutLegs(current.legsOff.floatValue), home.door).marginCm, 0f)
        current.select(Thing("Other", saved.dims))
        assertNull(current.thing("Sofa").legs)
        current.select(saved)
        current.edit(current.dims.withWidth(220.001f))
        assertNull(current.thing("Sofa").legs)
        assertEquals("Sofa", current.thing("Sofa").name)
    }

    @Test fun theSelectedNameIdentifiesTheKeptThingUntilAnotherPick() {
        current.select(saved)
        assertTrue(MyThings.contains(listOf(saved), current.thing("Sofa")))
        current.rename(saved.name, "Living room")
        assertEquals("Living room", current.thing("Sofa").name)
        current.select(sofa)
        assertEquals("Sofa", current.thing("Sofa").name)
    }

    @Test fun anObjectOnlyLinkKeepsItsGuessWithoutBorrowingASharedPassage() {
        val editor = CheckEditorViewModel(home, MemoryPreferences(), SavedStateHandle())
        val query = "o=220x95x73&p=sofa3&legs=12&legsGuess=1"
        editor.open(SharedCheck.parse(query)!!, current)
        assertNull(editor.shared)
        current.add(emptyList(), current.thing("Sofa"))
        val kept = home.myThings.single()
        assertEquals(saved.dims, kept.dims)
        assertEquals(SavedLegs(12f, true), kept.legs)
        editor.open(SharedCheck.parse(query.substringBefore("&legsGuess"))!!, current)
        assertEquals(SavedLegs(12f, false), current.thing("Sofa").legs)
        editor.open(SharedCheck.parse("$query&door=72x200")!!, current)
        assertTrue(editor.shared!!.dims.legsGuessed)
        assertNull(current.thing("Sofa").legs)
    }
}
