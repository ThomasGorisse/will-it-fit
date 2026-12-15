package com.gorisse.thomas.willitfit.ui

import com.google.ar.core.exceptions.CameraNotAvailableException
import com.google.ar.core.exceptions.FatalException
import java.lang.Thread.UncaughtExceptionHandler
import java.util.concurrent.atomic.AtomicBoolean

// On the Pixel 4a the ARCore worker can fail about five seconds after the session reports
// camera loss, even if the user has already left AR. Keep only a deadline after disposal.
private const val CAMERA_LOSS_WINDOW_MS = 15_000L

internal class ArCameraInterceptor(private val elapsedMillis: () -> Long) {
    // Hosts can overlap during navigation and leave in either order. The newest gets the camera.
    private val hosts = linkedSetOf<Host>()
    private var lostUntil = 0L

    inner class Host(private val report: (Exception) -> Unit) {
        private val reported = AtomicBoolean()

        fun attach() {
            synchronized(hosts) { hosts.add(this) }
        }

        fun detach() {
            synchronized(hosts) { hosts.remove(this) }
        }

        fun onSessionFailed(error: Exception) {
            if (error !is CameraNotAvailableException && error !is FatalException &&
                error !is SecurityException && error !is IllegalArgumentException
            ) return

            synchronized(hosts) {
                if (this !in hosts) return
                lostUntil = elapsedMillis() + CAMERA_LOSS_WINDOW_MS
            }
            // SceneView can resume the same session after a busy camera. Only a fatal
            // native failure makes the session unusable and requires a fresh scene.
            if (error is FatalException) reportOnce(error)
        }

        fun reportOnce(error: Exception) {
            if (reported.compareAndSet(false, true)) report(error)
        }
    }

    // Play Services for AR runs its own IO coroutine. Match only the observed Camera2
    // lookup of a removed device, without relying on obfuscated ARCore class names.
    fun workerHandler(previous: UncaughtExceptionHandler) = UncaughtExceptionHandler { thread, error ->
        val handled = thread.name.startsWith("DefaultDispatcher-worker-") &&
            error is IllegalArgumentException && error.isRemovedCameraLookup() && handleCameraLoss(error)
        if (!handled) previous.uncaughtException(thread, error)
    }

    private fun IllegalArgumentException.isRemovedCameraLookup(): Boolean {
        val lookup = cause as? IllegalArgumentException ?: return false
        return lookup.message?.contains("unknown device") == true &&
            lookup.stackTrace.any {
                it.className == "android.hardware.camera2.CameraManager" &&
                    it.methodName == "getCameraCharacteristics"
            }
    }

    private fun handleCameraLoss(error: IllegalArgumentException): Boolean {
        val host = synchronized(hosts) {
            val current = hosts.lastOrNull() ?: return elapsedMillis() < lostUntil
            lostUntil = elapsedMillis() + CAMERA_LOSS_WINDOW_MS
            current
        }
        host.reportOnce(error)
        return true
    }
}
