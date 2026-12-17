package com.gorisse.thomas.willitfit.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.LocalTextSelectionColors
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Cancel
import androidx.compose.material.icons.outlined.DirectionsCar
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material.icons.outlined.CheckCircle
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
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

/** The sheet's grab handle (component 5): 36 × 4 dp, a pill in the hairline colour, 10 dp from the top. */
@Composable
fun SheetHandle(modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth().padding(top = StudioTokens.Component.SheetHandleTopMargin), contentAlignment = Alignment.Center) {
        Box(
            Modifier
                .size(StudioTokens.Component.SheetHandleWidth, StudioTokens.Component.SheetHandleHeight)
                .background(StudioTheme.colors.borderField, StudioTokens.Shape.Pill),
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
        border = c.outlineDecorative,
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
        enabled = enabled,
        shape = androidx.compose.foundation.shape.CircleShape,
        color = c.surface,
        contentColor = c.text,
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
        contentColor = if (selected) c.inverseOnSurface else c.text,
    )
}

/** The active segment uses the inverse pair; inactive segments keep a >= 3:1 outline. */
@Composable
fun studioSegmentedColors(): androidx.compose.material3.SegmentedButtonColors {
    val c = StudioTheme.colors
    return androidx.compose.material3.SegmentedButtonDefaults.colors(
        activeContainerColor = c.navActivePill,
        activeContentColor = c.inverseOnSurface,
        activeBorderColor = c.inverseSurface,
        inactiveContainerColor = c.surface,
        inactiveContentColor = c.textSecondary,
        inactiveBorderColor = c.borderField,
    )
}

