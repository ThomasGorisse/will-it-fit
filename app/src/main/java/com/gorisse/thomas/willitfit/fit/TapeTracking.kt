package com.gorisse.thomas.willitfit.fit

/** How well the AR session holds something this frame: the camera, or a point set with the tape. */
enum class TapeTracking { TRACKING, PAUSED, STOPPED }

/** What the tape does this frame with what it holds. */
data class TapeDecision(
    /** What it holds belongs to a session that is gone: forget it, without touching it. */
    val forget: Boolean,
    /** The measured length can be handed on. */
    val canApply: Boolean,
)

/**
 * The tape's points, aim and pending touch belong to the AR session they were taken in ([heldIn]).
 * Once the session on screen ([current]) is another one, or none, they are of no use and must not
 * be asked anything: the session that made them is closed.
 *
 * A length is handed on only while the camera and both points are tracked. A paused point keeps
 * its last known place, which can be far off: the marks stay, the length waits.
 */
fun tapeDecision(heldIn: Any?, current: Any?, camera: TapeTracking, points: List<TapeTracking>): TapeDecision {
    val forget = heldIn !== current
    return TapeDecision(
        forget = forget,
        canApply = !forget && current != null && camera == TapeTracking.TRACKING &&
            points.size == 2 && points.all { it == TapeTracking.TRACKING },
    )
}
