package com.gorisse.thomas.willitfit.fit

import java.text.Normalizer

/**
 * The sides a piece of text gives, in centimetres; null where it gives none. Read from what a
 * person shares or selects in a listing ("Dimensions: 223 x 98 x 83 cm", "Largeur : 223 cm",
 * "87\"W x 37\"D x 33\"H"), in the app's six languages, and in Russian and Ukrainian ("600мм ×
 * 400мм", "Ширина: 60 см"). Nothing is fetched: the text is all.
 */
data class TextSizes(val widthCm: Float?, val depthCm: Float?, val heightCm: Float?) {
    val count: Int get() = listOfNotNull(widthCm, depthCm, heightCm).size

    /** [dims] with the sides found here, typed in: the rest stay as they were. */
    fun applyTo(dims: Dimensions): Dimensions = Dimensions(
        widthCm = widthCm ?: dims.widthCm,
        depthCm = depthCm ?: dims.depthCm,
        heightCm = heightCm ?: dims.heightCm,
        source = DimensionSource.TYPED,
        presetId = null,
    )
}

/**
 * Finds the object's sizes in [text]. A number without a unit is in [defaultUnit].
 *
 * - A run of three numbers joined by "x", "×" or "by" is width × depth × height, unless letters
 *   say otherwise, on the numbers ("98P x 223L x 83H") or as an order ("(W x D x H)").
 * - Otherwise named sides: "Hauteur : 83 cm", "H 83", "83 cm high", "83 cm de haut".
 * - A run of two numbers ("160 x 200", a bed) is width × depth, unless named.
 *
 * A side outside [Dimensions.MIN_CM]..[Dimensions.MAX_CM] is left out and the others stand: a
 * rug is "160 x 230 x 0,5 cm". A side of a run of three that cannot be read at all gives nothing:
 * the two others would sit beside a third left from the object before.
 *
 * A whole page is read, up to [MAX_SIZE_TEXT_LENGTH] characters, in a time that grows with its
 * length and no faster. Null when no side is found.
 */
fun sizesFromText(text: String, defaultUnit: LengthUnit): TextSizes? = sizesFromText(text, defaultUnit, Visits())

/**
 * How many times a reading looked at a token: each turn of each loop over the text. The tests
 * hold it to a bound that grows with the text and no faster, without a clock.
 */
internal class Visits { var count = 0 }

internal fun sizesFromText(text: String, defaultUnit: LengthUnit, visits: Visits): TextSizes? {
    val tokens = tokenize(bounded(text), visits) ?: return null
    val chains = chains(tokens, visits)
    val order = orderHint(tokens, visits)
    val sides = arrayOfNulls<Float>(3)

    fun put(role: Role, cm: Float) {
        if (cm !in Dimensions.MIN_CM..Dimensions.MAX_CM) return
        val i = role.index
        if (sides[i] == null) sides[i] = cm
    }

    val three = chains.firstOrNull { it.size == 3 }
    if (three != null) {
        for ((role, item) in assign(three, order)) {
            val cm = item.cm(three, defaultUnit)
            // Not a number ("1/0"), or a mark that gives no size as a decimal one or as thousands.
            val unreadable = !cm.isFinite() ||
                (item.num.thousands != null && cm !in Dimensions.MIN_CM..Dimensions.MAX_CM)
            if (unreadable) return null
            put(role, cm)
        }
    } else {
        named(tokens, visits).forEach { (role, m) -> put(role, m.cm(defaultUnit)) }
        chains.firstOrNull { it.size == 2 }?.let { two ->
            assign(two, order).forEach { (role, item) -> put(role, item.cm(two, defaultUnit)) }
        }
    }
    val found = TextSizes(sides[0], sides[1], sides[2])
    return found.takeIf { it.count > 0 }
}

// ---------------------------------------------------------------------------------------------

/** How much of a text is read, in UTF-16 units as on iOS: a whole product page and more. */
const val MAX_SIZE_TEXT_LENGTH = 200_000

/**
 * The part of [text] that is read: whole lines, so that no run of sizes is cut in two. A text
 * that long without a line break is cut at a space, and whatever run the cut falls in is left
 * dangling on a "x": it is not read, rather than read short.
 */
private fun bounded(text: String): String {
    if (text.length <= MAX_SIZE_TEXT_LENGTH) return text
    val head = text.substring(0, MAX_SIZE_TEXT_LENGTH)
    val line = head.lastIndexOf('\n')
    if (line > 0) return head.substring(0, line)
    val space = head.lastIndexOf(' ')
    return (if (space > 0) head.substring(0, space) else head) + " x"
}

/** Which side a word names. LENGTH is the long side of a listing: width, or depth beside WIDTH. */
private enum class Role(val index: Int) { WIDTH(0), DEPTH(1), HEIGHT(2), LENGTH(0) }

