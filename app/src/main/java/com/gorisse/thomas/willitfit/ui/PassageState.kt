package com.gorisse.thomas.willitfit.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableFloatState
import androidx.compose.runtime.MutableIntState
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import com.gorisse.thomas.willitfit.data.BootSnapshot
import com.gorisse.thomas.willitfit.data.CurrentObject
import com.gorisse.thomas.willitfit.data.Prefs
import com.gorisse.thomas.willitfit.data.editHallField
import com.gorisse.thomas.willitfit.data.edited
import com.gorisse.thomas.willitfit.fit.Boot
import com.gorisse.thomas.willitfit.fit.BootCar
import com.gorisse.thomas.willitfit.fit.BootPreset
import com.gorisse.thomas.willitfit.fit.BootVerdict
import com.gorisse.thomas.willitfit.fit.CarCatalogue
import com.gorisse.thomas.willitfit.fit.CarryVerdict
import com.gorisse.thomas.willitfit.fit.Dimensions
import com.gorisse.thomas.willitfit.fit.Door
import com.gorisse.thomas.willitfit.fit.DoorVerdict
import com.gorisse.thomas.willitfit.fit.Hall
import com.gorisse.thomas.willitfit.fit.LengthUnit
import com.gorisse.thomas.willitfit.fit.Lift
import com.gorisse.thomas.willitfit.fit.LiftVerdict
import com.gorisse.thomas.willitfit.fit.SharedCheck
import com.gorisse.thomas.willitfit.fit.Space
import com.gorisse.thomas.willitfit.fit.Stairs
import com.gorisse.thomas.willitfit.fit.TapeTarget
import com.gorisse.thomas.willitfit.fit.checkCarBoot
import com.gorisse.thomas.willitfit.fit.checkDoor
import com.gorisse.thomas.willitfit.fit.checkHall
import com.gorisse.thomas.willitfit.fit.checkLift
import com.gorisse.thomas.willitfit.fit.checkStairs
import com.gorisse.thomas.willitfit.fit.forVerdict
import com.gorisse.thomas.willitfit.fit.hallSideToGive
import com.gorisse.thomas.willitfit.fit.legsTakenOff
import com.gorisse.thomas.willitfit.fit.legsToRemove
import com.gorisse.thomas.willitfit.fit.standing
import com.gorisse.thomas.willitfit.fit.withTape
import com.gorisse.thomas.willitfit.fit.withoutLegs
import com.gorisse.thomas.willitfit.scene.forScene
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Mutable snapshot-backed store for passage state. UI reads [PassageState] (immutable data snapshot)
 * so Compose recomposes whenever inputs ([Door], [LengthUnit], [Dimensions]) or store fields change.
 */
