package com.gorisse.thomas.willitfit.data

import org.junit.Assert.*
import org.junit.Test

class EarlyUserTest {
    @Test fun earlyInstallOrAnyPriorDataQualifies() {
        assertFalse(earlyUser(100_000, 160_000, 0, false, 0, false))
        assertTrue(earlyUser(99_999, 160_000, 0, false, 0, false))
        assertTrue(earlyUser(1, 1, 1, false, 0, false))
        assertTrue(earlyUser(1, 1, 0, true, 0, false))
        assertTrue(earlyUser(1, 1, 0, false, 1, false))
        assertTrue(earlyUser(1, 1, 0, false, 0, true))
        assertFalse(earlyUser(1, 1, 0, false, 0, false))
        // After the cutoff, an update before the first opening is not an early user; data still is.
        assertFalse(earlyUser(EARLY_USER_CUTOFF_MS + 1, EARLY_USER_CUTOFF_MS + 999_999, 0, false, 0, false))
        assertTrue(earlyUser(EARLY_USER_CUTOFF_MS + 1, EARLY_USER_CUTOFF_MS + 1, 3, false, 0, false))
    }
}
