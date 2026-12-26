package com.gorisse.thomas.willitfit.ui

import androidx.compose.foundation.BorderStroke
import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.outlined.Circle
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Stairs
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.gorisse.thomas.willitfit.R
import com.gorisse.thomas.willitfit.fit.Preset

/** Home's thumbnail cards introduce the object; space cards use My home's familiar icons. */
@Composable
fun OnboardingScreen(step: Int, selectedPreset: String?, spaces: Set<String>, onPreset: (Preset?) -> Unit,
    onSpaces: (Set<String>) -> Unit, onNext: () -> Unit, onSkip: () -> Unit, onBack: () -> Unit) {
    AppScaffold(title = "", onBack = onBack, actions = {
        TextAction(text = stringResource(R.string.onboarding_skip), onClick = onSkip)
    }) { padding ->
        Column(Modifier.padding(padding).formWidth().fillMaxSize().navigationBarsPadding()) {
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 24.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp)) {
                LinearProgressIndicator(progress = { step / 2f }, modifier = Modifier.fillMaxWidth(),
                    color = MaterialTheme.colorScheme.onSurface, trackColor = MaterialTheme.colorScheme.surfaceContainerHigh)
                Text(stringResource(if (step == 1) R.string.onboarding_object else R.string.onboarding_spaces),
                    style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                if (step == 1) {
                    (Preset.entries.toList() + null).chunked(3).forEach { row ->
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            row.forEach { preset ->
                                PresetCard(compact = true, selected = selectedPreset == preset?.id,
                                    label = stringResource(preset?.label() ?: R.string.onboarding_other),
                                    onClick = { onPreset(preset) }, modifier = Modifier.weight(1f), wrapLabel = true) {
                                    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                                        if (preset != null) Image(painterResource(preset.thumbnail()), null,
                                            contentScale = ContentScale.Fit, modifier = Modifier.size(64.dp))
                                        else Box(Modifier.size(64.dp), contentAlignment = Alignment.Center) {
                                            Icon(Icons.Outlined.Edit, null)
                                        }
                                        if (selectedPreset == preset?.id) Icon(Icons.Filled.CheckCircle, null,
                                            Modifier.align(Alignment.TopEnd).size(20.dp))
                                    }
                                }
                            }
                        }
                    }
                } else {
                    listOf(
                        Triple("DOOR", R.string.space_door, R.drawable.space_door),
                        Triple("HALL", R.string.space_hall, R.drawable.space_hall),
                        Triple("BOOT", R.string.space_boot, R.drawable.space_boot),
                        Triple("LIFT", R.string.space_lift, R.drawable.space_lift),
                    ).chunked(2).forEach { row ->
                        // Both cards of a row as tall as the taller, should a label wrap.
                        Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            row.forEach { (key, label, picture) ->
                                SpaceCard(stringResource(label), picture, key in spaces, Modifier.weight(1f).fillMaxHeight()) {
                                    onSpaces(togglePassage(spaces, key))
                                }
                            }
                        }
                    }
                    // Stairs has no miniature yet: a compact band keeps all five choices whole above Continue.
                    SpaceBand(stringResource(R.string.space_stairs), "STAIRS" in spaces) {
                        onSpaces(togglePassage(spaces, "STAIRS"))
                    }
                }
                Spacer(Modifier.height(4.dp))
            }
            val canContinue = canContinueOnboarding(step, selectedPreset, spaces)
            if (!canContinue) Text(stringResource(R.string.onboarding_choose_option),
                modifier = Modifier.padding(horizontal = 24.dp), style = MaterialTheme.typography.bodyMedium)
            StudioPrimaryButton(
                text = stringResource(R.string.onboarding_next),
                onClick = onNext, enabled = canContinue,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 16.dp).testTag("onboarding_next_$step"),
            )
        }
    }
}

/**
 * A large target and explicit check mark make these independent choices easy to recognise. Each
 * passage is drawn as a miniature, the vermilion sofa going through it, in the style of the object
 * thumbnails of the first step (tools/furniture/make_spaces.py): the first page had pictures, this
 * one only icons in empty cards.
 */
@Composable
private fun SpaceCard(label: String, @DrawableRes picture: Int, chosen: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val studio = StudioTheme.colors
    Card(onClick = onClick, modifier = modifier.semantics { selected = chosen; role = Role.Checkbox },
        shape = RoundedCornerShape(16.dp),
        colors = studioSelectionCardColors(chosen, unselectedContainer = studio.surfaceHigh),
        border = if (chosen) studio.selectedBorder else BorderStroke(2.dp, Color.Transparent)) {
        Box(Modifier.fillMaxSize()) {
            Column(Modifier.fillMaxWidth().padding(bottom = 16.dp)) {
                Image(painterResource(picture), null, contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxWidth().aspectRatio(4f / 3f).padding(8.dp))
                Text(label, style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(horizontal = 16.dp))
            }
            Icon(if (chosen) Icons.Filled.CheckCircle else Icons.Outlined.Circle, null,
                Modifier.align(Alignment.TopEnd).padding(8.dp).size(if (chosen) 32.dp else 24.dp),
                tint = if (chosen) studio.inverseOnSurface else studio.textSecondary)
        }
    }
}

/** The same choice as [SpaceCard], as a compact band for a passage without a miniature. */
@Composable
private fun SpaceBand(label: String, chosen: Boolean, onClick: () -> Unit) {
    val studio = StudioTheme.colors
    Card(onClick = onClick, modifier = Modifier.fillMaxWidth().heightIn(min = 72.dp).semantics { selected = chosen; role = Role.Checkbox },
        shape = RoundedCornerShape(16.dp),
        colors = studioSelectionCardColors(chosen, unselectedContainer = studio.surfaceHigh),
        border = if (chosen) studio.selectedBorder else BorderStroke(2.dp, Color.Transparent)) {
        Row(Modifier.fillMaxWidth().heightIn(min = 72.dp).padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Outlined.Stairs, null, Modifier.size(32.dp))
            Text(label, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f).padding(horizontal = 16.dp))
            Icon(if (chosen) Icons.Filled.CheckCircle else Icons.Outlined.Circle, null, Modifier.size(if (chosen) 32.dp else 24.dp),
                tint = if (chosen) studio.inverseOnSurface else studio.textSecondary)
        }
    }
}
