package com.gorisse.thomas.willitfit.ui

import android.graphics.drawable.ColorDrawable
import android.view.WindowManager
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.view.WindowCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Locale
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.ime
import androidx.compose.ui.focus.onFocusChanged
import com.gorisse.thomas.willitfit.data.NewsPolicy
import com.gorisse.thomas.willitfit.data.News
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.foundation.layout.Arrangement
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.compose.rememberLauncherForActivityResult
import android.icu.text.ListFormatter
import android.graphics.Bitmap
import android.os.Build
import android.Manifest
import android.app.Activity
import androidx.compose.animation.core.tween
import androidx.compose.animation.togetherWith
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.TextButton
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material.icons.outlined.Straighten
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import com.gorisse.thomas.willitfit.fit.BootShareLabels
import com.gorisse.thomas.willitfit.fit.bootDetail
import com.gorisse.thomas.willitfit.fit.bootPhotoDimensions
import com.gorisse.thomas.willitfit.fit.bootShareText
import com.gorisse.thomas.willitfit.fit.estimatesToCheck
import com.gorisse.thomas.willitfit.fit.shareProvenance
import com.gorisse.thomas.willitfit.capture.saveBootShareCard
import androidx.compose.runtime.key
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.interaction.DragInteraction
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onPlaced
import kotlin.math.roundToInt
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.flow.first
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.window.DialogWindowProvider
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.gorisse.thomas.willitfit.data.Prefs
import com.gorisse.thomas.willitfit.fit.TapeTarget
import com.gorisse.thomas.willitfit.fit.withTape
import com.gorisse.thomas.willitfit.fit.TapeSet
import com.gorisse.thomas.willitfit.fit.Boot
import com.gorisse.thomas.willitfit.fit.BootCar
import com.gorisse.thomas.willitfit.fit.BootMeasure
import com.gorisse.thomas.willitfit.fit.CarCatalogue
import com.gorisse.thomas.willitfit.fit.BootPreset
import com.gorisse.thomas.willitfit.fit.checkCarBoot
import com.gorisse.thomas.willitfit.fit.forVerdict
import com.gorisse.thomas.willitfit.fit.Lift
import com.gorisse.thomas.willitfit.fit.StairsLimit
import com.gorisse.thomas.willitfit.fit.checkStairs
import com.gorisse.thomas.willitfit.scene.StairsScene
import androidx.compose.material3.Switch
import com.gorisse.thomas.willitfit.fit.LiftLimit
import com.gorisse.thomas.willitfit.fit.checkLift
import com.gorisse.thomas.willitfit.scene.LiftScene
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.foundation.horizontalScroll
import com.gorisse.thomas.willitfit.fit.Carry
import com.gorisse.thomas.willitfit.fit.BootLimit
import com.gorisse.thomas.willitfit.fit.DoorVerdict
import com.gorisse.thomas.willitfit.fit.HallLimit
import com.gorisse.thomas.willitfit.fit.checkHall
import com.gorisse.thomas.willitfit.scene.HallLabels
import com.gorisse.thomas.willitfit.scene.HallScene
import com.gorisse.thomas.willitfit.scene.hallPicture
import androidx.compose.foundation.Image
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.compose.ui.semantics.liveRegion
import io.github.sceneview.capture.rememberSceneRecorder
import androidx.compose.ui.text.rememberTextMeasurer
import com.gorisse.thomas.willitfit.scene.BootScene
import com.gorisse.thomas.willitfit.scene.forScene
import com.gorisse.thomas.willitfit.R
import com.gorisse.thomas.willitfit.capture.PhotoFailure
import com.gorisse.thomas.willitfit.capture.PhotoResult
import com.gorisse.thomas.willitfit.capture.CARD_SCENE_HEIGHT
import com.gorisse.thomas.willitfit.capture.CARD_WIDTH
import com.gorisse.thomas.willitfit.capture.CardVerdict
import com.gorisse.thomas.willitfit.capture.FILM_CARD_BOTTOM
import com.gorisse.thomas.willitfit.capture.FILM_CARD_HEIGHT
import com.gorisse.thomas.willitfit.capture.FILM_CARD_WIDTH
import com.gorisse.thomas.willitfit.capture.FilmBeat
import com.gorisse.thomas.willitfit.capture.FilmCard
import com.gorisse.thomas.willitfit.capture.FilmCardColors
import com.gorisse.thomas.willitfit.capture.canFilm
import com.gorisse.thomas.willitfit.capture.film
import com.gorisse.thomas.willitfit.capture.filmCardPicture
import com.gorisse.thomas.willitfit.capture.captureScene
import com.gorisse.thomas.willitfit.capture.scenePhotoCrop
import com.gorisse.thomas.willitfit.capture.portraitFilmWidth
import com.gorisse.thomas.willitfit.capture.savePhoto
import com.gorisse.thomas.willitfit.capture.sharePhoto
import com.gorisse.thomas.willitfit.capture.takePhoto
import com.gorisse.thomas.willitfit.scene.FurnitureFabric
import com.gorisse.thomas.willitfit.fit.Dimensions
import com.gorisse.thomas.willitfit.fit.Door
import com.gorisse.thomas.willitfit.data.editHallField
import com.gorisse.thomas.willitfit.data.edited
import com.gorisse.thomas.willitfit.fit.SharedCheck
import com.gorisse.thomas.willitfit.fit.Stairs
import com.gorisse.thomas.willitfit.fit.Space
import com.gorisse.thomas.willitfit.fit.LengthUnit
import com.gorisse.thomas.willitfit.fit.Legs
import com.gorisse.thomas.willitfit.fit.legsToRemove
import com.gorisse.thomas.willitfit.fit.standing
import com.gorisse.thomas.willitfit.fit.withoutLegs
import com.gorisse.thomas.willitfit.fit.checkDoor
import com.gorisse.thomas.willitfit.fit.formatDimensions
import com.gorisse.thomas.willitfit.fit.formatMargin
import com.gorisse.thomas.willitfit.fit.formatNumber
import com.gorisse.thomas.willitfit.scene.DoorModel
import com.gorisse.thomas.willitfit.scene.DoorScene
import com.gorisse.thomas.willitfit.scene.RoomPalette
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Door and boot checks, with the chosen orientation shown above the measurement sheet.
 * [whole] is the object on its legs; every passage is checked with it as it is carried.
 */