/** Useful 1.5 dp outline on inactive segments (>= 3:1 WCAG 1.4.11), matching fields and buttons. */
@Composable
fun studioSegmentedBorder(selected: Boolean, enabled: Boolean = true): BorderStroke {
    val c = StudioTheme.colors
    val color = when {
        !enabled -> c.borderSubtle
        selected -> c.inverseSurface
        else -> c.borderField
    }
    return androidx.compose.material3.SegmentedButtonDefaults.borderStroke(
        color = color,
        width = StudioTokens.Elevation.UsefulOutline,
    )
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
 * Shared Material 3 outlined field with a 1.5 dp useful outline ([StudioTokens.Elevation.UsefulOutline])
 * when inactive (>= 3:1 WCAG 1.4.11) and a 2 dp border when focused.
 */
@Composable
fun StudioOutlinedTextField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    readOnly: Boolean = false,
    textStyle: TextStyle = LocalTextStyle.current,
    label: @Composable (() -> Unit)? = null,
    placeholder: @Composable (() -> Unit)? = null,
    leadingIcon: @Composable (() -> Unit)? = null,
    trailingIcon: @Composable (() -> Unit)? = null,
    prefix: @Composable (() -> Unit)? = null,
    suffix: @Composable (() -> Unit)? = null,
    supportingText: @Composable (() -> Unit)? = null,
    isError: Boolean = false,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    singleLine: Boolean = false,
    maxLines: Int = if (singleLine) 1 else Int.MAX_VALUE,
    minLines: Int = 1,
    interactionSource: MutableInteractionSource? = null,
    shape: Shape = OutlinedTextFieldDefaults.shape,
    colors: TextFieldColors = studioOutlinedTextFieldColors(),
) {
    val source = interactionSource ?: remember { MutableInteractionSource() }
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
    val labelTopPadding = if (label != null) {
        val lineHeight = MaterialTheme.typography.bodySmall.lineHeight
        with(LocalDensity.current) { if (lineHeight.isSp) (lineHeight / 2).toDp() else 8.dp }
    } else 0.dp
    val fieldModifier = modifier
        .then(
            if (label != null) Modifier.semantics(mergeDescendants = true) {}.padding(top = labelTopPadding)
            else Modifier,
        )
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
            readOnly = readOnly,
            textStyle = mergedTextStyle,
            cursorBrush = SolidColor(if (isError) colors.errorCursorColor else colors.cursorColor),
            visualTransformation = visualTransformation,
            keyboardOptions = keyboardOptions,
            keyboardActions = keyboardActions,
            interactionSource = source,
            singleLine = singleLine,
            maxLines = maxLines,
            minLines = minLines,
            decorationBox = { innerTextField ->
                OutlinedTextFieldDefaults.DecorationBox(
                    value = value,
                    visualTransformation = visualTransformation,
                    innerTextField = innerTextField,
                    placeholder = placeholder,
                    label = label,
                    leadingIcon = leadingIcon,
                    trailingIcon = trailingIcon,
                    prefix = prefix,
                    suffix = suffix,
                    supportingText = supportingText,
                    singleLine = singleLine,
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
                            shape = shape,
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

/** A radio inside a selected choice card is ink on inverse, rather than a second brand accent. */
@Composable
fun studioRadioColors(): androidx.compose.material3.RadioButtonColors {
    val c = StudioTheme.colors
    return androidx.compose.material3.RadioButtonDefaults.colors(
        selectedColor = c.inverseOnSurface,
        unselectedColor = c.textSecondary,
    )
}

/**
 * Boot catalogue entry point in the boot sheet:
 * - when no vehicle is active ([selectedTitle] is null), a tonal terracotta card inviting search;
 * - once a vehicle is active, a neutral card showing the model and a tonal terracotta "Change" action.
 * Both states open the car picker with a touch target of at least 48 dp.
 */
@Composable
fun FindCarEntryCard(
    title: String,
    subtitle: String,
    changeLabel: String,
    selectedTitle: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = StudioTheme.colors
    if (selectedTitle == null) {
        Surface(
            onClick = onClick,
            shape = RoundedCornerShape(16.dp),
            color = c.brandContainer,
            contentColor = c.onBrandContainer,
            border = BorderStroke(StudioTokens.Elevation.UsefulOutline, c.accent),
            modifier = modifier
                .fillMaxWidth()
                .heightIn(min = StudioTokens.Space.TouchMin)
                .semantics { role = Role.Button },
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .background(c.accent, StudioTokens.Shape.Sm),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Outlined.DirectionsCar,
                        contentDescription = null,
                        tint = c.onAccent,
                        modifier = Modifier.size(20.dp),
                    )
                }
                Column(Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = StudioTokens.Type.Card,
                        color = c.onBrandContainer,
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = subtitle,
                        style = StudioTokens.Type.Label,
                        color = c.textSecondary,
                    )
                }
                Icon(
                    imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                    contentDescription = null,
                    tint = c.onBrandContainer,
                    modifier = Modifier.size(22.dp),
                )
            }
        }
    } else {
        Surface(
            onClick = onClick,
            shape = RoundedCornerShape(16.dp),
            color = c.surfaceHigh,
            contentColor = c.textPrimary,
            border = c.outlineUseful,
            modifier = modifier
                .fillMaxWidth()
                .heightIn(min = StudioTokens.Space.TouchMin)
                .semantics { role = Role.Button },
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = selectedTitle,
                    style = StudioTokens.Type.Card,
                    color = c.textPrimary,
                    modifier = Modifier.weight(1f),
                )
                Box(
                    modifier = Modifier.defaultMinSize(
                        minWidth = StudioTokens.Space.TouchMin,
                        minHeight = StudioTokens.Space.TouchMin,
                    ),
                    contentAlignment = Alignment.Center,
                ) {
                    Surface(
                        shape = StudioTokens.Shape.Pill,
                        color = c.brandContainer,
                        contentColor = c.onBrandContainer,
                        border = BorderStroke(StudioTokens.Elevation.Hairline, c.accent),
                    ) {
                        Text(
                            text = changeLabel,
                            style = StudioTokens.Type.Label.copy(fontWeight = FontWeight.SemiBold),
                            color = c.onBrandContainer,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                        )
                    }
                }
            }
        }
    }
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
