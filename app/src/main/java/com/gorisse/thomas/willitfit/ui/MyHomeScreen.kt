package com.gorisse.thomas.willitfit.ui

import android.content.Intent
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Straighten
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.gorisse.thomas.willitfit.R
import com.gorisse.thomas.willitfit.data.MyThings
import com.gorisse.thomas.willitfit.data.Thing
import com.gorisse.thomas.willitfit.fit.Home
import com.gorisse.thomas.willitfit.fit.HomeVerdict
import com.gorisse.thomas.willitfit.fit.Lift
import com.gorisse.thomas.willitfit.fit.Stairs as Staircase
import com.gorisse.thomas.willitfit.fit.LengthUnit
import com.gorisse.thomas.willitfit.fit.Pass
import com.gorisse.thomas.willitfit.fit.Preset
import com.gorisse.thomas.willitfit.fit.Space
import com.gorisse.thomas.willitfit.fit.TapeTarget
import com.gorisse.thomas.willitfit.fit.formatDimensions
import com.gorisse.thomas.willitfit.fit.formatLength
import com.gorisse.thomas.willitfit.fit.formatMargin
import com.gorisse.thomas.willitfit.fit.formatSignedMargin
import com.gorisse.thomas.willitfit.fit.formatNumber
import com.gorisse.thomas.willitfit.fit.homeVerdict
import com.gorisse.thomas.willitfit.fit.movingDay

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

/** Which of the home's spaces the person measured; the others are the typical ones. */
data class HomeTyped(val door: Boolean, val hall: Boolean, val boot: Boolean, val stairs: Boolean = false) {
    /** The way in that nobody measured yet, tried at its usual size. */
    val typicalEntry: Set<Space> get() = setOfNotNull(Space.DOOR.takeUnless { door }, Space.HALL.takeUnless { hall })
}

/**
 * "My home": the front door, the hallway and the car, typed once in the checks, and the person's
 * own things by name. Moving day answers every thing for every space at once.
 */
