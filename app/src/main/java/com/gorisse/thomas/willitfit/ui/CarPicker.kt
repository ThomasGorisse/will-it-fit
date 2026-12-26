package com.gorisse.thomas.willitfit.ui

import android.graphics.drawable.ColorDrawable
import android.view.WindowManager
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.WindowCompat
import com.gorisse.thomas.willitfit.R
import com.gorisse.thomas.willitfit.fit.Boot
import com.gorisse.thomas.willitfit.fit.BootCar
import com.gorisse.thomas.willitfit.fit.BootPreset
import com.gorisse.thomas.willitfit.fit.CarCatalogue
import com.gorisse.thomas.willitfit.fit.LengthUnit
import com.gorisse.thomas.willitfit.fit.TapeTarget
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
internal fun BootPresetPicker(
    boot: Boot,
    selected: BootCar? = CarCatalogue.presets.firstOrNull { it.boot == boot }
        ?: if (CarCatalogue.isLoaded) CarCatalogue.matching(boot) else null,
    unit: LengthUnit = LengthUnit.CM,
    /** The sides of [boot] nobody measured: the example's, never to be shown as theirs. */
    missing: Set<TapeTarget> = emptySet(),
    onEnterMeasurements: () -> Unit,
    onPick: (BootCar) -> Unit,
) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    var query by rememberSaveable { mutableStateOf("") }
    val labels = BootPreset.entries.associate { it.id to stringResource(it.label()) }
    val savedName = stringResource(R.string.boot_share_custom)
    val saved = remember(boot, missing, selected, savedName) {
        selected ?: if (missing.containsAll(TapeTarget.BOOT)) null
        else BootCar("saved", savedName, "", boot.copy(fallback = boot.fallback + missing), emptySet(), emptyMap())
    }
    Column(Modifier.padding(horizontal = 16.dp).padding(bottom = 12.dp)) {
        FindCarEntryCard(
            selectedTitle = selected?.displayName(),
            onClick = { expanded = true },
            modifier = Modifier.testTag("find_car_entry"),
        )
        if (saved != null && (selected == null || (selected.preset != null && selected.yours.isEmpty()))) Text(
            stringResource(selected?.preset.provenanceLabel()),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 8.dp, end = 8.dp, top = 6.dp),
        )
        selected?.let { CarSources(it) }
    }
    if (expanded) FullScreenCarSearchSheet(
        query = query,
        onQueryChange = { query = it },
        labels = labels,
        saved = saved,
        unit = unit,
        onDismiss = { expanded = false },
        onEnterMeasurements = {
            expanded = false
            onEnterMeasurements()
        },
        onPick = { entry ->
            expanded = false
            onPick(entry)
        },
    )
}

