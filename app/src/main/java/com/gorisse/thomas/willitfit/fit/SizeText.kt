package com.gorisse.thomas.willitfit.fit

import java.lang.Character.UnicodeScript
import java.text.Normalizer

/**
 * The sides a piece of text gives, in centimetres; null where it gives none. Read from what a
 * person shares or selects in a listing ("Dimensions: 223 x 98 x 83 cm", "Largeur : 223 cm",
 * "87\"W x 37\"D x 33\"H"). Nothing is fetched: the text is all.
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
 * - A run of three numbers joined by "x", "х", "×" or "by" is width × depth × height, unless letters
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

private val UNITS: Map<String, Float> = buildMap {
    listOf("cm", "cms", "centimetre", "centimetres", "centimeter", "centimeters", "zentimeter", "centimetri", "centimetro", "centimetros")
        .forEach { put(it, 1f) }
    listOf("mm", "millimetre", "millimetres", "millimeter", "millimeters", "millimetri", "milimetros").forEach { put(it, CM_PER_MM) }
    listOf("m", "metre", "metres", "meter", "meters", "metri", "metro", "metros").forEach { put(it, 100f) }
    listOf("in", "inch", "inches", "pouce", "pouces", "zoll", "pulgada", "pulgadas", "pollici", "pollice", "polegada", "polegadas")
        .forEach { put(it, LengthUnit.CM_PER_INCH) }
    listOf("ft", "feet", "foot").forEach { put(it, 30.48f) }
}

// Apply the same decomposition to the unit names and the listing, including й and Hangul.
private val MARKS = Regex("\\p{Mn}+")
private fun unaccented(text: String): String = Normalizer.normalize(text, Normalizer.Form.NFD).replace(MARKS, "")

private val LOCALIZED_UNITS: Map<String, Float> = buildMap {
    fun units(scale: Float, vararg names: String) = names.forEach { put(unaccented(it), scale) }
    units(
        1f, "centimetr", "centimetry", "centimetru",
        "centymetr", "centymetry", "centymetrow", "senttimetri", "senttimetria", "senttimetrit",
        "santimetre", "sentimeter", "см", "сантиметр", "сантиметра", "сантиметры", "сантиметров",
        "センチ", "センチメートル", "厘米", "公分", "센티", "센티미터",
    )
    units(
        CM_PER_MM, "millimetro", "milimetro", "milimetr", "milimetry", "milimetru", "milimetrow",
        "millimetria", "millimetrit", "milimetre", "milimeter", "мм", "миллиметр", "миллиметра", "миллиметры", "миллиметров",
        "ミリ", "ミリメートル", "毫米", "公釐", "公厘", "밀리", "밀리미터",
    )
    units(
        100f, "metr", "metry", "metru", "metrow", "metria", "metrit",
        "м", "метр", "метра", "метры", "метров", "メートル", "米", "公尺", "미터",
    )
    units(
        LengthUnit.CM_PER_INCH, "palec", "palce", "palcu", "cal", "cale", "cali",
        "tuuma", "tuumaa", "tuumat", "inc", "inci", "tum", "tomme", "tommer", "дюйм", "дюйма", "дюймы",
        "дюймов", "インチ", "英寸", "英吋", "吋", "인치",
    )
    units(30.48f, "фут", "фута", "футов", "フィート", "英尺", "피트")
}

// Full-width ｍｍ and ｃｍ are already plain letters by the time we read the units.
private val UNIT_PREFIXES = (LOCALIZED_UNITS.keys + listOf("mm", "cm", "m", "in", "ft"))
    .sortedByDescending { it.length }.groupBy { it.first() }
private val CJK_SCRIPTS = setOf(UnicodeScript.HAN, UnicodeScript.HIRAGANA, UnicodeScript.KATAKANA, UnicodeScript.HANGUL)
private val BRACKETED_UNIT = Regex("""\[(\p{L}+)]""")
private val NEXT_SIDE = Regex("""[xх] *[0-9]""")

/** Additional unit spellings after a number. Leave everything else to the usual word reader. */
private fun localizedUnit(s: String, start: Int): Pair<Token.Per, Int>? {
    if (s[start] == '[') {
        val match = BRACKETED_UNIT.matchAt(s, start) ?: return null
        val name = match.groupValues[1]
        val scale = LOCALIZED_UNITS[name] ?: UNITS[name] ?: return null
        return Token.Per(scale) to match.range.last + 1
    }
    for (name in UNIT_PREFIXES[s[start]].orEmpty()) {
        if (!s.startsWith(name, start)) continue
        val end = start + name.length
        val next = s.getOrNull(end)
        // Keep the entire word unless it continues with CJK prose or a separator ("600мм× 400мм").
        if (next != null && next.isLetter() && UnicodeScript.of(next.code) !in CJK_SCRIPTS) {
            if (name !in LOCALIZED_UNITS || !NEXT_SIDE.matchesAt(s, end)) continue
        }
        if (next == '²' || next == '³') continue
        return Token.Per(LOCALIZED_UNITS[name] ?: UNITS.getValue(name)) to end
    }
    return null
}

/** Whole words naming a side, accents removed, in the six languages. */
private val WORDS: Map<String, Role> = buildMap {
    listOf("width", "wide", "largeur", "large", "larg", "breite", "breit", "ancho", "anchura", "larghezza", "largh", "largura")
        .forEach { put(it, Role.WIDTH) }
    listOf("depth", "deep", "profondeur", "profond", "prof", "tiefe", "tief", "fondo", "profundidad", "profondita", "profundidade")
        .forEach { put(it, Role.DEPTH) }
    listOf("height", "high", "tall", "hauteur", "haut", "hohe", "hoehe", "hoch", "alto", "altura", "altezza")
        .forEach { put(it, Role.HEIGHT) }
    listOf("length", "long", "longueur", "lange", "laenge", "largo", "longitud", "lunghezza", "comprimento", "comp")
        .forEach { put(it, Role.LENGTH) }
}

