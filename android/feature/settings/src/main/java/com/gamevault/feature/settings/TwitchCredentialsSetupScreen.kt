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
import androidx.compose.material.icons.rounded.Key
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
import com.gamevault.core.ui.components.statusSuccessColor
import com.gamevault.core.ui.components.statusWarningColor
import kotlinx.coroutines.delay

@Composable
fun TwitchCredentialsSetupScreen(
    isInitialSetup: Boolean,
    onSubmit: (clientId: String, clientSecret: String) -> Unit,
    onDismiss: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var clientId by remember { mutableStateOf("") }
    var clientSecret by remember { mutableStateOf("") }
    var pasteStatus by remember { mutableStateOf<Pair<Boolean, String>?>(null) }
    var showInAppConsole by remember { mutableStateOf(false) }
    var openConsoleSecondsLeft by remember { mutableIntStateOf(7) }
    var secondsLeft by remember { mutableIntStateOf(10) }

    LaunchedEffect(Unit) {
        while (openConsoleSecondsLeft > 0) {
            delay(1000L)
            openConsoleSecondsLeft -= 1
        }
    }

    LaunchedEffect(Unit) {
        while (secondsLeft > 0) {
            delay(1000L)
            secondsLeft -= 1
        }
    }

    val openConsoleProgress by animateFloatAsState(
        targetValue = (7 - openConsoleSecondsLeft) / 7f,
        animationSpec = tween(durationMillis = 300),
        label = "openConsoleProgress"
    )

    val timerProgress by animateFloatAsState(
        targetValue = (10 - secondsLeft) / 10f,
        animationSpec = tween(durationMillis = 300),
        label = "timerProgress"
    )
    val canSubmit = secondsLeft == 0 && clientId.trim().isNotEmpty() && clientSecret.trim().isNotEmpty()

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
            // Top bar / Hero Header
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
                                        listOf(Color(0xFF4F46E5), Color(0xFF7C3AED))
                                    )
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Rounded.Key,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(26.dp)
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                text = if (isInitialSetup) "Connect GameVault" else "Update Twitch Keys",
                                style = MaterialTheme.typography.headlineSmall,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            Text(
                                text = "Twitch Client-ID & Client-Secret required for live IGDB data",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (!isInitialSetup && onDismiss != null) {
                            IconButton(onClick = onDismiss) {
                                Icon(Icons.Rounded.Close, contentDescription = "Close")
                            }
                        }
                    }

                    // Catchy 3-5 min one-time banner
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = Color(0xFF4F46E5).copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, Color(0xFF6366F1).copy(alpha = 0.5f)),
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
                                    "ONE-TIME SETUP  •  ONLY 3–5 MINUTES",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    "Do this once and you're set! A free Twitch account with 2FA is required.",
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
                                "Your Client-ID and Client-Secret are sealed with hardware-backed Android Keystore (AES-256-GCM) strictly on this device. They are never uploaded to any cloud, analytics, or third-party server — only used directly with Twitch OAuth2 & IGDB.",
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
                                "How to get & capture your keys",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Text(
                            "Read carefully before opening the Twitch console — follow these steps to copy & auto-fill both keys safely:",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                            color = warnColor
                        )
                        StepRow(
                            "1",
                            boldStep(
                                "Sign in to Twitch & turn " to false,
                                "ON Two-Factor Authentication (2FA)" to true,
                                " in Security Settings (required by Twitch for developer apps)." to false
                            )
                        )
                        StepRow(
                            "2",
                            boldStep(
                                "Tap " to false,
                                "\"Open Twitch Developer Console (In-App)\"" to true,
                                " below once the " to false,
                                "7-second timer" to true,
                                " ends, open " to false,
                                "Applications" to true,
                                " (compass icon on the left rail if redirected), and click " to false,
                                "\"Register Your Application\"" to true,
                                "." to false
                            )
                        )
                        StepRow(
                            "3",
                            boldStep(
                                "Fill in Name — must be " to false,
                                "GLOBALLY UNIQUE" to true,
                                " across all of Twitch (e.g. GameVault-YourName-2026), OAuth Redirect URL: " to false,
                                "https://localhost" to true,
                                ", Category: " to false,
                                "Application Integration" to true,
                                " → click " to false,
                                "Create" to true,
                                "." to false
                            )
                        )
                        StepRow(
                            "4",
                            boldStep(
                                "Tap " to false,
                                "Manage" to true,
                                " next to your app. Long-press & " to false,
                                "Copy your Client ID" to true,
                                ", then tap " to false,
                                "\"Use → Client ID\"" to true,
                                " in the browser's bottom bar (fills masked & clears clipboard)." to false
                            )
                        )
                        StepRow(
                            "5",
                            boldStep(
                                "Click " to false,
                                "New Secret" to true,
                                ", " to false,
                                "Copy the Client Secret right away" to true,
                                " (" to false,
                                "shown only once!" to true,
                                "), then tap " to false,
                                "\"Use → Secret\"" to true,
                                " at the bottom (fills masked, clears clipboard & auto-closes the browser)." to false
                            )
                        )
                        StepRow(
                            "6",
                            boldStep(
                                "Once back here, tap " to false,
                                "\"Encrypt & Save Credentials\"" to true,
                                " after the " to false,
                                "10-second timer" to true,
                                " finishes. Tip: if a table looks cramped on a phone, tap the " to false,
                                "Desktop/Mobile icon" to true,
                                " in the browser's top bar. If copied externally, use the " to false,
                                "Paste icons" to true,
                                " inside each box." to false
                            )
                        )

                        Spacer(Modifier.height(2.dp))
                        if (openConsoleSecondsLeft > 0) {
                            LinearProgressIndicator(
                                progress = { openConsoleProgress },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(5.dp)
                                    .clip(RoundedCornerShape(999.dp))
                            )
                        }
                        OutlinedButton(
                            onClick = { showInAppConsole = true },
                            enabled = openConsoleSecondsLeft == 0,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(
                                if (openConsoleSecondsLeft > 0) {
                                    "Read instructions first (${openConsoleSecondsLeft}s)"
                                } else {
                                    "Open Twitch Developer Console (In-App)"
                                }
                            )
                        }
                    }
                }
            }

            // Hidden credential input boxes (NO visibility toggle by design)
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
                                "Enter Your Keys (Always Hidden)",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Text(
                            "For your safety, both fields stay masked with no reveal toggle.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        OutlinedTextField(
                            value = clientId,
                            onValueChange = {
                                clientId = it
                                pasteStatus = null
                            },
                            label = { Text("Twitch Client-ID") },
                            placeholder = { Text("Paste your Client-ID") },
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
                                        val err = validateTwitchCredential(raw, "Client-ID")
                                            ?: if (clientSecret.isNotBlank() && raw == clientSecret.trim()) {
                                                "That matches your Client-Secret — copy the Client-ID first."
                                            } else null
                                        if (err != null) {
                                            pasteStatus = true to err
                                        } else {
                                            clientId = raw
                                            clearClipboard(context)
                                            pasteStatus = false to "Client-ID captured (masked & clipboard cleared)."
                                        }
                                    }
                                ) {
                                    Icon(
                                        Icons.Rounded.ContentPaste,
                                        contentDescription = "Paste Client-ID from clipboard"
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
                            value = clientSecret,
                            onValueChange = {
                                clientSecret = it
                                pasteStatus = null
                            },
                            label = { Text("Twitch Client-Secret") },
                            placeholder = { Text("Paste your Client-Secret") },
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
                                        val err = validateTwitchCredential(raw, "Client-Secret")
                                            ?: if (clientId.isNotBlank() && raw == clientId.trim()) {
                                                "That matches your Client-ID — copy the Client-Secret first."
                                            } else null
                                        if (err != null) {
                                            pasteStatus = true to err
                                        } else {
                                            clientSecret = raw
                                            clearClipboard(context)
                                            pasteStatus = false to "Client-Secret captured (masked & clipboard cleared)."
                                        }
                                    }
                                ) {
                                    Icon(
                                        Icons.Rounded.ContentPaste,
                                        contentDescription = "Paste Client-Secret from clipboard"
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

            // Catchy Warning: ways keys can get erased by mistake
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
                                "HEADS UP: HOW YOUR KEYS CAN BE ERASED",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.ExtraBold,
                                color = warnColor
                            )
                        }
                        WarningBullet("Uninstalling GameVault from your phone or tablet")
                        WarningBullet("Tapping \"Clear Storage / Clear Data\" in Android App Settings")
                        WarningBullet("Factory resetting your device or flashing a new ROM")
                        WarningBullet("Switching/restoring to a new device (Keystore keys are device-bound and excluded from cloud backup on purpose)")
                        WarningBullet("Tapping \"Clear Saved Credentials\" inside GameVault Settings")
                        Text(
                            "Tip: Keep a backup in your password manager — Twitch only shows a Client-Secret once!",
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
                            val trimmedId = clientId.trim()
                            val trimmedSecret = clientSecret.trim()
                            clearClipboardIfMatches(context, trimmedId)
                            clearClipboardIfMatches(context, trimmedSecret)
                            onSubmit(trimmedId, trimmedSecret)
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
                                "Encrypt & Save Credentials"
                            },
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    if (secondsLeft == 0 && !canSubmit) {
                        Text(
                            "Paste both Client-ID and Client-Secret above to continue.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }

    if (showInAppConsole) {
        IsolatedWebBrowserDialog(
            title = "Twitch Developer Console",
            initialUrl = "https://dev.twitch.tv/console/apps",
            clipboardActions = listOf(
                ClipboardCaptureAction(
                    label = "Use → Client ID",
                    capturedLabel = "Client ID Set",
                    isCaptured = clientId.isNotBlank(),
                    validator = { candidate ->
                        validateTwitchCredential(candidate, "Client-ID")
                            ?: if (clientSecret.isNotBlank() && candidate == clientSecret.trim()) {
                                "That matches your Client-Secret — copy the Client-ID first."
                            } else null
                    },
                    onCaptured = {
                        clientId = it
                        pasteStatus = false to "Client-ID captured from clipboard (masked & cleared)."
                    }
                ),
                ClipboardCaptureAction(
                    label = "Use → Secret",
                    capturedLabel = "Secret Set",
                    isCaptured = clientSecret.isNotBlank(),
                    validator = { candidate ->
                        validateTwitchCredential(candidate, "Client-Secret")
                            ?: if (clientId.isNotBlank() && candidate == clientId.trim()) {
                                "That matches your Client-ID — copy the Client-Secret first."
                            } else null
                    },
                    onCaptured = {
                        clientSecret = it
                        pasteStatus = false to "Client-Secret captured from clipboard (masked & cleared)."
                    }
                )
            ),
            onAllCaptured = {
                pasteStatus = false to "Client-ID & Client-Secret captured (masked & clipboard cleared)."
            },
            onDismiss = { showInAppConsole = false }
        )
    }
}

private fun boldStep(vararg parts: Pair<String, Boolean>): AnnotatedString = buildAnnotatedString {
    for ((segment, bold) in parts) {
        if (bold) {
            withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(segment) }
        } else {
            append(segment)
        }
    }
}

@Composable
private fun StepRow(number: String, text: AnnotatedString) {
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
private fun WarningBullet(text: String) {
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
