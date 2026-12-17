package com.gorisse.thomas.willitfit.scene

import androidx.compose.ui.graphics.Color
import com.gorisse.thomas.willitfit.fit.BootVerdict
import com.gorisse.thomas.willitfit.fit.DoorVerdict
import com.gorisse.thomas.willitfit.fit.HallVerdict
import com.gorisse.thomas.willitfit.fit.LiftLimit
import com.gorisse.thomas.willitfit.fit.LiftVerdict
import com.gorisse.thomas.willitfit.fit.StairsVerdict

// Invalid drafts leave the last usable dimensions in storage. Keep that geometry, but
// discard its placement, rotation and miss colour until the form has an answer again.
internal fun DoorVerdict.forScene(fieldsValid: Boolean): DoorVerdict? = takeIf { fieldsValid }

internal fun HallVerdict.forScene(fieldsValid: Boolean): HallVerdict? = takeIf { fieldsValid }

internal fun StairsVerdict.forScene(fieldsValid: Boolean): StairsVerdict? = takeIf { fieldsValid }

internal fun BootVerdict.forScene(fieldsValid: Boolean): BootVerdict? =
    takeIf { fieldsValid && missing == null }

internal fun BootVerdict?.fabricColor(neutral: Color): Color =
    if (this?.fits == false) FurnitureMiss else neutral

internal fun LiftVerdict.forScene(fieldsValid: Boolean): LiftVerdict? =
    takeIf { fieldsValid && missing == null && (fits || limit != LiftLimit.ENTRY) }
