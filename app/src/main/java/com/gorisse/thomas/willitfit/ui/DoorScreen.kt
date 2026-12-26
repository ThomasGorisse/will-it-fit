package com.gorisse.thomas.willitfit.ui

import android.Manifest
import android.app.Activity
import android.graphics.Bitmap
import android.icu.text.ListFormatter
import android.os.Build
import java.io.File
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.DragInteraction
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Straighten
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.gorisse.thomas.willitfit.R
import com.gorisse.thomas.willitfit.capture.CARD_SCENE_HEIGHT
import com.gorisse.thomas.willitfit.capture.CARD_WIDTH
import com.gorisse.thomas.willitfit.capture.CardVerdict
import com.gorisse.thomas.willitfit.capture.FILM_CARD_BOTTOM
import com.gorisse.thomas.willitfit.capture.FILM_CARD_HEIGHT
import com.gorisse.thomas.willitfit.capture.FILM_CARD_WIDTH
import com.gorisse.thomas.willitfit.capture.FilmBeat
import com.gorisse.thomas.willitfit.capture.FilmCard
import com.gorisse.thomas.willitfit.capture.FilmCardColors
import com.gorisse.thomas.willitfit.capture.PhotoFailure
import com.gorisse.thomas.willitfit.capture.PhotoResult
import com.gorisse.thomas.willitfit.capture.canFilm
import com.gorisse.thomas.willitfit.capture.captureScene
import com.gorisse.thomas.willitfit.capture.film
import com.gorisse.thomas.willitfit.capture.filmCardPicture
import com.gorisse.thomas.willitfit.capture.portraitFilmWidth
import com.gorisse.thomas.willitfit.capture.saveBootShareCard
import com.gorisse.thomas.willitfit.capture.savePhoto
import com.gorisse.thomas.willitfit.capture.scenePhotoCrop
import com.gorisse.thomas.willitfit.capture.sharePhoto
import com.gorisse.thomas.willitfit.capture.takePhoto
import com.gorisse.thomas.willitfit.data.BootSnapshot
import com.gorisse.thomas.willitfit.data.CurrentObject
import com.gorisse.thomas.willitfit.data.News
import com.gorisse.thomas.willitfit.data.NewsPolicy
import com.gorisse.thomas.willitfit.data.Prefs
import com.gorisse.thomas.willitfit.fit.BootCar
import com.gorisse.thomas.willitfit.fit.BootMeasure
import com.gorisse.thomas.willitfit.fit.BootPreset
import com.gorisse.thomas.willitfit.fit.BootShareLabels
import com.gorisse.thomas.willitfit.fit.BootShareText
import com.gorisse.thomas.willitfit.fit.BootVerdict
import com.gorisse.thomas.willitfit.fit.Carry
import com.gorisse.thomas.willitfit.fit.Dimensions
import com.gorisse.thomas.willitfit.fit.Door
import com.gorisse.thomas.willitfit.fit.DoorVerdict
import com.gorisse.thomas.willitfit.fit.HallVerdict
import com.gorisse.thomas.willitfit.fit.Legs
import com.gorisse.thomas.willitfit.fit.LengthUnit
import com.gorisse.thomas.willitfit.fit.LiftLimit
import com.gorisse.thomas.willitfit.fit.LiftVerdict
import com.gorisse.thomas.willitfit.fit.SharedCheck
import com.gorisse.thomas.willitfit.fit.Space
import com.gorisse.thomas.willitfit.fit.Stairs
import com.gorisse.thomas.willitfit.fit.StairsVerdict
import com.gorisse.thomas.willitfit.fit.TapeSet
import com.gorisse.thomas.willitfit.fit.TapeTarget
import com.gorisse.thomas.willitfit.fit.bootDetail
import com.gorisse.thomas.willitfit.fit.bootPhotoDimensions
import com.gorisse.thomas.willitfit.fit.bootShareText
import com.gorisse.thomas.willitfit.fit.checkDoor
import com.gorisse.thomas.willitfit.fit.estimatesToCheck
import com.gorisse.thomas.willitfit.fit.formatDimensions
import com.gorisse.thomas.willitfit.fit.formatMargin
import com.gorisse.thomas.willitfit.fit.formatNumber
import com.gorisse.thomas.willitfit.fit.shareProvenance
import com.gorisse.thomas.willitfit.fit.tapeSet
import com.gorisse.thomas.willitfit.scene.BootScene
import com.gorisse.thomas.willitfit.scene.DoorModel
import com.gorisse.thomas.willitfit.scene.DoorScene
import com.gorisse.thomas.willitfit.scene.FurnitureFabric
import com.gorisse.thomas.willitfit.scene.HallLabels
import com.gorisse.thomas.willitfit.scene.HallScene
import com.gorisse.thomas.willitfit.scene.LiftScene
import com.gorisse.thomas.willitfit.scene.RoomPalette
import com.gorisse.thomas.willitfit.scene.StairsScene
import com.gorisse.thomas.willitfit.scene.forScene
import com.gorisse.thomas.willitfit.scene.hallPicture
import io.github.sceneview.capture.SceneRecorder
import io.github.sceneview.capture.rememberSceneRecorder
import kotlin.math.roundToInt
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Door and boot checks, with the chosen orientation shown above the measurement sheet.
 * [whole] is the object on its legs; every passage is checked with it as it is carried.
 */
