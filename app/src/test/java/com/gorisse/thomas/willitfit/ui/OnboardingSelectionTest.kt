package com.gorisse.thomas.willitfit.ui

import com.gorisse.thomas.willitfit.fit.Preset
import org.junit.Assert.*
import org.junit.Test

class OnboardingSelectionTest {
    @Test fun passagesRequireAtLeastOneSelection() {
        assertFalse(canContinueOnboarding(2, null, emptySet()))
        assertTrue(canContinueOnboarding(2, null, setOf("DOOR")))
        assertTrue(canContinueOnboarding(2, null, setOf("DOOR", "HALL")))
        assertFalse(canContinueOnboarding(2, Preset.entries.first().id, emptySet()))
    }

    @Test fun tappingTheLastPassageKeepsContinueEnabled() {
        val door = setOf("DOOR")
        assertEquals(door, togglePassage(door, "DOOR"))
        val both = togglePassage(door, "STAIRS")
        assertEquals(setOf("DOOR", "STAIRS"), both)
        val stairs = togglePassage(both, "DOOR")
        assertEquals(setOf("STAIRS"), stairs)
        assertTrue(canContinueOnboarding(2, null, togglePassage(stairs, "STAIRS")))
    }

    @Test fun objectsAlwaysKeepOneCardSelectedIncludingOther() {
        assertTrue(canContinueOnboarding(1, null, emptySet()))
        Preset.entries.forEach { assertTrue(canContinueOnboarding(1, it.id, emptySet())) }
        assertFalse(canContinueOnboarding(1, "missing-preset", setOf("DOOR")))
    }
}
