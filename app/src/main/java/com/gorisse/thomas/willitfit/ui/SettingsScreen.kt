package com.gorisse.thomas.willitfit.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Straighten
import androidx.compose.material.icons.outlined.ViewInAr
import androidx.compose.material3.TextButton
import com.gorisse.thomas.willitfit.data.PREMIUM_ON
import com.gorisse.thomas.willitfit.data.PremiumState
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.gorisse.thomas.willitfit.BuildConfig
import com.gorisse.thomas.willitfit.R
import com.gorisse.thomas.willitfit.fit.LengthUnit

/** Screen 5, "Settings": units, news and tips, privacy, the ARCore notice, licences. */
@Composable
fun SettingsScreen(
    unit: LengthUnit,
    onUnit: (LengthUnit) -> Unit,
    onBack: () -> Unit,
    newsOn: Boolean = false,
    onNews: (Boolean) -> Unit = {},
    premiumState: PremiumState = PremiumState.UNKNOWN,
    onPremium: () -> Unit = {},
    onManagePremium: () -> Unit = {},
) {
    AppScaffold(title = stringResource(R.string.settings_title), onBack = onBack) { padding ->
        Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.TopCenter) {
            Column(
                Modifier.formWidth().fillMaxSize().verticalScroll(rememberScrollState()).navigationBarsPadding(),
            ) {
                ListItem(
                    leadingContent = { Icon(Icons.Outlined.Straighten, null) },
                    headlineContent = { Text(stringResource(R.string.settings_units)) },
                    supportingContent = {
                        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().padding(top = 12.dp)) {
                            LengthUnit.entries.forEachIndexed { i, u ->
                                SegmentedButton(
                                    selected = u == unit,
                                    onClick = { onUnit(u) },
                                    shape = SegmentedButtonDefaults.itemShape(i, LengthUnit.entries.size),
                                    colors = studioSegmentedColors(),
                                ) {
                                    Text(stringResource(if (u == LengthUnit.CM) R.string.unit_cm else R.string.unit_in))
                                }
                            }
                        }
                    },
                )
                if (PREMIUM_ON) ListItem(
                    leadingContent = { Icon(Icons.Outlined.Lock, null) },
                    headlineContent = { Text(stringResource(R.string.premium_title)) },
                    supportingContent = {
                        Column {
                            Text(stringResource(when (premiumState) {
                                PremiumState.GRANDFATHERED -> R.string.premium_early
                                PremiumState.PURCHASED -> R.string.premium_active
                                PremiumState.UNKNOWN -> R.string.premium_checking
                                PremiumState.FREE -> R.string.premium_inactive
                            }))
                            if (premiumState == PremiumState.PURCHASED) TextButton(onClick = onManagePremium) {
                                Text(stringResource(R.string.premium_manage))
                            } else if (premiumState != PremiumState.GRANDFATHERED) TextButton(onClick = onPremium) {
                                Text(stringResource(R.string.premium_see_offer))
                            }
                        }
                    },
                )
                ListItem(
                    leadingContent = { Icon(Icons.Outlined.Notifications, null) },
                    headlineContent = { Text(stringResource(R.string.news_channel)) },
                    supportingContent = { Text(stringResource(R.string.settings_news_body)) },
                    trailingContent = { Switch(checked = newsOn, onCheckedChange = null, colors = studioSwitchColors()) },
                    modifier = Modifier.toggleable(value = newsOn, role = Role.Switch, onValueChange = onNews),
                )
                HorizontalDivider(Modifier.padding(horizontal = 16.dp))
                ListItem(
                    leadingContent = { Icon(Icons.Outlined.Lock, null) },
                    headlineContent = { Text(stringResource(R.string.settings_privacy_title)) },
                    supportingContent = {
                        val uriHandler = LocalUriHandler.current
                        Column {
                            Text(stringResource(R.string.settings_privacy))
                            if (PREMIUM_ON) Text(stringResource(R.string.premium_privacy))
                            Text(
                                linkText(stringResource(R.string.settings_privacy_policy), PRIVACY_POLICY_URL, MaterialTheme.colorScheme.onSurface) { url ->
                                    runCatching { uriHandler.openUri(url) }
                                },
                                modifier = Modifier.padding(top = 4.dp),
                            )
                        }
                    },
                )
                // Required by Google next to the privacy line: the AR camera runs on ARCore.
                ListItem(
                    leadingContent = { Icon(Icons.Outlined.ViewInAr, null) },
                    headlineContent = { Text(stringResource(R.string.settings_arcore_title)) },
                    supportingContent = {
                        val uriHandler = LocalUriHandler.current
                        // A phone without a browser: the tap does nothing rather than crash the app.
                        Text(arCoreNoticeText(MaterialTheme.colorScheme.onSurface) { url -> runCatching { uriHandler.openUri(url) } })
                    },
                )
                ListItem(
                    leadingContent = { Icon(Icons.Outlined.Code, null) },
                    headlineContent = { Text(stringResource(R.string.settings_licenses)) },
                    supportingContent = { Text(stringResource(R.string.settings_licenses_body)) },
                )
                ListItem(
                    leadingContent = { Icon(Icons.Outlined.Info, null) },
                    headlineContent = { Text(stringResource(R.string.settings_about)) },
                    supportingContent = {
                        Text(stringResource(R.string.settings_version, BuildConfig.VERSION_NAME), style = MaterialTheme.typography.bodyMedium)
                    },
                )
            }
        }
    }
}

/** The app's privacy policy, the one the Play listing points to. */
const val PRIVACY_POLICY_URL = "https://thomasgorisse.github.io/willitfit/privacy/"

private fun linkStyles(color: Color) = TextLinkStyles(SpanStyle(color = color, textDecoration = TextDecoration.Underline))

/** [text] as one link to [url]; a tap calls [open]. */
private fun linkText(text: String, url: String, linkColor: Color, open: (String) -> Unit): AnnotatedString =
    buildAnnotatedString {
        append(text)
        addLink(LinkAnnotation.Url(url, linkStyles(linkColor)) { open(url) }, 0, text.length)
    }

/** [ArCoreNotice.TEXT] with its links, underlined in the theme's strong text colour; a tap calls [open]. */
private fun arCoreNoticeText(linkColor: Color, open: (String) -> Unit): AnnotatedString = buildAnnotatedString {
    append(ArCoreNotice.TEXT)
    val styles = linkStyles(linkColor)
    ArCoreNotice.links.forEach { link ->
        addLink(LinkAnnotation.Url(link.url, styles) { open(link.url) }, link.start, link.end)
    }
}
