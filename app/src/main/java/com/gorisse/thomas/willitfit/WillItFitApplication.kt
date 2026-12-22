package com.gorisse.thomas.willitfit

import android.app.Application
import android.os.SystemClock
import com.gorisse.thomas.willitfit.fit.CarCatalogue
import com.gorisse.thomas.willitfit.ui.ArCameraInterceptor

internal val arCameraInterceptor = ArCameraInterceptor(SystemClock::elapsedRealtime)

class WillItFitApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        Thread.getDefaultUncaughtExceptionHandler()?.let { previous ->
            Thread.setDefaultUncaughtExceptionHandler(arCameraInterceptor.workerHandler(previous))
        }
        CarCatalogue.readJson = { assets.open("cars.json").bufferedReader().use { it.readText() } }
        CarCatalogue.preloadAsync()
    }
}
