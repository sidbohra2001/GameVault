package com.gamevault.feature.settings

import android.annotation.SuppressLint
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.view.KeyEvent
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebStorage
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.DesktopWindows
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Smartphone
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.gamevault.core.ui.components.statusSuccessColor
import com.gamevault.core.ui.components.statusWarningColor

/**
 * Explicit user-triggered clipboard capture button rendered outside the isolated WebView.
 * Never injects JavaScript or reads webpage content; only reads the system clipboard on tap.
 */
internal data class BrowserQuickLink(
    val label: String,
    val url: String,
    val isActive: (String) -> Boolean
)

internal data class UrlCaptureAction(
    val label: String,
    val capturedLabel: String,
    val targetActionIndex: Int,
    val extractValue: (String) -> String?,
    val onCaptured: (String) -> Unit
)

internal data class ClipboardCaptureAction(
    val label: String,
    val capturedLabel: String,
    val isCaptured: Boolean,
    val validator: (String) -> String?,
    val onCaptured: (String) -> Unit
)

internal fun readClipboardText(context: Context): String? {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return null
    val item = cm.primaryClip?.takeIf { it.itemCount > 0 }?.getItemAt(0) ?: return null
    return item.coerceToText(context)?.toString()?.trim()?.takeIf { it.isNotEmpty() }
}

internal fun clearClipboard(context: Context) {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
    runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            cm.clearPrimaryClip()
        } else {
            cm.setPrimaryClip(ClipData.newPlainText("", ""))
        }
    }
}

internal fun clearClipboardIfMatches(context: Context, value: String) {
    val current = readClipboardText(context) ?: return
    if (current == value.trim()) {
        clearClipboard(context)
    }
}

internal fun validateTwitchCredential(value: String, fieldName: String): String? {
    if (value.isBlank()) return "Clipboard is empty. Copy your $fieldName first."
    if (!Regex("^[A-Za-z0-9]{20,40}$").matches(value)) {
        return "Clipboard doesn't look like a Twitch $fieldName (expected 20–40 letters/digits, no spaces)."
    }
    return null
}

internal fun validateSteamApiKey(value: String): String? {
    if (value.isBlank()) return "Clipboard is empty. Copy your Steam Web API Key first."
    if (!Regex("^[A-Fa-f0-9]{32}$").matches(value)) {
        return "Clipboard doesn't look like a Steam Web API Key (expected 32 hex characters)."
    }
    return null
}

private val STEAM_ID64_REGEX = Regex("^\\d{17}$")
private val STEAM_PROFILE_URL_REGEX = Regex("steamcommunity\\.com/profiles/(\\d{17})", RegexOption.IGNORE_CASE)
private val STEAM_VANITY_URL_REGEX = Regex("steamcommunity\\.com/id/([^/?#]+)", RegexOption.IGNORE_CASE)
private val STEAM_VANITY_SLUG_REGEX = Regex("^[A-Za-z0-9_-]{2,32}$")
private val STEAM_API_KEY_REGEX = Regex("^[A-Fa-f0-9]{32}$")

internal fun extractCanonicalSteamProfileUrl(url: String): String? {
    STEAM_PROFILE_URL_REGEX.find(url)?.groupValues?.getOrNull(1)?.let {
        return "https://steamcommunity.com/profiles/$it"
    }
    STEAM_VANITY_URL_REGEX.find(url)?.groupValues?.getOrNull(1)?.trim()?.takeIf { it.isNotEmpty() }?.let {
        return "https://steamcommunity.com/id/$it"
    }
    return null
}