@Composable
fun MyHomeScreen(
    home: Home,
    answers: MyHomeVerdicts,
    typed: HomeTyped,
    things: List<Thing>,
    current: Thing,
    unit: LengthUnit,
    onAdd: (Thing) -> Unit,
    onRemove: (Thing) -> Unit,
    onRename: (Thing, String) -> Unit,
    onPick: (Thing) -> Unit,
    onSpace: (Space) -> Unit,
    onBack: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val context = LocalContext.current
    // Names, dialogs and units do not change a fit. The activity's ViewModel retains the
    // last completed map across rotation and input changes, keeping the list and scroll stable.
    val sizes = remember(things) { things.map { it.dims }.toSet() }
    val result = answers.result
    LaunchedEffect(home, sizes) {
        answers.refresh(home, sizes) {
            withContext(Dispatchers.Default) {
                sizes.associateWith { size ->
                    ensureActive()
                    movingDay(size, home)
                }
            }
        }
    }
    val cards = remember(result, home, things, typed.boot) { answers.cardsFor(home, things, typed.boot) }
    val rows = cards.mapNotNull { (thing, row) -> row?.let { thing to it } }
    // A new home can be shared once every object has its current answer.
    val answersReady = result?.let { it.home == home && it.sizes == sizes } == true && rows.size == things.size
    val shareLabel = stringResource(R.string.home_my_share)
    val checklist = movingDayChecklist(
        rows, unit,
        stringResource(R.string.space_door),
        stringResource(R.string.space_hall),
        stringResource(R.string.space_boot),
        bootTyped = typed.boot, lift = stringResource(R.string.space_lift), stairs = stringResource(R.string.space_stairs),
        seatsDown = stringResource(R.string.boot_yes_seats_down), typical = typed.typicalEntry,
    )
    var editingName by rememberSaveable { mutableStateOf<String?>(null) }
    val editing = things.firstOrNull { it.name == editingName }
    if (editing != null) {
        key(editing.name) {
            EditThingDialog(
                editing, things,
                onDismiss = { editingName = null },
                onRename = { onRename(editing, it); editingName = null },
                onRemove = { onRemove(editing); editingName = null },
            )
        }
    }
    AppScaffold(
        title = stringResource(R.string.home_my_title), onBack = onBack,
        actions = {
            if (things.isNotEmpty()) IconButton(onClick = {
                val intent = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_TEXT, checklist)
                }
                context.startActivity(Intent.createChooser(intent, shareLabel))
            }, enabled = answersReady) {
                Icon(Icons.Outlined.Share, shareLabel)
            }
        },
    ) { padding ->
        Box(
            Modifier.fillMaxSize().padding(padding).consumeWindowInsets(padding).imePadding(),
            contentAlignment = Alignment.TopCenter,
        ) {
            Column(Modifier.formWidth().fillMaxSize().verticalScroll(rememberScrollState())) {
                SectionTitle(stringResource(R.string.home_my_spaces))
                SpaceItem(
                    Space.DOOR.icon(), stringResource(Space.DOOR.label()),
                    "${formatNumber(home.door.widthCm, unit)} × ${formatLength(home.door.heightCm, unit)}",
                    typed.door, onClick = { onSpace(Space.DOOR) },
                )
                SpaceItem(
                    Space.HALL.icon(), stringResource(Space.HALL.label()),
                    // The line gives the width and the turn: a side nobody gave is asked for, as for the lift.
                    home.missingHall.firstOrNull { it != TapeTarget.HALL_CEILING }?.let { stringResource(it.label()) + " ?" } ?: stringResource(
                        R.string.home_my_hall_sizes,
                        formatLength(home.hall.widthCm, unit), formatLength(home.hall.turnWidthCm, unit),
                    ),
                    typed.hall, onClick = { onSpace(Space.HALL) },
                )
                SpaceItem(
                    Space.BOOT.icon(), stringResource(Space.BOOT.label()),
                    if (typed.boot && home.missingBoot.isNotEmpty()) stringResource(home.missingBoot.first().label()) + " ?"
                    else stringResource(
                        R.string.home_my_boot_sizes,
                        "${formatNumber(home.boot.openingWidthCm, unit)} × ${formatLength(home.boot.openingHeightCm, unit)}",
                    ),
                    typed.boot, onClick = { onSpace(Space.BOOT) },
                )

                SpaceItem(
                    Space.LIFT.icon(), stringResource(Space.LIFT.label()),
                    if (home.lift != null && home.missingLift.isNotEmpty()) stringResource(home.missingLift.first().label()) + " ?"
                    else (home.lift ?: Lift.typicalFor(unit)).let {
                        "${formatNumber(it.cabinWidthCm, unit)} × ${formatNumber(it.cabinDepthCm, unit)} × ${formatLength(it.cabinHeightCm, unit)}"
                    },
                    home.lift != null, onClick = { onSpace(Space.LIFT) },
                )
                SpaceItem(
                    Space.STAIRS.icon(), stringResource(Space.STAIRS.label()),
                    (home.stairs ?: Staircase.typicalFor(unit)).let {
                        "${formatNumber(it.widthCm, unit)} × ${formatLength(it.headroomCm, unit)}"
                    }, typed.stairs, onClick = { onSpace(Space.STAIRS) },
                )
                Spacer(Modifier.height(8.dp))
                SectionTitle(stringResource(R.string.home_my_moving_day))
                if (things.isNotEmpty()) {
                    MovingDayDateRow()
                    val inCount = rows.count { it.second.getsIn }
                    if (typed.typicalEntry.isNotEmpty()) Text(
                        stringResource(R.string.listing_typical),
                        style = MaterialTheme.typography.bodyMedium,
                        color = scheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 24.dp, vertical = 4.dp),
                    ) else if (answersReady) Text(
                        stringResource(R.string.home_my_summary, inCount, things.size),
                        style = MaterialTheme.typography.bodyLarge,
                        modifier = Modifier.padding(horizontal = 24.dp, vertical = 4.dp),
                    )
                } else {
                    Text(
                        stringResource(R.string.home_my_empty),
                        style = MaterialTheme.typography.bodyMedium,
                        color = scheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 24.dp, vertical = 4.dp),
                    )
                }
                Column(
                    Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    cards.forEach { (thing, row) ->
                        ThingCard(thing, unit, row?.let { homeVerdict(it, typed.boot, typed.typicalEntry) }, if (row == null) emptyList() else listOfNotNull(
                            Space.DOOR to row.door,
                            Space.HALL to row.hall,
                            row.lift?.let { Space.LIFT to it },
                            row.stairs?.let { Space.STAIRS to it },
                            if (typed.boot) Space.BOOT to row.boot else null,
                        ), onClick = { onPick(thing) }, onRemove = { onRemove(thing) },
                            onLongClick = { editingName = thing.name })
                    }
                }
                AddThing(current, unit, things, onAdd = onAdd)
                Spacer(Modifier.height(16.dp))
            }
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.onSurface,
        modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 16.dp, bottom = 4.dp),
    )
}

