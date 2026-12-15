package com.gorisse.thomas.willitfit.ui

import android.os.Handler
import android.os.Looper
import android.util.Log
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.sceneview.ar.ARCoreAvailability
import io.github.sceneview.ar.ARCoreAvailabilityOverlay
import io.github.sceneview.ar.ARCoreAvailabilityState

@Composable
internal fun ArCameraHost(
    onBack: () -> Unit,
    scene: @Composable (onSessionFailed: (Exception) -> Unit) -> Unit,
) {
    var attempt by remember { mutableIntStateOf(0) }
    // A queued report from a disposed attempt must never take down its replacement.
    var failed by remember(attempt) { mutableStateOf(false) }
    val failure = remember(attempt) {
        val main = Handler(Looper.getMainLooper())
        ArCameraFailure { error ->
            Log.w("ArCamera", "Camera unavailable, closing the AR session", error)
            main.post { failed = true }
        }
    }

    // Register before SceneView starts. Keep this through teardown on the retry card,
    // and never replace a handler installed by someone else while the camera was open.
    DisposableEffect(failure) {
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        val handler = previous?.let(failure::workerHandler)
        if (handler != null) Thread.setDefaultUncaughtExceptionHandler(handler)
        onDispose {
            failure.detach()
            if (handler != null && Thread.getDefaultUncaughtExceptionHandler() === handler) {
                Thread.setDefaultUncaughtExceptionHandler(previous)
            }
        }
    }

    if (!failed) {
        scene(failure::onSessionFailed)
    } else {
        // Removing the entire scene lets its owner pause and close exactly once, including
        // its anchors and camera textures. Only an explicit retry can acquire a new session.
        Box(Modifier.fillMaxSize()) {
            ARCoreAvailabilityOverlay(ARCoreAvailabilityState(ARCoreAvailability.SessionFailed) { attempt++ })
            StatusBarScrim()
            OverlayBackButton(onClick = onBack, modifier = Modifier.statusBarsPadding().padding(12.dp))
        }
    }
}
