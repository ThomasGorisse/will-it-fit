package com.gorisse.thomas.willitfit.ui

import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.ime
import androidx.compose.ui.focus.onFocusChanged
import com.gorisse.thomas.willitfit.data.NewsPolicy
import androidx.compose.foundation.clickable
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import com.gorisse.thomas.willitfit.data.News
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.foundation.layout.Arrangement
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.compose.rememberLauncherForActivityResult
import android.os.Build
import android.Manifest
import android.app.Activity
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.TextButton
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material.icons.outlined.ArrowDropDown
import androidx.compose.material.icons.outlined.Straighten
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import com.gorisse.thomas.willitfit.fit.BootShareLabels
import com.gorisse.thomas.willitfit.fit.bootShareText
import com.gorisse.thomas.willitfit.capture.saveBootShareCard
import androidx.compose.runtime.key
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.gorisse.thomas.willitfit.data.Prefs
import com.gorisse.thomas.willitfit.fit.TapeTarget
import com.gorisse.thomas.willitfit.fit.withTape
import com.gorisse.thomas.willitfit.fit.TapeSet
import com.gorisse.thomas.willitfit.fit.Boot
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
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.text.rememberTextMeasurer
import com.gorisse.thomas.willitfit.scene.BootScene
import com.gorisse.thomas.willitfit.R
import com.gorisse.thomas.willitfit.capture.PhotoFailure
import com.gorisse.thomas.willitfit.capture.PhotoResult
import android.graphics.Rect
import com.gorisse.thomas.willitfit.capture.CARD_SCENE_HEIGHT
import com.gorisse.thomas.willitfit.capture.CARD_WIDTH
import com.gorisse.thomas.willitfit.capture.CardVerdict
import com.gorisse.thomas.willitfit.capture.captureScene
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
import com.gorisse.thomas.willitfit.fit.Shape
import com.gorisse.thomas.willitfit.fit.checkDoor
import com.gorisse.thomas.willitfit.fit.formatDimensions
import com.gorisse.thomas.willitfit.fit.formatMargin
import com.gorisse.thomas.willitfit.fit.formatNumber
import com.gorisse.thomas.willitfit.fit.shape
import com.gorisse.thomas.willitfit.scene.DoorModel
import com.gorisse.thomas.willitfit.scene.DoorScene
import com.gorisse.thomas.willitfit.data.PremiumFeature
import com.gorisse.thomas.willitfit.data.PremiumState
import com.gorisse.thomas.willitfit.data.canUse
import com.gorisse.thomas.willitfit.scene.RoomPalette
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Door and boot checks, with the chosen orientation shown above the measurement sheet. */
@Composable
internal fun DoorScreen(
    dims: Dimensions,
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
    premiumState: PremiumState = PremiumState.FREE,
    openedReadOnly: Boolean = false,
    shared: SharedCheck? = null,
    /** A space the shared check brought was changed here: the check as it now shows. */
    onSharedEdit: (SharedCheck) -> Unit = {},
    onRequirePremium: (PremiumFeature) -> Unit = {},
    onSegmentChanged: () -> Unit = {},
    preparedDoor: DoorModel? = null,
    returningSession: Boolean = false,
) {
    val context = LocalContext.current
    val prefs = remember(context) { Prefs(context) }
    // Keep the persisted space indices: door 0, boot 1, hallway 2, lift 3, stairs 4.
    val savedSpace = { if (spacePrefs.stairsSelected) 4 else if (spacePrefs.liftSelected) 3 else if (spacePrefs.hallway) 2 else if (spacePrefs.carBoot) 1 else 0 }
    var space by remember { mutableIntStateOf(if (!canUse(PremiumFeature.HALL, premiumState, openedReadOnly)) 0 else savedSpace()) }
    // Play confirms a subscription a moment after the screen opens: until the person picks a
    // segment, the space they were on comes back as soon as access is known.
    var spacePicked by remember { mutableStateOf(false) }
    LaunchedEffect(premiumState) {
        if (!spacePicked && space == 0 && canUse(PremiumFeature.HALL, premiumState, openedReadOnly)) space = savedSpace()
    }
    val readOnly = (openedReadOnly || space != 0) && !canUse(PremiumFeature.MY_HOME, premiumState)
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
    var boot by remember { mutableStateOf(shared?.boot ?: spacePrefs.boot) }
    var missingBoot by remember { mutableStateOf(spacePrefs.missingBootFields) }
    var bootFieldsRevision by rememberSaveable { mutableIntStateOf(0) }
    var openingValid by remember(space) { mutableStateOf(true) }
    var insideValid by remember(space) { mutableStateOf(true) }
    var foldedLengthValid by remember(space) { mutableStateOf(true) }
    val foldedLength = spacePrefs.foldedLengthForEditor
    val foldedRange = spacePrefs.foldedLengthRange
    val bootVerdict = remember(dims, boot, missingBoot) { checkCarBoot(dims, boot, missingBoot) }
    val shownBoot = boot.forVerdict(bootVerdict)
    val bootSheetMaxHeight = with(LocalDensity.current) { LocalWindowInfo.current.containerSize.height.toDp() * 0.62f }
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
    var sheetPx by remember { mutableIntStateOf(0) }
    var doorValid by remember(space) { mutableStateOf(true) }
    val fieldsValid = when {
        carBoot -> openingValid && insideValid && foldedLengthValid && (foldedLength == null || foldedLength in foldedRange) && boot.isValid && dims.isValid
        staircase -> stairsFlightValid && stairsStepValid && stairs.isValid && dims.isValid
        elevator -> openingValid && insideValid
        hallway -> hallValid
        else -> doorValid
    }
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
    var shot by remember { mutableStateOf<Job?>(null) }
    val scope = rememberCoroutineScope()
    val measurer = rememberTextMeasurer()
    val planObject = if (dark) Palette2026.PlanObjectDark else Palette2026.PlanObjectLight
    val bootBackground = (if (dark) RoomPalette.FitNight else RoomPalette.FitDay).wall.toArgb()

    val incomplete = (elevator && missingLift.isNotEmpty()) || (carBoot && missingBoot.isNotEmpty())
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
    val imeOpen = WindowInsets.ime.getBottom(density) > 0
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
    val checkEntry = elevator && !liftVerdict.fits && liftVerdict.limit == LiftLimit.ENTRY
    val answerId = when {
        missingField != null -> missingField.label()
        checkEntry -> R.string.lift_check_entry
        carBoot && bootVerdict.rearSeatsDown -> R.string.boot_yes_seats_down
        carBoot && bootVerdict.diagonal -> R.string.boot_yes_diagonal
        // Stopped by the ceiling or the straight width, not the turn: say so in the headline, which
        // said "won't make the turn" over a reason about the ceiling.
        hallway && !hallVerdict.fits && hallVerdict.limit == HallLimit.CEILING -> R.string.hall_no_ceiling
        hallway && !hallVerdict.fits && hallVerdict.limit == HallLimit.WIDTH -> R.string.hall_no_width
        else -> answerFor(space, verdict.fits, verdict.isTight)
    }
    val answer = stringResource(answerId)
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
        if (verdict.fits) stringResource(
            R.string.boot_margin_spare, formatMargin(verdict.marginCm, unit), stringResource(bootVerdict.limit.label()),
        ) else stringResource(bootVerdict.limit.overLabel(), formatMargin(verdict.marginCm, unit))
    } else stringResource(
        if (verdict.fits) R.string.door_margin_spare else verdict.limit.overLabel(),
        formatMargin(verdict.marginCm, unit),
    )
    val margin = if (checkEntry) marginCore else marginCore + " · " + stringResource(
        // In a boot the object faces the opening, in a hallway the way you walk, not a door.
        when {
            verdict.carry != Carry.UPRIGHT || space == 0 || elevator -> verdict.carry.label()
            carBoot -> R.string.carry_upright_boot
            else -> R.string.carry_upright_hall
        },
    ) + if (carBoot && bootVerdict.diagonal) " · " + stringResource(R.string.boot_diagonal_angle, formatNumber(bootVerdict.angleDeg, LengthUnit.CM)) else ""
    val liftMargin = if (elevator && !checkEntry && liftVerdict.diagonal) " · " + stringResource(R.string.lift_diagonally) else ""
    val objectLine = stringResource(R.string.door_object, objectName(dims), formatDimensions(dims, unit))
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
        // One unit for the line, at its end: the photo's caption has room for one line only.
        "${formatNumber(boot.openingWidthCm, unit)} × ${formatNumber(boot.openingHeightCm, unit)}",
        "${formatNumber(shownBoot.lengthCm, unit)} × ${formatNumber(shownBoot.widthCm, unit)} × ${formatNumber(shownBoot.heightCm, unit)} ${unit.symbol}",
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
        1 -> SharedCheck(dims, Space.BOOT, boot = boot, unit = unit)
        4 -> SharedCheck(dims, Space.STAIRS, stairs = stairs, unit = unit)
        3 -> SharedCheck(dims, Space.LIFT, lift = lift, unit = unit)
        2 -> SharedCheck(dims, Space.HALL, hall = hall, unit = unit)
        else -> SharedCheck(dims, Space.DOOR, door = door, unit = unit)
    }
    val currentShareCheck by rememberUpdatedState(shareCheck)
    val currentFieldsValid by rememberUpdatedState(fieldsValid && !incomplete)
    // The picture must still show the check whose answer and link were frozen at the click.
    // takePhoto rethrows cancellation and releases its busy state in finally.
    LaunchedEffect(shareCheck, fieldsValid, example) { shot?.cancel() }
    val chooser = stringResource(if (carBoot) R.string.boot_share_chooser else R.string.share_chooser)
    val selectedBootPreset = BootPreset.byId(shareCheck.bootPresetId)
    val bootProvenance = stringResource(selectedBootPreset.provenanceLabel())
    val cardText = bootShareText(
        stringResource(selectedBootPreset?.label() ?: R.string.boot_share_custom), bootVerdict, unit,
        BootShareLabels(
            stringResource(R.string.boot_share_fits), stringResource(R.string.boot_share_misses),
            stringResource(R.string.boot_share_diagonal), stringResource(R.string.boot_share_seats_down),
            stringResource(R.string.boot_share_seats_down_diagonal), stringResource(R.string.boot_share_spare),
            stringResource(R.string.boot_share_over), stringResource(R.string.boot_share_signature),
        ), context.resources.configuration.locales[0],
    )
    val cardCaveat = stringResource(R.string.boot_share_caveat)

    Box(Modifier.fillMaxSize().imePadding()) {
        val scenePadding = PaddingValues(
            top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding() + 68.dp,
            bottom = (with(density) { sheetPx.toDp() } - 28.dp).coerceAtLeast(0.dp),
        )
        if (staircase) StairsScene(
            dims = dims, stairs = stairs, verdict = stairsVerdict, unit = unit,
            accent = FurnitureFabric, palette = if (dark) RoomPalette.FitNight else RoomPalette.FitDay,
            modifier = Modifier.fillMaxSize(), contentPadding = scenePadding,
        ) else if (elevator) LiftScene(
            dims = dims, lift = lift, verdict = liftVerdict,
            accent = FurnitureFabric, palette = if (dark) RoomPalette.FitNight else RoomPalette.FitDay,
            modifier = Modifier.fillMaxSize(), contentPadding = scenePadding,
        ) else if (hallway) HallScene(
            dims = dims, hall = hall, verdict = hallVerdict, labels = hallLabels,
            accent = planObject, palette = if (dark) RoomPalette.FitNight else RoomPalette.FitDay,
            modifier = Modifier.fillMaxSize(), contentPadding = scenePadding,
        ) else if (carBoot) BootScene(
            dims = dims, boot = shownBoot, verdict = bootVerdict,
            accent = FurnitureFabric, palette = if (dark) RoomPalette.FitNight else RoomPalette.FitDay,
            modifier = Modifier.fillMaxSize(), contentPadding = scenePadding,
        ) else DoorScene(
            dims = dims, door = door, verdict = verdict,
            accent = FurnitureFabric,
            palette = if (dark) RoomPalette.FitNight else RoomPalette.FitDay,
            modifier = Modifier.fillMaxSize(),
            contentPadding = scenePadding,
            hold = holding, prepared = preparedDoor,
        )
        SceneIconButton(
            onClick = onBack,
            icon = Icons.AutoMirrored.Outlined.ArrowBack,
            label = stringResource(R.string.action_back),
            modifier = Modifier.statusBarsPadding().padding(12.dp),
        )
        val share: () -> Unit = share@{
            val activity = context as? Activity ?: return@share
            if (shot?.isActive == true) return@share // one picture at a time, saving included
            photoFailure = null
            val clickedCheck = shareCheck
            val clickedSheetPx = sheetPx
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
                        saveBootShareCard(context, cardText, verdict.fits, verdict.isTight,
                            listOf(objectLine, doorLine, margin, bootProvenance, cardCaveat))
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
                            delay(250)
                            requireSameCheck()
                            captureScene(activity)
                        }
                    },
                    save = { bitmap ->
                        val color = WifPalette.Dark.let {
                            if (checkEntry) it.warning else it.verdictColor(verdict.fits, verdict.isTight)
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
                                verdict.isTight -> CardVerdict.TIGHT
                                else -> CardVerdict.FITS
                            },
                            // The boot floats on the screen's wall colour; the door scene is opaque.
                            background = if (carBoot) bootBackground else null,
                            // The scene shows above the sheet: the rest is behind it. The hallway
                            // plan is drawn for the card, whole.
                            crop = if (hallway) null else Rect(0, 0, bitmap.width, (bitmap.height - clickedSheetPx + with(density) { 28.dp.roundToPx() }).coerceIn(bitmap.height / 3, bitmap.height)),
                        )
                    },
                )
                requireSameCheck()
                when (result) {
                    is PhotoResult.Success -> sharePhoto(
                        context, result.value, chooser,
                        if (carBoot) "${cardText.caption}\n$objectLine · $doorLine\n$bootProvenance\n$cardCaveat\n$link"
                        else "$answer · $margin$liftMargin\n$objectLine · $doorLine\n$link",
                    )
                    is PhotoResult.Failure -> photoFailure = result.reason
                }
            }
        }
        if (fieldsValid && !incomplete) SceneIconButton(
            onClick = share,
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
            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = with(density) { sheetPx.toDp() }),
        ) {
            PhotoFailedCard(
                reason = shownFailure,
                onRetry = share,
                onDismiss = { photoFailure = null },
                retryEnabled = fieldsValid,
            )
        }

        StudioSheet(
            // Never over the back and share buttons: with very large text the sheet stops below
            // them and scrolls.
            modifier = Modifier.align(Alignment.BottomCenter).statusBarsPadding().padding(top = 72.dp)
                .then(if (carBoot) Modifier.heightIn(max = bootSheetMaxHeight) else Modifier)
                .formWidth().fillMaxWidth().onSizeChanged { sheetPx = it.height },
        ) {
            Column(Modifier.verticalScroll(rememberScrollState()).navigationBarsPadding().padding(bottom = 16.dp)) {
                SheetHandle()
                Spacer(Modifier.height(10.dp))
                // Five passages share the width, each label shrinking to fit its segment (Kofferraum,
                // Ascenseur at 360 dp). Only large accessibility text scrolls, the chosen one kept in view:
                // the stairs, fifth, were off screen in French.
                val scrollTabs = density.fontScale > 1f
                val tabScroll = rememberScrollState()
                LaunchedEffect(space, scrollTabs, tabScroll.maxValue) {
                    if (scrollTabs) tabScroll.animateScrollTo(tabScroll.maxValue * space / 4)
                }
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().then(if (scrollTabs) Modifier.horizontalScroll(tabScroll) else Modifier).padding(horizontal = 8.dp).padding(bottom = 12.dp)) {
                    listOf(R.string.space_door, R.string.space_boot, R.string.space_hall, R.string.space_lift, R.string.space_stairs).forEachIndexed { i, label ->
                        SegmentedButton(
                            selected = space == i,
                            onClick = {
                                if (i != 0 && !canUse(spaceFeature(i), premiumState)) {
                                    onRequirePremium(spaceFeature(i))
                                    return@SegmentedButton
                                }
                                onSegmentChanged()
                                space = i; spacePicked = true
                                spacePrefs.stairsSelected = i == 4
                                spacePrefs.liftSelected = i == 3
                                spacePrefs.carBoot = i == 1
                                spacePrefs.hallway = i == 2
                                photoFailure = null
                            },
                            shape = SegmentedButtonDefaults.itemShape(i, 5),
                            colors = studioSegmentedColors(),
                            icon = { if (i != 0 && !canUse(spaceFeature(i), premiumState)) PremiumLock() },
                            contentPadding = PaddingValues(horizontal = 8.dp),
                            label = {
                                val style = MaterialTheme.typography.labelMedium
                                Text(stringResource(label), maxLines = 1, softWrap = false, style = style,
                                    autoSize = TextAutoSize.StepBased(minFontSize = 9.sp, maxFontSize = style.fontSize))
                            },
                        )
                    }
                }
                Column(Modifier.padding(horizontal = 24.dp)) {
                    Text(
                        stringResource(R.string.door_object, objectName(dims), formatDimensions(dims, unit)),
                        style = MaterialTheme.typography.bodyMedium,
                        color = scheme.onSurfaceVariant,
                    )
                    if (carBoot) TextAction(text = stringResource(R.string.boot_change_object), onClick = onEditObject)
                    Spacer(Modifier.height(8.dp))
                    if (!fieldsValid) {
                        Text(
                            stringResource(when (space) { 4 -> R.string.stairs_enter; 3 -> R.string.lift_enter; 1 -> R.string.boot_enter; 2 -> R.string.hall_enter; else -> R.string.door_enter }),
                            style = MaterialTheme.typography.headlineSmall,
                        )
                    } else if (exampleTitle != null) {
                        Text(exampleTitle, style = MaterialTheme.typography.titleMedium, color = scheme.onSurfaceVariant)
                        Text(answer, style = MaterialTheme.typography.bodyLarge, color = scheme.onSurfaceVariant)
                    } else AnimatedContent(answerId, label = "verdict") { shownAnswer ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                when {
                                    checkEntry || missingField != null -> Icons.Outlined.Straighten
                                    else -> fitVerdictIcon(verdict.fits, verdict.isTight)
                                },
                                contentDescription = null,
                                tint = if (checkEntry || missingField != null) StudioTheme.colors.warning else StudioTheme.colors.verdictColor(verdict.fits, verdict.isTight),
                                modifier = Modifier.size(32.dp),
                            )
                            Spacer(Modifier.width(12.dp))
                            Text(
                                stringResource(shownAnswer) + if (missingField != null) " ?" else "",
                                style = MaterialTheme.typography.headlineSmall,
                            )
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                    if (fieldsValid && missingField == null) Text(
                        text = margin + liftMargin,
                        style = MaterialTheme.typography.bodyLarge,
                    )
                    if (fieldsValid && exampleTitle != null && !readOnly) Text(
                        stringResource(R.string.result_enter_yours), style = MaterialTheme.typography.bodyMedium,
                    )
                    if (exampleTitle == null && space == 0 && fieldsValid && !verdict.fits && dims.shape == Shape.SOFA) {
                        Spacer(Modifier.height(4.dp))
                        Text(
                            stringResource(R.string.door_sofa_hint),
                            style = MaterialTheme.typography.bodySmall,
                            color = scheme.onSurfaceVariant,
                        )
                    }
                    if (offerAllowed && newsOffer) {
                        NewsOfferCard(
                            onShown = { if (!prefs.newsOffered) prefs.newsOffered = true },
                            onYes = { askNews.launch(Manifest.permission.POST_NOTIFICATIONS) },
                            onNo = { newsOffer = false },
                        )
                    }
                }
                Spacer(Modifier.height(16.dp))
                Column(Modifier.onFocusChanged { fieldFocus = it.hasFocus }.focusGroup()) {
                    if (staircase) key(space) {
                        LengthFields(
                            tapeRevisions = TapeTarget.STAIRS.map { tapeRevision(TapeSet.STAIRS, it) },
                            readOnly = readOnly, onReadOnlyClick = { onRequirePremium(PremiumFeature.STAIRS) },
                            labels = listOf(stringResource(R.string.stairs_width), stringResource(R.string.stairs_headroom)),
                            values = listOf(stairs.widthCm, stairs.headroomCm), unit = unit,
                            onChange = { i, cm ->
                                stairs = if (i == 0) stairs.copy(widthCm = cm) else stairs.copy(headroomCm = cm)
                                saveStairs(stairs)
                            }, modifier = Modifier.padding(horizontal = 16.dp), onValidChange = { stairsFlightValid = it },
                        )
                        LengthFields(
                            readOnly = readOnly, onReadOnlyClick = { onRequirePremium(PremiumFeature.STAIRS) },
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
                                if (readOnly) onRequirePremium(PremiumFeature.STAIRS)
                                else { stairs = stairs.copy(turn = it); saveStairs(stairs) }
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
                        Text(stringResource(R.string.lift_opening), modifier = Modifier.padding(start = 24.dp, end = 24.dp, bottom = 6.dp), style = MaterialTheme.typography.titleSmall)
                        LengthFields(
                            tapeRevisions = TapeTarget.LIFT.take(2).map { tapeRevision(TapeSet.LIFT, it) },
                            readOnly = readOnly,
                            onReadOnlyClick = { onRequirePremium(if (space == 0) PremiumFeature.MY_HOME else spaceFeature(space)) },
                            labels = listOf(stringResource(R.string.door_width), stringResource(R.string.door_height)),
                            values = listOf(lift.doorWidthCm, lift.doorHeightCm).mapIndexed { i, cm -> cm.takeUnless { TapeTarget.LIFT[i] in missingLift } }, unit = unit,
                            onChange = { i, cm -> updateLift(TapeTarget.LIFT[i], cm) },
                            modifier = Modifier.padding(horizontal = 16.dp), onValidChange = { openingValid = it },
                        )
                        Text(stringResource(R.string.lift_inside), modifier = Modifier.padding(start = 24.dp, top = 12.dp, bottom = 6.dp), style = MaterialTheme.typography.titleSmall)
                        LengthFields(
                            tapeRevisions = TapeTarget.LIFT.drop(2).map { tapeRevision(TapeSet.LIFT, it) },
                            readOnly = readOnly,
                            onReadOnlyClick = { onRequirePremium(if (space == 0) PremiumFeature.MY_HOME else spaceFeature(space)) },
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
                            readOnly = readOnly,
                            onReadOnlyClick = { onRequirePremium(if (space == 0) PremiumFeature.MY_HOME else spaceFeature(space)) },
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
                            spacePrefs.setBootField(target, cm)
                            boot = spacePrefs.boot
                            missingBoot = spacePrefs.missingBootFields
                            shared?.edited(boot = boot)?.let(onSharedEdit)
                        }
                        BootPresetPicker(boot, onPick = { preset ->
                            if (readOnly) onRequirePremium(PremiumFeature.BOOT) else {
                                spacePrefs.boot = preset.boot
                                boot = preset.boot
                                missingBoot = emptySet()
                                shared?.edited(boot = boot)?.let(onSharedEdit)
                                bootFieldsRevision++
                                openingValid = true; insideValid = true; foldedLengthValid = true
                            }
                        })
                        Text(stringResource(R.string.boot_opening), modifier = Modifier.padding(start = 24.dp, end = 24.dp, bottom = 6.dp), style = MaterialTheme.typography.titleSmall)
                        LengthFields(
                            tapeRevisions = TapeTarget.BOOT.take(2).map { tapeRevision(TapeSet.BOOT, it) },
                            readOnly = readOnly,
                            onReadOnlyClick = { onRequirePremium(if (space == 0) PremiumFeature.MY_HOME else spaceFeature(space)) },
                            labels = listOf(stringResource(R.string.boot_width), stringResource(R.string.boot_height)),
                            values = listOf(boot.openingWidthCm, boot.openingHeightCm).mapIndexed { i, cm -> cm.takeUnless { TapeTarget.BOOT[i] in missingBoot } }, unit = unit,
                            onChange = { i, cm -> updateBoot(TapeTarget.BOOT[i], cm) },
                            modifier = Modifier.padding(horizontal = 16.dp), onValidChange = { openingValid = it },
                        )
                        Text(stringResource(R.string.boot_inside), modifier = Modifier.padding(start = 24.dp, top = 12.dp, bottom = 6.dp), style = MaterialTheme.typography.titleSmall)
                        LengthFields(
                            tapeRevisions = TapeTarget.BOOT.drop(2).map { tapeRevision(TapeSet.BOOT, it) },
                            readOnly = readOnly,
                            onReadOnlyClick = { onRequirePremium(if (space == 0) PremiumFeature.MY_HOME else spaceFeature(space)) },
                            labels = listOf(stringResource(R.string.boot_length), stringResource(R.string.boot_width), stringResource(R.string.boot_height)),
                            values = listOf(boot.lengthCm, boot.widthCm, boot.heightCm).mapIndexed { i, cm -> cm.takeUnless { TapeTarget.BOOT[i + 2] in missingBoot } }, unit = unit,
                            onChange = { i, cm -> updateBoot(TapeTarget.BOOT[i + 2], cm) },
                            modifier = Modifier.padding(horizontal = 16.dp), onValidChange = { insideValid = it },
                        )
                        LengthFields(
                            readOnly = readOnly,
                            onReadOnlyClick = { onRequirePremium(PremiumFeature.BOOT) },
                            labels = listOf(stringResource(R.string.boot_length_seats_down)),
                            values = listOf(foldedLength), unit = unit,
                            ranges = listOf(foldedRange),
                            onChange = { _, cm ->
                                spacePrefs.setFoldedLength(cm)
                                boot = spacePrefs.boot
                                shared?.edited(boot = boot)?.let(onSharedEdit)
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
                            if (readOnly) { onRequirePremium(PremiumFeature.BOOT); return@StudioSecondaryButton }
                            spacePrefs.useExampleBoot()
                            boot = spacePrefs.boot
                            shared?.edited(boot = boot)?.let(onSharedEdit)
                            missingBoot = spacePrefs.missingBootFields
                            bootFieldsRevision++
                            openingValid = true
                            insideValid = true
                            foldedLengthValid = true
                        }, modifier = Modifier.padding(start = 24.dp))
                    } else key(space) {
                        LengthFields(
                            tapeRevisions = TapeTarget.DOOR.map { tapeRevision(TapeSet.DOOR, it) },
                            readOnly = readOnly,
                            onReadOnlyClick = { onRequirePremium(if (space == 0) PremiumFeature.MY_HOME else spaceFeature(space)) },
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
                        onMeasure(when (space) {
                            1 -> TapeSet.BOOT
                            2 -> TapeSet.HALL
                            4 -> TapeSet.STAIRS
                            3 -> TapeSet.LIFT
                            else -> TapeSet.DOOR
                        })
                    },
                    modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp).fillMaxWidth(),
                    icon = if (space != 0 && !canUse(spaceFeature(space), premiumState)) Icons.Outlined.Lock else Icons.Outlined.Straighten,
                )
            }
        }
    }
}

