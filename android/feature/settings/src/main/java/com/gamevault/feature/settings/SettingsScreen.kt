package com.gamevault.feature.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CurrencyExchange
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SettingsBrightness
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.gamevault.core.model.AppSettings
import com.gamevault.core.model.BackendHealth
import com.gamevault.core.model.CurrencyOption
import com.gamevault.core.model.CurrencyRate
import com.gamevault.core.model.SteamAccountProfile
import com.gamevault.core.model.ThemeMode
import com.gamevault.core.ui.components.GlassCard
import com.gamevault.core.ui.components.SteamLogoIcon
import com.gamevault.core.ui.components.statusSuccessColor
import com.gamevault.core.ui.components.statusWarningColor
import kotlinx.coroutines.delay

data class HealthCheckState(
    val isChecking: Boolean = false,
    val health: BackendHealth? = null,
    val error: String? = null
)

data class SteamAccountState(
    val isConnected: Boolean = false,
    val profile: SteamAccountProfile? = null,
    val ownedGamesCount: Int = 0,
    val isSyncing: Boolean = false,
    val syncSynced: Int = 0,
    val syncTotal: Int = 0,
    val syncStage: String = "",
    val error: String? = null
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    settings: AppSettings,
    currencyRate: CurrencyRate,
    healthState: HealthCheckState,
    hasStoredCredentials: Boolean,
    steamState: SteamAccountState = SteamAccountState(),
    onOpenSteamSetup: () -> Unit = {},
    onSyncSteam: () -> Unit = {},
    onLogoutSteam: () -> Unit = {},
    onThemeChange: (ThemeMode) -> Unit,
    onDynamicColorChange: (Boolean) -> Unit,
    onCurrencyChange: (CurrencyOption) -> Unit,
    onOpenCredentialsSetup: () -> Unit,
    onClearCredentials: () -> Unit,
    onTestConnection: () -> Unit,
    modifier: Modifier = Modifier,
    listState: LazyListState = rememberLazyListState()
) {
    var showSteamLogoutDialog by remember { mutableStateOf(false) }

    LazyColumn(
        state = listState,
        modifier = modifier
            .fillMaxSize()
            .background(Color.Transparent),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 112.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Column {
                Text(
                    "Settings",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    "Steam account, appearance, keys & cache status",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Steam Account Card (top of Settings)
        item {
            GlassCard(
                shape = RoundedCornerShape(22.dp),
                emphasized = true,
                elevation = 4.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = Color(0xFF1B2838),
                            modifier = Modifier.size(34.dp)
                        ) {
                            androidx.compose.foundation.layout.Box(contentAlignment = Alignment.Center) {
                                SteamLogoIcon(
                                    tint = Color(0xFF66C0F4),
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                "Steam Account",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = if (steamState.isConnected) {
                                    "Connected • Library sync enabled"
                                } else {
                                    "Highlight owned games & view Steam play data"
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    if (!steamState.isConnected) {
                        Text(
                            text = "Connect your Steam account using your own free Steam Web API Key (encrypted locally with Android Keystore AES-256-GCM).",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Button(
                            onClick = onOpenSteamSetup,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            SteamLogoIcon(tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Login to Steam & Enter API Key")
                        }
                    } else {
                        val okColor = statusSuccessColor()
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = okColor.copy(alpha = 0.14f),
                            border = BorderStroke(1.dp, okColor.copy(alpha = 0.45f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(Icons.Rounded.CheckCircle, null, tint = okColor, modifier = Modifier.size(18.dp))
                                    Text(
                                        text = steamState.profile?.personaName?.ifBlank { "Steam User" } ?: "Steam Connected",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                                steamState.profile?.steamId64?.takeIf { it.isNotBlank() }?.let { id ->
                                    Text(
                                        "SteamID64: $id",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Text(
                                    text = if (steamState.isSyncing) {
                                        "Syncing Steam library…"
                                    } else {
                                        "${steamState.ownedGamesCount} games synced"
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Button(
                                onClick = onSyncSteam,
                                enabled = !steamState.isSyncing,
                                modifier = Modifier.weight(1f)
                            ) {
                                if (steamState.isSyncing) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(16.dp),
                                        strokeWidth = 2.dp,
                                        color = MaterialTheme.colorScheme.onPrimary
                                    )
                                } else {
                                    Icon(Icons.Rounded.Refresh, null, Modifier.size(16.dp))
                                }
                                Spacer(Modifier.width(6.dp))
                                Text("Sync Library")
                            }
                            OutlinedButton(
                                onClick = onOpenSteamSetup,
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Rounded.Key, null, Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Update Key")
                            }
                        }

                        OutlinedButton(
                            onClick = { showSteamLogoutDialog = true },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(
                                Icons.AutoMirrored.Rounded.Logout,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text("Log Out from Steam", color = MaterialTheme.colorScheme.error)
                        }
                    }

                    steamState.error?.let { err ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.error.copy(alpha = 0.12f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Rounded.ErrorOutline, null, tint = MaterialTheme.colorScheme.error)
                                Text(err, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }
            }
        }

        // Appearance Card
        item {
            SettingsCard(title = "Appearance", icon = Icons.Rounded.Palette) {
                val modes = listOf(
                    Triple(ThemeMode.LIGHT, "Light", Icons.Rounded.LightMode),
                    Triple(ThemeMode.AMOLED_DARK, "Dark", Icons.Rounded.DarkMode),
                    Triple(ThemeMode.SYSTEM, "System", Icons.Rounded.SettingsBrightness)
                )
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    modes.forEachIndexed { idx, (mode, label, icon) ->
                        SegmentedButton(
                            selected = settings.themeMode == mode,
                            onClick = { onThemeChange(mode) },
                            shape = SegmentedButtonDefaults.itemShape(index = idx, count = modes.size),
                            icon = { Icon(icon, null, Modifier.size(16.dp)) }
                        ) {
                            Text(label)
                        }
                    }
                }
                Text(
                    text = "Dark mode uses a true #000000 black background with stepped frosted surfaces for crisp contrast.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text("Dynamic Color (Material You)", style = MaterialTheme.typography.titleSmall)
                        Text(
                            "Adapt accents to your Android 12+ wallpaper",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = settings.dynamicColor,
                        onCheckedChange = onDynamicColorChange
                    )
                }
            }
        }

        // Pricing Currency Card
        item {
            SettingsCard(title = "Pricing Currency", icon = Icons.Rounded.CurrencyExchange) {
                Text(
                    text = if (settings.currency == CurrencyOption.AUTO) {
                        "Auto-detected from device locale: ${currencyRate.code} (${currencyRate.symbol.trim()})"
                    } else {
                        "Displaying PC deals & rate graphs in ${currencyRate.code} (${currencyRate.symbol.trim()})"
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    CurrencyOption.entries.forEach { option ->
                        FilterChip(
                            selected = settings.currency == option,
                            onClick = { onCurrencyChange(option) },
                            label = { Text(option.label) }
                        )
                    }
                }
            }
        }

        // Twitch / IGDB Credentials Card
        item {
            SettingsCard(title = "Twitch & IGDB Keys", icon = Icons.Rounded.Key) {
                Text(
                    text = "GameVault runs completely standalone on your device. Keys are encrypted locally with hardware-backed Android Keystore (AES-256-GCM) and excluded from cloud backups.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(
                        onClick = onOpenCredentialsSetup,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.Key, null, Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (hasStoredCredentials) "Update Keys" else "Add Keys")
                    }
                    if (hasStoredCredentials) {
                        OutlinedButton(
                            onClick = onClearCredentials,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.DeleteOutline, null, Modifier.size(16.dp), tint = MaterialTheme.colorScheme.error)
                            Spacer(Modifier.width(6.dp))
                            Text("Clear Keys", color = MaterialTheme.colorScheme.error)
                        }
                    }
                }

                OutlinedButton(
                    onClick = onTestConnection,
                    enabled = !healthState.isChecking,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    if (healthState.isChecking) {
                        CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                        Spacer(Modifier.width(6.dp))
                    }
                    Text("Check Connection Status")
                }

                healthState.health?.let { h ->
                    val isLive = h.mode.equals("LIVE", ignoreCase = true)
                    val okColor = statusSuccessColor()
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = (if (isLive) okColor else MaterialTheme.colorScheme.primary).copy(alpha = 0.14f),
                        border = BorderStroke(
                            1.dp,
                            (if (isLive) okColor else MaterialTheme.colorScheme.primary).copy(alpha = 0.45f)
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Icon(
                                    Icons.Rounded.CheckCircle,
                                    contentDescription = null,
                                    tint = if (isLive) okColor else MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    "Connected • Mode: ${h.mode}",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            if (h.cacheEntries.isNotEmpty()) {
                                Text(
                                    "In-memory cache: " + h.cacheEntries.entries.joinToString(" • ") { "${it.key}=${it.value}" },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                healthState.error?.let { err ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.error.copy(alpha = 0.12f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Rounded.ErrorOutline, null, tint = MaterialTheme.colorScheme.error)
                            Text(err, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }
        }
    }

    if (showSteamLogoutDialog) {
        SteamLogoutConfirmDialog(
            onDismiss = { showSteamLogoutDialog = false },
            onConfirmLogout = {
                showSteamLogoutDialog = false
                onLogoutSteam()
            }
        )
    }
}

@Composable
private fun SteamLogoutConfirmDialog(
    onDismiss: () -> Unit,
    onConfirmLogout: () -> Unit
) {
    var secondsLeft by remember { mutableIntStateOf(5) }
    val warnColor = statusWarningColor()

    LaunchedEffect(Unit) {
        while (secondsLeft > 0) {
            delay(1000L)
            secondsLeft -= 1
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        icon = { Icon(Icons.Rounded.WarningAmber, contentDescription = null, tint = warnColor) },
        title = {
            Text(
                "Log Out from Steam?",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Text(
                "Logging out will disconnect your Steam account, clear your synced Steam library labels and play data, and also permanently remove your saved Steam API Key from this device.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        },
        confirmButton = {
            Button(
                onClick = onConfirmLogout,
                enabled = secondsLeft == 0,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.onError
                )
            ) {
                Text(
                    if (secondsLeft > 0) "Log Out (${secondsLeft}s)" else "Log Out"
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

@Composable
private fun SettingsCard(
    title: String,
    icon: ImageVector,
    content: @Composable () -> Unit
) {
    GlassCard(
        shape = RoundedCornerShape(22.dp),
        emphasized = true,
        elevation = 4.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Text(title, style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurface)
            }
            content()
        }
    }
}
