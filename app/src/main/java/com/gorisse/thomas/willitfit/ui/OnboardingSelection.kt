package com.gorisse.thomas.willitfit.ui

import com.gorisse.thomas.willitfit.fit.Preset

/** Null selects the explicit “Other” object card; object cards are single-select. */
internal fun canContinueOnboarding(step: Int, preset: String?, spaces: Set<String>): Boolean =
    if (step == 1) preset == null || Preset.entries.any { it.id == preset } else spaces.isNotEmpty()