/** The dialog owns its scroll; the measurement sheet keeps its existing height and scroll state. */
@Composable
private fun BootPresetPicker(boot: Boot, onPick: (BootPreset) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }
    val preset = BootPreset.entries.firstOrNull { it.boot == boot }
    val labels = BootPreset.entries.associateWith { stringResource(it.label()) }
    Column(Modifier.padding(horizontal = 24.dp).padding(bottom = 8.dp)) {
        StudioSecondaryButton(
            text = stringResource(preset?.label() ?: R.string.boot_preset_choose),
            onClick = { query = ""; expanded = true },
            icon = Icons.Outlined.ArrowDropDown, compact = true,
        )
        if (!expanded) Text(stringResource(preset.provenanceLabel()),
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    if (expanded) AlertDialog(
        onDismissRequest = { expanded = false },
        title = { Text(stringResource(R.string.boot_preset_choose)) },
        text = {
            Column {
                OutlinedTextField(value = query, onValueChange = { query = it }, singleLine = true,
                    label = { Text(stringResource(R.string.boot_catalogue_search)) }, modifier = Modifier.fillMaxWidth())
                val matches = BootPreset.entries.filter { labels.getValue(it).contains(query.trim(), ignoreCase = true) }
                if (matches.isEmpty()) Text(stringResource(R.string.boot_catalogue_empty), Modifier.padding(vertical = 16.dp))
                if (matches.any { it.generic }) Text(stringResource(R.string.boot_preset_typical),
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                LazyColumn(Modifier.fillMaxWidth().heightIn(max = 360.dp)) {
                    items(matches, key = { it.name }) { entry ->
                        // A start-aligned row, not a TextButton: the button centres its content, so a
                        // two-line title a pixel wider than the row was shifted left and clipped (#118).
                        Column(Modifier.fillMaxWidth().heightIn(min = 48.dp).clip(RoundedCornerShape(20.dp))
                            .clickable(role = Role.Button) { expanded = false; onPick(entry) }
                            .padding(horizontal = 12.dp, vertical = 8.dp), verticalArrangement = Arrangement.Center) {
                            Text(labels.getValue(entry), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurface)
                            if (!entry.generic) Text(stringResource(entry.provenanceLabel()),
                                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = { expanded = false }) { Text(stringResource(R.string.boot_catalogue_close)) } },
    )
}

private fun BootPreset?.provenanceLabel(): Int = when {
    this == null -> R.string.boot_preset_custom
    generic -> R.string.boot_preset_typical
    this == BootPreset.F150 -> R.string.boot_source_bed
    this == BootPreset.VAN_6M3 -> R.string.boot_source_van
    else -> R.string.boot_source_ridc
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

/** Keep the old space indices in preferences while access is named by feature. */
private fun spaceFeature(index: Int): PremiumFeature = when (index) {
    1 -> PremiumFeature.BOOT
    2 -> PremiumFeature.HALL
    4 -> PremiumFeature.STAIRS
    3 -> PremiumFeature.LIFT
    else -> PremiumFeature.DOOR
}
