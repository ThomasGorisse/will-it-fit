package com.gorisse.thomas.willitfit

import android.content.Intent
import com.gorisse.thomas.willitfit.data.News
import com.gorisse.thomas.willitfit.data.SizeShortcuts
import com.gorisse.thomas.willitfit.fit.Dimensions
import com.gorisse.thomas.willitfit.fit.SharedCheck
import java.net.URI

private val webLink = Regex("\\bhttps?://[^\\s<>]+", RegexOption.IGNORE_CASE)

/** Browsers often share a title and link without the page's size information. */
internal fun containsWebLink(text: String): Boolean = webLink.containsMatchIn(text)

/** One deliberate opening; launcher intents have no payload and leave the screen alone. */
internal sealed interface IncomingIntent {
    data class Check(val check: SharedCheck) : IncomingIntent
    data class Listing(val text: String) : IncomingIntent
    data class Size(val dimensions: Dimensions, val shortcutId: String?) : IncomingIntent
    data class Note(val destination: String) : IncomingIntent

    companion object {
        private val words = Regex("\\s+")

        private fun checkUrl(text: String?): SharedCheck? {
            val uri = runCatching { URI(text ?: return null) }.getOrNull() ?: return null
            if (uri.scheme != "https" || uri.host != SharedCheck.HOST ||
                uri.path?.trimEnd('/') != SharedCheck.PATH.trimEnd('/')) return null
            return SharedCheck.parse(uri.rawFragment ?: uri.rawQuery)
        }

        /** Android-free parsing boundary, also used by JVM tests. */
        fun parse(action: String?, data: String? = null, extra: (String) -> Any? = { null }): IncomingIntent? {
            if (action == Intent.ACTION_VIEW) checkUrl(data)?.let { return Check(it) }
            SizeShortcuts.dimensions(action, extra)?.let {
                return Size(it, SizeShortcuts.usedId(extra))
            }
            val text = when (action) {
                Intent.ACTION_SEND -> listOfNotNull(
                    extra(Intent.EXTRA_SUBJECT) as? String,
                    (extra(Intent.EXTRA_TEXT) as? CharSequence)?.toString(),
                ).joinToString("\n")
                Intent.ACTION_PROCESS_TEXT -> (extra(Intent.EXTRA_PROCESS_TEXT) as? CharSequence)?.toString()
                else -> null
            }
            if (!text.isNullOrBlank()) {
                for (word in words.splitToSequence(text)) {
                    val token = word.trim('(', ')', '<', '>', '[', ']', '"', '.', ',', ';')
                    if (token.startsWith(SharedCheck.LINK_BASE.trimEnd('/'))) {
                        checkUrl(token)?.let { return Check(it) }
                    }
                }
                return Listing(text)
            }
            return (extra(News.EXTRA_OPEN) as? String)?.let { Note(it) }
        }
    }
}

@Suppress("DEPRECATION") // Preserve numeric shortcut extra types at the Android boundary.
internal fun Intent.incoming(): IncomingIntent? =
    runCatching { IncomingIntent.parse(action, data?.toString()) { extras?.get(it) } }.getOrNull()
