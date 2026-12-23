package com.metrolist.android.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.metrolist.android.LocalMiniPlayerBottomInset
import com.metrolist.android.recap.RecapEntry
import com.metrolist.android.ui.component.glassScreenViewport
import com.metrolist.android.ui.component.tabContentTopPadding
import com.metrolist.shared.BuildConfig
import com.metrolist.shared.auth.AuthManager
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.account_login_with_token
import com.metrolist.shared.generated.resources.account_logout_confirm
import com.metrolist.shared.generated.resources.account_menu_license
import com.metrolist.shared.generated.resources.account_menu_title
import com.metrolist.shared.generated.resources.account_sign_in
import com.metrolist.shared.generated.resources.action_logout
import com.metrolist.shared.generated.resources.cancel
import com.metrolist.shared.generated.resources.glass_profile_signed_out
import com.metrolist.shared.generated.resources.integrations
import com.metrolist.shared.generated.resources.menu_history
import com.metrolist.shared.generated.resources.menu_switch_account
import com.metrolist.shared.generated.resources.settings
import com.metrolist.shared.generated.resources.statistics
import com.metrolist.shared.generated.resources.streak_page_title
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.ui.components.AlertDialog
import com.metrolist.shared.ui.components.LiquidGlassButton
import com.metrolist.shared.ui.components.LiquidGlassSurface
import com.metrolist.shared.ui.components.LiquidGlassTextButton
import com.metrolist.shared.ui.components.LocalThemeGlassBackdrop
import com.metrolist.shared.ui.components.glassEdgeBrush
import com.metrolist.shared.ui.components.images.AsyncImage
import com.metrolist.shared.ui.components.liquidGlassBackdropReady
import com.metrolist.shared.ui.icons.MetrolistIcons
import com.metrolist.shared.ui.settings.IosListGroup
import com.metrolist.shared.ui.settings.IosListRow
import com.metrolist.shared.ui.settings.iosBadgeColor
import org.jetbrains.compose.resources.stringResource

