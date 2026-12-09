package com.gorisse.thomas.willitfit

import android.content.Intent
import com.gorisse.thomas.willitfit.data.News
import com.gorisse.thomas.willitfit.data.SizeShortcuts
import com.gorisse.thomas.willitfit.data.MovingDayReminder
import com.gorisse.thomas.willitfit.data.TrialReminder
import com.gorisse.thomas.willitfit.fit.SharedCheck
import com.gorisse.thomas.willitfit.fit.Space
import com.gorisse.thomas.willitfit.fit.checkDoor
import org.junit.Assert.*
import org.junit.Test

class IncomingIntentTest {
    private fun parse(action: String?, extras: Map<String, Any> = emptyMap(), url: String? = null) =
        IncomingIntent.parse(action, url, extras::get)

    @Test fun `launcher and empty or unsupported intents do nothing`() {
        assertNull(parse(Intent.ACTION_MAIN))
        assertNull(parse(null))
        assertNull(parse("unknown"))
        assertNull(parse(Intent.ACTION_SEND))
        assertNull(parse(Intent.ACTION_SEND, mapOf(Intent.EXTRA_TEXT to "  ")))
        assertNull(parse(Intent.ACTION_PROCESS_TEXT, mapOf(Intent.EXTRA_PROCESS_TEXT to 123)))
    }

    @Test fun `share combines subject and CharSequence text while selection uses selected text`() {
        assertEquals(IncomingIntent.Listing("Sofa\n200 x 90 x 85 cm"), parse(Intent.ACTION_SEND,
            mapOf(Intent.EXTRA_SUBJECT to "Sofa", Intent.EXTRA_TEXT to StringBuilder("200 x 90 x 85 cm"))))
        assertEquals(IncomingIntent.Listing("200 x 90 x 85 cm"), parse(Intent.ACTION_PROCESS_TEXT,
            mapOf(Intent.EXTRA_PROCESS_TEXT to StringBuilder("200 x 90 x 85 cm"), Intent.EXTRA_SUBJECT to "ignored")))
        assertEquals(IncomingIntent.Listing("Sofa"), parse(Intent.ACTION_SEND, mapOf(Intent.EXTRA_SUBJECT to "Sofa")))
    }

    @Test fun `links keep the named space in both fragment and query forms`() {
        val spaces = mapOf(
            Space.DOOR to "door=80x204", Space.BOOT to "boot=100x80x150x120x100",
            Space.HALL to "hall=100x120x240", Space.LIFT to "lift=80x200x120x150x220",
            Space.STAIRS to "stairs=100x220x18x28x0",
        )
        spaces.forEach { (space, payload) ->
            val query = "o=200x90x85&$payload"
            for (separator in listOf("#", "?")) {
                val result = parse(Intent.ACTION_VIEW, url = SharedCheck.LINK_BASE + separator + query) as IncomingIntent.Check
                assertEquals(space, result.check.space)
                assertEquals(SharedCheck.parse(query), result.check)
            }
        }
        val objectOnly = parse(Intent.ACTION_VIEW, url = SharedCheck.LINK_BASE + "#o=200x90x85") as IncomingIntent.Check
        assertNull(objectOnly.check.space)
    }

    @Test fun `iOS card attachment reopens the five centimetre door shortfall`() {
        val url = javaClass.getResource("/ios-door-card-url.txt")!!.readText().trim()
        val opening = parse(Intent.ACTION_VIEW, url = url)
        assertTrue("The card should open a shared check", opening is IncomingIntent.Check)
        val check = (opening as IncomingIntent.Check).check
        assertEquals(Space.DOOR, check.space)
        val verdict = checkDoor(check.dims, requireNotNull(check.door))
        assertFalse(verdict.fits)
        assertEquals(-5f, verdict.marginCm, 0f)
    }

    @Test fun `unrelated malformed and invalid links are ignored`() {
        listOf("http://${SharedCheck.HOST}${SharedCheck.PATH}#o=200x90x85",
            "https://example.com${SharedCheck.PATH}#o=200x90x85",
            "https://${SharedCheck.HOST}/willitfit/check/other#o=200x90x85",
            SharedCheck.LINK_BASE + "#o=0x90x85", "%%%", SharedCheck.LINK_BASE,
        ).forEach { assertNull(it, parse(Intent.ACTION_VIEW, url = it)) }
        assertNull(parse(Intent.ACTION_MAIN, url = SharedCheck.LINK_BASE + "#o=200x90x85"))
    }

    @Test fun `size shortcuts validate sizes and retain their used id`() {
        val extras = mapOf<String, Any>(SizeShortcuts.WIDTH to 200.0, SizeShortcuts.DEPTH to 90.0,
            SizeShortcuts.HEIGHT to 85.0, SizeShortcuts.ID to "size_2000x900x850")
        val result = parse(SizeShortcuts.ACTION, extras) as IncomingIntent.Size
        assertEquals(SizeShortcuts.dimensions(SizeShortcuts.ACTION, extras::get), result.dimensions)
        assertEquals("size_2000x900x850", result.shortcutId)
        assertNull(parse(SizeShortcuts.ACTION, extras - SizeShortcuts.HEIGHT))
        assertNull(parse(SizeShortcuts.ACTION, extras + (SizeShortcuts.WIDTH to -1.0)))
    }

    @Test fun `news and trial reminder destinations survive parsing`() {
        listOf(News.OPEN_DOOR, News.OPEN_BOOT, News.OPEN_HALL, News.OPEN_LIFT, News.OPEN_STAIRS,
            News.OPEN_TAPE, News.OPEN_MY_HOME, TrialReminder.OPEN_SETTINGS, MovingDayReminder.OPEN_MY_HOME).forEach {
            assertEquals(IncomingIntent.Note(it), parse(null, mapOf(News.EXTRA_OPEN to it)))
        }
        assertNull(parse(null, mapOf(News.EXTRA_OPEN to 42)))
    }

    @Test fun `fragment takes precedence over query and valid links take precedence over notes`() {
        val result = parse(Intent.ACTION_VIEW, mapOf(News.EXTRA_OPEN to News.OPEN_BOOT),
            SharedCheck.LINK_BASE + "?o=100x80x60#o=200x90x85&door=80x204") as IncomingIntent.Check
        assertEquals(200f, result.check.dims.widthCm, 0f)
        assertEquals(Space.DOOR, result.check.space)
    }
}
