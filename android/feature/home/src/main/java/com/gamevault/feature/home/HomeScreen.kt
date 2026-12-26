package com.gamevault.feature.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.gamevault.core.model.CurrencyRate
import com.gamevault.core.model.DiscoverFeed
import com.gamevault.core.model.DiscoverSection
import com.gamevault.core.model.GamePriceInfo
import com.gamevault.core.model.GameSummary
import com.gamevault.core.model.normalizeGameTitleKey
import java.util.Locale
import com.gamevault.core.ui.components.EmptyStateView
import com.gamevault.core.ui.components.ErrorBanner
import com.gamevault.core.ui.components.GameCard
import com.gamevault.core.ui.components.GlassCard
import com.gamevault.core.ui.components.RatingBadge
import com.gamevault.core.ui.components.ShimmerGameCard
import com.gamevault.core.ui.components.statusSuccessColor

data class HomeUiState(
    val isLoading: Boolean = true,
    val isRefreshing: Boolean = false,
    val feed: DiscoverFeed? = null,
    val error: String? = null
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    state: HomeUiState,
    favoriteIds: Set<Long>,
    categorizedIds: Set<Long>,
    isWideScreen: Boolean,
    onRefresh: () -> Unit,
    onOpenSearch: () -> Unit,
    onSeeAll: (DiscoverSection) -> Unit = {},
    onGameClick: (GameSummary) -> Unit,
    onToggleFavorite: (GameSummary) -> Unit,
    onOpenLists: (GameSummary) -> Unit,
    modifier: Modifier = Modifier,
    priceMap: Map<String, GamePriceInfo?> = emptyMap(),
    currencyRate: CurrencyRate = CurrencyRate(),
    steamOwnedKeys: Set<String> = emptySet()
) {
    PullToRefreshBox(
        isRefreshing = state.isRefreshing,
        onRefresh = onRefresh,
        modifier = modifier
            .fillMaxSize()
            .background(Color.Transparent)
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 112.dp),
            verticalArrangement = Arrangement.spacedBy(22.dp)
        ) {
            item {
                HomeHeader(
                    mode = state.feed?.mode,
                    onOpenSearch = onOpenSearch
                )
            }

            if (state.error != null) {
                item {
                    ErrorBanner(
                        message = state.error,
                        onRetry = onRefresh,
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                }
            }

            val feed = state.feed
            if (state.isLoading && feed == null) {
                item { ShimmerCarousel("Trending Now") }
                item { ShimmerCarousel("Top Rated") }
            } else if (feed == null) {
                item {
                    EmptyStateView(
                        icon = Icons.Rounded.SportsEsports,
                        title = "Unable to load games",
                        message = "Check your internet connection and keys in Settings.",
                        actionLabel = "Retry",
                        onAction = onRefresh
                    )
                }
            } else {
                feed.trending.firstOrNull()?.let { spotlight ->
                    item {
                        SpotlightHero(
                            game = spotlight,
                            isFavorite = favoriteIds.contains(spotlight.id),
                            isCategorized = categorizedIds.contains(spotlight.id),
                            isWideScreen = isWideScreen,
                            onClick = { onGameClick(spotlight) },
                            onToggleFavorite = { onToggleFavorite(spotlight) },
                            onOpenLists = { onOpenLists(spotlight) },
                            modifier = Modifier.padding(horizontal = 16.dp)
                        )
                    }
                }

                item {
                    GameCarouselSection(
                        section = DiscoverSection.TRENDING,
                        games = feed.trending,
                        favoriteIds = favoriteIds,
                        categorizedIds = categorizedIds,
                        isWideScreen = isWideScreen,
                        priceMap = priceMap,
                        currencyRate = currencyRate,
                        steamOwnedKeys = steamOwnedKeys,
                        onSeeAll = { onSeeAll(DiscoverSection.TRENDING) },
                        onGameClick = onGameClick,
                        onToggleFavorite = onToggleFavorite,
                        onOpenLists = onOpenLists
                    )
                }

                item {
                    GameCarouselSection(
                        section = DiscoverSection.TOP_RATED,
                        games = feed.topRated,
                        favoriteIds = favoriteIds,
                        categorizedIds = categorizedIds,
                        isWideScreen = isWideScreen,
                        priceMap = priceMap,
                        currencyRate = currencyRate,
                        steamOwnedKeys = steamOwnedKeys,
                        onSeeAll = { onSeeAll(DiscoverSection.TOP_RATED) },
                        onGameClick = onGameClick,
                        onToggleFavorite = onToggleFavorite,
                        onOpenLists = onOpenLists
                    )
                }

                item {
                    GameCarouselSection(
                        section = DiscoverSection.UPCOMING,
                        games = feed.upcoming,
                        favoriteIds = favoriteIds,
                        categorizedIds = categorizedIds,
                        isWideScreen = isWideScreen,
                        priceMap = priceMap,
                        currencyRate = currencyRate,
                        steamOwnedKeys = steamOwnedKeys,
                        onSeeAll = { onSeeAll(DiscoverSection.UPCOMING) },
                        onGameClick = onGameClick,
                        onToggleFavorite = onToggleFavorite,
                        onOpenLists = onOpenLists
                    )
                }

                item {
                    GameCarouselSection(
                        section = DiscoverSection.RECENT,
                        games = feed.recentlyReleased,
                        favoriteIds = favoriteIds,
                        categorizedIds = categorizedIds,
                        isWideScreen = isWideScreen,
                        priceMap = priceMap,
                        currencyRate = currencyRate,
                        steamOwnedKeys = steamOwnedKeys,
                        onSeeAll = { onSeeAll(DiscoverSection.RECENT) },
                        onGameClick = onGameClick,
                        onToggleFavorite = onToggleFavorite,
                        onOpenLists = onOpenLists
                    )
                }
            }
        }
    }
}