@Composable
fun ProfileScreen(
    authManager: AuthManager,
    onLogin: () -> Unit,
    onTokenLogin: () -> Unit,
    onSwitchAccount: () -> Unit,
    onLogout: () -> Unit,
    onHistory: () -> Unit,
    onStatistics: () -> Unit,
    onStreak: () -> Unit,
    onRecap: () -> Unit,
    onIntegrations: () -> Unit,
    onSettings: () -> Unit,
) {
    val glass =
        if (Settings.shared.liquidGlassTheme) {
            liquidGlassBackdropReady()
        } else {
            Settings.shared.glassNavigation && Settings.shared.glassProfile
        }
    val surface = MaterialTheme.colorScheme.surfaceContainerHigh
    val tintMultiplier =
        when (Settings.shared.glassStyle) {
            "FROSTED" -> 0.9f
            "CLEAR" -> 0.45f
            else -> 0.7f
        }
    val color =
        if (glass) {
            MaterialTheme.colorScheme.surfaceContainer.copy(
                alpha =
                    (
                        Settings.shared.glassTintStrength / 100f *
                            tintMultiplier
                    ).coerceIn(0.22f, 0.9f),
            )
        } else {
            surface
        }
    val border = if (glass) BorderStroke(1.dp, glassEdgeBrush(Settings.shared.glassStyle == "CLEAR")) else null
    val shape = RoundedCornerShape(14.dp)
    var confirmLogout by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier.glassScreenViewport(tabContentTopPadding()),
        contentPadding =
            PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = 16.dp,
                bottom =
                    LocalMiniPlayerBottomInset.current + 24.dp,
            ),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            RecapEntry(onRecap)
        }
        item {
            LiquidGlassSurface(radius = 14.dp, modifier = Modifier.fillMaxWidth()) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = color),
                    border = border,
                    shape = shape,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    // The card already carries the glass backdrop; buttons inside it stay plain so two glass layers never stack.
                    CompositionLocalProvider(LocalThemeGlassBackdrop provides null) {
                        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                                if (authManager.accountThumbnail.isNotBlank()) {
                                    AsyncImage(
                                        url = authManager.accountThumbnail,
                                        contentDescription = null,
                                        modifier = Modifier.size(56.dp).clip(CircleShape),
                                    )
                                } else {
                                    Icon(MetrolistIcons.Outlined.AccountCircle, contentDescription = null, modifier = Modifier.size(56.dp))
                                }
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        if (authManager.isLoggedIn) {
                                            authManager.accountName
                                        } else {
                                            stringResource(
                                                Res.string.glass_profile_signed_out,
                                            )
                                        },
                                        style = MaterialTheme.typography.titleLarge,
                                    )
                                    if (authManager.isLoggedIn) {
                                        Text(
                                            authManager.accountChannelHandle.ifBlank {
                                                authManager.accountEmail
                                            },
                                            style = MaterialTheme.typography.bodyMedium,
                                        )
                                    }
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                LiquidGlassButton(
                                    onClick = if (authManager.isLoggedIn) onSwitchAccount else onLogin,
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Text(
                                        stringResource(
                                            if (authManager.isLoggedIn) Res.string.menu_switch_account else Res.string.account_sign_in,
                                        ),
                                    )
                                }
                                if (liquidGlassBackdropReady()) {
                                    LiquidGlassButton(onClick = onTokenLogin, modifier = Modifier.weight(1f)) {
                                        Text(stringResource(Res.string.account_login_with_token))
                                    }
                                } else {
                                    TextButton(onClick = onTokenLogin, modifier = Modifier.weight(1f)) {
                                        Text(stringResource(Res.string.account_login_with_token))
                                    }
                                }
                            }
                            if (authManager.isLoggedIn) {
                                LiquidGlassTextButton(
                                    onClick = { confirmLogout = true },
                                ) { Text(stringResource(Res.string.action_logout)) }
                            }
                        }
                    }
                }
            }
        }
        item {
            val rows =
                listOf(
                    Triple(stringResource(Res.string.menu_history), MetrolistIcons.Filled.MusicHistory, onHistory),
                    Triple(stringResource(Res.string.statistics), MetrolistIcons.Filled.SsidChart, onStatistics),
                    Triple(stringResource(Res.string.streak_page_title), MetrolistIcons.Filled.Star, onStreak),
                    Triple(stringResource(Res.string.integrations), MetrolistIcons.Outlined.Api, onIntegrations),
                    Triple(stringResource(Res.string.settings), MetrolistIcons.Outlined.Settings, onSettings),
                )
            IosListGroup {
                rows.forEachIndexed { index, (title, icon, action) ->
                    IosListRow(
                        title = title,
                        icon = icon,
                        badgeColor = iosBadgeColor(title),
                        showDivider = index != rows.lastIndex,
                        onClick = action,
                    )
                }
            }
        }
        item {
            Column(Modifier.fillMaxWidth().padding(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(stringResource(Res.string.account_menu_title, BuildConfig.APP_VERSION), style = MaterialTheme.typography.labelLarge)
                Text(stringResource(Res.string.account_menu_license), style = MaterialTheme.typography.bodySmall)
            }
        }
    }
    if (confirmLogout) {
        AlertDialog(
            onDismissRequest = { confirmLogout = false },
            title = { Text(stringResource(Res.string.action_logout)) },
            text = { Text(stringResource(Res.string.account_logout_confirm)) },
            confirmButton = {
                LiquidGlassTextButton(onClick = {
                    confirmLogout = false
                    onLogout()
                }) { Text(stringResource(Res.string.action_logout)) }
            },
            dismissButton = { LiquidGlassTextButton(onClick = { confirmLogout = false }) { Text(stringResource(Res.string.cancel)) } },
        )
    }
}