@Composable
internal fun DoorScreen(
    whole: Dimensions, door: Door, unit: LengthUnit, spacePrefs: Prefs,
    tapeRevision: (TapeSet, TapeTarget) -> Int = { _, _ -> 0 },
    onDoor: (Door) -> Unit, onBack: () -> Unit, onEditObject: () -> Unit = onBack,
    onVerdictShown: () -> Unit = {}, arAvailable: Boolean = false, onMeasure: (TapeSet) -> Unit = {},
    shared: SharedCheck? = null,
    /** A space the shared check brought was changed here: the check as it now shows. */
    onSharedEdit: (SharedCheck) -> Unit = {},
    preparedDoor: DoorModel? = null, returningSession: Boolean = false, personalObject: CurrentObject? = null,
) {
    val context = LocalContext.current
    val prefs = remember(context) { Prefs(context) }
    val state = rememberPassageState(whole, door, unit, spacePrefs, onDoor, shared, onSharedEdit, personalObject)
    val dark = isSystemInDarkTheme()
    val density = LocalDensity.current
    val sheet = remember { SceneSheet() }
    val layout = currentSceneLayout()
    val sidePane = layout.sidePane
    val phoneScroll = rememberScrollState()
    val sideScroll = rememberScrollState()
    val sheetScroll = if (sidePane) sideScroll else phoneScroll
    val windowSize = LocalWindowInfo.current.containerSize
    val windowWidth = with(density) { windowSize.width.toDp() }
    val finishEditing = rememberFinishEditing()

    // A verdict on screen for a second counts as seen: an answer, for Play's rating sheet.
    LaunchedEffect(state.fieldsValid, state.space) {
        if (state.fieldsValid) { delay(1_000); onVerdictShown() }
    }
    var newsOffer by remember { mutableStateOf(false) }
    val askNews = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        // A refusal is final: the card never comes back, and Android is not asked again.
        if (granted) News.turnOn(context)
        newsOffer = false
    }
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember(spacePrefs) { SnackbarHostState() }
    var snackbarJob by remember(spacePrefs) { mutableStateOf<Job?>(null) }
    val factoryRestoredMessage = stringResource(R.string.boot_factory_restored)
    val undoLabel = stringResource(R.string.action_undo)
    fun dismissFactoryRestoreSnackbar() { snackbarJob?.cancel(); snackbarJob = null; snackbarHostState.currentSnackbarData?.dismiss() }

    val planObject = if (dark) SceneColors.PlanObjectDark else SceneColors.PlanObjectLight
    val copy = rememberAnswerCopy(state)
    val shareState = rememberDoorShareState(state, copy, finishEditing, dark, planObject, layout, sheet)

    var fieldFocus by remember { mutableStateOf(false) }
    val windowFocused = LocalWindowInfo.current.isWindowFocused
    val ime = WindowInsets.ime
    val imeOpen by remember(ime, density) { derivedStateOf { ime.getBottom(density) > 0 } }
    // A dialog has its own focused window but its keyboard also reaches this window.
    // Ignore that inset through dismissal, even if window focus returns before it reaches zero.
    val dialogIme = remember(imeOpen) { imeOpen && !windowFocused }
    val offerAllowed = windowFocused && NewsPolicy.canOfferAfterVerdict(
        returningSession, personalFit = state.fieldsValid && !state.incomplete && !state.example && state.verdict.fits,
        editing = fieldFocus || imeOpen,
    )
    LaunchedEffect(
        offerAllowed, state.space, state.verdict.fits, state.verdict.carry, state.verdict.marginCm,
        (state.verdict as? DoorVerdict)?.limit,
    ) {
        if (offerAllowed && Build.VERSION.SDK_INT >= 33 && !prefs.newsOffered && !prefs.newsOn) { delay(1_200); newsOffer = true }
    }

    Box(Modifier.fillMaxSize()) {
        val filmWidth = portraitFilmWidth(windowSize.width, windowSize.height)
        val portraitFilm = sidePane && shareState.isFilming
        val filmScale = (if (portraitFilm) filmWidth else minOf(windowSize.width, windowSize.height)) / FILM_CARD_WIDTH.toFloat()

        PassageStage(
            state, copy, shareState, preparedDoor, sheet, layout, dark, planObject, filmScale, finishEditing,
        )
        SceneIconButton(
            onClick = onBack, icon = Icons.AutoMirrored.Outlined.ArrowBack,
            label = stringResource(R.string.action_back), modifier = Modifier.statusBarsPadding().padding(12.dp),
        )
        val showShare = state.showVerdict && !state.incomplete && !shareState.isFilming
        if (!sidePane && showShare) SceneIconButton(
            onClick = shareState.sharePhoto, enabled = state.fieldsValid, icon = Icons.Outlined.Share,
            label = stringResource(R.string.door_share), modifier = Modifier.align(Alignment.TopEnd).statusBarsPadding().padding(12.dp),
        )
        PhotoFailureBanner(shareState, layout, sheet, state.fieldsValid)

        val passages = Space.entries
        val labels = passages.map { stringResource(it.label()) }
        val pickPassage = { passage: Space -> dismissFactoryRestoreSnackbar(); state.selectSpace(passage); shareState.clearFailure() }
        if (sidePane && !shareState.isFilming) Box(
            Modifier.align(Alignment.BottomStart).padding(end = layout.coveredWidth.dp)
                .fillMaxWidth().navigationBarsPadding().padding(bottom = layout.margin.dp),
            contentAlignment = Alignment.Center,
        ) {
            PassageCapsule(passages, labels, state.space, layout.showTabIcons(windowWidth), pickPassage, Modifier.widthIn(max = layout.tabsWidth(windowWidth)))
        }

        StudioSheet(
            // Even when the IME lifts the capped sheet, keep the scene buttons clear.
            modifier = (if (sidePane) Modifier.align(Alignment.CenterEnd).floatingSheet(layout)
                else Modifier.align(Alignment.BottomCenter).statusBarsPadding().padding(top = 72.dp).formWidth().fillMaxWidth())
                // Out of sight during the film, for TalkBack too: nothing may change the check being filmed.
                .graphicsLayer { alpha = if (shareState.isFilming) 0f else 1f }
                .then(if (shareState.isFilming) Modifier.clearAndSetSemantics { } else Modifier).testTag("answer_sheet"),
            shape = if (sidePane) RoundedCornerShape(layout.radius.dp) else StudioTokens.Shape.Top,
        ) {
            val availableHeight = with(density) { (windowSize.height - ime.getBottom(density)).toDp() }
            // In a low window, or with the keyboard up, a pinned answer would leave no room to scroll.
            val pinHeader = sidePane && availableHeight >= 480.dp && density.fontScale <= 1.3f
            val effectiveIme = if (dialogIme && !(windowFocused && fieldFocus)) WindowInsets(0, 0, 0, 0) else ime
            val form = if (sidePane) Modifier.fillMaxHeight().windowInsetsPadding(effectiveIme).then(
                if (pinHeader) Modifier else Modifier.verticalScroll(sheetScroll),
            ) else sheet.formModifier(scroll = sheetScroll, ime = effectiveIme)

            val verdictEdges = remember { VerdictEdges() }
            val openingTarget = remember { BringIntoViewRequester() }
            var pickedCar by remember(state.space) { mutableStateOf<BootCar?>(null) }
            VerdictAnnouncementEffect(state, pickedCar, { if (pickedCar == it) pickedCar = null }, pinHeader, sheetScroll, verdictEdges, copy, windowFocused)

            val horizontalPad = if (sidePane) 16.dp else 24.dp
            Column(form.then(if (sidePane) Modifier else Modifier.padding(bottom = 16.dp)).then(verdictEdges.content)) {
                if (!sidePane) { SheetHandle(); Spacer(Modifier.height(10.dp)); PassageTabs(state.space, passages, labels, pickPassage) }
                Column(Modifier.padding(horizontal = horizontalPad).padding(top = if (sidePane) 12.dp else 0.dp)) {
                    if (sidePane) Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(copy.objectLine, style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f).padding(end = 12.dp))
                        if (showShare) SceneIconButton(shareState.sharePhoto, Icons.Outlined.Share, stringResource(R.string.door_share), enabled = state.fieldsValid)
                    } else Text(copy.objectLine, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (state.space == Space.BOOT) TextAction(
                        stringResource(R.string.boot_change_object), onEditObject,
                        // Keep the curve inside the vertical padding, clear of every line of text.
                        shape = RoundedCornerShape(8.dp),
                    )
                    Spacer(Modifier.height(8.dp))
                    VerdictSection(state, copy, verdictEdges)
                }
                Column(if (pinHeader) Modifier.weight(1f).verticalScroll(sheetScroll).padding(bottom = 16.dp) else Modifier) {
                    Column(Modifier.padding(horizontal = horizontalPad)) {
                        LegsSection(state, copy.estimated, finishEditing)
                        if (canFilm && state.space == Space.DOOR && state.fieldsValid && !state.example && state.verdict.fits) StudioPrimaryButton(
                            text = stringResource(R.string.share_film), onClick = shareState.shareFilm, icon = Icons.Outlined.Movie,
                            modifier = Modifier.fillMaxWidth().padding(top = 12.dp).testTag("share_film"),
                        )
                        if (offerAllowed && newsOffer && state.legsOff == 0f) NewsOfferCard(
                            onShown = { if (!prefs.newsOffered) prefs.newsOffered = true },
                            onYes = { askNews.launch(Manifest.permission.POST_NOTIFICATIONS) },
                            onNo = { newsOffer = false },
                        )
                    }
                    Spacer(Modifier.height(16.dp))
                    Column(Modifier.onFocusChanged { fieldFocus = it.hasFocus }.focusGroup()) {
                        PassageFields(
                            state, tapeRevision, openingTarget,
                            onEnterBootMeasurements = { scope.launch { openingTarget.bringIntoView() } },
                            onPickCar = { car, snapshot ->
                                dismissFactoryRestoreSnackbar(); pickedCar = car
                                if (snapshot != null) snackbarJob = scope.launch {
                                    val result = snackbarHostState.showSnackbar(factoryRestoredMessage, undoLabel, duration = SnackbarDuration.Long)
                                    if (result == SnackbarResult.ActionPerformed) state.restoreBoot(snapshot)
                                }
                            },
                            onDismissRestore = ::dismissFactoryRestoreSnackbar,
                        )
                    }
                    if (arAvailable) StudioSecondaryButton(
                        text = stringResource(state.space.measurePrompt()),
                        onClick = { dismissFactoryRestoreSnackbar(); onMeasure(state.space.tapeSet) },
                        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp).fillMaxWidth(),
                        icon = Icons.Outlined.Straighten,
                    )
                }
            }
        }
        FilmingOverlay(shareState.filmCard, filmScale)
        SnackbarHost(
            snackbarHostState,
            Modifier.align(Alignment.BottomCenter).windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))
                .navigationBarsPadding().imePadding().padding(horizontal = 16.dp, vertical = 12.dp).formWidth(),
        ) { data ->
            val c = StudioTheme.colors
            Snackbar(data, shape = StudioTokens.Shape.Sm, containerColor = c.inverseSurface, contentColor = c.inverseOnSurface, actionColor = c.inverseOnSurface)
        }
    }
}

