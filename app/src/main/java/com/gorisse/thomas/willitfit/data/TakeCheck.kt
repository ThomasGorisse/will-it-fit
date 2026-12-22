package com.gorisse.thomas.willitfit.data

import com.gorisse.thomas.willitfit.fit.Boot
import com.gorisse.thomas.willitfit.fit.Dimensions
import com.gorisse.thomas.willitfit.fit.Door
import com.gorisse.thomas.willitfit.fit.Hall
import com.gorisse.thomas.willitfit.fit.Stairs
import com.gorisse.thomas.willitfit.fit.Lift
import com.gorisse.thomas.willitfit.fit.SharedCheck
import com.gorisse.thomas.willitfit.fit.TapeTarget
import com.gorisse.thomas.willitfit.fit.standing
import com.gorisse.thomas.willitfit.fit.withTape
import com.gorisse.thomas.willitfit.fit.Space

/** What opening a check sees: the object, the saved spaces, and which space is open. */
interface CheckStore {
    var dimensions: Dimensions
    var door: Door
    var boot: Boot
    fun setBootField(target: TapeTarget, cm: Float, base: Boot = boot, measuredByAr: Boolean = false) {
        boot = base.withTape(target, cm)
    }
    var hall: Hall
    var stairs: Stairs
    var stairsSelected: Boolean
    var lift: Lift
    fun setLiftField(target: TapeTarget, cm: Float) { lift = lift.withTape(target, cm) }
    var liftSelected: Boolean
    var carBoot: Boolean
    var hallway: Boolean
}

/**
 * Opens a check: its object becomes the one on screen, and the space it was checked against is
 * the one open. The sender's door, boot, hallway, lift or stairs is only shown, from the check itself:
 * the home the person saved stays theirs until they edit it.
 */
fun CheckStore.takeCheck(check: SharedCheck) {
    dimensions = check.dims.standing()
    if (check.space != null) stairsSelected = check.space == Space.STAIRS
    when (check.space) {
        Space.DOOR -> { liftSelected = false; carBoot = false; hallway = false }
        Space.BOOT -> { liftSelected = false; carBoot = true; hallway = false }
        Space.STAIRS -> { liftSelected = false; carBoot = false; hallway = false }
        Space.LIFT -> liftSelected = true
        Space.HALL -> { liftSelected = false; hallway = true }
        null -> Unit
    }
}
