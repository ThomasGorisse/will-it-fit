package com.gorisse.thomas.willitfit.ui

import android.app.Activity
import android.net.ConnectivityManager
import android.net.Network
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import io.github.sceneview.ar.ARCoreAvailability
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.core.view.WindowCompat
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.gorisse.thomas.willitfit.R

/**
 * What the AR screens draw over the camera (the studio's "over media" chrome). The picture can be
 * a white wall in sunlight or a dark garage whatever the app's theme, so the overlay never takes
 * the theme's colours: white on a smoked #CC121419 glass with a double hairline (white inside,
 * black outside), readable at night as on a white wall, light or dark mode.
 */
object ArOverlay {
    /**
     * Behind a control, a chip, a hint: the studio's 80 % smoked glass (#CC121419), in Will It
     * Fit's warm basalt rather than the cold slate (relecture Gemini, 29/11) — same opacity, so
     * the same ≥ 12:1 for white text on a white wall.
     */
    val Scrim = Color(0xCC131210)
    /** Behind a title, a hint or a dimension tag. */
    val Label = Scrim
    /** Behind a card with several lines and buttons: a little denser, for body text. */
    val Card = Color(0xF0131210)
    val Content = StudioTokens.OverMedia.Content
    val ContentMuted = StudioTokens.OverMedia.ContentMuted
    val ContentDisabled = Color.White.copy(alpha = 0.42f)
    val Success = WifPalette.Dark.success
    /** The two hairlines of every surface over the camera. */
    val EdgeInner = BorderStroke(StudioTokens.OverMedia.EdgeWidth, StudioTokens.OverMedia.EdgeInner)
    val EdgeOuter = BorderStroke(StudioTokens.OverMedia.EdgeWidth, StudioTokens.OverMedia.EdgeOuter)
}

/**
 * The glass of a surface over the camera: [color] in [shape], a 1 dp black hairline outside and a
 * 1 dp white one just inside it (WCAG 1.4.11 ≥ 3:1 on a white wall as in the dark).
 */
fun Modifier.overMedia(shape: Shape, color: Color = ArOverlay.Scrim): Modifier =
    this.clip(shape)
        .background(color, shape)
        .border(ArOverlay.EdgeOuter, shape)
        .padding(StudioTokens.OverMedia.EdgeWidth)
        .border(ArOverlay.EdgeInner, shape)

/** A box of [ArOverlay] glass, white content. */
@Composable
fun OverMediaSurface(
    modifier: Modifier = Modifier,
    shape: Shape = StudioTokens.Shape.Sm,
    color: Color = ArOverlay.Scrim,
    content: @Composable BoxScope.() -> Unit,
) {
    CompositionLocalProvider(LocalContentColor provides ArOverlay.Content) {
        Box(modifier.overMedia(shape, color), content = content)
    }
}

/**
 * The status bar's veil, confined to its inset: the clock and the battery stay readable on a white
 * wall, and nothing else of the picture darkens.
 */
@Composable
fun BoxScope.StatusBarScrim() {
    // White clock and battery on the veil, light theme included: dark icons on it were unreadable.
    val view = LocalView.current
    DisposableEffect(view) {
        val window = (view.context as? Activity)?.window
        val controller = window?.let { WindowCompat.getInsetsController(it, view) }
        val wasLight = controller?.isAppearanceLightStatusBars
        controller?.isAppearanceLightStatusBars = false
        onDispose { if (wasLight != null) controller.isAppearanceLightStatusBars = wasLight }
    }
    Box(
        Modifier.align(Alignment.TopCenter).fillMaxWidth()
            .windowInsetsTopHeight(WindowInsets.statusBars)
            .background(StudioTokens.OverMedia.StatusBarScrim),
    )
}

/** The one back button of every camera screen: a 48 dp glass disc, a white arrow. */
@Composable
fun OverlayBackButton(onClick: () -> Unit, modifier: Modifier = Modifier) {
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = Color.Transparent,
        contentColor = ArOverlay.Content,
        modifier = modifier.size(StudioTokens.Space.TouchMin).overMedia(CircleShape),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(Icons.AutoMirrored.Outlined.ArrowBack, stringResource(R.string.action_back))
        }
    }
}

/**
 * The AR toolbar (component 6): one floating 60 dp glass pill, 6 dp inside, 28 dp corners, at
 * most four 48 dp controls. It replaces the separate discs that each had to hold their own on the
 * picture.
 */
@Composable
fun ArToolbar(modifier: Modifier = Modifier, content: @Composable RowScope.() -> Unit) {
    val shape = RoundedCornerShape(StudioTokens.Component.ArDockRadius)
    CompositionLocalProvider(LocalContentColor provides ArOverlay.Content) {
        Row(
            // No drop shadow: through the smoked glass it drew a dark band across the bar
            // (Pixel 4a). The double hairline lifts it off any picture.
            modifier
                .overMedia(shape)
                .heightIn(min = StudioTokens.Component.ArDockHeight - StudioTokens.OverMedia.EdgeWidth * 2)
                .padding(StudioTokens.Component.ArDockPadding - StudioTokens.OverMedia.EdgeWidth),
            horizontalArrangement = Arrangement.spacedBy(StudioTokens.Space.Md),
            verticalAlignment = Alignment.CenterVertically,
            content = content,
        )
    }
}