@Composable
private fun SpaceItem(icon: ImageVector, name: String, sizes: String, typed: Boolean, onClick: () -> Unit) {
    ListItem(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 8.dp),
        headlineContent = { Text(name) },
        supportingContent = {
            Text(if (typed) sizes else stringResource(R.string.home_my_not_measured, sizes))
        },
        leadingContent = { Icon(icon, null, tint = MaterialTheme.colorScheme.onSurface) },
        trailingContent = {
            StudioSecondaryButton(
                text = stringResource(if (typed) R.string.home_my_edit else R.string.home_my_measure),
                onClick = onClick,
                compact = true,
            )
        },
        colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surface),
    )
}

@Composable
private fun ThingCard(
    thing: Thing,
    unit: LengthUnit,
    verdict: HomeVerdict?,
    passes: List<Pair<Space, Pass>>,
    onClick: () -> Unit,
    onRemove: () -> Unit,
    onLongClick: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = scheme.surfaceContainerHigh),
        modifier = Modifier.fillMaxWidth().combinedClickable(
            onClick = onClick,
            onLongClick = onLongClick,
            onLongClickLabel = stringResource(R.string.home_my_manage),
        ),
    ) {
        Row(Modifier.padding(start = 12.dp, top = 12.dp, bottom = 12.dp), verticalAlignment = Alignment.Top) {
            val preset = Preset.byId(thing.dims.presetId)
            Box(Modifier.size(48.dp), contentAlignment = Alignment.Center) {
                if (preset != null) Image(
                    painterResource(preset.thumbnail()), null,
                    contentScale = ContentScale.Fit, modifier = Modifier.size(48.dp),
                ) else Icon(Icons.Outlined.Inventory2, null, tint = scheme.onSurfaceVariant)
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    thing.name,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
                Text(
                    formatDimensions(thing.dims, unit),
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(8.dp))
                verdict?.exampleTitle()?.let {
                    Text(it, style = MaterialTheme.typography.labelLarge, color = scheme.onSurfaceVariant)
                    Spacer(Modifier.height(4.dp))
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (passes.isEmpty()) androidx.compose.material3.LinearProgressIndicator()
                    passes.forEach { (space, pass) ->
                        PassChip(space.icon(), stringResource(space.label()), pass, unit, space in verdict?.typical.orEmpty())
                    }
                }
            }
            IconButton(onClick = onRemove) {
                Icon(Icons.Outlined.Close, stringResource(R.string.home_my_remove, thing.name), tint = scheme.onSurfaceVariant)
            }
        }
    }
}

/** As on the check screen, sizes nobody gave are named as an example. */
@Composable
internal fun HomeVerdict.exampleTitle(): String? {
    if (!isExample) return null
    val spaces = passes.map { it.first }.filter { it in typical }.map { stringResource(it.label()) }
    return stringResource(R.string.result_example, spaces.joinToString(", "))
}

@Composable
internal fun Pass.verificationText(): String = missing?.let { stringResource(it.label()) + " ?" }
    ?: stringResource(R.string.lift_check_entry)

/** What a chip shows beside its tick or its cross: "+12 cm", "−5 cm", "< 0.1 cm". */
internal fun passMarginText(pass: Pass, unit: LengthUnit): String =
    formatSignedMargin(pass.marginCm, unit, over = !pass.fits)

@Composable
internal fun PassChip(icon: ImageVector, name: String, pass: Pass, unit: LengthUnit, typical: Boolean = false) {
    val scheme = MaterialTheme.colorScheme
    if (pass.needsCheck) {
        Text(pass.verificationText(), style = MaterialTheme.typography.labelLarge)
        return
    }
    val margin = formatMargin(pass.marginCm, unit)
    val condition = if (pass.rearSeatsDown) " · " + stringResource(R.string.boot_yes_seats_down) else ""
    val answer = stringResource(
        if (!pass.fits) R.string.home_my_pass_no else if (pass.isTight) R.string.home_my_pass_tight else R.string.home_my_pass_yes,
        name, margin,
    ) + condition
    val said = if (typical) stringResource(R.string.result_example, answer) else answer
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.clearAndSetSemantics { contentDescription = said }) {
        Icon(icon, null, Modifier.size(18.dp), tint = scheme.onSurfaceVariant)
        Spacer(Modifier.width(4.dp))
        Icon(
            if (typical) Icons.Outlined.Straighten else fitVerdictIcon(pass.fits, pass.isTight), null, Modifier.size(18.dp),
            tint = if (typical) scheme.onSurfaceVariant else StudioTheme.colors.verdictColor(pass.fits, pass.isTight),
        )
        Spacer(Modifier.width(2.dp))
        Text(
            passMarginText(pass, unit) + condition,
            style = MaterialTheme.typography.labelLarge,
            color = if (pass.fits || typical) scheme.onSurface else scheme.error,
        )
    }
}