@Stable
internal class PassageStore(
    val spacePrefs: Prefs,
    shared: SharedCheck?,
    private val bootFieldsRevisionState: MutableIntState,
    // Another object, or its sizes in another unit, brings new drafts to this same store.
    var draftLegsOff: MutableFloatState,
    var draftLegsTyped: MutableState<Boolean>,
) {
    var space by mutableStateOf(spacePrefs.selectedSpace); private set
    var stairs by mutableStateOf(shared?.stairs ?: spacePrefs.stairs); private set
    var lift by mutableStateOf(shared?.lift ?: spacePrefs.lift); private set
    var missingLift by mutableStateOf(spacePrefs.missingLiftFields); private set
    var hall by mutableStateOf(shared?.hall ?: spacePrefs.hall); private set
    var boot by mutableStateOf(spacePrefs.boot); private set
    var selectedCar by mutableStateOf(
        spacePrefs.bootCarId?.let { id ->
            if (CarCatalogue.isLoaded || BootPreset.byId(id) != null) spacePrefs.selectedCar else null
        },
    )
    var missingBoot by mutableStateOf(spacePrefs.missingBootFields); private set
    var invalidMask by mutableIntStateOf(0); private set
    var bootVerdictRendered by mutableStateOf(false); private set
    var editTick by mutableIntStateOf(0)

    var whole = Dimensions(0f, 0f, 0f)
    var door = Door.TYPICAL
    var unit = LengthUnit.CM
    var dims = whole
    var shared: SharedCheck? = shared
    var personalObject: CurrentObject? = null
    var onDoor: (Door) -> Unit = {}
    var onSharedEdit: (SharedCheck) -> Unit = {}

    fun checkSpace(carried: Dimensions): CarryVerdict = when (space) {
        Space.DOOR -> checkDoor(carried, door)
        Space.BOOT -> checkCarBoot(carried, boot, missingBoot)
        Space.HALL -> checkHall(carried, hall)
        Space.LIFT -> checkLift(carried, lift, missingLift)
        Space.STAIRS -> checkStairs(carried, stairs)
    }

    fun liveShareCheck(): SharedCheck = when (space) {
        Space.BOOT -> SharedCheck(dims, Space.BOOT, boot = boot, unit = unit, bootPresetId = selectedCar?.id)
        Space.STAIRS -> SharedCheck(dims, Space.STAIRS, stairs = stairs, unit = unit)
        Space.LIFT -> SharedCheck(dims, Space.LIFT, lift = lift, unit = unit)
        Space.HALL -> SharedCheck(dims, Space.HALL, hall = hall, unit = unit)
        Space.DOOR -> SharedCheck(dims, Space.DOOR, door = door, unit = unit)
    }

    fun usesExample(): Boolean = usesExample(space, spacePrefs, shared, dims)
    fun onBootVerdictRendered(rendered: Boolean) { bootVerdictRendered = rendered }
    fun editDoor(updated: Door) = onDoor(updated)

    fun selectSpace(passage: Space) {
        if (passage != space) { space = passage; invalidMask = 0; bootVerdictRendered = false }
        spacePrefs.selectedSpace = passage
    }

    fun setGroupValid(group: Int, valid: Boolean) {
        val bit = 1 shl group
        val next = if (valid) invalidMask and bit.inv() else invalidMask or bit
        if (next != invalidMask) invalidMask = next
    }

    fun setLegs(cm: Float, typed: Boolean) {
        if (personalObject != null) return personalObject!!.setLegs(cm, typed)
        draftLegsOff.floatValue = cm
        draftLegsTyped.value = typed
    }

    fun takeLegsOff(offeredCm: Float) = setLegs(whole.legsTakenOff(offeredCm, unit), typed = false)
    fun editHall(index: Int, cm: Float) { hall = spacePrefs.editHallField(hall, index, cm, shared, onSharedEdit) }
    fun editLift(target: TapeTarget, cm: Float) {
        val updated = lift.withTape(target, cm)
        lift = updated
        spacePrefs.setLiftField(target, cm)
        missingLift = spacePrefs.missingLiftFields
        shared?.edited(lift = updated)?.let(onSharedEdit)
    }
    /** From the live stairs: the screen may not have shown the previous edit yet. */
    fun editStairs(edit: Stairs.() -> Stairs) {
        val updated = stairs.edit()
        stairs = updated
        // Typed stairs are saved only when they can be checked, and a shared check follows them.
        spacePrefs.stairs = updated
        shared?.edited(stairs = updated)?.let(onSharedEdit)
    }
    fun editBootField(target: TapeTarget, cm: Float) { spacePrefs.setBootField(target, cm); refreshBoot() }
    fun editFoldedLength(cm: Float) { spacePrefs.setFoldedLength(cm); refreshBoot() }
    fun restoreBoot(snapshot: BootSnapshot) { spacePrefs.restoreBoot(snapshot); reloadBoot() }
    fun pickCar(preset: BootCar): BootSnapshot? =
        spacePrefs.factoryRestoreSnapshot(preset).also { spacePrefs.chooseCar(preset); reloadBoot() }
    fun useExampleBoot(): BootCar? { spacePrefs.useExampleBoot(); reloadBoot(); return spacePrefs.selectedCar }

    private fun refreshBoot() {
        boot = spacePrefs.boot
        selectedCar = spacePrefs.selectedCar
        missingBoot = spacePrefs.missingBootFields
        shared?.edited(boot = boot)?.copy(bootPresetId = spacePrefs.bootCarId)?.let(onSharedEdit)
    }
    private fun reloadBoot() { refreshBoot(); bootFieldsRevisionState.intValue++; invalidMask = 0 }
}

