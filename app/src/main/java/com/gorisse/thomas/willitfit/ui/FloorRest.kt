package com.gorisse.thomas.willitfit.ui

/**
 * Every Will It Fit object stands on the floor (#83). AutoPlacementScene takes any upward-facing
 * plane: seen in the QA video of 29/11, the washer landed on the bed Thomas sat on, half a metre
 * under the lens, where it filled the screen and read as huge. Heights are ARCore world metres:
 * [floorY] is the lowest tracked upward plane (`AutoPlacementState.floorHeight`), [cameraY] the
 * camera's (`AutoPlacementState.cameraHeight`), [placedY] the placement's.
 */
object FloorRest {
    /** A surface this far above the tracked floor is furniture: the lowest coffee table is 0.3 m. */
    const val RAISED_M = 0.25f

    /**
     * With no lower floor tracked, a phone this close above the surface is held over a bed or a
     * table: standing, it is 1.1–1.4 m over the floor.
     */
    const val CAMERA_OVER_FLOOR_M = 0.7f

    /**
     * How far the object and its marks move vertically. An explicitly kept world height wins
     * over later floor detections and anchor refinements, until an explicit move or reset.
     */
    fun drop(floorY: Float?, placedY: Float, keptY: Float? = null): Float = when {
        keptY != null -> keptY - placedY
        floorY != null && placedY - floorY > RAISED_M -> floorY - placedY
        else -> 0f
    }

    /** A committed drag, accessibility move or reset releases the surface the person kept. */
    fun keptHeight(keptY: Float?, moved: Boolean): Float? = keptY.takeUnless { moved }

    /**
     * Whether the object may stand on a bed or a table nobody can tell from the floor yet: it did
     * not drop, and the phone is close above it. The screen then asks to point at the floor.
     */
    fun looksRaised(floorY: Float?, cameraY: Float?, placedY: Float): Boolean =
        drop(floorY, placedY) == 0f && cameraY != null && cameraY - placedY in 0f..CAMERA_OVER_FLOOR_M
}
