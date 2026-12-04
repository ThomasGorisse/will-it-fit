package com.gorisse.thomas.willitfit.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.ui.Alignment
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.InlineTextContent
import androidx.compose.foundation.text.appendInlineContent
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.ArrowOutward
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.Placeholder
import androidx.compose.ui.text.PlaceholderVerticalAlign
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.unit.em

/** A standalone text navigation action: neutral ink and a decorative destination glyph. */
@Composable
fun TextAction(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    external: Boolean = false,
    overMedia: Boolean = false,
) {
    val ink = if (overMedia) WifPalette.Dark.text else StudioTheme.colors.text
    // No start padding: the words line up with the text column above them, as plain text did.
    TextButton(
        onClick = onClick, modifier = modifier, colors = ButtonDefaults.textButtonColors(contentColor = ink),
        contentPadding = PaddingValues(start = 0.dp, top = 8.dp, end = 12.dp, bottom = 8.dp),
    ) {
        Text(text, modifier = Modifier.weight(1f, fill = false))
        Spacer(Modifier.width(StudioTokens.Space.Xs))
        TextActionIcon(external, ink)
    }
}

/** Original offsets in prose; adding a glyph must not rewrite the notice or its spoken words. */
data class TextActionLink(val start: Int, val end: Int, val url: String)

/** The same action inside required prose, with each external glyph included in its link span. */
@Composable
fun TextAction(text: String, links: List<TextActionLink>, onOpen: (String) -> Unit, modifier: Modifier = Modifier) {
    val ink = StudioTheme.colors.text
    val content = buildAnnotatedString {
        var cursor = 0
        links.sortedBy { it.start }.forEachIndexed { index, link ->
            append(text.substring(cursor, link.start))
            val start = length
            append(text.substring(link.start, link.end))
            // A silent placeholder: TalkBack reads the original linked words, never the glyph.
            appendInlineContent("external-$index", "\u200B")
            addLink(LinkAnnotation.Url(link.url, TextLinkStyles(SpanStyle(color = ink))) { onOpen(link.url) }, start, length)
            cursor = link.end
        }
        append(text.substring(cursor))
    }
    Text(content, modifier = modifier, inlineContent = links.indices.associate { index ->
        // The arrow's own artwork leaves about a fifth of its box empty on each side. The text keeps a 0.75 em slot and
        // the 1 em glyph is centred over it, so the word, the arrow and the punctuation after it sit close and even.
        "external-$index" to InlineTextContent(Placeholder(0.75.em, 1.em, PlaceholderVerticalAlign.TextCenter)) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                TextActionIcon(
                    external = true, ink = ink,
                    modifier = Modifier.wrapContentWidth(unbounded = true).fillMaxHeight()
                        .aspectRatio(1f, matchHeightConstraintsFirst = true),
                )
            }
        }
    })
}

@Composable
private fun TextActionIcon(external: Boolean, ink: Color, modifier: Modifier = Modifier.size(StudioTokens.Space.Gutter)) {
    Icon(
        if (external) Icons.Outlined.ArrowOutward else Icons.AutoMirrored.Outlined.KeyboardArrowRight,
        contentDescription = null,
        tint = ink,
        modifier = modifier,
    )
}

/**
 * The studio's shared art direction (`StudioTokens`, `WifPalette`): Warm Stone with one vermilion
 * (the hub's brand-wif: CTA #C64220 by day, #E5714F at night), light by default, warm basalt #131210 at night. No teal
 * in the chrome, no cold blue-green, no violet: one accent per app, emerald only for "it fits".
 *
 * The named colours below are the few the 3D stages and the drawn plans need beyond the scheme,
 * all taken from [WifPalette] or warmed to sit with it.
 */
object Palette2026 {
    val WarmStone = WifPalette.Light.background
    /** Warm basalt: the night background, and the ink drawn on the light plans. */
    val DeepGraphite = WifPalette.Dark.background
    val EmeraldLight = WifPalette.Light.success
    val EmeraldDark = WifPalette.Dark.success

    // The 3D stage's wall behind the sheet, as a material: the scene's sun and night lamp darken
    // it, so night starts lighter than basalt to land on it (a #26282C wall rendered pitch black).
    val StageLight = Color(0xFFE9E5DC)
    val StageDark = Color(0xFF5E5A54)

    // The object's footprint on the drawn hallway plan: neutral ink, where it was the brand teal.
    val PlanObjectLight = WifPalette.Light.textSecondary
    val PlanObjectDark = Color(0xFF9C968C)
}

/** Semantic colours the charter adds to M3: green for "it goes through", and only that. */
object FitColors {
    @Composable fun success(): Color = StudioTheme.colors.success
}

/** The full studio palette of the current theme, for what M3's roles do not name (hairline, accentOnBg). */
val LocalStudioColors = staticCompositionLocalOf { WifPalette.Light }

object StudioTheme {
    val colors: StudioColorScheme
        @Composable @ReadOnlyComposable get() = LocalStudioColors.current
}

/**
 * Inter is not bundled: the system sans with the studio's six-role scale. Every figure in the app
 * is a size that changes as it is typed or measured, so every style takes tabular figures: a
 * "187 cm" never shifts when it becomes "188 cm".
 */
private val WifTypography = StudioTokens.Type.materialTypography().let { t ->
    fun androidx.compose.ui.text.TextStyle.tnum() = copy(fontFeatureSettings = StudioTokens.Type.TabularNumerals)
    t.copy(
        displayLarge = t.displayLarge.tnum(), displayMedium = t.displayMedium.tnum(), displaySmall = t.displaySmall.tnum(),
        headlineLarge = t.headlineLarge.tnum(), headlineMedium = t.headlineMedium.tnum(), headlineSmall = t.headlineSmall.tnum(),
        titleLarge = t.titleLarge.tnum(), titleMedium = t.titleMedium.tnum(), titleSmall = t.titleSmall.tnum(),
        bodyLarge = t.bodyLarge.tnum(), bodyMedium = t.bodyMedium.tnum(), bodySmall = t.bodySmall.tnum(),
        labelLarge = t.labelLarge.tnum(), labelMedium = t.labelMedium.tnum(), labelSmall = t.labelSmall.tnum(),
    )
}

@Composable
fun WillItFitTheme(content: @Composable () -> Unit) {
    // Light unless the phone is in dark mode; never the wallpaper's colours: the buttons, the AR
    // overlay and the store captures all speak the same vermilion.
    val dark = isSystemInDarkTheme()
    val studio = WifPalette.forTheme(dark)
    CompositionLocalProvider(LocalStudioColors provides studio) {
        MaterialTheme(
            colorScheme = studio.toMaterialColorScheme(dark),
            typography = WifTypography,
            shapes = StudioTokens.Shape.materialShapes(),
            content = content,
        )
    }
}

/**
 * The fit screens (door, boot, hallway, lift) and the AR overlay. They used to switch to a
 * vermilion scheme of their own over a teal app; the whole app now speaks vermilion, so this is
 * the app theme itself, kept as a name for the screens that wrap themselves in it.
 */
@Composable
fun Palette2026Theme(content: @Composable () -> Unit) = WillItFitTheme(content)
