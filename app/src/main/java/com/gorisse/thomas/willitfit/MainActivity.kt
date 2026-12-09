package com.gorisse.thomas.willitfit

import android.Manifest
import android.app.Activity
import android.content.Intent
import androidx.core.net.toUri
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
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.getValue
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
import com.gorisse.thomas.willitfit.data.Billing
import com.gorisse.thomas.willitfit.data.PremiumFeature
import com.gorisse.thomas.willitfit.data.samplePremiumPlans
import com.gorisse.thomas.willitfit.data.toUi
import com.gorisse.thomas.willitfit.data.canUseTape
import com.gorisse.thomas.willitfit.data.editDoor
import com.gorisse.thomas.willitfit.data.editorState
import com.gorisse.thomas.willitfit.data.restoreEditorState
import com.gorisse.thomas.willitfit.data.takeTape
import com.gorisse.thomas.willitfit.data.PREMIUM_ON
import com.gorisse.thomas.willitfit.data.PremiumState
import com.gorisse.thomas.willitfit.data.MovingDayReminder
import com.gorisse.thomas.willitfit.data.TrialReminder
import com.gorisse.thomas.willitfit.data.canUse
import com.gorisse.thomas.willitfit.ui.OnboardingScreen
import com.gorisse.thomas.willitfit.ui.PaywallScreen
import com.gorisse.thomas.willitfit.data.News
import com.gorisse.thomas.willitfit.data.publishSizeShortcuts
import com.gorisse.thomas.willitfit.data.RecentSizes
import com.gorisse.thomas.willitfit.data.Prefs
import com.gorisse.thomas.willitfit.data.ReviewPolicy
import com.gorisse.thomas.willitfit.fit.DimensionSource
import com.gorisse.thomas.willitfit.fit.Door
import com.gorisse.thomas.willitfit.fit.Preset
import com.gorisse.thomas.willitfit.fit.SharedCheck
import com.gorisse.thomas.willitfit.fit.Space
import com.gorisse.thomas.willitfit.fit.TapeSet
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
import com.gorisse.thomas.willitfit.ui.Palette2026Theme
import com.gorisse.thomas.willitfit.ui.WillItFitTheme
import java.io.File

/** The screens. Home is the root; the others return to where they came from. */
private enum class Route { HOME, AR, RESULT, DOOR, SETTINGS, MEASURE, MY_HOME, START, ONBOARD_OBJECT, ONBOARD_SPACES }

private val SharedEditorSaver = androidx.compose.runtime.saveable.Saver<SharedCheck?, List<String>>(
    save = { it?.editorState() },
    restore = { restoreEditorState(it) },
)

class MainActivity : ComponentActivity() {
    private val homeVerdicts by lazy { ViewModelProvider(this)[MyHomeVerdicts::class.java] }
    private lateinit var billing: Billing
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

