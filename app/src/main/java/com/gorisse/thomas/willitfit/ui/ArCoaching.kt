package com.gorisse.thomas.willitfit.ui

import android.provider.Settings
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.withInfiniteAnimationFrameNanos
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.google.ar.core.TrackingFailureReason
import io.github.sceneview.ar.ArGuidanceCue
import io.github.sceneview.ar.ArGuidanceState
import io.github.sceneview.ar.ArTrackingHint
import io.github.sceneview.ar.R as ArR
import kotlin.math.abs

/**
 * Will It Fit's own coaching card, in place of SceneView's built-in one: same states and same
 * words (SceneView's translated strings), but the studio's smoked glass and double hairline, and
 * neutral overlay ink for waiting and the existing success role for a found surface.
 *
 * [AutoPlacementScene] runs with `coaching = false`; this reads the same [ArGuidanceState].
 */
@Composable
fun BoxScope.WifCoachingOverlay(
    guidance: ArGuidanceState,
    trackingFailure: TrackingFailureReason?,
    suppressed: Boolean,
    contentPadding: PaddingValues,
) {
    // Remove immediately on an error: an exit fade can still overlap the error card.
    if (suppressed) return
    val cue = guidance.cue
    val motion = rememberMotionEnabled()
    val card = cue != ArGuidanceCue.NONE && cue != ArGuidanceCue.SURFACE_FOUND
    // Kept through the exit fade, so the card does not go blank while it leaves.
    var shownCue by remember { mutableStateOf(ArGuidanceCue.INITIALIZING) }
    if (card) shownCue = cue
    val takesHint = shownCue == ArGuidanceCue.INITIALIZING || shownCue == ArGuidanceCue.TRACKING_LIMITED
    val text = coachText(shownCue, if (takesHint) guidance.hint else ArTrackingHint.NONE, guidance.scanLingering, trackingFailure.takeIf { takesHint })
    val chip = if (takesHint) hintLabel(guidance.hint, trackingFailure) else null
    Box(
        Modifier.matchParentSize().windowInsetsPadding(WindowInsets.safeDrawing).padding(contentPadding)
            .padding(StudioTokens.Space.Gutter),
    ) {
        AnimatedVisibility(
            visible = card,
            modifier = Modifier.align(BiasAlignment(0f, -0.1f)),
            enter = fadeIn(StudioTokens.Motion.enter(motion)) + scaleIn(StudioTokens.Motion.enter(motion), initialScale = 0.96f),
            exit = fadeOut(StudioTokens.Motion.exit(motion)),
        ) {
            Box(contentAlignment = Alignment.TopCenter) {
                OverMediaSurface(
                    modifier = Modifier.widthIn(max = 320.dp).clearAndSetSemantics {
                        contentDescription = listOfNotNull(chip, text.first, text.second).joinToString(". ")
                        liveRegion = LiveRegionMode.Polite
                    },
                    shape = StudioTokens.Shape.Md,
                    color = ArOverlay.Card,
                ) {
                    Column(
                        Modifier.padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        CoachIllustration(shownCue, motion, Modifier.size(200.dp, 112.dp))
                        Spacer(Modifier.size(StudioTokens.Space.Gutter))
                        AnimatedContent(
                            targetState = text,
                            transitionSpec = { fadeIn(StudioTokens.Motion.standard(motion)) togetherWith fadeOut(StudioTokens.Motion.fast(motion)) },
                            label = "coachText",
                        ) { (headline, detail) ->
                            Column(
                                Modifier.heightIn(min = 72.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(StudioTokens.Space.Xs, Alignment.CenterVertically),
                            ) {
                                Text(headline, style = StudioTokens.Type.Card, color = ArOverlay.Content, textAlign = TextAlign.Center, maxLines = 2)
                                Text(detail, style = StudioTokens.Type.Body, color = ArOverlay.ContentMuted, textAlign = TextAlign.Center, maxLines = 2)
                            }
                        }
                    }
                }
                // A waiting reason is information, in the overlay's neutral ink and card pair.
                if (chip != null) {
                    Text(
                        chip,
                        style = StudioTokens.Type.Label,
                        color = ArOverlay.Content,
                        modifier = Modifier.offset(y = (-12).dp).background(ArOverlay.Card, StudioTokens.Shape.Pill)
                            .padding(horizontal = 10.dp, vertical = 4.dp),
                    )
                }
            }
        }
        AnimatedVisibility(
            visible = cue == ArGuidanceCue.SURFACE_FOUND,
            modifier = Modifier.align(Alignment.Center).offset(y = 120.dp),
            enter = fadeIn(StudioTokens.Motion.fast(motion)) + scaleIn(StudioTokens.Motion.settle(motion), initialScale = 0.94f),
            exit = fadeOut(StudioTokens.Motion.fast(motion)),
        ) {
            val found = stringResource(ArR.string.sceneview_coaching_found_surface)
            OverMediaSurface(
                modifier = Modifier.heightIn(min = 40.dp).clearAndSetSemantics {
                    contentDescription = found
                    liveRegion = LiveRegionMode.Polite
                },
                shape = StudioTokens.Shape.Pill,
            ) {
                Row(
                    Modifier.align(Alignment.Center).padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(Modifier.size(20.dp).background(ArOverlay.Success, CircleShape), contentAlignment = Alignment.Center) {
                        Icon(Icons.Outlined.Check, null, tint = WifPalette.Dark.background, modifier = Modifier.size(14.dp))
                    }
                    Spacer(Modifier.width(StudioTokens.Space.Sm))
                    Text(found, style = StudioTokens.Type.Label, color = ArOverlay.Content)
                }
            }
        }
    }
}

@Composable
private fun coachText(
    cue: ArGuidanceCue,
    hint: ArTrackingHint,
    lingering: Boolean,
    failure: TrackingFailureReason?,
): Pair<String, String> {
    when (failure) {
        TrackingFailureReason.BAD_STATE -> return stringResource(ArR.string.sceneview_coaching_hint_bad_state_action) to
            stringResource(ArR.string.sceneview_coaching_hint_bad_state_detail)
        TrackingFailureReason.CAMERA_UNAVAILABLE -> return stringResource(ArR.string.sceneview_coaching_hint_camera_unavailable_action) to
            stringResource(ArR.string.sceneview_coaching_hint_camera_unavailable_detail)
        else -> Unit
    }
    val headline = stringResource(
        when (cue) {
            ArGuidanceCue.SCAN -> ArR.string.sceneview_coaching_scan_surface
            ArGuidanceCue.TRACKING_LIMITED -> ArR.string.sceneview_coaching_limited
            ArGuidanceCue.RELOCALIZING -> ArR.string.sceneview_coaching_relocalizing
            else -> ArR.string.sceneview_coaching_initializing
        },
    )
    val detail = stringResource(
        when (cue) {
            ArGuidanceCue.SCAN -> if (lingering) ArR.string.sceneview_coaching_scan_lingering_detail
            else ArR.string.sceneview_coaching_scan_surface_detail
            ArGuidanceCue.TRACKING_LIMITED -> ArR.string.sceneview_coaching_limited_detail
            ArGuidanceCue.RELOCALIZING -> ArR.string.sceneview_coaching_relocalizing_detail
            else -> ArR.string.sceneview_coaching_initializing_detail
        },
    )
    // With a reason, the fix leads and the state steps down to the secondary line.
    val action = when (hint) {
        ArTrackingHint.TOO_DARK -> stringResource(ArR.string.sceneview_coaching_hint_too_dark_action)
        ArTrackingHint.TOO_FAST -> stringResource(ArR.string.sceneview_coaching_hint_too_fast_action)
        ArTrackingHint.LOW_DETAIL -> stringResource(ArR.string.sceneview_coaching_hint_low_detail_action)
        ArTrackingHint.NONE -> null
    }
    return if (action != null) action to headline else headline to detail
}

@Composable
private fun hintLabel(hint: ArTrackingHint, failure: TrackingFailureReason?): String? = when (failure) {
    TrackingFailureReason.BAD_STATE -> stringResource(ArR.string.sceneview_coaching_hint_bad_state)
    TrackingFailureReason.CAMERA_UNAVAILABLE -> stringResource(ArR.string.sceneview_coaching_hint_camera_unavailable)
    else -> when (hint) {
        ArTrackingHint.TOO_DARK -> stringResource(ArR.string.sceneview_coaching_hint_too_dark)
        ArTrackingHint.TOO_FAST -> stringResource(ArR.string.sceneview_coaching_hint_too_fast)
        ArTrackingHint.LOW_DETAIL -> stringResource(ArR.string.sceneview_coaching_hint_low_detail)
        ArTrackingHint.NONE -> null
    }
}

/**
 * A phone sweeping over a floor drawn in perspective; the points it has passed over light up in
 * neutral overlay ink. Held still with animations off (a still pose, half the points lit).
 */
@Composable
private fun CoachIllustration(cue: ArGuidanceCue, motion: Boolean, modifier: Modifier) {
    val loops = motion && cue != ArGuidanceCue.INITIALIZING
    val phase = remember { mutableFloatStateOf(0.25f) }
    LaunchedEffect(loops) {
        if (!loops) return@LaunchedEffect
        var last = 0L
        while (true) {
            withInfiniteAnimationFrameNanos { now ->
                if (last != 0L) phase.floatValue = (phase.floatValue + (now - last) / 1_000_000f / SWEEP_MS) % 1f
                last = now
            }
        }
    }
    val dim = if (cue == ArGuidanceCue.TRACKING_LIMITED) 0.6f else 1f
    Canvas(modifier) { drawSweep(phase.floatValue, dim, lit = cue != ArGuidanceCue.INITIALIZING) }
}

private fun DrawScope.drawSweep(phase: Float, dim: Float, lit: Boolean) {
    val w = size.width
    val h = size.height
    // The floor: near edge at the bottom, far edge narrower, a little above the middle.
    val nearY = h * 0.98f
    val farY = h * 0.50f
    fun at(u: Float, v: Float): Offset {
        val y = farY + (nearY - farY) * v
        val half = (0.28f + 0.22f * v) * w
        return Offset(w / 2f + (u - 0.5f) * 2f * half, y)
    }
    val floor = Path().apply {
        val a = at(0f, 0f); val b = at(1f, 0f); val c = at(1f, 1f); val d = at(0f, 1f)
        moveTo(a.x, a.y); lineTo(b.x, b.y); lineTo(c.x, c.y); lineTo(d.x, d.y); close()
    }
    drawPath(floor, Color.White.copy(alpha = 0.06f * dim))
    drawPath(floor, Color.White.copy(alpha = 0.45f * dim), style = Stroke(1.dp.toPx()))
    // Out and back: the phone's position across the floor, 0.15..0.85.
    val t = if (phase < 0.5f) phase * 2f else (1f - phase) * 2f
    val u = 0.15f + 0.70f * t
    val reach = 0.15f + 0.70f * maxOf(t, if (phase < 0.5f) 0f else 1f)
    val cols = 7
    val rows = 4
    for (r in 0 until rows) for (c in 0 until cols) {
        val pu = (c + 0.5f) / cols
        val pv = (r + 0.5f) / rows
        val seen = lit && pu <= reach + 0.02f
        val near = abs(pu - u) < 0.12f
        val p = at(pu, pv)
        val radius = (1.6f + 1.2f * pv).dp.toPx()
        drawCircle(
            if (seen) ArOverlay.Content.copy(alpha = (if (near) 1f else 0.85f) * dim) else Color.White.copy(alpha = 0.35f * dim),
            radius, p,
        )
    }
    // The view cone from the phone down onto the floor.
    val phoneX = w * (0.5f + (u - 0.5f) * 0.8f)
    val phoneY = h * 0.08f
    val coneL = at((u - 0.12f).coerceIn(0f, 1f), 0.35f)
    val coneR = at((u + 0.12f).coerceIn(0f, 1f), 0.35f)
    val cone = Path().apply {
        moveTo(phoneX, phoneY + 44.dp.toPx() + 2.dp.toPx()); lineTo(coneR.x, coneR.y); lineTo(coneL.x, coneL.y); close()
    }
    drawPath(cone, ArOverlay.Content.copy(alpha = 0.18f * dim))
    // The phone, upright, in outline.
    val pw = 26.dp.toPx()
    val ph = 44.dp.toPx()
    drawRoundRect(
        Color.White.copy(alpha = dim),
        topLeft = Offset(phoneX - pw / 2f, phoneY),
        size = Size(pw, ph),
        cornerRadius = CornerRadius(6.dp.toPx()),
        style = Stroke(2.dp.toPx()),
    )
    drawCircle(Color.White.copy(alpha = dim), 1.5.dp.toPx(), Offset(phoneX, phoneY + 5.dp.toPx()))
}

/** Animations off in system settings, or a one-frame preview. */
@Composable
private fun rememberMotionEnabled(): Boolean {
    if (LocalInspectionMode.current) return false
    val resolver = LocalContext.current.contentResolver
    return remember(resolver) {
        runCatching { Settings.Global.getFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) != 0f }.getOrDefault(true)
    }
}

private const val SWEEP_MS = 2_800f
