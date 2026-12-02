package com.gorisse.thomas.willitfit.ui

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.outlined.Cancel
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.DirectionsCar
import androidx.compose.material.icons.outlined.DoorFront
import androidx.compose.material.icons.outlined.Elevator
import androidx.compose.material.icons.outlined.Stairs
import androidx.compose.material.icons.outlined.TurnRight
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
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
    kept: Boolean,
    /** Whether it can be kept under that name: not when My home is full (as in My home itself). */
    canKeep: (String) -> Boolean,
    onSee: (Space) -> Unit,
    onKeep: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val verdict = homeVerdict(movingDay(dims, home), typed.boot)
    val title = name ?: objectName(dims)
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
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.semantics { heading() }) {
                Icon(
                    if (blocked == null) Icons.Outlined.CheckCircle else Icons.Outlined.Cancel, null, Modifier.size(28.dp),
                    tint = when { blocked != null -> scheme.error; verdict.tight -> scheme.tertiary; else -> FitColors.success() },
                )
                Spacer(Modifier.width(10.dp))
                Text(
                    when {
                        blocked != null -> stringResource(
                            R.string.home_my_pass_no, stringResource(blocked.first.label()), formatMargin(blocked.second.marginCm, unit),
                        )
                        verdict.tight -> stringResource(R.string.listing_tight)
                        else -> stringResource(R.string.listing_gets_in)
                    },
                    style = MaterialTheme.typography.headlineSmall,
                )
            }
            Spacer(Modifier.height(12.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                verdict.passes.forEach { (space, pass) -> PassChip(space.icon(), stringResource(space.label()), pass, unit) }
            }
            if (!typed.door || !typed.hall) {
                Spacer(Modifier.height(12.dp))
                Text(
                    stringResource(R.string.listing_typical),
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurfaceVariant,
                )
            }
            Spacer(Modifier.height(20.dp))
            Button(
                onClick = { onSee(verdict.worst) },
                modifier = Modifier.fillMaxWidth().heightIn(min = StudioTokens.Component.PrimaryButtonHeight),
                shape = StudioTokens.Shape.Pill,
            ) {
                Text(stringResource(R.string.listing_see, stringResource(verdict.worst.label())))
            }
            Spacer(Modifier.height(8.dp))
            // The app's secondary pill (as on the check screens): the default grey outline read as off.
            val canTap = !kept && canKeep(title)
            OutlinedButton(
                onClick = { onKeep(title) }, enabled = canTap,
                modifier = Modifier.fillMaxWidth().heightIn(min = StudioTokens.Component.PrimaryButtonHeight),
                shape = StudioTokens.Shape.Pill,
                colors = ButtonDefaults.outlinedButtonColors(contentColor = scheme.primary),
                border = BorderStroke(1.dp, if (canTap) scheme.primary else scheme.outlineVariant),
            ) {
                if (kept) {
                    Icon(Icons.Outlined.Check, null, Modifier.size(ButtonDefaults.IconSize))
                    Spacer(Modifier.size(ButtonDefaults.IconSpacing))
                }
                Text(stringResource(if (kept) R.string.listing_kept else R.string.listing_keep))
            }
        }
    }
}

private fun Space.label(): Int = when (this) {
    Space.DOOR -> R.string.space_door
    Space.HALL -> R.string.space_hall
    Space.LIFT -> R.string.space_lift
    Space.STAIRS -> R.string.space_stairs
    Space.BOOT -> R.string.space_boot
}

private fun Space.icon(): ImageVector = when (this) {
    Space.DOOR -> Icons.Outlined.DoorFront
    Space.HALL -> Icons.Outlined.TurnRight
    Space.LIFT -> Icons.Outlined.Elevator
    Space.STAIRS -> Icons.Outlined.Stairs
    Space.BOOT -> Icons.Outlined.DirectionsCar
}