@Composable
private fun AddThing(current: Thing, unit: LengthUnit, things: List<Thing>, onAdd: (Thing) -> Unit) {
    var name by rememberSaveable(current.dims) { mutableStateOf("") }
    val full = things.size >= MyThings.MAX
    // With nothing typed, the object on screen may already be in the list: say so, add nothing.
    val alreadyKept = MyThings.cleanName(name).isEmpty() && MyThings.contains(things, current)
    val proposed = if (alreadyKept) current.name else MyThings.proposedName(things, name, defaultName = current.name)
    val conflict = MyThings.hasNameConflict(things, name)
    val unique = MyThings.canName(things, proposed)
    val canAdd = !full && current.dims.isValid && unique && !alreadyKept
    val bringIntoView = remember { BringIntoViewRequester() }
    var focused by remember { mutableStateOf(false) }
    val imeBottom = WindowInsets.ime.getBottom(LocalDensity.current)
    // Revisit the whole row as the keyboard opens, so the name and Keep button stay together.
    LaunchedEffect(imeBottom, focused, things.size, unique) {
        if (focused) bringIntoView.bringIntoView()
    }
    val add = {
        if (canAdd) { onAdd(current.copy(name = proposed)); name = "" }
    }
    Text(
        stringResource(R.string.home_my_add_title, formatDimensions(current.dims, unit)),
        style = MaterialTheme.typography.bodyMedium,
        modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 8.dp),
    )
    Row(
        Modifier.padding(horizontal = 16.dp, vertical = 8.dp).fillMaxWidth().bringIntoViewRequester(bringIntoView),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        StudioOutlinedTextField(
            value = name,
            onValueChange = { name = it.take(MyThings.MAX_NAME) },
            placeholder = { Text(proposed, maxLines = 1, overflow = TextOverflow.Ellipsis) },
            label = { Text(stringResource(R.string.home_my_name)) },
            enabled = !full,
            isError = conflict,
            supportingText = when {
                conflict -> ({ Text(stringResource(R.string.home_my_name_taken)) })
                alreadyKept -> ({ Text(stringResource(R.string.listing_kept)) })
                else -> null
            },
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { add() }),
            modifier = Modifier.weight(1f).onFocusChanged { focused = it.isFocused },
        )
        Spacer(Modifier.width(8.dp))
        StudioPrimaryButton(
            text = stringResource(R.string.home_my_add), onClick = add, enabled = canAdd,
        )
    }
}

@Composable
private fun EditThingDialog(
    thing: Thing,
    things: List<Thing>,
    onDismiss: () -> Unit,
    onRename: (String) -> Unit,
    onRemove: () -> Unit,
) {
    var name by rememberSaveable { mutableStateOf(thing.name) }
    val cleaned = MyThings.cleanName(name)
    val valid = MyThings.canName(things, cleaned, exceptName = thing.name)
    val duplicate = cleaned.isNotEmpty() && !valid
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.home_my_manage)) },
        text = {
            StudioOutlinedTextField(
                value = name,
                onValueChange = { name = it.take(MyThings.MAX_NAME) },
                label = { Text(stringResource(R.string.home_my_name)) },
                isError = duplicate,
                supportingText = if (duplicate) ({ Text(stringResource(R.string.home_my_name_taken)) }) else null,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { if (valid) onRename(cleaned) }),
                modifier = Modifier.fillMaxWidth(),
            )
        },
        confirmButton = {
            TextButton(onClick = { onRename(cleaned) }, enabled = valid) {
                Text(stringResource(R.string.home_my_rename))
            }
        },
        dismissButton = {
            Row {
                TextButton(onClick = onRemove) {
                    Text(stringResource(R.string.home_my_delete), color = MaterialTheme.colorScheme.error)
                }
                TextButton(onClick = onDismiss) { Text(stringResource(R.string.home_my_cancel)) }
            }
        },
    )
}
