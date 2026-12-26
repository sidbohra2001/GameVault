package com.gamevault.core.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.SportsEsports
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.gamevault.core.model.GameSummary
import com.gamevault.core.model.SteamOwnedGame
import com.gamevault.core.model.UserCategory
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

val CategoryColors = listOf(
    "#4F46E5", "#0891B2", "#16A34A", "#DB2777",
    "#D97706", "#7C3AED", "#DC2626", "#0D9488"
)

val CategoryIcons = listOf("controller", "bookmark", "trophy", "star", "sparkles", "folder")

fun parseHexColor(hex: String, fallback: Color = Color(0xFF4F46E5)): Color =
    runCatching { Color(android.graphics.Color.parseColor(hex)) }.getOrDefault(fallback)

fun categoryIconFor(key: String): ImageVector = when (key.lowercase()) {
    "controller" -> Icons.Rounded.SportsEsports
    "bookmark" -> Icons.Rounded.Bookmark
    "trophy" -> Icons.Rounded.EmojiEvents
    "star" -> Icons.Rounded.Star
    "sparkles" -> Icons.Rounded.AutoAwesome
    else -> Icons.Rounded.Folder
}

/** Crisp geometric Steam emblem (piston/crank) rendered natively without external assets. */
@Composable
fun SteamLogoIcon(
    tint: Color = Color.White,
    modifier: Modifier = Modifier.size(16.dp)
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val stroke = Stroke(width = w * 0.11f, cap = StrokeCap.Round)
        // Outer ring
        drawCircle(
            color = tint,
            radius = w * 0.44f,
            center = Offset(w * 0.50f, h * 0.50f),
            style = Stroke(width = w * 0.09f)
        )
        // Upper-right gear circle
        val topCenter = Offset(w * 0.64f, h * 0.37f)
        drawCircle(color = tint, radius = w * 0.15f, center = topCenter, style = Stroke(width = w * 0.085f))
        drawCircle(color = tint, radius = w * 0.06f, center = topCenter)
        // Lower-left pivot circle
        val botCenter = Offset(w * 0.37f, h * 0.63f)
        drawCircle(color = tint, radius = w * 0.105f, center = botCenter, style = Stroke(width = w * 0.08f))
        // Connecting crank arm + left stem
        drawLine(color = tint, start = Offset(w * 0.43f, h * 0.56f), end = Offset(w * 0.55f, h * 0.45f), strokeWidth = w * 0.13f, cap = StrokeCap.Round)
        drawLine(color = tint, start = Offset(w * 0.08f, h * 0.52f), end = botCenter, strokeWidth = stroke.width, cap = StrokeCap.Round)
    }
}

