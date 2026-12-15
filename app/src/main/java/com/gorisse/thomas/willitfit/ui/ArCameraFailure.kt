package com.gorisse.thomas.willitfit.ui

import com.google.ar.core.exceptions.CameraNotAvailableException
import java.lang.Thread.UncaughtExceptionHandler
import java.util.concurrent.atomic.AtomicBoolean

/** One failure per session, even when both the native session and its camera worker report it. */
internal class ArCameraFailure(private val report: (Exception) -> Unit) {
    private val reported = AtomicBoolean()

    // Another handler may have kept ours as its delegate. Once detached it must only forward.
    @Volatile private var attached = true

    fun detach() {
        attached = false
    }

    // SceneView catches exceptions from creation/configuration and native resume. Leave
    // installation, permission prompts and other ARCore recovery cards to SceneView.
    fun onSessionFailed(error: Exception) {
        if (error is CameraNotAvailableException || error is SecurityException ||
            error is IllegalArgumentException
        ) {
            if (reported.compareAndSet(false, true)) report(error)
        }
    }

    // Play Services for AR runs its own IO coroutine. A handler on a Compose scope cannot
    // see it. Only intercept the observed Camera2 lookup of a removed device, never main
    // thread failures, arbitrary argument errors, or obfuscated class names as a signal.
    fun workerHandler(previous: UncaughtExceptionHandler) = UncaughtExceptionHandler { thread, error ->
        val lookup = error.cause
        if (attached && thread.name.startsWith("DefaultDispatcher-worker-") &&
            error is IllegalArgumentException && lookup is IllegalArgumentException &&
            lookup.message?.contains("unknown device") == true &&
            lookup.stackTrace.any {
                it.className == "android.hardware.camera2.CameraManager" &&
                    it.methodName == "getCameraCharacteristics"
            }
        ) {
            onSessionFailed(error)
        } else {
            previous.uncaughtException(thread, error)
        }
    }
}
