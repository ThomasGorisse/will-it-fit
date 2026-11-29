package com.gorisse.thomas.willitfit.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

// The scheme from one source colour, deep teal #1F6F78.
private val Light = lightColorScheme(
    primary = Color(0xFF00696F), onPrimary = Color.White,
    primaryContainer = Color(0xFF9DF0F7), onPrimaryContainer = Color(0xFF002022),
    secondary = Color(0xFF4A6365), onSecondary = Color.White,
    secondaryContainer = Color(0xFFCCE8EA), onSecondaryContainer = Color(0xFF051F21),
    // Warm paper surfaces, as in the target: the teal reads better on them than on mint.
    surface = Color(0xFFFAF7F2), onSurface = Color(0xFF1C1B1A),
    surfaceContainerLowest = Color.White, surfaceContainerLow = Color(0xFFF8F4EE),
    surfaceContainer = Color(0xFFF2EDE6), surfaceContainerHigh = Color(0xFFEDE7DF),
    surfaceContainerHighest = Color(0xFFE7E1D8),
    onSurfaceVariant = Color(0xFF3F4949), outline = Color(0xFF6F7979), outlineVariant = Color(0xFFBEC8C9),
)

private val Dark = darkColorScheme(
    primary = Color(0xFF80D4DB), onPrimary = Color(0xFF00363A),
    primaryContainer = Color(0xFF004F54), onPrimaryContainer = Color(0xFF9DF0F7),
    secondary = Color(0xFFB1CBCE), onSecondary = Color(0xFF1B3436),
    secondaryContainer = Color(0xFF324B4D), onSecondaryContainer = Color(0xFFCCE8EA),
    surface = Color(0xFF0E1415), onSurface = Color(0xFFDEE4E4),
    surfaceContainerLowest = Color(0xFF090F10), surfaceContainerLow = Color(0xFF171D1E),
    surfaceContainer = Color(0xFF1B2122), surfaceContainerHigh = Color(0xFF252B2C),
    surfaceContainerHighest = Color(0xFF303637),
    onSurfaceVariant = Color(0xFFBEC8C9), outline = Color(0xFF899393), outlineVariant = Color(0xFF3F4949),
)

/**
 * The 2026 palette (Dieter Rams warm stone, one industrial vermilion), the same tokens as the iOS
 * app's `Ink`: the fit screens (door, boot, hallway, lift), their sheet and the AR overlay speak it.
 * Emerald is the "yes, it fits" badge and nothing else.
 */
object Palette2026 {
    val WarmStone = Color(0xFFF4F3EF)
    val DeepGraphite = Color(0xFF111214)
    val Vermilion = Color(0xFFEA580C)
    val EmeraldLight = Color(0xFF059669)
    val EmeraldDark = Color(0xFF34D399)

    // The 3D stage's wall behind the sheet, as a material: the scene's sun and night lamp darken
    // it, so night starts lighter than graphite to land on it (a #26282C wall rendered pitch black).
    val StageLight = Color(0xFFE9E6DE)
    val StageDark = Color(0xFF5A5D63)

    // The object's footprint on the drawn hallway plan: neutral ink, where it was the brand teal.
    val PlanObjectLight = Color(0xFF55585F)
    val PlanObjectDark = Color(0xFF8E929A)
}

/** Semantic colours the charter adds to M3: emerald for "it goes through", and only that. */
object FitColors {
    @Composable fun success(): Color = if (isSystemInDarkTheme()) Palette2026.EmeraldDark else Palette2026.EmeraldLight
}

private val FitLight = Light.copy(
    primary = Palette2026.Vermilion, onPrimary = Color.White,
    primaryContainer = Color(0xFFFFDBCB), onPrimaryContainer = Color(0xFF3A1300),
    // Segmented buttons and the round tonal buttons: neutral stone, vermilion ink. No teal, no brown.
    secondary = Color(0xFF55585F), onSecondary = Color.White,
    secondaryContainer = Color(0xFFE4E2DB), onSecondaryContainer = Color(0xFF9A3412),
    background = Palette2026.WarmStone, onBackground = Color(0xFF141517),
    surface = Palette2026.WarmStone, onSurface = Color(0xFF141517),
    surfaceContainerLowest = Color.White, surfaceContainerLow = Palette2026.WarmStone,
    surfaceContainer = Color(0xFFEDEBE5), surfaceContainerHigh = Color(0xFFE7E5DE),
    surfaceContainerHighest = Color(0xFFE1DED7),
    onSurfaceVariant = Color(0xFF55585F), outline = Color(0xFF7D8088), outlineVariant = Color(0xFFCFCDC6),
)

private val FitDark = Dark.copy(
    primary = Palette2026.Vermilion, onPrimary = Color.White,
    primaryContainer = Color(0xFF7A2A00), onPrimaryContainer = Color(0xFFFFDBCB),
    secondary = Color(0xFFC5C7CD), onSecondary = Color(0xFF2B2C30),
    secondaryContainer = Color(0xFF2B2C30), onSecondaryContainer = Color(0xFFFDBA8C),
    background = Palette2026.DeepGraphite, onBackground = Color(0xFFF2F1ED),
    surface = Palette2026.DeepGraphite, onSurface = Color(0xFFF2F1ED),
    surfaceContainerLowest = Color(0xFF0B0C0D), surfaceContainerLow = Palette2026.DeepGraphite,
    surfaceContainer = Color(0xFF1A1B1E), surfaceContainerHigh = Color(0xFF222326),
    surfaceContainerHighest = Color(0xFF2B2C30),
    onSurfaceVariant = Color(0xFF9FA3AB), outline = Color(0xFF6E727A), outlineVariant = Color(0xFF34363B),
)

/**
 * The fit screens and the AR overlay in the 2026 palette. The home screen's 3D room keeps its own
 * colours; only what this wraps changes.
 */
@Composable
fun Palette2026Theme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (isSystemInDarkTheme()) FitDark else FitLight,
        typography = MaterialTheme.typography, shapes = MaterialTheme.shapes, content = content,
    )
}

@Composable
fun WillItFitTheme(content: @Composable () -> Unit) {
    val dark = isSystemInDarkTheme()
    // The brand teal on every phone, not the wallpaper's colours: the furniture, the buttons
    // and the store captures all speak the same colour.
    val scheme = if (dark) Dark else Light
    MaterialTheme(colorScheme = scheme, content = content)
}