@Composable
internal fun DoorScreen(
    whole: Dimensions,
    door: Door,
    unit: LengthUnit,
    spacePrefs: Prefs,
    tapeRevision: (TapeSet, TapeTarget) -> Int = { _, _ -> 0 },
    onDoor: (Door) -> Unit,
    onBack: () -> Unit,
    onEditObject: () -> Unit = onBack,
    onVerdictShown: () -> Unit = {},
    arAvailable: Boolean = false,
    onMeasure: (TapeSet) -> Unit = {},
    shared: SharedCheck? = null,
    /** A space the shared check brought was changed here: the check as it now shows. */
    onSharedEdit: (SharedCheck) -> Unit = {},
    preparedDoor: DoorModel? = null,
    returningSession: Boolean = false,
) {
    val context = LocalContext.current
    val prefs = remember(context) { Prefs(context) }
    // A shared check may come without its legs. Another object, or other sizes, stands on its own again.
    val sharedObject = shared?.dims?.takeIf { it.standing() == whole.standing() }
    val sharedLegs = sharedObject?.legsOffCm ?: 0f
    var legsOff by rememberSaveable(whole) { mutableFloatStateOf(sharedLegs) }
    var legsTyped by rememberSaveable(whole) { mutableStateOf(sharedLegs > 0f && sharedObject?.legsGuessed != true) }
    val dims = remember(whole, legsOff, legsTyped) { whole.withoutLegs(legsOff, guessed = !legsTyped) }
    // Keep the persisted space indices: door 0, boot 1, hallway 2, lift 3, stairs 4.
    val savedSpace = { if (spacePrefs.stairsSelected) 4 else if (spacePrefs.liftSelected) 3 else if (spacePrefs.hallway) 2 else if (spacePrefs.carBoot) 1 else 0 }
    var space by remember { mutableIntStateOf(savedSpace()) }
    val staircase = space == 4
    // A typed stairs is saved only when it can be checked (Prefs), and a shared check follows it.
    val saveStairs: (Stairs) -> Unit = { spacePrefs.stairs = it; shared?.edited(stairs = it)?.let(onSharedEdit) }
    var stairs by remember { mutableStateOf(shared?.stairs ?: spacePrefs.stairs) }
    var stairsFlightValid by remember(space) { mutableStateOf(true) }
    var stairsStepValid by remember(space) { mutableStateOf(true) }
    val stairsVerdict = remember(dims, stairs) { checkStairs(dims, stairs) }
    val elevator = space == 3
    var lift by remember { mutableStateOf(shared?.lift ?: spacePrefs.lift) }
    var missingLift by remember { mutableStateOf(spacePrefs.missingLiftFields) }
    val liftVerdict = remember(dims, lift, missingLift) { checkLift(dims, lift, missingLift) }
    val carBoot = space == 1
    val hallway = space == 2
    var hall by remember { mutableStateOf(shared?.hall ?: spacePrefs.hall) }
    var hallValid by remember(space) { mutableStateOf(true) }
    var boot by remember(spacePrefs) { mutableStateOf(spacePrefs.boot) }
    var selectedCar by remember(spacePrefs) {
        mutableStateOf(
            spacePrefs.bootCarId?.let { id ->
                if (CarCatalogue.isLoaded || BootPreset.byId(id) != null) spacePrefs.selectedCar else null
            },
        )
    }
    LaunchedEffect(spacePrefs) {
        if (selectedCar == null && spacePrefs.bootCarId != null) {
            if (!CarCatalogue.isLoaded) {
                withContext(Dispatchers.IO) { CarCatalogue.ensureLoaded() }
            }
            selectedCar = spacePrefs.selectedCar
        }
    }
    var missingBoot by remember(spacePrefs) { mutableStateOf(spacePrefs.missingBootFields) }
    fun refreshBoot() {
        boot = spacePrefs.boot
        selectedCar = spacePrefs.selectedCar
        missingBoot = spacePrefs.missingBootFields
        shared?.edited(boot = boot)?.copy(bootPresetId = spacePrefs.bootCarId)?.let(onSharedEdit)
    }
    var bootFieldsRevision by rememberSaveable { mutableIntStateOf(0) }
    var openingValid by remember(space) { mutableStateOf(true) }
    var insideValid by remember(space) { mutableStateOf(true) }
    var foldedLengthValid by remember(space) { mutableStateOf(true) }
    val foldedLength = spacePrefs.foldedLengthForEditor
    val foldedRange = spacePrefs.foldedLengthRange
    val bootVerdict = remember(dims, boot, missingBoot) { checkCarBoot(dims, boot, missingBoot) }
    val hallVerdict = checkHall(dims, hall)
    val verdict = when {
        staircase -> DoorVerdict(stairsVerdict.fits, stairsVerdict.carry, stairsVerdict.marginCm)
        elevator -> DoorVerdict(liftVerdict.fits, liftVerdict.carry, liftVerdict.marginCm)
        carBoot -> DoorVerdict(bootVerdict.fits, bootVerdict.carry, bootVerdict.marginCm)
        hallway -> DoorVerdict(hallVerdict.fits, hallVerdict.carry, hallVerdict.marginCm)
        else -> checkDoor(dims, door)
    }
    val scheme = MaterialTheme.colorScheme
    val dark = isSystemInDarkTheme()
    val density = LocalDensity.current
    val sheet = remember { SceneSheet() }
    val layout = currentSceneLayout()
    val sidePane = layout.sidePane
    val coveredWidth = layout.animatedCoveredWidth()
    val phoneScroll = rememberScrollState()
    val sideScroll = rememberScrollState()
    val sheetScroll = if (sidePane) sideScroll else phoneScroll
    val windowSize = LocalWindowInfo.current.containerSize
    val direction = LocalLayoutDirection.current
    val windowWidth = with(density) { windowSize.width.toDp() }
    val wideTabs = layout.tabsWidth(windowWidth)
    val tabIcons = layout.showTabIcons(windowWidth)
    val finishEditing = rememberFinishEditing()
    var doorValid by remember(space) { mutableStateOf(true) }
    val fieldsValid = when {
        carBoot -> openingValid && insideValid && foldedLengthValid && (foldedLength == null || foldedLength in foldedRange) && boot.isValid && dims.isValid
        staircase -> stairsFlightValid && stairsStepValid && stairs.isValid && dims.isValid
        elevator -> openingValid && insideValid
        hallway -> hallValid
        else -> doorValid
    }
    val bootSceneVerdict = bootVerdict.forScene(fieldsValid)
    val shownBoot = bootSceneVerdict?.let { boot.forVerdict(it) } ?: boot
    // The SurfaceView can still show the last answer after the edit. Keep its two
    // visual cues together until SceneView submits the neutral frame. Actions use live validity.
    var bootVerdictRendered by remember(space) { mutableStateOf(false) }
    val showVerdict = fieldsValid || (carBoot && bootVerdictRendered)
    // A verdict on screen for a second counts as seen: an answer, for Play's rating sheet.
    LaunchedEffect(fieldsValid, space) {
        if (fieldsValid) { delay(1_000); onVerdictShown() }
    }
    var newsOffer by remember { mutableStateOf(false) }
    val askNews = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        // A refusal is final: the card never comes back, and Android is not asked again.
        if (granted) News.turnOn(context)
        newsOffer = false
    }
    var holding by remember { mutableStateOf(false) }
    // The last share whose picture did not come out, and why: a card with Try again.
    var photoFailure by remember { mutableStateOf<PhotoFailure?>(null) }
    var filmFailed by remember { mutableStateOf(false) }
    var shot by remember { mutableStateOf<Job?>(null) }
    val recorder = rememberSceneRecorder()
    // While the film is shot, the part being played and its card; the sheet steps aside.
    var filmBeat by remember { mutableStateOf<FilmBeat?>(null) }
    var filmCard by remember { mutableStateOf<Bitmap?>(null) }
    // The scene stops drawing in the background: a film cut there is dropped, never sent frozen.
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { if (filmBeat != null) shot?.cancel() }
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember(spacePrefs) { SnackbarHostState() }
    var snackbarJob by remember(spacePrefs) { mutableStateOf<Job?>(null) }
    val factoryRestoredMessage = stringResource(R.string.boot_factory_restored)
    val undoLabel = stringResource(R.string.action_undo)
    fun dismissFactoryRestoreSnackbar() {
        snackbarJob?.cancel()
        snackbarJob = null
        snackbarHostState.currentSnackbarData?.dismiss()
    }
    val measurer = rememberTextMeasurer()
    val planObject = if (dark) Palette2026.PlanObjectDark else Palette2026.PlanObjectLight
    val bootBackground = (if (dark) RoomPalette.FitNight else RoomPalette.FitDay).wall.toArgb()

    val incomplete = (elevator && missingLift.isNotEmpty()) ||
        (carBoot && (missingBoot.isNotEmpty() || bootVerdict.missing != null))
    fun fitsHere(carried: Dimensions) = when (space) {
        1 -> checkCarBoot(carried, boot, missingBoot).fits
        2 -> checkHall(carried, hall).fits
        3 -> checkLift(carried, lift, missingLift).fits
        4 -> checkStairs(carried, stairs).fits
        else -> checkDoor(carried, door).fits
    }
    fun marginHere(carried: Dimensions) = when (space) {
        1 -> checkCarBoot(carried, boot, missingBoot).marginCm
        2 -> checkHall(carried, hall).marginCm
        3 -> checkLift(carried, lift, missingLift).marginCm
        4 -> checkStairs(carried, stairs).marginCm
        else -> checkDoor(carried, door).marginCm
    }
    val legsKey = listOf(whole, unit, space, door, boot, missingBoot, hall, lift, missingLift, stairs)
    // A "no" that taking the legs off would change: how tall they must be. Null says nothing more.
    val legsNeeded = remember(legsKey, legsOff, fieldsValid, incomplete) {
        if (!fieldsValid || incomplete || legsOff > 0f) null else whole.legsToRemove(unit, ::fitsHere)
    }
    // What the offer promises leaves room to spare: legs that only just do would scrape.
    val legsWithRoom = remember(legsNeeded, legsKey) {
        legsNeeded?.let { whole.legsToRemove(unit) { carried -> fitsHere(carried) && marginHere(carried) >= DoorVerdict.TIGHT_CM } ?: it }
    }
    val savedByLegs = remember(legsKey, legsOff) { legsOff > 0f && !fitsHere(whole) }
    val missingField = when { elevator -> liftVerdict.missing; carBoot -> bootVerdict.missing; else -> null }
    fun usesExample() = when (space) {
        1 -> !spacePrefs.hasBootMeasurements
        2 -> shared?.hall == null && !spacePrefs.hallTyped
        3 -> !spacePrefs.hasLiftMeasurements
        4 -> shared?.stairs == null && !spacePrefs.stairsTyped
        else -> shared?.door == null && !spacePrefs.doorTyped
    }
    var example by remember(spacePrefs, space, shared?.space) { mutableStateOf(usesExample()) }
    DisposableEffect(spacePrefs, space, shared?.space) {
        val unsubscribe = spacePrefs.observeEdits { example = usesExample() }
        onDispose(unsubscribe)
    }
    var fieldFocus by remember { mutableStateOf(false) }
    val windowFocused = LocalWindowInfo.current.isWindowFocused
    val ime = WindowInsets.ime
    val imeOpen by remember(ime, density) { derivedStateOf { ime.getBottom(density) > 0 } }
    // A dialog has its own focused window but its keyboard also reaches this window.
    // Ignore that inset through dismissal, even if window focus returns before it reaches zero.
    val dialogIme = remember(imeOpen) { imeOpen && !windowFocused }
    val offerAllowed = windowFocused && NewsPolicy.canOfferAfterVerdict(
        returningSession, personalFit = fieldsValid && !incomplete && !example && verdict.fits,
        editing = fieldFocus || imeOpen,
    )
    LaunchedEffect(offerAllowed, space, verdict) {
        if (offerAllowed && Build.VERSION.SDK_INT >= 33 && !prefs.newsOffered && !prefs.newsOn) {
            delay(1_200)
            newsOffer = true
        }
    }
    // A yes that rests on a typical leg height is not a sure one yet: amber, like a tight fit, until it is measured.
    val estimated = savedByLegs && !legsTyped && verdict.fits
    val cautious = verdict.isTight || estimated
    val checkEntry = elevator && !liftVerdict.fits && liftVerdict.limit == LiftLimit.ENTRY
    val locale = context.resources.configuration.locales[0]
    val cardText = bootShareText(
        selectedCar.shareName(standalone = bootVerdict.isTight),
        bootVerdict, unit,
        BootShareLabels(
            fits = stringResource(R.string.boot_share_fits),
            misses = stringResource(R.string.boot_share_misses),
            diagonal = stringResource(R.string.boot_share_diagonal),
            seatsDown = stringResource(R.string.boot_share_seats_down),
            seatsDownDiagonal = stringResource(R.string.boot_share_seats_down_diagonal),
            spare = stringResource(R.string.boot_share_spare),
            over = stringResource(R.string.boot_share_over),
            signature = stringResource(R.string.boot_share_signature),
            just = stringResource(R.string.boot_just),
            justSeatsDown = stringResource(R.string.boot_just_seats_down),
            justDiagonal = stringResource(R.string.boot_just_diagonal),
            justSeatsDownDiagonal = stringResource(R.string.boot_just_seats_down_diagonal),
        ),
        locale,
    )
    val answerId = when {
        missingField != null -> missingField.label()
        checkEntry -> R.string.lift_check_entry
        carBoot && bootVerdict.fits && bootVerdict.rearSeatsDown -> R.string.boot_yes_seats_down
        carBoot && bootVerdict.fits && bootVerdict.diagonal -> R.string.boot_yes_diagonal
        savedByLegs && verdict.fits && !verdict.isTight -> R.string.legs_yes
        // Stopped by the ceiling or the straight width, not the turn: say so in the headline, which
        // said "won't make the turn" over a reason about the ceiling.
        hallway && !hallVerdict.fits && hallVerdict.limit == HallLimit.CEILING -> R.string.hall_no_ceiling
        hallway && !hallVerdict.fits && hallVerdict.limit == HallLimit.WIDTH -> R.string.hall_no_width
        else -> answerFor(space, verdict.fits, verdict.isTight)
    }
    val answer = when {
        carBoot && missingField != null -> stringResource(R.string.boot_to_check, stringResource(answerId))
        missingField != null -> stringResource(answerId) + " ?"
        carBoot && bootVerdict.isTight -> cardText.title
        else -> stringResource(answerId)
    }
    val estimates = if (carBoot) remember(selectedCar, bootVerdict, dims, missingBoot) {
        selectedCar?.estimatesToCheck(bootVerdict, dims, missingBoot).orEmpty()
    } else emptyList()
    val bootDetail = bootVerdict.bootDetail(
        limitLabel = stringResource(bootVerdict.limit.label()),
        estimates = estimates.associateWith { stringResource(it.target.label()) },
        estimatedLabel = stringResource(R.string.boot_estimated),
    ) { names ->
        context.getString(R.string.boot_verify_estimate, ListFormatter.getInstance(locale).format(names))
    }
    val marginCore = if (staircase) {
        if (verdict.fits) stringResource(R.string.stairs_margin_spare, formatMargin(verdict.marginCm, unit))
        else stringResource(stairsVerdict.limit.overLabel(), formatMargin(verdict.marginCm, unit))
    } else if (elevator) {
        if (checkEntry) stringResource(R.string.lift_inside_only)
        else if (verdict.fits) stringResource(R.string.hall_margin_spare, formatMargin(verdict.marginCm, unit), stringResource(liftVerdict.limit.label()))
        else stringResource(liftVerdict.limit.overLabel(), formatMargin(verdict.marginCm, unit))
    } else if (hallway) {
        if (verdict.fits) stringResource(
            R.string.hall_margin_spare, formatMargin(verdict.marginCm, unit), stringResource(hallVerdict.limit.label()),
        ) else stringResource(hallVerdict.limit.overLabel(), formatMargin(verdict.marginCm, unit))
    } else if (carBoot) {
        when {
            bootVerdict.isTight -> bootDetail // The headline already gives the clearance.
            verdict.fits -> stringResource(R.string.boot_margin_spare, formatMargin(verdict.marginCm, unit), bootDetail)
            else -> listOfNotNull(
                stringResource(bootVerdict.limit.overLabel(), formatMargin(verdict.marginCm, unit)),
                bootDetail.takeIf { estimates.isNotEmpty() },
            ).joinToString(" · ")
        }
    } else stringResource(
        if (verdict.fits) R.string.door_margin_spare else verdict.limit.overLabel(),
        formatMargin(verdict.marginCm, unit),
    )
    val carryDetail = stringResource(
        // In a boot the object faces the opening, in a hallway the way you walk, not a door.
        when {
            verdict.carry != Carry.UPRIGHT || space == 0 || elevator -> verdict.carry.label()
            carBoot -> R.string.carry_upright_boot
            else -> R.string.carry_upright_hall
        },
    ) + if (carBoot && bootVerdict.diagonal) " · " + stringResource(R.string.boot_diagonal_angle, formatNumber(bootVerdict.angleDeg, LengthUnit.CM)) else ""
    val margin = if (checkEntry) marginCore else "$marginCore · $carryDetail"
    val liftMargin = if (elevator && !checkEntry && liftVerdict.diagonal) " · " + stringResource(R.string.lift_diagonally) else ""
    val objectLine = stringResource(R.string.door_object, objectName(dims), formatDimensions(dims, unit)) +
        if (dims.legsOffCm > 0f) " · " + stringResource(R.string.legs_off_note, "${if (legsTyped) "" else "≈\u00A0"}${formatNumber(dims.legsOffCm, unit)}\u00A0${unit.symbol}") else ""
    val hallLabels = HallLabels(
        width = "${formatNumber(hall.widthCm, unit)} ${unit.symbol}",
        turnWidth = "${formatNumber(hall.turnWidthCm, unit)} ${unit.symbol}",
    )
    val doorLine = if (staircase) stringResource(R.string.photo_stairs,
        "${formatNumber(stairs.widthCm, unit)} × ${formatNumber(stairs.headroomCm, unit)} ${unit.symbol}",
    ) else if (elevator) stringResource(
        R.string.photo_lift,
        "${formatNumber(lift.doorWidthCm, unit)} × ${formatNumber(lift.doorHeightCm, unit)}",
        "${formatNumber(lift.cabinWidthCm, unit)} × ${formatNumber(lift.cabinDepthCm, unit)} × ${formatNumber(lift.cabinHeightCm, unit)} ${unit.symbol}",
    ) else if (hallway) stringResource(
        R.string.photo_hall,
        "${formatNumber(hall.widthCm, unit)} → ${formatNumber(hall.turnWidthCm, unit)} ${unit.symbol}",
        "${formatNumber(hall.ceilingCm, unit)} ${unit.symbol}",
    ) else if (carBoot) stringResource(
        R.string.photo_boot,
        // Show the same figures as the fields, including the recommended floor length.
        bootPhotoDimensions(unit, locale, boot.openingWidthCm, boot.openingHeightCm),
        bootPhotoDimensions(unit, locale, shownBoot.lengthCm, shownBoot.widthCm, shownBoot.heightCm) + " ${unit.symbol}",
    ) else stringResource(
        R.string.photo_door, "${formatNumber(door.widthCm, unit)} × ${formatNumber(door.heightCm, unit)} ${unit.symbol}",
    )
    val exampleTitle = if (example && missingField == null) stringResource(
        R.string.result_example, if (carBoot) stringResource(R.string.space_boot) + " · " + doorLine else doorLine,
    ) else null
    val signature = stringResource(R.string.photo_signature)
    // The link opens the same check for whoever receives it, in the app or on its page.
    val shareSpace = space
    val shareCheck = when (shareSpace) {
        1 -> SharedCheck(dims, Space.BOOT, boot = boot, unit = unit, bootPresetId = selectedCar?.id)
        4 -> SharedCheck(dims, Space.STAIRS, stairs = stairs, unit = unit)
        3 -> SharedCheck(dims, Space.LIFT, lift = lift, unit = unit)
        2 -> SharedCheck(dims, Space.HALL, hall = hall, unit = unit)
        else -> SharedCheck(dims, Space.DOOR, door = door, unit = unit)
    }
    val currentShareCheck by rememberUpdatedState(shareCheck)
    val currentFieldsValid by rememberUpdatedState(fieldsValid && !incomplete)
    // The picture must still show the check whose answer and link were frozen at the click.
    // takePhoto rethrows cancellation and releases its busy state in finally.
    LaunchedEffect(shareCheck, fieldsValid, example, windowSize) { shot?.cancel() }
    val chooser = stringResource(if (carBoot) R.string.boot_share_chooser else R.string.share_chooser)
    val selectedBootPreset = BootPreset.byId(shareCheck.bootPresetId)
    val bootProvenance = selectedCar?.takeIf { it.preset == null || it.yours.isNotEmpty() }?.let { car ->
        car.shareProvenance(stringResource(R.string.boot_estimated), stringResource(R.string.boot_yours))
    }
        ?: stringResource(selectedBootPreset?.provenanceLabel() ?: R.string.boot_share_measurements)
    val cardCaveat = stringResource(R.string.boot_share_caveat)

    Box(Modifier.fillMaxSize()) {
        // The recorder takes the surface aspect ratio. On a wide window give the film a
        // centred portrait surface so the resulting card stays readable on a phone.
        val filmWidth = portraitFilmWidth(windowSize.width, windowSize.height)
        val portraitFilm = sidePane && filmBeat != null
        val sceneModifier = (when {
            portraitFilm -> Modifier.align(Alignment.TopCenter).width(with(density) { filmWidth.toDp() }).fillMaxHeight()
            sidePane -> Modifier.fillMaxSize()
            else -> sheet.sceneModifier.fillMaxSize()
        }).testTag("answer_scene")
        val filmScale = (if (portraitFilm) filmWidth else minOf(windowSize.width, windowSize.height)) / FILM_CARD_WIDTH.toFloat()
        // The film of a "yes, without its legs" starts with the "no" it answers.
        val onItsLegs = savedByLegs && filmBeat != null && filmBeat != FilmBeat.THROUGH
        val scenePadding = PaddingValues(
            top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding() + 68.dp,
            end = if (filmBeat != null) 0.dp else coveredWidth,
            bottom = if (filmBeat != null) with(density) { ((FILM_CARD_HEIGHT + FILM_CARD_BOTTOM + 40) * filmScale).toDp() }
            else if (sidePane) 80.dp else (with(density) { sheet.restingHeight.toDp() } - 28.dp).coerceAtLeast(0.dp),
        )
        // Keep the stage bounds in previews and layout tests without starting a Filament surface.
        if (LocalInspectionMode.current) Spacer(sceneModifier)
        else if (staircase) StairsScene(
            dims = dims, stairs = stairs, verdict = stairsVerdict.forScene(fieldsValid), unit = unit,
            accent = FurnitureFabric, palette = if (dark) RoomPalette.FitNight else RoomPalette.FitDay,
            modifier = sceneModifier, contentPadding = scenePadding,
        ) else if (elevator) LiftScene(
            dims = dims, lift = lift, verdict = liftVerdict.forScene(fieldsValid),
            accent = FurnitureFabric, palette = if (dark) RoomPalette.FitNight else RoomPalette.FitDay,
            modifier = sceneModifier, contentPadding = scenePadding,
        ) else if (hallway) HallScene(
            dims = dims, hall = hall, verdict = hallVerdict.forScene(fieldsValid), labels = hallLabels,
            accent = planObject, palette = if (dark) RoomPalette.FitNight else RoomPalette.FitDay,
            // The plan is a Canvas, so it has no SceneView gesture listener.
            modifier = sceneModifier.pointerInput(finishEditing) { detectTapGestures { finishEditing() } },
            contentPadding = scenePadding,
        ) else if (carBoot) BootScene(
            dims = dims, boot = shownBoot, verdict = bootSceneVerdict, carId = selectedCar?.id,
            onVerdictFrame = { bootVerdictRendered = it },
            accent = FurnitureFabric, palette = if (dark) RoomPalette.FitNight else RoomPalette.FitDay,
            modifier = sceneModifier, contentPadding = scenePadding,
        ) else DoorScene(
            dims = if (onItsLegs) whole else dims, door = door, estimated = estimated,
            verdict = (if (onItsLegs) checkDoor(whole, door) else verdict).forScene(fieldsValid), unit = unit,
            accent = FurnitureFabric,
            palette = if (dark) RoomPalette.FitNight else RoomPalette.FitDay,
            modifier = sceneModifier,
            contentPadding = scenePadding,
            hold = holding, prepared = preparedDoor,
            film = filmBeat, surfaceMirrorer = recorder.surfaceMirrorer.takeIf { canFilm },
        )
        SceneIconButton(
            onClick = onBack,
            icon = Icons.AutoMirrored.Outlined.ArrowBack,
            label = stringResource(R.string.action_back),
            modifier = Modifier.statusBarsPadding().padding(12.dp),
        )
        val share: () -> Unit = share@{
            if (!currentFieldsValid) return@share
            val activity = context as? Activity ?: return@share
            if (shot?.isActive == true) return@share // one picture at a time, saving included
            // Back can hide the IME without ending the text input session. End it before
            // capture so the chooser cannot restore that session when our window returns.
            finishEditing()
            photoFailure = null
            filmFailed = false
            val clickedCheck = shareCheck
            val clickedSheetPx = sheet.restingHeight
            val clickedCoveredPx = with(density) { layout.coveredWidth.dp.roundToPx() }
            val clickedSidePane = sidePane
            val clickedExample = usesExample()
            val link = clickedCheck.link(exampleSpace = clickedExample)
            // Read mutable fields again at suspension boundaries, even before recomposition.
            fun requireSameCheck() {
                // Space editors are mutable state and may change before recomposition updates
                // currentShareCheck. Freeze neither their live fields nor the selected space.
                val live = when (space) {
                    1 -> currentShareCheck.copy(space = Space.BOOT, boot = boot)
                    2 -> currentShareCheck.copy(space = Space.HALL, hall = hall)
                    3 -> currentShareCheck.copy(space = Space.LIFT, lift = lift)
                    4 -> currentShareCheck.copy(space = Space.STAIRS, stairs = stairs)
                    else -> currentShareCheck.copy(space = Space.DOOR)
                }
                val unchanged = isShareCurrent(clickedCheck, currentShareCheck, live, currentFieldsValid)
                if (!unchanged || usesExample() != clickedExample) throw CancellationException("The shared check changed")
            }
            shot = scope.launch {
                requireSameCheck()
                val result = if (carBoot) takePhoto(
                    setBusy = {},
                    capture = { PhotoResult.Success(Unit) },
                    save = {
                        saveBootShareCard(context, cardText, verdict.fits, cautious,
                            // The card already gives the clearance in its title or subtitle.
                            listOf(objectLine, doorLine, "$bootDetail · $carryDetail", bootProvenance, cardCaveat))
                    },
                ) else takePhoto(
                    setBusy = { holding = it },
                    capture = {
                        if (hallway) PhotoResult.Success(
                            // Drawn, not read back from the screen: the plan is not a 3D scene.
                            hallPicture(
                                clickedCheck.dims, clickedCheck.hall!!, hallVerdict, hallLabels, planObject,
                                if (dark) RoomPalette.FitNight else RoomPalette.FitDay, measurer, density,
                                // Drawn to the card's picture frame, so nothing of the plan is cut.
                                width = CARD_WIDTH, height = CARD_SCENE_HEIGHT,
                            ).asAndroidBitmap(),
                        ) else {
                            // Hold the object on the answer and let the scene draw it before reading it back.
                            delay(if (clickedSidePane) 350 else 250)
                            requireSameCheck()
                            captureScene(activity)
                        }
                    },
                    save = { bitmap ->
                        val color = WifPalette.Dark.let {
                            if (checkEntry) it.warning else it.verdictColor(verdict.fits, cautious)
                        }.toArgb()
                        // The card: the answer, then the margin in large (with how it is carried
                        // through a door; the picture shows how it lies elsewhere), then the sizes.
                        savePhoto(
                            context, bitmap, answer, if (elevator) margin + liftMargin else if (clickedCheck.space != Space.DOOR) marginCore else margin, listOf(objectLine, doorLine),
                            signature, color,
                            // Neither yes nor no: no mark, the headline says what to check.
                            verdict = when {
                                checkEntry -> null
                                !verdict.fits -> CardVerdict.NO
                                cautious -> CardVerdict.TIGHT
                                else -> CardVerdict.FITS
                            },
                            // The boot floats on the screen's wall colour; the door scene is opaque.
                            background = if (carBoot) bootBackground else null,
                            // The scene shows above the sheet: the rest is behind it. The hallway
                            // plan is drawn for the card, whole.
                            crop = if (hallway) null else scenePhotoCrop(
                                bitmap.width, bitmap.height,
                                end = if (clickedSidePane) clickedCoveredPx else 0,
                                bottom = if (clickedSidePane) 0 else clickedSheetPx - with(density) { 28.dp.roundToPx() },
                                rtl = direction == LayoutDirection.Rtl,
                            ),
                        )
                    },
                )
                requireSameCheck()
                when (result) {
                    is PhotoResult.Success -> sharePhoto(
                        context, result.value, chooser,
                        if (carBoot) "${cardText.caption(bootDetail)}\n$objectLine · $doorLine\n$bootProvenance\n$cardCaveat\n$link"
                        else "$answer · $margin$liftMargin\n$objectLine · $doorLine\n$link",
                    )
                    is PhotoResult.Failure -> photoFailure = result.reason
                }
            }
        }
        val tones = StudioTheme.colors
        val filmColors = { v: CardVerdict ->
            val (badge, onBadge) = when (v) {
                CardVerdict.NO -> tones.error.copy(alpha = 0.12f) to tones.error
                CardVerdict.TIGHT -> tones.estContainer to tones.onEstContainer
                CardVerdict.FITS -> tones.okContainer to tones.onOkContainer
            }
            FilmCardColors(
                surface = tones.surface.toArgb(), outline = tones.borderSubtle.toArgb(), text = tones.text.toArgb(), muted = tones.textSecondary.toArgb(),
                verdict = tones.verdictColor(v != CardVerdict.NO, v == CardVerdict.TIGHT).toArgb(), badge = badge.toArgb(), onBadge = onBadge.toArgb(),
            )
        }
        val blockedCard = if (savedByLegs && space == 0) checkDoor(whole, door).let {
            FilmCard(
                CardVerdict.NO, stringResource(R.string.door_no),
                stringResource(it.limit.overLabel(), formatMargin(it.marginCm, unit)), stringResource(it.carry.label()),
                listOf(stringResource(R.string.door_object, objectName(whole), formatDimensions(whole, unit)), doorLine), signature,
            )
        } else null
        val throughCard = FilmCard(
            if (cautious) CardVerdict.TIGHT else CardVerdict.FITS, answer, marginCore, carryDetail,
            listOf(objectLine, doorLine), signature,
        )
        val shareFilm: () -> Unit = film@{
            if (!currentFieldsValid || shot?.isActive == true) return@film
            finishEditing()
            photoFailure = null
            filmFailed = false
            val link = shareCheck.link(exampleSpace = usesExample())
            val text = "$answer · $margin\n$objectLine · $doorLine\n$link"
            shot = scope.launch {
                val result = try {
                    val beats = withContext(Dispatchers.Default) {
                        listOfNotNull(blockedCard?.let { FilmBeat.BLOCKED to it }, FilmBeat.THROUGH to throughCard)
                            .map { (beat, card) -> beat to filmCardPicture(context, card, filmColors(card.verdict)) }
                    }
                    filmCard = beats.first().second
                    filmBeat = FilmBeat.WAIT
                    delay(FilmBeat.WAIT.millis)
                    recorder.film(context, beats) { beat ->
                        filmCard = beats.first { it.first == beat }.second
                        filmBeat = beat
                        delay(beat.millis)
                    }
                } finally {
                    filmBeat = null
                    filmCard = null
                }
                when (result) {
                    is PhotoResult.Success -> sharePhoto(context, result.value, chooser, text)
                    is PhotoResult.Failure -> { filmFailed = true; photoFailure = result.reason }
                }
            }
        }
        if (!sidePane && showVerdict && !incomplete && filmBeat == null) SceneIconButton(
            onClick = share,
            enabled = fieldsValid,
            icon = Icons.Outlined.Share,
            label = stringResource(R.string.door_share),
            modifier = Modifier.align(Alignment.TopEnd).statusBarsPadding().padding(12.dp),
        )

        var shownFailure by remember { mutableStateOf(PhotoFailure.COPY_FAILED) }
        photoFailure?.let { shownFailure = it }
        AnimatedVisibility(
            photoFailure != null,
            enter = fadeIn() + slideInVertically { it / 3 },
            exit = fadeOut(),
            // Just above the sheet, over the scene.
            modifier = if (sidePane) Modifier.align(Alignment.BottomStart).padding(end = layout.coveredWidth.dp, bottom = 88.dp)
            else sheet.aboveSheet.align(Alignment.BottomCenter).padding(bottom = with(density) { sheet.restingHeight.toDp() }),
        ) {
            PhotoFailedCard(
                reason = shownFailure,
                onRetry = if (filmFailed) shareFilm else share,
                onDismiss = { photoFailure = null },
                retryEnabled = fieldsValid,
            )
        }

        val passageTabs: @Composable () -> Unit = {
            // Five passages share the width, each label shrinking to fit its segment (Kofferraum,
            // Ascenseur at 360 dp). Only large accessibility text scrolls, the chosen one kept in view:
            // the stairs, fifth, were off screen in French.
            val scrollTabs = sidePane || density.fontScale > 1f
            val tabScroll = rememberScrollState()
            val passages = listOf(Space.DOOR, Space.BOOT, Space.HALL, Space.LIFT, Space.STAIRS)
            val labels = passages.map { stringResource(it.label()) }
            val labelStyle = MaterialTheme.typography.labelMedium
            val naturalWidth = if (sidePane) with(density) {
                labels.sumOf { measurer.measure(it, style = labelStyle, maxLines = 1).size.width }.toDp()
            } + (if (tabIcons) 220.dp else 100.dp) else 0.dp
            LaunchedEffect(space, scrollTabs, tabScroll.maxValue) {
                if (scrollTabs) tabScroll.animateScrollTo(tabScroll.maxValue * space / 4)
            }
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().testTag("answer_tabs").then(if (scrollTabs) Modifier.horizontalScroll(tabScroll) else Modifier)
                .then(if (sidePane) Modifier.width(maxOf(wideTabs, naturalWidth)) else Modifier)
                .padding(horizontal = 8.dp).padding(bottom = if (sidePane) 4.dp else 12.dp)) {
                passages.forEachIndexed { i, passage ->
                    val label = labels[i]
                    SegmentedButton(
                        selected = space == i,
                        onClick = {
                            dismissFactoryRestoreSnackbar()
                            space = i
                            spacePrefs.stairsSelected = i == 4
                            spacePrefs.liftSelected = i == 3
                            spacePrefs.carBoot = i == 1
                            spacePrefs.hallway = i == 2
                            photoFailure = null
                        },
                        shape = SegmentedButtonDefaults.itemShape(i, 5),
                        colors = studioSegmentedColors(),
                        border = studioSegmentedBorder(selected = space == i),
                        icon = { if (sidePane && tabIcons) Icon(passage.icon(), null, Modifier.size(18.dp)) },
                        contentPadding = PaddingValues(horizontal = 8.dp),
                        modifier = if (sidePane) Modifier.heightIn(min = 48.dp) else Modifier,
                        label = {
                            val style = MaterialTheme.typography.labelMedium
                            Text(label, maxLines = 1, softWrap = false, style = style,
                                autoSize = TextAutoSize.StepBased(minFontSize = 9.sp, maxFontSize = style.fontSize))
                        },
                    )
                }
            }
        }
        if (sidePane && filmBeat == null) {
            Box(Modifier.align(Alignment.BottomStart).padding(end = layout.coveredWidth.dp)
                .fillMaxWidth().navigationBarsPadding().padding(bottom = layout.margin.dp),
                contentAlignment = Alignment.Center) {
                StudioSheet(shape = StudioTokens.Shape.Pill, modifier = Modifier.width(wideTabs)) {
                    passageTabs()
                }
            }
        }

        StudioSheet(
            // Even when the IME lifts the capped sheet, keep the scene buttons clear.
            modifier = (if (sidePane) Modifier.align(Alignment.CenterEnd).floatingSheet(layout)
                else Modifier.align(Alignment.BottomCenter).statusBarsPadding().padding(top = 72.dp).formWidth().fillMaxWidth())
                // Out of sight during the film, for TalkBack too: nothing may change the check being filmed.
                .graphicsLayer { alpha = if (filmBeat == null) 1f else 0f }
                .then(if (filmBeat == null) Modifier else Modifier.clearAndSetSemantics { })
                .testTag("answer_sheet"),
            shape = if (sidePane) RoundedCornerShape(layout.radius.dp) else StudioTokens.Shape.top(),
        ) {
            val availableHeight = with(density) { (windowSize.height - ime.getBottom(density)).toDp() }
            // In a low window, or with the keyboard up, a pinned answer would leave no room to scroll.
            val pinHeader = sidePane && availableHeight >= 480.dp && density.fontScale <= 1.3f
            val form = if (sidePane) {
                val inset = if (dialogIme && !(windowFocused && fieldFocus)) WindowInsets(0, 0, 0, 0) else ime
                Modifier.fillMaxHeight().windowInsetsPadding(inset).then(
                    if (pinHeader) Modifier else Modifier.verticalScroll(sheetScroll),
                )
            } else sheet.formModifier(
                scroll = sheetScroll,
                ime = if (dialogIme && !(windowFocused && fieldFocus)) WindowInsets(0, 0, 0, 0) else ime,
            )
            val verdictEdges = remember { VerdictEdges() }
            val openingTarget = remember { BringIntoViewRequester() }
            var pickedCar by remember(space) { mutableStateOf<BootCar?>(null) }
            var pendingCarName by remember(space, bootFieldsRevision) { mutableStateOf<String?>(null) }
            val currentPick = pickedCar
            val pickedName = currentPick?.displayName()
            // Only a pick moves the sheet. Include the car even if the answer is unchanged.
            LaunchedEffect(currentPick, windowFocused) {
                if (pickedName == null || currentPick == null || !windowFocused) return@LaunchedEffect
                // A pick is consumed once, even if focus is lost mid-scroll: regaining focus must not
                // scroll again or announce a stale car. A newer pick is never cleared by an older one.
                try {
                    // A preset loads its example and a reserve line can appear once the answer
                    // settles: reveal the verdict where the settled sheet puts it.
                    val reveal = launch { if (!pinHeader) sheetScroll.revealSettledVerdict(verdictEdges) }
                    // The person's drag or fling ends the reveal at once, even while it waits.
                    // Still let the pick reach the announcer.
                    val gesture = launch(start = CoroutineStart.UNDISPATCHED) {
                        sheetScroll.interactionSource.interactions.first { it is DragInteraction.Start }
                        reveal.cancel()
                    }
                    reveal.join()
                    gesture.cancel()
                    pendingCarName = pickedName
                } finally {
                    if (pickedCar == currentPick) pickedCar = null
                }
            }
            val verdictMargin = if (missingField == null) margin + liftMargin else null
            val legsHint = legsWithRoom?.let {
                stringResource(R.string.legs_question) + " " + stringResource(R.string.legs_offer, "${formatNumber(it, unit)} ${unit.symbol}")
            }
            // Never announce the old answer while the 3D surface waits for its neutral frame.
            val verdictText = if (fieldsValid && pickedName == null) {
                listOfNotNull(exampleTitle, answer, verdictMargin, legsHint).joinToString(". ")
            } else null
            // The merged verdict is the only swipe stop. Announce from the host view so
            // editing below the fold still works when Compose clips the verdict's bounds.
            val view = LocalView.current
            // A pick forces one announcement. Its prefix is never part of the verdict comparison.
            var lastSpokenVerdict by remember(space) { mutableStateOf<String?>(null) }
            LaunchedEffect(view, space, verdictText, pendingCarName, windowFocused) {
                if (!windowFocused) {
                    // Leaving the window drops the car prefix of an unspoken pick. The current verdict,
                    // never said yet, is still announced once focus returns.
                    pendingCarName = null
                    return@LaunchedEffect
                }
                if (pendingCarName == null && verdictText == lastSpokenVerdict) return@LaunchedEffect
                delay(450)
                // A brief gap while typing cancels this reset when the verdict returns.
                if (verdictText == null) {
                    lastSpokenVerdict = null
                    return@LaunchedEffect
                }
                // Window focus can change before Compose applies the next frame.
                if (!view.hasWindowFocus()) return@LaunchedEffect
                val announcement = pendingCarName?.let { "$it. $verdictText" } ?: verdictText
                @Suppress("DEPRECATION")
                view.announceForAccessibility(announcement)
                lastSpokenVerdict = verdictText
                pendingCarName = null
            }
            val verdictModifier = Modifier.semantics(mergeDescendants = true) {}
            Column(form.then(if (sidePane) Modifier else Modifier.padding(bottom = 16.dp)).then(verdictEdges.content)) {
                if (!sidePane) {
                    SheetHandle()
                    Spacer(Modifier.height(10.dp))
                    passageTabs()
                }
                Column(Modifier.padding(horizontal = if (sidePane) 16.dp else 24.dp).padding(top = if (sidePane) 12.dp else 0.dp)) {
                    if (sidePane) Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(objectLine, style = MaterialTheme.typography.bodyMedium,
                            color = scheme.onSurfaceVariant, modifier = Modifier.weight(1f))
                        if (showVerdict && !incomplete && filmBeat == null) SceneIconButton(
                            onClick = share, enabled = fieldsValid, icon = Icons.Outlined.Share,
                            label = stringResource(R.string.door_share),
                        )
                    } else Text(objectLine, style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant)
                    if (carBoot) TextAction(
                        text = stringResource(R.string.boot_change_object), onClick = onEditObject,
                        // Keep the curve inside the vertical padding, clear of every line of text.
                        shape = RoundedCornerShape(8.dp),
                    )
                    Spacer(Modifier.height(8.dp))
                    if (!showVerdict) {
                        Text(
                            stringResource(when (space) { 4 -> R.string.stairs_enter; 3 -> R.string.lift_enter; 1 -> R.string.boot_enter; 2 -> R.string.hall_enter; else -> R.string.door_enter }),
                            style = MaterialTheme.typography.headlineSmall,
                        )
                        Spacer(Modifier.height(4.dp))
                    } else if (exampleTitle != null) {
                        Text(exampleTitle, modifier = verdictEdges.top, style = MaterialTheme.typography.titleMedium, color = scheme.onSurfaceVariant)
                        Text(answer, modifier = verdictModifier.testTag("answer_verdict"), style = MaterialTheme.typography.bodyLarge, color = scheme.onSurfaceVariant)
                        Spacer(Modifier.height(4.dp))
                        verdictMargin?.let { Text(it, style = MaterialTheme.typography.bodyLarge) }
                        Text(stringResource(R.string.result_enter_yours), modifier = verdictEdges.bottom, style = MaterialTheme.typography.bodyMedium)
                    } else key(space) {
                        // Only animate edits within a passage. The previous answer must leave with its tab.
                        val needsCheck = checkEntry || missingField != null
                        AnimatedVerdict(
                            VerdictContent(
                                title = answer,
                                icon = if (needsCheck) Icons.Outlined.Straighten else fitVerdictIcon(verdict.fits, cautious),
                                tint = if (needsCheck) StudioTheme.colors.warning else StudioTheme.colors.verdictColor(verdict.fits, cautious),
                                margin = verdictMargin,
                                // The number stands out; how to carry it reads after. A boot's reasons are sentences.
                                badge = marginCore.takeIf { !needsCheck && !carBoot },
                                detail = carryDetail + liftMargin,
                                badgeColors = StudioTheme.colors.run {
                                    if (!verdict.fits) error.copy(alpha = 0.12f) to error
                                    else if (cautious) estContainer to onEstContainer
                                    else okContainer to onOkContainer
                                },
                            ),
                            modifier = verdictModifier.then(verdictEdges.whole).testTag("answer_verdict"),
                        )
                    }
                }
                Column(if (pinHeader) Modifier.weight(1f).verticalScroll(sheetScroll).padding(bottom = 16.dp) else Modifier) {
                    Column(Modifier.padding(horizontal = if (sidePane) 16.dp else 24.dp)) {
                        if (legsOff > 0f) LegsOffCard(
                            legsCm = legsOff,
                            rangeCm = Legs.RANGE_CM.start..minOf(Legs.RANGE_CM.endInclusive, whole.heightCm - Dimensions.MIN_CM),
                            typical = !legsTyped,
                            unit = unit,
                            onChange = { legsOff = it; legsTyped = true },
                            onPutBack = { legsOff = 0f; legsTyped = false },
                        ) else legsNeeded?.let { needed ->
                            LegsOffer(legsWithRoom ?: needed, unit, onTakeOff = {
                                finishEditing()
                                // A low object may not be able to lose the typical height.
                                val typical = Legs.typicalCm(unit)
                                legsOff = if (whole.withoutLegs(typical).legsOffCm > 0f) maxOf(needed, typical) else needed
                                legsTyped = false
                            })
                        }
                        if (canFilm && space == 0 && fieldsValid && !example && verdict.fits) StudioPrimaryButton(
                            text = stringResource(R.string.share_film),
                            onClick = shareFilm,
                            icon = Icons.Outlined.Movie,
                            modifier = Modifier.fillMaxWidth().padding(top = 12.dp).testTag("share_film"),
                        )
                        if (offerAllowed && newsOffer && legsOff == 0f) {
                            NewsOfferCard(
                                onShown = { if (!prefs.newsOffered) prefs.newsOffered = true },
                                onYes = { askNews.launch(Manifest.permission.POST_NOTIFICATIONS) },
                                onNo = { newsOffer = false },
                            )
                        }
                    }
                    Spacer(Modifier.height(16.dp))
                    Column(Modifier.onFocusChanged { fieldFocus = it.hasFocus }.focusGroup()) {
                        // Keep the search query when a pick replaces the keyed measurement drafts.
                        if (carBoot) BootPresetPicker(boot, selectedCar, unit = unit, onEnterMeasurements = {
                            scope.launch { openingTarget.bringIntoView() }
                        }, onPick = { preset ->
                            val restoreSnapshot = spacePrefs.factoryRestoreSnapshot(preset)
                            dismissFactoryRestoreSnackbar()
                            spacePrefs.chooseCar(preset)
                            refreshBoot()
                            bootFieldsRevision++
                            openingValid = true; insideValid = true; foldedLengthValid = true
                            pickedCar = preset
                            if (restoreSnapshot != null) {
                                snackbarJob = scope.launch {
                                    val result = snackbarHostState.showSnackbar(
                                        message = factoryRestoredMessage,
                                        actionLabel = undoLabel,
                                        duration = SnackbarDuration.Long,
                                    )
                                    if (result == SnackbarResult.ActionPerformed) {
                                        spacePrefs.restoreBoot(restoreSnapshot)
                                        refreshBoot()
                                        bootFieldsRevision++
                                        openingValid = true; insideValid = true; foldedLengthValid = true
                                    }
                                }
                            }
                        })
                        if (staircase) key(space) {
                            LengthFields(
                                tapeRevisions = TapeTarget.STAIRS.map { tapeRevision(TapeSet.STAIRS, it) },
                                labels = listOf(stringResource(R.string.stairs_width), stringResource(R.string.stairs_headroom)),
                                values = listOf(stairs.widthCm, stairs.headroomCm), unit = unit,
                                onChange = { i, cm ->
                                    stairs = if (i == 0) stairs.copy(widthCm = cm) else stairs.copy(headroomCm = cm)
                                    saveStairs(stairs)
                                }, modifier = Modifier.padding(horizontal = 16.dp), onValidChange = { stairsFlightValid = it },
                            )
                            LengthFields(
                                labels = listOf(stringResource(R.string.stairs_rise), stringResource(R.string.stairs_going)),
                                values = listOf(stairs.riseCm, stairs.goingCm), unit = unit,
                                ranges = listOf(Stairs.RISE_CM, Stairs.GOING_CM),
                                onChange = { i, cm ->
                                    stairs = if (i == 0) stairs.copy(riseCm = cm) else stairs.copy(goingCm = cm)
                                    saveStairs(stairs)
                                }, modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp), onValidChange = { stairsStepValid = it },
                            )
                            Row(Modifier.fillMaxWidth().padding(horizontal = 24.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text(stringResource(R.string.stairs_turn), Modifier.weight(1f))
                                Switch(checked = stairs.turn, colors = studioSwitchColors(), onCheckedChange = {
                                    stairs = stairs.copy(turn = it); saveStairs(stairs)
                                })
                            }
                            Text(stringResource(R.string.stairs_help), style = MaterialTheme.typography.bodySmall,
                                color = scheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = 24.dp))
                        } else if (elevator) key(space) {
                            val updateLift: (TapeTarget, Float) -> Unit = { target, cm ->
                                lift = lift.withTape(target, cm)
                                spacePrefs.setLiftField(target, cm)
                                missingLift = spacePrefs.missingLiftFields
                                shared?.edited(lift = lift)?.let(onSharedEdit)
                            }
                            // Headings stand clear of the fields' floating labels (UI review 02/12, Gemini and Codex).
                            Text(stringResource(R.string.lift_opening), modifier = Modifier.semantics { heading() }.padding(start = 24.dp, end = 24.dp, bottom = 6.dp), style = MaterialTheme.typography.titleSmall)
                            LengthFields(
                                accessibilityLabels = TapeTarget.LIFT.take(2).map { stringResource(it.label()) },
                                tapeRevisions = TapeTarget.LIFT.take(2).map { tapeRevision(TapeSet.LIFT, it) },
                                labels = listOf(stringResource(R.string.door_width), stringResource(R.string.door_height)),
                                values = listOf(lift.doorWidthCm, lift.doorHeightCm).mapIndexed { i, cm -> cm.takeUnless { TapeTarget.LIFT[i] in missingLift } }, unit = unit,
                                onChange = { i, cm -> updateLift(TapeTarget.LIFT[i], cm) },
                                modifier = Modifier.padding(horizontal = 16.dp), onValidChange = { openingValid = it },
                            )
                            Text(stringResource(R.string.lift_inside), modifier = Modifier.semantics { heading() }.padding(start = 24.dp, top = 12.dp, bottom = 6.dp), style = MaterialTheme.typography.titleSmall)
                            LengthFields(
                                accessibilityLabels = TapeTarget.LIFT.drop(2).map { stringResource(it.label()) },
                                tapeRevisions = TapeTarget.LIFT.drop(2).map { tapeRevision(TapeSet.LIFT, it) },
                                labels = listOf(stringResource(R.string.boot_width), stringResource(R.string.lift_depth), stringResource(R.string.boot_height)),
                                values = listOf(lift.cabinWidthCm, lift.cabinDepthCm, lift.cabinHeightCm).mapIndexed { i, cm -> cm.takeUnless { TapeTarget.LIFT[i + 2] in missingLift } }, unit = unit,
                                onChange = { i, cm -> updateLift(TapeTarget.LIFT[i + 2], cm) },
                                modifier = Modifier.padding(horizontal = 16.dp), onValidChange = { insideValid = it },
                            )
                            Text(
                                stringResource(R.string.lift_help) + if (missingLift.isNotEmpty()) " " + stringResource(R.string.lift_example_help) else "",
                                style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant,
                                modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 8.dp),
                            )
                        } else if (hallway) key(space) {
                            LengthFields(
                                tapeRevisions = TapeTarget.HALL.map { tapeRevision(TapeSet.HALL, it) },
                                labels = listOf(
                                    stringResource(R.string.hall_width), stringResource(R.string.hall_turn), stringResource(R.string.hall_ceiling),
                                ),
                                values = listOf(hall.widthCm, hall.turnWidthCm, hall.ceilingCm),
                                unit = unit,
                                onChange = { i, cm ->
                                    hall = spacePrefs.editHallField(hall, i, cm, shared, onSharedEdit)
                                },
                                modifier = Modifier.padding(horizontal = 16.dp),
                                onValidChange = { hallValid = it },
                            )
                            Text(
                                stringResource(R.string.hall_help),
                                style = MaterialTheme.typography.bodySmall,
                                color = scheme.onSurfaceVariant,
                                modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 8.dp),
                            )
                        } else if (carBoot) key(space, bootFieldsRevision) {
                            val updateBoot: (TapeTarget, Float) -> Unit = { target, cm ->
                                dismissFactoryRestoreSnackbar()
                                spacePrefs.setBootField(target, cm)
                                refreshBoot()
                            }
                            // Reserve the edited labels before typing so a field keeps its row and focus.
                            val editedLabels = if (selectedCar == null) emptyList() else {
                                val yours = stringResource(R.string.boot_yours)
                                listOf(R.string.boot_width, R.string.boot_height, R.string.boot_length).map {
                                    "${stringResource(it)} · $yours"
                                }
                            }
                            val spokenLabels = BootMeasure.entries.associateWith { selectedCar.measureLabel(it, it.target.label()) }
                            Text(stringResource(R.string.boot_opening), modifier = Modifier.semantics { heading() }.padding(start = 24.dp, end = 24.dp, bottom = 6.dp), style = MaterialTheme.typography.titleSmall)
                            LengthFields(
                                preserveCm = true,
                                alternateLabels = editedLabels.take(2),
                                accessibilityLabels = listOf(
                                    spokenLabels.getValue(BootMeasure.OPENING_WIDTH), spokenLabels.getValue(BootMeasure.OPENING_HEIGHT),
                                ),
                                tapeRevisions = TapeTarget.BOOT.take(2).map { tapeRevision(TapeSet.BOOT, it) },
                                labels = listOf(selectedCar.measureLabel(BootMeasure.OPENING_WIDTH, R.string.boot_width), selectedCar.measureLabel(BootMeasure.OPENING_HEIGHT, R.string.boot_height)),
                                values = listOf(boot.openingWidthCm, boot.openingHeightCm).mapIndexed { i, cm -> cm.takeUnless { TapeTarget.BOOT[i] in missingBoot } }, unit = unit,
                                onChange = { i, cm -> updateBoot(TapeTarget.BOOT[i], cm) },
                                modifier = Modifier.bringIntoViewRequester(openingTarget).padding(horizontal = 16.dp),
                                onValidChange = { openingValid = it },
                            )
                            Text(stringResource(R.string.boot_inside), modifier = Modifier.semantics { heading() }.padding(start = 24.dp, top = 12.dp, bottom = 6.dp), style = MaterialTheme.typography.titleSmall)
                            LengthFields(
                                preserveCm = true,
                                alternateLabels = editedLabels,
                                accessibilityLabels = listOf(
                                    spokenLabels.getValue(BootMeasure.LENGTH), spokenLabels.getValue(BootMeasure.WIDTH),
                                    spokenLabels.getValue(BootMeasure.HEIGHT),
                                ),
                                tapeRevisions = TapeTarget.BOOT.drop(2).map { tapeRevision(TapeSet.BOOT, it) },
                                labels = listOf(selectedCar.measureLabel(BootMeasure.LENGTH, R.string.boot_length), selectedCar.measureLabel(BootMeasure.WIDTH, R.string.boot_width), selectedCar.measureLabel(BootMeasure.HEIGHT, R.string.boot_height)),
                                values = listOf(boot.lengthCm, boot.widthCm, boot.heightCm).mapIndexed { i, cm -> cm.takeUnless { TapeTarget.BOOT[i + 2] in missingBoot } }, unit = unit,
                                onChange = { i, cm -> updateBoot(TapeTarget.BOOT[i + 2], cm) },
                                modifier = Modifier.padding(horizontal = 16.dp), onValidChange = { insideValid = it },
                            )
                            LengthFields(
                                preserveCm = true,
                                labels = listOf(spokenLabels.getValue(BootMeasure.SEATS_DOWN_LENGTH)),
                                accessibilityLabels = listOf(spokenLabels.getValue(BootMeasure.SEATS_DOWN_LENGTH)),
                                values = listOf(foldedLength), unit = unit,
                                ranges = listOf(foldedRange),
                                onChange = { _, cm ->
                                    dismissFactoryRestoreSnackbar()
                                    spacePrefs.setFoldedLength(cm)
                                    refreshBoot()
                                },
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                                onValidChange = { foldedLengthValid = it },
                            )
                            Text(
                                stringResource(R.string.boot_3d_help) + if (missingBoot.isNotEmpty()) " " + stringResource(R.string.boot_example_help) else "",
                                style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant,
                                modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 8.dp),
                            )
                            StudioSecondaryButton(text = stringResource(R.string.boot_example), compact = true, onClick = {
                                dismissFactoryRestoreSnackbar()
                                spacePrefs.useExampleBoot()
                                refreshBoot()
                                bootFieldsRevision++
                                openingValid = true
                                insideValid = true
                                foldedLengthValid = true
                                // A shortcut is a pick too: back to its verdict, announced with the car it loaded.
                                pickedCar = spacePrefs.selectedCar
                            }, modifier = Modifier.padding(start = 24.dp))
                        } else key(space) {
                            LengthFields(
                                tapeRevisions = TapeTarget.DOOR.map { tapeRevision(TapeSet.DOOR, it) },
                                labels = listOf(stringResource(R.string.door_width), stringResource(R.string.door_height)),
                                values = listOf(door.widthCm, door.heightCm),
                                unit = unit,
                                onChange = { i, cm -> onDoor(if (i == 0) door.copy(widthCm = cm) else door.copy(heightCm = cm)) },
                                modifier = Modifier.padding(horizontal = 16.dp),
                                onValidChange = { doorValid = it },
                            )
                            Text(
                                stringResource(R.string.door_help),
                                style = MaterialTheme.typography.bodySmall,
                                color = scheme.onSurfaceVariant,
                                modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 8.dp),
                            )
                        }
                    }
                    if (arAvailable) StudioSecondaryButton(
                        text = stringResource(when (space) {
                            1 -> R.string.boot_measure
                            2 -> R.string.hall_measure
                            4 -> R.string.stairs_measure
                            3 -> R.string.lift_measure
                            else -> R.string.door_measure
                        }),
                        onClick = {
                            dismissFactoryRestoreSnackbar()
                            onMeasure(when (space) {
                                1 -> TapeSet.BOOT
                                2 -> TapeSet.HALL
                                4 -> TapeSet.STAIRS
                                3 -> TapeSet.LIFT
                                else -> TapeSet.DOOR
                            })
                        },
                        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp).fillMaxWidth(),
                        icon = Icons.Outlined.Straighten,
                    )
                }
            }
        }
        // The film as it is being shot: what is seen here is what will be sent.
        filmCard?.let { card ->
            Box(Modifier.fillMaxSize().pointerInput(Unit) {
                awaitPointerEventScope { while (true) awaitPointerEvent().changes.forEach { it.consume() } }
            }) {
                OverMediaSurface(
                    shape = StudioTokens.Shape.Pill,
                    modifier = Modifier.align(Alignment.TopCenter).statusBarsPadding().padding(top = 16.dp)
                        .semantics { liveRegion = LiveRegionMode.Polite },
                ) {
                    Text(stringResource(R.string.share_filming), style = MaterialTheme.typography.titleSmall,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp))
                }
                Image(
                    bitmap = card.asImageBitmap(), contentDescription = null,
                    modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = with(density) { (FILM_CARD_BOTTOM * filmScale).toDp() })
                        .size(with(density) { (FILM_CARD_WIDTH * filmScale).toDp() }, with(density) { (FILM_CARD_HEIGHT * filmScale).toDp() }),
                )
            }
        }
        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 16.dp, vertical = 12.dp)
                .formWidth(),
        ) { data ->
            val c = StudioTheme.colors
            Snackbar(
                snackbarData = data,
                shape = StudioTokens.Shape.Sm,
                containerColor = c.inverseSurface,
                contentColor = c.inverseOnSurface,
                actionColor = c.inverseOnSurface,
            )
        }
    }
}