private sealed interface Token {
    /** [thousands]: what "1.200" or "1,200" is worth if its unit turns out to be millimetres. */
    data class Num(val value: Float, val thousands: Float? = null) : Token
    data class Per(val cmPer: Float) : Token
    data class Label(val role: Role, val letter: Boolean) : Token
    /** A Cyrillic letter that names a side only inside a written order ("Ш х Г х В"): alone, "в" is "in". */
    data class Mark(val role: Role) : Token
    /** A unit heading the numbers after it, on none of them: "Размеры, мм: 600х400", "Dimensions (cm): …". */
    data class Head(val cmPer: Float) : Token
    /** A number a reference points away from ("60 см. фото"): no size, but still a number to the words beside it. */
    data object Ref : Token
    /** A line break or sentence end: separates runs and label/value pairs. */
    data object Break : Token
    data object Times : Token
    data object Other : Token
}

private const val CM_PER_MM = 0.1f

/**
 * A number in centimetres once its unit is known. "1.200" is 1.2 in metres and twelve hundred in
 * millimetres, where nobody writes thousandths: the unit of a run often comes after its last
 * number ("1.200 x 600 x 750 mm"), so the mark is read here and not with the digits.
 */
private fun inCm(value: Float, thousands: Float?, cmPer: Float): Float =
    (if (cmPer == CM_PER_MM) thousands ?: value else value) * cmPer

/** Accents and other marks removed, lower case: how the text is read, and so how its words are kept. */
private fun fold(text: String): String =
    Normalizer.normalize(text, Normalizer.Form.NFD).replace(COMBINING_MARKS, "").lowercase()

private val COMBINING_MARKS = Regex("\\p{Mn}+")

/**
 * Units in Cyrillic, Russian and Ukrainian. Glued to a digit after them they are not read: "12 м2"
 * is square metres, and "1м80" is not how these listings write a length.
 */
private val CYRILLIC_UNITS: Map<String, Float> = buildMap {
    listOf("см", "сантиметр", "сантиметра", "сантиметров", "сантиметри", "сантиметрів").forEach { put(fold(it), 1f) }
    listOf("мм", "миллиметр", "миллиметра", "миллиметров", "міліметр", "міліметра", "міліметри", "міліметрів")
        .forEach { put(fold(it), CM_PER_MM) }
    listOf("м", "метр", "метра", "метров", "метри", "метрів").forEach { put(fold(it), 100f) }
}

private val UNITS: Map<String, Float> = buildMap {
    listOf("cm", "cms", "centimetre", "centimetres", "centimeter", "centimeters", "zentimeter", "centimetri", "centimetro", "centimetros")
        .forEach { put(it, 1f) }
    listOf("mm", "millimetre", "millimetres", "millimeter", "millimeters", "millimetri", "milimetros").forEach { put(it, CM_PER_MM) }
    listOf("m", "metre", "metres", "meter", "meters", "metri", "metro", "metros").forEach { put(it, 100f) }
    listOf("in", "inch", "inches", "pouce", "pouces", "zoll", "pulgada", "pulgadas", "pollici", "pollice", "polegada", "polegadas")
        .forEach { put(it, LengthUnit.CM_PER_INCH) }
    listOf("ft", "feet", "foot").forEach { put(it, 30.48f) }
    putAll(CYRILLIC_UNITS)
}

/** Whole words naming a side, accents removed, in the six languages, Russian and Ukrainian. */
private val WORDS: Map<String, Role> = buildMap {
    listOf("width", "wide", "largeur", "large", "larg", "breite", "breit", "ancho", "anchura", "larghezza", "largh", "largura")
        .forEach { put(it, Role.WIDTH) }
    listOf("depth", "deep", "profondeur", "profond", "prof", "tiefe", "tief", "fondo", "profundidad", "profondita", "profundidade")
        .forEach { put(it, Role.DEPTH) }
    listOf("height", "high", "tall", "hauteur", "haut", "hohe", "hoehe", "hoch", "alto", "altura", "altezza")
        .forEach { put(it, Role.HEIGHT) }
    listOf("length", "long", "longueur", "lange", "laenge", "largo", "longitud", "lunghezza", "comprimento", "comp")
        .forEach { put(it, Role.LENGTH) }
    // Russian, then Ukrainian: the word, "шириной" as in "шириной 60 см", and the short form.
    listOf("ширина", "шириной", "шириною", "шир").forEach { put(fold(it), Role.WIDTH) }
    listOf("глубина", "глубиной", "глуб", "глибина", "глибиною", "глиб").forEach { put(fold(it), Role.DEPTH) }
    listOf("высота", "высотой", "выс", "висота", "висотою", "вис").forEach { put(fold(it), Role.HEIGHT) }
    listOf("длина", "длиной", "довжина", "довжиною", "довж").forEach { put(fold(it), Role.LENGTH) }
}

