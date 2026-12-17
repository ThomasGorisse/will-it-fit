package com.gorisse.thomas.willitfit.data

import com.gorisse.thomas.willitfit.fit.Boot
import com.gorisse.thomas.willitfit.fit.Door
import com.gorisse.thomas.willitfit.fit.Hall
import com.gorisse.thomas.willitfit.fit.Lift
import com.gorisse.thomas.willitfit.fit.SharedCheck
import com.gorisse.thomas.willitfit.fit.Space
import com.gorisse.thomas.willitfit.fit.Stairs
import com.gorisse.thomas.willitfit.fit.TapeSet
import com.gorisse.thomas.willitfit.fit.TapeTarget
import com.gorisse.thomas.willitfit.fit.withTape
import kotlin.math.roundToInt

/**
 * A shared check on screen is one working copy: it starts as the link's sizes and takes every
 * change after that, typed or taped, in the order they come. Nothing goes back to the link.
 *
 * [query] names the copy across a recreation of the activity, [edited] is the same copy in
 * memory. [edited] counts only while it is the check [query] names: once the person leaves the
 * check, or opens another, it is no longer shown. Links retain three decimal places. The
 * [exact] ([exactSizes]) sidecar remains alongside the query in saved activity state.
 */
fun shownCheck(query: String?, edited: SharedCheck?, exact: String? = null): SharedCheck? =
    edited?.takeIf { query != null && it.query() == query } ?: SharedCheck.parse(query)?.withExactSizes(exact)

/** Save the current opening and its exact values together, replacing both on the next intent. */
internal fun SharedCheck.editorState() = listOf(query())

internal fun restoreEditorState(state: List<String>): SharedCheck? =
    shownCheck(state.firstOrNull(), null, state.getOrNull(1))

/** The sizes of the space the check brought, at full precision, to save next to its query. */
fun SharedCheck.exactSizes(): String? = when (space) {
    Space.DOOR -> door?.let { listOf(it.widthCm, it.heightCm) }
    Space.BOOT -> boot?.let {
        listOf(it.openingWidthCm, it.openingHeightCm, it.lengthCm, it.widthCm, it.heightCm) + listOfNotNull(it.seatsDownLengthCm)
    }
    Space.HALL -> hall?.let { listOf(it.widthCm, it.turnWidthCm, it.ceilingCm) }
    Space.LIFT -> lift?.let { listOf(it.doorWidthCm, it.doorHeightCm, it.cabinWidthCm, it.cabinDepthCm, it.cabinHeightCm) }
    Space.STAIRS -> stairs?.let { listOf(it.widthCm, it.headroomCm, it.riseCm, it.goingCm) }
    null -> null
}?.joinToString(";") { it.toString() }

/**
 * This check with its space at the precision of [sizes]. Only sizes that are this check's own
 * are taken: they must be valid and serialize to the same link, or to the previous version
 * of that link (centimetres rounded to the tenth).
 */
fun SharedCheck.withExactSizes(sizes: String?): SharedCheck {
    val v = sizes?.split(';')?.map { it.toFloatOrNull() ?: return this } ?: return this
    val exact = when (space) {
        Space.DOOR -> if (door != null && v.size == 2) copy(door = Door(v[0], v[1])) else this
        Space.BOOT -> boot?.takeIf { v.size == if (it.seatsDownLengthCm != null) 6 else 5 }
            ?.let { copy(boot = Boot(v[0], v[1], v[2], v[3], v[4], v.getOrNull(5))) } ?: this
        Space.HALL -> if (hall != null && v.size == 3) copy(hall = Hall(v[0], v[1], v[2])) else this
        Space.LIFT -> if (lift != null && v.size == 5) copy(lift = Lift(v[0], v[1], v[2], v[3], v[4])) else this
        Space.STAIRS -> stairs?.takeIf { v.size == 4 }?.let { copy(stairs = Stairs(v[0], v[1], v[2], v[3], it.turn)) } ?: this
        null -> this
    }
    val valid = when (space) {
        Space.DOOR -> exact.door?.isValid
        Space.BOOT -> exact.boot?.isValid
        Space.HALL -> exact.hall?.isValid
        Space.LIFT -> exact.lift?.isValid
        Space.STAIRS -> exact.stairs?.isValid
        null -> false
    } == true
    if (!valid) return this
    // Only the space has a sidecar. Compare the old rounded sizes field by field; unrelated
    // sizes, NaN and malformed values cannot sneak in through a general distance tolerance.
    val rounded = exact.exactSizes()?.split(';')?.map { (it.toFloat() * 10f).roundToInt() }
    val stored = exactSizes()?.split(';')?.map { it.toFloat() }
    val legacy = rounded != null && stored != null && rounded.size == stored.size &&
        rounded.zip(stored).all { (tenth, cm) -> tenth / 10f == cm }
    fun SharedCheck.roundedFields() = query().split('&').filterNot { it.startsWith("exact=") }
    return exact.takeIf { it.roundedFields() == roundedFields() || legacy } ?: this
}