internal fun validateSteamIdOrUrl(value: String): String? {
    val clean = value.trim()
    if (clean.isEmpty()) return "Clipboard is empty. Copy your SteamID64, custom ID, or profile URL first."
    if (STEAM_API_KEY_REGEX.matches(clean)) {
        return "That looks like your 32-character API Key — tap \"Use → API Key\" instead."
    }
    if (STEAM_ID64_REGEX.matches(clean)) return null
    if (extractCanonicalSteamProfileUrl(clean) != null) return null
    if (clean.contains("://") || clean.contains("/")) {
        return "Not a Steam profile URL. Copy a steamcommunity.com/profiles/... or /id/... link, or your 17-digit SteamID64."
    }
    if (STEAM_VANITY_SLUG_REGEX.matches(clean.trim('/'))) return null
    return "Clipboard doesn't look like a SteamID64, custom URL name, or profile link."
}

private val TWITCH_CONSOLE_MOBILE_CSS = """
    html, body {
        max-width: 100vw !important;
        overflow-x: hidden !important;
        overflow-y: auto !important;
        -webkit-overflow-scrolling: touch !important;
    }
    .twilight-dev-site-root {
        overflow-x: hidden !important;
        overflow-y: auto !important;
    }
    /* Outer root content wrapper sits inside a vertical flex column shell */
    .twilight-dev-site-root > .twilight-dev-site-root__content {
        flex: 1 0 auto !important;
        width: 100% !important;
        max-width: 100vw !important;
        min-width: 0 !important;
        box-sizing: border-box !important;
        padding-left: 0 !important;
        padding-right: 0 !important;
    }
    /* Inner content wrapper sits beside the collapsed left sidebar in a horizontal flex row */
    .twilight-dev-site-root main .twilight-dev-site-root__content {
        flex: 1 1 0% !important;
        width: auto !important;
        min-width: 0 !important;
        max-width: 100% !important;
        box-sizing: border-box !important;
        overflow-x: auto !important;
        -webkit-overflow-scrolling: touch !important;
        padding-left: 10px !important;
        padding-right: 10px !important;
    }
    .twilight-dev-site-root main .twilight-dev-site-root__content > div {
        max-width: 100% !important;
        min-width: 0 !important;
        box-sizing: border-box !important;
    }
    /* Keep the purple top nav bar inside phone width without clipping avatar or menu */
    .dev-top-nav {
        height: auto !important;
        min-height: 48px !important;
        max-width: 100vw !important;
    }
    .dev-top-nav > * {
        min-width: 0 !important;
    }
    .dev-site-top-nav-user-card__dropdown-button,
    .dev-site-top-nav-user-card__username {
        max-width: 120px !important;
        overflow: hidden !important;
        text-overflow: ellipsis !important;
    }
    /* Keep tables scrollable instead of crushing columns */
    table {
        display: block !important;
        max-width: 100% !important;
        overflow-x: auto !important;
        -webkit-overflow-scrolling: touch !important;
    }
    th, td {
        white-space: nowrap !important;
    }
    /* Readable, copy-friendly inputs and buttons */
    input, select, textarea {
        max-width: 100% !important;
        box-sizing: border-box !important;
        font-size: 16px !important;
    }
    input[readonly], input[type="text"], code, pre {
        -webkit-user-select: text !important;
        user-select: text !important;
    }
    /* Hide marketing subscribe and black footer clutter on mobile */
    .twilight-dev-site-root__footer,
    .dev-subscribe-footer,
    .dev-footer,
    footer {
        display: none !important;
    }
    .twilight-dev-site-root__content button,
    .twilight-dev-site-root__content a[role="button"] {
        max-width: 100% !important;
        box-sizing: border-box !important;
    }
    .dev-top-nav .dev-top-nav__home-link {
        max-width: 105px !important;
        flex-shrink: 1 !important;
    }
""".trimIndent()

private fun shouldInjectTwitchConsoleMobileCss(url: String?, desktopMode: Boolean): Boolean {
    if (desktopMode || url.isNullOrBlank()) return false
    val uri = runCatching { Uri.parse(url) }.getOrNull() ?: return false
    val host = uri.host?.lowercase().orEmpty()
    val path = uri.path?.lowercase().orEmpty()
    return host == "dev.twitch.tv" && path.startsWith("/console")
}

