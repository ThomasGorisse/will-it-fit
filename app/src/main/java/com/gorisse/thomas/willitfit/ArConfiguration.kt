package com.gorisse.thomas.willitfit

import android.content.pm.ActivityInfo
import android.content.res.Configuration

// Both camera routes put a dark veil under the clock, even in the light theme.
internal fun useLightStatusBarIcons(uiMode: Int, arCameraOpen: Boolean): Boolean =
    arCameraOpen || (uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES

// Configuration.diff includes even small divider movements. Compose handles window
// size, orientation and theme in place. Keep the camera alive for the other changes too.
private const val RECREATE_OUTSIDE_AR = ActivityInfo.CONFIG_FONT_SCALE or
    ActivityInfo.CONFIG_FONT_WEIGHT_ADJUSTMENT or
    ActivityInfo.CONFIG_DENSITY or
    ActivityInfo.CONFIG_LOCALE or ActivityInfo.CONFIG_LAYOUT_DIRECTION or
    ActivityInfo.CONFIG_KEYBOARD or ActivityInfo.CONFIG_KEYBOARD_HIDDEN

internal fun shouldRecreateHost(changes: Int, arCameraOpen: Boolean): Boolean =
    !arCameraOpen && changes and RECREATE_OUTSIDE_AR != 0
