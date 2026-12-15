package com.gorisse.thomas.willitfit.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imeAnimationSource
import androidx.compose.foundation.layout.imeAnimationTarget
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.text.selection.TextSelectionColors
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextFieldColors
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.gorisse.thomas.willitfit.fit.Dimensions
import com.gorisse.thomas.willitfit.fit.LengthUnit
import com.gorisse.thomas.willitfit.fit.formatBootNumber
import com.gorisse.thomas.willitfit.fit.formatFieldNumber
import com.gorisse.thomas.willitfit.fit.parseUsableLength
import kotlin.math.ceil
import kotlin.math.floor

internal const val MIN_FIELD_LABEL_SP = 10
private const val LABEL_PADDING_DP = 32f // 16 dp on each side of the outline

/**
 * One length field per side. [values] in centimetres; [onChange] gets a parsed value or nothing.
 * A side with its own [ranges] entry takes only a length within it: anything else stays in the
 * field, in error, with the range under it, and is not handed on.
 */
@Composable
fun LengthFields(
    labels: List<String>,
    values: List<Float?>,
    unit: LengthUnit,
    onChange: (index: Int, cm: Float) -> Unit,
    modifier: Modifier = Modifier,
    onValidChange: (Boolean) -> Unit = {},
    tapeRevisions: List<Int> = emptyList(),
    ranges: List<ClosedFloatingPointRange<Float>?> = emptyList(),
    preserveCm: Boolean = false,
    alternateLabels: List<String> = emptyList(),
) {
    val valid = remember { mutableStateMapOf<Int, Boolean>() }
    val allValid = labels.indices.all { valid[it] != false }
    LaunchedEffect(allValid) { onValidChange(allValid) }
    val finishEditing = rememberFinishEditing()
    // Keep each draft at the same composition position when a resize moves it to another row.
    val drafts = labels.indices.map { rememberSaveable { mutableStateOf<FieldDraft?>(null) } }
    FieldGrid(labels, alternateLabels, modifier) { i, wrapLabel ->
        val external = values[i]
        val revision = tapeRevisions.getOrElse(i) { 0 }
        var saved by drafts[i]
        val draft = saved?.forField(external, unit, revision)
        if (saved != null && draft == null) SideEffect { saved = null }
        val text = draft ?: fieldDisplay(external, unit, revision, preserveCm)
        val range = ranges.getOrNull(i)
        val error = !validField(draft, external, unit, range)
        LaunchedEffect(i, error) { valid[i] = !error }
        OutlinedTextField(
            colors = lengthFieldColors(),
            value = text,
            onValueChange = { t ->
                val parsed = fieldLength(t, unit, range)
                saved = FieldDraft(t, parsed ?: external, unit, revision)
                if (parsed != null) onChange(i, parsed)
            },
            label = {
                if (wrapLabel) Text(labels[i]) else Text(
                    labels[i], maxLines = 1, softWrap = false,
                    autoSize = TextAutoSize.StepBased(
                        minFontSize = MIN_FIELD_LABEL_SP.sp, maxFontSize = LocalTextStyle.current.fontSize,
                    ),
                )
            },
            suffix = { Text(unit.symbol) },
            singleLine = true,
            isError = error,
            supportingText = if (error && range != null) {
                { Text(rangeText(range, unit)) }
            } else null,
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Decimal,
                imeAction = if (i == labels.lastIndex) ImeAction.Done else ImeAction.Next,
            ),
            keyboardActions = KeyboardActions(onDone = { finishEditing() }),
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun FieldGrid(
    labels: List<String>,
    alternateLabels: List<String>,
    modifier: Modifier,
    field: @Composable RowScope.(Int, Boolean) -> Unit,
) {
    val density = LocalDensity.current
    val measurer = rememberTextMeasurer()
    val style = MaterialTheme.typography.bodySmall.copy(fontSize = MIN_FIELD_LABEL_SP.sp)
    // Keep room for the original label too when editing replaces it with a shorter one.
    val reserved = remember(alternateLabels) {
        if (alternateLabels.isEmpty()) emptyList() else labels + alternateLabels
    }
    val widths = remember(labels, reserved, measurer, style, density) {
        (labels + reserved).distinct().associateWith {
            val widthPx = measurer.measure(it, style, softWrap = false).size.width
            with(density) { widthPx.toDp().value }
        }
    }
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val widthDp = maxWidth.value
        val columns = fieldColumns(widthDp, density.fontScale, widths.values.maxOrNull() ?: 0f)
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            labels.indices.chunked(columns).forEach { row ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    row.forEach { index ->
                        // Only wrap if even a full-width field cannot fit the label at the floor.
                        val wrap = widths.getValue(labels[index]) + LABEL_PADDING_DP > widthDp
                        key(index) { field(index, wrap) }
                    }
                }
            }
        }
    }
}

