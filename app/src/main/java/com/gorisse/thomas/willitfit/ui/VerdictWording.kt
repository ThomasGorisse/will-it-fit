package com.gorisse.thomas.willitfit.ui

import com.gorisse.thomas.willitfit.R
import com.gorisse.thomas.willitfit.fit.BootLimit
import com.gorisse.thomas.willitfit.fit.DoorLimit
import com.gorisse.thomas.willitfit.fit.HallLimit
import com.gorisse.thomas.willitfit.fit.LiftLimit
import com.gorisse.thomas.willitfit.fit.StairsLimit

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
