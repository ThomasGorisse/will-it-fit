package com.gorisse.thomas.willitfit

import android.app.Application
import com.gorisse.thomas.willitfit.fit.CarCatalogue

class WillItFitApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        CarCatalogue.readJson = { assets.open("cars.json").bufferedReader().use { it.readText() } }
    }
}