@Immutable
internal data class PassageState(
    val store: PassageStore,
    val space: Space,
    val stairs: Stairs,
    val lift: Lift,
    val missingLift: Set<TapeTarget>,
    val hall: Hall,
    val boot: Boot,
    val selectedCar: BootCar?,
    val missingBoot: Set<TapeTarget>,
    val bootFieldsRevision: Int,
    val invalidMask: Int,
    val bootVerdictRendered: Boolean,
    val whole: Dimensions,
    val door: Door,
    val unit: LengthUnit,
    val dims: Dimensions,
    val legsOff: Float,
    val legsTyped: Boolean,
    val foldedLength: Float?,
    val foldedRange: ClosedFloatingPointRange<Float>,
    val verdict: CarryVerdict,
    val legsOffered: Float?,
    val savedByLegs: Boolean,
    val example: Boolean,
    val sideToGive: TapeTarget?,
) {
    val fieldsValid: Boolean
        get() = invalidMask == 0 && when (space) {
            Space.BOOT -> (foldedLength == null || foldedLength in foldedRange) && boot.isValid && dims.isValid
            Space.STAIRS -> stairs.isValid && dims.isValid
            Space.DOOR, Space.HALL, Space.LIFT -> true
        }
    val bootSceneVerdict: BootVerdict? get() = (verdict as? BootVerdict)?.forScene(fieldsValid)
    val shownBoot: Boot get() = bootSceneVerdict?.let { boot.forVerdict(it) } ?: boot
    // The SurfaceView can still show the last answer after an edit. Keep visual cues together until
    // SceneView submits the neutral frame; actions read live validity.
    val showVerdict: Boolean get() = fieldsValid || (space == Space.BOOT && bootVerdictRendered)
    val incomplete: Boolean
        get() = (space == Space.LIFT && missingLift.isNotEmpty()) ||
            (space == Space.BOOT && (missingBoot.isNotEmpty() || (verdict as? BootVerdict)?.missing != null))
    val missingField: TapeTarget? get() = (verdict as? LiftVerdict)?.missing ?: (verdict as? BootVerdict)?.missing
    val shareCheck: SharedCheck
        get() = when (space) {
            Space.BOOT -> SharedCheck(dims, Space.BOOT, boot = boot, unit = unit, bootPresetId = selectedCar?.id)
            Space.STAIRS -> SharedCheck(dims, Space.STAIRS, stairs = stairs, unit = unit)
            Space.LIFT -> SharedCheck(dims, Space.LIFT, lift = lift, unit = unit)
            Space.HALL -> SharedCheck(dims, Space.HALL, hall = hall, unit = unit)
            Space.DOOR -> SharedCheck(dims, Space.DOOR, door = door, unit = unit)
        }

    fun selectSpace(passage: Space) = store.selectSpace(passage)
    fun setGroupValid(group: Int, valid: Boolean) = store.setGroupValid(group, valid)
    fun setLegs(cm: Float, typed: Boolean) = store.setLegs(cm, typed)
    fun takeLegsOff(offeredCm: Float) = store.takeLegsOff(offeredCm)
    fun editDoor(updated: Door) = store.editDoor(updated)
    fun editHall(index: Int, cm: Float) = store.editHall(index, cm)
    fun editLift(target: TapeTarget, cm: Float) = store.editLift(target, cm)
    fun editStairs(edit: Stairs.() -> Stairs) = store.editStairs(edit)
    fun editBootField(target: TapeTarget, cm: Float) = store.editBootField(target, cm)
    fun editFoldedLength(cm: Float) = store.editFoldedLength(cm)
    fun pickCar(preset: BootCar): BootSnapshot? = store.pickCar(preset)
    fun restoreBoot(snapshot: BootSnapshot) = store.restoreBoot(snapshot)
    fun useExampleBoot(): BootCar? = store.useExampleBoot()
}

private fun hallSide(space: Space, spacePrefs: Prefs, shared: SharedCheck?, dims: Dimensions): TapeTarget? =
    if (space == Space.HALL && shared?.hall == null) hallSideToGive(dims, spacePrefs.hall, spacePrefs.missingHallFields) else null

private fun usesExample(space: Space, spacePrefs: Prefs, shared: SharedCheck?, dims: Dimensions): Boolean = when (space) {
    Space.BOOT -> !spacePrefs.hasBootMeasurements
    Space.HALL -> shared?.hall == null && (!spacePrefs.hallTyped || hallSide(space, spacePrefs, shared, dims) != null)
    Space.LIFT -> !spacePrefs.hasLiftMeasurements
    Space.STAIRS -> shared?.stairs == null && !spacePrefs.stairsTyped
    Space.DOOR -> shared?.door == null && !spacePrefs.doorTyped
}