private fun buildTwitchConsoleMobileJs(escapedCss: String): String = """
(function() {
  if (!document.getElementById('gv-twitch-console-fix')) {
    var s = document.createElement('style');
    s.id = 'gv-twitch-console-fix';
    s.type = 'text/css';
    s.textContent = '$escapedCss';
    (document.head || document.documentElement).appendChild(s);
  }

  if (!window.__gvCollapsedLeftNav) {
    var tries = 0;
    var navTimer = setInterval(function() {
      var btn = document.querySelector('[aria-label="DevLeftNavCollapseLeft"]');
      if (btn) {
        btn.click();
        window.__gvCollapsedLeftNav = true;
        clearInterval(navTimer);
      } else if (++tries >= 10) {
        clearInterval(navTimer);
      }
    }, 350);
  }

  function reflow() {
    var vw = Math.max(window.innerWidth || 0, 320);
    if (vw >= 640) return;

    var topNav = document.querySelector('.dev-top-nav');
    if (topNav) {
      topNav.style.setProperty('padding-left', '6px', 'important');
      topNav.style.setProperty('padding-right', '6px', 'important');
      topNav.style.setProperty('overflow', 'hidden', 'important');
      var navBtns = topNav.querySelectorAll('button');
      for (var b = 0; b < navBtns.length; b++) {
        var txt = (navBtns[b].textContent || '').toLowerCase();
        if (txt.indexOf('console') !== -1) {
          navBtns[b].style.setProperty('max-width', '40vw', 'important');
          navBtns[b].style.setProperty('min-width', '0', 'important');
          navBtns[b].style.setProperty('overflow', 'hidden', 'important');
          navBtns[b].style.setProperty('text-overflow', 'ellipsis', 'important');
          navBtns[b].style.setProperty('white-space', 'nowrap', 'important');
        }
      }
    }

    var footers = document.querySelectorAll('.twilight-dev-site-root__footer, .dev-subscribe-footer, .dev-footer, footer');
    for (var f = 0; f < footers.length; f++) {
      footers[f].style.setProperty('display', 'none', 'important');
    }

    // Target ONLY the innermost content pane so we NEVER stack the left sidebar above the page!
    var contents = document.querySelectorAll('.twilight-dev-site-root__content');
    var root = contents.length > 1 ? contents[contents.length - 1] : null;
    if (!root) return;

    var nodes = root.querySelectorAll('div, section');
    for (var i = 0; i < nodes.length; i++) {
      var el = nodes[i];
      if (el.children.length < 2) continue;
      if (el.closest('button, a')) continue;
      if (el.querySelector('.twilight-dev-site-root__content')) continue;
      if (el.querySelector('[aria-label^="DevLeftNavCollapse"]')) continue;
      var cs = window.getComputedStyle(el);

      if (cs.display === 'grid' || cs.display === 'inline-grid') {
        el.style.setProperty('grid-template-columns', 'minmax(0, 1fr)', 'important');
        el.style.setProperty('gap', '12px', 'important');
        continue;
      }
      if (cs.display !== 'flex' && cs.display !== 'inline-flex') continue;
      if (cs.flexDirection !== 'row' && cs.flexDirection !== 'row-reverse') continue;

      var er = el.getBoundingClientRect();
      if (er.width < 100) continue;

      var bigChildren = 0;
      var totalW = 0;
      var overflowingChild = false;
      for (var j = 0; j < el.children.length; j++) {
        var ch = el.children[j];
        var cr = ch.getBoundingClientRect();
        totalW += cr.width;
        if (cr.width > er.width * 0.92) overflowingChild = true;
        if (cr.height > 130 || (ch.querySelector && ch.querySelector('table, form'))) {
          bigChildren++;
        }
      }

      if (bigChildren >= 2) {
        el.style.setProperty('flex-direction', 'column', 'important');
        el.style.setProperty('align-items', 'stretch', 'important');
        el.style.setProperty('gap', '16px', 'important');
        el.style.setProperty('width', '100%', 'important');
        for (var k = 0; k < el.children.length; k++) {
          var c = el.children[k];
          c.style.setProperty('width', '100%', 'important');
          c.style.setProperty('max-width', '100%', 'important');
          c.style.setProperty('min-width', '0', 'important');
          c.style.setProperty('flex', '1 1 auto', 'important');
          c.style.setProperty('box-sizing', 'border-box', 'important');
          c.style.setProperty('margin-left', '0', 'important');
          c.style.setProperty('margin-right', '0', 'important');
        }
      } else if (totalW > er.width + 4 || el.scrollWidth > el.clientWidth + 4 || overflowingChild) {
        el.style.setProperty('flex-wrap', 'wrap', 'important');
        el.style.setProperty('row-gap', '6px', 'important');
        el.style.setProperty('column-gap', '8px', 'important');
        el.style.setProperty('align-items', 'center', 'important');
      }
    }
  }

  if (window.__gvReflowTimers) {
    window.__gvReflowTimers.forEach(function(id) { clearTimeout(id); });
  }
  window.__gvReflowTimers = [
    setTimeout(reflow, 120),
    setTimeout(reflow, 450),
    setTimeout(reflow, 1000),
    setTimeout(reflow, 1900)
  ];
})();
""".trimIndent()

