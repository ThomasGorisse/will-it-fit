package com.gorisse.thomas.willitfit.capture

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.os.Build
import android.text.TextPaint
import android.util.Log
import com.gorisse.thomas.willitfit.LOG_TAG
import io.github.sceneview.capture.CaptureOverlay
import io.github.sceneview.capture.SceneRecorder
import io.github.sceneview.capture.VideoSettings
import java.io.File

/**
 * The answer as a short silent film: the object carried to the door, stopped or through, with the
 * verdict's card drawn on every frame, so that it reads in a chat without sound or caption.
 *
 * Android 10 and newer only: below, the recorder cannot draw the card on the video.
 */
val canFilm: Boolean get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q

/** The part of the film the door's scene plays. */
enum class FilmBeat(val millis: Long) {
    /** The object waits at the start while the camera settles. Not filmed. */
    WAIT(900),

    /** On its legs, up to the frame that stops it. */
    BLOCKED(1_900),

    /** Into the doorway, a pause there on the margin, and out on the other side. */
    THROUGH(4_100),
}

/** Films kept next to the new one, for apps that read a shared film late. */
private const val KEPT_FILMS = 2

/** A wide-window film uses the same portrait framing as a phone. */
internal fun portraitFilmWidth(width: Int, height: Int): Int = minOf(width, (height * 9f / 16f).toInt())

/** The card's size in a 1080-wide film, and the room to leave under the scene for it. */
const val FILM_CARD_WIDTH = 1080
const val FILM_CARD_HEIGHT = 560
const val FILM_CARD_BOTTOM = 56

/** What the card says during one beat. */
data class FilmCard(
    val verdict: CardVerdict, val title: String, val badge: String, val detail: String, val lines: List<String>, val signature: String,
)

/** Plain colours, so the card can be drawn away from Compose. */
class FilmCardColors(
    val surface: Int, val outline: Int, val text: Int, val muted: Int, val verdict: Int, val badge: Int, val onBadge: Int,
)

/** Draws a card once: the film reuses the picture on every frame. */
fun filmCardPicture(context: Context, card: FilmCard, colors: FilmCardColors): Bitmap {
    val bitmap = Bitmap.createBitmap(FILM_CARD_WIDTH, FILM_CARD_HEIGHT, Bitmap.Config.ARGB_8888)
    val c = Canvas(bitmap)
    fun paint(color: Int, size: Float, bold: Boolean = false) = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        this.color = color
        textSize = size
        if (bold) typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
    }
    val frame = RectF(40f, 4f, FILM_CARD_WIDTH - 40f, FILM_CARD_HEIGHT - 4f)
    c.drawRoundRect(frame, 52f, 52f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = colors.surface })
    c.drawRoundRect(frame, 52f, 52f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = colors.outline; style = Paint.Style.STROKE; strokeWidth = 3f })
    val left = frame.left + 48f
    val right = frame.right - 48f
    var y = frame.top + 44f

    drawMark(c, RectF(left, y, left + 80f, y + 80f), card.verdict, colors.verdict, cut = colors.surface)
    val title = paint(colors.text, 60f, bold = true)
    c.drawText(fit(card.title, title, right - left - 108f), left + 108f, y + 61f, title)
    y += 80f + 30f

    val badge = paint(colors.onBadge, 38f, bold = true)
    val badgeText = fit(card.badge, badge, right - left - 56f)
    val badgeWidth = badge.measureText(badgeText) + 56f
    c.drawRoundRect(RectF(left, y, left + badgeWidth, y + 66f), 33f, 33f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = colors.badge })
    c.drawText(badgeText, left + 28f, y + 46f, badge)
    val room = right - left - badgeWidth - 24f
    // How it is carried goes beside the number, or not at all: never cut to a few letters.
    val detail = paint(colors.muted, 34f)
    if (detail.measureText(card.detail) <= room) c.drawText(card.detail, left + badgeWidth + 24f, y + 45f, detail)
    y += 66f + 14f

    for (line in card.lines) {
        val small = paint(colors.muted, 34f)
        y += 46f
        c.drawText(fit(line, small, right - left), left, y, small)
    }
    val foot = frame.bottom - 118f
    c.drawRect(left, foot, right, foot + 2f, Paint().apply { color = colors.outline })
    val icon = RectF(left, foot + 24f, left + 68f, foot + 92f)
    drawAppIcon(context, c, icon)
    val signature = paint(colors.text, 36f, bold = true)
    c.drawText(fit(card.signature, signature, right - icon.right - 22f), icon.right + 22f, icon.centerY() + 13f, signature)
    return bitmap
}

/** The card of the moment, drawn at the foot of every frame. [show] is called between two beats. */
private class CardOverlay(@Volatile private var card: Bitmap) : CaptureOverlay {
    private val paint = Paint(Paint.FILTER_BITMAP_FLAG)
    private val place = RectF()

    fun show(next: Bitmap) { card = next }

    override fun draw(canvas: Canvas, width: Int, height: Int) {
        val scale = minOf(width, height) / FILM_CARD_WIDTH.toFloat()
        val left = (width - FILM_CARD_WIDTH * scale) / 2f
        val bottom = height - FILM_CARD_BOTTOM * scale
        place.set(left, bottom - FILM_CARD_HEIGHT * scale, left + FILM_CARD_WIDTH * scale, bottom)
        canvas.drawBitmap(card, null, place, paint)
    }
}

/**
 * Films [beats], each with its card, while [play] has the scene act them out. The file, or why
 * there is none. A film cut short (screen left, encoder error) is dropped, never handed on as whole.
 */
suspend fun SceneRecorder.film(
    context: Context,
    beats: List<Pair<FilmBeat, Bitmap>>,
    play: suspend (FilmBeat) -> Unit,
): PhotoResult<File> {
    val dir = File(context.cacheDir, "photos").apply { mkdirs() }
    dir.listFiles()?.filter { it.extension == "mp4" }?.sortedByDescending { it.lastModified() }?.drop(KEPT_FILMS)?.forEach { it.delete() }
    val file = File(dir, "will-it-fit-${System.currentTimeMillis()}.mp4")
    val card = CardOverlay(beats.first().second)
    overlay = card
    var whole = false
    try {
        val limit = beats.sumOf { it.first.millis } + 4_000L
        if (!startRecording(file, VideoSettings(bitRate = 5_000_000, maxDurationMillis = limit))) {
            Log.w(LOG_TAG, "film not started", lastError)
            return PhotoResult.Failure(PhotoFailure.NOT_READY, lastError?.message)
        }
        for ((beat, picture) in beats) {
            card.show(picture)
            play(beat)
        }
        if (!isRecording) return PhotoResult.Failure(PhotoFailure.COPY_FAILED, "film cut short")
        val recording = stopRecording() ?: return PhotoResult.Failure(PhotoFailure.SAVE_FAILED, lastError?.message)
        whole = true
        return PhotoResult.Success(recording.file)
    } finally {
        if (isRecording) stopRecording()
        overlay = null
        if (!whole) file.delete()
    }
}
