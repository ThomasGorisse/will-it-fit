package com.gorisse.thomas.willitfit.fit

import java.math.BigDecimal
import java.math.RoundingMode
import java.text.DecimalFormatSymbols
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

/** Where a set of dimensions came from. A two-point tape and a room scan will add their own. */
enum class DimensionSource {
    /** Typed by the user. */
    TYPED,

    /** A typical object, picked from the presets. */
    PRESET,
    // MEASURED: reserved for the AR tape measure (two points on the floor). Not built in v3.0.
}

/**
 * The one "dimensions" class of the app: width (left to right as you face the object), depth
 * (front to back) and height, in centimetres. Every screen reads and writes this type.
 */
data class Dimensions(
    val widthCm: Float,
    val depthCm: Float,
    val heightCm: Float,
    val source: DimensionSource = DimensionSource.TYPED,
    val presetId: String? = null,
) {
    val isValid: Boolean
        get() = listOf(widthCm, depthCm, heightCm).all { it.isFinite() && it in MIN_CM..MAX_CM }

    fun withWidth(cm: Float) = copy(widthCm = cm, source = DimensionSource.TYPED)
    fun withDepth(cm: Float) = copy(depthCm = cm, source = DimensionSource.TYPED)
    fun withHeight(cm: Float) = copy(heightCm = cm, source = DimensionSource.TYPED)

    companion object {
        const val MIN_CM = 1f
        const val MAX_CM = 1000f
    }
}

// Legacy Float inch conversions and newly parsed inches can differ by one Float step
// (at most 0.0000611 cm up to MAX_CM). Keep the 0.0004 cm gaps in shared checks distinct.
internal const val FIT_TOLERANCE_CM = 0.0001f

internal fun fitGap(cm: Float): Float = if (abs(cm) <= FIT_TOLERANCE_CM) 0f else cm

enum class LengthUnit(val symbol: String) {
    CM("cm"),
    INCH("in");

    fun toCm(value: Float): Float = toCm(value.toDouble())
    internal fun toCm(value: Double): Float = (if (this == CM) value else value * CM_PER_INCH_EXACT).toFloat()
    fun fromCm(cm: Float): Float = if (this == CM) cm else cm / CM_PER_INCH

    companion object {
        internal const val CM_PER_INCH_EXACT = 2.54
        const val CM_PER_INCH = CM_PER_INCH_EXACT.toFloat()

        /** Inches where the locale lives with them (US, Liberia, Myanmar), centimetres elsewhere. */
        fun defaultFor(locale: Locale): LengthUnit =
            if (locale.country in setOf("US", "LR", "MM")) INCH else CM
    }
}

/**
 * Reads a length typed in [unit] and returns it in centimetres, or null when it is not a
 * usable positive number. Accepts a comma or a point as decimal separator, spaces, and a
 * trailing unit ("220 cm", "86,5in", "34\"").
 */
fun parseLength(text: String, unit: LengthUnit): Float? {
    val input = text.trim().lowercase(Locale.ROOT)
    val suffix = listOf("cm", "in", "\"").firstOrNull { input.endsWith(it) }
    val writtenUnit = when (suffix) {
        "cm" -> LengthUnit.CM
        "in", "\"" -> LengthUnit.INCH
        else -> unit
    }
    val cleaned = input.removeSuffix(suffix.orEmpty())
        .replace(" ", "").replace(' '.toString(), "")
        .replace(',', '.').replace('\u066B', '.')
    if (cleaned.isEmpty() || cleaned.count { it == '.' } > 1) return null
    if (!cleaned.all { it.isDigit() || it == '.' }) return null
    // Round only once, in centimetres. A Float in inches cannot represent every stored clearance.
    val value = cleaned.toDoubleOrNull() ?: return null
    return writtenUnit.toCm(value).takeIf { it > 0f && it.isFinite() }
}

/** Ungrouped measurement text only. Keep every digit and the original cursor offsets. */
internal fun String.withDecimalSeparator(locale: Locale): String {
    val separator = DecimalFormatSymbols.getInstance(locale).decimalSeparator
    return replace('.', separator).replace(',', separator).replace('\u066B', separator)
}

/** Display whole units only; the stored centimetres and verdict calculations stay unchanged. */
fun formatNumber(cm: Float, unit: LengthUnit): String = unit.fromCm(cm).roundToInt().toString()

