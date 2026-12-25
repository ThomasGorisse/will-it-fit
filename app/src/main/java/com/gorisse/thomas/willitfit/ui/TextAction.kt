package com.gorisse.thomas.willitfit.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.InlineTextContent
import androidx.compose.foundation.text.appendInlineContent
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.ArrowOutward
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.Placeholder
import androidx.compose.ui.text.PlaceholderVerticalAlign
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em

/** A standalone text navigation action: neutral ink and a decorative destination glyph. */
@Composable
fun TextAction(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    external: Boolean = false,
    overMedia: Boolean = false,
    shape: Shape = ButtonDefaults.textShape,
    inset: Boolean = false,
) {
    val ink = if (overMedia) WifPalette.Dark.textPrimary else StudioTheme.colors.textPrimary
    // Inset wrapping references so a tall pill cannot clip their first and last lines.
    // Other actions stay flush with the text column above them.
    TextButton(
        onClick = onClick, modifier = modifier, colors = ButtonDefaults.textButtonColors(contentColor = ink),
        shape = if (inset) RoundedCornerShape(12.dp) else shape,
        contentPadding = PaddingValues(start = if (inset) 12.dp else 0.dp, top = 8.dp, end = 12.dp, bottom = 8.dp),
    ) {
        Text(text, modifier = Modifier.weight(1f, fill = false))
        Spacer(Modifier.width(StudioTokens.Space.Xs))
        TextActionIcon(external, ink)
    }
}

/** Include the decorative arrow in the tap target while keeping the original words for TalkBack. */
internal fun ArCoreNotice.linkedText(ink: Color, onOpen: (String) -> Unit): AnnotatedString = buildAnnotatedString {
    var cursor = 0
    links.forEachIndexed { index, link ->
        append(TEXT.substring(cursor, link.start))
        val start = length
        append(TEXT.substring(link.start, link.end))
        appendInlineContent("external-$index", "\u200B")
        addLink(LinkAnnotation.Url(link.url, TextLinkStyles(SpanStyle(color = ink))) { onOpen(link.url) }, start, length)
        cursor = link.end
    }
    append(TEXT.substring(cursor))
}

@Composable
internal fun ArCoreNoticeText(onOpen: (String) -> Unit) {
    val ink = StudioTheme.colors.textPrimary
    Text(ArCoreNotice.linkedText(ink, onOpen), inlineContent = ArCoreNotice.links.indices.associate { index ->
        // Centre a 1 em arrow over a narrower slot to keep the following punctuation close.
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
