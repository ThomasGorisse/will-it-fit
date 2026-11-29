package com.gorisse.thomas.willitfit.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * What the AR screens draw over the camera. The picture can be a white wall in sunlight or a dark
 * garage whatever the app's theme, so the overlay never takes the theme's colours: white on a
 * graphite scrim, readable on any frame, light or dark mode.
 */
object ArOverlay {
    /** Behind a button that works. */
    val Scrim = Palette2026.DeepGraphite.copy(alpha = 0.72f)
    /** Behind one that does not work yet: still a disc on a white wall, visibly lighter. */
    val ScrimDisabled = Palette2026.DeepGraphite.copy(alpha = 0.38f)
    /** Behind a title, a hint or a dimension tag. */
    val Label = Palette2026.DeepGraphite.copy(alpha = 0.80f)
    /** Behind a card with buttons. */
    val Card = Palette2026.DeepGraphite.copy(alpha = 0.90f)
    val Content = Color.White
    val ContentDisabled = Color.White.copy(alpha = 0.42f)
    /** The hairline that lifts an enabled button off a dark frame; a disabled one has none. */
    val Rim = BorderStroke(1.dp, Color.White.copy(alpha = 0.30f))
}

/** A round icon button over the camera: [ArOverlay.Scrim] when enabled, a fainter disc when not. */
@Composable
fun OverlayIconButton(
    onClick: () -> Unit,
    icon: ImageVector,
    label: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    size: Dp = 56.dp,
) {
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = CircleShape,
        color = if (enabled) ArOverlay.Scrim else ArOverlay.ScrimDisabled,
        contentColor = if (enabled) ArOverlay.Content else ArOverlay.ContentDisabled,
        border = if (enabled) ArOverlay.Rim else null,
        modifier = modifier.size(size),
    ) {
        Box(contentAlignment = Alignment.Center) { Icon(icon, label) }
    }
}

/**
 * The camera-app shutter, 76 dp: a white disc in a white ring, on a graphite disc so the ring
 * still shows against a white wall. Disabled, ring and disc fade over the fainter scrim. [icon], if
 * any, sits in the disc in graphite.
 */
@Composable
fun OverlayShutter(enabled: Boolean, label: String, onClick: () -> Unit, icon: ImageVector? = null) {
    val white = if (enabled) Color.White else Color.White.copy(alpha = 0.40f)
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = CircleShape,
        color = if (enabled) ArOverlay.Scrim else ArOverlay.ScrimDisabled,
        border = BorderStroke(4.dp, white),
        modifier = Modifier.size(76.dp).semantics { contentDescription = label },
    ) {
        Box(Modifier.padding(9.dp)) {
            Surface(shape = CircleShape, color = white, modifier = Modifier.fillMaxSize()) {
                if (icon != null) Box(contentAlignment = Alignment.Center) {
                    Icon(icon, null, tint = Palette2026.DeepGraphite, modifier = Modifier.size(32.dp))
                }
            }
        }
    }
}