@Composable
fun GameCard(
    game: GameSummary,
    isFavorite: Boolean,
    isCategorized: Boolean,
    onClick: () -> Unit,
    onToggleFavorite: () -> Unit,
    onOpenLists: () -> Unit,
    modifier: Modifier = Modifier,
    priceLabel: String? = null,
    isDiscounted: Boolean = false,
    isOwnedOnSteam: Boolean = false
) {
    val haptic = LocalHapticFeedback.current
    val heartScale by animateFloatAsState(
        targetValue = if (isFavorite) 1.12f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
        label = "heartScale"
    )
    val heartColor by animateColorAsState(
        targetValue = if (isFavorite) Color(0xFFF43F5E) else Color.White,
        label = "heartColor"
    )

    GlassCard(
        modifier = modifier,
        shape = RoundedCornerShape(18.dp),
        elevation = 3.dp,
        onClick = onClick
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(3f / 4f)
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            ) {
                if (game.coverUrl.isNotBlank()) {
                    AsyncImage(
                        model = game.coverUrl,
                        contentDescription = game.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Icon(
                        imageVector = Icons.Outlined.SportsEsports,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier
                            .size(40.dp)
                            .align(Alignment.Center)
                    )
                }

                // Rating badge
                game.displayRating?.let { score ->
                    RatingBadge(
                        score = score,
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(8.dp)
                    )
                }

                // Current PC Price pill (from CheapShark)
                if (!priceLabel.isNullOrBlank()) {
                    Surface(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(8.dp),
                        shape = RoundedCornerShape(8.dp),
                        color = if (isDiscounted) {
                            Color(0xFF15803D).copy(alpha = 0.94f)
                        } else {
                            Color.Black.copy(alpha = 0.72f)
                        }
                    ) {
                        Text(
                            text = priceLabel,
                            color = Color.White,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                            maxLines = 1
                        )
                    }
                }

                // Steam library ownership pill (bottom-end corner)
                if (isOwnedOnSteam) {
                    Surface(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(8.dp),
                        shape = RoundedCornerShape(8.dp),
                        color = Color(0xFF1B2838).copy(alpha = 0.92f),
                        border = BorderStroke(1.dp, Color(0xFF66C0F4).copy(alpha = 0.65f))
                    ) {
                        Box(
                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 4.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            SteamLogoIcon(
                                tint = Color(0xFF66C0F4),
                                modifier = Modifier.size(15.dp)
                            )
                        }
                    }
                }

                // Quick Favorite & Save-to-Lists pills
                Column(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Surface(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onToggleFavorite()
                        },
                        shape = CircleShape,
                        color = Color.Black.copy(alpha = 0.56f),
                        modifier = Modifier.size(32.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = if (isFavorite) Icons.Rounded.Favorite else Icons.Outlined.FavoriteBorder,
                                contentDescription = "Toggle favorite",
                                tint = heartColor,
                                modifier = Modifier
                                    .size(17.dp)
                                    .scale(heartScale)
                            )
                        }
                    }
                    Surface(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onOpenLists()
                        },
                        shape = CircleShape,
                        color = Color.Black.copy(alpha = 0.56f),
                        modifier = Modifier.size(32.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = if (isCategorized) Icons.Rounded.Bookmark else Icons.Outlined.BookmarkBorder,
                                contentDescription = "Save to category",
                                tint = if (isCategorized) Color(0xFF38BDF8) else Color.White,
                                modifier = Modifier.size(17.dp)
                            )
                        }
                    }
                }
            }

            Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp)) {
                Text(
                    text = game.title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(2.dp))
                val meta = buildString {
                    game.releaseYear?.let { append(it) } ?: append("TBA")
                    game.genres.firstOrNull()?.let { append(" • $it") }
                }
                Text(
                    text = meta,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

/** Sleek Steam-library owned game card matching GameCard dimensions and frosted glass style. */
@Composable
fun SteamOwnedGameCard(
    steamGame: SteamOwnedGame,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    fallbackVerticalCoverUrl: String? = null
) {
    val playtimeLabel = when {
        steamGame.playtimeForeverMin <= 0 -> "Unplayed"
        steamGame.playtimeForeverMin < 60 -> "${steamGame.playtimeForeverMin}m"
        steamGame.playtimeForeverMin >= 6000 -> String.format(Locale.US, "%.0fh", steamGame.playtimeForeverMin / 60.0)
        else -> String.format(Locale.US, "%.1fh", steamGame.playtimeForeverMin / 60.0)
    }
    val subtitle = if (steamGame.lastPlayedEpochSec > 0L) {
        val d = SimpleDateFormat("d MMM yy", Locale.US).format(Date(steamGame.lastPlayedEpochSec * 1000L))
        "Played $d"
    } else {
        "Not played yet"
    }

    val candidates = remember(steamGame.appId, steamGame.resolvedPosterUrl, steamGame.resolvedHeaderUrl, fallbackVerticalCoverUrl) {
        buildList {
            // Exact hashed Steam vertical poster from IStoreBrowseService (fixes 2025/2026+ games like F1 25!)
            if (steamGame.resolvedPosterUrl.isNotBlank()) add(steamGame.resolvedPosterUrl)
            // Legacy unhashed Steam vertical 600x900 posters
            add("https://shared.akamai.steamstatic.com/store_item_assets/steam/apps/${steamGame.appId}/library_600x900.jpg")
            add("https://cdn.cloudflare.steamstatic.com/steam/apps/${steamGame.appId}/library_600x900.jpg")
            // Cached IGDB vertical cover if available
            if (!fallbackVerticalCoverUrl.isNullOrBlank()) {
                add(fallbackVerticalCoverUrl)
            }
            // High-res Steam landscape art fallbacks
            if (steamGame.resolvedHeaderUrl.isNotBlank()) add(steamGame.resolvedHeaderUrl)
            add("https://shared.akamai.steamstatic.com/store_item_assets/steam/apps/${steamGame.appId}/capsule_616x353.jpg")
            add("https://cdn.cloudflare.steamstatic.com/steam/apps/${steamGame.appId}/capsule_616x353.jpg")
            add("https://shared.akamai.steamstatic.com/store_item_assets/steam/apps/${steamGame.appId}/header.jpg")
            add("https://cdn.cloudflare.steamstatic.com/steam/apps/${steamGame.appId}/header.jpg")
        }.distinct()
    }
    var candidateIdx by remember(steamGame.appId, steamGame.resolvedPosterUrl, fallbackVerticalCoverUrl) { mutableIntStateOf(0) }
    val currentUrl = candidates.getOrNull(candidateIdx)
    val isVerticalPoster = currentUrl != null && (
        currentUrl.contains("library_capsule") ||
            currentUrl.contains("library_600x900") ||
            currentUrl.contains("t_cover_big")
    )
    val canBlur = android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S

    GlassCard(
        modifier = modifier,
        shape = RoundedCornerShape(18.dp),
        elevation = 3.dp,
        onClick = onClick
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(3f / 4f)
                    .background(Color(0xFF1B2838))
            ) {
                SteamLogoIcon(
                    tint = Color(0xFF66C0F4).copy(alpha = 0.35f),
                    modifier = Modifier
                        .size(46.dp)
                        .align(Alignment.Center)
                )
                if (!currentUrl.isNullOrBlank()) {
                    androidx.compose.runtime.key(currentUrl) {
                        if (isVerticalPoster) {
                        AsyncImage(
                            model = currentUrl,
                            contentDescription = steamGame.name,
                            contentScale = ContentScale.Crop,
                            onError = {
                                if (candidateIdx < candidates.lastIndex) {
                                    candidateIdx += 1
                                }
                            },
                            modifier = Modifier.fillMaxSize()
                        )
                    } else if (canBlur) {
                        // Full-bleed blurred backdrop + crisp uncropped foreground so landscape art fills the whole card cleanly
                        AsyncImage(
                            model = currentUrl,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxSize()
                                .blur(18.dp)
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(Color.Black.copy(alpha = 0.25f))
                        )
                        AsyncImage(
                            model = currentUrl,
                            contentDescription = steamGame.name,
                            contentScale = ContentScale.FillWidth,
                            onError = {
                                if (candidateIdx < candidates.lastIndex) {
                                    candidateIdx += 1
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .align(Alignment.Center)
                        )
                    } else {
                        // Pre-Android 12: fill entire card cleanly with Crop
                        AsyncImage(
                            model = currentUrl,
                            contentDescription = steamGame.name,
                            contentScale = ContentScale.Crop,
                            onError = {
                                if (candidateIdx < candidates.lastIndex) {
                                    candidateIdx += 1
                                }
                            },
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    }
                }
                // Playtime badge (top-start)
                Surface(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(8.dp),
                    shape = RoundedCornerShape(8.dp),
                    color = Color.Black.copy(alpha = 0.72f)
                ) {
                    Text(
                        text = playtimeLabel,
                        color = Color.White,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                        maxLines = 1
                    )
                }
                // Steam ownership emblem (bottom-end)
                Surface(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(8.dp),
                    shape = RoundedCornerShape(8.dp),
                    color = Color(0xFF1B2838).copy(alpha = 0.92f),
                    border = BorderStroke(1.dp, Color(0xFF66C0F4).copy(alpha = 0.65f))
                ) {
                    Box(
                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 4.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        SteamLogoIcon(
                            tint = Color(0xFF66C0F4),
                            modifier = Modifier.size(15.dp)
                        )
                    }
                }
            }
            Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp)) {
                Text(
                    text = steamGame.name,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
fun RatingBadge(score: Double, modifier: Modifier = Modifier) {
    val bg = when {
        score >= 90.0 -> Color(0xFF15803D)
        score >= 75.0 -> Color(0xFF0E7490)
        else -> Color(0xFFB45309)
    }
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(8.dp),
        color = bg.copy(alpha = 0.92f)
    ) {
        Text(
            text = String.format(Locale.US, "%.0f", score),
            color = Color.White,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
        )
    }
}

@Composable
fun ShimmerGameCard(modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "shimmer")
    val x by transition.animateFloat(
        initialValue = -300f,
        targetValue = 700f,
        animationSpec = infiniteRepeatable(tween(1150, easing = LinearEasing), RepeatMode.Restart),
        label = "shimmerX"
    )
    val base = MaterialTheme.colorScheme.surfaceContainerHigh
    val highlight = MaterialTheme.colorScheme.surfaceContainerHighest
    val brush = Brush.linearGradient(
        colors = listOf(base, highlight, base),
        start = Offset(x, 0f),
        end = Offset(x + 260f, 260f)
    )
    GlassCard(
        modifier = modifier,
        shape = RoundedCornerShape(18.dp),
        elevation = 2.dp
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(3f / 4f)
                    .background(brush)
            )
            Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Box(
                    Modifier
                        .fillMaxWidth(0.75f)
                        .height(14.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(brush)
                )
                Box(
                    Modifier
                        .fillMaxWidth(0.45f)
                        .height(11.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(brush)
                )
            }
        }
    }
}

@Composable
fun EmptyStateView(
    icon: ImageVector,
    title: String,
    message: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 28.dp, vertical = 40.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            modifier = Modifier.size(64.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(30.dp)
                )
            }
        }
        Text(title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onBackground)
        Text(message, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (actionLabel != null && onAction != null) {
            Spacer(Modifier.height(4.dp))
            Button(onClick = onAction) { Text(actionLabel) }
        }
    }
}

@Composable
fun ErrorBanner(
    message: String,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier
) {
    GlassCard(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        emphasized = true,
        elevation = 4.dp
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Rounded.CloudOff, contentDescription = null, tint = MaterialTheme.colorScheme.error)
            Spacer(Modifier.width(10.dp))
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            IconButton(onClick = onRetry) {
                Icon(Icons.Rounded.Refresh, contentDescription = "Retry", tint = MaterialTheme.colorScheme.primary)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SaveToListsBottomSheet(
    game: GameSummary,
    isFavorite: Boolean,
    assignedCategoryIds: Set<Long>,
    categories: List<UserCategory>,
    onToggleFavorite: () -> Unit,
    onToggleCategory: (Long) -> Unit,
    onCreateCategory: (name: String, colorHex: String, iconKey: String) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var showCreate by remember { mutableStateOf(false) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "Save \"${game.title}\"",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "Toggle Favorites or assign to one or more custom categories.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(4.dp))

            // Favorites row
            SheetToggleRow(
                label = "Favorites",
                subtitle = if (isFavorite) "Marked as favorite" else "Tap to add to Favorites",
                icon = if (isFavorite) Icons.Rounded.Favorite else Icons.Outlined.FavoriteBorder,
                accentColor = Color(0xFFF43F5E),
                selected = isFavorite,
                onClick = onToggleFavorite
            )

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            categories.forEach { cat ->
                val selected = assignedCategoryIds.contains(cat.id)
                val color = parseHexColor(cat.colorHex)
                SheetToggleRow(
                    label = cat.name,
                    subtitle = "${cat.gameCount} game${if (cat.gameCount == 1) "" else "s"}",
                    icon = categoryIconFor(cat.iconKey),
                    accentColor = color,
                    selected = selected,
                    onClick = { onToggleCategory(cat.id) }
                )
            }

            Spacer(Modifier.height(4.dp))
            Surface(
                onClick = { showCreate = true },
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(12.dp))
                    Text(
                        "Create New Category",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }
    }

    if (showCreate) {
        CategoryEditorDialog(
            title = "New Category",
            initialName = "",
            initialColor = CategoryColors.first(),
            initialIcon = CategoryIcons.first(),
            onDismiss = { showCreate = false },
            onSave = { name, color, icon ->
                onCreateCategory(name, color, icon)
                showCreate = false
            }
        )
    }
}

@Composable
private fun SheetToggleRow(
    label: String,
    subtitle: String,
    icon: ImageVector,
    accentColor: Color,
    selected: Boolean,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = if (selected) accentColor.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.65f),
        border = BorderStroke(
            1.dp,
            if (selected) accentColor.copy(alpha = 0.60f) else MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(accentColor.copy(alpha = 0.18f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = accentColor, modifier = Modifier.size(19.dp))
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(label, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
                Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (selected) {
                Icon(Icons.Rounded.Check, contentDescription = "Selected", tint = accentColor)
            }
        }
    }
}

@Composable
fun CategoryEditorDialog(
    title: String,
    initialName: String,
    initialColor: String,
    initialIcon: String,
    onDismiss: () -> Unit,
    onSave: (name: String, colorHex: String, iconKey: String) -> Unit
) {
    var name by remember { mutableStateOf(initialName) }
    var colorHex by remember { mutableStateOf(initialColor) }
    var iconKey by remember { mutableStateOf(initialIcon) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        title = { Text(title, style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Category Name") },
                    placeholder = { Text("e.g. Co-op Nights, Soulsborne") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Accent Color", style = MaterialTheme.typography.labelLarge)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(CategoryColors) { hex ->
                            val c = parseHexColor(hex)
                            val active = hex.equals(colorHex, ignoreCase = true)
                            Box(
                                modifier = Modifier
                                    .size(32.dp)
                                    .clip(CircleShape)
                                    .background(c)
                                    .clickable { colorHex = hex },
                                contentAlignment = Alignment.Center
                            ) {
                                if (active) {
                                    Icon(
                                        Icons.Rounded.Check,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Icon", style = MaterialTheme.typography.labelLarge)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(CategoryIcons) { key ->
                            val active = key == iconKey
                            val accent = parseHexColor(colorHex)
                            Surface(
                                onClick = { iconKey = key },
                                shape = CircleShape,
                                color = if (active) accent.copy(alpha = 0.22f) else MaterialTheme.colorScheme.surfaceContainer,
                                border = BorderStroke(
                                    1.dp,
                                    if (active) accent else MaterialTheme.colorScheme.outlineVariant
                                ),
                                modifier = Modifier.size(38.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = categoryIconFor(key),
                                        contentDescription = key,
                                        tint = if (active) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(name.trim(), colorHex, iconKey) },
                enabled = name.trim().isNotEmpty()
            ) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