@Composable
private fun BoxScope.PassageStage(
    state: PassageState, copy: AnswerCopy, shareState: DoorShareState, preparedDoor: DoorModel?,
    sheet: SceneSheet, layout: SceneLayout, dark: Boolean, planObject: Color,
    filmScale: Float, finishEditing: () -> Unit,
) {
    val density = LocalDensity.current
    val sidePane = layout.sidePane
    val windowSize = LocalWindowInfo.current.containerSize
    val filmWidthPx = portraitFilmWidth(windowSize.width, windowSize.height)
    val portraitFilm = sidePane && shareState.isFilming
    // The recorder takes the surface aspect ratio. On a wide window give the film a
    // centred portrait surface so the resulting card stays readable on a phone.
    val sceneModifier = (when {
        portraitFilm -> Modifier.align(Alignment.TopCenter).width(with(density) { filmWidthPx.toDp() }).fillMaxHeight()
        sidePane -> Modifier.fillMaxSize()
        else -> sheet.sceneModifier.fillMaxSize()
    }).testTag("answer_scene")
    // The film of a "yes, without its legs" starts with the "no" it answers.
    val onItsLegs = state.savedByLegs && shareState.filmBeat != null && shareState.filmBeat != FilmBeat.THROUGH
    val scenePadding = PaddingValues(
        top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding() + 68.dp,
        end = if (shareState.isFilming) 0.dp else layout.animatedCoveredWidth(),
        bottom = if (shareState.isFilming) with(density) { ((FILM_CARD_HEIGHT + FILM_CARD_BOTTOM + 40) * filmScale).toDp() }
        else if (sidePane) 80.dp else (with(density) { sheet.restingHeight.toDp() } - 28.dp).coerceAtLeast(0.dp),
    )
    val palette = if (dark) RoomPalette.FitNight else RoomPalette.FitDay
    // Keep the stage bounds in previews and layout tests without starting a Filament surface.
    if (LocalInspectionMode.current) Spacer(sceneModifier)
    else when (val verdict = state.verdict) {
        is StairsVerdict -> StairsScene(
            dims = state.dims, stairs = state.stairs, verdict = verdict.forScene(state.fieldsValid), unit = state.unit,
            accent = FurnitureFabric, palette = palette, modifier = sceneModifier, contentPadding = scenePadding,
        )
        is LiftVerdict -> LiftScene(
            dims = state.dims, lift = state.lift, verdict = verdict.forScene(state.fieldsValid),
            accent = FurnitureFabric, palette = palette, modifier = sceneModifier, contentPadding = scenePadding,
        )
        is HallVerdict -> HallScene(
            dims = state.dims, hall = state.hall, verdict = verdict.forScene(state.fieldsValid), labels = copy.hallLabels,
            accent = planObject, palette = palette,
            // The plan is a Canvas, so it has no SceneView gesture listener.
            modifier = sceneModifier.pointerInput(finishEditing) { detectTapGestures { finishEditing() } },
            contentPadding = scenePadding,
        )
        is BootVerdict -> BootScene(
            dims = state.dims, boot = state.shownBoot, verdict = state.bootSceneVerdict, carId = state.selectedCar?.id,
            onVerdictFrame = state.store::onBootVerdictRendered,
            accent = FurnitureFabric, palette = palette, modifier = sceneModifier, contentPadding = scenePadding,
        )
        is DoorVerdict -> DoorScene(
            dims = if (onItsLegs) state.whole else state.dims, door = state.door, estimated = copy.estimated,
            verdict = (if (onItsLegs) checkDoor(state.whole, state.door) else verdict).forScene(state.fieldsValid),
            unit = state.unit, accent = FurnitureFabric, palette = palette, modifier = sceneModifier, contentPadding = scenePadding,
            hold = shareState.holding, prepared = preparedDoor, film = shareState.filmBeat,
            surfaceMirrorer = shareState.recorder.surfaceMirrorer.takeIf { canFilm },
        )
    }
}

@Composable
private fun PassageTabs(space: Space, passages: List<Space>, labels: List<String>, onPick: (Space) -> Unit) {
    // Five passages share the width, each label shrinking to fit its segment (Kofferraum,
    // Ascenseur at 360 dp). Only large accessibility text scrolls, the chosen one kept in view:
    // the stairs, fifth, were off screen in French.
    val scrollTabs = LocalDensity.current.fontScale > 1f
    val tabScroll = rememberScrollState()
    LaunchedEffect(space, scrollTabs, tabScroll.maxValue) {
        if (scrollTabs) tabScroll.animateScrollTo(tabScroll.maxValue * passages.indexOf(space) / passages.lastIndex)
    }
    SingleChoiceSegmentedButtonRow(
        Modifier.fillMaxWidth().testTag("answer_tabs").then(if (scrollTabs) Modifier.horizontalScroll(tabScroll) else Modifier)
            .padding(horizontal = 8.dp).padding(bottom = 12.dp),
    ) {
        passages.forEachIndexed { i, passage ->
            val selected = space == passage
            SegmentedButton(
                selected = selected, onClick = { onPick(passage) }, modifier = Modifier.testTag("answer_tab_${passage.key}"),
                shape = SegmentedButtonDefaults.itemShape(i, passages.size),
                colors = studioSegmentedColors(), border = studioSegmentedBorder(selected = selected), icon = {},
                contentPadding = PaddingValues(horizontal = 8.dp),
                label = {
                    val style = MaterialTheme.typography.labelMedium
                    Text(labels[i], maxLines = 1, softWrap = false, style = style,
                        autoSize = TextAutoSize.StepBased(minFontSize = 9.sp, maxFontSize = style.fontSize))
                },
            )
        }
    }
}

@Composable
private fun LegsSection(state: PassageState, estimated: Boolean, finishEditing: () -> Unit) {
    if (state.legsOff > 0f) LegsOffCard(
        state.legsOff, Legs.RANGE_CM.start..minOf(Legs.RANGE_CM.endInclusive, state.whole.heightCm - Dimensions.MIN_CM),
        !state.legsTyped, estimated, state.unit,
        onChange = { state.setLegs(it, typed = true) }, onPutBack = { state.setLegs(0f, typed = false) },
    ) else state.legsOffered?.let { offered ->
        LegsOffer(offered, state.unit, onTakeOff = { finishEditing(); state.takeLegsOff(offered) })
    }
}

