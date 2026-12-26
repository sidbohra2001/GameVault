package com.gamevault.feature.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.SettingsBrightness
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.gamevault.core.model.AppSettings
import com.gamevault.core.model.BackendHealth
import com.gamevault.core.model.ConnectionMode
import com.gamevault.core.model.ThemeMode

data class HealthCheckState(
    val isChecking: Boolean = false,
    val health: BackendHealth? = null,
    val error: String? = null
)

@Composable
fun SettingsScreen(
    settings: AppSettings,
    healthState: HealthCheckState,
    onThemeChange: (ThemeMode) -> Unit,
    onDynamicColorChange: (Boolean) -> Unit,
    onConnectionModeChange: (ConnectionMode) -> Unit,
    onSaveBackendUrl: (String) -> Unit,
    onTestConnection: () -> Unit,
    modifier: Modifier = Modifier
) {
    var urlInput by remember(settings.backendBaseUrl) { mutableStateOf(settings.backendBaseUrl) }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(16.dp),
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
                    "Appearance, backend proxy & cache status",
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
                    Triple(ThemeMode.AMOLED_DARK, "AMOLED", Icons.Rounded.DarkMode),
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
                    text = "AMOLED uses true #000000 black background with stepped surface layers for crisp contrast.",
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

        // Connection Mode & Backend Card
        item {
            SettingsCard(title = "Data Source", icon = Icons.Rounded.Dns) {
                val connModes = listOf(
                    Triple(ConnectionMode.STANDALONE, "On-Device", Icons.Rounded.PhoneAndroid),
                    Triple(ConnectionMode.PROXY, "Spring Proxy", Icons.Rounded.Dns)
                )
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    connModes.forEachIndexed { idx, (mode, label, icon) ->
                        SegmentedButton(
                            selected = settings.connectionMode == mode,
                            onClick = { onConnectionModeChange(mode) },
                            shape = SegmentedButtonDefaults.itemShape(index = idx, count = connModes.size),
                            icon = { Icon(icon, null, Modifier.size(16.dp)) }
                        ) {
                            Text(label)
                        }
                    }
                }

                if (settings.connectionMode == ConnectionMode.STANDALONE) {
                    Text(
                        text = "Runs directly inside the app on demand — zero separate server or Termux needed. Uses TWITCH_CLIENT_ID & TWITCH_CLIENT_SECRET from local.properties / build env (or Mock Mode if unset).",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedButton(
                        onClick = onTestConnection,
                        enabled = !healthState.isChecking,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        if (healthState.isChecking) {
                            CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                            Spacer(Modifier.width(6.dp))
                        }
                        Text("Check On-Device Status")
                    }
                } else {
                    OutlinedTextField(
                        value = urlInput,
                        onValueChange = { urlInput = it },
                        label = { Text("Backend Base URL") },
                        placeholder = { Text("http://10.0.2.2:8095/") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = urlInput.contains("10.0.2.2"),
                            onClick = { urlInput = "http://10.0.2.2:8095/" },
                            label = { Text("Emulator") }
                        )
                        FilterChip(
                            selected = urlInput.contains("127.0.0.1"),
                            onClick = { urlInput = "http://127.0.0.1:8095/" },
                            label = { Text("Localhost") }
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        Button(
                            onClick = { onSaveBackendUrl(urlInput) },
                            modifier = Modifier.weight(1f)
                        ) { Text("Save URL") }
                        OutlinedButton(
                            onClick = onTestConnection,
                            enabled = !healthState.isChecking,
                            modifier = Modifier.weight(1f)
                        ) {
                            if (healthState.isChecking) {
                                CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                                Spacer(Modifier.width(6.dp))
                            }
                            Text("Test")
                        }
                    }
                }

                healthState.health?.let { h ->
                    val isLive = h.mode.equals("LIVE", ignoreCase = true)
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = (if (isLive) Color(0xFF16A34A) else MaterialTheme.colorScheme.primary).copy(alpha = 0.12f),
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
                                    tint = if (isLive) Color(0xFF16A34A) else MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    "Connected • Mode: ${h.mode} (${h.authSource})",
                                    style = MaterialTheme.typography.titleSmall
                                )
                            }
                            if (h.cacheEntries.isNotEmpty()) {
                                Text(
                                    "Caffeine cache: " + h.cacheEntries.entries.joinToString(" • ") { "${it.key}=${it.value}" },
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

                Spacer(Modifier.height(2.dp))
                Text(
                    "Recommended: use On-Device mode for personal installs (zero server needed). Use Spring Proxy if you share/publish the APK publicly so Client-Secret stays off the APK.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun SettingsCard(
    title: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    content: @Composable () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Text(title, style = MaterialTheme.typography.titleLarge)
            }
            content()
        }
    }
}