/** Single letters naming a side: W/B width, D/P/T depth, H height, L length. */
private val LETTERS: Map<String, Role> = mapOf(
    "w" to Role.WIDTH, "b" to Role.WIDTH,
    "d" to Role.DEPTH, "p" to Role.DEPTH, "t" to Role.DEPTH,
    "h" to Role.HEIGHT,
    "l" to Role.LENGTH,
)

/** Cyrillic letters of a written order, "ШхГхВ" or "ДхШхВ": Ш width, Г depth, В height, Д length. */
private val MARKS: Map<String, Role> = mapOf("ш" to Role.WIDTH, "г" to Role.DEPTH, "в" to Role.HEIGHT, "д" to Role.LENGTH)

private val ORDER_LETTERS: Map<String, Role> = LETTERS + MARKS

/** Signs that join sizes, alone or glued to a word: Latin x and Cyrillic х. */
private val TIMES_SIGNS = charArrayOf('x', 'х')

private val TIMES_WORDS = setOf("x", "by", "х")

/**
 * Units written as symbols: only these head a run or take a glued Cyrillic х ("600ммх 400").
 * A whole word ending in х is a word: "в сантиметрах" is "in centimetres".
 */
private val CYRILLIC_UNIT_SYMBOLS = setOf("мм", "см", "м")
private val UNIT_SYMBOLS = setOf("mm", "cm", "m", "in", "ft") + CYRILLIC_UNIT_SYMBOLS

/**
 * Unit symbols accepted as a bracketed heading ("(мм)", "(mm.)", "(in)"): excludes "m" / "м"
 * because "(M)" / "(М)" before bare numbers is a Medium clothing/product size, not metres.
 */
private val BRACKET_HEADING_UNITS = setOf("мм", "см", "mm", "cm", "in")

/** Cyrillic unit symbols accepted after a heading preposition ("в мм:", "(в см)", "у мм:"). */
private val PREP_HEADING_UNITS = setOf("мм", "см")
private val HEADING_PREPOSITIONS = setOf("в", "у")

/**
 * References: "see", pointing at a picture or a table, never a size; the number right before one
 * is not a size either. Ukrainian "див." and the whole verbs always are. Russian "см." is
 * centimetres too: it is "see" only before what to see ([SEEN]), after at most one small word
 * ([SEE_PREPOSITIONS]) and on the same line. "60 см. без упаковки" stays 60 centimetres.
 */
private val SEE_WORDS: Set<String> = setOf("див", "дивись", "дивіться", "смотри", "смотрите").map(::fold).toSet()

private const val SEE_OR_CM = "см"

private val SEEN: Set<String> = setOf(
    "фото", "фотографию", "фотографии", "таблицу", "таблица", "таблице", "таблицы", "рис", "рисунок", "рисунке",
    "схему", "схема", "схеме", "чертеж", "чертёж", "ниже", "выше", "описание", "описании",
    "таблицю", "таблиця", "таблиці", "малюнок", "малюнку", "схемі", "креслення", "нижче", "вище", "опис", "описі",
).map(::fold).toSet()

private val SEE_PREPOSITIONS: Set<String> = setOf("в", "во", "на", "по", "у")

/** The most a number before lettered sizes can be and still be how many there are, not a size. */
private const val MAX_COUNT = 10f

/** Small words between a size and its name, skipped: "83 cm de haut", "Largeur de 223 cm", "Ширина предмета 60 см". */
private val FILLERS = setOf("de", "di", "of", "em") + setOf("предмета", "товара", "изделия", "товару", "виробу").map(::fold)

/**
 * Digits of any script and full-width forms as their plain ones: "１２０ｘ６０ｃｍ" and "١٢٠" read
 * like "120x60cm" and "120". Not a compatibility normalisation of the whole text: the "²" of
 * "12m²" is not a digit. Every horizontal space, no-break and thin ones included, is a plain one:
 * "1 200 мм" is twelve hundred millimetres, however narrow its spaces.
 */
private fun plainForms(text: String): String {
    val out = StringBuilder(text.length)
    var i = 0
    while (i < text.length) {
        val cp = text.codePointAt(i)
        i += Character.charCount(cp)
        when {
            cp < 0x80 -> out.append(cp.toChar())
            Character.isDigit(cp) -> out.append('0' + Character.digit(cp, 10))
            cp in 0xFF01..0xFF5E -> out.append((cp - 0xFEE0).toChar()) // full-width letters and signs
            Character.getType(cp) == Character.SPACE_SEPARATOR.toInt() -> out.append(' ') // no-break, thin, ideographic…
            cp == 0x066B -> out.append('.') // Arabic decimal mark
            cp == 0x066C -> out.append(',') // Arabic thousands mark
            else -> out.appendCodePoint(cp)
        }
    }
    return out.toString()
}

