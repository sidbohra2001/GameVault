package com.gamevault.core.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.gamevault.core.model.ThemeMode

// Light palette: clean minimalist off-white canvas with cobalt-indigo accent
private val LightColors = lightColorScheme(
    primary = Color(0xFF4F46E5),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFE6E4FF),
    onPrimaryContainer = Color(0xFF140C6E),
    secondary = Color(0xFF0E7490),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFCFFAFE),
    onSecondaryContainer = Color(0xFF063A48),
    tertiary = Color(0xFFDB2777),
    onTertiary = Color(0xFFFFFFFF),
    background = Color(0xFFF7F8FC),
    onBackground = Color(0xFF10121A),
    surface = Color(0xFFF7F8FC),
    onSurface = Color(0xFF10121A),
    surfaceVariant = Color(0xFFECEEF6),
    onSurfaceVariant = Color(0xFF52586D),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF3F4FA),
    surfaceContainer = Color(0xFFFFFFFF),
    surfaceContainerHigh = Color(0xFFEBEDF6),
    surfaceContainerHighest = Color(0xFFE1E4F0),
    outline = Color(0xFFCED3E2),
    outlineVariant = Color(0xFFE3E7F1),
    error = Color(0xFFDC2626),
    onError = Color(0xFFFFFFFF)
)

// True AMOLED dark palette: #000000 base with stepped charcoal layers for crisp separation
private val AmoledDarkColors = darkColorScheme(
    primary = Color(0xFF818CF8),
    onPrimary = Color(0xFF0D0E2B),
    primaryContainer = Color(0xFF23265A),
    onPrimaryContainer = Color(0xFFE0E2FF),
    secondary = Color(0xFF22D3EE),
    onSecondary = Color(0xFF04262E),
    secondaryContainer = Color(0xFF0D3A45),
    onSecondaryContainer = Color(0xFFC9F6FF),
    tertiary = Color(0xFFF472B6),
    onTertiary = Color(0xFF3B0622),
    background = Color(0xFF000000),
    onBackground = Color(0xFFF4F4F8),
    surface = Color(0xFF000000),
    onSurface = Color(0xFFF4F4F8),
    surfaceVariant = Color(0xFF181822),
    onSurfaceVariant = Color(0xFFA6A8BD),
    surfaceContainerLowest = Color(0xFF000000),
    surfaceContainerLow = Color(0xFF0B0B10),
    surfaceContainer = Color(0xFF14141C),
    surfaceContainerHigh = Color(0xFF1E1E29),
    surfaceContainerHighest = Color(0xFF282836),
    outline = Color(0xFF323244),
    outlineVariant = Color(0xFF20202C),
    error = Color(0xFFF87171),
    onError = Color(0xFF2E0707)
)

private val GameVaultTypography = Typography(
    displaySmall = TextStyle(fontSize = 32.sp, lineHeight = 38.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.5).sp),
    headlineMedium = TextStyle(fontSize = 26.sp, lineHeight = 32.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.4).sp),
    headlineSmall = TextStyle(fontSize = 22.sp, lineHeight = 28.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.2).sp),
    titleLarge = TextStyle(fontSize = 19.sp, lineHeight = 25.sp, fontWeight = FontWeight.SemiBold),
    titleMedium = TextStyle(fontSize = 16.sp, lineHeight = 22.sp, fontWeight = FontWeight.SemiBold),
    titleSmall = TextStyle(fontSize = 14.sp, lineHeight = 20.sp, fontWeight = FontWeight.SemiBold),
    bodyLarge = TextStyle(fontSize = 15.sp, lineHeight = 22.sp, fontWeight = FontWeight.Normal),
    bodyMedium = TextStyle(fontSize = 13.sp, lineHeight = 19.sp, fontWeight = FontWeight.Normal),
    labelLarge = TextStyle(fontSize = 13.sp, lineHeight = 18.sp, fontWeight = FontWeight.SemiBold),
    labelMedium = TextStyle(fontSize = 11.sp, lineHeight = 15.sp, fontWeight = FontWeight.Medium)
)

@Composable
fun GameVaultTheme(
    themeMode: ThemeMode = ThemeMode.LIGHT,
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit
) {
    val useDark = when (themeMode) {
        ThemeMode.LIGHT -> false
        ThemeMode.AMOLED_DARK -> true
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }
    val context = LocalContext.current
    val scheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            if (useDark) {
                // Keep true AMOLED black canvas even when Dynamic Color is enabled
                dynamicDarkColorScheme(context).copy(
                    background = Color.Black,
                    surface = Color.Black,
                    surfaceContainerLowest = Color.Black,
                    surfaceContainerLow = Color(0xFF0B0B10),
                    surfaceContainer = Color(0xFF14141C),
                    surfaceContainerHigh = Color(0xFF1E1E29),
                    outline = Color(0xFF323244),
                    outlineVariant = Color(0xFF20202C)
                )
            } else {
                dynamicLightColorScheme(context)
            }
        }
        useDark -> AmoledDarkColors
        else -> LightColors
    }

    MaterialTheme(
        colorScheme = scheme,
        typography = GameVaultTypography,
        content = content
    )
}