@Composable
private fun PassageFields(
    state: PassageState, tapeRevision: (TapeSet, TapeTarget) -> Int, openingTarget: BringIntoViewRequester,
    onEnterBootMeasurements: () -> Unit, onPickCar: (BootCar?, BootSnapshot?) -> Unit, onDismissRestore: () -> Unit,
) {
    val unit = state.unit
    // Keep the search query when a pick replaces the keyed measurement drafts.
    if (state.space == Space.BOOT) BootPresetPicker(
        state.boot, state.selectedCar, unit = unit, missing = state.missingBoot,
        onEnterMeasurements = onEnterBootMeasurements, onPick = { preset -> onPickCar(preset, state.pickCar(preset)) },
    )
    when (state.space) {
        Space.STAIRS -> key(Space.STAIRS) {
            val stairs = state.stairs
            LengthFields(
                tapeRevisions = TapeTarget.STAIRS.map { tapeRevision(TapeSet.STAIRS, it) },
                labels = listOf(stringResource(R.string.stairs_width), stringResource(R.string.stairs_headroom)),
                values = listOf(stairs.widthCm, stairs.headroomCm), unit = unit,
                onChange = { i, cm -> state.editStairs(if (i == 0) stairs.copy(widthCm = cm) else stairs.copy(headroomCm = cm)) },
                modifier = Modifier.padding(horizontal = 16.dp), onValidChange = { state.setGroupValid(0, it) },
            )
            LengthFields(
                labels = listOf(stringResource(R.string.stairs_rise), stringResource(R.string.stairs_going)),
                values = listOf(stairs.riseCm, stairs.goingCm), unit = unit, ranges = listOf(Stairs.RISE_CM, Stairs.GOING_CM),
                onChange = { i, cm -> state.editStairs(if (i == 0) stairs.copy(riseCm = cm) else stairs.copy(goingCm = cm)) },
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp), onValidChange = { state.setGroupValid(1, it) },
            )
            Row(Modifier.fillMaxWidth().padding(horizontal = 24.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.stairs_turn), Modifier.weight(1f))
                Switch(checked = stairs.turn, colors = studioSwitchColors(), onCheckedChange = { state.editStairs(stairs.copy(turn = it)) })
            }
            FieldHelp(stringResource(R.string.stairs_help), Modifier.padding(horizontal = 24.dp))
        }
        Space.LIFT -> key(Space.LIFT) {
            val lift = state.lift
            val missing = state.missingLift
            val a11y = TapeTarget.LIFT.map { stringResource(it.label()) }
            val revisions = TapeTarget.LIFT.map { tapeRevision(TapeSet.LIFT, it) }
            val values = listOf(lift.doorWidthCm, lift.doorHeightCm, lift.cabinWidthCm, lift.cabinDepthCm, lift.cabinHeightCm)
                .mapIndexed { i, cm -> cm.takeUnless { TapeTarget.LIFT[i] in missing } }
            // Headings stand clear of the fields' floating labels (UI review 02/12, Gemini and Codex).
            FieldHeading(R.string.lift_opening)
            LengthFields(
                accessibilityLabels = a11y.take(2), tapeRevisions = revisions.take(2),
                labels = listOf(stringResource(R.string.door_width), stringResource(R.string.door_height)),
                values = values.take(2), unit = unit, onChange = { i, cm -> state.editLift(TapeTarget.LIFT[i], cm) },
                modifier = Modifier.padding(horizontal = 16.dp), onValidChange = { state.setGroupValid(0, it) },
            )
            FieldHeading(R.string.lift_inside, topPadding = 12.dp)
            LengthFields(
                accessibilityLabels = a11y.drop(2), tapeRevisions = revisions.drop(2),
                labels = listOf(stringResource(R.string.boot_width), stringResource(R.string.lift_depth), stringResource(R.string.boot_height)),
                values = values.drop(2), unit = unit, onChange = { i, cm -> state.editLift(TapeTarget.LIFT[i + 2], cm) },
                modifier = Modifier.padding(horizontal = 16.dp), onValidChange = { state.setGroupValid(1, it) },
            )
            FieldHelp(stringResource(R.string.lift_help) + if (missing.isNotEmpty()) " " + stringResource(R.string.lift_example_help) else "")
        }
        Space.HALL -> key(Space.HALL) {
            val hall = state.hall
            LengthFields(
                tapeRevisions = TapeTarget.HALL.map { tapeRevision(TapeSet.HALL, it) },
                labels = listOf(stringResource(R.string.hall_width), stringResource(R.string.hall_turn), stringResource(R.string.hall_ceiling)),
                values = listOf(hall.widthCm, hall.turnWidthCm, hall.ceilingCm), unit = unit,
                onChange = state::editHall, modifier = Modifier.padding(horizontal = 16.dp), onValidChange = { state.setGroupValid(0, it) },
            )
            FieldHelp(stringResource(R.string.hall_help))
        }
        Space.BOOT -> key(Space.BOOT, state.bootFieldsRevision) {
            val boot = state.boot
            val car = state.selectedCar
            val missing = state.missingBoot
            val updateBoot: (TapeTarget, Float) -> Unit = { target, cm -> onDismissRestore(); state.editBootField(target, cm) }
            // Reserve the edited labels before typing so a field keeps its row and focus.
            val editedLabels = if (car == null) emptyList() else {
                val yours = stringResource(R.string.boot_yours)
                listOf(R.string.boot_width, R.string.boot_height, R.string.boot_length).map { "${stringResource(it)} · $yours" }
            }
            val spoken = BootMeasure.entries.associateWith { car.measureLabel(it, it.target.label()) }
            val revisions = TapeTarget.BOOT.map { tapeRevision(TapeSet.BOOT, it) }
            val values = listOf(boot.openingWidthCm, boot.openingHeightCm, boot.lengthCm, boot.widthCm, boot.heightCm)
                .mapIndexed { i, cm -> cm.takeUnless { TapeTarget.BOOT[i] in missing } }
            FieldHeading(R.string.boot_opening)
            LengthFields(
                preserveCm = true, alternateLabels = editedLabels.take(2),
                accessibilityLabels = listOf(BootMeasure.OPENING_WIDTH, BootMeasure.OPENING_HEIGHT).map(spoken::getValue),
                tapeRevisions = revisions.take(2),
                labels = listOf(car.measureLabel(BootMeasure.OPENING_WIDTH, R.string.boot_width), car.measureLabel(BootMeasure.OPENING_HEIGHT, R.string.boot_height)),
                values = values.take(2), unit = unit, onChange = { i, cm -> updateBoot(TapeTarget.BOOT[i], cm) },
                modifier = Modifier.bringIntoViewRequester(openingTarget).padding(horizontal = 16.dp), onValidChange = { state.setGroupValid(0, it) },
            )
            FieldHeading(R.string.boot_inside, topPadding = 12.dp)
            LengthFields(
                preserveCm = true, alternateLabels = editedLabels,
                accessibilityLabels = listOf(BootMeasure.LENGTH, BootMeasure.WIDTH, BootMeasure.HEIGHT).map(spoken::getValue),
                tapeRevisions = revisions.drop(2),
                labels = listOf(car.measureLabel(BootMeasure.LENGTH, R.string.boot_length), car.measureLabel(BootMeasure.WIDTH, R.string.boot_width), car.measureLabel(BootMeasure.HEIGHT, R.string.boot_height)),
                values = values.drop(2), unit = unit, onChange = { i, cm -> updateBoot(TapeTarget.BOOT[i + 2], cm) },
                modifier = Modifier.padding(horizontal = 16.dp), onValidChange = { state.setGroupValid(1, it) },
            )
            val seatsDown = spoken.getValue(BootMeasure.SEATS_DOWN_LENGTH)
            LengthFields(
                preserveCm = true, labels = listOf(seatsDown), accessibilityLabels = listOf(seatsDown),
                values = listOf(state.foldedLength), unit = unit, ranges = listOf(state.foldedRange),
                onChange = { _, cm -> onDismissRestore(); state.editFoldedLength(cm) },
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp), onValidChange = { state.setGroupValid(2, it) },
            )
            FieldHelp(stringResource(R.string.boot_3d_help) + if (missing.isNotEmpty()) " " + stringResource(R.string.boot_example_help) else "")
            StudioSecondaryButton(
                stringResource(R.string.boot_example), compact = true,
                // A shortcut is a pick too: back to its verdict, announced with the car it loaded.
                onClick = { onPickCar(state.useExampleBoot(), null) }, modifier = Modifier.padding(start = 24.dp),
            )
        }
        Space.DOOR -> key(Space.DOOR) {
            val door = state.door
            LengthFields(
                tapeRevisions = TapeTarget.DOOR.map { tapeRevision(TapeSet.DOOR, it) },
                labels = listOf(stringResource(R.string.door_width), stringResource(R.string.door_height)),
                values = listOf(door.widthCm, door.heightCm), unit = unit,
                onChange = { i, cm -> state.editDoor(if (i == 0) door.copy(widthCm = cm) else door.copy(heightCm = cm)) },
                modifier = Modifier.padding(horizontal = 16.dp), onValidChange = { state.setGroupValid(0, it) },
            )
            FieldHelp(stringResource(R.string.door_help))
        }
    }
}

