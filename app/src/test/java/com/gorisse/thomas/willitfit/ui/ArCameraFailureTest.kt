package com.gorisse.thomas.willitfit.ui

import com.google.ar.core.exceptions.CameraNotAvailableException
import com.google.ar.core.exceptions.FatalException
import java.util.concurrent.CancellationException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class ArCameraFailureTest {
    private val worker = Thread("DefaultDispatcher-worker-5")
    private var now = 0L
    private val interceptor = ArCameraInterceptor { now }
    private val reports = mutableListOf<Exception>()
    private val host = interceptor.Host { reports += it }
    private val delegated = mutableListOf<Pair<Thread, Throwable>>()
    private val handler = interceptor.workerHandler { thread, error -> delegated += thread to error }

    private fun removedCamera(
        method: String = "getCameraCharacteristics",
        message: String = "getCameraCharacteristics:784: Unable to retrieve camera characteristics for unknown device 0",
        owner: String = "android.hardware.camera2.CameraManager",
    ) = IllegalArgumentException("Unrecognized exception.", IllegalArgumentException(message).apply {
        stackTrace = arrayOf(StackTraceElement(owner, method, "CameraManager.java", 650))
    })

    @Test fun delayedWorkerAfterBackIsHandledOnlyInsideTheOriginalLossWindow() {
        host.attach()
        host.onSessionFailed(CameraNotAvailableException())
        now = 1_000
        host.detach()
        now = 5_000
        handler.uncaughtException(worker, removedCamera())
        assertTrue(reports.isEmpty())
        assertTrue(delegated.isEmpty())

        now = 15_000
        val late = removedCamera()
        handler.uncaughtException(worker, late)
        assertSame(late, delegated.single().second)
    }

    private fun reopenAfterCameraLoss() {
        val previous = interceptor.Host { error("Disposed host was notified") }
        previous.attach()
        previous.onSessionFailed(CameraNotAvailableException())
        previous.detach()
        now = 1_000
        host.attach()
    }

    @Test fun delayedWorkerAfterReopeningArDoesNotCloseTheReplacement() {
        reopenAfterCameraLoss()
        now = 5_000
        handler.uncaughtException(worker, removedCamera())
        assertTrue(reports.isEmpty())
        assertTrue(delegated.isEmpty())

        // Absorbing the old error must not extend the original window.
        now = 15_000
        val fresh = removedCamera()
        handler.uncaughtException(worker, fresh)
        assertSame(fresh, reports.single())
        assertTrue(delegated.isEmpty())
    }

    @Test fun replacementCanReportItsOwnLossInsideThePreviousWindow() {
        reopenAfterCameraLoss()
        host.onSessionFailed(CameraNotAvailableException())

        now = 5_000
        val error = removedCamera()
        handler.uncaughtException(worker, error)
        assertSame(error, reports.single())
        assertTrue(delegated.isEmpty())
    }

    @Test fun pendingLossStaysWithItsOwnerWhileScenesOverlap() {
        host.attach()
        host.onSessionFailed(CameraNotAvailableException())
        val newer = interceptor.Host { error("Healthy scene was closed") }
        newer.attach()

        val error = removedCamera()
        handler.uncaughtException(worker, error)
        assertSame(error, reports.single())
        assertTrue(delegated.isEmpty())
    }

    @Test fun noGracePeriodBeforeArOrAfterAnOrdinaryExit() {
        val error = removedCamera()
        handler.uncaughtException(worker, error)
        host.attach()
        host.onSessionFailed(IllegalStateException())
        host.detach()
        host.onSessionFailed(CameraNotAvailableException())
        handler.uncaughtException(worker, error)
        assertEquals(listOf(worker to error, worker to error), delegated)
        assertTrue(reports.isEmpty())
    }

    @Test fun overlappingHostsCanLeaveInEitherOrder() {
        val other = interceptor.Host { error("Disposed host was notified") }
        val third = interceptor.Host { error("Disposed host was notified") }
        other.attach()
        host.attach()
        other.detach()
        third.attach()
        third.detach()

        val error = removedCamera()
        handler.uncaughtException(worker, error)
        assertSame(error, reports.single())
        assertTrue(delegated.isEmpty())

        host.detach()
        now = 15_000
        handler.uncaughtException(worker, error)
        assertSame(error, delegated.single().second)
    }

    @Test fun workerOnlyClosesTheNewestActiveScene() {
        val older = interceptor.Host { error("Earlier scene was closed") }
        older.attach()
        host.attach()
        val error = removedCamera()
        handler.uncaughtException(worker, error)
        assertSame(error, reports.single())
        host.detach()
        older.detach()

        now = 5_000
        handler.uncaughtException(worker, removedCamera())
        assertTrue(delegated.isEmpty())
    }

    @Test fun cameraWorkerAndFatalFailureReportOnlyOnceInEitherOrder() {
        host.attach()
        val error = removedCamera()
        handler.uncaughtException(worker, error)
        host.onSessionFailed(FatalException())
        handler.uncaughtException(worker, removedCamera())
        assertSame(error, reports.single())
        host.detach()

        val second = interceptor.Host { reports += it }
        second.attach()
        val fatal = FatalException()
        second.onSessionFailed(fatal)
        handler.uncaughtException(worker, error)
        second.detach()
        now = 5_000
        handler.uncaughtException(worker, error)
        assertEquals(listOf(error, fatal), reports)
        assertTrue(delegated.isEmpty())
    }

    @Test fun unrelatedCrashesReachThePreviousHandlerWithTheOriginalThreadAndError() {
        host.attach()
        val cases = listOf(
            Thread("main") to removedCamera(),
            worker to IllegalArgumentException("unknown device"),
            worker to removedCamera("openCamera"),
            worker to removedCamera(owner = "OtherCameraManager"),
            worker to removedCamera(message = "invalid argument"),
            worker to IllegalStateException(removedCamera()),
            worker to AssertionError("unrelated"),
            worker to CancellationException(),
        )
        cases.forEach { (thread, error) -> handler.uncaughtException(thread, error) }
        assertEquals(cases, delegated)
        assertTrue(reports.isEmpty())
    }

    @Test fun recoverableFailuresKeepTheSessionUntilTheWorkerActuallyFails() {
        host.attach()
        host.onSessionFailed(CameraNotAvailableException())
        host.onSessionFailed(IllegalArgumentException())
        host.onSessionFailed(SecurityException())
        host.onSessionFailed(CancellationException())
        assertTrue(reports.isEmpty())
        val error = removedCamera()
        handler.uncaughtException(worker, error)
        assertSame(error, reports.single())
    }
}
