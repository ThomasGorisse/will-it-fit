package com.gorisse.thomas.willitfit.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import com.gorisse.thomas.willitfit.fit.Dimensions
import com.gorisse.thomas.willitfit.fit.Home
import com.gorisse.thomas.willitfit.fit.MovingDayRow

/** Last completed calculation, retained across rotation while the next one is prepared. */
class MyHomeVerdicts : ViewModel() {
    var result by mutableStateOf<Answers?>(null)
        internal set

    data class Answers(val home: Home, val sizes: Set<Dimensions>, val rows: Map<Dimensions, MovingDayRow>)
}
