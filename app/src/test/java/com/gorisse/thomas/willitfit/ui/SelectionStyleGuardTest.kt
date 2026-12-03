package com.gorisse.thomas.willitfit.ui

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Source guard: selection colour decisions belong to StudioTokens / StudioComponents. */
class SelectionStyleGuardTest {
    @Test fun noScreenUsesBrandForSelection() {
        val main = listOf(File("src/main"), File("app/src/main")).first { it.isDirectory }
        val violations = main.walkTopDown().filter { it.extension == "kt" && it.name !in sharedFiles }
            .flatMap { file ->
                SelectionStyleGuard.violations(file.readText()).map { offset ->
                    "${file.relativeTo(main)}:${file.readText().take(offset).count { it == '\n' } + 1}"
                }
            }.toList()
        assertTrue("Brand-dependent selection or default selection colours: $violations", violations.isEmpty())
    }

    @Test fun catchesInlineAndMultilineConditionsAndBrandAliases() {
        listOf(
            "val border = if (chosen) scheme.primary else scheme.outline",
            "val fill = if (!selected) c.surface else c.accent.copy(alpha = 0.1f)",
            "val fill = if (space == i)\n c.accent\n else c.surface",
            "val fill = when (unit) { CM -> c.primary; else -> c.surface }",
            "val ink = when { active -> ArOverlay.OnAccent; else -> c.text }",
            "val brand = c.accent\nval highlight = brand\nval fill = if (checked) highlight else c.surface",
            "val fill = if (chosen) {\n c.primary\n} else { c.surface }",
            "val colors = RadioButtonDefaults.colors(selectedColor = c.primary)",
        ).forEach { assertTrue(it, SelectionStyleGuard.violations(it).isNotEmpty()) }
    }

    @Test fun catchesImplicitMaterialSelectionColours() {
        listOf(
            "Switch(checked = newsOn, onCheckedChange = null)",
            "RadioButton(selected = chosen, onClick = null)",
            "SegmentedButton(selected = unit == u, onClick = {}) { Text(label) }",
            "FilterChip(selected = chosen, onClick = {})",
        ).forEach { assertTrue(it, SelectionStyleGuard.violations(it).isNotEmpty()) }
    }

    @Test fun allowsNeutralSelectionAndUnrelatedBrandActions() {
        // Verdict, availability, trial badges and primary actions are NOT selection states.
        // They are deliberately outside this guard; no brand-selection exception is needed today.
        listOf(
            "val fill = if (chosen) c.inverseSurface else c.surface",
            "val fill = when { active -> c.inverseSurface; else -> c.surface }",
            "val border = if (canTap) scheme.primary else scheme.outlineVariant",
            "val fabric = if (verdict.fits) accent else miss",
            "if (plan.trial) Surface(color = scheme.primary) {}",
            "if (preset != null) Image(picture) else Icon(tint = scheme.primary)",
            "when { feature == HALL -> HallScene(unit = unit, accent = FurnitureFabric) }",
            "Switch(checked = newsOn, colors = studioSwitchColors(), onCheckedChange = null)",
            "// if (chosen) c.accent\nval label = \"if (chosen) c.primary\"",
            "val fill = if (chosen) c.inverseSurface else c.surface\nButton(colors = c.primary)",
        ).forEach { assertEquals(it, emptyList<Int>(), SelectionStyleGuard.violations(it)) }
    }

    private val sharedFiles = setOf("StudioTokens.kt", "StudioComponents.kt")
}

/**
 * Small lexical guard, not a Kotlin type checker: checks if/when expressions, selected colour
 * arguments, local brand aliases and implicit Material control defaults. Comments and strings
 * are masked while preserving offsets so failures point at the source, not a copied fixture.
 */
private object SelectionStyleGuard {
    private val selection = Regex("(?i)\\b(?:\\w*(?:select|chosen|checked|active)\\w*|space|unit|newsOn|turn)\\b")
    private val brand = Regex("(?i)\\b(?:accent\\w*|onAccent|primary\\w*|onPrimary\\w*|tertiary\\w*|vermilion)\\b")
    private val controls = mapOf(
        "SegmentedButton" to "studioSegmentedColors", "Switch" to "studioSwitchColors",
        "RadioButton" to "studioRadioColors",
        // No chip/checkbox site exists yet. Require explicit colours if one is introduced.
        "Checkbox" to "", "TriStateCheckbox" to "", "FilterChip" to "", "InputChip" to "",
    )

