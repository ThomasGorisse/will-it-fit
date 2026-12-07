package com.gorisse.thomas.willitfit.ui

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Fail closed: every new raw text button/link/clickable needs migration or a reviewed exception. */
class TextActionGuardTest {
    private val main = listOf(File("src/main"), File("app/src/main")).first { it.isDirectory }
    private val ui = "java/com/gorisse/thomas/willitfit/ui/"

    @Test fun allTextNavigationUsesTextAction() {
        val used = mutableListOf<TextActionException>()
        val failures = main.walkTopDown().filter { it.extension == "kt" }.flatMap { file ->
            TextActionGuard.violations(file.relativeTo(main).invariantSeparatorsPath, file.readText(), used)
        }.toList()
        assertTrue(failures.joinToString("\n"), failures.isEmpty())
        // Deleting/changing a call must delete/update its exception, never leave a broad escape hatch.
        assertEquals("Stale or duplicated exceptions", TextActionGuard.exceptions.toSet(), used.toSet())
        assertEquals("Exception counts", TextActionGuard.exceptions.size, used.size)
    }

    @Test fun catchesNewButtonsAndRawLinksEvenInExistingExceptionFiles() {
        listOf(
            "TextButton(onClick = onNext) { Text(label) }",
            "androidx.compose.material3.TextButton\n(onClick = onWeb) { Text(label) }",
            "Text(label, Modifier.clickable { onNext() })",
            "BasicText(label, Modifier.combinedClickable(onClick = onWeb))",
            "ClickableText(text = label, onClick = onWeb)",
            "LinkAnnotation.Url(url)", "LinkAnnotation.Clickable(tag)",
            "withLink(link) { append(label) }", "addLink(link, 0, end)",
            "Text(label, Modifier.pointerInput(Unit) { detectTapGestures { onNext() } })",
            // Same label, different callback: dialog exception must not hide a new navigation action.
            "TextButton(onClick = onWeb) { Text(stringResource(R.string.boot_catalogue_close)) }",
        ).forEach { source ->
            assertTrue(source, TextActionGuard.violations(ui + "DoorScreen.kt", source).isNotEmpty())
        }
        assertTrue(TextActionGuard.violations(ui + "Theme.kt", "TextButton(onClick = onNext) {}").isNotEmpty())
    }

    @Test fun allowsSharedActionsAndIgnoresDocumentation() {
        val source = """
            // TextButton(onClick = onNext) {}
            /* LinkAnnotation.Url(url) */
            val documentation = "Text(label, Modifier.clickable {})"
            TextAction(text = label, onClick = onNext)
            TextAction(text = label, external = true, onClick = onWeb)
        """.trimIndent()
        assertEquals(emptyList<String>(), TextActionGuard.violations("NewScreen.kt", source))
    }

    @Test fun dialogExceptionCannotHideAChangedNavigationCallback() {
        val source = """
            fun BootPresetPicker() {
                TextButton(onClick = { expanded = false }) { Text(stringResource(R.string.boot_catalogue_close)) }
            }
        """.trimIndent()
        assertTrue(TextActionGuard.violations(ui + "DoorScreen.kt", source).isEmpty())
        val navigation = source.replace("expanded = false", "openWebsite()")
        assertTrue(TextActionGuard.violations(ui + "DoorScreen.kt", navigation).isNotEmpty())
    }

