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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.gorisse.thomas.willitfit.R
import com.gorisse.thomas.willitfit.fit.BootCar
import com.gorisse.thomas.willitfit.fit.BootCoverage
import com.gorisse.thomas.willitfit.fit.LengthUnit
import com.gorisse.thomas.willitfit.fit.VehicleGroup
import java.util.Locale

/** Once a car is selected the same action offers to change it. */
@Composable
internal fun FindCarEntryCard(
    selectedTitle: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = StudioTheme.colors
    val hasCar = selectedTitle != null
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = if (hasCar) c.surfaceHigh else c.brandContainer,
        contentColor = if (hasCar) c.textPrimary else c.onBrandContainer,
        border = if (hasCar) c.outlineUseful else BorderStroke(StudioTokens.Elevation.UsefulOutline, c.accent),
        modifier = modifier.fillMaxWidth().heightIn(min = StudioTokens.Space.TouchMin).semantics { role = Role.Button },
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = if (hasCar) 8.dp else 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (selectedTitle == null) {
                Box(Modifier.size(38.dp).background(c.accent, StudioTokens.Shape.Sm), contentAlignment = Alignment.Center) {
                    Icon(Icons.Outlined.DirectionsCar, null, Modifier.size(20.dp), tint = c.onAccent)
                }
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.boot_catalogue_search), style = StudioTokens.Type.Card, color = c.onBrandContainer)
                    Spacer(Modifier.height(2.dp))
                    Text(stringResource(R.string.boot_find_car_subtitle), style = StudioTokens.Type.Label, color = c.textSecondary)
                }
                Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, null, Modifier.size(22.dp), tint = c.onBrandContainer)
            } else {
                Text(selectedTitle, Modifier.weight(1f), style = StudioTokens.Type.Card, color = c.textPrimary)
                Box(
                    modifier = Modifier.defaultMinSize(StudioTokens.Space.TouchMin, StudioTokens.Space.TouchMin),
                    contentAlignment = Alignment.Center,
                ) {
                    Surface(
                        shape = StudioTokens.Shape.Pill,
                        color = c.brandContainer,
                        contentColor = c.onBrandContainer,
                        border = BorderStroke(StudioTokens.Elevation.Hairline, c.accent),
                    ) {
                        Text(
                            text = stringResource(R.string.boot_car_change),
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
private fun Modifier.dashedRoundedBorder(
    strokeWidth: Dp,
    color: Color,
    cornerRadius: Dp,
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
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 4.dp.toPx()), 0f),
        ),
    )
}

/**
 * Full-screen car search input: 48 dp minimum height, 14 dp radius, terracotta 2 dp focus border,
 * and a 48 dp clear button when non-empty. Exposes [label] in semantics even when non-empty so
 * TalkBack and tests always identify the field.
 */
@Composable
internal fun CarSearchField(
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
internal fun CarSearchMetaBar(
    summary: String,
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
        if (onWithoutYear != null) {
            Surface(
                onClick = onWithoutYear,
                shape = StudioTokens.Shape.Pill,
                color = c.brandContainer,
                contentColor = c.onBrandContainer,
                border = BorderStroke(StudioTokens.Elevation.Hairline, c.accent),
                modifier = Modifier.semantics { role = Role.Button },
            ) {
                Text(
                    text = stringResource(R.string.boot_catalogue_without_year_short),
                    style = StudioTokens.Type.Label.copy(fontWeight = FontWeight.SemiBold),
                    color = c.onBrandContainer,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                )
            }
        }
    }
}