    fun violations(source: String): List<Int> {
        val code = Regex("\"\"\"[\\s\\S]*?\"\"\"|\"(?:\\\\.|[^\"\\\\])*\"|//[^\\n]*|/\\*[\\s\\S]*?\\*/")
            .replace(source) { match -> match.value.map { if (it == '\n') it else ' ' }.joinToString("") }
        val aliases = mutableSetOf<String>()
        fun hasBrand(expression: String): Boolean = brand.containsMatchIn(expression) ||
            Regex("\\b[A-Za-z_]\\w*\\b").findAll(expression).any { it.value in aliases }
        val declarations = Regex("\\b(?:val|var)\\s+(\\w+)\\s*(?::[^=\\n]+)?=\\s*").findAll(code).toList()
        repeat(declarations.size + 1) {
            declarations.forEach { declaration ->
                val start = declaration.range.last + 1
                if (hasBrand(code.substring(start, expressionEnd(code, start)))) aliases += declaration.groupValues[1]
            }
        }
        val failures = mutableListOf<Int>()
        Regex("\\b(if|when)\\s*(?=[({])").findAll(code).forEach { match ->
            val start = skipSpace(code, match.range.last + 1)
            val conditionEnd = if (code[start] == '(') balancedEnd(code, start) else start
            val bodyStart = skipSpace(code, conditionEnd)
            val bodyEnd = expressionEnd(code, bodyStart)
            val condition = code.substring(start, conditionEnd)
            val body = code.substring(bodyStart, bodyEnd)
            val selects = selection.containsMatchIn(condition) ||
                (match.groupValues[1] == "when" && conditionEnd == start && hasSelectionGuard(body))
            if (selects && hasBrand(body)) failures += match.range.first
        }
        Regex("\\b(?:selected|checked|active)\\w*Color\\s*=\\s*").findAll(code).forEach { match ->
            val start = match.range.last + 1
            if (hasBrand(code.substring(start, expressionEnd(code, start)))) failures += match.range.first
        }
        controls.forEach { (component, factory) ->
            Regex("\\b$component\\s*\\(").findAll(code).forEach { match ->
                val start = match.range.last
                val arguments = code.substring(start, balancedEnd(code, start))
                val explicit = Regex("\\bcolors\\s*=").containsMatchIn(arguments)
                if (!explicit || (factory.isNotEmpty() && !arguments.contains("$factory("))) failures += match.range.first
            }
        }
        return failures.distinct().sorted()
    }

    /** Inspect when guards, not unrelated argument names inside the returned UI. */
    private fun hasSelectionGuard(body: String): Boolean {
        var i = skipSpace(body, 1) // after the opening brace
        while (i < body.length && body[i] != '}') {
            val guardStart = i
            while (i < body.length && !body.startsWith("->", i)) {
                i = if (body[i] in "({[") balancedEnd(body, i) else i + 1
            }
            if (i >= body.length) return false
            if (selection.containsMatchIn(body.substring(guardStart, i))) return true
            i = expressionEnd(body, skipSpace(body, i + 2))
            if (i < body.length && body[i] == ';') i++
            i = skipSpace(body, i)
        }
        return false
    }

    private fun skipSpace(code: String, from: Int): Int {
        var i = from
        while (i < code.length && code[i].isWhitespace()) i++
        return i
    }

    private fun balancedEnd(code: String, start: Int): Int {
        val close = when (code[start]) { '(' -> ')'; '{' -> '}'; '[' -> ']'; else -> return start + 1 }
        var i = start + 1
        while (i < code.length) {
            if (code[i] == close) return i + 1
            i = if (code[i] in "({[") balancedEnd(code, i) else i + 1
        }
        return i
    }

    private fun expressionEnd(code: String, start: Int): Int {
        var i = start
        while (i < code.length) {
            when (code[i]) {
                '(', '{', '[' -> i = balancedEnd(code, i)
                ',', ';', ')', '}', ']', '\n' -> {
                    // An else on the following line is still part of the same expression.
                    val next = skipSpace(code, i)
                    if (code[i] == '\n' && code.startsWith("else", next)) i = next + 4 else return i
                }
                else -> i++
            }
        }
        return i
    }
}