@Composable
private fun HomeHeader(mode: String?, onOpenSearch: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 18.dp, end = 12.dp, top = 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "GameVault",
                    style = MaterialTheme.typography.displaySmall,
                    color = MaterialTheme.colorScheme.onBackground
                )
                if (!mode.isNullOrBlank()) {
                    val isLive = mode.equals("LIVE", ignoreCase = true)
                    val okColor = statusSuccessColor()
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = if (isLive) okColor.copy(alpha = 0.16f)
                        else MaterialTheme.colorScheme.primaryContainer,
                        border = BorderStroke(
                            1.dp,
                            if (isLive) okColor.copy(alpha = 0.55f)
                            else MaterialTheme.colorScheme.outline
                        )
                    ) {
                        Text(
                            text = if (isLive) "LIVE" else "MOCK",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = if (isLive) okColor else MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
            }
            Text(
                text = "Discover, track & organize your worlds",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Surface(
            onClick = onOpenSearch,
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surfaceContainer,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
            IconButton(onClick = onOpenSearch) {
                Icon(Icons.Rounded.Search, contentDescription = "Search games", tint = MaterialTheme.colorScheme.onSurface)
            }
        }
    }
}

@Composable
private fun SpotlightHero(
    game: GameSummary,
    isFavorite: Boolean,
    isCategorized: Boolean,
    isWideScreen: Boolean,
    onClick: () -> Unit,
    onToggleFavorite: () -> Unit,
    onOpenLists: () -> Unit,
    modifier: Modifier = Modifier
) {
    val height = if (isWideScreen) 290.dp else 230.dp
    GlassCard(
        modifier = modifier
            .fillMaxWidth()
            .height(height),
        shape = RoundedCornerShape(24.dp),
        emphasized = true,
        elevation = 8.dp,
        onClick = onClick
    ) {
        Box(Modifier.fillMaxSize()) {
            AsyncImage(
                model = game.coverUrl.replace("/cover.svg", "/backdrop.svg"),
                contentDescription = game.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            Box(
                Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            0.0f to Color.Black.copy(alpha = 0.08f),
                            0.45f to Color.Black.copy(alpha = 0.35f),
                            1.0f to Color.Black.copy(alpha = 0.88f)
                        )
                    )
            )
            Row(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(14.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = MaterialTheme.colorScheme.primary
                ) {
                    Text(
                        "FEATURED",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
                game.displayRating?.let { RatingBadge(it) }
            }
            Row(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(12.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Surface(
                    onClick = onToggleFavorite,
                    shape = CircleShape,
                    color = Color.Black.copy(alpha = 0.56f),
                    modifier = Modifier.size(38.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            if (isFavorite) Icons.Rounded.Favorite else Icons.Outlined.FavoriteBorder,
                            contentDescription = "Toggle favorite",
                            tint = if (isFavorite) Color(0xFFF43F5E) else Color.White,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
                Surface(
                    onClick = onOpenLists,
                    shape = CircleShape,
                    color = Color.Black.copy(alpha = 0.56f),
                    modifier = Modifier.size(38.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            if (isCategorized) Icons.Rounded.Bookmark else Icons.Outlined.BookmarkBorder,
                            contentDescription = "Save to category",
                            tint = if (isCategorized) Color(0xFF38BDF8) else Color.White,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
            Column(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = game.title,
                    style = MaterialTheme.typography.headlineMedium,
                    color = Color.White,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = game.summary,
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White.copy(alpha = 0.86f),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                if (game.genres.isNotEmpty()) {
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = (game.genres.take(3) + listOfNotNull(game.releaseYear?.toString())).joinToString("  •  "),
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.White.copy(alpha = 0.78f)
                    )
                }
            }
        }
    }
}

@Composable
private fun GameCarouselSection(
    section: DiscoverSection,
    games: List<GameSummary>,
    favoriteIds: Set<Long>,
    categorizedIds: Set<Long>,
    isWideScreen: Boolean,
    priceMap: Map<String, GamePriceInfo?>,
    currencyRate: CurrencyRate,
    steamOwnedKeys: Set<String>,
    onSeeAll: () -> Unit,
    onGameClick: (GameSummary) -> Unit,
    onToggleFavorite: (GameSummary) -> Unit,
    onOpenLists: (GameSummary) -> Unit
) {
    if (games.isEmpty()) return
    val cardWidth = if (isWideScreen) 176.dp else 150.dp
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 18.dp, end = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(section.title, style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onBackground)
                Text(section.subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            TextButton(onClick = onSeeAll) {
                Text("See all")
                Spacer(Modifier.width(4.dp))
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                    contentDescription = "See all ${section.title}",
                    modifier = Modifier.size(16.dp)
                )
            }
        }
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(games, key = { "${section.name}_${it.id}" }) { game ->
                val price = priceMap[game.title.lowercase(Locale.US)]
                GameCard(
                    game = game,
                    isFavorite = favoriteIds.contains(game.id),
                    isCategorized = categorizedIds.contains(game.id),
                    onClick = { onGameClick(game) },
                    onToggleFavorite = { onToggleFavorite(game) },
                    onOpenLists = { onOpenLists(game) },
                    priceLabel = price?.cardPriceLabel(currencyRate),
                    isDiscounted = (price?.bestSavingsPercent ?: 0) > 0 || price?.isFreeToPlay == true,
                    isOwnedOnSteam = steamOwnedKeys.contains(normalizeGameTitleKey(game.title)),
                    modifier = Modifier.width(cardWidth)
                )
            }
        }
    }
}

@Composable
private fun ShimmerCarousel(title: String) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            title,
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.padding(horizontal = 18.dp)
        )
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(4) {
                ShimmerGameCard(Modifier.width(150.dp))
            }
        }
    }
}