private fun measurementNumber(cm: Float, unit: LengthUnit): BigDecimal = when (unit) {
    LengthUnit.CM -> BigDecimal(cm.toString())
    LengthUnit.INCH -> BigDecimal.valueOf(cm.toDouble() / LengthUnit.CM_PER_INCH_EXACT)
}

/** Round to hundredths while keeping a valid measurement valid when pasted back into its field. */
fun formatFieldNumber(cm: Float, unit: LengthUnit, range: ClosedFloatingPointRange<Float>? = null): String {
    val low = maxOf(Dimensions.MIN_CM, range?.start ?: Dimensions.MIN_CM)
    val high = minOf(Dimensions.MAX_CM, range?.endInclusive ?: Dimensions.MAX_CM)
    val number = measurementNumber(cm, unit)
    val rounded = number.setScale(2, RoundingMode.HALF_UP)
    val parsed = unit.toCm(rounded.toDouble())
    if (cm !in low..high || parsed in low..high) return rounded.stripTrailingZeros().toPlainString()
    // A general field can round inward (1 cm displays as 0.4 in). At a field-specific
    // limit, keep the exact value so pasting it back preserves the measurement.
    if (range == null) {
        val inward = number.setScale(2, if (parsed > high) RoundingMode.FLOOR else RoundingMode.CEILING)
        return inward.stripTrailingZeros().toPlainString()
    }
    return formatMeasurementNumber(cm, unit)
}

/** Use the fewest decimals that recover the stored measurement. */
internal fun formatMeasurementNumber(cm: Float, unit: LengthUnit): String {
    val number = measurementNumber(cm, unit)
    for (scale in 0 until number.scale()) {
        val candidate = number.setScale(scale, RoundingMode.HALF_UP)
        if (unit.toCm(candidate.toDouble()) == cm) return candidate.toPlainString()
    }
    return number.stripTrailingZeros().toPlainString()
}

/**
 * A length a field can take: [parseLength], within [Dimensions.MIN_CM]..[Dimensions.MAX_CM].
 * "0.1" or "5000" parse, but no object or door has that size: the field shows them as errors.
 */
fun parseUsableLength(text: String, unit: LengthUnit): Float? =
    parseLength(text, unit)?.takeIf { it in Dimensions.MIN_CM..Dimensions.MAX_CM }

/** "220 cm", "87 in". */
fun formatLength(cm: Float, unit: LengthUnit): String = "${formatNumber(cm, unit)} ${unit.symbol}"

/**
 * A door margin, without its sign: like [formatLength], except that a gap under one unit keeps
 * its tenth. A 78.4 cm object and a 78 cm door read "too big by 0.4 cm", not "by 0 cm"; the same
 * holds in inches ("0.2 in", never "0 in" next to a cross).
 *
 * A gap too small for a tenth reads "< 0.1 cm": 0.01 cm is not shown ten times what it is, and
 * "0" is only an exact touch. Spare room or too big is said by the words or the sign around it.
 */
fun formatMargin(cm: Float, unit: LengthUnit): String {
    val tenths = (abs(unit.fromCm(cm)) * 10f).roundToInt()
    return when {
        tenths == 0 && cm != 0f -> "< 0.1 ${unit.symbol}"
        tenths in 1..9 -> "0.$tenths ${unit.symbol}"
        else -> formatLength(abs(cm), unit)
    }
}

/**
 * A margin with its sign, "+12 cm" or "−0.4 cm", for a list where a mark or a colour already
 * says whether it goes through. A gap too small for a tenth has no sign: "✓ < 0.1 cm", never
 * "+< 0.1 cm". [over]: the margin is by how much it is too big.
 */
fun formatSignedMargin(cm: Float, unit: LengthUnit, over: Boolean = cm < 0f): String {
    val margin = formatMargin(cm, unit)
    return if (margin.startsWith("<")) margin else (if (over) "−" else "+") + margin
}

/** "220 × 95 × 85 cm" — width × depth × height. */
fun formatDimensions(d: Dimensions, unit: LengthUnit): String =
    "${formatNumber(d.widthCm, unit)} × ${formatNumber(d.depthCm, unit)} × ${formatNumber(d.heightCm, unit)} ${unit.symbol}"

/** The box in metres, width along X, height along Y, depth along Z, as SceneView measures it. */
fun Dimensions.toSize(): io.github.sceneview.math.Size =
    io.github.sceneview.math.Size(widthCm / 100f, heightCm / 100f, depthCm / 100f)
