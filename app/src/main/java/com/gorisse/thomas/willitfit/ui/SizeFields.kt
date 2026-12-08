package com.gorisse.thomas.willitfit.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.LocalTextStyle
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.gorisse.thomas.willitfit.fit.LengthUnit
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
    values: List<Float>,
    unit: LengthUnit,
    onChange: (index: Int, cm: Float) -> Unit,
    modifier: Modifier = Modifier,
    onValidChange: (Boolean) -> Unit = {},
    readOnly: Boolean = false,
    onReadOnlyClick: () -> Unit = {},
    ranges: List<ClosedFloatingPointRange<Float>?> = emptyList(),
) {
    val valid = remember { mutableStateMapOf<Int, Boolean>() }
    val allValid = labels.indices.all { valid[it] != false }
    LaunchedEffect(allValid) { onValidChange(allValid) }
    val focus = LocalFocusManager.current
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        labels.forEachIndexed { i, label ->
            val external = values[i]
            val shown = formatFieldNumber(external, unit)
            // Saved: what is being typed, an entry in error included, comes back after a rotation
            // or a trip to the AR tape instead of the last valid size.
            var text by rememberSaveable { mutableStateOf(shown) }
            // The size the field last followed. A preset, a taped length or a unit change moves it
            // and rewrites the field, unless it already says the same; coming back with the same
            // size leaves what was typed alone.
            var synced by rememberSaveable { mutableStateOf(shown) }
            LaunchedEffect(shown) {
                if (shown != synced) {
                    synced = shown
                    if (parseUsableLength(text, unit)?.let { formatFieldNumber(it, unit) } != shown) text = shown
                }
            }
            // Out of range ("0.1", "5000") is an error too: the answer would be about no real object.
            val range = ranges.getOrNull(i)
            val error = fieldLength(text, unit, range) == null
            LaunchedEffect(error) { valid[i] = !error }
            Box(Modifier.weight(1f)) {
                OutlinedTextField(
                    readOnly = readOnly,
                    value = text,
                    onValueChange = { t ->
                        text = t
                        fieldLength(t, unit, range)?.let { onChange(i, it) }
                    },
                    label = {
                        Text(label, maxLines = 1, softWrap = false,
                            autoSize = TextAutoSize.StepBased(minFontSize = 10.sp, maxFontSize = LocalTextStyle.current.fontSize))
                    },
                    suffix = { Text(unit.symbol) },
                    singleLine = true,
                    isError = error,
                    supportingText = if (error && range != null) {
                        { Text(rangeText(range, unit), maxLines = 1, softWrap = false) }
                    } else null,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Decimal,
                        imeAction = if (i == labels.lastIndex) ImeAction.Done else ImeAction.Next,
                    ),
                    keyboardActions = KeyboardActions(onDone = { focus.clearFocus() }),
                    modifier = Modifier.fillMaxWidth(),
                )
                if (readOnly) Box(Modifier.matchParentSize().clickable(onClick = onReadOnlyClick))
            }
        }
    }
}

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
