package com.gorisse.thomas.willitfit.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.DirectionsCar
import androidx.compose.material.icons.outlined.DoorFront
import androidx.compose.material.icons.outlined.Elevator
import androidx.compose.material.icons.outlined.Straighten
import androidx.compose.material.icons.outlined.Stairs
import androidx.compose.material.icons.outlined.TurnRight
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.gorisse.thomas.willitfit.R
import com.gorisse.thomas.willitfit.data.MyThings
import com.gorisse.thomas.willitfit.data.Thing
import com.gorisse.thomas.willitfit.fit.Dimensions
import com.gorisse.thomas.willitfit.fit.Home
import com.gorisse.thomas.willitfit.fit.LengthUnit
import com.gorisse.thomas.willitfit.fit.Space
import com.gorisse.thomas.willitfit.fit.formatDimensions
import com.gorisse.thomas.willitfit.fit.formatMargin
import com.gorisse.thomas.willitfit.fit.homeVerdict
import com.gorisse.thomas.willitfit.fit.movingDay

/**
 * A listing shared to the app, answered at once for the whole home: does it get in, and where it
 * is stopped. The sizes are read on the phone from the shared text; nothing is fetched.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ListingSheet(
    name: String?,
    dims: Dimensions,
    home: Home,
    typed: HomeTyped,
    unit: LengthUnit,
    things: List<Thing>,
    /** Whether it can be kept under that name: not when My home is full (as in My home itself). */
    canKeep: (String) -> Boolean,
    onSee: (Space) -> Unit,
    onKeep: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val verdict = homeVerdict(movingDay(dims, home), typed.boot, typed.typicalEntry)
    val title = name ?: objectName(dims)
    val kept = MyThings.contains(things, title, dims)
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(
            Modifier.formWidth().align(Alignment.CenterHorizontally).verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp).navigationBarsPadding().padding(bottom = 16.dp),
        ) {
            Text(
                stringResource(R.string.listing_from),
                style = MaterialTheme.typography.labelLarge,
                color = scheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                title,
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
                maxLines = 2,
            )
            Text(formatDimensions(dims, unit), style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant)
            Spacer(Modifier.height(16.dp))

            val blocked = verdict.blockedAt
            val pending = verdict.toVerify?.second
            val checkEntry = pending != null
            val answer = when {
                blocked != null -> stringResource(
                    R.string.home_my_pass_no, stringResource(blocked.first.label()), formatMargin(blocked.second.marginCm, unit),
                )
                pending != null -> pending.verificationText()
                verdict.tight -> stringResource(R.string.listing_tight)
                else -> stringResource(R.string.listing_gets_in)
            }
            // Sizes nobody gave are named first, without the colour of a yes or a no.
            val exampleTitle = verdict.exampleTitle()
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.semantics { heading() }) {
                Icon(
                    if (checkEntry || exampleTitle != null) Icons.Outlined.Straighten else fitVerdictIcon(blocked == null, verdict.tight),
                    null, Modifier.size(28.dp),
                    tint = when {
                        exampleTitle != null -> scheme.onSurfaceVariant
                        checkEntry -> StudioTheme.colors.warning
                        else -> StudioTheme.colors.verdictColor(blocked == null, verdict.tight)
                    },
                )
                Spacer(Modifier.width(10.dp))
                Text(exampleTitle ?: answer, style = MaterialTheme.typography.headlineSmall)
            }
            if (exampleTitle != null) {
                Spacer(Modifier.height(4.dp))
                Text(answer, style = MaterialTheme.typography.bodyLarge)
            }
            Spacer(Modifier.height(12.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                verdict.passes.forEach { (space, pass) -> PassChip(space.icon(), stringResource(space.label()), pass, unit, space in verdict.typical) }
            }
            if (verdict.typical.isNotEmpty()) {
                Spacer(Modifier.height(12.dp))
                Text(
                    stringResource(R.string.listing_typical),
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurfaceVariant,
                )
            }
            Spacer(Modifier.height(20.dp))
            StudioPrimaryButton(
                text = stringResource(R.string.listing_see, stringResource(verdict.worst.label())),
                onClick = { onSee(verdict.worst) },
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(8.dp))
            StudioSecondaryButton(
                text = stringResource(if (kept) R.string.listing_kept else R.string.listing_keep),
                onClick = { onKeep(title) }, enabled = !kept && canKeep(title),
                modifier = Modifier.fillMaxWidth(),
                icon = if (kept) Icons.Outlined.Check else null,
            )
        }
    }
}

internal fun Space.icon(): ImageVector = when (this) {
    Space.DOOR -> Icons.Outlined.DoorFront
    Space.HALL -> Icons.Outlined.TurnRight
    Space.LIFT -> Icons.Outlined.Elevator
    Space.STAIRS -> Icons.Outlined.Stairs
    Space.BOOT -> Icons.Outlined.DirectionsCar
}
