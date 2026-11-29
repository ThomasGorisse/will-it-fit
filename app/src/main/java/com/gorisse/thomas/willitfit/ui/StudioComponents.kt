package com.gorisse.thomas.willitfit.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * The primary button (component 3): a 52 dp pill in the accent, the label in `Card` 16 sp/600.
 * One per screen. Disabled reads as a quiet stone pill with a hairline, never a washed-out teal.
 * [containerColor]/[contentColor] let the AR overlay use the night accent over the camera.
 */
@Composable
fun StudioPrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    icon: ImageVector? = null,
    minHeight: Dp = StudioTokens.Component.PrimaryButtonHeight,
    containerColor: Color = StudioTheme.colors.accent,
    contentColor: Color = StudioTheme.colors.onAccent,
) {
    val c = StudioTheme.colors
    StudioButton(
        text = text, onClick = onClick, modifier = modifier, enabled = enabled, icon = icon, minHeight = minHeight,
        colors = ButtonDefaults.buttonColors(
            containerColor = containerColor, contentColor = contentColor,
            disabledContainerColor = c.disabledContainer, disabledContentColor = c.disabledContent,
        ),
        border = if (enabled) null else c.hairline,
    )
}

/** A secondary action: `surfaceHigh`, a 1 dp hairline, the text colour. Same pill, same height. */
@Composable
fun StudioSecondaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    icon: ImageVector? = null,
    minHeight: Dp = StudioTokens.Component.PrimaryButtonHeight,
) {
    val c = StudioTheme.colors
    StudioButton(
        text = text, onClick = onClick, modifier = modifier, enabled = enabled, icon = icon, minHeight = minHeight,
        colors = ButtonDefaults.buttonColors(
            containerColor = c.surfaceHigh, contentColor = c.text,
            disabledContainerColor = c.disabledContainer, disabledContentColor = c.disabledContent,
        ),
        border = c.hairline,
    )
}

@Composable
private fun StudioButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier,
    enabled: Boolean,
    icon: ImageVector?,
    minHeight: Dp,
    colors: androidx.compose.material3.ButtonColors,
    border: BorderStroke?,
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        // A minimum, not a height: a label on two lines (large text) still fits.
        modifier = modifier.heightIn(min = minHeight),
        shape = StudioTokens.Shape.Pill,
        colors = colors,
        border = border,
        elevation = null,
        contentPadding = PaddingValues(horizontal = StudioTokens.Component.PrimaryButtonPaddingH, vertical = 12.dp),
    ) {
        ButtonContent(text, icon)
    }
}

@Composable
private fun RowScope.ButtonContent(text: String, icon: ImageVector?) {
    if (icon != null) {
        Icon(icon, null, Modifier.size(StudioTokens.Component.PrimaryButtonIconSize))
        Spacer(Modifier.width(StudioTokens.Space.Sm))
    }
    Text(text, style = StudioTokens.Type.Card, textAlign = TextAlign.Center)
}

/** The sheet's grab handle (component 5): 36 × 4 dp, a pill in the hairline colour, 10 dp from the top. */
@Composable
fun SheetHandle(modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth().padding(top = StudioTokens.Component.SheetHandleTopMargin), contentAlignment = Alignment.Center) {
        Box(
            Modifier
                .size(StudioTokens.Component.SheetHandleWidth, StudioTokens.Component.SheetHandleHeight)
                .background(StudioTheme.colors.border, StudioTokens.Shape.Pill),
        )
    }
}

/**
 * The modal sheet's surface (component 5): opaque `surface`, 28 dp top corners, a 1 dp hairline on
 * its edge and the modal elevation. [shape] lets a side pane round its start corners instead.
 */
@Composable
fun StudioSheet(
    modifier: Modifier = Modifier,
    shape: Shape = StudioTokens.Shape.top(StudioTokens.Component.SheetRadius),
    content: @Composable () -> Unit,
) {
    val c = StudioTheme.colors
    Surface(
        modifier = modifier,
        color = c.surface,
        contentColor = c.text,
        shape = shape,
        border = c.hairline,
        shadowElevation = StudioTokens.Elevation.Modal,
        content = content,
    )
}

/** Start corners only, for the pane a wide window docks on its end edge. */
val SidePaneShape = RoundedCornerShape(topStart = StudioTokens.Radius.Lg, bottomStart = StudioTokens.Radius.Lg)

/**
 * A round 48 dp button over a 3D stage (door, boot, hallway, lift): the opaque `surface` with a
 * hairline and the floating elevation, so it stands off a beige or a dark wall alike.
 */
@Composable
fun SceneIconButton(onClick: () -> Unit, icon: ImageVector, label: String, modifier: Modifier = Modifier) {
    val c = StudioTheme.colors
    Surface(
        onClick = onClick,
        shape = androidx.compose.foundation.shape.CircleShape,
        color = c.surface,
        contentColor = c.text,
        border = c.hairline,
        shadowElevation = StudioTokens.Elevation.Floating,
        modifier = modifier.size(StudioTokens.Space.TouchMin),
    ) {
        Box(contentAlignment = Alignment.Center) { Icon(icon, label) }
    }
}

/** The active tab of a segmented row: the accent at 16 % with its label in `accentOnBg` (component 1's grammar). */
@Composable
fun studioSegmentedColors(): androidx.compose.material3.SegmentedButtonColors {
    val c = StudioTheme.colors
    return androidx.compose.material3.SegmentedButtonDefaults.colors(
        activeContainerColor = c.navActivePill.compositeOver(c.surface),
        activeContentColor = c.accentOnBg,
        activeBorderColor = c.accent,
        inactiveContainerColor = c.surface,
        inactiveContentColor = c.textSecondary,
        inactiveBorderColor = c.border,
    )
}
