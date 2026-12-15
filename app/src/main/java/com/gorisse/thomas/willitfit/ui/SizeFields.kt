package com.gorisse.thomas.willitfit.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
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
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.gorisse.thomas.willitfit.fit.Dimensions
import com.gorisse.thomas.willitfit.fit.LengthUnit
import com.gorisse.thomas.willitfit.fit.formatBootNumber
import com.gorisse.thomas.willitfit.fit.formatFieldNumber
import com.gorisse.thomas.willitfit.fit.parseUsableLength
import kotlin.math.ceil
import kotlin.math.floor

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
) {
    val valid = remember { mutableStateMapOf<Int, Boolean>() }
    val allValid = labels.indices.all { valid[it] != false }
    LaunchedEffect(allValid) { onValidChange(allValid) }
    val focus = LocalFocusManager.current
    // Keep each draft at the same composition position when a resize moves it to another row.
    val drafts = labels.indices.map { rememberSaveable { mutableStateOf<FieldDraft?>(null) } }
    FieldGrid(labels.indices, modifier) { i ->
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
            value = text,
            onValueChange = { t ->
                val parsed = fieldLength(t, unit, range)
                saved = FieldDraft(t, parsed ?: external, unit, revision)
                if (parsed != null) onChange(i, parsed)
            },
            label = { Text(labels[i]) },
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
            keyboardActions = KeyboardActions(onDone = { focus.clearFocus() }),
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun FieldGrid(indices: IntRange, modifier: Modifier, field: @Composable RowScope.(Int) -> Unit) {
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val columns = fieldColumns(maxWidth.value, LocalDensity.current.fontScale)
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            indices.chunked(columns).forEach { row ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    row.forEach { index -> key(index) { field(index) } }
                }
            }
        }
    }
}

// Allow for the number, unit and outline padding. Width excludes the sheet gutters.
internal fun fieldColumns(widthDp: Float, fontScale: Float): Int =
    ((widthDp + 8f) / (104f * fontScale + 8f)).toInt().coerceIn(1, 3)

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
