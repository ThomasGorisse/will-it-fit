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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.gorisse.thomas.willitfit.fit.LengthUnit
import com.gorisse.thomas.willitfit.fit.formatFieldNumber
import com.gorisse.thomas.willitfit.fit.parseUsableLength

/** One length field per side. [values] in centimetres; [onChange] gets a parsed value or nothing. */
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
) {
    val valid = remember { mutableStateMapOf<Int, Boolean>() }
    val allValid = labels.indices.all { valid[it] != false }
    LaunchedEffect(allValid) { onValidChange(allValid) }
    val focus = LocalFocusManager.current
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        labels.forEachIndexed { i, label ->
            val external = values[i]
            var text by remember { mutableStateOf(formatFieldNumber(external, unit)) }
            // A preset or a unit change rewrites the field, unless it already says the same.
            LaunchedEffect(external, unit) {
                if (parseUsableLength(text, unit)?.let { formatFieldNumber(it, unit) } != formatFieldNumber(external, unit)) {
                    text = formatFieldNumber(external, unit)
                }
            }
            // Out of range ("0.1", "5000") is an error too: the answer would be about no real object.
            val error = parseUsableLength(text, unit) == null
            LaunchedEffect(error) { valid[i] = !error }
            Box(Modifier.weight(1f)) {
                OutlinedTextField(
                    readOnly = readOnly,
                    value = text,
                    onValueChange = { t ->
                        text = t
                        parseUsableLength(t, unit)?.let { onChange(i, it) }
                    },
                    label = {
                        Text(label, maxLines = 1, softWrap = false,
                            autoSize = TextAutoSize.StepBased(minFontSize = 10.sp, maxFontSize = LocalTextStyle.current.fontSize))
                    },
                    suffix = { Text(unit.symbol) },
                    singleLine = true,
                    isError = error,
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
