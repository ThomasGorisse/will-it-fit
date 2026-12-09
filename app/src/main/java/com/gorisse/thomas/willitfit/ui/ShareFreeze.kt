package com.gorisse.thomas.willitfit.ui

import com.gorisse.thomas.willitfit.fit.SharedCheck

/** Both recomposed inputs and live editor fields must still describe the check clicked. */
internal fun isShareCurrent(
    clicked: SharedCheck,
    current: SharedCheck,
    live: SharedCheck,
    fieldsValid: Boolean,
): Boolean = fieldsValid && clicked == current && clicked == live
