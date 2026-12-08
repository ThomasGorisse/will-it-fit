package com.gorisse.thomas.willitfit.data

import android.content.SharedPreferences
import com.gorisse.thomas.willitfit.fit.Dimensions
import com.gorisse.thomas.willitfit.fit.LengthUnit
import com.gorisse.thomas.willitfit.fit.Stairs
import com.gorisse.thomas.willitfit.fit.checkStairs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The stairs as the preferences keep them, over a preferences file held in memory. */
class PrefsStairsTest {
    private val file = MemoryPreferences()
    private fun open() = Prefs(file, MemoryPreferences()).also { it.unit = LengthUnit.CM }

    private val cube = Dimensions(70f, 70f, 70f)
    private val narrow = Stairs.TYPICAL.copy(widthCm = 65f)

    @Test fun aStepThatCannotBeNeverReplacesTheMeasuredStairs() {
        open().stairs = narrow
        // The person types 9 in the step rise and leaves: under the 10 cm a step needs.
        open().stairs = narrow.copy(riseCm = 9f)
        val reopened = open()
        assertEquals(narrow, reopened.stairs)
        assertTrue(reopened.stairsTyped)
        // 65 cm of stairs still refuse a 70 cm cube: the typical 80 cm would have let it up.
        assertFalse(checkStairs(cube, reopened.stairs).fits)
        assertTrue(checkStairs(cube, Stairs.TYPICAL).fits)
    }

    @Test fun aStepDepthOutOfRangeIsNotSavedEither() {
        open().stairs = narrow
        open().stairs = narrow.copy(goingCm = 45f)
        assertEquals(narrow, open().stairs)
    }

    @Test fun stairsSavedInvalidByAnOlderVersionKeepTheirMeasuredWidth() {
        // What 3.3.1 wrote for the same entry.
        file.edit().putFloat("stairs_w", 65f).putFloat("stairs_h", 190f).putFloat("stairs_r", 9f)
            .putFloat("stairs_g", 25f).putBoolean("stairs_turn", true).apply()
        val reopened = open()
        assertEquals(Stairs(65f, 190f, Stairs.TYPICAL.riseCm, 25f, turn = true), reopened.stairs)
        assertFalse(checkStairs(cube, reopened.stairs).fits)
        // Still measured: My home and a listing leave unmeasured stairs out, and the 70 cm cube
        // would get into a home whose stairs it cannot climb.
        assertTrue(reopened.stairsTyped)
    }

    @Test fun savedStairsWhoseWidthCannotBeAreNotMeasured() {
        file.edit().putFloat("stairs_w", 0f).putFloat("stairs_h", 190f).putFloat("stairs_r", 18f)
            .putFloat("stairs_g", 25f).apply()
        val reopened = open()
        assertEquals(Stairs(Stairs.TYPICAL.widthCm, 190f, 18f, 25f, turn = false), reopened.stairs)
        assertFalse(reopened.stairsTyped)
    }

    @Test fun noStairsSavedAreTheTypicalOnesUnmeasured() {
        val fresh = open()
        assertEquals(Stairs.TYPICAL, fresh.stairs)
        assertFalse(fresh.stairsTyped)
    }

    @Test fun validStairsAreSavedAndMeasured() {
        val stairs = Stairs(72f, 195f, 17f, 28f, turn = true)
        open().stairs = stairs
        assertEquals(stairs, open().stairs)
        assertTrue(open().stairsTyped)
    }
}

/** Just enough of a preferences file for [Prefs], kept in a map. */
private class MemoryPreferences : SharedPreferences {
    private val values = mutableMapOf<String, Any?>()

    override fun getAll(): MutableMap<String, *> = values.toMutableMap()
    override fun getString(key: String, defValue: String?): String? = values[key] as? String ?: defValue
    @Suppress("UNCHECKED_CAST")
    override fun getStringSet(key: String, defValues: MutableSet<String>?): MutableSet<String>? =
        values[key] as? MutableSet<String> ?: defValues
    override fun getInt(key: String, defValue: Int): Int = values[key] as? Int ?: defValue
    override fun getLong(key: String, defValue: Long): Long = values[key] as? Long ?: defValue
    override fun getFloat(key: String, defValue: Float): Float = values[key] as? Float ?: defValue
    override fun getBoolean(key: String, defValue: Boolean): Boolean = values[key] as? Boolean ?: defValue
    override fun contains(key: String): Boolean = values.containsKey(key)
    override fun edit(): SharedPreferences.Editor = Editor()
    override fun registerOnSharedPreferenceChangeListener(listener: SharedPreferences.OnSharedPreferenceChangeListener?) = Unit
    override fun unregisterOnSharedPreferenceChangeListener(listener: SharedPreferences.OnSharedPreferenceChangeListener?) = Unit

    private inner class Editor : SharedPreferences.Editor {
        private val pending = mutableListOf<() -> Unit>()
        private fun put(key: String, value: Any?): SharedPreferences.Editor {
            pending += { if (value == null) values.remove(key) else values[key] = value }
            return this
        }
        override fun putString(key: String, value: String?) = put(key, value)
        override fun putStringSet(key: String, value: MutableSet<String>?) = put(key, value)
        override fun putInt(key: String, value: Int) = put(key, value)
        override fun putLong(key: String, value: Long) = put(key, value)
        override fun putFloat(key: String, value: Float) = put(key, value)
        override fun putBoolean(key: String, value: Boolean) = put(key, value)
        override fun remove(key: String) = put(key, null)
        override fun clear(): SharedPreferences.Editor { pending += { values.clear() }; return this }
        override fun commit(): Boolean { apply(); return true }
        override fun apply() { pending.forEach { it() }; pending.clear() }
    }
}
