package com.gorisse.thomas.willitfit

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.ActivityInfo
import android.graphics.Color
import android.os.Handler
import android.os.Looper
import android.content.res.Configuration
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.util.Log
import kotlinx.coroutines.delay
import io.github.sceneview.ar.replay.LocalARSessionProbe
import io.github.sceneview.ar.replay.ARReplayProbe
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Composable
import android.widget.Toast
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.key
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.lifecycle.ViewModelProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.android.installreferrer.api.InstallReferrerClient
import com.android.installreferrer.api.InstallReferrerStateListener
import com.google.android.play.core.review.ReviewManagerFactory
import com.google.ar.core.ArCoreApk
import com.gorisse.thomas.willitfit.data.CheckEditorViewModel
import com.gorisse.thomas.willitfit.data.MovingDayReminder
import com.gorisse.thomas.willitfit.ui.OnboardingScreen
import com.gorisse.thomas.willitfit.data.News
import com.gorisse.thomas.willitfit.data.publishSizeShortcuts
import com.gorisse.thomas.willitfit.data.RecentSizes
import com.gorisse.thomas.willitfit.data.Prefs
import com.gorisse.thomas.willitfit.data.ReviewPolicy
import com.gorisse.thomas.willitfit.fit.DimensionSource
import com.gorisse.thomas.willitfit.fit.SharedCheck
import com.gorisse.thomas.willitfit.fit.Space
import com.gorisse.thomas.willitfit.fit.TapeSet
import com.gorisse.thomas.willitfit.fit.standing
import com.gorisse.thomas.willitfit.fit.withTape
import com.gorisse.thomas.willitfit.fit.dimensionsIn
import com.gorisse.thomas.willitfit.fit.formatDimensions
import com.gorisse.thomas.willitfit.fit.sizesFromText
import com.gorisse.thomas.willitfit.ui.ArScreen
import com.gorisse.thomas.willitfit.ui.DoorScreen
import com.gorisse.thomas.willitfit.ui.HomeScreen
import com.gorisse.thomas.willitfit.ui.MeasureScreen
import com.gorisse.thomas.willitfit.ui.HomeTyped
import com.gorisse.thomas.willitfit.ui.MyHomeScreen
import com.gorisse.thomas.willitfit.ui.MyHomeVerdicts
import com.gorisse.thomas.willitfit.data.MyThings
import com.gorisse.thomas.willitfit.fit.listingName
import com.gorisse.thomas.willitfit.ui.ListingSheet
import com.gorisse.thomas.willitfit.ui.ResultScreen
import com.gorisse.thomas.willitfit.ui.SettingsScreen
import com.gorisse.thomas.willitfit.ui.WillItFitTheme
import com.gorisse.thomas.willitfit.scene.rememberDoorModel
import java.io.File

/** The screens. Home is the root; the others return to where they came from. */
private enum class Route { HOME, AR, RESULT, DOOR, SETTINGS, MEASURE, MY_HOME, START, ONBOARD_OBJECT, ONBOARD_SPACES }