/**
 * A 48 dp control in the [ArToolbar], its corners concentric with the bar's (22 dp). [active]
 * uses the neutral inverse pair of the dark overlay. Disabled, the icon fades: the bar stays put.
 */
@Composable
fun OverlayIconButton(
    onClick: () -> Unit,
    icon: ImageVector,
    label: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    active: Boolean = false,
) {
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(StudioTokens.Component.ArDockItemRadius),
        color = if (active) WifPalette.Dark.inverseSurface else Color.Transparent,
        contentColor = when {
            !enabled -> ArOverlay.ContentDisabled
            active -> WifPalette.Dark.inverseOnSurface
            else -> ArOverlay.Content
        },
        modifier = modifier.size(StudioTokens.Component.ArDockItemSize),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(icon, label, Modifier.size(StudioTokens.Component.ArDockIconSize))
        }
    }
}

/**
 * The camera-app shutter, sized for the [ArToolbar]: a white disc in a white ring, 48 dp. Disabled,
 * ring and disc fade. [icon], if any, sits in the disc in basalt.
 */
@Composable
fun OverlayShutter(enabled: Boolean, label: String, onClick: () -> Unit, icon: ImageVector? = null) {
    val white = if (enabled) Color.White else Color.White.copy(alpha = 0.40f)
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = CircleShape,
        color = Color.Transparent,
        border = BorderStroke(3.dp, white),
        modifier = Modifier.size(StudioTokens.Component.ArDockItemSize).semantics { contentDescription = label },
    ) {
        Box(Modifier.padding(6.dp)) {
            Surface(shape = CircleShape, color = white, modifier = Modifier.fillMaxSize()) {
                if (icon != null) Box(contentAlignment = Alignment.Center) {
                    Icon(icon, null, tint = WifPalette.Dark.background, modifier = Modifier.size(20.dp))
                }
            }
        }
    }
}

/**
 * The measure chip (component 2): one 32 dp glass pill, `1:1 · 87 × 37 × 33 in` in tabular
 * monospace. The dot and the `1:1` turn green when the object stands at its real size.
 */
@Composable
fun MeasureChip(
    dimensions: String,
    modifier: Modifier = Modifier,
    realSize: Boolean = true,
    description: String? = null,
) {
    val style = StudioTokens.Type.MetricMono
    val status = if (realSize) ArOverlay.Success else ArOverlay.Content
    OverMediaSurface(
        modifier = modifier
            .heightIn(min = StudioTokens.Component.MeasureChipHeight)
            .then(if (description != null) Modifier.clearAndSetSemantics { contentDescription = description } else Modifier),
        shape = StudioTokens.Shape.Pill,
    ) {
        Row(
            Modifier.align(Alignment.Center).padding(horizontal = StudioTokens.Component.MeasureChipPaddingH - 1.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.size(StudioTokens.Component.MeasureChipDotSize).background(status, CircleShape))
            Spacer(Modifier.width(StudioTokens.Space.Sm))
            Text(
                buildAnnotatedString {
                    if (realSize) withStyle(SpanStyle(color = status, fontWeight = FontWeight.SemiBold)) { append("1:1") }
                    withStyle(SpanStyle(color = ArOverlay.Content)) { append(if (realSize) " · " else "") }
                    append(dimensions)
                },
                style = style,
                color = ArOverlay.Content,
                maxLines = 2,
            )
        }
    }
}

internal fun ARCoreAvailability?.offersManualEntry(): Boolean =
    this == ARCoreAvailability.CheckFailed || this == ARCoreAvailability.Unsupported

internal fun arUnavailableDetail(state: ARCoreAvailability?, offline: Boolean): Int =
    if (state == ARCoreAvailability.CheckFailed && offline) R.string.ar_offline_detail else R.string.ar_unsupported_detail

@Composable
private fun isOffline(): Boolean {
    val manager = LocalContext.current.getSystemService(ConnectivityManager::class.java) ?: return false
    val offline by produceState(manager.activeNetwork == null, manager) {
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) { value = false }
            override fun onLost(network: Network) { value = manager.activeNetwork == null }
        }
        manager.registerDefaultNetworkCallback(callback)
        value = manager.activeNetwork == null
        awaitDispose { manager.unregisterNetworkCallback(callback) }
    }
    return offline
}

@Composable
internal fun ManualArCard(availability: ARCoreAvailability?, onBack: () -> Unit) {
    val detail = arUnavailableDetail(availability, offline = availability == ARCoreAvailability.CheckFailed && isOffline())
    Box(Modifier.fillMaxSize().background(Color.Black).pointerInput(Unit) { detectTapGestures {} },
        contentAlignment = Alignment.Center) {
        OverMediaSurface(modifier = Modifier.padding(24.dp), shape = StudioTokens.Shape.Md, color = ArOverlay.Card) {
            Column(Modifier.padding(20.dp)) {
                Text(stringResource(R.string.ar_unsupported_title),
                    style = StudioTokens.Type.Card)
                Text(stringResource(detail),
                    modifier = Modifier.padding(vertical = 12.dp), style = StudioTokens.Type.Body)
                StudioPrimaryButton(text = stringResource(R.string.ar_back_to_check),
                    onClick = onBack, overMedia = true)
            }
        }
    }
}
