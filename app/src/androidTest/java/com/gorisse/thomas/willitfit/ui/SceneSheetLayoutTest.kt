package com.gorisse.thomas.willitfit.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.gorisse.thomas.willitfit.fit.LengthUnit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class SceneSheetLayoutTest {
    @get:Rule val compose = createComposeRule()

    @Test fun wrappedFloorLabelClearsThePreviousOutlineAtDoubleFontScale() {
        val floor = "Longueur au sol · sièges arrière rabattus"
        compose.setContent {
            val density = Density(LocalDensity.current.density, fontScale = 2f)
            CompositionLocalProvider(LocalDensity provides density) {
                WillItFitTheme {
                    Column(Modifier.width(361.dp)) {
                        LengthFields(listOf("Hauteur · estimé"), listOf(70f), LengthUnit.CM,
                            onChange = { _, _ -> }, modifier = Modifier.testTag("height"))
                        LengthFields(listOf(floor), listOf(168f), LengthUnit.CM,
                            onChange = { _, _ -> }, modifier = Modifier.padding(vertical = 8.dp))
                    }
                }
            }
        }
        val height = compose.onNodeWithTag("height").getUnclippedBoundsInRoot()
        val label = compose.onNodeWithText(floor, useUnmergedTree = true).getUnclippedBoundsInRoot()
        assertTrue("Label at $label overlaps field at $height", label.top > height.bottom)
    }

    @Test fun stageKeepsItsSizeAndTheLastRowClearsTheLargerInset() {
        val sheet = SceneSheet()
        val keyboard = mutableIntStateOf(0)
        val nav = with(compose.density) { 24.dp.roundToPx() }
        val cap = with(compose.density) { 240.dp.roundToPx() }
        var stageHeight = 0
        var stageTop = 0f
        var sheetBottom = 0f
        var lastBottom = 0f
        compose.setContent {
            Box(Modifier.height(400.dp).fillMaxWidth().onGloballyPositioned {
                sheetBottom = it.positionInRoot().y + it.size.height
            }) {
                Spacer(sheet.sceneModifier.fillMaxSize().onGloballyPositioned {
                    stageHeight = it.size.height
                    stageTop = it.positionInRoot().y
                })
                val form = sheet.formModifier(
                    maxHeight = 240.dp,
                    navigation = WindowInsets(bottom = nav),
                    ime = WindowInsets(bottom = keyboard.intValue),
                )
                Column(Modifier.align(Alignment.BottomCenter).then(form)) {
                    Spacer(Modifier.height(400.dp))
                    Spacer(Modifier.fillMaxWidth().height(40.dp).testTag("last").onGloballyPositioned {
                        lastBottom = it.positionInRoot().y + it.size.height
                    })
                }
            }
        }
        compose.waitForIdle()
        val initialHeight = stageHeight
        val initialTop = stageTop
        for (height in listOf(0, 40, 120, 40, 0)) {
            val inset = with(compose.density) { height.dp.roundToPx() }
            compose.runOnIdle { keyboard.intValue = inset }
            compose.onNodeWithTag("last").performScrollTo()
            compose.runOnIdle {
                assertEquals(cap, sheet.restingHeight)
                assertEquals(initialHeight, stageHeight)
                assertEquals(maxOf(nav, inset).toFloat(), sheetBottom - lastBottom, 1f)
                // At 120 dp the sheet rises by 64 dp, so the stage moves up by half.
                val shift = if (height == 120) with(compose.density) { 32.dp.toPx() } else 0f
                assertEquals(initialTop - shift, stageTop, 1f)
            }
        }
    }
}