/** Only these are digits past [plainForms]: what [String.toFloat] reads. */
private fun Char.isPlainDigit(): Boolean = this in '0'..'9'

private fun Char.isLineBreak(): Boolean =
    this == '\n' || this == '\r' || this == '\u0085' || this == '\u2028' || this == '\u2029'

private fun tokenize(text: String, visits: Visits): List<Token>? {
    // Keep case before lowercasing 1-to-1 so sentence ends (". " + capital) stay visible.
    val cased = Normalizer.normalize(plainForms(text), Normalizer.Form.NFD)
        .replace(COMBINING_MARKS, "")
        .replace('″', '"').replace('”', '"').replace('“', '"').replace("''", "\"")
    val s = String(CharArray(cased.length) { cased[it].lowercaseChar() })
    val out = mutableListOf<Token>()
    var i = 0
    while (i < s.length) {
        visits.count++
        val c = s[i]
        when {
            c.isPlainDigit() -> {
                val (num, end) = number(s, i)
                val value = num.value
                out += num
                // "1m80": metres and centimetres in one, the way French listings write them.
                val metres = METRES_CM.matchAt(s, end)
                if (metres != null && !s.startsWith("mm", end)) {
                    val cmPart = metres.groupValues[1].let { if (it.length == 1) it.toFloat() * 10f else it.toFloat() }
                    out[out.lastIndex] = Token.Num(value + cmPart / 100f)
                    out += Token.Per(100f)
                    i = metres.range.last + 1
                } else {
                    i = end
                }
            }
            c.isLetter() -> {
                var j = i
                while (j < s.length && s[j].isLetter()) j++
                val w = s.substring(i, j)
                if (isReference(w, s, j)) {
                    // The number right before it, with only spaces between: "60 см. фото", not "60. См. фото".
                    var b = i - 1
                    while (b >= 0 && s[b] == ' ') b--
                    if (out.lastOrNull() is Token.Num && b >= 0 && s[b].isPlainDigit()) out[out.lastIndex] = Token.Ref
                    out += Token.Other
                } else if (isCyrillicMetreAbbrev(w, s, j)) {
                    // "м. Київ" (city), "м. Киевская" (metro): never a unit.
                    out += Token.Other
                } else {
                    var k = j
                    while (k < s.length && s[k] == ' ') k++
                    val heading = headingUnit(w, s, i, j, out)
                    if (heading != null) {
                        out += Token.Head(heading)
                    } else {
                        word(
                            w = w,
                            gluedToDigitBefore = i > 0 && s[i - 1].isPlainDigit(),
                            followedByDigit = j < s.length && s[j].isPlainDigit(),
                            digitAfterSpaces = k < s.length && s[k].isPlainDigit(),
                            out = out,
                        )
                    }
                }
                i = j
            }
            c == '×' || c == '✕' || c == '✖' || c == '*' -> { out += Token.Times; i++ }
            c == '\'' || c == '’' || c == '′' -> { out += Token.Per(30.48f); i++ }
            c == '"' -> { out += Token.Per(LengthUnit.CM_PER_INCH); i++ }
            c.isLineBreak() -> { out += Token.Break; i++ }
            c == '.' -> {
                // Sentence end: a period followed by a capital letter or a line break.
                var k = i + 1
                while (k < s.length && (s[k] == ' ' || s[k] == '\t')) k++
                if (k < cased.length && (cased[k].isUpperCase() || cased[k].isLineBreak())) out += Token.Break
                i++
            }
            c.isWhitespace() || c == ':' || c == '=' || c == '(' || c == ')' -> i++
            else -> { out += Token.Other; i++ }
        }
    }
    // Collapse feet and inches before either chains or named sides can start at the inch part.
    // Into a new list, read once: taking tokens out of the middle of a list costs its length each time.
    val folded = ArrayList<Token>(out.size)
    var k = 0
    while (k < out.size) {
        visits.count++
        val mark = out[k] as? Token.Mark
        if (mark != null) {
            // A side in a written order, joined by a sign to another side: "Ш х Г х В"; or on a
            // number of a run: "Ш 60 х Г 40 х В 50 см". Else a word: "в 2 цветах", "д. 5".
            fun side(at: Int) = out.getOrNull(at).let { it is Token.Mark || it is Token.Label }
            val unitAfter = if (out.getOrNull(k + 2) is Token.Per) 1 else 0
            val onRun = out.getOrNull(k + 1) is Token.Num &&
                (out.getOrNull(k - 1) == Token.Times || out.getOrNull(k + 2 + unitAfter) == Token.Times)
            val joined = (out.getOrNull(k - 1) == Token.Times && side(k - 2)) ||
                (out.getOrNull(k + 1) == Token.Times && side(k + 2)) || onRun
            folded += if (joined) Token.Label(mark.role, letter = true) else Token.Other
            k++
            continue
        }
        val feet = out[k] as? Token.Num
        if (feet != null && out.getOrNull(k + 1) == Token.Per(30.48f)) {
            var next = k + 2
            while (out.getOrNull(next) == Token.Other) { next++; visits.count++ }
            val inches = out.getOrNull(next) as? Token.Num
            if (inches != null) {
                if (next != k + 2 || !inches.value.isFinite() ||
                    out.getOrNull(next + 1) != Token.Per(LengthUnit.CM_PER_INCH)) return null
                folded += Token.Num(feet.value * 12f + inches.value)
                k += 3 // the feet, their mark and the inches; the inch mark stays as the unit
                continue
            }
        }
        folded += out[k]
        k++
    }
    return folded
}