    /**
     * Light or dark changes while the app is open (by hand, or at sunset): Compose recolours
     * the screens and the room in place. Recreating the activity instead would tear down the 3D
     * engine and leave the room black until a new one has loaded the object again. The bars'
     * icons are chosen once by enableEdgeToEdge, so they are chosen again here.
     */
    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        enableEdgeToEdge()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        val prefs = Prefs(applicationContext)
        val workingFile = getSharedPreferences("check_editor", MODE_PRIVATE)
        val workingPrefs = Prefs(workingFile, workingFile)
        val qa = if (BuildConfig.DEBUG) intent.getStringExtra("qa_premium") else null
        if (PREMIUM_ON && BuildConfig.DEBUG && qa == "fresh" && savedInstanceState == null) { prefs.resetPremiumWelcome(); prefs.decideFreshForQa() }
        val installed = packageManager.getPackageInfo(packageName, 0)
        val early = prefs.decideGrandfathered(installed.firstInstallTime, installed.lastUpdateTime, keep = PREMIUM_ON)
        val qaState = if (!PREMIUM_ON) PremiumState.GRANDFATHERED else if (BuildConfig.DEBUG) when (qa) {
            "on" -> PremiumState.PURCHASED
            "off", "fresh" -> PremiumState.FREE
            else -> null
        } else null
        billing = Billing(applicationContext, prefs, early, qaState)
        // The sample offer is offline and cannot enter Billing, even with a ready Play store.
        val qaPlans = BuildConfig.DEBUG && intent.getStringExtra("qa_plans") == "sample"
        if (PREMIUM_ON && !qaPlans) lifecycle.addObserver(billing)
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
            replay?.let { ReplayVerdictLog(it) }
            CompositionLocalProvider(LocalARSessionProbe provides replay) {
                WillItFitTheme {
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
                                    opening is IncomingIntent.Note && opening.destination == TrialReminder.OPEN_SETTINGS -> Route.SETTINGS
                                    opening is IncomingIntent.Note && opening.destination == MovingDayReminder.OPEN_MY_HOME -> Route.MY_HOME
                                    opening is IncomingIntent.Size || (opening is IncomingIntent.Check && opening.check.space != null) ||
                                        (opening is IncomingIntent.Note && opening.destination == News.OPEN_DOOR) -> Route.DOOR
                                    opening != null -> Route.HOME
                                    !prefs.onboardingDone && !early -> Route.START
                                    else -> Route.HOME
                                },
                            )
                        }
                        val premiumState by billing.state.collectAsStateWithLifecycle()
                        val plans by billing.plans.collectAsStateWithLifecycle()
                        val billingAvailable by billing.available.collectAsStateWithLifecycle()
                        val locale = LocalConfiguration.current.locales[0]
                        val offerPlans = if (BuildConfig.DEBUG && qaPlans) samplePremiumPlans(locale)
                            else plans.map { it.toUi(locale) }
                        val premium = canUse(PremiumFeature.MY_HOME, premiumState)
                        var paywall by rememberSaveable { mutableStateOf<PremiumFeature?>(null) }
                        var onboardingOffer by rememberSaveable { mutableStateOf(false) }
                        var readOnlyCheck by rememberSaveable { mutableStateOf(false) }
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
                        var dims by remember { mutableStateOf(prefs.dimensions) }
                        // My home and the listing verdict share the saved list, reloaded on recreation.
                        var things by remember { mutableStateOf(prefs.myThings) }
                        // A shared check shows the sender's space until the person leaves it; the
                        // query and its isolated space editor survive a recreation.
                        var shared by rememberSaveable(stateSaver = SharedEditorSaver) { mutableStateOf<SharedCheck?>(null) }
                        fun editShared(check: SharedCheck?) { shared = check }
                        // What is being typed on the check screen, an entry in error included, is
                        // kept while the AR tape is open over it.
                        val doorFields = rememberSaveableStateHolder()
                        val spacePrefs = if (shared != null) workingPrefs else prefs
                        var door by remember { mutableStateOf(shared?.door ?: spacePrefs.door) }
                        fun editDoor(value: Door) {
                            door = value
                            editShared(spacePrefs.editDoor(shared, value))
                        }
                        var unit by remember { mutableStateOf(prefs.unit) }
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
                        // second one is a pause after something that worked: Play's rating sheet is
                        // asked for then, and once more much later (ReviewPolicy).
                        var lastRoute by rememberSaveable { mutableStateOf(route) }
                        var doorVerdictSeen by rememberSaveable { mutableStateOf(false) }
                        LaunchedEffect(route) {
                            // Same route again: the activity was recreated (rotation), nothing happened.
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
                        fun selectSpace(feature: PremiumFeature) {
                            val editor = if (shared != null) workingPrefs else prefs
                            editor.stairsSelected = feature == PremiumFeature.STAIRS
                            editor.liftSelected = feature == PremiumFeature.LIFT
                            editor.hallway = feature == PremiumFeature.HALL
                            editor.carBoot = feature == PremiumFeature.BOOT
                        }
                        /** A purchase continues the feature that opened the offer. */
                        fun openFeature(feature: PremiumFeature) {
                            when (feature) {
                                PremiumFeature.TAPE -> route = if (arAvailable) Route.MEASURE else Route.HOME
                                PremiumFeature.MY_HOME -> route = Route.MY_HOME
                                else -> {
                                    selectSpace(feature); doorRevision++; readOnlyCheck = false
                                    doorVerdictSeen = false; route = Route.DOOR
                                }
                            }
                        }
                        /** Only a deliberate premium action opens an offer after welcome. */
                        fun requireFeature(feature: PremiumFeature) {
                            if (feature == PremiumFeature.TAPE && premiumState == PremiumState.UNKNOWN) {
                                // Wait on the tape route for Play instead of flashing an offer.
                                openFeature(feature)
                            } else if (if (feature == PremiumFeature.TAPE) canUseTape(measureSet, premiumState)
                                else canUse(feature, premiumState)) openFeature(feature) else {
                                onboardingOffer = false; paywall = feature
                            }
                        }
                        /** One of the home's spaces (0 door, 1 boot, 2 hall, 3 lift, 4 stairs), with the object in it. */
                        fun openSpace(space: Int, fromMyHome: Boolean) {
                            val saved = when (space) { 1 -> prefs.hasBootMeasurements; 2 -> prefs.hallTyped; 3 -> prefs.hasLiftMeasurements; 4 -> prefs.stairsTyped; else -> prefs.doorTyped }
                            val feature = when (space) { 1 -> PremiumFeature.BOOT; 2 -> PremiumFeature.HALL; 3 -> PremiumFeature.LIFT; 4 -> PremiumFeature.STAIRS; else -> PremiumFeature.DOOR }
                            if (!premium && !saved && space != 0) { requireFeature(feature); return }
                            prefs.stairsSelected = space == 4
                            prefs.liftSelected = space == 3; prefs.carBoot = space == 1; prefs.hallway = space == 2
                            readOnlyCheck = !premium && saved
                            doorVerdictSeen = false; doorFromMyHome = fromMyHome; route = Route.DOOR
                        }
                        /** Closing or skipping welcome always gives the door answer first. */
                        fun finishWelcome() {
                            prefs.onboardingDone = true
                            selectSpace(PremiumFeature.DOOR)
                            readOnlyCheck = false; doorFromMyHome = false; doorRevision++
                            route = Route.DOOR
                        }
                        /** Back and the visible close button do exactly the same thing. */
                        fun closeOffer() {
                            paywall = null
                            if (onboardingOffer) { onboardingOffer = false; finishWelcome() }
                        }
                        LaunchedEffect(premiumState) {
                            if (premium && paywall != null) {
                                val feature = paywall ?: return@LaunchedEffect
                                paywall = null; onboardingOffer = false; prefs.onboardingDone = true
                                openFeature(feature)
                            }
                        }
                        fun openCheck(check: SharedCheck) {
                            prefs.onboardingDone = true
                            paywall = null; onboardingOffer = false; listingOpen = false
                            readOnlyCheck = true
                            prefs.openWorkingCopy(workingFile, check)
                            prefs.dimensions = check.dims
                            shared = check
                            dims = check.dims; door = check.door ?: prefs.door
                            doorFromMyHome = false; doorVerdictSeen = false; doorRevision++
                            route = if (check.space != null) Route.DOOR else Route.HOME
                            Toast.makeText(this@MainActivity, R.string.link_opened, Toast.LENGTH_LONG).show()
                        }
                        fun openIncoming(opening: IncomingIntent) {
                            prefs.onboardingDone = true
                            paywall = null; onboardingOffer = false; listingOpen = false
                            doorFromMyHome = false; doorVerdictSeen = false
                            when (opening) {
                                is IncomingIntent.Check -> openCheck(opening.check)
                                is IncomingIntent.Listing -> {
                                    shared = null; readOnlyCheck = false; door = prefs.door
                                    route = Route.HOME
                                    openListing(opening.text)
                                }
                                is IncomingIntent.Size -> {
                                    shared = null; readOnlyCheck = false; door = prefs.door
                                    dims = opening.dimensions; prefs.dimensions = dims
                                    opening.shortcutId?.let { ShortcutManagerCompat.reportShortcutUsed(this@MainActivity, it) }
                                    doorRevision++; route = Route.DOOR
                                }
                                is IncomingIntent.Note -> {
                                    shared = null; readOnlyCheck = false; door = prefs.door
                                    route = Route.HOME
                                    val feature = when (opening.destination) {
                                        News.OPEN_DOOR -> PremiumFeature.DOOR
                                        News.OPEN_HALL -> PremiumFeature.HALL
                                        News.OPEN_BOOT -> PremiumFeature.BOOT
                                        News.OPEN_STAIRS -> PremiumFeature.STAIRS
                                        News.OPEN_LIFT -> PremiumFeature.LIFT
                                        News.OPEN_TAPE -> PremiumFeature.TAPE
                                        News.OPEN_MY_HOME -> PremiumFeature.MY_HOME
                                        else -> null
                                    }
                                    if (feature == PremiumFeature.TAPE) {
                                        selectSpace(PremiumFeature.DOOR); measureSet = TapeSet.DOOR
                                    } else if (feature != null && feature != PremiumFeature.MY_HOME) selectSpace(feature)
                                    when {
                                        opening.destination == TrialReminder.OPEN_SETTINGS -> route = Route.SETTINGS
                                        opening.destination == MovingDayReminder.OPEN_MY_HOME -> route = Route.MY_HOME
                                        feature == PremiumFeature.DOOR -> { doorRevision++; route = Route.DOOR }
                                        feature != null -> requireFeature(feature)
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
                            if (shared != null && route != Route.DOOR && route != Route.MEASURE) {
                                shared = null; door = prefs.door
                            }
                            if (route != Route.DOOR && route != Route.MEASURE) doorFields.removeState(doorRevision)
                        }
                        BackHandler(enabled = route != Route.HOME && paywall == null) {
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
                        if (listingOpen && route == Route.HOME && paywall == null) ListingSheet(
                            name = listingTitle, dims = dims, unit = unit, things = things,
                            canKeep = { MyThings.keep(things, it, dims) != null },
                            home = prefs.savedHome(),
                            typed = HomeTyped(prefs.doorTyped, prefs.hallTyped, prefs.hasBootMeasurements, prefs.liftTyped, prefs.stairsTyped),
                            onSee = { space ->
                                listingOpen = false
                                openSpace(when (space) { Space.BOOT -> 1; Space.HALL -> 2; Space.LIFT -> 3; Space.STAIRS -> 4; Space.DOOR -> 0 }, fromMyHome = false)
                            },
                            onKeep = { name ->
                                if (premium) {
                                    MyThings.keep(things, name, dims)?.let { things = it; prefs.myThings = it }
                                } else { listingOpen = false; requireFeature(PremiumFeature.MY_HOME) }
                            },
                            onDismiss = { listingOpen = false },
                        )
                        // No cross-fade: two scenes (or a scene and the AR camera) never run at once.
                        if (paywall == null) run {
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
                                            val feature = chosenSpaces.firstNotNullOfOrNull { name ->
                                                PremiumFeature.entries.firstOrNull { it.name == name && it != PremiumFeature.DOOR }
                                            } ?: PremiumFeature.DOOR
                                            if (premium) openFeature(feature) else { onboardingOffer = true; paywall = feature }
                                        }
                                    },
                                    onSkip = { finishWelcome() },
                                    onBack = { if (route == Route.ONBOARD_SPACES) route = Route.ONBOARD_OBJECT else finishWelcome() },
                                )
                                Route.HOME -> HomeScreen(
                                    tapeRevisions = TapeSet.OBJECT.targets.map { tapeRevision(TapeSet.OBJECT, it) },
                                    dims = dims, unit = unit, arAvailable = arAvailable, recentSizes = recentSizes, premium = premium,
                                    onDims = { dims = it; if (it.isValid) prefs.dimensions = it },
                                    onAr = { route = Route.AR },
                                    onDoor = {
                                        readOnlyCheck = false; doorVerdictSeen = false; doorFromMyHome = false
                                        if (!premium) selectSpace(PremiumFeature.DOOR)
                                        route = Route.DOOR
                                    },
                                    onSettings = { route = Route.SETTINGS },
                                    onMyHome = {
                                        if (premium || prefs.hadPremium || prefs.myThings.isNotEmpty()) route = Route.MY_HOME
                                        else requireFeature(PremiumFeature.MY_HOME)
                                    },
                                    onMeasure = {
                                        measureSet = TapeSet.OBJECT
                                        if (canUseTape(measureSet, premiumState)) openFeature(PremiumFeature.TAPE)
                                        else requireFeature(PremiumFeature.TAPE)
                                    },
                                )
                                Route.AR -> Palette2026Theme { ArScreen(
                                    dims = dims, unit = unit,
                                    onBack = { route = Route.HOME },
                                    onPhoto = { photoPath = it.path; route = Route.RESULT },
                                ) }
                                Route.RESULT -> photoPath?.let { File(it) }?.takeIf { it.exists() }?.let { file ->
                                    ResultScreen(file, dims, unit, onBack = { route = Route.HOME }, onRetake = { route = Route.AR })
                                } ?: LaunchedEffect(Unit) { route = Route.HOME }
                                Route.DOOR -> key(doorRevision) { doorFields.SaveableStateProvider(doorRevision) { Palette2026Theme { DoorScreen(
                                    dims = dims, door = door, unit = unit, spacePrefs = spacePrefs, tapeRevision = ::tapeRevision,
                                    onDoor = ::editDoor,
                                    onSharedEdit = { editShared(it) },
                                    onVerdictShown = { doorVerdictSeen = true },
                                    onBack = { route = if (doorFromMyHome) Route.MY_HOME else Route.HOME },
                                    onEditObject = { route = Route.HOME },
                                    arAvailable = arAvailable,
                                    onMeasure = {
                                        measureSet = it
                                        if (canUseTape(measureSet, premiumState)) openFeature(PremiumFeature.TAPE)
                                        else requireFeature(PremiumFeature.TAPE)
                                    },
                                    premiumState = premiumState, openedReadOnly = readOnlyCheck, shared = shared,
                                    onRequirePremium = { requireFeature(it) },
                                    onSegmentChanged = { readOnlyCheck = false },
                                ) } } }
                                Route.MEASURE -> if (!canUseTape(measureSet, premiumState)) {
                                    // Play answers a moment after a recreation: a subscriber back on the tape
                                    // waits for that answer here, and only a confirmed free state leaves.
                                    LaunchedEffect(measureSet, premiumState) {
                                        if (premiumState != PremiumState.FREE) return@LaunchedEffect
                                        route = Route.HOME
                                        requireFeature(PremiumFeature.TAPE)
                                    }
                                } else MeasureScreen(
                                    unit = unit,
                                    targets = measureSet.targets,
                                    onUse = { target, cm ->
                                        if (!canUseTape(measureSet, premiumState)) {
                                            if (premiumState == PremiumState.FREE) requireFeature(PremiumFeature.TAPE)
                                            return@MeasureScreen
                                        }
                                        tapeRevisions = HashMap(tapeRevisions).apply {
                                            put("$measureSet/$target", tapeRevision(measureSet, target) + 1)
                                        }
                                        when (measureSet) {
                                            // A length lands on the space as it is on screen, a shared check's
                                            // copy included, and is saved as a typed size is.
                                            TapeSet.DOOR -> editDoor(door.withTape(target, cm))
                                            TapeSet.OBJECT -> {
                                                dims = dims.withTape(target, cm); if (dims.isValid) prefs.dimensions = dims
                                            }
                                            else -> editShared(spacePrefs.takeTape(shared, measureSet, target, cm))
                                        }
                                    },
                                    onBack = { route = if (measureSet != TapeSet.OBJECT) Route.DOOR else Route.HOME },
                                )
                                Route.MY_HOME -> {
                                    MyHomeScreen(
                                        answers = homeVerdicts,
                                        home = prefs.savedHome(),
                                        typed = HomeTyped(prefs.doorTyped, prefs.hallTyped, prefs.hasBootMeasurements, prefs.liftTyped, prefs.stairsTyped),
                                        things = things,
                                        current = dims,
                                        unit = unit,
                                        premium = premium,
                                        onRequirePremium = { requireFeature(PremiumFeature.MY_HOME) },
                                        onAdd = { if (premium) { things = MyThings.add(things, it); prefs.myThings = things } },
                                        onRemove = { if (premium) { things = MyThings.remove(things, it.name); prefs.myThings = things } },
                                        onRename = { thing, name ->
                                            if (premium) { things = MyThings.rename(things, thing.name, name); prefs.myThings = things }
                                        },
                                        onPick = {
                                            dims = it; prefs.dimensions = it
                                            if (premium) route = Route.HOME else {
                                                selectSpace(PremiumFeature.DOOR); readOnlyCheck = true
                                                doorFromMyHome = true; doorVerdictSeen = false; route = Route.DOOR
                                            }
                                        },
                                        onSpace = { openSpace(it, fromMyHome = true) },
                                        onBack = { route = Route.HOME },
                                    )
                                }
                                Route.SETTINGS -> SettingsScreen(
                                    unit = unit,
                                    premiumState = premiumState,
                                    onPremium = { onboardingOffer = false; paywall = PremiumFeature.DOOR },
                                    onManagePremium = {
                                        runCatching { startActivity(Intent(Intent.ACTION_VIEW,
                                            "https://play.google.com/store/account/subscriptions?sku=${Billing.PRODUCT_ID}&package=$packageName".toUri())) }
                                    },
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
                                        // A typical size and the typical door follow the unit, to the
                                        // whole inch or centimetre; what the person typed stays theirs.
                                        val preset = Preset.byId(dims.presetId)
                                        if (dims.source == DimensionSource.PRESET && preset != null) {
                                            dims = preset.dimensionsIn(new); prefs.dimensions = dims
                                        }
                                        // A door never typed in is the default, not a measure: it follows too.
                                        if (!prefs.doorTyped) door = Door.typicalFor(new)
                                        unit = new; prefs.unit = new
                                        publishSizeShortcuts(this@MainActivity, prefs)
                                    },
                                    onBack = { route = Route.HOME },
                                )
                            }
                        }
                        paywall?.let { feature ->
                            Dialog(onDismissRequest = { closeOffer() }, properties = DialogProperties(
                                usePlatformDefaultWidth = false, decorFitsSystemWindows = false,
                            )) {
                                PaywallScreen(feature, offerPlans, billingAvailable || (BuildConfig.DEBUG && qaPlans),
                                    dims = dims, unit = unit, hall = prefs.hall, boot = prefs.boot, lift = prefs.lift,
                                    onClose = { closeOffer() }, onBuy = { chosen ->
                                        if (BuildConfig.DEBUG && qaPlans) {
                                            Toast.makeText(this@MainActivity, "QA: no purchase", Toast.LENGTH_SHORT).show()
                                        } else plans.firstOrNull { it.id == chosen.id }?.let {
                                            billing.purchase(this@MainActivity, it)
                                        }
                                    })
                            }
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
            Log.i("WillItFit", "rating sheet not available: ${request.exception?.message}")
            onDone(false)
            return@addOnCompleteListener
        }
        if (activity.isFinishing || activity.isDestroyed) {
            onDone(false)
            return@addOnCompleteListener
        }
        manager.launchReviewFlow(activity, request.result).addOnCompleteListener {
            Log.i("WillItFit", "rating flow done")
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
