package com.gorisse.thomas.willitfit.fit

/**
 * A listing someone shared to the app, answered for their whole home at once: every space on the
 * way in, in the order it is met, then the car when its boot was measured (a separate trip).
 */
data class HomeVerdict(val passes: List<Pair<Space, Pass>>) {
    /** A certain blockage takes priority over an unverified lift entrance anywhere on the route. */
    val blockedAt: Pair<Space, Pass>? get() = passes.firstOrNull { !it.second.fits && !it.second.needsCheck }

    /** No certain blockage, but entering the lift still needs checking. */
    val needsEntryCheck: Boolean get() = blockedAt == null && passes.any { it.second.needsEntryCheck }

    val toVerify get() = passes.firstOrNull { it.second.needsCheck }?.takeIf { blockedAt == null }

    /** Gets everywhere, but somewhere with little to spare. */
    val tight: Boolean get() = blockedAt == null && toVerify == null && passes.any { it.second.isTight }

    /** Where to look: a certain blockage, an unverified entrance, the tightest space, then the door. */
    val worst: Space get() = blockedAt?.first
        ?: toVerify?.first
        ?: passes.filter { it.second.isTight }.minByOrNull { it.second.marginCm }?.first
        ?: Space.DOOR
}

fun homeVerdict(row: MovingDayRow, bootTyped: Boolean): HomeVerdict = HomeVerdict(
    listOfNotNull(
        Space.DOOR to row.door,
        row.stairs?.let { Space.STAIRS to it },
        row.lift?.let { Space.LIFT to it },
        Space.HALL to row.hall,
        if (bootTyped) Space.BOOT to row.boot else null,
    ),
)

/**
 * The object's name in a shared listing: the subject, or the first line that is not a link nor the
 * sizes themselves, without the shop after a final " | " or " - ". Null when there is none.
 */
fun listingName(text: String): String? = text.lineSequence()
    .map { it.trim() }
    .filter { it.isNotEmpty() && !it.contains("://") && !it.startsWith("www.") }
    .firstOrNull { line -> line.lowercase().replace(SIZE_WORDS, "").replace(CYRILLIC_SIZE_WORDS, "").count { it.isLetter() } >= 3 }
    ?.let { line ->
        val cut = maxOf(line.lastIndexOf(" | "), line.lastIndexOf(" - "))
        // A shop is a short name after the last separator, never a list ("- three seats, grey").
        val shop = if (cut >= 3) line.substring(cut + 3) else ""
        if (shop.length in 1..20 && ',' !in shop) line.substring(0, cut) else line
    }
    ?.trim()?.trimEnd(',', ';', ':', '-', '|')?.trim()
    ?.takeIf { it.isNotEmpty() }

/**
 * Units and side words: a line of only these and numbers is the sizes, not a name. No (?U): Android's
 * ICU regex refuses that flag (the app crashed on it), and its word boundary already knows accented letters.
 */
private val SIZE_WORDS = Regex(
    "(?i)\\b(cm|mm|m|in|inch|inches|ft|x|w|d|h|l|p|b|t|a|width|depth|height|length|size|sizes|dimensions|" +
        "largeur|profondeur|hauteur|longueur|taille|breite|tiefe|höhe|länge|maße|abmessungen|" +
        "ancho|fondo|alto|largo|profundidad|altura|medidas|larghezza|profondità|altezza|lunghezza|misure|dimensioni|" +
        "largura|profundidade|comprimento)\\b",
)

/**
 * The same in Russian and Ukrainian, on the line in lower case: (?i) folds only ASCII on the JVM, and
 * there \b sees Cyrillic as no word at all. Between letters only, so "60см" and "60х40" lose theirs;
 * "шхгхв" is an order written in letters.
 */
private val CYRILLIC_SIZE_WORDS = Regex(
    "(?<!\\p{L})(см|мм|м|х|ш|г|в|д|[шгвд](?:[хx][шгвд])+|шир|выс|вис|глуб|глиб|" +
        "ширина|глубина|высота|длина|висота|глибина|довжина|размер|размеры|габариты|розмір|розміри|габарити)(?!\\p{L})",
)
