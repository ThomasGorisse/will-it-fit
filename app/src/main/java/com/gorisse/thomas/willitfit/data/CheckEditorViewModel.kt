package com.gorisse.thomas.willitfit.data

import android.content.SharedPreferences
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import com.gorisse.thomas.willitfit.fit.Door
import com.gorisse.thomas.willitfit.fit.SharedCheck
import com.gorisse.thomas.willitfit.fit.TapeSet
import com.gorisse.thomas.willitfit.fit.TapeTarget
import com.gorisse.thomas.willitfit.fit.standing
import com.gorisse.thomas.willitfit.fit.withTape

/** Owns the space being edited by both the keyboard and the AR tape. */
internal class CheckEditorViewModel(
    private val home: Prefs,
    private val workingFile: SharedPreferences,
    private val state: SavedStateHandle,
) : ViewModel() {
    private val working = Prefs(workingFile, workingFile)
    var shared by mutableStateOf(state.get<ArrayList<String>>("shared")?.let(::restoreEditorState)?.let { check ->
        // Public links omit the catalogue ID for modified dimensions. Restore the private draft
        // (including its unresolved fields) when it still describes this check.
        val draft = if (check.boot != null) working.boot else null
        if (draft != null && draft.copy(fallback = emptySet()) == check.boot?.copy(fallback = emptySet()))
            check.copy(boot = draft, bootPresetId = working.bootCarId)
        else check
    })
        private set
    val spacePrefs get() = if (shared == null) home else working
    // The example door follows the current unit, even if the editor survives a locale change.
    private var editedDoor by mutableStateOf<Door?>(null)
    val door get() = editedDoor ?: shared?.door ?: spacePrefs.door

    fun open(check: SharedCheck, current: CurrentObject = CurrentObject(home)) {
        val space = check.takeIf { it.space != null }
        // A linked passage has its own leg controls. An object alone becomes the personal selection.
        current.select(if (space == null) check.dims else check.dims.standing())
        if (space != null) home.openWorkingCopy(workingFile, space)
        updateShared(space)
        editedDoor = null
    }

    fun close() {
        updateShared(null)
        editedDoor = null
    }

    fun updateShared(check: SharedCheck?) {
        shared = check
        state["shared"] = check?.let { arrayListOf(it.query()) }
    }

    fun editDoor(value: Door) {
        editedDoor = value
        updateShared(spacePrefs.editDoor(shared, value))
    }

    fun tapeSpace(set: TapeSet, target: TapeTarget, cm: Float) {
        if (set == TapeSet.DOOR) editDoor(door.withTape(target, cm))
        else updateShared(spacePrefs.takeTape(shared, set, target, cm))
    }
}
