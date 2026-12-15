package com.gorisse.thomas.willitfit.ui

import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import com.google.ar.core.exceptions.CameraNotAvailableException
import com.google.ar.core.exceptions.FatalException
import com.gorisse.thomas.willitfit.instrumentedTestRule
import io.github.sceneview.ar.ARCoreAvailabilityOverlayTags
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Rule
import org.junit.Test

class ArCameraHostTest {
    private val compose = createComposeRule()
    @get:Rule val rules = instrumentedTestRule(compose)

    @Test fun busyResumeKeepsTheSceneAndFatalFailureRequiresRetry() {
        val visible = mutableStateOf(true)
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        var starts = 0
        var closes = 0
        lateinit var fail: (Exception) -> Unit
        compose.setContent {
            if (visible.value) ArCameraHost(onBack = { visible.value = false }) { onFailed ->
                DisposableEffect(Unit) {
                    starts++
                    fail = onFailed
                    onDispose { closes++ }
                }
            }
        }
        compose.runOnIdle { fail(CameraNotAvailableException()) }
        val retry = compose.onNodeWithTag(ARCoreAvailabilityOverlayTags.ACTION)
        retry.assertDoesNotExist()
        compose.runOnIdle {
            assertSame(previous, Thread.getDefaultUncaughtExceptionHandler())
            assertEquals(1, starts)
            assertEquals(0, closes)
            fail(FatalException())
        }
        retry.assertIsDisplayed()
        compose.runOnIdle {
            assertEquals(1, starts)
            assertEquals(1, closes)
        }
        retry.performClick()
        compose.runOnIdle {
            assertEquals(2, starts)
            assertEquals(1, closes)
            visible.value = false
        }
        compose.runOnIdle {
            assertEquals(2, closes)
            assertSame(previous, Thread.getDefaultUncaughtExceptionHandler())
        }
    }
}
