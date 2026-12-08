package com.gorisse.thomas.willitfit.ui

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Event
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Text
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.gorisse.thomas.willitfit.R
import com.gorisse.thomas.willitfit.data.MovingDayReminder
import com.gorisse.thomas.willitfit.data.Prefs
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.delay

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun MovingDayDateRow() {
    val context = LocalContext.current
    val prefs = remember(context) { Prefs(context) }
    var date by remember { mutableStateOf(prefs.movingDayDate) }
    var allowed by remember { mutableStateOf(MovingDayReminder.allowed(context)) }
    var picking by rememberSaveable { mutableStateOf(false) }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        allowed = MovingDayReminder.allowed(context)
        MovingDayReminder.schedule(context, replace = true)
    }
    LifecycleResumeEffect(Unit) {
        date = prefs.movingDayDate
        allowed = MovingDayReminder.allowed(context)
        onPauseOrDispose { }
    }
    LaunchedEffect(date) {
        val selected = date ?: return@LaunchedEffect
        delay(Duration.between(Instant.now(), selected.plusDays(1).atStartOfDay(ZoneId.systemDefault())
            .toInstant()).toMillis().coerceAtLeast(1))
        date = prefs.movingDayDate
        MovingDayReminder.schedule(context)
    }
    val locale = LocalConfiguration.current.locales[0]
    val formatted = date?.format(DateTimeFormatter.ofPattern("EEE d MMM", locale))
    ListItem(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp),
        headlineContent = { Text(if (formatted == null) stringResource(R.string.moving_day_date)
            else stringResource(R.string.moving_day_date_value, formatted)) },
        supportingContent = if (date != null && !allowed) ({ Text(stringResource(R.string.moving_day_reminder_off)) }) else null,
        leadingContent = { Icon(Icons.Outlined.Event, null, tint = MaterialTheme.colorScheme.onSurface) },
        trailingContent = {
            Row {
                StudioSecondaryButton(
                    text = stringResource(if (date == null) R.string.moving_day_choose else R.string.home_my_edit),
                    onClick = { picking = true }, compact = true,
                )
                if (date != null) IconButton(onClick = {
                    MovingDayReminder.choose(context, null)
                    date = null
                }) { Icon(Icons.Outlined.Close, stringResource(R.string.moving_day_remove), tint = MaterialTheme.colorScheme.onSurfaceVariant) }
            }
        },
        colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surface),
    )
    if (picking) {
        val picker = rememberDatePickerState(
            initialSelectedDateMillis = date?.atStartOfDay(ZoneOffset.UTC)?.toInstant()?.toEpochMilli(),
            selectableDates = remember {
                object : SelectableDates {
                    override fun isSelectableDate(utcTimeMillis: Long): Boolean =
                        Instant.ofEpochMilli(utcTimeMillis).atZone(ZoneOffset.UTC).toLocalDate() > LocalDate.now()
                    override fun isSelectableYear(year: Int): Boolean = year >= LocalDate.now().year
                }
            },
        )
        StudioCalendarTheme {
            DatePickerDialog(
                onDismissRequest = { picking = false },
                confirmButton = {
                    StudioSecondaryButton(stringResource(R.string.moving_day_save), enabled = picker.selectedDateMillis != null,
                        compact = true, onClick = {
                            val chosen = picker.selectedDateMillis?.let {
                                Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate()
                            }
                            if (chosen != null && chosen > LocalDate.now()) {
                                MovingDayReminder.choose(context, chosen)
                                date = chosen
                                picking = false
                                if (Build.VERSION.SDK_INT >= 33 && !MovingDayReminder.allowed(context))
                                    permission.launch(Manifest.permission.POST_NOTIFICATIONS)
                            }
                        })
                },
                dismissButton = {
                    StudioSecondaryButton(stringResource(R.string.home_my_cancel), onClick = { picking = false }, compact = true)
                },
            ) { DatePicker(state = picker) }
        }
    }
}
