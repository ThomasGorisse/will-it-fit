package com.gorisse.thomas.willitfit.fit

import java.text.DecimalFormatSymbols
import java.util.Locale
import kotlin.math.roundToInt

/** Templates are supplied by Android resources; this formatter has no Android dependency. */
data class BootShareLabels(
    val fits: String,
    val misses: String,
    val diagonal: String,
    val seatsDown: String,
    val seatsDownDiagonal: String,
    val spare: String,
    val over: String,
    val signature: String,
    val just: String,
    val justSeatsDown: String,
    val justDiagonal: String,
    val justSeatsDownDiagonal: String,
)

data class BootShareText(val title: String, val subtitle: String, val signature: String) {
    val caption: String get() = "$title · $subtitle · $signature"
}

private fun String.withDecimalSeparator(locale: Locale) =
    replace('.', DecimalFormatSymbols.getInstance(locale).decimalSeparator)

internal fun bootPhotoDimensions(unit: LengthUnit, locale: Locale, vararg cm: Float): String =
    cm.joinToString(" × ") { formatBootNumber(it, unit) }.withDecimalSeparator(locale)

internal fun BootCar.shareProvenance(estimatedLabel: String, yoursLabel: String): String =
    buildList {
        addAll(sources.map { it.name })
        if (estimated.isNotEmpty()) add(estimatedLabel)
        if (yours.isNotEmpty()) add(yoursLabel)
    }.joinToString(" · ")

fun bootShareText(
    car: String, verdict: BootVerdict, unit: LengthUnit, labels: BootShareLabels, locale: Locale,
): BootShareText {
    // A 1.8 cm gap should not round up to the 2 cm threshold in the tight headline.
    val gap = if (verdict.isTight && unit == LengthUnit.CM && verdict.marginCm >= 1f) {
        val rounded = (verdict.marginCm * 10).roundToInt() / 10f
        if (rounded >= DoorVerdict.TIGHT_CM) "< ${formatLength(DoorVerdict.TIGHT_CM, unit)}"
        else "${formatBootNumber(rounded, unit)} ${unit.symbol}"
    } else formatMargin(verdict.marginCm, unit)
    val margin = gap.withDecimalSeparator(locale)
    // On a tight fit the clearance belongs in the headline, even for long model names.
    // The car takes the second line in its place.
    if (verdict.isTight) {
        val title = when {
            verdict.rearSeatsDown && verdict.diagonal -> labels.justSeatsDownDiagonal
            verdict.rearSeatsDown -> labels.justSeatsDown
            verdict.diagonal -> labels.justDiagonal
            else -> labels.just
        }
        return BootShareText("$title · $margin", car, labels.signature)
    }
    val template = when {
        !verdict.fits -> labels.misses
        verdict.rearSeatsDown && verdict.diagonal -> labels.seatsDownDiagonal
        verdict.rearSeatsDown -> labels.seatsDown
        verdict.diagonal -> labels.diagonal
        else -> labels.fits
    }
    return BootShareText(
        String.format(locale, template, car),
        String.format(locale, if (verdict.fits) labels.spare else labels.over, margin),
        labels.signature,
    )
}