class MainActivity : ComponentActivity() {
    private val prefs by lazy { Prefs(applicationContext) }
    private val homeVerdicts by lazy { ViewModelProvider(this)[MyHomeVerdicts::class.java] }
    private var referrerPending by mutableStateOf(false)
    private var incomingIntents by mutableStateOf<List<IncomingIntent>>(emptyList())

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        intent.incoming()?.let { incomingIntents = incomingIntents + it }
    }

    /** A rating flow is running: going home again meanwhile does not start a second one. */
    private var reviewInFlight = false

    /** A check from Play's install referrer: it arrives a moment after the first launch. */
    private var referredCheck by mutableStateOf<SharedCheck?>(null)

    private val previousConfiguration = Configuration()
    private var arCameraOpen = false
    private var stageNight: Boolean? = null

    private fun applySystemBars() {
        // AndroidX also reruns this detector on decor view configuration changes.
        // Read the current route each time. Navigation keeps its automatic theme.
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT) {
                useLightStatusBarIcons(it.configuration.uiMode, arCameraOpen, stageNight)
            },
        )
    }

    private fun updateWindowOrientation(configuration: Configuration) {
        val orientation = if (configuration.smallestScreenWidthDp >= 600) {
            ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        } else ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        if (requestedOrientation != orientation) requestedOrientation = orientation
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        val changes = previousConfiguration.diff(newConfig)
        val folding = (previousConfiguration.smallestScreenWidthDp >= 600) !=
            (newConfig.smallestScreenWidthDp >= 600)
        previousConfiguration.setTo(newConfig)
        updateWindowOrientation(newConfig)
        // Foldables can report density and keyboard changes together with their new
        // size class. Compose must keep the active scene and editors in that transition.
        if (!folding && shouldRecreateHost(changes, arCameraOpen)) {
            recreate()
            return
        }
        // Outside AR, onCreate republishes the localized shortcuts after recreation.
        if (changes and ActivityInfo.CONFIG_LOCALE != 0) {
            publishSizeShortcuts(this, prefs)
        }
        if (changes and ActivityInfo.CONFIG_UI_MODE != 0) applySystemBars()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        applySystemBars()
        super.onCreate(savedInstanceState)
        previousConfiguration.setTo(resources.configuration)
        updateWindowOrientation(resources.configuration)
        val previouslyOpened = prefs.lastOpenAt > 0L // Read before onStart records this opening.
        val workingFile = getSharedPreferences("check_editor", MODE_PRIVATE)
        val editor = ViewModelProvider(this, viewModelFactory {
            initializer { CheckEditorViewModel(prefs, workingFile, createSavedStateHandle()) }
        })[CheckEditorViewModel::class.java]
        val installed = packageManager.getPackageInfo(packageName, 0)
        val early = prefs.isEarlyUser(installed.firstInstallTime, installed.lastUpdateTime)
        // A recreation restores the composition, never replays the activity's last intent.
        val opening = if (savedInstanceState == null) intent.incoming() else null
        incomingIntents = listOfNotNull(opening)
        if (opening !is IncomingIntent.Check && !prefs.referrerRead) {
            referrerPending = true
            readInstallReferrer(prefs)
            // A missing store never holds up the app. A late shared check still replaces welcome.
            Handler(Looper.getMainLooper()).postDelayed({ referrerPending = false }, 2_000)
        }
        publishSizeShortcuts(this, prefs)
        // Debug only: AR screens replay a recorded ARCore session instead of the camera
        // (SceneView's replay bench), so placement is tested without a phone in hand.
        val replay = replayProbe(intent)
        setContent {
            val returningSession = rememberSaveable { previouslyOpened }
            replay?.let { ReplayVerdictLog(it) }
            CompositionLocalProvider(LocalARSessionProbe provides replay) {
                WillItFitTheme(onStageNight = { night ->
                    if (stageNight != night) {
                        stageNight = night
                        applySystemBars()
                    }
                }) {
                    Surface(color = MaterialTheme.colorScheme.surface) {
                        val context = LocalContext.current
                        val arAvailable = remember {
                            runCatching { !ArCoreApk.getInstance().checkAvailability(context).isUnsupported }.getOrDefault(false)
                        }
                        var route by rememberSaveable {
                            mutableStateOf(
                                when {
                                    // The first frame already shows where the opening goes (no Home
                                    // flash before Door); openIncoming then fills it in.
                                    opening is IncomingIntent.Note && opening.destination == MovingDayReminder.OPEN_MY_HOME -> Route.MY_HOME
                                    opening is IncomingIntent.Size || (opening is IncomingIntent.Check && opening.check.space != null) ||
                                        (opening is IncomingIntent.Note && opening.destination == News.OPEN_DOOR) -> Route.DOOR
                                    opening != null -> Route.HOME
                                    !prefs.onboardingDone && !early -> Route.START
                                    else -> Route.HOME
                                },
                            )
                        }
                        // Restoring the route alone would close SceneView's session and replace
                        // its camera textures. Keep the host while either AR scene is mounted.
                        val cameraOpen = route == Route.MEASURE || route == Route.AR
                        SideEffect {
                            if (arCameraOpen != cameraOpen) {
                                arCameraOpen = cameraOpen
                                applySystemBars()
                            }
                        }
                        var doorRevision by rememberSaveable { mutableStateOf(0) }
                        var selectedPreset by rememberSaveable { mutableStateOf(prefs.dimensions.presetId) }
                        var chosenSpaces by rememberSaveable { mutableStateOf(prefs.onboardingSpaces.ifEmpty { setOf("DOOR") }.toList()) }
                        LaunchedEffect(referrerPending) {
                            if (route == Route.START && !referrerPending && referredCheck == null) {
                                prefs.onboardingDone = true
                                route = Route.ONBOARD_OBJECT
                            }
                        }
                        var photoPath by rememberSaveable { mutableStateOf<String?>(null) }
                        var recentSizes by remember { mutableStateOf(prefs.recentSizes) }
                        // A locale change in AR can switch the default unit. Prefs rounds only
                        // untouched presets to that unit and keeps typed and taped sides exact.
                        var unit by remember(LocalConfiguration.current.locales) { mutableStateOf(prefs.unit) }
                        var dims by remember(unit) { mutableStateOf(prefs.dimensions) }
                        // My home and the listing verdict share the saved list, reloaded on recreation.
                        var things by remember { mutableStateOf(prefs.myThings) }
                        val shared = editor.shared
                        val spacePrefs = editor.spacePrefs
                        // Start loading once the object is chosen. Only the door consumes this
                        // instance; the AR camera and the other scenes own their own resources.
                        val preparingDoor = route == Route.ONBOARD_SPACES ||
                            (route == Route.DOOR && !spacePrefs.carBoot && !spacePrefs.hallway &&
                                !spacePrefs.liftSelected && !spacePrefs.stairsSelected)
                        val doorModel = if (preparingDoor) rememberDoorModel(dims) else null
                        val doorFields = rememberSaveableStateHolder()
                        // The legs belong to the current personal object, even while Home or
                        // Settings is on screen. Changing the object or opening a new check resets them.
                        val legsObject = if (dims.source == DimensionSource.PRESET) dims.presetId else dims
                        val personalLegsOff = rememberSaveable(legsObject, doorRevision) { mutableFloatStateOf(0f) }
                        val personalLegsTyped = rememberSaveable(legsObject, doorRevision) { mutableStateOf(false) }
                        // A listing with its three sides is answered for the whole home at once.
                        var listingOpen by rememberSaveable { mutableStateOf(false) }
                        var listingTitle by rememberSaveable { mutableStateOf<String?>(null) }
                        fun openListing(incoming: String) {
                            // Text from anywhere: a text it cannot read finds nothing, never closes the app.
                            val found = runCatching { sizesFromText(incoming, unit) }.getOrNull()
                            val message = if (found == null) {
                                getString(R.string.text_sizes_none)
                            } else {
                                dims = found.applyTo(dims)
                                if (dims.isValid) prefs.dimensions = dims
                                if (found.count == 3 && dims.isValid) {
                                    listingTitle = runCatching { listingName(incoming) }.getOrNull(); listingOpen = true
                                    null
                                } else getString(R.string.text_sizes_found, formatDimensions(dims, unit))
                            }
                            message?.let { Toast.makeText(this@MainActivity, it, Toast.LENGTH_LONG).show() }
                        }
                        // An answer is an AR photo taken or a door verdict seen. Back home after the
                        // first one is a pause after a completed answer, whatever the verdict:
                        // Play's rating sheet is asked for then, and once more much later (ReviewPolicy).
                        var lastRoute by rememberSaveable { mutableStateOf(route) }
                        var doorVerdictSeen by rememberSaveable { mutableStateOf(false) }
                        LaunchedEffect(route) {
                            // Restoring the same route after recreation isn't a navigation event.
                            if (route == lastRoute) return@LaunchedEffect
                            // A verdict seen counts on the way back, whether to home or to My home that opened it.
                            val backFromVerdict = (route == Route.HOME || route == Route.MY_HOME) && lastRoute == Route.DOOR && doorVerdictSeen
                            if (route == Route.RESULT || backFromVerdict) {
                                prefs.answers += 1
                                recentSizes = RecentSizes.add(recentSizes, dims)
                                prefs.recentSizes = recentSizes
                                publishSizeShortcuts(this@MainActivity, prefs)
                            }
                            if (route == Route.HOME && !reviewInFlight && ReviewPolicy.shouldAsk(prefs.review, System.currentTimeMillis())) {
                                reviewInFlight = true
                                askForRating(this@MainActivity) { ran ->
                                    reviewInFlight = false
                                    // Counted only once Play's flow ran to its end, not when asked.
                                    if (ran) prefs.review = ReviewPolicy.requested(prefs.review, System.currentTimeMillis())
                                }
                            }
                            lastRoute = route
                        }
                        // News and tips, as Settings shows it: on, and let through by Android.
                        var newsOn by remember { mutableStateOf(News.allowed(this@MainActivity, prefs)) }
                        val askNotifications = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
                            // Refused before: Android no longer asks, its settings are where it comes back.
                            if (!granted) openNotificationSettings()
                            newsOn = News.allowed(this@MainActivity, prefs)
                        }
                        LifecycleResumeEffect(Unit) {
                            newsOn = News.allowed(this@MainActivity, prefs)
                            MovingDayReminder.schedule(this@MainActivity)
                            onPauseOrDispose { }
                        }
                        // Which sizes the tape fills, kept across rotation; a tape note measures the door.
                        var measureSet by rememberSaveable { mutableStateOf(TapeSet.OBJECT) }
                        var tapeRevisions by rememberSaveable { mutableStateOf(hashMapOf<String, Int>()) }
                        fun tapeRevision(set: TapeSet, target: com.gorisse.thomas.willitfit.fit.TapeTarget) =
                            tapeRevisions["$set/$target"] ?: 0
                        // A space opened from My home goes back there.
                        var doorFromMyHome by rememberSaveable { mutableStateOf(false) }
                        /** Space indices stay in Prefs so the check and tape agree. */
                        fun selectSpace(space: Space) {
                            val selected = editor.spacePrefs
                            selected.stairsSelected = space == Space.STAIRS
                            selected.liftSelected = space == Space.LIFT
                            selected.hallway = space == Space.HALL
                            selected.carBoot = space == Space.BOOT
                        }
                        /** The check for one space, with the object in it. */
                        fun openSpaceCheck(space: Space) {
                            selectSpace(space); doorRevision++
                            doorVerdictSeen = false; route = Route.DOOR
                        }
                        /** One of the home's spaces (0 door, 1 boot, 2 hall, 3 lift, 4 stairs), with the object in it. */
                        fun openSpace(space: Int, fromMyHome: Boolean) {
                            prefs.stairsSelected = space == 4
                            prefs.liftSelected = space == 3; prefs.carBoot = space == 1; prefs.hallway = space == 2
                            doorVerdictSeen = false; doorFromMyHome = fromMyHome; route = Route.DOOR
                        }
                        /** Closing or skipping welcome always gives the door answer first. */
                        fun finishWelcome() {
                            prefs.onboardingDone = true
                            selectSpace(Space.DOOR)
                            doorFromMyHome = false; doorRevision++
                            route = Route.DOOR
                        }
                        fun openCheck(check: SharedCheck) {
                            prefs.onboardingDone = true
                            listingOpen = false
                            editor.open(check)
                            dims = check.dims.standing()
                            doorFromMyHome = false; doorVerdictSeen = false; doorRevision++
                            route = if (check.space != null) Route.DOOR else Route.HOME
                            Toast.makeText(this@MainActivity, R.string.link_opened, Toast.LENGTH_LONG).show()
                        }
                        fun openIncoming(opening: IncomingIntent) {
                            prefs.onboardingDone = true
                            listingOpen = false
                            doorFromMyHome = false; doorVerdictSeen = false
                            when (opening) {
                                is IncomingIntent.Check -> openCheck(opening.check)
                                is IncomingIntent.Listing -> {
                                    editor.close()
                                    route = Route.HOME
                                    openListing(opening.text)
                                }
                                is IncomingIntent.Size -> {
                                    editor.close()
                                    dims = opening.dimensions; prefs.dimensions = dims
                                    opening.shortcutId?.let { ShortcutManagerCompat.reportShortcutUsed(this@MainActivity, it) }
                                    doorRevision++; route = Route.DOOR
                                }
                                is IncomingIntent.Note -> {
                                    editor.close()
                                    route = Route.HOME
                                    val space = when (opening.destination) {
                                        News.OPEN_DOOR -> Space.DOOR
                                        News.OPEN_HALL -> Space.HALL
                                        News.OPEN_BOOT -> Space.BOOT
                                        News.OPEN_STAIRS -> Space.STAIRS
                                        News.OPEN_LIFT -> Space.LIFT
                                        else -> null
                                    }
                                    when {
                                        opening.destination == MovingDayReminder.OPEN_MY_HOME ||
                                            opening.destination == News.OPEN_MY_HOME -> route = Route.MY_HOME
                                        opening.destination == News.OPEN_TAPE -> {
                                            selectSpace(Space.DOOR); measureSet = TapeSet.DOOR
                                            if (arAvailable) route = Route.MEASURE
                                        }
                                        space != null -> openSpaceCheck(space)
                                    }
                                }
                            }
                        }
                        LaunchedEffect(incomingIntents) {
                            val pending = incomingIntents
                            incomingIntents = emptyList()
                            pending.forEach { openIncoming(it) }
                        }
                        // A delayed install referrer keeps its original welcome-only policy.
                        LaunchedEffect(referredCheck) {
                            val check = referredCheck ?: return@LaunchedEffect
                            referredCheck = null
                            if (route in setOf(Route.HOME, Route.START, Route.ONBOARD_OBJECT, Route.ONBOARD_SPACES)) openCheck(check)
                        }
                        LaunchedEffect(route) {
                            if (editor.shared != null && route != Route.DOOR && route != Route.MEASURE) {
                                editor.close()
                            }
                            if (route != Route.DOOR && route != Route.MEASURE) doorFields.removeState(doorRevision)
                        }
                        BackHandler(enabled = route != Route.HOME) {
                            if (route == Route.ONBOARD_OBJECT || route == Route.ONBOARD_SPACES || route == Route.START) {
                                if (route == Route.ONBOARD_SPACES) route = Route.ONBOARD_OBJECT else finishWelcome()
                                return@BackHandler
                            }
                            route = when {
                                route == Route.RESULT -> Route.AR
                                route == Route.MEASURE && measureSet != TapeSet.OBJECT -> Route.DOOR
                                route == Route.DOOR && doorFromMyHome -> Route.MY_HOME
                                else -> Route.HOME
                            }
                        }
                        if (listingOpen && route == Route.HOME) ListingSheet(
                            name = listingTitle, dims = dims, unit = unit, things = things,
                            canKeep = { MyThings.keep(things, it, dims) != null },
                            home = prefs.savedHome(),
                            typed = HomeTyped(prefs.doorTyped, prefs.hallTyped, prefs.hasBootMeasurements, prefs.stairsTyped),
                            onSee = { space ->
                                listingOpen = false
                                openSpace(when (space) { Space.BOOT -> 1; Space.HALL -> 2; Space.LIFT -> 3; Space.STAIRS -> 4; Space.DOOR -> 0 }, fromMyHome = false)
                            },
                            onKeep = { name ->
                                MyThings.keep(things, name, dims)?.let { things = it; prefs.myThings = it }
                            },
                            onDismiss = { listingOpen = false },
                        )
                        // No cross-fade: two scenes (or a scene and the AR camera) never run at once.
                        when (route) {
                            Route.START -> Unit
                            Route.ONBOARD_OBJECT, Route.ONBOARD_SPACES -> OnboardingScreen(
                                step = if (route == Route.ONBOARD_OBJECT) 1 else 2,
                                selectedPreset = selectedPreset, spaces = chosenSpaces.toSet(),
                                onPreset = { preset ->
                                    selectedPreset = preset?.id
                                    dims = preset?.dimensionsIn(unit) ?: dims.copy(source = DimensionSource.TYPED, presetId = null)
                                    prefs.dimensions = dims
                                },
                                onSpaces = { chosenSpaces = it.toList(); prefs.onboardingSpaces = it },
                                onNext = {
                                    if (route == Route.ONBOARD_OBJECT) route = Route.ONBOARD_SPACES else {
                                        prefs.onboardingDone = true
                                        val space = chosenSpaces.firstNotNullOfOrNull { name ->
                                            Space.entries.firstOrNull { it.name == name && it != Space.DOOR }
                                        } ?: Space.DOOR
                                        openSpaceCheck(space)
                                    }
                                },
                                onSkip = { finishWelcome() },
                                onBack = { if (route == Route.ONBOARD_SPACES) route = Route.ONBOARD_OBJECT else finishWelcome() },
                            )
                            Route.HOME -> HomeScreen(
                                tapeRevisions = TapeSet.OBJECT.targets.map { tapeRevision(TapeSet.OBJECT, it) },
                                dims = dims, unit = unit, arAvailable = arAvailable, recentSizes = recentSizes,
                                onDims = { dims = it; if (it.isValid) prefs.dimensions = it },
                                onAr = { route = Route.AR },
                                onDoor = {
                                    doorVerdictSeen = false; doorFromMyHome = false
                                    route = Route.DOOR
                                },
                                onSettings = { route = Route.SETTINGS },
                                onMyHome = { route = Route.MY_HOME },
                                onMeasure = {
                                    measureSet = TapeSet.OBJECT
                                    route = Route.MEASURE
                                },
                            )
                            Route.AR -> ArScreen(
                                dims = dims, unit = unit,
                                onBack = { route = Route.HOME },
                                onPhoto = { photoPath = it.path; route = Route.RESULT },
                            )
                            Route.RESULT -> photoPath?.let { File(it) }?.takeIf { it.exists() }?.let { file ->
                                ResultScreen(file, dims, unit, onBack = { route = Route.HOME }, onRetake = { route = Route.AR })
                            } ?: LaunchedEffect(Unit) { route = Route.HOME }
                            Route.DOOR -> key(doorRevision) { doorFields.SaveableStateProvider(doorRevision) { DoorScreen(
                                whole = dims, door = editor.door, unit = unit, spacePrefs = spacePrefs, tapeRevision = ::tapeRevision,
                                preparedDoor = doorModel, returningSession = returningSession, onDoor = editor::editDoor,
                                onSharedEdit = editor::updateShared,
                                onVerdictShown = { doorVerdictSeen = true },
                                onBack = { route = if (doorFromMyHome) Route.MY_HOME else Route.HOME },
                                onEditObject = { route = Route.HOME },
                                arAvailable = arAvailable,
                                onMeasure = {
                                    measureSet = it
                                    route = Route.MEASURE
                                },
                                shared = shared,
                                personalLegsOff = personalLegsOff.takeIf { shared == null },
                                personalLegsTyped = personalLegsTyped.takeIf { shared == null },
                            ) } }
                            Route.MEASURE -> MeasureScreen(
                                unit = unit,
                                targets = measureSet.targets,
                                onUse = { target, cm ->
                                    tapeRevisions = HashMap(tapeRevisions).apply {
                                        put("$measureSet/$target", tapeRevision(measureSet, target) + 1)
                                    }
                                    if (measureSet == TapeSet.OBJECT) {
                                        dims = dims.withTape(target, cm)
                                        if (dims.isValid) prefs.dimensions = dims
                                    } else editor.tapeSpace(measureSet, target, cm)
                                },
                                onBack = { route = if (measureSet != TapeSet.OBJECT) Route.DOOR else Route.HOME },
                            )
                            Route.MY_HOME -> {
                                MyHomeScreen(
                                    answers = homeVerdicts,
                                    home = prefs.savedHome(),
                                    typed = HomeTyped(prefs.doorTyped, prefs.hallTyped, prefs.hasBootMeasurements, prefs.stairsTyped),
                                    things = things,
                                    current = dims,
                                    unit = unit,
                                    onAdd = { things = MyThings.add(things, it); prefs.myThings = things },
                                    onRemove = { things = MyThings.remove(things, it.name); prefs.myThings = things },
                                    onRename = { thing, name ->
                                        things = MyThings.rename(things, thing.name, name); prefs.myThings = things
                                    },
                                    onPick = {
                                        dims = it; prefs.dimensions = it
                                        route = Route.HOME
                                    },
                                    onSpace = { openSpace(it, fromMyHome = true) },
                                    onBack = { route = Route.HOME },
                                )
                            }
                            Route.SETTINGS -> SettingsScreen(
                                unit = unit,
                                newsOn = newsOn,
                                onNews = { on ->
                                    if (!on) {
                                        News.turnOff(this@MainActivity); newsOn = false
                                    } else {
                                        // The person's yes is kept; Android may still have to let
                                        // the notes through. The switch shows on once it does
                                        // (checked again on every return, Android's settings included).
                                        News.turnOn(this@MainActivity)
                                        when {
                                            Build.VERSION.SDK_INT >= 33 && !notificationsGranted() ->
                                                askNotifications.launch(Manifest.permission.POST_NOTIFICATIONS)
                                            !News.allowed(this@MainActivity) -> openNotificationSettings()
                                        }
                                        newsOn = News.allowed(this@MainActivity)
                                    }
                                },
                                onUnit = { new ->
                                    prefs.unit = new
                                    unit = new
                                    editor.close()
                                    publishSizeShortcuts(this@MainActivity, prefs)
                                },
                                onBack = { route = Route.HOME },
                            )
                        }
                    }
                }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        // Opened: no note today, and the week's reminder starts again from now.
        News.onOpened(this)
    }

    private fun notificationsGranted(): Boolean = Build.VERSION.SDK_INT < 33 ||
        checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == android.content.pm.PackageManager.PERMISSION_GRANTED

    /** Android's own page for the app's notifications: where a refusal is undone. */
    private fun openNotificationSettings() {
        runCatching {
            startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, packageName))
        }
    }

    /**
     * Play's install referrer, read once in the app's life: after an install from a shared link
     * it carries the check (see [SharedCheck]); otherwise just where the install came from, and
     * nothing happens. Read on the phone from Play; nothing is sent.
     */
    private fun readInstallReferrer(prefs: Prefs) {
        val client = runCatching { InstallReferrerClient.newBuilder(this).build() }.getOrNull()
            ?: run { referrerPending = false; return }
        runCatching {
            client.startConnection(object : InstallReferrerStateListener {
                override fun onInstallReferrerSetupFinished(code: Int) {
                    when (code) {
                        InstallReferrerClient.InstallReferrerResponse.OK -> {
                            val referrer = runCatching { client.installReferrer.installReferrer }.getOrNull()
                            prefs.referrerRead = true
                            SharedCheck.parse(referrer)?.let { check -> runOnUiThread { referredCheck = check } }
                        }
                        // No Play, or a Play too old to tell: asking again will not help.
                        InstallReferrerClient.InstallReferrerResponse.FEATURE_NOT_SUPPORTED,
                        InstallReferrerClient.InstallReferrerResponse.DEVELOPER_ERROR -> prefs.referrerRead = true
                        else -> Unit // Play busy or away: the next launch asks again.
                    }
                    runCatching { client.endConnection() }
                    runOnUiThread { referrerPending = false }
                }

                override fun onInstallReferrerServiceDisconnected() { runOnUiThread { referrerPending = false } }
            })
        }.onFailure { referrerPending = false; runCatching { client.endConnection() } }
    }
}

