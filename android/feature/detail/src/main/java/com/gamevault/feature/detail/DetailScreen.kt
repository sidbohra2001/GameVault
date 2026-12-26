package com.gamevault.feature.detail

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.gamevault.core.model.CurrencyRate
import com.gamevault.core.model.GameDetail
import com.gamevault.core.model.GamePriceInfo
import com.gamevault.core.model.GameSummary
import com.gamevault.core.model.SteamPlayData
import com.gamevault.core.model.normalizeGameTitleKey
import com.gamevault.core.ui.components.EmptyStateView
import com.gamevault.core.ui.components.GameCard
import com.gamevault.core.ui.components.GlassCard
import com.gamevault.core.ui.components.RatingBadge
import java.util.Locale

data class DetailUiState(
    val isLoading: Boolean = true,
    val detail: GameDetail? = null,
    val priceInfo: GamePriceInfo? = null,
    val priceDiagnostic: String? = null,
    val isPriceRetryable: Boolean = false,
    val isPriceLoading: Boolean = false,
    val steamPlayData: SteamPlayData? = null,
    val isAchievementsLoading: Boolean = false,
    val error: String? = null
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DetailScreen(
    state: DetailUiState,
    isFavorite: Boolean,
    assignedCategoryCount: Int,
    favoriteIds: Set<Long>,
    categorizedIds: Set<Long>,
    showBackButton: Boolean,
    useCloseButton: Boolean = false,
    onBack: () -> Unit,
    onRetry: () -> Unit,
    onRetryPrice: (() -> Unit)? = null,
    onToggleFavorite: (GameSummary) -> Unit,
    onOpenLists: (GameSummary) -> Unit,
    onSimilarGameClick: (GameSummary) -> Unit,
    modifier: Modifier = Modifier,
    priceMap: Map<String, GamePriceInfo?> = emptyMap(),
    currencyRate: CurrencyRate = CurrencyRate(),
    steamOwnedKeys: Set<String> = emptySet()
) {
    val context = LocalContext.current
    var galleryStartIndex by remember { mutableStateOf<Int?>(null) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Transparent)
    ) {
        when {
            state.isLoading && state.detail == null -> {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            }
            state.detail == null -> {
                EmptyStateView(
                    icon = Icons.Rounded.Refresh,
                    title = "Couldn't load game details",
                    message = state.error ?: "Check your connection and try again.",
                    actionLabel = "Retry",
                    onAction = onRetry,
                    modifier = Modifier.align(Alignment.Center)
                )
            }
            else -> {
                val game = state.detail
                val summary = game.toSummary()
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = 36.dp),
                    verticalArrangement = Arrangement.spacedBy(18.dp)
                ) {
                    // Hero backdrop + overlapping cover
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(270.dp)
                        ) {
                            AsyncImage(
                                model = game.backdropUrl.ifBlank { game.coverUrl },
                                contentDescription = game.title,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                            Box(
                                Modifier
                                    .fillMaxSize()
                                    .background(
                                        Brush.verticalGradient(
                                            0.0f to Color.Black.copy(alpha = 0.25f),
                                            0.6f to Color.Black.copy(alpha = 0.35f),
                                            1.0f to MaterialTheme.colorScheme.background
                                        )
                                    )
                            )

                            if (showBackButton) {
                                Surface(
                                    onClick = onBack,
                                    shape = CircleShape,
                                    color = Color.Black.copy(alpha = 0.56f),
                                    modifier = Modifier
                                        .align(if (useCloseButton) Alignment.TopEnd else Alignment.TopStart)
                                        .padding(14.dp)
                                        .size(40.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = if (useCloseButton) Icons.Rounded.Close else Icons.AutoMirrored.Rounded.ArrowBack,
                                            contentDescription = if (useCloseButton) "Close details" else "Back",
                                            tint = Color.White
                                        )
                                    }
                                }
                            }

                            Row(
                                modifier = Modifier
                                    .align(Alignment.BottomStart)
                                    .padding(horizontal = 16.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.Bottom
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainer,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                    modifier = Modifier
                                        .width(108.dp)
                                        .aspectRatio(3f / 4f)
                                ) {
                                    AsyncImage(
                                        model = game.coverUrl,
                                        contentDescription = game.title,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                }
                                Spacer(Modifier.width(14.dp))
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = game.title,
                                        style = MaterialTheme.typography.headlineSmall,
                                        color = MaterialTheme.colorScheme.onBackground
                                    )
                                    Text(
                                        text = buildString {
                                            append(game.releaseDate)
                                            if (game.developers.isNotEmpty()) {
                                                append("  •  ${game.developers.first()}")
                                            }
                                        },
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        game.displayRating?.let { RatingBadge(it) }
                                        if (game.ratingCount > 0) {
                                            Text(
                                                "${game.ratingCount} ratings",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Action buttons
                    item {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            FilledTonalButton(
                                onClick = { onToggleFavorite(summary) },
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    if (isFavorite) Icons.Rounded.Favorite else Icons.Outlined.FavoriteBorder,
                                    contentDescription = null,
                                    tint = if (isFavorite) Color(0xFFF43F5E) else MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(if (isFavorite) "Favorited" else "Favorite")
                            }
                            Button(
                                onClick = { onOpenLists(summary) },
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    if (assignedCategoryCount > 0) Icons.Rounded.Bookmark else Icons.Outlined.BookmarkBorder,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(if (assignedCategoryCount > 0) "Lists ($assignedCategoryCount)" else "Add to List")
                            }
                        }
                    }

                    // Scores & quick meta
                    item {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            MetricTile(
                                label = "Critics",
                                value = game.aggregatedRating?.let { String.format(Locale.US, "%.1f", it) } ?: "—",
                                modifier = Modifier.weight(1f)
                            )
                            MetricTile(
                                label = "Users",
                                value = game.rating?.let { String.format(Locale.US, "%.1f", it) } ?: "—",
                                modifier = Modifier.weight(1f)
                            )
                            MetricTile(
                                label = "Release",
                                value = game.releaseYear?.toString() ?: "TBA",
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    // Steam Play Data (only shown when owned in user's connected Steam Library)
                    state.steamPlayData?.let { playData ->
                        item {
                            SteamPlayDataCard(
                                playData = playData,
                                isAchievementsLoading = state.isAchievementsLoading
                            )
                        }
                    }

                    // PC Pricing, Benchmark Rate Graph & Store Comparison (via Steam-first hybrid)
                    item {
                        PriceChartCard(
                            priceInfo = state.priceInfo,
                            isLoading = state.isPriceLoading,
                            diagnosticMessage = state.priceDiagnostic,
                            currencyRate = currencyRate,
                            onRetry = if (state.isPriceRetryable) onRetryPrice else null
                        )
                    }

                    // Summary & Storyline
                    if (game.summary.isNotBlank()) {
                        item {
                            DetailSection("Overview") {
                                Text(
                                    game.summary,
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                    if (game.storyline.isNotBlank()) {
                        item {
                            DetailSection("Storyline") {
                                Text(
                                    game.storyline,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    // Genres / Platforms / Modes chips
                    item {
                        DetailSection("Details") {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                if (game.genres.isNotEmpty()) {
                                    TagRow("Genres", game.genres)
                                }
                                if (game.platforms.isNotEmpty()) {
                                    TagRow("Platforms", game.platforms)
                                }
                                if (game.gameModes.isNotEmpty()) {
                                    TagRow("Modes", game.gameModes)
                                }
                                if (game.publishers.isNotEmpty()) {
                                    Text(
                                        "Publisher: ${game.publishers.joinToString(", ")}",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }

                    // Screenshots gallery
                    if (game.screenshots.isNotEmpty()) {
                        item {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text(
                                    "Screenshots",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = MaterialTheme.colorScheme.onBackground,
                                    modifier = Modifier.padding(horizontal = 16.dp)
                                )
                                LazyRow(
                                    contentPadding = PaddingValues(horizontal = 16.dp),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    itemsIndexed(game.screenshots) { idx, shotUrl ->
                                        Surface(
                                            shape = RoundedCornerShape(16.dp),
                                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                            modifier = Modifier
                                                .width(260.dp)
                                                .aspectRatio(16f / 9f)
                                                .clip(RoundedCornerShape(16.dp))
                                                .clickable { galleryStartIndex = idx }
                                        ) {
                                            AsyncImage(
                                                model = shotUrl,
                                                contentDescription = "Screenshot ${idx + 1}",
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier.fillMaxSize()
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Trailers & External Links
                    if (game.trailers.isNotEmpty() || game.websiteUrl.isNotBlank()) {
                        item {
                            DetailSection("Media & Links") {
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    game.trailers.forEach { tr ->
                                        AssistChip(
                                            onClick = {
                                                val intent = Intent(
                                                    Intent.ACTION_VIEW,
                                                    Uri.parse("https://www.youtube.com/watch?v=${tr.youtubeId}")
                                                )
                                                runCatching { context.startActivity(intent) }
                                            },
                                            label = { Text(tr.name) },
                                            leadingIcon = {
                                                Icon(Icons.Rounded.PlayArrow, null, Modifier.size(18.dp))
                                            }
                                        )
                                    }
                                    if (game.websiteUrl.isNotBlank()) {
                                        AssistChip(
                                            onClick = {
                                                val intent = Intent(Intent.ACTION_VIEW, Uri.parse(game.websiteUrl))
                                                runCatching { context.startActivity(intent) }
                                            },
                                            label = { Text("IGDB Page") },
                                            leadingIcon = {
                                                Icon(Icons.AutoMirrored.Rounded.OpenInNew, null, Modifier.size(16.dp))
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Similar games
                    if (game.similarGames.isNotEmpty()) {
                        item {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text(
                                    "Similar Games",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = MaterialTheme.colorScheme.onBackground,
                                    modifier = Modifier.padding(horizontal = 16.dp)
                                )
                                LazyRow(
                                    contentPadding = PaddingValues(horizontal = 16.dp),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    items(game.similarGames, key = { it.id }) { similar ->
                                        val simPrice = priceMap[similar.title.lowercase(Locale.US)]
                                        GameCard(
                                            game = similar,
                                            isFavorite = favoriteIds.contains(similar.id),
                                            isCategorized = categorizedIds.contains(similar.id),
                                            onClick = { onSimilarGameClick(similar) },
                                            onToggleFavorite = { onToggleFavorite(similar) },
                                            onOpenLists = { onOpenLists(similar) },
                                            priceLabel = simPrice?.cardPriceLabel(currencyRate),
                                            isDiscounted = (simPrice?.bestSavingsPercent ?: 0) > 0 || simPrice?.isFreeToPlay == true,
                                            isOwnedOnSteam = steamOwnedKeys.contains(normalizeGameTitleKey(similar.title)),
                                            modifier = Modifier.width(148.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    galleryStartIndex?.let { startIdx ->
        state.detail?.let { game ->
            FullscreenGalleryDialog(
                images = game.screenshots,
                initialIndex = startIdx,
                onDismiss = { galleryStartIndex = null }
            )
        }
    }
}

@Composable
private fun MetricTile(label: String, value: String, modifier: Modifier = Modifier) {
    GlassCard(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        elevation = 2.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 12.dp, horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(value, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun DetailSection(title: String, content: @Composable () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(title, style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onBackground)
        content()
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TagRow(label: String, items: List<String>) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(label, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            items.forEach { text ->
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Text(
                        text = text,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun FullscreenGalleryDialog(
    images: List<String>,
    initialIndex: Int,
    onDismiss: () -> Unit
) {
    val pagerState = rememberPagerState(initialPage = initialIndex, pageCount = { images.size })
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
        ) {
            HorizontalPager(state = pagerState, modifier = Modifier.fillMaxSize()) { page ->
                AsyncImage(
                    model = images[page],
                    contentDescription = "Screenshot ${page + 1}",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize()
                )
            }
            IconButton(
                onClick = onDismiss,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(18.dp)
                    .background(Color.Black.copy(alpha = 0.6f), CircleShape)
            ) {
                Icon(Icons.Rounded.Close, contentDescription = "Close", tint = Color.White)
            }
            Text(
                text = "${pagerState.currentPage + 1} / ${images.size}",
                color = Color.White,
                style = MaterialTheme.typography.labelLarge,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 28.dp)
                    .background(Color.Black.copy(alpha = 0.6f), RoundedCornerShape(999.dp))
                    .padding(horizontal = 14.dp, vertical = 6.dp)
            )
        }
    }
}