/** Single letters naming a side: W/B width, D/P/T depth, H height, L length. */
private val LETTERS: Map<String, Role> = mapOf(
    "w" to Role.WIDTH, "b" to Role.WIDTH,
    "d" to Role.DEPTH, "p" to Role.DEPTH, "t" to Role.DEPTH,
    "h" to Role.HEIGHT,
    "l" to Role.LENGTH,
)

private val TIMES_WORDS = setOf("x", "х", "by") // Latin x and Cyrillic х

/** The most a number before lettered sizes can be and still be how many there are, not a size. */
private const val MAX_COUNT = 10f

/** Small words between a size and its name, skipped: "83 cm de haut", "Largeur de 223 cm". */
private val FILLERS = setOf("de", "di", "of", "em")

/**
 * Digits of any script and full-width forms as their plain ones: "１２０ｘ６０ｃｍ" and "١٢٠" read
 * like "120x60cm" and "120". Not a compatibility normalisation of the whole text: the "²" of
 * "12m²" is not a digit.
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
            cp == 0x3000 -> out.append(' ') // ideographic space
            cp == '㎜'.code -> out.append("mm")
            cp == '㎝'.code -> out.append("cm")
            cp == 0x066B -> out.append('.') // Arabic decimal mark
            cp == 0x066C -> out.append(',') // Arabic thousands mark
            else -> out.appendCodePoint(cp)
        }
    }
    return out.toString()
}

/** Only these are digits past [plainForms]: what [String.toFloat] reads. */
private fun Char.isPlainDigit(): Boolean = this in '0'..'9'

private fun tokenize(text: String, visits: Visits): List<Token>? {
    val s = unaccented(plainForms(text))
        .lowercase()
        .replace('×', 'x').replace('✕', 'x').replace('✖', 'x').replace('*', 'x')
        .replace('″', '"').replace('”', '"').replace('“', '"').replace("''", "\"")
        .replace(' ', ' ').replace(' ', ' ')
    val out = mutableListOf<Token>()
    var i = 0
    while (i < s.length) {
        visits.count++
        val c = s[i]
        val last = out.lastOrNull()
        val afterSize = last is Token.Num ||
            (last is Token.Label && last.letter && out.getOrNull(out.lastIndex - 1) is Token.Num)
        if (afterSize && (c.isLetter() || c == '[')) {
            val unit = localizedUnit(s, i)
            if (unit != null) {
                out += unit.first
                i = unit.second
                continue
            }
        }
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
                word(s.substring(i, j), followedByDigit = j < s.length && s[j].isPlainDigit(), out)
                i = j
            }
            c == '\'' || c == '’' || c == '′' -> { out += Token.Per(30.48f); i++ }
            c == '"' -> { out += Token.Per(LengthUnit.CM_PER_INCH); i++ }
            c.isWhitespace() || c == ':' || c == '=' || c == '.' || c == '(' || c == ')' -> i++
            else -> { out += Token.Other; i++ }
        }
    }
    // Collapse feet and inches before either chains or named sides can start at the inch part.
    // Into a new list, read once: taking tokens out of the middle of a list costs its length each time.
    val folded = ArrayList<Token>(out.size)
    var k = 0
    while (k < out.size) {
        visits.count++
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

/** One run of letters. "px" or "cmx" before a digit is a label or unit glued to "x". */
private fun word(w: String, followedByDigit: Boolean, out: MutableList<Token>) {
    if (followedByDigit && w.length > 1 && w.endsWith('x')) {
        val head = w.dropLast(1)
        if (head in UNITS || head in LETTERS || head in WORDS) {
            word(head, followedByDigit = false, out); out += Token.Times; return
        }
    }
    if (w in FILLERS) return
    // "HxBxT", an order written without spaces: one letter per side, joined by x.
    val letters = w.split('x')
    if (letters.size >= 2 && letters.all { it.length == 1 && it in LETTERS }) {
        letters.forEachIndexed { n, l ->
            if (n > 0) out += Token.Times
            out += Token.Label(LETTERS.getValue(l), letter = true)
        }
        return
    }
    out += when {
        w in TIMES_WORDS -> Token.Times
        w in UNITS -> Token.Per(UNITS.getValue(w))
        w in LETTERS -> Token.Label(LETTERS.getValue(w), letter = true)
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
        val sizes = if (counted) chain.subList(sided, chain.size).toList() else chain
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
            val num = tokens.getOrNull(k + 1) as? Token.Num ?: continue
            if (tokens.getOrNull(k + 2) == Token.Times) continue
            val unit = (tokens.getOrNull(k + 2) as? Token.Per)?.cmPer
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
        if (tokens.getOrNull(j + 1) is Token.Num) continue // "… cm hauteur 83": the next one's label
        raw += after.role to Measure(num, unit)
    }
    val roles = resolve(raw.map { it.first }, repeatsDrop = true)
    return roles.zip(raw.map { it.second }).mapNotNull { (role, m) -> role?.let { it to m } }
}

private class Measure(val num: Token.Num, val cmPer: Float?) {
    fun cm(default: LengthUnit): Float = inCm(num.value, num.thousands, cmPer ?: default.toCm(1f))
}