private val METRES_CM = Regex("m(\\d{1,2})(?![\\d.,])")
private val MIXED_FRACTION = Regex("(\\d+) (\\d+)/(\\d+)")
private val FRACTION = Regex("(\\d+)/(\\d+)")
private val SPACED_THOUSANDS = Regex("(\\d{1,3}) (\\d{3})(?![\\d.,/])")
// At most three groups of thousands: a longer list of numbers ("1,200,300,400,…") must not be
// read to its end from each of its numbers.
private val GROUPED_DECIMAL =
    Regex("([1-9]\\d{0,2})(?:((?:\\.\\d{3}){1,3}),|((?:,\\d{3}){1,3})\\.)(\\d+)(?!\\d|[.,]\\d)")

/**
 * The number at [start] in [s], and where it ends: "83", "2,23", "35 1/2", "1 200" and
 * "1.200,50" are each one number. A fraction is never read alone: in "35 1/2\"W" the "2" is not a width.
 */
private fun number(s: String, start: Int): Pair<Token.Num, Int> {
    MIXED_FRACTION.matchAt(s, start)?.let { m ->
        val (whole, top, bottom) = m.destructured
        return Token.Num(whole.toFloat() + top.toFloat() / bottom.toFloat()) to m.range.last + 1
    }
    FRACTION.matchAt(s, start)?.let { m ->
        val (top, bottom) = m.destructured
        return Token.Num(top.toFloat() / bottom.toFloat()) to m.range.last + 1
    }
    // "1.200,50" or "1,200.50": thousands and a decimal part, each with its own mark, are one
    // number. Read in two, the "50" would start a run of its own. Not "1 200,50": a space before
    // a decimal number is as often a count before a size ("Lot de 2 152,4 x 213,4 cm").
    GROUPED_DECIMAL.matchAt(s, start)?.let { m ->
        val g = m.groupValues
        val whole = g[1] + (g[2] + g[3]).filter { it.isPlainDigit() }
        return Token.Num("$whole.${g[4]}".toFloat()) to m.range.last + 1
    }
    // "1 200 x 600 x 750 mm": a space between thousands.
    SPACED_THOUSANDS.matchAt(s, start)?.let { m ->
        return Token.Num((m.groupValues[1] + m.groupValues[2]).toFloat()) to m.range.last + 1
    }
    var j = start
    while (j < s.length && s[j].isPlainDigit()) j++
    val whole = j - start
    var decimals = 0
    if (j + 1 < s.length && (s[j] == ',' || s[j] == '.') && s[j + 1].isPlainDigit()) {
        j++
        while (j < s.length && s[j].isPlainDigit()) { j++; decimals++ }
    }
    val value = s.substring(start, j).replace(',', '.').toFloat()
    // "1.200" or "1,200": one to three digits, a mark, three digits. Not "0.750".
    val thousands = if (whole in 1..3 && decimals == 3 && s[start] != '0') {
        (s.substring(start, start + whole) + s.substring(j - 3, j)).toFloat()
    } else null
    return Token.Num(value, thousands) to j
}

/**
 * The unit of a heading rather than of a number, or null:
 * - a Cyrillic symbol after a comma ("Размеры, мм: 600х400х500", "Ширина, см: 60");
 * - a Cyrillic мм/см after "в" or "у", bare or in brackets ("в мм:", "(в мм)", "у см");
 * - мм/см/mm/cm/in alone in brackets, with an optional trailing period ("(мм.)", "(mm)").
 *
 * Not after a number: "60 x 40 (см)" is the run's own unit. "(M)" / "(М)" is excluded (size Medium).
 * A Latin symbol after a comma is not one: ", in 120 x 60" is as often "in". Any heading comma or
 * preposition already pushed onto [out] is removed so [named] sees the heading beside its label.
 */