@Composable
internal fun rememberPassageState(
    whole: Dimensions, door: Door, unit: LengthUnit, spacePrefs: Prefs,
    onDoor: (Door) -> Unit, shared: SharedCheck?, onSharedEdit: (SharedCheck) -> Unit, personalObject: CurrentObject?,
): PassageState {
    // A shared check may come without its legs. Another object, or other sizes, stands on its own again.
    val sharedObject = shared?.dims?.takeIf { it.standing() == whole.standing() }
    val sharedLegs = sharedObject?.legsOffCm ?: 0f
    val draftLegsOff = rememberSaveable(whole) { mutableFloatStateOf(sharedLegs) }
    val draftLegsTyped = rememberSaveable(whole) { mutableStateOf(sharedLegs > 0f && sharedObject?.legsGuessed != true) }
    val bootFieldsRevision = rememberSaveable { mutableIntStateOf(0) }
    val store = remember(spacePrefs) { PassageStore(spacePrefs, shared, bootFieldsRevision, draftLegsOff, draftLegsTyped) }
    LaunchedEffect(spacePrefs) {
        if (store.selectedCar == null && spacePrefs.bootCarId != null) {
            if (!CarCatalogue.isLoaded) withContext(Dispatchers.IO) { CarCatalogue.ensureLoaded() }
            store.selectedCar = spacePrefs.selectedCar
        }
    }

    val legsOff = personalObject?.legsOffCm ?: draftLegsOff.floatValue
    val legsTyped = personalObject?.legsTyped ?: draftLegsTyped.value
    val dims = remember(whole, legsOff, legsTyped) { whole.withoutLegs(legsOff, guessed = !legsTyped) }

    store.whole = whole
    store.door = door
    store.unit = unit
    store.dims = dims
    store.shared = shared
    store.personalObject = personalObject
    store.draftLegsOff = draftLegsOff
    store.draftLegsTyped = draftLegsTyped
    store.onDoor = onDoor
    store.onSharedEdit = onSharedEdit

    val space = store.space
    val boot = store.boot
    val missingBoot = store.missingBoot
    val hall = store.hall
    val lift = store.lift
    val missingLift = store.missingLift
    val stairs = store.stairs
    val selectedCar = store.selectedCar
    val invalidMask = store.invalidMask
    val bootVerdictRendered = store.bootVerdictRendered
    val foldedLength = spacePrefs.foldedLengthForEditor
    val foldedRange = spacePrefs.foldedLengthRange

    val incomplete = (space == Space.LIFT && missingLift.isNotEmpty()) ||
        (space == Space.BOOT && missingBoot.isNotEmpty())
    val fieldsValid = invalidMask == 0 && when (space) {
        Space.BOOT -> (foldedLength == null || foldedLength in foldedRange) && boot.isValid && dims.isValid
        Space.STAIRS -> stairs.isValid && dims.isValid
        Space.DOOR, Space.HALL, Space.LIFT -> true
    }

    val verdict = remember(space, dims, door, boot, missingBoot, hall, lift, missingLift, stairs) {
        store.checkSpace(dims)
    }
    val verdictIncomplete = incomplete || (verdict as? BootVerdict)?.missing != null
    val legsKey = listOf(whole, unit, space, door, boot, missingBoot, hall, lift, missingLift, stairs)
    // A "no" that taking the legs off would change: how tall they must be. Null says nothing more.
    val legsNeeded = remember(legsKey, legsOff, fieldsValid, verdictIncomplete) {
        if (!fieldsValid || verdictIncomplete || legsOff > 0f) null
        else whole.legsToRemove(unit) { store.checkSpace(it).fits }
    }
    // What is offered, and then taken off, leaves room to spare: legs that only just do would scrape.
    val legsOffered = remember(legsNeeded, legsKey) {
        legsNeeded?.let { needed ->
            whole.legsToRemove(unit) { val r = store.checkSpace(it); r.fits && r.marginCm >= DoorVerdict.TIGHT_CM } ?: needed
        }
    }
    val savedByLegs = remember(legsKey, legsOff) { legsOff > 0f && !store.checkSpace(whole).fits }
    val example = remember(spacePrefs, space, shared?.space, dims, store.editTick) {
        usesExample(space, spacePrefs, shared, dims)
    }
    val sideToGive = remember(spacePrefs, space, shared?.space, dims, store.editTick) {
        hallSide(space, spacePrefs, shared, dims)
    }
    DisposableEffect(spacePrefs, space, shared?.space, dims) {
        val unsubscribe = spacePrefs.observeEdits { store.editTick++ }
        onDispose(unsubscribe)
    }
    return PassageState(
        store, space, stairs, lift, missingLift, hall, boot, selectedCar, missingBoot,
        bootFieldsRevision.intValue, invalidMask, bootVerdictRendered, whole, door, unit, dims,
        legsOff, legsTyped, foldedLength, foldedRange, verdict, legsOffered, savedByLegs, example, sideToGive,
    )
}