@Composable
internal fun FullScreenCarSearchSheet(
    query: String,
    onQueryChange: (String) -> Unit,
    labels: Map<String, String>,
    saved: BootCar?,
    unit: LengthUnit,
    onDismiss: () -> Unit,
    onEnterMeasurements: () -> Unit,
    onPick: (BootCar) -> Unit,
    safeDrawingInsets: WindowInsets = WindowInsets.safeDrawing,
) {
    val locale = LocalContext.current.resources.configuration.locales[0]
    val dark = isSystemInDarkTheme()
    val c = StudioTheme.colors
    var catalogueReady by remember { mutableStateOf(CarCatalogue.isLoaded) }
    LaunchedEffect(Unit) {
        if (!catalogueReady) {
            withContext(Dispatchers.IO) { CarCatalogue.ensureLoaded() }
            catalogueReady = true
        }
    }
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            dismissOnBackPress = true,
            dismissOnClickOutside = false,
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
        ),
    ) {
        val view = LocalView.current
        val window = (view.parent as? DialogWindowProvider)?.window
        // Disable window exit animations so choosing a car never leaves a fading results layer.
        SideEffect {
            window?.apply {
                setWindowAnimations(0)
                setLayout(WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT)
                setBackgroundDrawable(ColorDrawable(android.graphics.Color.TRANSPARENT))
                setDimAmount(0f)
                WindowCompat.getInsetsController(this, view).apply {
                    isAppearanceLightStatusBars = !dark
                    isAppearanceLightNavigationBars = !dark
                }
            }
        }
        val genericTitle = stringResource(R.string.boot_catalogue_generic_group)
        val matches = remember(catalogueReady, query, labels, saved) {
            if (catalogueReady) CarCatalogue.search(query, labels, saved) else emptyList()
        }
        val groups = remember(matches, genericTitle, labels) {
            CarCatalogue.groupResults(matches, genericGroupTitle = genericTitle, presetNames = labels)
        }
        val currentRowId = remember(catalogueReady, saved) {
            if (catalogueReady) saved?.let(CarCatalogue::rowId) else saved?.id
        }
        val retryWithoutYear = remember(catalogueReady, query) {
            if (catalogueReady) CarCatalogue.withoutYear(query) else null
        }?.let { retry -> { onQueryChange(retry) } }
        val horizontalSafeInsets = safeDrawingInsets.only(WindowInsetsSides.Horizontal)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(c.canvas)
                .imePadding()
                // A dialog does not inherit this from the activity.
                .semantics { testTagsAsResourceId = true }
                .testTag("find_car_backdrop"),
            contentAlignment = Alignment.TopCenter,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 640.dp),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(c.surface)
                        .statusBarsPadding()
                        .windowInsetsPadding(horizontalSafeInsets)
                        .padding(start = 4.dp, end = 16.dp, top = 4.dp, bottom = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier.size(StudioTokens.Space.TouchMin),
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                                contentDescription = stringResource(R.string.action_back),
                                tint = c.textPrimary,
                            )
                        }
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = stringResource(R.string.boot_catalogue_search),
                            style = MaterialTheme.typography.titleLarge,
                            color = c.textPrimary,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    CarSearchField(
                        value = query,
                        onValueChange = onQueryChange,
                        label = stringResource(R.string.boot_catalogue_search),
                        clearLabel = stringResource(R.string.boot_catalogue_clear),
                        modifier = Modifier.padding(start = 12.dp),
                    )
                    if (catalogueReady && query.isNotBlank() && matches.isNotEmpty()) {
                        CarSearchMetaBar(
                            summary = pluralStringResource(
                                R.plurals.boot_catalogue_results_count,
                                matches.size,
                                matches.size,
                            ),
                            onWithoutYear = retryWithoutYear,
                            modifier = Modifier.padding(start = 12.dp),
                        )
                    }
                }
                HorizontalDivider(thickness = StudioTokens.Elevation.Hairline, color = c.borderSubtle)
                if (!catalogueReady) {
                    Box(
                        Modifier.fillMaxSize().windowInsetsPadding(horizontalSafeInsets),
                        contentAlignment = Alignment.Center,
                    ) {
                        CircularProgressIndicator(color = c.textSecondary)
                    }
                } else {
                    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
                    // Reset scroll position whenever the query changes.
                    key(query) {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxSize()
                                .windowInsetsPadding(horizontalSafeInsets)
                                .testTag("find_car_list"),
                            contentPadding = PaddingValues(
                                start = 16.dp,
                                end = 16.dp,
                                top = 12.dp,
                                bottom = 24.dp + navBottom,
                            ),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            if (groups.isEmpty()) {
                                item(key = "empty", contentType = "empty") {
                                    EmptySearchActions(
                                        onWithoutYear = retryWithoutYear,
                                        onClear = { onQueryChange("") },
                                        onEnterMeasurements = onEnterMeasurements,
                                    )
                                }
                            } else {
                                items(
                                    items = groups,
                                    key = { it.id },
                                    contentType = { if (it.generic) "generic_group" else "vehicle_group" },
                                ) { group ->
                                    VehicleGroupCard(group, currentRowId, unit, locale, labels, onPick)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CarSources(car: BootCar) {
    val uriHandler = LocalUriHandler.current
    val numbered = car.sources.size > 1
    car.sources.forEachIndexed { index, source ->
        TextAction(text = if (numbered) "[${index + 1}] ${source.name}" else source.name, external = true, inset = true,
            onClick = { uriHandler.openUri(source.url) },
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("car_source:${car.id}:${source.url}"))
    }
}
