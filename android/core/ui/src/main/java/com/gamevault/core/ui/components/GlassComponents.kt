package com.gamevault.core.ui.components

import android.os.Build
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * True when the active MaterialTheme is dark (AMOLED black).
 */
@Composable
fun isAmoledDark(): Boolean = MaterialTheme.colorScheme.background.luminance() < 0.2f

/**
 * High-contrast semantic status colors passing WCAG AA across both Light and True AMOLED Dark.
 */
@Composable
fun statusSuccessColor(): Color = if (isAmoledDark()) Color(0xFF4ADE80) else Color(0xFF15803D)

@Composable
fun statusWarningColor(): Color = if (isAmoledDark()) Color(0xFFFBBF24) else Color(0xFFB45309)

/**
 * Richer frosted-glass gradient fill tuned for crisp text contrast on both
 * Light (#F7F8FC) and True AMOLED Dark (#000000) themes.
 */
@Composable
fun glassFillBrush(emphasized: Boolean = false): Brush {
    val dark = isAmoledDark()
    return if (dark) {
        val top = if (emphasized) Color(0xFF2B2D45).copy(alpha = 0.94f) else Color(0xFF212336).copy(alpha = 0.90f)
        val mid = if (emphasized) Color(0xFF1E2031).copy(alpha = 0.92f) else Color(0xFF171825).copy(alpha = 0.88f)
        val bottom = if (emphasized) Color(0xFF151623).copy(alpha = 0.93f) else Color(0xFF12131D).copy(alpha = 0.89f)
        Brush.linearGradient(colors = listOf(top, mid, bottom))
    } else {
        val top = if (emphasized) Color.White.copy(alpha = 0.95f) else Color.White.copy(alpha = 0.91f)
        val mid = if (emphasized) Color(0xFFF5F7FE).copy(alpha = 0.92f) else Color(0xFFF7F8FD).copy(alpha = 0.87f)
        val bottom = if (emphasized) Color(0xFFE9EEFC).copy(alpha = 0.90f) else Color(0xFFEEF1FA).copy(alpha = 0.85f)
        Brush.linearGradient(colors = listOf(top, mid, bottom))
    }
}

/**
 * Soft top-edge frosted specular sheen layered beneath card content (never blurs text/icons).
 */
@Composable
fun glassFrostSheenBrush(): Brush {
    val dark = isAmoledDark()
    return if (dark) {
        Brush.verticalGradient(
            0.0f to Color.White.copy(alpha = 0.14f),
            0.35f to Color(0xFF93A0FF).copy(alpha = 0.05f),
            1.0f to Color.Transparent
        )
    } else {
        Brush.verticalGradient(
            0.0f to Color.White.copy(alpha = 0.65f),
            0.40f to Color.White.copy(alpha = 0.16f),
            1.0f to Color.Transparent
        )
    }
}

/**
 * Luminous double-edge rim border simulating thick frosted-glass refraction.
 */
@Composable
fun glassBorderStroke(emphasized: Boolean = false, width: Dp = 1.dp): BorderStroke {
    val dark = isAmoledDark()
    val brush = if (dark) {
        Brush.linearGradient(
            colors = listOf(
                Color.White.copy(alpha = if (emphasized) 0.34f else 0.24f),
                Color(0xFF93A0FF).copy(alpha = if (emphasized) 0.28f else 0.16f),
                Color(0xFF42455E).copy(alpha = 0.55f)
            )
        )
    } else {
        Brush.linearGradient(
            colors = listOf(
                Color.White.copy(alpha = 1.0f),
                Color(0xFFB7C2D9).copy(alpha = if (emphasized) 0.82f else 0.68f),
                Color(0xFFC7D2FE).copy(alpha = 0.85f)
            )
        )
    }
    return BorderStroke(width, brush)
}

/**
 * Reusable frosted-glass card with a dedicated blurred frost layer (Android 12+),
 * richer opacity for high text contrast, specular sheen, and crisp rim border.
 */
@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(18.dp),
    emphasized: Boolean = false,
    elevation: Dp = if (emphasized) 10.dp else 3.dp,
    onClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit
) {
    val dark = isAmoledDark()
    val border = glassBorderStroke(emphasized = emphasized, width = if (emphasized) 1.2.dp else 1.dp)
    val fill = glassFillBrush(emphasized = emphasized)
    val sheen = glassFrostSheenBrush()
    val shadowColor = if (dark) Color(0xFF6366F1).copy(alpha = 0.24f) else Color(0xFF1E1B4B).copy(alpha = 0.14f)
    val blurModifier = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        Modifier.blur(if (emphasized) 22.dp else 16.dp)
    } else {
        Modifier
    }

    Box(
        modifier = modifier
            .then(
                if (elevation > 0.dp) {
                    Modifier.shadow(
                        elevation = elevation,
                        shape = shape,
                        ambientColor = shadowColor,
                        spotColor = shadowColor,
                        clip = false
                    )
                } else {
                    Modifier
                }
            )
            .clip(shape)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
    ) {
        // Isolated blurred frosted layer so foreground text/icons stay razor-sharp
        Box(
            modifier = Modifier
                .matchParentSize()
                .then(blurModifier)
                .background(fill)
        )
        // Subtle inner frosted sheen highlight along the top edge
        Box(
            modifier = Modifier
                .matchParentSize()
                .background(sheen)
        )
        // Foreground content (inherits theme onSurface & stays razor-sharp above blurred frost layer)
        CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onSurface) {
            content()
        }
        // Crisp rim-light border drawn on top so edges stay sharp over blurred fill
        Box(
            modifier = Modifier
                .matchParentSize()
                .border(border, shape)
        )
    }
}

/**
 * Smooth, softly blurred ambient aura behind app content so frosted glass cards and
 * the floating capsule nav bar show rich depth while keeping true #000000 on AMOLED.
 */
@Composable
fun AmbientGlassBackdrop(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val dark = isAmoledDark()
    val baseBg = MaterialTheme.colorScheme.background
    val topGlow = if (dark) Color(0xFF4F46E5).copy(alpha = 0.20f) else Color(0xFF6366F1).copy(alpha = 0.13f)
    val sideGlow = if (dark) Color(0xFF06B6D4).copy(alpha = 0.13f) else Color(0xFF22D3EE).copy(alpha = 0.10f)
    val bottomGlow = if (dark) Color(0xFF9333EA).copy(alpha = 0.12f) else Color(0xFFEC4899).copy(alpha = 0.08f)

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(baseBg)
    ) {
        // Separate blurred ambient mesh layer (keeps foreground UI crystal sharp)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .then(if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) Modifier.blur(48.dp) else Modifier)
                .drawBehind {
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(topGlow, Color.Transparent),
                            center = Offset(size.width * 0.12f, size.height * 0.08f),
                            radius = size.maxDimension * 0.62f
                        ),
                        center = Offset(size.width * 0.12f, size.height * 0.08f),
                        radius = size.maxDimension * 0.62f
                    )
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(sideGlow, Color.Transparent),
                            center = Offset(size.width * 0.92f, size.height * 0.38f),
                            radius = size.maxDimension * 0.50f
                        ),
                        center = Offset(size.width * 0.92f, size.height * 0.38f),
                        radius = size.maxDimension * 0.50f
                    )
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(bottomGlow, Color.Transparent),
                            center = Offset(size.width * 0.48f, size.height * 0.94f),
                            radius = size.maxDimension * 0.54f
                        ),
                        center = Offset(size.width * 0.48f, size.height * 0.94f),
                        radius = size.maxDimension * 0.54f
                    )
                }
        )
        content()
    }
}
