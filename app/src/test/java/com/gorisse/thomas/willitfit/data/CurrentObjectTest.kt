package com.gorisse.thomas.willitfit.data

import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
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

    @Test fun changingUnitsBeforeSavingKeepsTheSameNoWithEstimatedOrMeasuredLegs() {
        home.door = Door(71.5f, 200f)
        for (legs in listOf(SavedLegs(13f, false), SavedLegs(12f, true))) {
            // MainActivity recreates the selection on a unit change, retaining the leg controls.
            val off = mutableFloatStateOf(0f)
            val typed = mutableStateOf(false)
            fun selection() = CurrentObject(home, legsOff = off, legsTyped = typed)
            val margin = if (legs.guessed) -1.5f else -0.5f
            fun checkNo(item: CurrentObject) {
                val verdict = checkDoor(item.dims.withoutLegs(item.legsOffCm), home.door)
                assertEquals(margin, verdict.marginCm, 0f)
                assertFalse(verdict.fits)
                assertEquals(legs, item.thing("Sofa").legs)
            }
            val metric = selection()
            metric.select(sofa)
            metric.setLegs(12f, typed = false)
            if (!legs.guessed) metric.setLegs(13f, typed = true)
            checkNo(metric)
            home.unit = LengthUnit.INCH
            val inches = selection()
            checkNo(inches)
            assertEquals(saved.dims, inches.dims)
            inches.add(emptyList(), inches.thing("Sofa"))
            home.unit = LengthUnit.CM
            current.select(home.myThings.single())
            checkNo(current)
            assertEquals(saved.dims, current.dims)
        }
    }

    @Test fun savingAPresetKeepsTheSameNoBeforeReopening() {
        home.door = Door(71.5f, 200f)
        current.select(sofa)
        current.setLegs(13f, typed = true)
        fun margin() = checkDoor(home.dimensions.withoutLegs(current.legsOffCm), home.door).marginCm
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
        assertEquals(6f, checkDoor(current.dims.withoutLegs(current.legsOffCm), home.door).marginCm, 0f)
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

    @Test fun aSharedObjectTheSizeOfABedKeepsItsRemovedLegs() {
        val editor = CheckEditorViewModel(home, MemoryPreferences(), SavedStateHandle())
        home.door = Door(78f, 200f)
        editor.open(SharedCheck.parse("o=150x205x76&legs=19&legsGuess=1")!!, current)
        fun checkFit() {
            val carried = current.dims.withoutLegs(current.legsOffCm)
            assertEquals(2f, checkDoor(carried, editor.door).marginCm, 0f)
            assertEquals(SavedLegs(19f, true), current.thing("Desk").legs)
            assertNull(current.dims.presetId)
        }
        checkFit()
        current.add(emptyList(), current.thing("Desk"))
        current.select(home.myThings.single())
        checkFit()
    }
}
