package com.gorisse.thomas.willitfit.qa

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import java.io.File
import kotlin.concurrent.thread

/**
 * Debug builds only: copies the AR clip bundled in the debug assets (`ar/ar.mp4`, downloaded by
 * CI before the build, never committed) to the app's external files folder, where
 * `--es ar_playback_file` reads it. On the CI emulator (API 30) neither `adb push` nor `run-as`
 * can write there, so the app writes it itself:
 *
 *   adb shell am broadcast -n <package>/com.gorisse.thomas.willitfit.qa.ArClipDebugReceiver
 *
 * Logs `ARClip ready <path> <bytes>` under the `ARReplay` tag, or why it could not.
 */
class ArClipDebugReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val pending = goAsync()
        thread(name = "ar-clip-copy") {
            try {
                val target = File(context.getExternalFilesDir(null), "ar.mp4")
                val bytes = runCatching { context.assets.openFd(ASSET).use { it.length } }.getOrNull()
                when {
                    bytes == null -> Log.i(TAG, "ARClip none: no $ASSET in this build")
                    target.length() == bytes -> Log.i(TAG, "ARClip ready ${target.absolutePath} $bytes")
                    else -> {
                        val tmp = File(target.parentFile, "ar.mp4.tmp")
                        context.assets.open(ASSET).use { input -> tmp.outputStream().use { input.copyTo(it) } }
                        if (!tmp.renameTo(target)) tmp.delete()
                        Log.i(TAG, "ARClip ready ${target.absolutePath} ${target.length()}")
                    }
                }
            } catch (e: Exception) {
                Log.w(TAG, "ARClip failed: $e")
            } finally {
                pending.finish()
            }
        }
    }

    private companion object {
        const val ASSET = "ar/ar.mp4"
        const val TAG = "ARReplay"
    }
}
