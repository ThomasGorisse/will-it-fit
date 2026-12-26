package com.gorisse.thomas.willitfit.data

import androidx.compose.runtime.MutableFloatState
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.gorisse.thomas.willitfit.fit.DimensionSource
import com.gorisse.thomas.willitfit.fit.Dimensions

/** The standing size lives in Prefs. The name and legs follow this selection across screens. */
internal class CurrentObject(
    private val prefs: Prefs,
    private val name: MutableState<String?> = mutableStateOf(null),
    legsOff: MutableFloatState = mutableFloatStateOf(0f),
    legsTyped: MutableState<Boolean> = mutableStateOf(false),
) {
    var dims by mutableStateOf(prefs.dimensions)
        private set
    var legsOffCm by legsOff
        private set
    var legsTyped by legsTyped
        private set

    fun thing(defaultName: String) = Thing(name.value ?: defaultName, dims, legsOffCm, !legsTyped)

    fun select(dims: Dimensions) = select(Thing("", dims))

    // Two objects with exactly the same sides can have different names and legs.
    fun select(thing: Thing) {
        dims = thing.dims
        if (dims.isValid) prefs.dimensions = dims
        name.value = thing.name.ifEmpty { null }
        legsOffCm = thing.legs?.cm ?: 0f
        legsTyped = thing.legs?.guessed == false
    }

    fun setLegs(cm: Float, typed: Boolean) {
        // Accepting the removal confirms the standing size even when the leg height is a guess.
        if (cm > 0f && dims.source == DimensionSource.PRESET) edit(dims.copy(source = DimensionSource.TYPED))
        legsOffCm = cm
        legsTyped = typed
    }

    fun edit(whole: Dimensions) {
        // Confirming a catalogue side marks it typed even when only the spelling changed.
        if (whole != dims.copy(source = DimensionSource.TYPED)) return select(whole)
        dims = whole
        prefs.dimensions = whole
    }

    fun rename(old: String, new: String) {
        if (name.value == old) name.value = MyThings.cleanName(new)
    }

    fun add(things: List<Thing>, thing: Thing): List<Thing> {
        val updated = MyThings.add(things, thing)
        if (updated.size == things.size) return things
        prefs.myThings = updated
        // The saved copy has exact typed sizes, including when it started as a preset.
        select(updated.last())
        return updated
    }
}
