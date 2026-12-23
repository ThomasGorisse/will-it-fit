package com.gorisse.thomas.willitfit.scene

import androidx.compose.ui.unit.IntSize
import org.junit.Assert.assertEquals
import org.junit.Test

class VisibleViewAspectTest {
    @Test fun horizontalAndVerticalPaddingReduceTheVisibleArea() {
        assertEquals(398f / 750f, visibleViewAspect(IntSize(750, 830), 352f, 80f), 0.0001f)
        assertEquals(860f / 650f, visibleViewAspect(IntSize(1280, 800), 420f, 150f), 0.0001f)
        assertEquals(412f / 400f, visibleViewAspect(IntSize(412, 915), 0f, 515f), 0.0001f)
        assertEquals(0.6f, visibleViewAspect(IntSize.Zero, 0f, 0f), 0f)
    }
}
