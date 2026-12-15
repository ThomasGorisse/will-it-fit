package com.gorisse.thomas.willitfit

import android.content.pm.ActivityInfo
import android.content.res.Configuration

// Both camera routes put a dark veil under the clock, even in the light theme.
internal fun useLightStatusBarIcons(uiMode: Int, arCameraOpen: Boolean): Boolean =
    arCameraOpen || (uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES

// configChanges applies to the whole activity. Only the two live camera screens need to
// keep their SurfaceView and ARCore session across these changes. Leaving AR does not
// trigger a deferred recreation. uiMode already updates in place everywhere.
private const val CAMERA_CONFIG_CHANGES = ActivityInfo.CONFIG_FONT_SCALE or
    ActivityInfo.CONFIG_FONT_WEIGHT_ADJUSTMENT or
    ActivityInfo.CONFIG_DENSITY or ActivityInfo.CONFIG_SCREEN_SIZE or
    ActivityInfo.CONFIG_SMALLEST_SCREEN_SIZE or ActivityInfo.CONFIG_SCREEN_LAYOUT or
    ActivityInfo.CONFIG_LOCALE or ActivityInfo.CONFIG_LAYOUT_DIRECTION or
    ActivityInfo.CONFIG_KEYBOARD or ActivityInfo.CONFIG_KEYBOARD_HIDDEN

internal fun shouldRecreateHost(changes: Int, arCameraOpen: Boolean): Boolean =
    !arCameraOpen && changes and CAMERA_CONFIG_CHANGES != 0