private fun headingUnit(w: String, s: String, start: Int, end: Int, out: MutableList<Token>): Float? {
    if (w !in UNIT_SYMBOLS || out.lastOrNull() is Token.Num) return null
    var b = start - 1
    while (b >= 0 && (s[b] == ' ' || s[b] == '\t')) b--
    val before = s.getOrNull(b)
    if (before == ',' && w in CYRILLIC_UNITS && out.lastOrNull() == Token.Other) {
        out.removeAt(out.lastIndex)
        return UNITS.getValue(w)
    }
    // "в мм:", "(в мм)", "у см", "(у мм.)": preposition + мм/см.
    if (w in PREP_HEADING_UNITS && b >= 0 && s[b].isLetter()) {
        var p = b
        while (p > 0 && s[p - 1].isLetter()) p--
        val prev = s.substring(p, b + 1)
        val prevTok = out.lastOrNull()
        val beforePrevTok = out.getOrNull(out.lastIndex - 1)
        val isPrepTok = (prev == "в" && prevTok == Token.Mark(Role.HEIGHT)) || (prev == "у" && prevTok == Token.Other)
        if (prev in HEADING_PREPOSITIONS && isPrepTok && beforePrevTok != Token.Times && beforePrevTok !is Token.Num) {
            out.removeAt(out.lastIndex)
            var bp = p - 1
            while (bp >= 0 && (s[bp] == ' ' || s[bp] == '\t')) bp--
            if (s.getOrNull(bp) == ',' && out.lastOrNull() == Token.Other) out.removeAt(out.lastIndex)
            return UNITS.getValue(w)
        }
    }
    var a = end
    if (s.getOrNull(a) == '.') a++
    while (a < s.length && (s[a] == ' ' || s[a] == '\t')) a++
    if (before == '(' && s.getOrNull(a) == ')' && w in BRACKET_HEADING_UNITS) {
        return UNITS.getValue(w)
    }
    return null
}

/**
 * Cyrillic "м." followed by a word on the same line is a city or metro abbreviation
 * ("м. Київ", "м. Киевская"), never metres.
 */
private fun isCyrillicMetreAbbrev(w: String, s: String, end: Int): Boolean {
    if (w != "м" || s.getOrNull(end) != '.') return false
    var k = end + 1
    while (k < s.length && (s[k] == ' ' || s[k] == '\t')) k++
    return k < s.length && s[k].isLetter()
}

/**
 * Whether the run of letters [w], ending at [end] in [s], is a reference ("див.", "см. фото",
 * "см. на фото"): see [SEE_WORDS]. Looks at most two words ahead, on the same line.
 */
private fun isReference(w: String, s: String, end: Int): Boolean {
    if (w in SEE_WORDS) return true
    if (w != SEE_OR_CM || s.getOrNull(end) != '.') return false
    var k = end + 1
    repeat(2) {
        while (k < s.length && s[k] == ' ') k++
        val from = k
        while (k < s.length && s[k].isLetter()) k++
        val next = s.substring(from, k)
        if (next in SEEN) return true
        if (next !in SEE_PREPOSITIONS) return false
    }
    return false
}

/**
 * One run of letters. "px" or "cmx" directly before a digit is a label or unit glued to "x", and
 * a Cyrillic unit glued between a digit and Cyrillic "х" ("600ммх 400") splits before spaces too;
 * an ASCII "x" with a space after it never splits ("MX 250", "CMX 500").
 */
private fun word(
    w: String,
    gluedToDigitBefore: Boolean,
    followedByDigit: Boolean,
    digitAfterSpaces: Boolean,
    out: MutableList<Token>,
) {
    if (w.length > 1 && w.last() in TIMES_SIGNS) {
        val head = w.dropLast(1)
        val gluedCyrillicTimes = digitAfterSpaces && gluedToDigitBefore && w.last() == 'х' && head in CYRILLIC_UNIT_SYMBOLS
        if ((followedByDigit && (head in UNITS || head in LETTERS || head in WORDS)) || gluedCyrillicTimes) {
            word(head, gluedToDigitBefore = false, followedByDigit = false, digitAfterSpaces = false, out)
            out += Token.Times
            return
        }
    }
    if (w in FILLERS) return
    // "HxBxT" or "ШхГхВ", an order written without spaces: one letter per side, joined by x.
    val letters = w.split(*TIMES_SIGNS)
    if (letters.size >= 2 && letters.all { it.length == 1 && it in ORDER_LETTERS }) {
        letters.forEachIndexed { n, l ->
            if (n > 0) out += Token.Times
            out += Token.Label(ORDER_LETTERS.getValue(l), letter = true)
        }
        return
    }
    out += when {
        w in TIMES_WORDS -> Token.Times
        w in CYRILLIC_UNITS && followedByDigit -> Token.Other
        w in UNITS -> Token.Per(UNITS.getValue(w))
        w in LETTERS -> Token.Label(LETTERS.getValue(w), letter = true)
        w in MARKS -> Token.Mark(MARKS.getValue(w))
        w in WORDS -> Token.Label(WORDS.getValue(w), letter = false)
        else -> Token.Other
    }
}

