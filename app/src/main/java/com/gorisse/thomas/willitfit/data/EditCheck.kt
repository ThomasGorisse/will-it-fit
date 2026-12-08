package com.gorisse.thomas.willitfit.data

import com.gorisse.thomas.willitfit.fit.Boot
import com.gorisse.thomas.willitfit.fit.Door
import com.gorisse.thomas.willitfit.fit.Hall
import com.gorisse.thomas.willitfit.fit.Lift
import com.gorisse.thomas.willitfit.fit.SharedCheck
import com.gorisse.thomas.willitfit.fit.Stairs
import com.gorisse.thomas.willitfit.fit.TapeSet
import com.gorisse.thomas.willitfit.fit.TapeTarget
import com.gorisse.thomas.willitfit.fit.withTape

/**
 * A shared check on screen is one working copy: it starts as the link's sizes and takes every
 * change after that, typed or taped, in the order they come. Nothing goes back to the link.
 *
 * [query] is the copy as the activity saves it across a recreation, [edited] the same copy in
 * memory, with the sizes exactly as typed. [edited] counts only while it is the check [query]
 * names: once the person leaves the check, or opens another, it is no longer shown.
 */
fun shownCheck(query: String?, edited: SharedCheck?): SharedCheck? =
    edited?.takeIf { query != null && it.query() == query } ?: SharedCheck.parse(query)

/**
 * The check with a space the person changed. Only the space the link brought is a copy to keep
 * up to date: the others are shown from the saved home, and are edited there.
 */
fun SharedCheck.edited(
    door: Door? = null, boot: Boot? = null, hall: Hall? = null, lift: Lift? = null, stairs: Stairs? = null,
): SharedCheck = copy(
    door = door?.takeIf { this.door != null } ?: this.door,
    boot = boot?.takeIf { this.boot != null } ?: this.boot,
    hall = hall?.takeIf { this.hall != null } ?: this.hall,
    lift = lift?.takeIf { this.lift != null } ?: this.lift,
    stairs = stairs?.takeIf { this.stairs != null } ?: this.stairs,
)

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
    TapeSet.BOOT -> (shown?.boot ?: boot).withTape(target, cm).let { boot = it; shown?.edited(boot = it) }
    TapeSet.HALL -> (shown?.hall ?: hall).withTape(target, cm).let { hall = it; shown?.edited(hall = it) }
    TapeSet.LIFT -> (shown?.lift ?: lift).withTape(target, cm).let { lift = it; shown?.edited(lift = it) }
    TapeSet.STAIRS -> (shown?.stairs ?: stairs).withTape(target, cm).let {
        if (it.isValid) stairs = it
        shown?.edited(stairs = it)
    }
    TapeSet.DOOR, TapeSet.OBJECT -> shown
}