private fun syncTwitchConsoleMobileCss(webView: WebView?, url: String?, desktopMode: Boolean) {
    val wv = webView ?: return
    if (shouldInjectTwitchConsoleMobileCss(url, desktopMode)) {
        val escapedCss = TWITCH_CONSOLE_MOBILE_CSS
            .replace("\\", "\\\\")
            .replace("'", "\\'")
            .replace("\n", " ")
        // Write-only CSS + layout reflow; callback is null so zero page data is ever returned to Kotlin.
        wv.evaluateJavascript(buildTwitchConsoleMobileJs(escapedCss), null)
    } else {
        val uri = url?.let { runCatching { Uri.parse(it) }.getOrNull() }
        if (uri?.host?.lowercase() == "dev.twitch.tv") {
            wv.evaluateJavascript(
                "(function(){var s=document.getElementById('gv-twitch-console-fix');if(s)s.remove();})();",
                null
            )
        }
    }
}

/**
 * Ephemeral, isolated in-app WebView dialog for opening developer portals (Twitch Developer Console,
 * Steam API Key page) without Android App Links hijacking them into native Twitch/Steam apps.
 *
 * Security notes:
 * - Zero JavascriptInterface bridges and zero page/credential readback (optional write-only CSS
 *   polish is scoped strictly to dev.twitch.tv/console/ in mobile mode, never on login pages).
 * - Blocks custom app schemes (twitch://, steam://, intent://) so it stays inside the dialog.
 * - Clears cookies, WebStorage, cache, form data, and history before loading and on close.
 * - File/content access and mixed content are disabled.
 * - Optional clipboard capture chips only read the system clipboard on explicit user tap.
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
internal fun IsolatedWebBrowserDialog(
    title: String,
    initialUrl: String,
    instructionsTitle: String = "Steps to Follow",
    instructions: List<AnnotatedString> = emptyList(),
    quickLinks: List<BrowserQuickLink> = emptyList(),
    urlCaptureAction: UrlCaptureAction? = null,
    clipboardActions: List<ClipboardCaptureAction> = emptyList(),
    autoCloseWhenAllCaptured: Boolean = true,
    onAllCaptured: (() -> Unit)? = null,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    val defaultDesktopMode = remember(configuration.smallestScreenWidthDp) {
        configuration.smallestScreenWidthDp >= 600
    }
    var desktopMode by remember { mutableStateOf(defaultDesktopMode) }
    var showInstructions by remember { mutableStateOf(false) }
    var showInstructionHint by remember(instructions.isNotEmpty()) { mutableStateOf(instructions.isNotEmpty()) }
    var mobileUserAgent by remember { mutableStateOf<String?>(null) }
    var desktopUserAgent by remember { mutableStateOf<String?>(null) }
    var currentUrl by remember { mutableStateOf(initialUrl) }
    var progress by remember { mutableIntStateOf(0) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var captureStatus by remember { mutableStateOf<Pair<Boolean, String>?>(null) }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }

    fun applyViewportMode(wv: WebView, isDesktop: Boolean) {
        val mobUa = mobileUserAgent ?: wv.settings.userAgentString
        val deskUa = desktopUserAgent ?: mobUa
        wv.settings.userAgentString = if (isDesktop) deskUa else mobUa
        wv.settings.useWideViewPort = true
        wv.settings.loadWithOverviewMode = isDesktop
        wv.settings.layoutAlgorithm = WebSettings.LayoutAlgorithm.TEXT_AUTOSIZING
        wv.settings.textZoom = 100
        wv.setInitialScale(0)
    }

    val currentHost = remember(currentUrl) {
        runCatching { Uri.parse(currentUrl).host }.getOrNull().orEmpty().ifBlank { title }
    }

    fun wipeSessionData(wv: WebView?, onDone: (() -> Unit)? = null) {
        runCatching { WebStorage.getInstance().deleteAllData() }
        runCatching {
            wv?.stopLoading()
            wv?.clearCache(true)
            wv?.clearHistory()
            wv?.clearFormData()
        }
        runCatching {
            val cookies = CookieManager.getInstance()
            cookies.removeAllCookies {
                cookies.flush()
                onDone?.invoke()
            }
        }.onFailure {
            onDone?.invoke()
        }
    }

    val closeAndWipe: () -> Unit = {
        wipeSessionData(webViewRef)
        onDismiss()
    }

    DisposableEffect(Unit) {
        onDispose {
            wipeSessionData(webViewRef)
            runCatching { webViewRef?.destroy() }
            webViewRef = null
        }
    }

    Dialog(
        onDismissRequest = {
            if (showInstructions) {
                showInstructions = false
            } else {
                closeAndWipe()
            }
        },
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnBackPress = true,
            dismissOnClickOutside = false
        )
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .statusBarsPadding()
        ) {
            // Top bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surfaceContainer)
                    .padding(horizontal = 4.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = closeAndWipe,
                    modifier = Modifier.size(40.dp)
                ) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close browser")
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Lock,
                            contentDescription = null,
                            tint = statusSuccessColor(),
                            modifier = Modifier.size(12.dp)
                        )
                        Text(
                            text = "$currentHost • ${if (desktopMode) "Desktop" else "Mobile"} • Isolated",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                IconButton(
                    onClick = {
                        val next = !desktopMode
                        desktopMode = next
                        errorMessage = null
                        webViewRef?.let { wv ->
                            applyViewportMode(wv, next)
                            wv.reload()
                        }
                    },
                    modifier = Modifier.size(40.dp)
                ) {
                    Icon(
                        imageVector = if (desktopMode) Icons.Rounded.Smartphone else Icons.Rounded.DesktopWindows,
                        contentDescription = if (desktopMode) "Switch to mobile view" else "Switch to desktop view"
                    )
                }
                IconButton(
                    onClick = {
                        errorMessage = null
                        webViewRef?.reload()
                    },
                    modifier = Modifier.size(40.dp)
                ) {
                    Icon(Icons.Rounded.Refresh, contentDescription = "Reload")
                }
                IconButton(
                    onClick = {
                        runCatching {
                            val chooser = Intent.createChooser(
                                Intent(Intent.ACTION_VIEW, Uri.parse(currentUrl)),
                                "Open in browser"
                            )
                            context.startActivity(chooser)
                        }
                    },
                    modifier = Modifier.size(40.dp)
                ) {
                    Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = "Open externally")
                }
            }

            if (progress in 1..99) {
                LinearProgressIndicator(
                    progress = { progress / 100f },
                    modifier = Modifier.fillMaxWidth()
                )
            } else {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            }

            // Helpful copy-and-close banner
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                shape = RoundedCornerShape(0.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = if (clipboardActions.isNotEmpty()) {
                        "Isolated session (no page reading). Copy a key below, then tap a button at the bottom to fill it masked & clear clipboard."
                    } else {
                        "Isolated session: cookies & login are cleared when you close this view. Copy your key, then tap × to paste it back."
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                )
            }

            if (quickLinks.isNotEmpty()) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    shape = RoundedCornerShape(0.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        quickLinks.forEach { link ->
                            val active = link.isActive(currentUrl)
                            OutlinedButton(
                                onClick = {
                                    errorMessage = null
                                    captureStatus = null
                                    webViewRef?.loadUrl(link.url)
                                },
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                border = BorderStroke(
                                    1.dp,
                                    if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                                ),
                                colors = ButtonDefaults.outlinedButtonColors(
                                    containerColor = if (active) {
                                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)
                                    } else {
                                        MaterialTheme.colorScheme.surfaceContainerHigh
                                    },
                                    contentColor = if (active) {
                                        MaterialTheme.colorScheme.onPrimaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    }
                                ),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Link,
                                    contentDescription = null,
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(Modifier.width(5.dp))
                                Text(
                                    text = link.label,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            }

            errorMessage?.let { err ->
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer,
                    shape = RoundedCornerShape(0.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = err,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    )
                }
            }

            if (instructions.isNotEmpty()) {
                val warnColor = statusWarningColor()
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    shape = RoundedCornerShape(0.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Surface(
                        onClick = {
                            showInstructionHint = false
                            showInstructions = true
                        },
                        shape = RoundedCornerShape(12.dp),
                        color = warnColor.copy(alpha = 0.14f),
                        border = BorderStroke(1.2.dp, warnColor.copy(alpha = 0.65f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 7.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Info,
                                contentDescription = null,
                                tint = warnColor,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "Instruction",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Tap anytime to view steps",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.weight(1f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Icon(
                                imageVector = Icons.Rounded.ChevronRight,
                                contentDescription = "Open instructions",
                                tint = warnColor,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                AndroidView(
                    factory = { ctx ->
                        WebView(ctx).apply {
                            webViewRef = this
                            layoutParams = ViewGroup.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.MATCH_PARENT
                            )
                            setBackgroundColor(android.graphics.Color.WHITE)

                            settings.javaScriptEnabled = true
                            settings.domStorageEnabled = true
                            settings.allowFileAccess = false
                            settings.allowContentAccess = false
                            settings.mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                            settings.setSupportMultipleWindows(false)
                            settings.builtInZoomControls = true
                            settings.displayZoomControls = false
                            // Derive clean Mobile & Desktop Chrome UAs from the device WebView version
                            val rawUa = settings.userAgentString
                            val cleanMobileUa = rawUa
                                .replace("; wv", "")
                                .replace("Version/4.0 ", "")
                            val chromeVersion = Regex("Chrome/([\\d.]+)").find(rawUa)
                                ?.groupValues?.getOrNull(1)
                                ?: "131.0.0.0"
                            val cleanDesktopUa =
                                "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/$chromeVersion Safari/537.36"
                            mobileUserAgent = cleanMobileUa
                            desktopUserAgent = cleanDesktopUa
                            applyViewportMode(this, desktopMode)
                            @Suppress("DEPRECATION")
                            settings.saveFormData = false
                            CookieManager.getInstance().setAcceptCookie(true)
                            CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)

                            webViewClient = object : WebViewClient() {
                                override fun shouldOverrideUrlLoading(
                                    view: WebView?,
                                    request: WebResourceRequest?
                                ): Boolean {
                                    val scheme = request?.url?.scheme?.lowercase().orEmpty()
                                    // Keep HTTP/HTTPS inside this dialog; block app deep-links (twitch://, steam://, intent://).
                                    return scheme != "https" && scheme != "http"
                                }

                                override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                                    super.onPageStarted(view, url, favicon)
                                    errorMessage = null
                                    if (!url.isNullOrBlank()) currentUrl = url
                                }

                                override fun onPageFinished(view: WebView?, url: String?) {
                                    super.onPageFinished(view, url)
                                    if (!url.isNullOrBlank()) currentUrl = url
                                    syncTwitchConsoleMobileCss(view, url, desktopMode)
                                }

                                override fun doUpdateVisitedHistory(view: WebView?, url: String?, isReload: Boolean) {
                                    super.doUpdateVisitedHistory(view, url, isReload)
                                    if (!url.isNullOrBlank()) currentUrl = url
                                    syncTwitchConsoleMobileCss(view, url, desktopMode)
                                }

                                override fun onReceivedError(
                                    view: WebView?,
                                    request: WebResourceRequest?,
                                    error: WebResourceError?
                                ) {
                                    super.onReceivedError(view, request, error)
                                    if (request?.isForMainFrame == true) {
                                        errorMessage = "Could not load page: ${error?.description ?: "Network error"}. You can tap the external icon (↗) to open in Chrome."
                                    }
                                }
                            }

                            webChromeClient = object : WebChromeClient() {
                                override fun onProgressChanged(view: WebView?, newProgress: Int) {
                                    progress = newProgress
                                }
                            }

                            setOnKeyListener { _, keyCode, event ->
                                if (keyCode == KeyEvent.KEYCODE_BACK && event.action == KeyEvent.ACTION_UP && canGoBack()) {
                                    goBack()
                                    true
                                } else {
                                    false
                                }
                            }

                            // Wait for async cookie wipe to finish BEFORE starting initial load so auth cookies aren't wiped mid-flight
                            wipeSessionData(null) {
                                post {
                                    if (webViewRef != null) {
                                        loadUrl(initialUrl)
                                    }
                                }
                            }
                        }
                    },
                    modifier = Modifier.fillMaxSize()
                )

                // Hovering callout note pointing straight up to the Instruction card
                androidx.compose.animation.AnimatedVisibility(
                    visible = showInstructionHint && instructions.isNotEmpty() && !showInstructions,
                    enter = fadeIn() + scaleIn(initialScale = 0.94f),
                    exit = fadeOut() + scaleOut(targetScale = 0.94f),
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(horizontal = 16.dp, vertical = 2.dp)
                ) {
                    val pointerColor = MaterialTheme.colorScheme.primary
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Canvas(modifier = Modifier.size(width = 20.dp, height = 10.dp)) {
                            val path = Path().apply {
                                moveTo(size.width / 2f, 0f)
                                lineTo(size.width, size.height)
                                lineTo(0f, size.height)
                                close()
                            }
                            drawPath(path = path, color = pointerColor)
                        }
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = pointerColor,
                            shadowElevation = 10.dp,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 14.dp, end = 8.dp, top = 10.dp, bottom = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(
                                    text = buildAnnotatedString {
                                        append("Tap the ")
                                        withStyle(SpanStyle(fontWeight = FontWeight.ExtraBold)) {
                                            append("Instruction")
                                        }
                                        append(" button above anytime to check the steps without leaving this page.")
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.weight(1f)
                                )
                                TextButton(
                                    onClick = { showInstructionHint = false },
                                    colors = ButtonDefaults.textButtonColors(
                                        containerColor = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.18f),
                                        contentColor = MaterialTheme.colorScheme.onPrimary
                                    ),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
                                ) {
                                    Text(
                                        text = "GOT IT",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.ExtraBold
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (clipboardActions.isNotEmpty()) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    shape = RoundedCornerShape(0.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        captureStatus?.let { (isError, message) ->
                            Text(
                                text = message,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = if (isError) MaterialTheme.colorScheme.error else statusSuccessColor()
                            )
                        }
                        val extractedFromUrl = urlCaptureAction?.extractValue?.invoke(currentUrl)
                        if (urlCaptureAction != null && extractedFromUrl != null) {
                            val okColor = statusSuccessColor()
                            OutlinedButton(
                                onClick = {
                                    urlCaptureAction.onCaptured(extractedFromUrl)
                                    val othersDone = clipboardActions.indices
                                        .filter { it != urlCaptureAction.targetActionIndex }
                                        .all { clipboardActions[it].isCaptured }
                                    if (autoCloseWhenAllCaptured && othersDone) {
                                        onAllCaptured?.invoke()
                                        closeAndWipe()
                                    } else {
                                        captureStatus = false to "${urlCaptureAction.capturedLabel} captured from current URL."
                                    }
                                },
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                border = BorderStroke(1.dp, okColor),
                                colors = ButtonDefaults.outlinedButtonColors(
                                    containerColor = okColor.copy(alpha = 0.14f),
                                    contentColor = okColor
                                ),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.CheckCircle,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = "${urlCaptureAction.label} (${extractedFromUrl.removePrefix("https://steamcommunity.com")})",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            val okColor = statusSuccessColor()
                            clipboardActions.forEachIndexed { index, action ->
                                OutlinedButton(
                                    onClick = {
                                        val raw = readClipboardText(context).orEmpty()
                                        val err = action.validator(raw)
                                        if (err != null) {
                                            captureStatus = true to err
                                        } else {
                                            action.onCaptured(raw)
                                            clearClipboard(context)
                                            val othersDone = clipboardActions.indices
                                                .filter { it != index }
                                                .all { clipboardActions[it].isCaptured }
                                            if (autoCloseWhenAllCaptured && othersDone) {
                                                onAllCaptured?.invoke()
                                                closeAndWipe()
                                            } else {
                                                captureStatus = false to "${action.capturedLabel} captured (masked & clipboard cleared)."
                                            }
                                        }
                                    },
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                                    border = BorderStroke(
                                        1.dp,
                                        if (action.isCaptured) okColor else MaterialTheme.colorScheme.outline
                                    ),
                                    colors = ButtonDefaults.outlinedButtonColors(
                                        containerColor = if (action.isCaptured) {
                                            okColor.copy(alpha = 0.14f)
                                        } else {
                                            MaterialTheme.colorScheme.surfaceContainerHigh
                                        },
                                        contentColor = if (action.isCaptured) {
                                            okColor
                                        } else {
                                            MaterialTheme.colorScheme.onSurface
                                        }
                                    ),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(
                                        imageVector = if (action.isCaptured) {
                                            Icons.Rounded.CheckCircle
                                        } else {
                                            Icons.Rounded.ContentPaste
                                        },
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = if (action.isCaptured) action.capturedLabel else action.label,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // In-dialog instructions overlay (keeps the logged-in WebView untouched underneath)
        AnimatedVisibility(
            visible = showInstructions && instructions.isNotEmpty(),
            enter = fadeIn() + scaleIn(initialScale = 0.96f),
            exit = fadeOut() + scaleOut(targetScale = 0.96f)
        ) {
            val warnColor = statusWarningColor()
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.58f))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = { showInstructions = false }
                    )
                    .padding(horizontal = 18.dp, vertical = 28.dp),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    tonalElevation = 8.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 560.dp)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = {}
                        )
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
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
                                text = instructionsTitle,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(
                                onClick = { showInstructions = false },
                                modifier = Modifier.size(34.dp)
                            ) {
                                Icon(Icons.Rounded.Close, contentDescription = "Close instructions")
                            }
                        }

                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                        Column(
                            modifier = Modifier
                                .weight(1f, fill = false)
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            instructions.forEachIndexed { index, stepText ->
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
                                            text = "${index + 1}",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer
                                        )
                                    }
                                    Text(
                                        text = stepText,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }

                        Button(
                            onClick = { showInstructions = false },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "Got it, back to page",
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
        }
    }
}

