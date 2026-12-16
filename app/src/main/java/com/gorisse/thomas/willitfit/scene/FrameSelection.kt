package com.gorisse.thomas.willitfit.scene

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import kotlinx.coroutines.delay

/**
 * SceneView calls this inside the frame clock, before Compose recomposes the sheet.
 * A superseded request, a late frame after timeout or a disposed surface cannot publish.
 */
@Composable
internal fun rememberFrameCommit(request: Any, timeoutMs: Long, publish: () -> Unit): () -> Unit {
    val commit = remember(request) { FrameCommit(publish) }
    DisposableEffect(commit) { onDispose { commit.cancel() } }
    LaunchedEffect(commit) {
        delay(timeoutMs)
        commit()
    }
    return commit
}

private class FrameCommit(private val publish: () -> Unit) : () -> Unit {
    private var pending = true

    fun cancel() { pending = false }

    override fun invoke() {
        if (!pending) return
        pending = false
        publish()
    }
}

internal class FrameSelection<T>(val shown: T, val onFrame: (() -> Unit)?)

/** A pick changes the key. Typing into the same selection keeps drafts and validation live. */
@Composable
internal fun <T : Any> rememberFrameSelection(
    requested: T,
    selectionKey: Any,
    waitForScene: Boolean,
    timeoutMs: Long,
): FrameSelection<T> {
    var shown by remember { mutableStateOf(selectionKey to requested) }
    if (!waitForScene || selectionKey == shown.first) {
        SideEffect { shown = selectionKey to requested }
        return FrameSelection(requested, null)
    }
    val next = selectionKey to requested
    val commit = rememberFrameCommit(next, timeoutMs) { shown = next }
    return FrameSelection(shown.second, commit)
}