/**
 * The check with a space the person changed. Only the space the link brought is a copy to keep
 * up to date: the others are shown from the saved home, and are edited there. A space that
 * cannot be checked is not taken: a link would not carry it, and the check would open without
 * its space after a recreation.
 */
fun SharedCheck.edited(
    door: Door? = null, boot: Boot? = null, hall: Hall? = null, lift: Lift? = null, stairs: Stairs? = null,
): SharedCheck = copy(
    door = door?.takeIf { this.door != null && it.isValid } ?: this.door,
    boot = boot?.takeIf { this.boot != null && it.isValid } ?: this.boot,
    hall = hall?.takeIf { this.hall != null && it.isValid } ?: this.hall,
    lift = lift?.takeIf { this.lift != null && it.isValid } ?: this.lift,
    stairs = stairs?.takeIf { this.stairs != null && it.isValid } ?: this.stairs,
)

/** Store only in the active editor: a received check has its own private space store. */
internal fun CheckStore.editDoor(shown: SharedCheck?, value: Door): SharedCheck? {
    if (value.isValid) door = value
    return shown?.edited(door = value)
}

/** The hallway field callback, shared by the editor and its keyboard-to-tape regression test. */
internal fun CheckStore.editHallField(
    current: Hall, index: Int, cm: Float, shown: SharedCheck?, onSharedEdit: (SharedCheck) -> Unit,
): Hall {
    val updated = current.withTape(TapeTarget.HALL[index], cm)
    hall = updated
    shown?.edited(hall = updated)?.let(onSharedEdit)
    return updated
}

/**
 * A length from the tape, for the boot, hallway, lift or stairs: it lands on the space as it is
 * on screen, [shown]'s copy when a shared check brought that space, the saved one otherwise. So
 * it comes on top of what was typed before it, never on the link as it first opened.
 *
 * The saved home takes it as it takes a typed size: the space as edited is saved, stairs only
 * when they can be checked. Returns the check to go on showing. The door and the object are the
 * screen's own state and are not handled here.
 */
fun CheckStore.takeTape(shown: SharedCheck?, set: TapeSet, target: TapeTarget, cm: Float): SharedCheck? = when (set) {
    TapeSet.BOOT -> {
        setBootField(target, cm, shown?.boot ?: boot, measuredByAr = true)
        shown?.edited(boot = boot)
    }
    TapeSet.HALL -> (shown?.hall ?: hall).withTape(target, cm).let { hall = it; shown?.edited(hall = it) }
    TapeSet.LIFT -> shown?.lift?.withTape(target, cm)?.let { lift = it; shown.edited(lift = it) }
        ?: run { setLiftField(target, cm); shown }
    TapeSet.STAIRS -> (shown?.stairs ?: stairs).withTape(target, cm).let {
        if (it.isValid) stairs = it
        shown?.edited(stairs = it)
    }
    TapeSet.DOOR, TapeSet.OBJECT -> shown
}
