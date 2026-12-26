package com.gorisse.thomas.willitfit.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.LinkAnnotation
import org.junit.Assert.assertEquals
import org.junit.Test

/** The notice is Google's, word for word: https://developers.google.com/ar/develop/privacy-requirements */
class ArCoreNoticeTest {

    @Test
    fun `the notice reads as Google gives it`() {
        assertEquals(
            "This application runs on Google Play Services for AR (ARCore), which is provided by Google " +
                "and governed by the Google Privacy Policy.",
            ArCoreNotice.TEXT,
        )
    }

    @Test
    fun `each linked phrase and its arrow open the right page without changing the notice`() {
        val opened = mutableListOf<String>()
        val notice = ArCoreNotice.linkedText(Color.Black) { opened += it }
        assertEquals(ArCoreNotice.TEXT, notice.text.replace("\u200B", ""))

        val expected = listOf(
            "Google Play Services for AR" to "https://play.google.com/store/apps/details?id=com.google.ar.core",
            "ARCore" to "https://developers.google.com/ar",
            "Google Privacy Policy" to "https://policies.google.com/privacy",
        )
        val spans = notice.getLinkAnnotations(0, notice.length)
        assertEquals(expected.size, spans.size)
        spans.zip(expected).forEach { (span, destination) ->
            val (words, url) = destination
            assertEquals("$words\u200B", notice.text.substring(span.start, span.end))
            val link = span.item as LinkAnnotation.Url
            assertEquals(url, link.url)
            link.linkInteractionListener!!.onClick(link)
        }
        assertEquals(expected.map { it.second }, opened)
    }

    @Test
    fun `the privacy policy link is the one on the Play listing`() {
        assertEquals("https://thomasgorisse.github.io/willitfit/privacy/", PRIVACY_POLICY_URL)
    }
}
