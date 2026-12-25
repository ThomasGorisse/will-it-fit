package com.gorisse.thomas.willitfit.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DirectionsCar
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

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

/** Dashed rounded outline for generic templates and unconfirmed states (API 28+ hardware-safe). */
fun Modifier.dashedRoundedBorder(
    strokeWidth: Dp,
    color: Color,
    cornerRadius: Dp,
    dashLength: Dp = 6.dp,
    gapLength: Dp = 4.dp,
): Modifier = drawWithContent {
    drawContent()
    val strokePx = strokeWidth.toPx()
    val half = strokePx / 2f
    val radius = (cornerRadius.toPx() - half).coerceAtLeast(0f)
    drawRoundRect(
        color = color,
        topLeft = Offset(half, half),
        size = Size(size.width - strokePx, size.height - strokePx),
        cornerRadius = CornerRadius(radius, radius),
        style = Stroke(
            width = strokePx,
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(dashLength.toPx(), gapLength.toPx()), 0f),
        ),
    )
}

/**
 * Full-screen car search input: 48 dp minimum height, 14 dp radius, terracotta 2 dp focus border,
 * and a 48 dp clear button when non-empty. Exposes [label] in semantics even when non-empty so
 * TalkBack and tests always identify the field.
 */
@Composable
fun StudioCarSearchField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    clearLabel: String,
    modifier: Modifier = Modifier,
) {
    val c = StudioTheme.colors
    val interactionSource = remember { MutableInteractionSource() }
    val focused by interactionSource.collectIsFocusedAsState()
    val shape = RoundedCornerShape(14.dp)
    val borderColor = if (focused) c.accent else c.borderField
    val borderWidth = if (focused) StudioTokens.Elevation.SelectedBorder else StudioTokens.Elevation.UsefulOutline
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = StudioTokens.Space.TouchMin)
            .clip(shape)
            .background(c.surfaceHigh, shape)
            .border(borderWidth, borderColor, shape)
            .padding(start = 12.dp, end = if (value.isNotEmpty()) 0.dp else 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = Icons.Outlined.Search,
            contentDescription = null,
            tint = if (focused) c.accentOnBg else c.textSecondary,
            modifier = Modifier.size(20.dp),
        )
        Spacer(Modifier.width(10.dp))
        Box(
            modifier = Modifier.weight(1f).padding(vertical = 10.dp),
            contentAlignment = Alignment.CenterStart,
        ) {
            if (value.isEmpty()) {
                Text(
                    text = label,
                    style = StudioTokens.Type.Body,
                    color = c.textMuted,
                    modifier = Modifier.clearAndSetSemantics {},
                )
            }
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = true,
                interactionSource = interactionSource,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                textStyle = StudioTokens.Type.Body.copy(
                    color = c.textPrimary,
                    fontWeight = FontWeight.SemiBold,
                ),
                cursorBrush = SolidColor(c.accent),
                modifier = Modifier
                    .fillMaxWidth()
                    .semantics { text = AnnotatedString(label) },
            )
        }
        if (value.isNotEmpty()) {
            IconButton(
                onClick = { onValueChange("") },
                modifier = Modifier.size(StudioTokens.Space.TouchMin),
            ) {
                Box(
                    modifier = Modifier
                        .size(24.dp)
                        .background(c.surfaceHighest, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Close,
                        contentDescription = clearLabel,
                        tint = c.textPrimary,
                        modifier = Modifier.size(14.dp),
                    )
                }
            }
        }
    }
}