/** One number of a chain, with the unit and the side letters written on it. */
private class Item(val num: Token.Num, val cmPer: Float?, val role: Role?) {
    val value: Float get() = num.value

    /** In the unit written on it, else the one the run ends with, else the app's. */
    fun cm(chain: List<Item>, default: LengthUnit): Float =
        inCm(num.value, num.thousands, cmPer ?: chain.lastOrNull { it.cmPer != null }?.cmPer ?: default.toCm(1f))
}

/**
 * Numbers joined by "x": "223 x 98 x 83 cm", "W 87 x D 37 x H 33 in", "98P x 223L x 83H".
 *
 * A small whole number before sizes that each have a side on them is a count, not a size: "4 x
 * W 45 x D 52 cm" is two sizes, and the height is not given. It is a count only when it has no
 * unit, is 10 at most and smaller than each of those sizes: "120 x l 60 x H 75" is three sizes.
 *
 * A run is never read again from each of its numbers: four numbers are not a triplet, and the
 * time stays linear however long the run. A run that is not taken is read once more, either
 * - without the side letter in front of it, which may be the end of a written order
 *   ("H x B x T: 83 x …"), or
 * - from its first size with a side on it, when all before are plain numbers: a count, as in
 *   "4 x B 45 x T 52 x H 90 cm".
 */
private fun chains(tokens: List<Token>, visits: Visits): List<List<Item>> {
    // The heading unit each token is under: the last one before it, with only side names between.
    val headAt = arrayOfNulls<Float>(tokens.size)
    var head: Float? = null
    for (k in tokens.indices) {
        visits.count++
        headAt[k] = head
        head = when (val t = tokens[k]) {
            is Token.Head -> t.cmPer
            is Token.Label, Token.Times -> head
            else -> null
        }
    }
    val found = mutableListOf<List<Item>>()
    var i = 0
    var stripped = -1 // where a run is read again without its leading side letter
    var resumed = -1 // where a run is read again from its first size with a side on it
    while (i < tokens.size) {
        val chain = mutableListOf<Item>()
        val starts = mutableListOf<Int>()
        var j = i
        while (true) {
            visits.count++
            val (item, next) = item(tokens, j) ?: break
            chain += item
            starts += j
            if (next < tokens.size && tokens[next] == Token.Times) j = next + 1 else { j = next; break }
        }
        val sided = chain.indexOfFirst { it.role != null }
        // The count goes before the run is said to be two or three sizes. Not where the run is
        // read again without its side letter: that first number is a size ("L 120 x l 60 x …").
        val first = chain.firstOrNull()
        val counted = i != stripped && sided == 1 && chain.size >= 3 && first != null &&
            first.cmPer == null && first.num.thousands == null &&
            first.value % 1f == 0f && first.value <= MAX_COUNT &&
            chain.subList(1, chain.size).all { it.role != null && it.value > first.value }
        val sizes = (if (counted) chain.subList(sided, chain.size).toList() else chain).let { items ->
            // A run with no unit of its own takes its heading's: "Размеры, мм: 600х400х500".
            val heading = headAt.getOrNull(i)
            if (heading == null || items.any { it.cmPer != null }) items else items.map { Item(it.num, heading, it.role) }
        }
        // Bare numbers with nothing to say they are sizes ("2 x 3-seat") are not taken.
        val bare = sizes.all { it.cmPer == null && it.role == null } && sizes.any { it.value < 10f }
        // A dangling separator belongs to a broken chain; do not salvage its tail as W × D.
        val complete = (i == resumed || tokens.getOrNull(i - 1) != Token.Times) && tokens.getOrNull(j - 1) != Token.Times
        val taken = sizes.size in 2..3 && !bare && complete
        if (taken) found += sizes
        i = when {
            taken -> j
            chain.size < 2 -> i + 1
            i == resumed || i == stripped -> j
            tokens[i] is Token.Label -> (i + 1).also { stripped = it }
            sided > 0 && chain.subList(0, sided).all { it.cmPer == null } -> starts[sided].also { resumed = it }
            else -> j
        }
    }
    return found
}