@Composable
private fun FieldHeading(@StringRes labelRes: Int, topPadding: Dp = 0.dp) = Text(
    stringResource(labelRes), style = MaterialTheme.typography.titleSmall,
    modifier = Modifier.semantics { heading() }.padding(start = 24.dp, end = 24.dp, top = topPadding, bottom = 6.dp),
)

@Composable
private fun FieldHelp(text: String, modifier: Modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 8.dp)) = Text(
    text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = modifier,
)

private class AnswerCopy(
    val answer: String, val objectLine: String, val spaceLine: String, val exampleTitle: String?,
    val marginCore: String, val carryDetail: String, val margin: String, val liftMargin: String,
    val verdictMargin: String?, val estimated: Boolean, val cautious: Boolean, val checkEntry: Boolean,
    val hallLabels: HallLabels, val signature: String, val chooserTitle: String,
    val bootText: BootShareText?, val bootCardLines: List<String>, val bootCaptionHeader: String,
) {
    fun photoMargin(space: Space): String = when (space) { Space.LIFT -> margin + liftMargin; Space.DOOR -> margin; else -> marginCore }
}

@Composable
private fun rememberAnswerCopy(state: PassageState): AnswerCopy {
    val context = LocalContext.current
    val locale = context.resources.configuration.locales[0]
    val space = state.space
    val dims = state.dims
    val unit = state.unit
    val verdict = state.verdict
    val missingField = state.missingField
    val fmt: (Float) -> String = { formatNumber(it, unit) }

    // A yes that rests on a typical leg height is not a sure one yet: amber, like a tight fit, until measured.
    val estimated = state.savedByLegs && !state.legsTyped && verdict.fits
    val cautious = verdict.isTight || estimated
    val checkEntry = verdict is LiftVerdict && !verdict.fits && verdict.limit == LiftLimit.ENTRY

    var bootText: BootShareText? = null
    var bootDetail = ""
    var bootHasEstimates = false
    var bootProvenance = ""
    var bootCaveat = ""
    if (verdict is BootVerdict) {
        val selectedCar = state.selectedCar
        val estimates = remember(selectedCar, verdict, dims, state.missingBoot) {
            selectedCar?.estimatesToCheck(verdict, dims, state.missingBoot).orEmpty()
        }
        bootHasEstimates = estimates.isNotEmpty()
        bootDetail = verdict.bootDetail(
            stringResource(verdict.limit.label()), estimates.associateWith { stringResource(it.target.label()) },
            stringResource(R.string.boot_estimated),
        ) { names -> context.getString(R.string.boot_verify_estimate, ListFormatter.getInstance(locale).format(names)) }
        bootText = bootShareText(
            selectedCar.shareName(standalone = verdict.isTight), verdict, unit,
            BootShareLabels(
                fits = stringResource(R.string.boot_share_fits), misses = stringResource(R.string.boot_share_misses),
                diagonal = stringResource(R.string.boot_share_diagonal), seatsDown = stringResource(R.string.boot_share_seats_down),
                seatsDownDiagonal = stringResource(R.string.boot_share_seats_down_diagonal),
                spare = stringResource(R.string.boot_share_spare), over = stringResource(R.string.boot_share_over),
                signature = stringResource(R.string.boot_share_signature), just = stringResource(R.string.boot_just),
                justSeatsDown = stringResource(R.string.boot_just_seats_down), justDiagonal = stringResource(R.string.boot_just_diagonal),
                justSeatsDownDiagonal = stringResource(R.string.boot_just_seats_down_diagonal),
            ),
            locale,
        )
        val preset = BootPreset.byId(state.shareCheck.bootPresetId)
        bootProvenance = selectedCar?.takeIf { it.preset == null || it.yours.isNotEmpty() }?.let { car ->
            car.shareProvenance(stringResource(R.string.boot_estimated), stringResource(R.string.boot_yours))
        } ?: stringResource(preset?.provenanceLabel() ?: R.string.boot_share_measurements)
        bootCaveat = stringResource(R.string.boot_share_caveat)
    }

    val answerId = verdictAnswerId(space, verdict, missingField, checkEntry, state.savedByLegs)
    val answer = when {
        space == Space.BOOT && missingField != null -> stringResource(R.string.boot_to_check, stringResource(answerId))
        missingField != null -> stringResource(answerId) + " ?"
        verdict is BootVerdict && verdict.isTight -> bootText!!.title
        else -> stringResource(answerId)
    }
    val m = formatMargin(verdict.marginCm, unit)
    val marginCore = when (verdict) {
        is StairsVerdict -> stringResource(if (verdict.fits) R.string.stairs_margin_spare else verdict.limit.overLabel(), m)
        is LiftVerdict -> when {
            checkEntry -> stringResource(R.string.lift_inside_only)
            verdict.fits -> stringResource(R.string.hall_margin_spare, m, stringResource(verdict.limit.label()))
            else -> stringResource(verdict.limit.overLabel(), m)
        }
        is HallVerdict -> if (verdict.fits) stringResource(R.string.hall_margin_spare, m, stringResource(verdict.limit.label()))
        else stringResource(verdict.limit.overLabel(), m)
        is BootVerdict -> when {
            // The card already gives the clearance in its title or subtitle.
            verdict.isTight -> bootDetail
            verdict.fits -> stringResource(R.string.boot_margin_spare, m, bootDetail)
            else -> listOfNotNull(stringResource(verdict.limit.overLabel(), m), bootDetail.takeIf { bootHasEstimates }).joinToString(" · ")
        }
        is DoorVerdict -> stringResource(if (verdict.fits) R.string.door_margin_spare else verdict.limit.overLabel(), m)
    }
    // In a boot the object faces the opening, in a hallway the way you walk, not a door.
    val carryDetail = stringResource(
        when {
            verdict.carry != Carry.UPRIGHT || space == Space.DOOR || space == Space.LIFT -> verdict.carry.label()
            space == Space.BOOT -> R.string.carry_upright_boot
            else -> R.string.carry_upright_hall
        },
    ) + if (verdict is BootVerdict && verdict.diagonal) {
        " · " + stringResource(R.string.boot_diagonal_angle, formatNumber(verdict.angleDeg, LengthUnit.CM))
    } else ""

    val margin = if (checkEntry) marginCore else "$marginCore · $carryDetail"
    val liftMargin = if (verdict is LiftVerdict && !checkEntry && verdict.diagonal) " · " + stringResource(R.string.lift_diagonally) else ""
    val objectLine = stringResource(R.string.door_object, objectName(dims), formatDimensions(dims, unit)) +
        if (dims.legsOffCm > 0f) {
            " · " + stringResource(
                R.string.legs_off_note,
                "${if (state.legsTyped) "" else "≈\u00A0"}${Legs.shown(dims.legsOffCm, unit, guessed = !state.legsTyped)}\u00A0${unit.symbol}",
            )
        } else ""
    val spaceLine = with(state) {
        when (space) {
            Space.STAIRS -> stringResource(R.string.photo_stairs, "${fmt(stairs.widthCm)} × ${fmt(stairs.headroomCm)} ${unit.symbol}")
            Space.LIFT -> stringResource(R.string.photo_lift, "${fmt(lift.doorWidthCm)} × ${fmt(lift.doorHeightCm)}", "${fmt(lift.cabinWidthCm)} × ${fmt(lift.cabinDepthCm)} × ${fmt(lift.cabinHeightCm)} ${unit.symbol}")
            Space.HALL -> stringResource(R.string.photo_hall, "${fmt(hall.widthCm)} → ${fmt(hall.turnWidthCm)} ${unit.symbol}", "${fmt(hall.ceilingCm)} ${unit.symbol}")
            // Show the same figures as the fields, including the recommended floor length.
            Space.BOOT -> stringResource(R.string.photo_boot, bootPhotoDimensions(unit, locale, boot.openingWidthCm, boot.openingHeightCm), bootPhotoDimensions(unit, locale, shownBoot.lengthCm, shownBoot.widthCm, shownBoot.heightCm) + " ${unit.symbol}")
            Space.DOOR -> stringResource(R.string.photo_door, "${fmt(door.widthCm)} × ${fmt(door.heightCm)} ${unit.symbol}")
        }
    }
    val exampleTitle = if (state.example && missingField == null) stringResource(
        R.string.result_example,
        // A typed hallway can still rest on a usual size nobody gave: the one that decides is named.
        state.sideToGive?.let { stringResource(it.label()) } ?: if (space == Space.BOOT) stringResource(R.string.space_boot) + " · " + spaceLine else spaceLine,
    ) else null
    val bootCardLines = if (bootText != null) listOf(objectLine, spaceLine, "$bootDetail · $carryDetail", bootProvenance, bootCaveat) else emptyList()
    val bootCaptionHeader = if (bootText != null) "${bootText.caption(bootDetail)}\n$objectLine · $spaceLine\n$bootProvenance\n$bootCaveat" else ""

    return AnswerCopy(
        answer, objectLine, spaceLine, exampleTitle, marginCore, carryDetail, margin, liftMargin,
        if (missingField == null) margin + liftMargin else null, estimated, cautious, checkEntry,
        HallLabels("${fmt(state.hall.widthCm)} ${unit.symbol}", "${fmt(state.hall.turnWidthCm)} ${unit.symbol}"),
        stringResource(R.string.photo_signature), stringResource(if (space == Space.BOOT) R.string.boot_share_chooser else R.string.share_chooser),
        bootText, bootCardLines, bootCaptionHeader,
    )
}

