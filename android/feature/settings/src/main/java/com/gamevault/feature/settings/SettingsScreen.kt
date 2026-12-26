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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CurrencyExchange
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.SettingsBrightness
import androidx.compose.material3.Button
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
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.gamevault.core.model.AppSettings
import com.gamevault.core.model.BackendHealth
import com.gamevault.core.model.CurrencyOption
import com.gamevault.core.model.CurrencyRate
import com.gamevault.core.model.ThemeMode
import com.gamevault.core.ui.components.GlassCard
import com.gamevault.core.ui.components.statusSuccessColor

data class HealthCheckState(
    val isChecking: Boolean = false,
    val health: BackendHealth? = null,
    val error: String? = null
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    settings: AppSettings,
    currencyRate: CurrencyRate,
    healthState: HealthCheckState,
    hasStoredCredentials: Boolean,
    onThemeChange: (ThemeMode) -> Unit,
    onDynamicColorChange: (Boolean) -> Unit,
    onCurrencyChange: (CurrencyOption) -> Unit,
    onOpenCredentialsSetup: () -> Unit,
    onClearCredentials: () -> Unit,
    onTestConnection: () -> Unit,
    modifier: Modifier = Modifier
) {
    LazyColumn(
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
                    "Appearance, Twitch IGDB keys & cache status",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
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
