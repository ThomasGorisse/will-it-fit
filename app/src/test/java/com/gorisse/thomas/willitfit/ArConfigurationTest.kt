package com.gorisse.thomas.willitfit

import android.content.pm.ActivityInfo
import android.content.res.Configuration
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.w3c.dom.Element

class ArConfigurationTest {
    @Test fun leavingTheCameraUsesTheCurrentThemeInBothDirections() {
        val day = Configuration.UI_MODE_TYPE_NORMAL or Configuration.UI_MODE_NIGHT_NO
        val night = Configuration.UI_MODE_TYPE_NORMAL or Configuration.UI_MODE_NIGHT_YES
        for ((before, after) in listOf(day to night, night to day)) {
            assertTrue(useLightStatusBarIcons(before, arCameraOpen = true))
            assertTrue(useLightStatusBarIcons(after, arCameraOpen = true))
            assertEquals(after == night, useLightStatusBarIcons(after, arCameraOpen = false))
        }
    }

    // Android decides whether to tear down the camera host before any app callback runs.
    @Test fun mainActivityReceivesCameraConfigurationChangesInPlace() {
        val main = listOf(File("src/main"), File("app/src/main")).first { it.isDirectory }
        val manifest = DocumentBuilderFactory.newInstance().newDocumentBuilder()
            .parse(File(main, "AndroidManifest.xml"))
        val activities = manifest.getElementsByTagName("activity")
        val host = (0 until activities.length).map { activities.item(it) as Element }
            .single { it.getAttribute("android:name") == ".MainActivity" }
        val handled = host.getAttribute("android:configChanges").split('|')
        val required = setOf(
            "fontScale", "fontWeightAdjustment", "uiMode", "locale", "layoutDirection",
            "keyboard", "keyboardHidden",
            "density", "screenSize", "smallestScreenSize", "screenLayout", "orientation",
        )
        assertTrue("Camera host would restart for ${required - handled}", handled.containsAll(required))
    }

    @Test fun onlyTheCameraKeepsItsHostForWeightDisplayLanguageAndKeyboardChanges() {
        val changes = listOf(
            ActivityInfo.CONFIG_FONT_WEIGHT_ADJUSTMENT,
            ActivityInfo.CONFIG_KEYBOARD,
            ActivityInfo.CONFIG_KEYBOARD_HIDDEN,
            ActivityInfo.CONFIG_KEYBOARD or ActivityInfo.CONFIG_KEYBOARD_HIDDEN,
            ActivityInfo.CONFIG_DENSITY,
            ActivityInfo.CONFIG_LOCALE,
            ActivityInfo.CONFIG_LAYOUT_DIRECTION,
            ActivityInfo.CONFIG_DENSITY or ActivityInfo.CONFIG_SCREEN_SIZE or
                ActivityInfo.CONFIG_SMALLEST_SCREEN_SIZE or ActivityInfo.CONFIG_SCREEN_LAYOUT,
            ActivityInfo.CONFIG_LOCALE or ActivityInfo.CONFIG_LAYOUT_DIRECTION,
            ActivityInfo.CONFIG_LOCALE or ActivityInfo.CONFIG_UI_MODE,
        )
        for (change in changes) {
            assertFalse(shouldRecreateHost(change, arCameraOpen = true))
            assertTrue(shouldRecreateHost(change, arCameraOpen = false))
        }
    }

    @Test fun resizingStaysInPlaceOnEveryScreen() {
        val resize = listOf(
            ActivityInfo.CONFIG_FONT_SCALE,
            ActivityInfo.CONFIG_SCREEN_SIZE,
            ActivityInfo.CONFIG_SMALLEST_SCREEN_SIZE,
            ActivityInfo.CONFIG_SCREEN_LAYOUT,
            ActivityInfo.CONFIG_ORIENTATION,
        )
        for (change in resize + resize.reduce(Int::or)) {
            assertFalse(shouldRecreateHost(change, arCameraOpen = false))
            assertFalse(shouldRecreateHost(change, arCameraOpen = true))
        }
    }

    @Test fun themeAndUnchangedConfigurationStayInPlaceOnEveryScreen() {
        for (camera in listOf(true, false)) {
            assertFalse(shouldRecreateHost(ActivityInfo.CONFIG_UI_MODE, camera))
            assertFalse(shouldRecreateHost(0, camera))
        }
    }
}
