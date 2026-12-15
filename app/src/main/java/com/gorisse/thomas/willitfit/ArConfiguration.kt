package com.gorisse.thomas.willitfit

import android.content.pm.ActivityInfo

// configChanges applies to the whole activity. Only the two live camera screens need to
// keep their SurfaceView and ARCore session across these changes. uiMode already updates
// in place everywhere. Display scaling can change the screen dimensions in dp as well.
private const val CAMERA_CONFIG_CHANGES = ActivityInfo.CONFIG_FONT_SCALE or
    ActivityInfo.CONFIG_DENSITY or ActivityInfo.CONFIG_SCREEN_SIZE or
    ActivityInfo.CONFIG_SMALLEST_SCREEN_SIZE or ActivityInfo.CONFIG_SCREEN_LAYOUT or
    ActivityInfo.CONFIG_LOCALE or ActivityInfo.CONFIG_LAYOUT_DIRECTION

internal fun shouldRecreateHost(changes: Int, arCameraOpen: Boolean): Boolean =
    !arCameraOpen && changes and CAMERA_CONFIG_CHANGES != 0