@Composable
private fun VerdictSection(state: PassageState, copy: AnswerCopy, edges: VerdictEdges) {
    val scheme = MaterialTheme.colorScheme
    val verdictModifier = Modifier.semantics(mergeDescendants = true) {}
    when {
        !state.showVerdict -> {
            Text(stringResource(state.space.enterPrompt()), style = MaterialTheme.typography.headlineSmall)
            Spacer(Modifier.height(4.dp))
        }
        copy.exampleTitle != null -> {
            Text(copy.exampleTitle, modifier = edges.top, style = MaterialTheme.typography.titleMedium, color = scheme.onSurfaceVariant)
            Text(copy.answer, modifier = verdictModifier.testTag("answer_verdict"), style = MaterialTheme.typography.bodyLarge, color = scheme.onSurfaceVariant)
            Spacer(Modifier.height(4.dp))
            copy.verdictMargin?.let { Text(it, style = MaterialTheme.typography.bodyLarge) }
            Text(stringResource(R.string.result_enter_yours), modifier = edges.bottom, style = MaterialTheme.typography.bodyMedium)
        }
        else -> key(state.space) {
            // Only animate edits within a passage; the previous answer must leave with its tab.
            val verdict = state.verdict
            val needsCheck = copy.checkEntry || state.missingField != null
            AnimatedVerdict(
                VerdictContent(
                    copy.answer, if (needsCheck) Icons.Outlined.Straighten else fitVerdictIcon(verdict.fits, copy.cautious),
                    if (needsCheck) StudioTheme.colors.warning else StudioTheme.colors.verdictColor(verdict.fits, copy.cautious),
                    copy.verdictMargin,
                    // The number stands out; how to carry it reads after. A boot's reasons are sentences.
                    copy.marginCore.takeIf { !needsCheck && state.space != Space.BOOT },
                    copy.carryDetail + copy.liftMargin, StudioTheme.colors.verdictBadgeColors(verdict.fits, copy.cautious),
                ),
                modifier = verdictModifier.then(edges.whole).testTag("answer_verdict"),
            )
        }
    }
}

@Composable
private fun VerdictAnnouncementEffect(
    state: PassageState, pickedCar: BootCar?, onClearPick: (BootCar) -> Unit,
    pinHeader: Boolean, sheetScroll: ScrollState, edges: VerdictEdges, copy: AnswerCopy, windowFocused: Boolean,
) {
    val space = state.space
    // Only a pick moves the sheet. Include the car even if the answer is unchanged.
    var pendingCarName by remember(space, state.bootFieldsRevision) { mutableStateOf<String?>(null) }
    val pickedName = pickedCar?.displayName()
    LaunchedEffect(pickedCar, windowFocused) {
        if (pickedName == null || !windowFocused) return@LaunchedEffect
        // A pick is consumed once, even if focus is lost mid-scroll: regaining focus must not scroll
        // again or announce a stale car. A newer pick is never cleared by an older one.
        try {
            val reveal = launch { if (!pinHeader) sheetScroll.revealSettledVerdict(edges) }
            val gesture = launch(start = CoroutineStart.UNDISPATCHED) {
                sheetScroll.interactionSource.interactions.first { it is DragInteraction.Start }
                reveal.cancel()
            }
            reveal.join()
            gesture.cancel()
            pendingCarName = pickedName
        } finally { pickedCar?.let(onClearPick) }
    }
    val legsHint = state.legsOffered?.let {
        stringResource(R.string.legs_question) + " " + stringResource(R.string.legs_offer, "${formatNumber(it, state.unit)} ${state.unit.symbol}")
    }
    // Never announce the old answer while the 3D surface waits for its neutral frame.
    val verdictText = if (state.fieldsValid && pickedName == null) {
        listOfNotNull(copy.exampleTitle, copy.answer, copy.verdictMargin, legsHint).joinToString(". ")
    } else null
    val view = LocalView.current
    // The merged verdict is the only swipe stop. Announce from the host view so editing below
    // the fold still works when Compose clips the verdict's bounds. A pick's prefix is never compared.
    var lastSpokenVerdict by remember(space) { mutableStateOf<String?>(null) }
    LaunchedEffect(view, space, verdictText, pendingCarName, windowFocused) {
        // Leaving the window drops the car prefix of an unspoken pick; focus return re-announces the verdict.
        if (!windowFocused) { pendingCarName = null; return@LaunchedEffect }
        if (pendingCarName == null && verdictText == lastSpokenVerdict) return@LaunchedEffect
        delay(450)
        // A brief gap while typing cancels this reset when the verdict returns.
        if (verdictText == null) { lastSpokenVerdict = null; return@LaunchedEffect }
        // Window focus can change before Compose applies the next frame.
        if (!view.hasWindowFocus()) return@LaunchedEffect
        @Suppress("DEPRECATION")
        view.announceForAccessibility(pendingCarName?.let { "$it. $verdictText" } ?: verdictText)
        lastSpokenVerdict = verdictText
        pendingCarName = null
    }
}

/**
 * Where the whole verdict lies in the sheet's scrolled content, from its first line to its last.
 * Read live from layout, so a reveal sees the sheet as it is once a pick has loaded an example
 * or a reserve line. Placement callbacks only: nothing here changes the layout.
 */