/** [label] number [unit] [label] from [start], or null; and where it ends. */
private fun item(tokens: List<Token>, start: Int): Pair<Item, Int>? {
    var k = start
    var role = (tokens.getOrNull(k) as? Token.Label)?.role
    if (role != null) k++
    val num = tokens.getOrNull(k) as? Token.Num ?: return null
    k++
    val unit = (tokens.getOrNull(k) as? Token.Per)?.cmPer
    if (unit != null) k++
    val after = tokens.getOrNull(k) as? Token.Label
    var cmPer = unit
    if (after != null && after.letter && role == null) {
        role = after.role; k++
        // "98P x 223L x 83H centimetres": the unit after the last letter.
        if (cmPer == null) (tokens.getOrNull(k) as? Token.Per)?.let { cmPer = it.cmPer; k++ }
    }
    return Item(num, cmPer, role) to k
}

/** A written order such as "(W x D x H)" or "L x P x H", or null. */
private fun orderHint(tokens: List<Token>, visits: Visits): List<Role>? {
    for (i in tokens.indices) {
        val roles = mutableListOf<Role>()
        var k = i
        while (true) {
            visits.count++
            val label = tokens.getOrNull(k) as? Token.Label ?: break
            roles += label.role
            if (tokens.getOrNull(k + 1) == Token.Times) k += 2 else break
        }
        if (roles.size >= 2) return roles
    }
    return null
}

/** The sides of a chain: from its own letters, else from a written order, else W, D, H. */
private fun assign(chain: List<Item>, order: List<Role>?): List<Pair<Role, Item>> {
    val roles: List<Role?> = when {
        chain.all { it.role != null } -> chain.map { it.role }
        order != null && order.size == chain.size -> order
        else -> listOf(Role.WIDTH, Role.DEPTH, Role.HEIGHT).take(chain.size)
    }
    return resolve(roles).zip(chain).mapNotNull { (role, item) -> role?.let { it to item } }
}

/**
 * LENGTH becomes width, and a WIDTH beside it becomes depth ("L x l x H", "Longueur … Largeur").
 * A number with no name goes to the first side still free. A side named again goes there too in
 * a run of numbers ("L 223 x l 98 x H 83"); named one by one, it is a different measure
 * ("Depth: 98 cm … Seat depth: 55 cm"): null when [repeatsDrop], and the first one stands.
 */
private fun resolve(roles: List<Role?>, repeatsDrop: Boolean = false): List<Role?> {
    val hasLength = Role.LENGTH in roles
    val taken = mutableSetOf<Role>()
    return roles.map { r ->
        val named = when {
            r == Role.LENGTH -> Role.WIDTH
            r == Role.WIDTH && hasLength -> Role.DEPTH
            else -> r
        }
        val role = when {
            named in taken && repeatsDrop -> null
            named == null || named in taken -> listOf(Role.WIDTH, Role.DEPTH, Role.HEIGHT).firstOrNull { it !in taken }
            else -> named
        }
        if (role != null) taken += role
        role
    }
}

/**
 * Sides named one by one: "Hauteur : 83 cm", "H 83", "83 cm high", "83 cm de haut". A single
 * letter counts only before its number: "300 l" is a fridge's litres, not a length. A word needs
 * a unit with its number.
 */
private fun named(tokens: List<Token>, visits: Visits): List<Pair<Role, Measure>> {
    val raw = mutableListOf<Pair<Role, Measure>>()
    for (k in tokens.indices) {
        visits.count++
        val label = tokens[k] as? Token.Label
        if (label != null) {
            // "Ширина, см: 60": the unit may head the number.
            var at = k + 1
            val head = (tokens.getOrNull(at) as? Token.Head)?.cmPer
            if (head != null) at++
            val num = tokens.getOrNull(at) as? Token.Num ?: continue
            if (tokens.getOrNull(at + 1) == Token.Times) continue
            val unit = (tokens.getOrNull(at + 1) as? Token.Per)?.cmPer ?: head
            // A word with a bare number is not a size ("Large 3 seater"); "H 85" is.
            if (unit == null && !label.letter) continue
            raw += label.role to Measure(num, unit)
            continue
        }
        val num = tokens[k] as? Token.Num ?: continue
        var j = k + 1
        val unit = (tokens.getOrNull(j) as? Token.Per)?.cmPer ?: continue
        j++
        val after = tokens.getOrNull(j) as? Token.Label ?: continue
        if (after.letter) continue
        if (tokens.getOrNull(j + 1).let { it is Token.Num || it == Token.Ref || it is Token.Head }) continue // "… cm hauteur 83": the next one's label
        raw += after.role to Measure(num, unit)
    }
    val roles = resolve(raw.map { it.first }, repeatsDrop = true)
    return roles.zip(raw.map { it.second }).mapNotNull { (role, m) -> role?.let { it to m } }
}

private class Measure(val num: Token.Num, val cmPer: Float?) {
    fun cm(default: LengthUnit): Float = inCm(num.value, num.thousands, cmPer ?: default.toCm(1f))
}
