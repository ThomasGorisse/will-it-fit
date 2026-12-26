package com.gorisse.thomas.willitfit.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.LocalTextSelectionColors
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Cancel
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextFieldColors
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.takeOrElse
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * The primary action uses the accent while enabled.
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
        border = if (enabled) null else c.outlineDecorative,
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
            containerColor = c.surfaceHigh, contentColor = c.textPrimary,
            disabledContainerColor = c.disabledContainer, disabledContentColor = c.disabledContent,
        ),
        border = if (enabled) c.outlineUseful else c.outlineDecorative,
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

/** Grab handle for a bottom sheet. */
@Composable
fun SheetHandle() {
    Box(Modifier.fillMaxWidth().padding(top = StudioTokens.Component.SheetHandleTopMargin), contentAlignment = Alignment.Center) {
        Box(
            Modifier
                .size(StudioTokens.Component.SheetHandleWidth, StudioTokens.Component.SheetHandleHeight)
                .background(StudioTheme.colors.borderField, StudioTokens.Shape.Pill),
        )
    }
}

/** Side panes override [shape] to round the exposed corners. */
@Composable
fun StudioSheet(
    modifier: Modifier = Modifier,
    shape: Shape,
    content: @Composable () -> Unit,
) {
    val c = StudioTheme.colors
    Surface(
        modifier = modifier,
        color = c.surface,
        contentColor = c.textPrimary,
        shape = shape,
        border = c.outlineDecorative,
        shadowElevation = StudioTokens.Elevation.Modal,
        content = content,
    )
}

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
        enabled = enabled,
        shape = androidx.compose.foundation.shape.CircleShape,
        color = c.surface,
        contentColor = c.textPrimary,
        border = c.outlineUseful,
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
        contentColor = if (selected) c.inverseOnSurface else c.textPrimary,
    )
}

/** The active segment uses the inverse pair; inactive segments keep a >= 3:1 outline. */
@Composable
fun studioSegmentedColors(): androidx.compose.material3.SegmentedButtonColors {
    val c = StudioTheme.colors
    return androidx.compose.material3.SegmentedButtonDefaults.colors(
        activeContainerColor = c.inverseSurface,
        activeContentColor = c.inverseOnSurface,
        activeBorderColor = c.inverseSurface,
        inactiveContainerColor = c.surface,
        inactiveContentColor = c.textSecondary,
        inactiveBorderColor = c.borderField,
    )
}

/** Useful 1.5 dp outline on inactive segments (>= 3:1 WCAG 1.4.11), matching fields and buttons. */
@Composable
fun studioSegmentedBorder(selected: Boolean): BorderStroke {
    val c = StudioTheme.colors
    return if (selected) BorderStroke(StudioTokens.Elevation.UsefulOutline, c.inverseSurface) else c.outlineUseful
}

/** Shared outlined field colours: >= 3:1 useful border when idle, neutral strong border on focus. */
@Composable
fun studioOutlinedTextFieldColors(): TextFieldColors {
    val c = StudioTheme.colors
    return OutlinedTextFieldDefaults.colors(
        focusedBorderColor = c.borderStrong,
        unfocusedBorderColor = c.borderField,
        disabledBorderColor = c.borderSubtle,
        errorBorderColor = c.error,
        focusedContainerColor = Color.Transparent,
        unfocusedContainerColor = Color.Transparent,
        focusedTextColor = c.textPrimary,
        unfocusedTextColor = c.textPrimary,
        focusedLabelColor = c.textSecondary,
        unfocusedLabelColor = c.textSecondary,
        focusedPlaceholderColor = c.textMuted,
        unfocusedPlaceholderColor = c.textMuted,
        focusedSuffixColor = c.textSecondary,
        unfocusedSuffixColor = c.textSecondary,
        cursorColor = c.textPrimary,
    )
}

/**
 * Single-line input for measurements and names. The custom container keeps the idle
 * outline at 1.5 dp and reserves half a line above it for the floating label.
 */
@Composable
fun StudioOutlinedTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: @Composable () -> Unit,
    keyboardOptions: KeyboardOptions,
    keyboardActions: KeyboardActions,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    placeholder: @Composable (() -> Unit)? = null,
    suffix: @Composable (() -> Unit)? = null,
    supportingText: @Composable (() -> Unit)? = null,
    isError: Boolean = false,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    colors: TextFieldColors = studioOutlinedTextFieldColors(),
) {
    val source = remember { MutableInteractionSource() }
    val textStyle = LocalTextStyle.current
    val focused by source.collectIsFocusedAsState()
    val textColor = textStyle.color.takeOrElse {
        when {
            !enabled -> colors.disabledTextColor
            isError -> colors.errorTextColor
            focused -> colors.focusedTextColor
            else -> colors.unfocusedTextColor
        }
    }
    val mergedTextStyle = textStyle.merge(TextStyle(color = textColor))
    val defaultError = stringResource(androidx.compose.ui.R.string.default_error_message)
    val lineHeight = MaterialTheme.typography.bodySmall.lineHeight
    val labelTopPadding = with(LocalDensity.current) { if (lineHeight.isSp) (lineHeight / 2).toDp() else 8.dp }
    val fieldModifier = modifier
        .semantics(mergeDescendants = true) {}
        .padding(top = labelTopPadding)
        .semantics { if (isError) error(defaultError) }
        .defaultMinSize(
            minWidth = OutlinedTextFieldDefaults.MinWidth,
            minHeight = OutlinedTextFieldDefaults.MinHeight,
        )

    CompositionLocalProvider(LocalTextSelectionColors provides colors.textSelectionColors) {
        BasicTextField(
            value = value,
            modifier = fieldModifier,
            onValueChange = onValueChange,
            enabled = enabled,
            textStyle = mergedTextStyle,
            cursorBrush = SolidColor(if (isError) colors.errorCursorColor else colors.cursorColor),
            visualTransformation = visualTransformation,
            keyboardOptions = keyboardOptions,
            keyboardActions = keyboardActions,
            interactionSource = source,
            singleLine = true,
            decorationBox = { innerTextField ->
                OutlinedTextFieldDefaults.DecorationBox(
                    value = value,
                    visualTransformation = visualTransformation,
                    innerTextField = innerTextField,
                    placeholder = placeholder,
                    label = label,
                    suffix = suffix,
                    supportingText = supportingText,
                    singleLine = true,
                    enabled = enabled,
                    isError = isError,
                    interactionSource = source,
                    colors = colors,
                    container = {
                        OutlinedTextFieldDefaults.Container(
                            enabled = enabled,
                            isError = isError,
                            interactionSource = source,
                            colors = colors,
                            shape = OutlinedTextFieldDefaults.shape,
                            focusedBorderThickness = StudioTokens.Elevation.SelectedBorder,
                            unfocusedBorderThickness = StudioTokens.Elevation.UsefulOutline,
                        )
                    },
                )
            },
        )
    }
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
