package com.gorisse.thomas.willitfit.fit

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
    val caption: String get() = caption(null)
    fun caption(detail: String?): String = listOfNotNull(title, subtitle, detail, signature).joinToString(" · ")
}

internal fun bootPhotoDimensions(unit: LengthUnit, locale: Locale, vararg cm: Float): String =
    cm.joinToString(" × ") { formatBootNumber(it, unit) }.withDecimalSeparator(locale)

internal fun BootCar.shareProvenance(estimatedLabel: String, yoursLabel: String): String =
    buildList {
        addAll(sources.map { it.name })
        if (estimated.isNotEmpty()) add(estimatedLabel)
        if (yours.isNotEmpty()) add(yoursLabel)
    }.joinToString(" · ")

internal val BootVerdict.limitMeasure: BootMeasure
    get() = when (limit) {
        BootLimit.OPENING_WIDTH -> BootMeasure.OPENING_WIDTH
        BootLimit.OPENING_HEIGHT -> BootMeasure.OPENING_HEIGHT
        BootLimit.LENGTH -> if (rearSeatsDown) BootMeasure.SEATS_DOWN_LENGTH else BootMeasure.LENGTH
        BootLimit.WIDTH -> BootMeasure.WIDTH
        BootLimit.HEIGHT -> BootMeasure.HEIGHT
    }

/**
 * Put the margin first, then any other estimates used by the recommended carry.
 * A miss reports the seats-up obstruction even when another route nearly works.
 * Test each estimate alone at +5% (a few cm on a typical hatch) and warn only if
 * the normal checker finds a supported fit. This bound only affects the warning.
 */
internal fun BootCar.estimatesToCheck(
    verdict: BootVerdict,
    item: Dimensions,
    missing: Set<TapeTarget> = emptySet(),
): List<BootMeasure> {
    if (verdict.missing != null || estimated.isEmpty()) return emptyList()
    val unusedFloor = if (verdict.rearSeatsDown) BootMeasure.LENGTH else BootMeasure.SEATS_DOWN_LENGTH
    val limit = verdict.limitMeasure
    return BootMeasure.entries.filter { field ->
        if (field !in estimated || field in yours || field.target in boot.fallback || field.target in missing) {
            return@filter false
        }
        if (verdict.fits) field != unusedFloor
        else checkCarBoot(item, boot.relaxEstimate(field), missing).fits
    }.sortedByDescending { it == limit }
}

private fun Boot.relaxEstimate(field: BootMeasure): Boot {
    fun relaxed(cm: Float) = (cm + cm * 0.05f).coerceAtMost(Dimensions.MAX_CM)
    return when (field) {
        BootMeasure.OPENING_WIDTH -> copy(openingWidthCm = relaxed(openingWidthCm))
        BootMeasure.OPENING_HEIGHT -> copy(openingHeightCm = relaxed(openingHeightCm))
        BootMeasure.LENGTH -> copy(lengthCm = relaxed(lengthCm))
        BootMeasure.WIDTH -> copy(widthCm = relaxed(widthCm))
        BootMeasure.HEIGHT -> copy(heightCm = relaxed(heightCm))
        BootMeasure.SEATS_DOWN_LENGTH -> copy(seatsDownLengthCm = seatsDownLengthCm?.let(::relaxed))
    }
}

/** The margin belongs to one dimension. Keep any other estimates in a separate warning. */
internal fun BootVerdict.bootDetail(
    limitLabel: String,
    estimates: Map<BootMeasure, String>,
    estimatedLabel: String,
    verify: (Collection<String>) -> String,
): String {
    val estimatedLimit = estimates[limitMeasure]
    return when {
        estimates.isEmpty() -> limitLabel
        estimatedLimit == null -> "$limitLabel · ${verify(estimates.values)}"
        estimates.size == 1 -> verify(estimates.values)
        // The limiting estimate is the one most likely to reverse the verdict: check it first.
        else -> "$estimatedLimit ($estimatedLabel) · ${verify(estimates.values)}"
    }
}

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