@Composable
internal fun BootPresetPicker(
    boot: Boot,
    selected: BootCar? = CarCatalogue.presets.firstOrNull { it.boot == boot }
        ?: if (CarCatalogue.isLoaded) CarCatalogue.matching(boot) else null,
    unit: LengthUnit = LengthUnit.CM,
    onEnterMeasurements: () -> Unit,
    onPick: (BootCar) -> Unit,
) {
    // Keep the caller's handler for the selected car's source actions in the boot sheet.
    val uriHandler = LocalUriHandler.current
    val onOpenSource: (String) -> Unit = { uriHandler.openUri(it) }
    var expanded by rememberSaveable { mutableStateOf(false) }
    var query by rememberSaveable { mutableStateOf("") }
    val labels = BootPreset.entries.associate { it.id to stringResource(it.label()) }
    val savedName = stringResource(R.string.boot_share_custom)
    val saved = remember(boot, selected, savedName) {
        selected ?: BootCar("saved", savedName, "", boot, emptySet(), emptyMap())
    }
    Column(Modifier.padding(horizontal = 16.dp).padding(bottom = 12.dp)) {
        FindCarEntryCard(
            title = stringResource(R.string.boot_catalogue_search),
            subtitle = stringResource(R.string.boot_find_car_subtitle),
            changeLabel = stringResource(R.string.boot_car_change),
            selectedTitle = selected?.displayName(),
            onClick = { expanded = true },
            modifier = Modifier.testTag("find_car_entry"),
        )
        if (selected == null || (selected.preset != null && selected.yours.isEmpty())) Text(
            stringResource(selected?.preset.provenanceLabel()),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 8.dp, end = 8.dp, top = 6.dp),
        )
        selected?.let { CarSources(it, onOpenSource, numbered = it.sources.size > 1) }
    }
    if (expanded) FullScreenCarSearchSheet(
        query = query,
        onQueryChange = { query = it },
        labels = labels,
        saved = saved,
        selectedId = selected?.id,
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
    saved: BootCar,
    selectedId: String?,
    unit: LengthUnit,
    onDismiss: () -> Unit,
    onEnterMeasurements: () -> Unit,
    onPick: (BootCar) -> Unit,
    safeDrawingInsets: WindowInsets = WindowInsets.safeDrawing,
) {
    val context = LocalContext.current
    val locale = context.resources.configuration.locales[0]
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
        val entryById = remember(matches) { matches.associateBy { it.id } }
        val currentRowId = remember(catalogueReady, saved, selectedId) {
            when {
                selectedId == null -> "saved"
                !catalogueReady -> selectedId
                saved.id == "saved" || saved != CarCatalogue.byId(saved.id) -> "saved"
                else -> selectedId
            }
        }
        val withoutYearQuery = remember(catalogueReady, query) {
            if (catalogueReady) CarCatalogue.withoutYear(query) else null
        }
        val horizontalSafeInsets = safeDrawingInsets.only(WindowInsetsSides.Horizontal)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(c.canvas)
                .imePadding()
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
                    StudioCarSearchField(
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
                            withoutYearLabel = withoutYearQuery?.let {
                                stringResource(R.string.boot_catalogue_without_year_short)
                            },
                            onWithoutYear = withoutYearQuery?.let { retry -> { onQueryChange(retry) } },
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
                                        message = stringResource(R.string.boot_catalogue_empty),
                                        withoutYearLabel = withoutYearQuery?.let {
                                            stringResource(R.string.boot_catalogue_without_year)
                                        },
                                        clearLabel = stringResource(R.string.boot_catalogue_clear),
                                        manualLabel = stringResource(R.string.boot_catalogue_manual),
                                        onWithoutYear = withoutYearQuery?.let { retry -> { onQueryChange(retry) } },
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
                                    val badgeLabel = when {
                                        group.generic -> "~ " + stringResource(R.string.boot_estimated)
                                        group.body != null -> stringResource(group.body.label())
                                        else -> null
                                    }
                                    val rows = group.entries.map { entry ->
                                        entry.toVehicleRowData(
                                            unit = unit,
                                            locale = locale,
                                            isCurrent = entry.id == currentRowId,
                                            generic = group.generic,
                                            presetLabels = labels,
                                        )
                                    }
                                    VehicleGroupCard(
                                        title = group.title,
                                        badgeLabel = badgeLabel,
                                        rows = rows,
                                        onPick = { id -> entryById[id]?.let(onPick) },
                                        generic = group.generic,
                                        modifier = if (group.generic) Modifier.testTag("find_car_generic_group") else Modifier,
                                    )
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
private fun BootCar.toVehicleRowData(
    unit: LengthUnit,
    locale: Locale,
    isCurrent: Boolean,
    generic: Boolean,
    presetLabels: Map<String, String>,
): VehicleRowData {
    val rowTitle: String
    val rowSubtitle: String?
    when {
        generic -> {
            rowTitle = presetLabels[preset?.id ?: id] ?: name
            rowSubtitle = if (yours.isNotEmpty()) {
                "${stringResource(R.string.boot_catalogue_reference)} · ${stringResource(R.string.boot_yours)}"
            } else {
                stringResource(R.string.boot_catalogue_reference)
            }
        }
        preset != null -> {
            val mark = if (yours.isNotEmpty()) stringResource(R.string.boot_yours) else null
            rowTitle = presetLabels[preset.id] ?: name
            rowSubtitle = mark
        }
        id == "saved" && sources.isEmpty() && make.isBlank() -> {
            rowTitle = name
            rowSubtitle = when {
                yours.isNotEmpty() -> stringResource(R.string.boot_yours)
                boot.fallback.isNotEmpty() -> stringResource(R.string.boot_unverified)
                else -> null
            }
        }
        else -> {
            rowTitle = model.ifBlank { name }
            val extra = if (yours.isNotEmpty()) stringResource(R.string.boot_yours) else null
            rowSubtitle = listOfNotNull(years.takeIf { it.isNotBlank() }, extra)
                .joinToString(" · ")
                .takeIf { it.isNotBlank() }
        }
    }
    val openingPreview = openingPreviewDimensions(unit, locale)?.let { dimsText ->
        stringResource(R.string.home_my_boot_sizes, dimsText)
    }
    val (reliabilityLabel, reliabilityTone) = when {
        generic -> stringResource(R.string.boot_catalogue_to_confirm) to ReliabilityTone.NEUTRAL
        id == "saved" && sources.isEmpty() && make.isBlank() -> null to ReliabilityTone.NEUTRAL
        else -> {
            val cov = coverage
            when {
                cov.allPublished ->
                    stringResource(R.string.boot_coverage_published, cov.published, cov.total) to ReliabilityTone.PUBLISHED
                cov.estimated > 0 && cov.missing > 0 ->
                    "~ " + stringResource(
                        R.string.boot_coverage_estimated_missing,
                        cov.published,
                        cov.total,
                        cov.estimated,
                        cov.missing,
                    ) to ReliabilityTone.ESTIMATED
                cov.estimated > 0 ->
                    "~ " + stringResource(R.string.boot_coverage_estimated, cov.published, cov.total, cov.estimated) to ReliabilityTone.ESTIMATED
                cov.missing > 0 ->
                    stringResource(R.string.boot_coverage_missing, cov.published, cov.total, cov.missing) to ReliabilityTone.NEUTRAL
                cov.published > 0 ->
                    stringResource(R.string.boot_coverage_published, cov.published, cov.total) to ReliabilityTone.NEUTRAL
                else -> null to ReliabilityTone.NEUTRAL
            }
        }
    }
    return VehicleRowData(
        id = id,
        title = rowTitle,
        subtitle = rowSubtitle,
        openingPreview = openingPreview,
        reliabilityLabel = reliabilityLabel,
        reliabilityTone = reliabilityTone,
        selected = isCurrent,
    )
}

@Composable
private fun CarSources(car: BootCar, onOpenSource: (String) -> Unit, numbered: Boolean = false) {
    car.sources.forEachIndexed { index, source ->
        TextAction(text = if (numbered) "[${index + 1}] ${source.name}" else source.name, external = true, inset = true,
            onClick = { onOpenSource(source.url) },
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("car_source:${car.id}:${source.url}"))
    }
}

private fun BootPreset?.provenanceLabel(): Int = when {
    this == null -> R.string.boot_preset_custom
    generic -> R.string.boot_preset_typical
    this == BootPreset.F150 -> R.string.boot_source_bed
    this == BootPreset.VAN_6M3 -> R.string.boot_source_van
    else -> R.string.boot_source_ridc
}

/**
 * Where the whole verdict lies in the sheet's scrolled content, from its first line to its last.
 * Read live from layout, so a reveal sees the sheet as it is once a pick has loaded an example
 * or a reserve line. Placement callbacks only: nothing here changes the layout.
 */
internal class VerdictEdges {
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

// The sheet counts as settled once neither the verdict nor the scroll range has moved for this
// long on the frame clock, the one layout runs on, over at least two frames: a frame count
// alone missed later growth.
private const val REVEAL_QUIET_MS = 150L
// An endless animation must not hold the pick: reveal where things stand by then.
private const val REVEAL_CAP_MS = 1_500L

/**
 * Waits for the sheet to settle, then scrolls only if part of the verdict is outside the viewport:
 * to its top, or just enough to show its bottom when it lies below. A verdict already wholly
 * visible stays where it is. A scroll by the person during the wait ends it with no reveal.
 */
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
        if (now != seen) {
            seen = now
            quietSince = frame
            quietFrames = 0
        } else if (++quietFrames >= 2 && frame - quietSince >= REVEAL_QUIET_MS) break
        if (frame - start >= REVEAL_CAP_MS) break
    }
    val span = seen.first ?: return
    val bottom = value + viewportSize
    if (span.first >= value && span.last <= bottom) return
    val target = if (span.first < value || span.last - span.first > viewportSize) span.first
    else span.last - viewportSize
    animateScrollTo(target.coerceIn(0, maxValue))
}

private data class VerdictContent(
    val title: String,
    val icon: ImageVector,
    val tint: Color,
    val margin: String?,
    val badge: String?,
    val detail: String,
    val badgeColors: Pair<Color, Color>,
)

@Composable
private fun AnimatedVerdict(content: VerdictContent, modifier: Modifier = Modifier) {
    // An outgoing answer keeps its own mark. Margin-only edits update in place.
    AnimatedContent(
        targetState = content,
        modifier = modifier,
        contentKey = { it.title },
        transitionSpec = { fadeIn(tween(160, delayMillis = 90)) togetherWith fadeOut(tween(90)) },
        label = "verdict",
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
                modifier = Modifier.padding(top = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
                itemVerticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(color = shown.badgeColors.first, contentColor = shown.badgeColors.second, shape = RoundedCornerShape(14.dp)) {
                    Text(shown.badge, style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp))
                }
                Text(shown.detail, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

private fun answerFor(space: Int, fits: Boolean, tight: Boolean): Int = when (space) {
    1 -> if (!fits) R.string.boot_no else if (tight) R.string.boot_tight else R.string.boot_yes
    4 -> if (!fits) R.string.stairs_no else if (tight) R.string.stairs_tight else R.string.stairs_yes
    3 -> if (!fits) R.string.lift_no else if (tight) R.string.lift_tight else R.string.lift_yes
    2 -> if (!fits) R.string.hall_no else if (tight) R.string.hall_tight else R.string.hall_yes
    else -> if (!fits) R.string.door_no else if (tight) R.string.door_tight else R.string.door_yes
}

private fun LiftLimit.label(): Int = when (this) {
    LiftLimit.ENTRY -> R.string.lift_limit_entry
    LiftLimit.DOOR_WIDTH -> R.string.lift_limit_door_width
    LiftLimit.DOOR_HEIGHT -> R.string.lift_limit_door_height
    LiftLimit.CABIN_FLOOR -> R.string.lift_limit_floor
    LiftLimit.CABIN_HEIGHT -> R.string.lift_limit_height
}

private fun HallLimit.label(): Int = when (this) {
    HallLimit.WIDTH -> R.string.hall_limit_width
    HallLimit.TURN -> R.string.hall_limit_turn
    HallLimit.CEILING -> R.string.hall_limit_ceiling
}

private fun BootLimit.label(): Int = when (this) {
    BootLimit.OPENING_WIDTH -> R.string.boot_limit_opening_width
    BootLimit.OPENING_HEIGHT -> R.string.boot_limit_opening_height
    BootLimit.LENGTH -> R.string.boot_limit_length
    BootLimit.WIDTH -> R.string.boot_limit_width
    BootLimit.HEIGHT -> R.string.boot_limit_height
}

/** "Get a note when new checks arrive?": shown once, under a first "yes". */
@Composable
internal fun NewsOfferCard(onShown: () -> Unit, onYes: () -> Unit, onNo: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        color = scheme.secondaryContainer,
        contentColor = scheme.onSecondaryContainer,
        shape = RoundedCornerShape(16.dp),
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
            Text(
                stringResource(R.string.news_offer_body),
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(start = 32.dp, top = 2.dp, end = 8.dp),
            )
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = onNo, colors = ButtonDefaults.textButtonColors(contentColor = scheme.onSurface)) { Text(stringResource(R.string.news_no)) }
                TextButton(onClick = onYes, colors = ButtonDefaults.textButtonColors(contentColor = scheme.onSurface)) { Text(stringResource(R.string.news_yes)) }
            }
        }
    }
}
