package com.gorisse.thomas.willitfit

import android.content.pm.ActivityInfo
import android.content.res.Configuration

// Both camera routes put a dark veil under the clock, even in the light theme.
internal fun useLightStatusBarIcons(uiMode: Int, arCameraOpen: Boolean, stageNight: Boolean? = null): Boolean =
    arCameraOpen || (stageNight ?: ((uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES))

// Configuration.diff includes even small divider movements. Compose handles window
// size, orientation, font scale and theme in place. Recreating on a scale change
// makes Android cross-fade two windows with different title and field positions.
private const val RECREATE_OUTSIDE_AR = ActivityInfo.CONFIG_FONT_WEIGHT_ADJUSTMENT or
    ActivityInfo.CONFIG_DENSITY or
    ActivityInfo.CONFIG_LOCALE or ActivityInfo.CONFIG_LAYOUT_DIRECTION or
    ActivityInfo.CONFIG_KEYBOARD or ActivityInfo.CONFIG_KEYBOARD_HIDDEN

internal fun shouldRecreateHost(changes: Int, arCameraOpen: Boolean): Boolean =
    !arCameraOpen && changes and RECREATE_OUTSIDE_AR != 0