// The measured label already includes font scaling.
internal fun fieldColumns(widthDp: Float, fontScale: Float, labelWidthDp: Float = 0f): Int {
    val minimum = maxOf(104f * fontScale, labelWidthDp + LABEL_PADDING_DP)
    return ((widthDp + 8f) / (minimum + 8f)).toInt().coerceIn(1, 3)
}

/** End the input session as well as hiding the keyboard, so window focus cannot reopen it. */
@Composable
internal fun rememberFinishEditing(): () -> Unit {
    val focus = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    return remember(focus, keyboard) {
        {
            focus.clearFocus()
            keyboard?.hide()
        }
    }
}

// The selection handle lives in a separate popup, which can trail the moving field by a
// few frames. Hide only that handle until placement settles, preserving selection and Next.
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun lengthFieldColors(): TextFieldColors {
    val density = LocalDensity.current
    val colors = OutlinedTextFieldDefaults.colors()
    val from = WindowInsets.imeAnimationSource.getBottom(density)
    val to = WindowInsets.imeAnimationTarget.getBottom(density)
    return if (from == to) colors else colors.copy(
        textSelectionColors = TextSelectionColors(Color.Transparent, colors.textSelectionColors.backgroundColor),
    )
}

/** A draft belongs to one canonical value, in one unit, since the last tape application. */
internal data class FieldDraft(val text: String, val cm: Float?, val unit: LengthUnit, val revision: Int) : java.io.Serializable {
    fun forField(value: Float?, displayUnit: LengthUnit, tapeRevision: Int): String? =
        text.takeIf { cm == value && unit == displayUnit && revision == tapeRevision }
}

internal fun fieldDisplay(cm: Float?, unit: LengthUnit, tapeRevision: Int, preserveCm: Boolean = false): String {
    if (cm == null) return ""
    if (tapeRevision == 0) return if (preserveCm) formatBootNumber(cm, unit) else formatFieldNumber(cm, unit)
    return java.math.BigDecimal(unit.fromCm(cm).toString()).setScale(3, java.math.RoundingMode.HALF_UP)
        .stripTrailingZeros().toPlainString()
}

/** Display formatting is lossy. Only parse the text when it came from the keyboard. */
internal fun validField(draft: String?, cm: Float?, unit: LengthUnit, range: ClosedFloatingPointRange<Float>?): Boolean =
    if (draft != null) fieldLength(draft, unit, range) != null
    else cm == null || (cm in Dimensions.MIN_CM..Dimensions.MAX_CM && (range == null || cm in range))

/** What a field hands on: a usable length, within the field's own [range] when it has one. */
fun fieldLength(text: String, unit: LengthUnit, range: ClosedFloatingPointRange<Float>?): Float? =
    parseUsableLength(text, unit)?.takeIf { range == null || it in range }

/**
 * A field's range as its error shows it, in the unit typed: "10–30 cm", "4–11.8 in". Rounded
 * inwards to what the field takes (whole centimetres, tenths of an inch), so both ends shown are
 * themselves accepted.
 */
fun rangeText(range: ClosedFloatingPointRange<Float>, unit: LengthUnit): String {
    val steps = if (unit == LengthUnit.INCH) 10f else 1f
    // A hair of slack: 10 cm must not become 11 because 10 / 2.54 * 2.54 is not exactly 10.
    val low = ceil(unit.fromCm(range.start) * steps - 0.001f) / steps
    val high = floor(unit.fromCm(range.endInclusive) * steps + 0.001f) / steps
    fun number(value: Float) = if (value % 1f == 0f) value.toInt().toString() else value.toString()
    return "${number(low)}–${number(high)} ${unit.symbol}"
}
