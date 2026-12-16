package com.gorisse.thomas.willitfit.scene

import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createComposeRule
import com.google.android.filament.Filament
import com.google.android.filament.utils.Utils
import com.gorisse.thomas.willitfit.fit.Preset
import com.gorisse.thomas.willitfit.fit.Space
import com.gorisse.thomas.willitfit.instrumentedTestRule
import dev.romainguy.kotlin.math.length
import io.github.sceneview.Aabb
import io.github.sceneview.math.Position
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test

class StageCameraRestorationTest {
    private val compose = createComposeRule()
    @get:Rule val rules = instrumentedTestRule(compose)
    private val home = StagePose(Position(2f, 3f, 6f), Position(0f, 1f, 0f))
    private val bounds = Aabb(home.target, Position(1f))
    private val sofa = Preset.SOFA_3.dimensions

    @Before fun loadManipulator() {
        // Only the native orbit controller is needed. No engine, surface or model.
        Filament.init()
        Utils.init()
    }

    private fun StageCamera.render(): StagePose {
        update(1f) // Finish any scheduled refit, even with animations enabled.
        getTransform()
        return shown
    }

    private fun assertPose(expected: StagePose, actual: StagePose) {
        assertTrue("Eye: $expected vs $actual", length(expected.eye - actual.eye) < 0.0001f)
        assertTrue("Pivot: $expected vs $actual", length(expected.target - actual.target) < 0.0001f)
    }

    @Test fun orbitPanAndZoomSurviveRecreationAndSubsequentMeasurements() {
        val restoration = StateRestorationTester(compose)
        lateinit var camera: StageCamera
        lateinit var measure: (StagePose) -> Unit
        restoration.setContent {
            // Like onSizeChanged, measurement starts over at each recreation.
            val fit = remember { mutableStateOf(home) }
            val stage = rememberStageCamera(fit.value.eye, fit.value.target, 1f,
                contentKey = sofa.stageKey(Space.BOOT, "car"), bounds = bounds)
            SideEffect {
                camera = stage
                measure = { fit.value = it }
            }
        }
        compose.runOnIdle { measure(home.copy(eye = Position(3f, 4f, 8f))) }
        val (original, expected) = compose.runOnIdle {
            with(camera) {
                setViewport(800, 1200)
                val before = render()
                grabBegin(400, 600, false)
                grabUpdate(540, 660)
                grabEnd()
                stopInertia()
                val orbit = render()
                assertTrue(length(orbit.eye - before.eye) > 0.1f)
                grabBegin(400, 600, true)
                grabUpdate(450, 640)
                grabEnd()
                stopInertia()
                val pan = render()
                assertTrue(length(pan.target - orbit.target) > 0.01f)
                scrollBegin(400, 600, 100f)
                scrollUpdate(400, 600, 100f, 300f)
                scrollEnd()
                stopInertia()
                assertTrue(length(render().eye - pan.eye) > 0.1f)
                camera to shown
            }
        }
        restoration.emulateSavedInstanceStateRestore()
        compose.runOnIdle {
            assertNotSame(original, camera)
            camera.setViewport(1200, 800)
            assertPose(expected, camera.render())
            measure(home.copy(eye = Position(1f, 2f, 4f)))
        }
        val finalFit = StagePose(Position(2f, 4f, 9f), Position(0f, 0.8f, -0.5f))
        compose.runOnIdle {
            assertPose(expected, camera.render())
            measure(finalFit)
        }
        compose.runOnIdle {
            assertPose(expected, camera.render())
            camera.doubleTap()
            assertPose(finalFit, camera.render())
        }
    }

    @Test fun anotherCarCannotInheritACloseUpEvenWithIdenticalBounds() {
        val restoration = StateRestorationTester(compose)
        lateinit var camera: StageCamera
        // Non-observable so the first change takes effect only at restore.
        var initialCar = "first"
        lateinit var pick: (String) -> Unit
        restoration.setContent {
            val car = remember { mutableStateOf(initialCar) }
            val stage = rememberStageCamera(home.eye, home.target, 1f,
                contentKey = sofa.stageKey(Space.BOOT, car.value), bounds = bounds)
            SideEffect {
                camera = stage
                pick = { car.value = it }
            }
        }
        fun closeUp() {
            camera.setViewport(800, 1200)
            camera.doubleTap()
            assertTrue(length(camera.render().eye - home.eye) > 1f)
        }
        compose.runOnIdle {
            closeUp()
            initialCar = "second"
        }
        restoration.emulateSavedInstanceStateRestore()
        compose.runOnIdle {
            assertPose(home, camera.render())
            closeUp()
            pick("third")
        }
        compose.runOnIdle { assertPose(home, camera.render()) }
    }
}
