package com.gorisse.thomas.willitfit.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.gorisse.thomas.willitfit.R
import com.gorisse.thomas.willitfit.fit.Legs
import com.gorisse.thomas.willitfit.fit.LengthUnit
import com.gorisse.thomas.willitfit.fit.formatNumber

/**
 * Under a "no" that legs would turn into a "yes": how tall they must be, and the check without them.
 * It asks rather than promises, since the app cannot know that they come off.
 */
@Composable
internal fun LegsOffer(neededCm: Float, unit: LengthUnit, onTakeOff: () -> Unit) {
    val c = StudioTheme.colors
    Surface(
        color = c.surfaceHigh, contentColor = c.text, shape = StudioTokens.Shape.Md, border = c.outlineDecorative,
        modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
    ) {
        Column(Modifier.padding(16.dp)) {
            Column(Modifier.semantics(mergeDescendants = true) {}) {
                Text(stringResource(R.string.legs_question), style = MaterialTheme.typography.titleMedium)
                Text(
                    stringResource(R.string.legs_offer, "${formatNumber(neededCm, unit)} ${unit.symbol}"),
                    style = MaterialTheme.typography.bodyMedium,
                    color = c.textSecondary,
                    modifier = Modifier.padding(top = 2.dp),
                )
            }
            Spacer(Modifier.height(12.dp))
            StudioPrimaryButton(
                text = stringResource(R.string.legs_check),
                onClick = onTakeOff,
                modifier = Modifier.fillMaxWidth().testTag("legs_off"),
            )
        }
    }
}

/**
 * The object is checked without its legs: their height, in the colour of an estimate until the
 * person sets their own ([guessed]), and the way back. A guess taller than usual is not called
 * typical: the card says it is [enough] for a yes, or nothing.
 */
@Composable
internal fun LegsOffCard(
    legsCm: Float, rangeCm: ClosedFloatingPointRange<Float>, guessed: Boolean, enough: Boolean, unit: LengthUnit,
    onChange: (Float) -> Unit, onPutBack: () -> Unit,
) {
    val c = StudioTheme.colors
    val step = unit.toCm(1f)
    // From the whole number shown, so that a shared 11.6 cm goes to 11 or 13, not 10.6.
    val shown = kotlin.math.round(unit.fromCm(legsCm))
    fun stepped(by: Int) = ((shown + by) * step).takeIf { it >= rangeCm.start - 0.01f && it <= rangeCm.endInclusive + 0.01f }
    Surface(
        color = if (guessed) c.estContainer else c.surfaceHigh,
        contentColor = if (guessed) c.onEstContainer else c.text,
        shape = StudioTokens.Shape.Md,
        border = if (guessed) BorderStroke(StudioTokens.Elevation.Hairline, c.estBorder) else c.outlineDecorative,
        modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
    ) {
        Column(Modifier.padding(start = 16.dp, end = 12.dp, top = 12.dp, bottom = 4.dp)) {
            // The stepper goes under its label when large text leaves it no room beside.
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalArrangement = Arrangement.spacedBy(8.dp),
                itemVerticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    stringResource(R.string.legs_height),
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(end = 8.dp),
                )
                Surface(color = c.surface, contentColor = c.text, shape = StudioTokens.Shape.Pill, border = c.outlineUseful) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = { stepped(-1)?.let(onChange) }, enabled = stepped(-1) != null) {
                            Icon(Icons.Outlined.Remove, contentDescription = stringResource(R.string.legs_lower))
                        }
                        Text(
                            "${shown.toInt()} ${unit.symbol}",
                            style = MaterialTheme.typography.titleMedium,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.widthIn(min = 48.dp).semantics { liveRegion = LiveRegionMode.Polite },
                        )
                        IconButton(onClick = { stepped(1)?.let(onChange) }, enabled = stepped(1) != null) {
                            Icon(Icons.Outlined.Add, contentDescription = stringResource(R.string.legs_higher))
                        }
                    }
                }
            }
            val note = when {
                !guessed -> null
                legsCm == Legs.typicalCm(unit) -> R.string.legs_typical
                enough -> R.string.legs_offer
                else -> null
            }
            if (note != null) Text(
                stringResource(note, "${formatNumber(legsCm, unit)} ${unit.symbol}"),
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(top = 4.dp),
            )
            TextAction(text = stringResource(R.string.legs_put_back), onClick = onPutBack)
        }
    }
}