/** Result count summary with an optional quick "Without year" shortcut, wrapping cleanly at 2.0x text. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CarSearchMetaBar(
    summary: String,
    withoutYearLabel: String?,
    onWithoutYear: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val c = StudioTheme.colors
    FlowRow(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalArrangement = Arrangement.spacedBy(6.dp),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = summary,
            style = StudioTokens.Type.Label,
            color = c.textSecondary,
        )
        if (withoutYearLabel != null && onWithoutYear != null) {
            Surface(
                onClick = onWithoutYear,
                shape = StudioTokens.Shape.Pill,
                color = c.brandContainer,
                contentColor = c.onBrandContainer,
                border = BorderStroke(StudioTokens.Elevation.Hairline, c.accent),
                modifier = Modifier.semantics { role = Role.Button },
            ) {
                Text(
                    text = withoutYearLabel,
                    style = StudioTokens.Type.Label.copy(fontWeight = FontWeight.SemiBold),
                    color = c.onBrandContainer,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                )
            }
        }
    }
}

enum class ReliabilityTone { PUBLISHED, ESTIMATED, NEUTRAL }

@androidx.compose.runtime.Immutable
data class VehicleRowData(
    val id: String,
    val title: String,
    val subtitle: String? = null,
    val openingPreview: String? = null,
    val reliabilityLabel: String? = null,
    val reliabilityTone: ReliabilityTone = ReliabilityTone.NEUTRAL,
    val selected: Boolean = false,
    val testTag: String = "find_car_row_$id",
)

/**
 * Grouped vehicle search results card: model + body style header, then one full-width selectable row
 * per generation (>= 64 dp touch height, zero inline external links). When [generic] is true, uses
 * a dashed outline to visually separate generic planning templates at the bottom of the list.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun VehicleGroupCard(
    title: String,
    badgeLabel: String?,
    rows: List<VehicleRowData>,
    onPick: (String) -> Unit,
    modifier: Modifier = Modifier,
    generic: Boolean = false,
) {
    val c = StudioTheme.colors
    val shape = RoundedCornerShape(16.dp)
    val cardModifier = modifier
        .fillMaxWidth()
        .clip(shape)
        .background(c.surface, shape)
        .then(
            if (generic) {
                Modifier.dashedRoundedBorder(
                    strokeWidth = StudioTokens.Elevation.UsefulOutline,
                    color = c.borderField,
                    cornerRadius = 16.dp,
                )
            } else {
                Modifier.border(StudioTokens.Elevation.Hairline, c.borderField, shape)
            },
        )
    Column(cardModifier) {
        FlowRow(
            modifier = Modifier
                .fillMaxWidth()
                .background(c.surfaceHigh)
                .padding(horizontal = 14.dp, vertical = 9.dp)
                .semantics(mergeDescendants = true) { heading() },
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalArrangement = Arrangement.spacedBy(6.dp),
            itemVerticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = title,
                style = StudioTokens.Type.Label.copy(fontWeight = FontWeight.Bold),
                color = c.textPrimary,
                modifier = Modifier.padding(end = 8.dp),
            )
            if (badgeLabel != null) {
                val badgeBg = if (generic) c.estContainer else c.surface
                val badgeInk = if (generic) c.onEstContainer else c.textSecondary
                val badgeBorder = if (generic) c.estBorder else c.borderField
                Surface(
                    shape = StudioTokens.Shape.Pill,
                    color = badgeBg,
                    contentColor = badgeInk,
                    border = BorderStroke(StudioTokens.Elevation.Hairline, badgeBorder),
                ) {
                    Text(
                        text = badgeLabel,
                        style = StudioTokens.Type.Label.copy(fontWeight = FontWeight.SemiBold),
                        color = badgeInk,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                    )
                }
            }
        }
        HorizontalDivider(thickness = StudioTokens.Elevation.Hairline, color = c.borderSubtle)
        rows.forEachIndexed { index, row ->
            if (index > 0) {
                HorizontalDivider(thickness = StudioTokens.Elevation.Hairline, color = c.borderSubtle)
            }
            VehicleGenerationRow(row = row, onClick = { onPick(row.id) })
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun VehicleGenerationRow(
    row: VehicleRowData,
    onClick: () -> Unit,
) {
    val c = StudioTheme.colors
    Surface(
        onClick = onClick,
        color = if (row.selected) c.surfaceHigh else c.surface,
        contentColor = c.textPrimary,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .testTag(row.testTag)
            .semantics {
                role = Role.Button
                selected = row.selected
            },
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = buildAnnotatedString {
                        withStyle(SpanStyle(color = c.textPrimary, fontWeight = FontWeight.SemiBold)) {
                            append(row.title)
                        }
                        if (!row.subtitle.isNullOrBlank()) {
                            withStyle(SpanStyle(color = c.textSecondary, fontWeight = FontWeight.Normal)) {
                                append(" · ")
                                append(row.subtitle)
                            }
                        }
                    },
                    style = StudioTokens.Type.Body,
                )
                if (row.openingPreview != null || row.reliabilityLabel != null) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        itemVerticalAlignment = Alignment.CenterVertically,
                    ) {
                        row.openingPreview?.let { preview ->
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = c.surfaceHigh,
                                contentColor = c.textPrimary,
                                border = BorderStroke(StudioTokens.Elevation.Hairline, c.borderField),
                            ) {
                                Text(
                                    text = preview,
                                    style = StudioTokens.Type.MetricMono.copy(fontWeight = FontWeight.SemiBold),
                                    color = c.textPrimary,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                                )
                            }
                        }
                        row.reliabilityLabel?.let { badge ->
                            val (bg, ink, border) = when (row.reliabilityTone) {
                                ReliabilityTone.PUBLISHED -> Triple(c.okContainer, c.onOkContainer, c.success)
                                ReliabilityTone.ESTIMATED -> Triple(c.estContainer, c.onEstContainer, c.estBorder)
                                ReliabilityTone.NEUTRAL -> Triple(c.surfaceHigh, c.textSecondary, c.borderField)
                            }
                            Surface(
                                shape = StudioTokens.Shape.Pill,
                                color = bg,
                                contentColor = ink,
                                border = BorderStroke(StudioTokens.Elevation.Hairline, border),
                            ) {
                                Text(
                                    text = badge,
                                    style = StudioTokens.Type.Label.copy(fontWeight = FontWeight.SemiBold),
                                    color = ink,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                )
                            }
                        }
                    }
                }
            }
            Icon(
                imageVector = if (row.selected) Icons.Outlined.Check else Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                contentDescription = null,
                tint = if (row.selected) c.textPrimary else c.textSecondary,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

/**
 * Dead-end-free fallback actions when a car search returns 0 matches:
 * optional "Try without the year" (tonal terracotta), "Clear", and "Enter my measurements".
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun EmptySearchActions(
    message: String,
    withoutYearLabel: String?,
    clearLabel: String,
    manualLabel: String,
    onWithoutYear: (() -> Unit)?,
    onClear: () -> Unit,
    onEnterMeasurements: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = StudioTheme.colors
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = c.surface,
        contentColor = c.textPrimary,
        border = BorderStroke(StudioTokens.Elevation.Hairline, c.borderField),
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = message,
                style = StudioTokens.Type.Body,
                color = c.textSecondary,
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (withoutYearLabel != null && onWithoutYear != null) {
                    Surface(
                        onClick = onWithoutYear,
                        shape = StudioTokens.Shape.Pill,
                        color = c.brandContainer,
                        contentColor = c.onBrandContainer,
                        border = BorderStroke(StudioTokens.Elevation.UsefulOutline, c.accent),
                        modifier = Modifier
                            .heightIn(min = StudioTokens.Space.TouchMin)
                            .semantics { role = Role.Button },
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                        ) {
                            Text(
                                text = withoutYearLabel,
                                style = StudioTokens.Type.Label.copy(fontWeight = FontWeight.SemiBold),
                                color = c.onBrandContainer,
                            )
                        }
                    }
                }
                Surface(
                    onClick = onClear,
                    shape = StudioTokens.Shape.Pill,
                    color = c.surfaceHigh,
                    contentColor = c.textPrimary,
                    border = c.outlineUseful,
                    modifier = Modifier
                        .heightIn(min = StudioTokens.Space.TouchMin)
                        .semantics { role = Role.Button },
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                    ) {
                        Text(
                            text = clearLabel,
                            style = StudioTokens.Type.Label.copy(fontWeight = FontWeight.SemiBold),
                            color = c.textPrimary,
                        )
                    }
                }
                Surface(
                    onClick = onEnterMeasurements,
                    shape = StudioTokens.Shape.Pill,
                    color = c.surfaceHigh,
                    contentColor = c.textPrimary,
                    border = c.outlineUseful,
                    modifier = Modifier
                        .heightIn(min = StudioTokens.Space.TouchMin)
                        .semantics { role = Role.Button },
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                    ) {
                        Text(
                            text = manualLabel,
                            style = StudioTokens.Type.Label.copy(fontWeight = FontWeight.SemiBold),
                            color = c.textPrimary,
                        )
                    }
                }
            }
        }
    }
}