    @Test fun destinationsKeepTheirGlyphAndSharedInk() {
        val destinations = mapOf(
            "DoorScreen.kt" to mapOf("boot_change_object" to false),
            "PremiumScreen.kt" to mapOf("onboarding_skip" to false),
            "SettingsScreen.kt" to mapOf("premium_manage" to true, "premium_see_offer" to false, "settings_privacy_policy" to true),
            "ArScreen.kt" to mapOf("action_back" to false),
        )
        destinations.forEach { (file, labels) ->
            val source = File(main, ui + file).readText()
            val calls = TextActionGuard.calls(source, Regex("""\bTextAction\s*\("""))
            labels.forEach { (label, external) ->
                val call = calls.single { "R.string.$label" in it.text }
                assertEquals(label, external, Regex("""external\s*=\s*true""").containsMatchIn(call.text))
            }
        }
        val theme = File(main, ui + "Theme.kt").readText()
        // BrandActionGuardTest scans this file too, including any aliases of brand roles/hexes.
        assertTrue(theme.contains("else StudioTheme.colors.text"))
        assertTrue(theme.contains("contentColor = ink"))
        assertTrue(theme.contains("SpanStyle(color = ink)"))
        assertTrue(theme.contains("contentDescription = null"))
        assertTrue(theme.contains("Icons.Outlined.ArrowOutward"))
        assertTrue(theme.contains("Icons.AutoMirrored.Outlined.KeyboardArrowRight"))
    }
}

private data class TextActionException(val file: String, val owner: String, val reason: String, val call: String)

private object TextActionGuard {
    // Explicit dialog actions: preserve Material styling, no destination glyph.
    // Card prompts and in-place resets are listed separately below; none is a navigation exception.
    val exceptions = listOf(
        TextActionException("DoorScreen.kt", "BootPresetPicker", "Dialog close", """
            TextButton(onClick = { expanded = false }) { Text(stringResource(R.string.boot_catalogue_close)) }
        """),
        TextActionException("MyHomeScreen.kt", "EditThingDialog", "Dialog rename", """
            TextButton(onClick = { onRename(cleaned) }, enabled = valid) { Text(stringResource(R.string.home_my_rename)) }
        """),
        TextActionException("MyHomeScreen.kt", "EditThingDialog", "Dialog delete", """
            TextButton(onClick = onRemove) { Text(stringResource(R.string.home_my_delete), color = MaterialTheme.colorScheme.error) }
        """),
        TextActionException("MyHomeScreen.kt", "EditThingDialog", "Dialog cancel", """
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.home_my_cancel)) }
        """),
        TextActionException("DoorScreen.kt", "NewsOfferCard", "In-card notification prompt: decline", """
            TextButton(onClick = onNo, colors = ButtonDefaults.textButtonColors(contentColor = scheme.onSurface)) { Text(stringResource(R.string.news_no)) }
        """),
        TextActionException("DoorScreen.kt", "NewsOfferCard", "In-card notification prompt: accept", """
            TextButton(onClick = onYes, colors = ButtonDefaults.textButtonColors(contentColor = scheme.onSurface)) { Text(stringResource(R.string.news_yes)) }
        """),
        TextActionException("PhotoFailedCard.kt", "PhotoFailedCard", "Dismiss a status card in place", """
            TextButton(onClick = onDismiss, colors = ButtonDefaults.textButtonColors(contentColor = Color.White)) { Text(stringResource(R.string.action_dismiss)) }
        """),
        TextActionException("ArScreen.kt", "StatusCard", "Confirm placement and dismiss raised-object card", """
            TextButton(onClick = onKeepHere, colors = ButtonDefaults.textButtonColors(contentColor = Color.White),) { Text(stringResource(R.string.ar_keep_here)) }
        """),
        TextActionException("MeasureScreen.kt", "TapeOverlay", "Reset the current measurement in place", """
            TextButton(onClick = { clear() }, colors = ButtonDefaults.textButtonColors(contentColor = Color.White)) { Text(stringResource(R.string.tape_again)) }
        """),
        TextActionException("DoorScreen.kt", "BootPresetPicker", "Select a catalogue value, not navigation", """
            TextButton(onClick = { expanded = false; onPick(entry) }, modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.onSurface)) {
                Column(Modifier.fillMaxWidth()) {
                    Text(labels.getValue(entry), color = MaterialTheme.colorScheme.onSurface)
                    if (!entry.generic) Text(stringResource(entry.provenanceLabel()),
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        """),
        // These are whole controls/cards, never bare clickable labels. Do not blanket-exempt their files.
        TextActionException("MyHomeScreen.kt", "SpaceItem", "Existing whole space row with secondary capsule", ".clickable(onClick = onClick)"),
        TextActionException("MyHomeScreen.kt", "ThingCard", "Existing whole saved-object card with long press", """
            .combinedClickable(onClick = onClick, onLongClick = onLongClick.takeIf { editable },
                onLongClickLabel = if (editable) stringResource(R.string.home_my_manage) else null,)
        """),
        TextActionException("SizeFields.kt", "LengthFields", "Existing read-only field overlay opens the feature gate", ".clickable(onClick = onReadOnlyClick)"),
    )

