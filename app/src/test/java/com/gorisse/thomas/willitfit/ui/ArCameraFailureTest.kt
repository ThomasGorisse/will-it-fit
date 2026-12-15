package com.gorisse.thomas.willitfit.ui

import com.google.ar.core.exceptions.CameraNotAvailableException
import java.util.concurrent.CancellationException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test

class ArCameraFailureTest {
    private val worker = Thread("DefaultDispatcher-worker-5")
    private val reports = mutableListOf<Exception>()
    private val failure = ArCameraFailure { reports += it }
    private val delegated = mutableListOf<Pair<Thread, Throwable>>()
    private val handler = failure.workerHandler { thread, error -> delegated += thread to error }

    private fun removedCamera(method: String = "getCameraCharacteristics") =
        IllegalArgumentException("Unrecognized exception.", IllegalArgumentException(
            "getCameraCharacteristics:784: Unable to retrieve camera characteristics for unknown device 0",
        ).apply {
            stackTrace = arrayOf(
                StackTraceElement("android.hardware.camera2.CameraManager", method, "CameraManager.java", 650),
            )
        })

    @Test fun cameraWorkerAndSessionFailureReportOnlyOnceInEitherOrder() {
        val error = removedCamera()
        handler.uncaughtException(worker, error)
        failure.onSessionFailed(CameraNotAvailableException())
        handler.uncaughtException(worker, removedCamera())
        assertSame(error, reports.single())

        val second = ArCameraFailure { reports += it }
        val resume = SecurityException()
        second.onSessionFailed(resume)
        second.workerHandler(handler).uncaughtException(worker, error)
        assertEquals(listOf(error, resume), reports)
        assertEquals(0, delegated.size)
    }

    @Test fun aHandlerRetainedAfterLeavingArOnlyForwards() {
        val error = removedCamera()
        failure.detach()
        handler.uncaughtException(worker, error)
        assertSame(error, delegated.single().second)
        assertEquals(0, reports.size)
    }

    @Test fun unrelatedCrashesReachThePreviousHandlerWithTheOriginalThreadAndError() {
        val other = Thread("main")
        val cases = listOf(
            other to removedCamera(),
            worker to IllegalArgumentException("unknown device"),
            worker to removedCamera("openCamera"),
            worker to IllegalStateException(removedCamera()),
            worker to AssertionError("unrelated"),
            worker to CancellationException(),
        )
        cases.forEach { (thread, error) -> handler.uncaughtException(thread, error) }
        assertEquals(cases, delegated)
        assertEquals(0, reports.size)
    }

    @Test fun onlyCameraFailuresAtTheSceneBoundaryReplaceTheScene() {
        failure.onSessionFailed(IllegalStateException())
        failure.onSessionFailed(CancellationException())
        assertEquals(0, reports.size)
        val failures = listOf(CameraNotAvailableException(), IllegalArgumentException(), SecurityException())
        failures.forEach { ArCameraFailure { reports += it }.onSessionFailed(it) }
        assertEquals(failures, reports)
    }
}
