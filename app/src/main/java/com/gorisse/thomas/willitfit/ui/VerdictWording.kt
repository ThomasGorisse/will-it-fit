package com.gorisse.thomas.willitfit.ui

import androidx.annotation.StringRes
import com.gorisse.thomas.willitfit.R
import com.gorisse.thomas.willitfit.fit.BootLimit
import com.gorisse.thomas.willitfit.fit.BootVerdict
import com.gorisse.thomas.willitfit.fit.CarryVerdict
import com.gorisse.thomas.willitfit.fit.DoorLimit
import com.gorisse.thomas.willitfit.fit.HallLimit
import com.gorisse.thomas.willitfit.fit.HallVerdict
import com.gorisse.thomas.willitfit.fit.LiftLimit
import com.gorisse.thomas.willitfit.fit.Space
import com.gorisse.thomas.willitfit.fit.StairsLimit
import com.gorisse.thomas.willitfit.fit.TapeTarget

@StringRes
internal fun verdictAnswerId(
    space: Space,
    verdict: CarryVerdict,
    missingField: TapeTarget?,
    checkEntry: Boolean,
    savedByLegs: Boolean,
): Int = when {
    missingField != null -> missingField.label()
    checkEntry -> R.string.lift_check_entry
    verdict is BootVerdict && verdict.fits && verdict.rearSeatsDown -> R.string.boot_yes_seats_down
    verdict is BootVerdict && verdict.fits && verdict.diagonal -> R.string.boot_yes_diagonal
    savedByLegs && verdict.fits && !verdict.isTight -> R.string.legs_yes
    // Stopped by ceiling or straight width, not the turn: match the headline to the reason.
    verdict is HallVerdict && !verdict.fits && verdict.limit == HallLimit.CEILING -> R.string.hall_no_ceiling
    verdict is HallVerdict && !verdict.fits && verdict.limit == HallLimit.WIDTH -> R.string.hall_no_width
    else -> answerFor(space, verdict.fits, verdict.isTight)
}

@StringRes
internal fun answerFor(space: Space, fits: Boolean, tight: Boolean): Int = when (space) {
    Space.BOOT -> if (!fits) R.string.boot_no else if (tight) R.string.boot_tight else R.string.boot_yes
    Space.STAIRS -> if (!fits) R.string.stairs_no else if (tight) R.string.stairs_tight else R.string.stairs_yes
    Space.LIFT -> if (!fits) R.string.lift_no else if (tight) R.string.lift_tight else R.string.lift_yes
    Space.HALL -> if (!fits) R.string.hall_no else if (tight) R.string.hall_tight else R.string.hall_yes
    Space.DOOR -> if (!fits) R.string.door_no else if (tight) R.string.door_tight else R.string.door_yes
}

@StringRes
internal fun Space.enterPrompt(): Int = when (this) {
    Space.DOOR -> R.string.door_enter
    Space.BOOT -> R.string.boot_enter
    Space.HALL -> R.string.hall_enter
    Space.LIFT -> R.string.lift_enter
    Space.STAIRS -> R.string.stairs_enter
}

@StringRes
internal fun Space.measurePrompt(): Int = when (this) {
    Space.BOOT -> R.string.boot_measure
    Space.HALL -> R.string.hall_measure
    Space.STAIRS -> R.string.stairs_measure
    Space.LIFT -> R.string.lift_measure
    Space.DOOR -> R.string.door_measure
}

@StringRes
internal fun LiftLimit.label(): Int = when (this) {
    LiftLimit.ENTRY -> R.string.lift_limit_entry
    LiftLimit.DOOR_WIDTH -> R.string.lift_limit_door_width
    LiftLimit.DOOR_HEIGHT -> R.string.lift_limit_door_height
    LiftLimit.CABIN_FLOOR -> R.string.lift_limit_floor
    LiftLimit.CABIN_HEIGHT -> R.string.lift_limit_height
}

@StringRes
internal fun HallLimit.label(): Int = when (this) {
    HallLimit.WIDTH -> R.string.hall_limit_width
    HallLimit.TURN -> R.string.hall_limit_turn
    HallLimit.CEILING -> R.string.hall_limit_ceiling
}

@StringRes
internal fun BootLimit.label(): Int = when (this) {
    BootLimit.OPENING_WIDTH -> R.string.boot_limit_opening_width
    BootLimit.OPENING_HEIGHT -> R.string.boot_limit_opening_height
    BootLimit.LENGTH -> R.string.boot_limit_length
    BootLimit.WIDTH -> R.string.boot_limit_width
    BootLimit.HEIGHT -> R.string.boot_limit_height
}

internal fun DoorLimit.overLabel(): Int = when (this) {
    DoorLimit.WIDTH -> R.string.door_over_width
    DoorLimit.HEIGHT -> R.string.door_over_height
}

internal fun LiftLimit.overLabel(): Int = when (this) {
    LiftLimit.DOOR_WIDTH -> R.string.lift_over_door_width
    LiftLimit.DOOR_HEIGHT -> R.string.lift_over_door_height
    LiftLimit.CABIN_FLOOR -> R.string.lift_over_floor
    LiftLimit.CABIN_HEIGHT -> R.string.lift_over_height
    LiftLimit.ENTRY -> R.string.lift_over_entry
}

internal fun StairsLimit.overLabel(): Int = when (this) {
    StairsLimit.WIDTH -> R.string.stairs_over_width
    StairsLimit.HEADROOM -> R.string.stairs_over_headroom
    StairsLimit.TURN -> R.string.stairs_over_turn
}

internal fun HallLimit.overLabel(): Int = when (this) {
    HallLimit.WIDTH -> R.string.hall_over_width
    HallLimit.TURN -> R.string.hall_over_turn
    HallLimit.CEILING -> R.string.hall_over_ceiling
}

internal fun BootLimit.overLabel(): Int = when (this) {
    BootLimit.OPENING_WIDTH -> R.string.boot_over_opening_width
    BootLimit.OPENING_HEIGHT -> R.string.boot_over_opening_height
    BootLimit.LENGTH -> R.string.boot_over_length
    BootLimit.WIDTH -> R.string.boot_over_width
    BootLimit.HEIGHT -> R.string.boot_over_height
}