    data class Call(val start: Int, val text: String)
    private val primitives = Regex("""\b(?:TextButton|ClickableText|LinkAnnotation\.(?:Url|Clickable)|addLink|withLink)\s*\(|\.(?:clickable|combinedClickable)\s*(?=[({])""")
    private val maskPattern = Regex("\"\"\"[\\s\\S]*?\"\"\"|\"(?:\\\\.|[^\"\\\\])*\"|'(?:\\\\.|[^'\\\\])*'|//[^\\n]*|/\\*[\\s\\S]*?\\*/")
    private fun mask(source: String) = maskPattern.replace(source) { match ->
        match.value.map { if (it == '\n') it else ' ' }.joinToString("")
    }
    private fun canonical(source: String) = maskPattern.replace(source) { match ->
        if (match.value.startsWith('"') || match.value.startsWith('\'')) match.value else " "
    }.filterNot { it.isWhitespace() }

    fun violations(path: String, source: String, used: MutableList<TextActionException> = mutableListOf()): List<String> {
        val code = mask(source)
        val functions = Regex("""\bfun\s+(\w+)\s*\(""").findAll(code).mapNotNull { match ->
            val parametersEnd = end(code, code.indexOf('(', match.range.first))
            val body = skip(code, parametersEnd)
            if (code.getOrNull(body) == '{') Triple(match.groupValues[1], body, end(code, body)) else null
        }.toList()
        val failures = mutableListOf<String>()
        calls(source, primitives).forEach { call ->
            val owner = functions.filter { call.start in it.second until it.third }.minByOrNull { it.third - it.second }?.first
            val shared = path == "java/com/gorisse/thomas/willitfit/ui/Theme.kt" && owner == "TextAction"
            val exception = exceptions.singleOrNull {
                path == "java/com/gorisse/thomas/willitfit/ui/${it.file}" && owner == it.owner && canonical(call.text) == canonical(it.call)
            }
            if (exception != null) used += exception
            if (!shared && exception == null) failures += "$path:${source.take(call.start).count { it == '\n' } + 1}: use TextAction or explicitly classify the control"
        }
        calls(source, Regex("""\b(?:Text|BasicText)\s*\(""")).filter {
            Regex("""\.pointerInput\s*\(""").containsMatchIn(mask(it.text))
        }.forEach { failures += "$path: raw pointer-driven clickable text: ${it.start}" }
        return failures
    }

    fun calls(source: String, pattern: Regex): List<Call> {
        val code = mask(source)
        return pattern.findAll(code).map { match ->
            val opening = code.indexOfAny(charArrayOf('(', '{'), match.range.first)
            var until = end(code, opening)
            val next = skip(code, until)
            if (code.getOrNull(next) == '{') until = end(code, next)
            Call(match.range.first, source.substring(match.range.first, until))
        }.toList()
    }

    private fun skip(code: String, from: Int): Int {
        var i = from
        while (i < code.length && code[i].isWhitespace()) i++
        return i
    }

    private fun end(code: String, opening: Int): Int {
        val close = when (code.getOrNull(opening)) { '(' -> ')'; '{' -> '}'; '[' -> ']'; else -> return opening + 1 }
        var i = opening + 1
        while (i < code.length) {
            if (code[i] == close) return i + 1
            i = if (code[i] in "({[") end(code, i) else i + 1
        }
        return i
    }
}