/** Keep a model's generations together. Generic templates use a dashed outline. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun VehicleGroupCard(
    group: VehicleGroup,
    currentRowId: String?,
    unit: LengthUnit,
    locale: Locale,
    presetLabels: Map<String, String>,
    onPick: (BootCar) -> Unit,
) {
    val c = StudioTheme.colors
    val generic = group.generic
    val badgeLabel = when {
        generic -> "~ " + stringResource(R.string.boot_estimated)
        group.body != null -> stringResource(group.body.label())
        else -> null
    }
    val modifier = if (generic) Modifier.testTag("find_car_generic_group") else Modifier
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
                text = group.title,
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
        for (car in group.entries) {
            HorizontalDivider(thickness = StudioTokens.Elevation.Hairline, color = c.borderSubtle)
            VehicleGenerationRow(car, car.id == currentRowId, generic, unit, locale, presetLabels) { onPick(car) }
        }
    }
}

@Composable
private fun BootCar.rowTitle(generic: Boolean, labels: Map<String, String>): Pair<String, String?> {
    val own = if (yours.isNotEmpty()) stringResource(R.string.boot_yours) else null
    return when {
        generic -> {
            val reference = stringResource(R.string.boot_catalogue_reference)
            (labels[preset?.id ?: id] ?: name) to listOfNotNull(reference, own).joinToString(" · ")
        }
        preset != null -> (labels[preset.id] ?: name) to own
        isManualEntry -> {
            val note = own ?: if (boot.fallback.isNotEmpty()) stringResource(R.string.boot_unverified) else null
            name to note
        }
        else -> model.ifBlank { name } to listOfNotNull(years.takeIf { it.isNotBlank() }, own).joinToString(" · ")
    }
}

private enum class ReliabilityTone { PUBLISHED, ESTIMATED, NEUTRAL }

@Composable
private fun BootCoverage.badge(): Pair<String, ReliabilityTone>? = when {
    allPublished -> stringResource(R.string.boot_coverage_published, published, total) to ReliabilityTone.PUBLISHED
    estimated > 0 && missing > 0 ->
        "~ " + stringResource(R.string.boot_coverage_estimated_missing, published, total, estimated, missing) to ReliabilityTone.ESTIMATED
    estimated > 0 -> "~ " + stringResource(R.string.boot_coverage_estimated, published, total, estimated) to ReliabilityTone.ESTIMATED
    missing > 0 -> stringResource(R.string.boot_coverage_missing, published, total, missing) to ReliabilityTone.NEUTRAL
    published > 0 -> stringResource(R.string.boot_coverage_published, published, total) to ReliabilityTone.NEUTRAL
    else -> null
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun VehicleGenerationRow(
    car: BootCar,
    isCurrent: Boolean,
    generic: Boolean,
    unit: LengthUnit,
    locale: Locale,
    presetLabels: Map<String, String>,
    onClick: () -> Unit,
) {
    val c = StudioTheme.colors
    val (title, subtitle) = car.rowTitle(generic, presetLabels)
    val opening = car.openingPreviewDimensions(unit, locale)?.let { stringResource(R.string.home_my_boot_sizes, it) }
    val reliability = when {
        generic -> stringResource(R.string.boot_catalogue_to_confirm) to ReliabilityTone.NEUTRAL
        car.isManualEntry -> null
        else -> car.coverage.badge()
    }
    Surface(
        onClick = onClick,
        color = if (isCurrent) c.surfaceHigh else c.surface,
        contentColor = c.textPrimary,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .testTag("find_car_row_${car.id}")
            .semantics {
                role = Role.Button
                selected = isCurrent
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
                            append(title)
                        }
                        if (!subtitle.isNullOrBlank()) {
                            withStyle(SpanStyle(color = c.textSecondary, fontWeight = FontWeight.Normal)) {
                                append(" · ")
                                append(subtitle)
                            }
                        }
                    },
                    style = StudioTokens.Type.Body,
                )
                if (opening != null || reliability != null) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        itemVerticalAlignment = Alignment.CenterVertically,
                    ) {
                        opening?.let { preview ->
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
                        reliability?.let { (badge, tone) ->
                            val (bg, ink, border) = when (tone) {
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
                imageVector = if (isCurrent) Icons.Outlined.Check else Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                contentDescription = null,
                tint = if (isCurrent) c.textPrimary else c.textSecondary,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun EmptySearchActions(
    onWithoutYear: (() -> Unit)?,
    onClear: () -> Unit,
    onEnterMeasurements: () -> Unit,
) {
    val c = StudioTheme.colors
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = c.surface,
        contentColor = c.textPrimary,
        border = BorderStroke(StudioTokens.Elevation.Hairline, c.borderField),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(stringResource(R.string.boot_catalogue_empty), style = StudioTokens.Type.Body, color = c.textSecondary)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (onWithoutYear != null) {
                    SearchAction(stringResource(R.string.boot_catalogue_without_year), onWithoutYear, highlighted = true)
                }
                SearchAction(stringResource(R.string.boot_catalogue_clear), onClear)
                SearchAction(stringResource(R.string.boot_catalogue_manual), onEnterMeasurements)
            }
        }
    }
}

@Composable
private fun SearchAction(label: String, onClick: () -> Unit, highlighted: Boolean = false) {
    val c = StudioTheme.colors
    val ink = if (highlighted) c.onBrandContainer else c.textPrimary
    Surface(
        onClick = onClick,
        shape = StudioTokens.Shape.Pill,
        color = if (highlighted) c.brandContainer else c.surfaceHigh,
        contentColor = ink,
        border = if (highlighted) BorderStroke(StudioTokens.Elevation.UsefulOutline, c.accent) else c.outlineUseful,
        modifier = Modifier.heightIn(min = StudioTokens.Space.TouchMin).semantics { role = Role.Button },
    ) {
        Box(Modifier.padding(horizontal = 16.dp, vertical = 10.dp), contentAlignment = Alignment.Center) {
            Text(label, style = StudioTokens.Type.Label.copy(fontWeight = FontWeight.SemiBold), color = ink)
        }
    }
}
