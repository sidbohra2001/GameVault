package com.gamevault.feature.settings

import android.content.Intent
import android.net.Uri
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.gamevault.core.ui.components.GlassCard
import com.gamevault.core.ui.components.SteamLogoIcon
import com.gamevault.core.ui.components.statusSuccessColor
import com.gamevault.core.ui.components.statusWarningColor
import kotlinx.coroutines.delay

@Composable
fun SteamCredentialsSetupScreen(
    isUpdating: Boolean,
    initialSteamIdInput: String = "",
    onSubmit: (steamIdInput: String, apiKey: String) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var steamIdInput by remember { mutableStateOf(initialSteamIdInput) }
    var apiKey by remember { mutableStateOf("") }
    var pasteStatus by remember { mutableStateOf<Pair<Boolean, String>?>(null) }
    var showInAppSteam by remember { mutableStateOf(false) }
    var openSteamSecondsLeft by remember { mutableIntStateOf(7) }
    var secondsLeft by remember { mutableIntStateOf(10) }

    LaunchedEffect(Unit) {
        while (openSteamSecondsLeft > 0) {
            delay(1000L)
            openSteamSecondsLeft -= 1
        }
    }

    LaunchedEffect(Unit) {
        while (secondsLeft > 0) {
            delay(1000L)
            secondsLeft -= 1
        }
    }

    val openSteamProgress by animateFloatAsState(
        targetValue = (7 - openSteamSecondsLeft) / 7f,
        animationSpec = tween(durationMillis = 300),
        label = "openSteamProgress"
    )

    val timerProgress by animateFloatAsState(
        targetValue = (10 - secondsLeft) / 10f,
        animationSpec = tween(durationMillis = 300),
        label = "steamTimerProgress"
    )
    val canSubmit = secondsLeft == 0 && steamIdInput.trim().isNotEmpty() && apiKey.trim().isNotEmpty()

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Transparent),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp),
            contentPadding = PaddingValues(horizontal = 18.dp, vertical = 20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Hero header
            item {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(
                                    Brush.linearGradient(
                                        listOf(Color(0xFF1B2838), Color(0xFF2A475E))
                                    )
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            SteamLogoIcon(
                                tint = Color(0xFF66C0F4),
                                modifier = Modifier.size(28.dp)
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                text = if (isUpdating) "Update Steam Connection" else "Connect Steam Account",
                                style = MaterialTheme.typography.headlineSmall,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            Text(
                                text = "Sync owned Steam games, playtime & achievements locally",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(onClick = onDismiss) {
                            Icon(Icons.Rounded.Close, contentDescription = "Close")
                        }
                    }

                    // Catchy one-time banner
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = Color(0xFF1B2838).copy(alpha = 0.22f),
                        border = BorderStroke(1.dp, Color(0xFF66C0F4).copy(alpha = 0.50f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                Icons.Rounded.Schedule,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Column {
                                Text(
                                    "ONE-TIME SETUP  •  ONLY ~2 MINUTES",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    "Requires a non-limited Steam account (at least $5 USD or equivalent spent/added to Steam Wallet — required by Valve to register an API key) with Public profile & Game details.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }
            }

            // Encrypted & Local-Only Callout
            item {
                val okColor = statusSuccessColor()
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = okColor.copy(alpha = 0.13f),
                    border = BorderStroke(1.dp, okColor.copy(alpha = 0.50f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            Icons.Rounded.Security,
                            contentDescription = null,
                            tint = okColor,
                            modifier = Modifier.padding(top = 2.dp)
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                "ENCRYPTED & STORED LOCALLY ONLY",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.ExtraBold,
                                color = okColor
                            )
                            Text(
                                "Your Steam Web API Key and Steam profile ID are sealed with hardware-backed Android Keystore (AES-256-GCM) strictly on this device. They are never uploaded anywhere else — only sent directly to Valve's official Steam Web API.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }

            // Step-by-step instructions (marked IMPORTANT + 7s read timer before opening browser)
            item {
                val warnColor = statusWarningColor()
                GlassCard(
                    shape = RoundedCornerShape(20.dp),
                    emphasized = true,
                    elevation = 4.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = warnColor.copy(alpha = 0.18f),
                                border = BorderStroke(1.dp, warnColor.copy(alpha = 0.65f))
                            ) {
                                Text(
                                    text = "IMPORTANT",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = warnColor,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                            Text(
                                "How to get & capture your Steam setup",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Text(
                            "Read carefully before opening Steam — you can capture BOTH your API Key and Profile URL in one session:",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                            color = warnColor
                        )
                        SteamStepRow(
                            "1",
                            steamBoldStep(
                                "Tap " to false,
                                "\"Open Steam API Key Page (In-App)\"" to true,
                                " below once the " to false,
                                "7-second timer" to true,
                                " ends, and " to false,
                                "sign in to Steam" to true,
                                " (approve " to false,
                                "Steam Guard" to true,
                                " if prompted)." to false
                            )
                        )
                        SteamStepRow(
                            "2",
                            steamBoldStep(
                                "In " to false,
                                "Domain Name" to true,
                                ", enter any label (e.g. " to false,
                                "gamevault.local" to true,
                                "), accept the terms, and click " to false,
                                "Register" to true,
                                "." to false
                            )
                        )
                        SteamStepRow(
                            "3",
                            steamBoldStep(
                                "Long-press & " to false,
                                "Copy your 32-character Steam Web API Key" to true,
                                ", then tap " to false,
                                "\"Use → API Key\"" to true,
                                " in the browser's bottom bar (fills masked & clears clipboard)." to false
                            )
                        )
                        SteamStepRow(
                            "4",
                            steamBoldStep(
                                "Tap " to false,
                                "\"My Profile URL\"" to true,
                                " in the browser's top bar (stays signed in). Once your profile loads, tap " to false,
                                "\"Use This Profile URL\"" to true,
                                " — or copy your " to false,
                                "17-digit SteamID64 / profile link" to true,
                                " and tap " to false,
                                "\"Use → ID / URL\"" to true,
                                ". The browser " to false,
                                "auto-closes" to true,
                                " when both are set." to false
                            )
                        )
                        SteamStepRow(
                            "5",
                            steamBoldStep(
                                "In Steam → " to false,
                                "Edit Profile → Privacy Settings" to true,
                                ", set " to false,
                                "\"My profile\"" to true,
                                " and " to false,
                                "\"Game details\"" to true,
                                " to " to false,
                                "Public" to true,
                                ", then tap " to false,
                                "\"Encrypt & Connect Steam\"" to true,
                                ". Tip: if copied externally, use the " to false,
                                "Paste icons" to true,
                                " inside each box." to false
                            )
                        )

                        Spacer(Modifier.height(2.dp))
                        if (openSteamSecondsLeft > 0) {
                            LinearProgressIndicator(
                                progress = { openSteamProgress },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(5.dp)
                                    .clip(RoundedCornerShape(999.dp))
                            )
                        }
                        OutlinedButton(
                            onClick = { showInAppSteam = true },
                            enabled = openSteamSecondsLeft == 0,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(
                                if (openSteamSecondsLeft > 0) {
                                    "Read instructions first (${openSteamSecondsLeft}s)"
                                } else {
                                    "Open Steam API Key Page (In-App)"
                                }
                            )
                        }
                    }
                }
            }

            // Inputs (API key strictly hidden, no reveal toggle)
            item {
                GlassCard(
                    shape = RoundedCornerShape(20.dp),
                    emphasized = true,
                    elevation = 5.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Rounded.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Text(
                                "Enter Steam Account & API Key",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Text(
                            "For your safety, the Steam API Key stays masked with no reveal toggle.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        OutlinedTextField(
                            value = steamIdInput,
                            onValueChange = {
                                steamIdInput = it
                                pasteStatus = null
                            },
                            label = { Text("Steam Profile URL, Custom ID, or SteamID64") },
                            placeholder = { Text("e.g. 76561198... or steamcommunity.com/id/name") },
                            singleLine = true,
                            trailingIcon = {
                                IconButton(
                                    onClick = {
                                        val raw = readClipboardText(context).orEmpty()
                                        val err = validateSteamIdOrUrl(raw)
                                        if (err != null) {
                                            pasteStatus = true to err
                                        } else {
                                            steamIdInput = extractCanonicalSteamProfileUrl(raw) ?: raw
                                            clearClipboard(context)
                                            pasteStatus = false to "Steam ID / Profile URL captured (clipboard cleared)."
                                        }
                                    }
                                ) {
                                    Icon(
                                        Icons.Rounded.ContentPaste,
                                        contentDescription = "Paste Steam ID or Profile URL from clipboard"
                                    )
                                }
                            },
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh
                            ),
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = apiKey,
                            onValueChange = {
                                apiKey = it
                                pasteStatus = null
                            },
                            label = { Text("Steam Web API Key (Always Hidden)") },
                            placeholder = { Text("Paste your 32-character Steam API Key") },
                            singleLine = true,
                            visualTransformation = PasswordVisualTransformation(),
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Password,
                                autoCorrectEnabled = false
                            ),
                            trailingIcon = {
                                IconButton(
                                    onClick = {
                                        val raw = readClipboardText(context).orEmpty()
                                        val err = validateSteamApiKey(raw)
                                        if (err != null) {
                                            pasteStatus = true to err
                                        } else {
                                            apiKey = raw
                                            clearClipboard(context)
                                            pasteStatus = false to "Steam API Key captured (masked & clipboard cleared)."
                                        }
                                    }
                                ) {
                                    Icon(
                                        Icons.Rounded.ContentPaste,
                                        contentDescription = "Paste Steam API Key from clipboard"
                                    )
                                }
                            },
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh
                            ),
                            modifier = Modifier.fillMaxWidth()
                        )
                        pasteStatus?.let { (isError, message) ->
                            val statusColor = if (isError) MaterialTheme.colorScheme.error else statusSuccessColor()
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                if (!isError) {
                                    Icon(
                                        Icons.Rounded.CheckCircle,
                                        contentDescription = null,
                                        tint = statusColor,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                                Text(
                                    text = message,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = statusColor
                                )
                            }
                        }
                    }
                }
            }

            // Erasure warning callout
            item {
                val warnColor = statusWarningColor()
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = warnColor.copy(alpha = 0.13f),
                    border = BorderStroke(1.dp, warnColor.copy(alpha = 0.55f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Rounded.WarningAmber, contentDescription = null, tint = warnColor)
                            Text(
                                "HEADS UP: HOW YOUR STEAM KEY CAN BE ERASED",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.ExtraBold,
                                color = warnColor
                            )
                        }
                        SteamWarningBullet("Uninstalling GameVault from your device")
                        SteamWarningBullet("Tapping \"Clear Storage / Clear Data\" in Android App Settings")
                        SteamWarningBullet("Factory resetting your device or switching to a new device")
                        SteamWarningBullet("Tapping \"Log Out\" on the Steam card in GameVault Settings (removes the API key too)")
                        Text(
                            "Tip: You can view, revoke, or regenerate your API key anytime at steamcommunity.com/dev/apikey.",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            // Submit button with 10-second reading timer
            item {
                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp, bottom = 18.dp)
                ) {
                    if (secondsLeft > 0) {
                        LinearProgressIndicator(
                            progress = { timerProgress },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(999.dp))
                        )
                    }
                    Button(
                        onClick = {
                            val trimmedKey = apiKey.trim()
                            clearClipboardIfMatches(context, trimmedKey)
                            onSubmit(steamIdInput.trim(), trimmedKey)
                        },
                        enabled = canSubmit,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                    ) {
                        Text(
                            text = if (secondsLeft > 0) {
                                "Please read instructions  (${secondsLeft}s)"
                            } else {
                                "Encrypt & Connect Steam"
                            },
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    if (secondsLeft == 0 && !canSubmit) {
                        Text(
                            "Enter both your Steam Profile/ID and Steam API Key above to continue.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }

    if (showInAppSteam) {
        IsolatedWebBrowserDialog(
            title = "Steam Setup Browser",
            initialUrl = "https://steamcommunity.com/dev/apikey",
            quickLinks = listOf(
                BrowserQuickLink(
                    label = "API Key Page",
                    url = "https://steamcommunity.com/dev/apikey",
                    isActive = { url -> url.contains("/dev/apikey", ignoreCase = true) }
                ),
                BrowserQuickLink(
                    label = "My Profile URL",
                    url = "https://steamcommunity.com/my/",
                    isActive = { url -> extractCanonicalSteamProfileUrl(url) != null }
                )
            ),
            urlCaptureAction = UrlCaptureAction(
                label = "Use This Profile URL",
                capturedLabel = "Profile URL",
                targetActionIndex = 0,
                extractValue = ::extractCanonicalSteamProfileUrl,
                onCaptured = {
                    steamIdInput = it
                    pasteStatus = false to "Steam Profile URL captured from current page."
                }
            ),
            clipboardActions = listOf(
                ClipboardCaptureAction(
                    label = "Use → ID / URL",
                    capturedLabel = "ID / URL Set",
                    isCaptured = steamIdInput.isNotBlank(),
                    validator = ::validateSteamIdOrUrl,
                    onCaptured = {
                        steamIdInput = extractCanonicalSteamProfileUrl(it) ?: it
                        pasteStatus = false to "Steam ID / Profile URL captured from clipboard (cleared)."
                    }
                ),
                ClipboardCaptureAction(
                    label = "Use → API Key",
                    capturedLabel = "API Key Set",
                    isCaptured = apiKey.isNotBlank(),
                    validator = ::validateSteamApiKey,
                    onCaptured = {
                        apiKey = it
                        pasteStatus = false to "Steam API Key captured from clipboard (masked & cleared)."
                    }
                )
            ),
            onAllCaptured = {
                pasteStatus = false to "Steam Profile URL & API Key captured (key masked, clipboard cleared)."
            },
            onDismiss = { showInAppSteam = false }
        )
    }
}

private fun steamBoldStep(vararg parts: Pair<String, Boolean>): AnnotatedString = buildAnnotatedString {
    for ((segment, bold) in parts) {
        if (bold) {
            withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(segment) }
        } else {
            append(segment)
        }
    }
}

@Composable
private fun SteamStepRow(number: String, text: AnnotatedString) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.Top
    ) {
        Box(
            modifier = Modifier
                .size(24.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center
        ) {
            Text(
                number,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onPrimaryContainer
            )
        }
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun SteamWarningBullet(text: String) {
    val warnColor = statusWarningColor()
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.Top
    ) {
        Icon(
            Icons.Rounded.DeleteForever,
            contentDescription = null,
            tint = warnColor,
            modifier = Modifier
                .size(16.dp)
                .padding(top = 2.dp)
        )
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f)
        )
    }
}