private class VerdictEdges {
    private var contentNode: LayoutCoordinates? = null
    private var topNode: LayoutCoordinates? = null
    private var bottomNode: LayoutCoordinates? = null
    /** The scrolled column itself, under the scroll offset. */
    val content = Modifier.onPlaced { contentNode = it }
    val top = Modifier.onPlaced { topNode = it }
    val bottom = Modifier.onPlaced { bottomNode = it }
    val whole = Modifier.onPlaced { topNode = it; bottomNode = it }

    /** Top and bottom in content pixels, or null while the verdict is not laid out. */
    fun span(): IntRange? {
        val column = contentNode?.takeIf { it.isAttached } ?: return null
        val upper = topNode?.takeIf { it.isAttached } ?: return null
        val lower = bottomNode?.takeIf { it.isAttached } ?: return null
        return column.localBoundingBoxOf(upper, clipBounds = false).top.roundToInt()..
            column.localBoundingBoxOf(lower, clipBounds = false).bottom.roundToInt()
    }
}

// The sheet counts as settled once neither the verdict nor the scroll range has moved for this long
// on the frame clock over at least two frames: a frame count alone missed later growth.
private const val REVEAL_QUIET_MS = 150L
// An endless animation must not hold the pick: reveal where things stand by then.
private const val REVEAL_CAP_MS = 1_500L

/** Waits for the sheet to settle, then scrolls only if part of the verdict is outside the viewport. */
private suspend fun ScrollState.revealSettledVerdict(edges: VerdictEdges) {
    fun layout() = Triple(edges.span(), maxValue, viewportSize)
    var seen = layout()
    val start = withFrameMillis { it }
    var quietSince = start
    var quietFrames = 0
    while (true) {
        val frame = withFrameMillis { it }
        // Any scroll by the person (touch, TalkBack, keyboard) ends the wait: their position wins.
        if (isScrollInProgress) return
        val now = layout()
        if (now != seen) { seen = now; quietSince = frame; quietFrames = 0 }
        else if (++quietFrames >= 2 && frame - quietSince >= REVEAL_QUIET_MS) break
        if (frame - start >= REVEAL_CAP_MS) break
    }
    val span = seen.first ?: return
    if (span.first >= value && span.last <= value + viewportSize) return
    val target = if (span.first < value || span.last - span.first > viewportSize) span.first else span.last - viewportSize
    animateScrollTo(target.coerceIn(0, maxValue))
}

private data class VerdictContent(
    val title: String, val icon: ImageVector, val tint: Color, val margin: String?,
    val badge: String?, val detail: String, val badgeColors: Pair<Color, Color>,
)

