package com.gorisse.thomas.willitfit.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.gorisse.thomas.willitfit.fit.Space

/**
 * The five passages in one pill over the 3D, in a wide window: it commands the scene it sits on.
 * As wide as its labels; when large text or a long language does not fit, it scrolls and keeps the
 * chosen passage in view.
 */
@Composable
internal fun PassageCapsule(
    passages: List<Space>,
    labels: List<String>,
    selected: Space,
    icons: Boolean,
    onPick: (Space) -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = StudioTheme.colors
    val scroll = rememberScrollState()
    StudioSheet(shape = StudioTokens.Shape.Pill, modifier = modifier) {
        Row(
            Modifier.testTag("answer_tabs").horizontalScroll(scroll).selectableGroup().padding(4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            passages.forEachIndexed { i, passage ->
                val chosen = selected == passage
                val view = remember { BringIntoViewRequester() }
                if (chosen) LaunchedEffect(labels, scroll.maxValue) { view.bringIntoView() }
                val fill by animateColorAsState(if (chosen) c.inverseSurface else Color.Transparent, label = "passage")
                val ink = if (chosen) c.inverseOnSurface else c.textSecondary
                Row(
                    Modifier.bringIntoViewRequester(view).clip(StudioTokens.Shape.Pill).background(fill)
                        .selectable(selected = chosen, role = Role.RadioButton, onClick = { onPick(passage) })
                        .heightIn(min = 48.dp).padding(horizontal = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (icons) Icon(passage.icon(), contentDescription = null, tint = ink, modifier = Modifier.size(18.dp))
                    Text(labels[i], color = ink, maxLines = 1, softWrap = false, style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    }
}