/**
 * Play's own rating sheet. Play decides whether it shows (a quota per person, nothing on a build
 * not installed from Play) and never says whether the person rated: the flow just ends. [onDone]
 * gets true once Play ran the flow to its end, false when it could not start (not from Play,
 * offline, the screen gone): then nothing is counted and the next pause tries again.
 */
private fun askForRating(activity: Activity, onDone: (ran: Boolean) -> Unit) {
    val manager = ReviewManagerFactory.create(activity)
    manager.requestReviewFlow().addOnCompleteListener { request ->
        if (!request.isSuccessful) {
            Log.i(LOG_TAG, "rating sheet not available: ${request.exception?.message}")
            onDone(false)
            return@addOnCompleteListener
        }
        if (activity.isFinishing || activity.isDestroyed) {
            onDone(false)
            return@addOnCompleteListener
        }
        manager.launchReviewFlow(activity, request.result).addOnCompleteListener {
            Log.i(LOG_TAG, "rating flow done")
            onDone(it.isSuccessful)
        }
    }
}

/**
 * Debug builds only: `adb shell am start ... --es ar_playback_file <file>` makes every AR scene
 * replay that recorded session (planes, anchors) instead of the camera. The file must sit in the
 * app's own external files folder, so no other app can make it open an arbitrary file.
 */
private fun Activity.replayProbe(intent: Intent?): ARReplayProbe? {
    if (!BuildConfig.DEBUG) return null
    val base = getExternalFilesDir(null)?.canonicalPath ?: return null
    val file = intent?.getStringExtra("ar_playback_file")?.let(::File) ?: return null
    if (!file.isFile || !file.canonicalPath.startsWith(base)) return null
    return ARReplayProbe(file)
}

/** The replay's progress, once a second, for `adb logcat -s ARReplay`. */
@Composable
private fun ReplayVerdictLog(probe: ARReplayProbe) {
    LaunchedEffect(probe) {
        while (true) {
            delay(1_000)
            val o = probe.observe()
            Log.i("ARReplay", "frames=${o.frames} plane=${o.firstPlaneFrame} anchors=${o.trackedAnchors} models=${o.visibleModels}")
        }
    }
}