@Composable
private fun AnimatedVerdict(content: VerdictContent, modifier: Modifier = Modifier) {
    // An outgoing answer keeps its own mark. Margin-only edits update in place.
    AnimatedContent(
        targetState = content, modifier = modifier, contentKey = { it.title },
        transitionSpec = { fadeIn(tween(160, delayMillis = 90)) togetherWith fadeOut(tween(90)) }, label = "verdict",
    ) { shown ->
        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(shown.icon, contentDescription = null, tint = shown.tint, modifier = Modifier.size(32.dp))
                Spacer(Modifier.width(12.dp))
                Text(shown.title, style = MaterialTheme.typography.headlineSmall)
            }
            Spacer(Modifier.height(4.dp))
            if (shown.badge == null) shown.margin?.let { Text(it, style = MaterialTheme.typography.bodyLarge) }
            else FlowRow(
                Modifier.padding(top = 4.dp), Arrangement.spacedBy(8.dp), Arrangement.spacedBy(4.dp), Alignment.CenterVertically,
            ) {
                Surface(color = shown.badgeColors.first, contentColor = shown.badgeColors.second, shape = RoundedCornerShape(14.dp)) {
                    Text(shown.badge, style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp))
                }
                Text(shown.detail, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Stable
private class DoorShareState(val recorder: SceneRecorder) {
    var holding by mutableStateOf(false)
    // The last share whose picture did not come out, and why: a card with Try again.
    var photoFailure by mutableStateOf<PhotoFailure?>(null)
    var filmFailed by mutableStateOf(false)
    // While the film is shot, the part being played and its card; the sheet steps aside.
    var filmBeat by mutableStateOf<FilmBeat?>(null)
    var filmCard by mutableStateOf<Bitmap?>(null)
    var shot: Job? = null
    var sharePhoto: () -> Unit = {}
    var shareFilm: () -> Unit = {}

    val isFilming: Boolean get() = filmBeat != null
    fun clearFailure() { photoFailure = null }
    fun cancelShot() { shot?.cancel() }
    fun retry() = if (filmFailed) shareFilm() else sharePhoto()
}

@Composable
private fun rememberDoorShareState(
    state: PassageState, copy: AnswerCopy, finishEditing: () -> Unit,
    dark: Boolean, planObject: Color, layout: SceneLayout, sheet: SceneSheet,
): DoorShareState {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val direction = LocalLayoutDirection.current
    val measurer = rememberTextMeasurer()
    val tones = StudioTheme.colors
    val recorder = rememberSceneRecorder()
    val windowSize = LocalWindowInfo.current.containerSize
    val blockedObjectName = if (canFilm && state.space == Space.DOOR && state.savedByLegs) objectName(state.whole) else null
    val currentShareCheck = rememberUpdatedState(state.shareCheck)
    val currentFieldsValid = rememberUpdatedState(state.fieldsValid && !state.incomplete)
    val shareState = remember(state.store, recorder) { DoorShareState(recorder) }
    val sidePane = layout.sidePane
    val coveredWidthPx = with(density) { layout.coveredWidth.dp.roundToPx() }
    val sheetRestingHeightPx = sheet.restingHeight

    fun beginShot(): Boolean {
        if (!currentFieldsValid.value || shareState.shot?.isActive == true) return false
        // Back can hide the IME without ending the text input session. End it before capture
        // so the chooser cannot restore that session when our window returns.
        finishEditing()
        shareState.photoFailure = null
        shareState.filmFailed = false
        return true
    }
    fun deliverShot(result: PhotoResult<File>, caption: String, fromFilm: Boolean = false) = when (result) {
        is PhotoResult.Success -> sharePhoto(context, result.value, copy.chooserTitle, caption)
        is PhotoResult.Failure -> {
            shareState.filmFailed = fromFilm
            shareState.photoFailure = result.reason
        }
    }

    shareState.sharePhoto = share@{
        val activity = context as? Activity ?: return@share
        if (!beginShot()) return@share
        val clickedCheck = state.shareCheck
        val clickedVerdict = state.verdict
        val clickedExample = state.store.usesExample()
        val link = clickedCheck.link(exampleSpace = clickedExample)
        // Read mutable fields again at suspension boundaries, even before recomposition.
        fun requireSameCheck() {
            // Space editors are mutable state and may change before recomposition updates
            // currentShareCheck. Freeze neither their live fields nor the selected space.
            val unchanged = isShareCurrent(clickedCheck, currentShareCheck.value, state.store.liveShareCheck(), currentFieldsValid.value)
            if (!unchanged || state.store.usesExample() != clickedExample) throw CancellationException("The shared check changed")
        }
        shareState.shot = scope.launch {
            // takePhoto rethrows cancellation and releases its busy state in finally.
            requireSameCheck()
            val bootText = copy.bootText
            val result = if (bootText != null) takePhoto(
                setBusy = {}, capture = { PhotoResult.Success(Unit) },
                save = { saveBootShareCard(context, bootText, clickedVerdict.fits, copy.cautious, copy.bootCardLines) },
            ) else takePhoto(
                setBusy = { shareState.holding = it },
                capture = {
                    // Drawn, not read back from the screen: the plan is not a 3D scene.
                    if (clickedVerdict is HallVerdict) PhotoResult.Success(
                        hallPicture(
                            clickedCheck.dims, clickedCheck.hall!!, clickedVerdict, copy.hallLabels, planObject,
                            if (dark) RoomPalette.FitNight else RoomPalette.FitDay, measurer, density, CARD_WIDTH, CARD_SCENE_HEIGHT,
                        ).asAndroidBitmap(),
                    ) else {
                        // Hold the object on the answer and let the scene draw before reading it back.
                        delay(if (sidePane) 350 else 250)
                        requireSameCheck()
                        captureScene(activity)
                    }
                },
                save = { bitmap ->
                    val color = WifPalette.Dark.let {
                        if (copy.checkEntry) it.warning else it.verdictColor(clickedVerdict.fits, copy.cautious)
                    }.toArgb()
                    savePhoto(
                        context, bitmap, copy.answer, copy.photoMargin(clickedCheck.space!!),
                        listOf(copy.objectLine, copy.spaceLine), copy.signature, color,
                        verdict = when {
                            // Neither yes nor no: no mark, the headline says what to check.
                            copy.checkEntry -> null; !clickedVerdict.fits -> CardVerdict.NO
                            copy.cautious -> CardVerdict.TIGHT; else -> CardVerdict.FITS
                        },
                        // The scene shows above the sheet; the hallway plan is drawn for the card, whole.
                        crop = if (clickedVerdict is HallVerdict) null else scenePhotoCrop(
                            bitmap.width, bitmap.height, end = if (sidePane) coveredWidthPx else 0,
                            bottom = if (sidePane) 0 else sheetRestingHeightPx - with(density) { 28.dp.roundToPx() },
                            rtl = direction == LayoutDirection.Rtl,
                        ),
                    )
                },
            )
            requireSameCheck()
            val caption = if (bootText != null) "${copy.bootCaptionHeader}\n$link"
            else "${copy.answer} · ${copy.margin}${copy.liftMargin}\n${copy.objectLine} · ${copy.spaceLine}\n$link"
            deliverShot(result, caption)
        }
    }

    shareState.shareFilm = film@{
        if (!beginShot()) return@film
        val link = state.shareCheck.link(exampleSpace = state.store.usesExample())
        val text = "${copy.answer} · ${copy.margin}\n${copy.objectLine} · ${copy.spaceLine}\n$link"
        val blockedCard = if (blockedObjectName != null && state.savedByLegs && state.space == Space.DOOR) {
            val whole = state.whole
            val blocked = checkDoor(whole, state.door)
            FilmCard(
                CardVerdict.NO, context.getString(R.string.door_no),
                context.getString(blocked.limit.overLabel(), formatMargin(blocked.marginCm, state.unit)),
                context.getString(blocked.carry.label()),
                listOf(context.getString(R.string.door_object, blockedObjectName, formatDimensions(whole, state.unit)), copy.spaceLine),
                copy.signature,
            )
        } else null
        val cards = listOfNotNull(
            blockedCard?.let { FilmBeat.BLOCKED to it },
            FilmBeat.THROUGH to FilmCard(
                if (copy.cautious) CardVerdict.TIGHT else CardVerdict.FITS, copy.answer, copy.marginCore,
                copy.carryDetail, listOf(copy.objectLine, copy.spaceLine), copy.signature,
            ),
        )
        val colors = { v: CardVerdict ->
            val (badge, onBadge) = tones.verdictBadgeColors(v != CardVerdict.NO, v == CardVerdict.TIGHT)
            FilmCardColors(
                tones.surface.toArgb(), tones.borderSubtle.toArgb(), tones.textPrimary.toArgb(), tones.textSecondary.toArgb(),
                tones.verdictColor(v != CardVerdict.NO, v == CardVerdict.TIGHT).toArgb(), badge.toArgb(), onBadge.toArgb(),
            )
        }
        shareState.shot = scope.launch {
            val result = try {
                val beats = withContext(Dispatchers.Default) {
                    cards.map { (beat, card) -> beat to filmCardPicture(context, card, colors(card.verdict)) }
                }
                shareState.filmCard = beats.first().second
                shareState.filmBeat = FilmBeat.WAIT
                delay(FilmBeat.WAIT.millis)
                recorder.film(context, beats) { beat ->
                    shareState.filmCard = beats.first { it.first == beat }.second
                    shareState.filmBeat = beat
                    delay(beat.millis)
                }
            } finally {
                shareState.filmBeat = null
                shareState.filmCard = null
            }
            // The share sheet pauses the scene: let it fill the window again first.
            if (sidePane) delay(300)
            deliverShot(result, text, fromFilm = true)
        }
    }

    // The scene stops drawing in the background: a film cut there is dropped, never sent frozen.
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { if (shareState.isFilming) shareState.cancelShot() }
    // The picture must still show the check whose answer and link were frozen at the click.
    LaunchedEffect(state.shareCheck, state.fieldsValid, state.example, windowSize) { shareState.cancelShot() }
    return shareState
}

@Composable
private fun BoxScope.PhotoFailureBanner(shareState: DoorShareState, layout: SceneLayout, sheet: SceneSheet, fieldsValid: Boolean) {
    val density = LocalDensity.current
    var shownFailure by remember { mutableStateOf(PhotoFailure.COPY_FAILED) }
    shareState.photoFailure?.let { shownFailure = it }
    AnimatedVisibility(
        shareState.photoFailure != null, enter = fadeIn() + slideInVertically { it / 3 }, exit = fadeOut(),
        // Just above the sheet, over the scene.
        modifier = if (layout.sidePane) {
            Modifier.align(Alignment.BottomStart).padding(end = layout.coveredWidth.dp, bottom = 88.dp)
        } else sheet.aboveSheet.align(Alignment.BottomCenter).padding(bottom = with(density) { sheet.restingHeight.toDp() }),
    ) {
        PhotoFailedCard(shownFailure, onRetry = shareState::retry, onDismiss = shareState::clearFailure, retryEnabled = fieldsValid)
    }
}

@Composable
private fun FilmingOverlay(filmCard: Bitmap?, filmScale: Float) {
    if (filmCard == null) return
    val density = LocalDensity.current
    // The film as it is being shot: what is seen here is what will be sent.
    Box(Modifier.fillMaxSize().pointerInput(Unit) {
        awaitPointerEventScope { while (true) awaitPointerEvent().changes.forEach { it.consume() } }
    }) {
        OverMediaSurface(
            shape = StudioTokens.Shape.Pill,
            modifier = Modifier.align(Alignment.TopCenter).statusBarsPadding().padding(top = 16.dp).semantics { liveRegion = LiveRegionMode.Polite },
        ) {
            Text(stringResource(R.string.share_filming), style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp))
        }
        Image(
            bitmap = filmCard.asImageBitmap(), contentDescription = null,
            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = with(density) { (FILM_CARD_BOTTOM * filmScale).toDp() })
                .size(with(density) { (FILM_CARD_WIDTH * filmScale).toDp() }, with(density) { (FILM_CARD_HEIGHT * filmScale).toDp() }),
        )
    }
}

/** "Get a note when new checks arrive?": shown once, under a first "yes". */
@Composable
internal fun NewsOfferCard(onShown: () -> Unit, onYes: () -> Unit, onNo: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        color = scheme.secondaryContainer, contentColor = scheme.onSecondaryContainer, shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
    ) {
        Column(Modifier.padding(start = 16.dp, end = 8.dp, top = 14.dp, bottom = 4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.Notifications, contentDescription = null, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(12.dp))
                Text(stringResource(R.string.news_offer), style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(end = 8.dp).onGloballyPositioned {
                    if (!it.boundsInWindow().isEmpty) onShown()
                })
            }
            Text(stringResource(R.string.news_offer_body), style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(start = 32.dp, top = 2.dp, end = 8.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = onNo, colors = ButtonDefaults.textButtonColors(contentColor = scheme.onSurface)) { Text(stringResource(R.string.news_no)) }
                TextButton(onClick = onYes, colors = ButtonDefaults.textButtonColors(contentColor = scheme.onSurface)) { Text(stringResource(R.string.news_yes)) }
            }
        }
    }
}
