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
import androidx.compose.material.icons.outlined.Cancel
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp

/**
 * The primary button (component 3): a 52 dp pill in the accent, the label in `Card` 16 sp/600.
 * One per screen. Disabled reads as a quiet stone pill with a hairline, never a washed-out teal.
 * [overMedia] uses the existing night pair over the camera in either app theme.
 */
@Composable
fun StudioPrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    icon: ImageVector? = null,
    minHeight: Dp = StudioTokens.Component.PrimaryButtonHeight,
    overMedia: Boolean = false,
) {
    val c = StudioTheme.colors
    StudioButton(
        text = text, onClick = onClick, modifier = modifier, enabled = enabled, icon = icon, minHeight = minHeight,
        colors = ButtonDefaults.buttonColors(
            containerColor = if (overMedia) WifPalette.Dark.accent else c.accent,
            contentColor = if (overMedia) WifPalette.Dark.onAccent else c.onAccent,
            disabledContainerColor = c.disabledContainer, disabledContentColor = c.disabledContent,
        ),
        border = if (enabled) null else c.hairline,
    )
}

/**
 * A secondary action: `surfaceHigh`, a contrasting neutral edge and text. Same pill, same height.
 * [compact] is the same button sized for a list row's trailing slot (My home's Edit / Measure), so the row keeps
 * its height and its text its width; the touch target stays 48 dp (Material's minimum interactive size).
 */
@Composable
fun StudioSecondaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    icon: ImageVector? = null,
    minHeight: Dp = StudioTokens.Component.PrimaryButtonHeight,
    compact: Boolean = false,
) {
    val c = StudioTheme.colors
    StudioButton(
        text = text, onClick = onClick, modifier = modifier, enabled = enabled, icon = icon,
        minHeight = if (compact) 36.dp else minHeight,
        contentPadding = if (compact) PaddingValues(horizontal = 10.dp, vertical = 6.dp) else StudioButtonPadding,
        textStyle = if (compact) StudioTokens.Type.Label else StudioTokens.Type.Card,
        colors = ButtonDefaults.buttonColors(
            containerColor = c.surfaceHigh, contentColor = c.text,
            disabledContainerColor = c.disabledContainer, disabledContentColor = c.disabledContent,
        ),
        border = if (enabled) c.controlBorder else c.hairline,
    )
}

/** A warning has its own shape as well as a neutral ink; it is never a green success check. */
internal fun fitVerdictIcon(fits: Boolean, tight: Boolean): ImageVector = when {
    !fits -> androidx.compose.material.icons.Icons.Outlined.Cancel
    tight -> androidx.compose.material.icons.Icons.Outlined.WarningAmber
    else -> androidx.compose.material.icons.Icons.Outlined.CheckCircle
}

private val StudioButtonPadding = PaddingValues(horizontal = StudioTokens.Component.PrimaryButtonPaddingH, vertical = 12.dp)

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
    contentPadding: PaddingValues = StudioButtonPadding,
    textStyle: TextStyle = StudioTokens.Type.Card,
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
        contentPadding = contentPadding,
    ) {
        ButtonContent(text, icon, textStyle)
    }
}

@Composable
private fun RowScope.ButtonContent(text: String, icon: ImageVector?, style: TextStyle) {
    if (icon != null) {
        Icon(icon, null, Modifier.size(StudioTokens.Component.PrimaryButtonIconSize))
        Spacer(Modifier.width(StudioTokens.Space.Sm))
    }
    Text(text, style = style, textAlign = TextAlign.Center)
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
fun SceneIconButton(
    onClick: () -> Unit,
    icon: ImageVector,
    label: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val c = StudioTheme.colors
    Surface(
        onClick = onClick,
        // Keep disabled Share looking unchanged for the 80–150 ms until the 3D frame lands.
        enabled = enabled,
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

/** Choice cards share the same opaque inverse pair as segments and checked controls. */
@Composable
fun studioSelectionCardColors(selected: Boolean, unselectedContainer: Color = StudioTheme.colors.surface): androidx.compose.material3.CardColors {
    val c = StudioTheme.colors
    return androidx.compose.material3.CardDefaults.cardColors(
        containerColor = if (selected) c.inverseSurface else unselectedContainer,
        contentColor = if (selected) c.inverseOnSurface else c.text,
    )
}

/** The active segment uses the inverse pair; label layout and the native indicator stay intact. */
@Composable
fun studioSegmentedColors(): androidx.compose.material3.SegmentedButtonColors {
    val c = StudioTheme.colors
    return androidx.compose.material3.SegmentedButtonDefaults.colors(
        activeContainerColor = c.navActivePill,
        activeContentColor = c.inverseOnSurface,
        activeBorderColor = c.inverseSurface,
        inactiveContainerColor = c.surface,
        inactiveContentColor = c.textSecondary,
        inactiveBorderColor = c.border,
    )
}

/** Checked track / thumb use the same pair; the unchecked control keeps a visible neutral edge. */
@Composable
fun studioSwitchColors(): androidx.compose.material3.SwitchColors {
    val c = StudioTheme.colors
    return androidx.compose.material3.SwitchDefaults.colors(
        checkedTrackColor = c.inverseSurface,
        checkedBorderColor = c.inverseSurface,
        checkedThumbColor = c.inverseOnSurface,
        checkedIconColor = c.inverseSurface,
        uncheckedTrackColor = c.surfaceHigh,
        uncheckedBorderColor = c.textSecondary,
        uncheckedThumbColor = c.textSecondary,
        uncheckedIconColor = c.surfaceHigh,
    )
}

/** A radio inside a selected choice card is ink on inverse, rather than a second brand accent. */
@Composable
fun studioRadioColors(): androidx.compose.material3.RadioButtonColors {
    val c = StudioTheme.colors
    return androidx.compose.material3.RadioButtonDefaults.colors(
        selectedColor = c.inverseOnSurface,
        unselectedColor = c.textSecondary,
    )
}

/** Calendar dates use the studio's neutral selection pair, like the other secondary choices. */
@Composable
internal fun StudioCalendarTheme(content: @Composable () -> Unit) {
    val scheme = androidx.compose.material3.MaterialTheme.colorScheme
    androidx.compose.material3.MaterialTheme(
        colorScheme = scheme.copy(
            primary = scheme.onSurface, onPrimary = scheme.surface,
            primaryContainer = scheme.surfaceContainerHigh, onPrimaryContainer = scheme.onSurface,
        ),
        content = content,
    )
}
