package com.gorisse.thomas.willitfit.data

import com.gorisse.thomas.willitfit.fit.Boot
import com.gorisse.thomas.willitfit.fit.Dimensions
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

/** The first element is a complete link. Older activities saved exact measurements separately. */
internal fun restoreEditorState(state: List<String>): SharedCheck? {
    val check = SharedCheck.parse(state.firstOrNull()) ?: return null
    val sizes = state.getOrNull(1) ?: return check
    return check.restoreLegacySizes(sizes)
}

private fun SharedCheck.spaceSizes(): List<Float>? = when (space) {
    Space.DOOR -> door?.let { listOf(it.widthCm, it.heightCm) }
    Space.BOOT -> boot?.let {
        listOf(it.openingWidthCm, it.openingHeightCm, it.lengthCm, it.widthCm, it.heightCm) + listOfNotNull(it.seatsDownLengthCm)
    }
    Space.HALL -> hall?.let { listOf(it.widthCm, it.turnWidthCm, it.ceilingCm) }
    Space.LIFT -> lift?.let { listOf(it.doorWidthCm, it.doorHeightCm, it.cabinWidthCm, it.cabinDepthCm, it.cabinHeightCm) }
    Space.STAIRS -> stairs?.let { listOf(it.widthCm, it.headroomCm, it.riseCm, it.goingCm) }
    null -> null
}

/** An older record must match this passage at link precision or at the original tenth of a cm. */
private fun SharedCheck.restoreLegacySizes(sizes: String): SharedCheck {
    val stored = spaceSizes() ?: return this
    val cm = sizes.split(';').map { it.toFloatOrNull() ?: return this }
    if (cm.size != stored.size || cm.any { it !in Dimensions.RANGE_CM }) return this

    val exact = when (space) {
        Space.DOOR -> copy(door = Door(cm[0], cm[1]))
        Space.BOOT -> copy(boot = Boot(cm[0], cm[1], cm[2], cm[3], cm[4], cm.getOrNull(5)))
        Space.HALL -> copy(hall = Hall(cm[0], cm[1], cm[2]))
        Space.LIFT -> copy(lift = Lift(cm[0], cm[1], cm[2], cm[3], cm[4]))
        Space.STAIRS -> {
            val flight = Stairs(cm[0], cm[1], cm[2], cm[3], stairs?.turn ?: return this)
            if (!flight.isValid) return this
            copy(stairs = flight)
        }
        null -> return this
    }
    fun SharedCheck.roundedFields() = query().split('&').filterNot { it.startsWith("exact=") }
    val matchesTenths = cm.indices.all { (cm[it] * 10f).roundToInt() / 10f == stored[it] }
    return if (matchesTenths || exact.roundedFields() == roundedFields()) exact else this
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
