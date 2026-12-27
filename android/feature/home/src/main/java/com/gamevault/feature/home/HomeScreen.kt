package com.gamevault.feature.home

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.CardGiftcard
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.gamevault.core.model.CurrencyRate
import com.gamevault.core.model.DiscoverFeed
import com.gamevault.core.model.DiscoverSection
import com.gamevault.core.model.EpicFreeGame
import com.gamevault.core.model.GamePriceInfo
import com.gamevault.core.model.GameSummary
import com.gamevault.core.model.RecommendedGame
import com.gamevault.core.model.normalizeGameTitleKey
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import com.gamevault.core.ui.components.EmptyStateView
import com.gamevault.core.ui.components.ErrorBanner
import com.gamevault.core.ui.components.GameCard
import com.gamevault.core.ui.components.GlassCard
import com.gamevault.core.ui.components.RatingBadge
import com.gamevault.core.ui.components.ShimmerGameCard
import com.gamevault.core.ui.components.isAmoledDark
import com.gamevault.core.ui.components.statusSuccessColor

data class HomeUiState(
    val isLoading: Boolean = true,
    val isRefreshing: Boolean = false,
    val feed: DiscoverFeed? = null,
    val epicFreeGames: List<EpicFreeGame> = emptyList(),
    val recommendedGames: List<RecommendedGame> = emptyList(),
    val recommendedSubtitle: String = "Personalized from your Steam library, favorites & saved games",
    val hasRecommendationSignals: Boolean = false,
    val isLoadingRecommendations: Boolean = false,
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
    steamOwnedKeys: Set<String> = emptySet(),
    isSteamConnected: Boolean = false,
    onRefreshRecommendations: () -> Unit = {},
    onConnectSteam: () -> Unit = {},
    listState: LazyListState = rememberLazyListState()
) {
    PullToRefreshBox(
        isRefreshing = state.isRefreshing,
        onRefresh = onRefresh,
        modifier = modifier
            .fillMaxSize()
            .background(Color.Transparent)
    ) {
        LazyColumn(
            state = listState,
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

                // Promotional Epic Games Store Free Games This Week section
                if (state.epicFreeGames.isNotEmpty()) {
                    item {
                        EpicFreeGamesSection(
                            games = state.epicFreeGames,
                            isWideScreen = isWideScreen,
                            modifier = Modifier.padding(horizontal = 16.dp)
                        )
                    }
                }

                // On-device personalized recommendations section (always visible, right above Trending Now)
                item {
                    RecommendedForYouSection(
                        items = state.recommendedGames,
                        subtitle = state.recommendedSubtitle,
                        hasSignals = state.hasRecommendationSignals,
                        isLoading = state.isLoadingRecommendations,
                        isSteamConnected = isSteamConnected,
                        favoriteIds = favoriteIds,
                        categorizedIds = categorizedIds,
                        isWideScreen = isWideScreen,
                        priceMap = priceMap,
                        currencyRate = currencyRate,
                        steamOwnedKeys = steamOwnedKeys,
                        onRefresh = onRefreshRecommendations,
                        onExplore = onOpenSearch,
                        onConnectSteam = onConnectSteam,
                        onGameClick = onGameClick,
                        onToggleFavorite = onToggleFavorite,
                        onOpenLists = onOpenLists,
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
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
private fun RecommendedForYouSection(
    items: List<RecommendedGame>,
    subtitle: String,
    hasSignals: Boolean,
    isLoading: Boolean,
    isSteamConnected: Boolean,
    favoriteIds: Set<Long>,
    categorizedIds: Set<Long>,
    isWideScreen: Boolean,
    priceMap: Map<String, GamePriceInfo?>,
    currencyRate: CurrencyRate,
    steamOwnedKeys: Set<String>,
    onRefresh: () -> Unit,
    onExplore: () -> Unit,
    onConnectSteam: () -> Unit,
    onGameClick: (GameSummary) -> Unit,
    onToggleFavorite: (GameSummary) -> Unit,
    onOpenLists: (GameSummary) -> Unit,
    modifier: Modifier = Modifier
) {
    val dark = isAmoledDark()
    val cardWidth = if (isWideScreen) 182.dp else 156.dp
    val sectionShape = RoundedCornerShape(24.dp)

    // Distinct indigo -> plum/magenta -> slate gradient (contrasts cleanly with Epic's emerald-sky-violet card)
    val gradientBrush = if (dark) {
        Brush.linearGradient(
            colors = listOf(
                Color(0xFF1E1B4B),
                Color(0xFF3B154A),
                Color(0xFF172038)
            )
        )
    } else {
        Brush.linearGradient(
            colors = listOf(
                Color(0xFFF3E8FF),
                Color(0xFFFCE7F3),
                Color(0xFFE0E7FF)
            )
        )
    }
    val borderColor = if (dark) Color(0xFFE879F9).copy(alpha = 0.42f) else Color(0xFFC026D3).copy(alpha = 0.36f)
    val accentColor = if (dark) Color(0xFFF0ABFC) else Color(0xFFA21CAF)
    val titleColor = if (dark) Color.White else Color(0xFF0F172A)
    val subColor = if (dark) Color(0xFFE2E8F0).copy(alpha = 0.85f) else Color(0xFF334155)
    val reasonBg = if (dark) Color(0xFF0F172A).copy(alpha = 0.65f) else Color.White.copy(alpha = 0.78f)
    val reasonColor = if (dark) Color(0xFFF5D0FE) else Color(0xFF86198F)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(sectionShape)
            .background(gradientBrush)
            .border(1.2.dp, borderColor, sectionShape)
            .padding(vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 14.dp, end = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "Recommended For You",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.ExtraBold,
                        color = titleColor
                    )
                }
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Medium,
                    color = subColor
                )
            }
            if (isLoading) {
                CircularProgressIndicator(
                    color = accentColor,
                    strokeWidth = 2.dp,
                    modifier = Modifier
                        .padding(end = 8.dp)
                        .size(20.dp)
                )
            } else if (hasSignals) {
                IconButton(onClick = onRefresh) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = "Refresh recommendations",
                        tint = accentColor
                    )
                }
            }
        }

        if (items.isNotEmpty()) {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(items, key = { "rec_${it.game.id}" }) { rec ->
                    val game = rec.game
                    val priceInfo = priceMap[game.title.lowercase(Locale.US)]
                    val priceLabel = priceInfo?.cardPriceLabel(currencyRate)
                    val isDiscounted = (priceInfo?.bestSavingsPercent ?: 0) > 0 || priceInfo?.isFreeToPlay == true
                    val ownedOnSteam = steamOwnedKeys.contains(normalizeGameTitleKey(game.title))
                    Column(
                        modifier = Modifier.width(cardWidth),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        GameCard(
                            game = game,
                            isFavorite = favoriteIds.contains(game.id),
                            isCategorized = categorizedIds.contains(game.id),
                            onClick = { onGameClick(game) },
                            onToggleFavorite = { onToggleFavorite(game) },
                            onOpenLists = { onOpenLists(game) },
                            priceLabel = priceLabel,
                            isDiscounted = isDiscounted,
                            isOwnedOnSteam = ownedOnSteam,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = reasonBg,
                            border = BorderStroke(1.dp, borderColor.copy(alpha = 0.55f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = rec.reason,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = reasonColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }
        } else if (!isLoading) {
            // Always visible empty state explaining how recommendations are generated
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = if (dark) Color(0xFF0F172A).copy(alpha = 0.62f) else Color.White.copy(alpha = 0.78f),
                border = BorderStroke(1.dp, borderColor.copy(alpha = 0.5f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp)
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = if (hasSignals) {
                            "Still gathering matches from your activity. Try refreshing or favoriting a few more titles."
                        } else {
                            "Recommendations will be provided here based on your Steam library and the games you save or mark as favorite. Start by exploring games or connecting your Steam account."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = titleColor
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Button(
                            onClick = onExplore,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (dark) Color(0xFFC026D3) else Color(0xFF9333EA),
                                contentColor = Color.White
                            ),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(
                                text = "Explore Games",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1
                            )
                        }
                        if (!isSteamConnected) {
                            OutlinedButton(
                                onClick = onConnectSteam,
                                border = BorderStroke(1.dp, accentColor.copy(alpha = 0.7f)),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = accentColor),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(
                                    text = "Connect Steam",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EpicFreeGamesSection(
    games: List<EpicFreeGame>,
    isWideScreen: Boolean,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val dark = isAmoledDark()
    val cardWidth = if (isWideScreen) 182.dp else 156.dp
    val sectionShape = RoundedCornerShape(24.dp)

    val gradientBrush = if (dark) {
        Brush.linearGradient(
            colors = listOf(
                Color(0xFF0A2E2B),
                Color(0xFF10243C),
                Color(0xFF231742)
            )
        )
    } else {
        Brush.linearGradient(
            colors = listOf(
                Color(0xFFD1FAE5),
                Color(0xFFE0F2FE),
                Color(0xFFEDE9FE)
            )
        )
    }
    val borderColor = if (dark) Color(0xFF34D399).copy(alpha = 0.45f) else Color(0xFF10B981).copy(alpha = 0.50f)
    val accentText = if (dark) Color(0xFF6EE7B7) else Color(0xFF047857)
    val titleColor = if (dark) Color.White else Color(0xFF0F172A)
    val subColor = if (dark) Color(0xFFCBD5E1) else Color(0xFF334155)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(sectionShape)
            .background(gradientBrush)
            .border(1.2.dp, borderColor, sectionShape)
            .padding(vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CardGiftcard,
                        contentDescription = null,
                        tint = accentText,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "Free Games This Week",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.ExtraBold,
                        color = titleColor
                    )
                }
                Text(
                    text = "Claim free PC games from Epic Games Store",
                    style = MaterialTheme.typography.bodyMedium,
                    color = subColor
                )
            }
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = if (dark) Color(0xFF0F172A).copy(alpha = 0.85f) else Color(0xFF18181B),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.22f))
            ) {
                Text(
                    text = "EPIC",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color.White,
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                )
            }
        }

        LazyRow(
            contentPadding = PaddingValues(horizontal = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(games, key = { "epic_${it.id}" }) { freeGame ->
                EpicFreeGameCard(
                    game = freeGame,
                    dark = dark,
                    onClick = {
                        runCatching {
                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(freeGame.storeUrl)))
                        }
                    },
                    modifier = Modifier.width(cardWidth)
                )
            }
        }
    }
}

@Composable
private fun EpicFreeGameCard(
    game: EpicFreeGame,
    dark: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val cardShape = RoundedCornerShape(16.dp)
    val cardBg = if (dark) Color(0xFF0F172A).copy(alpha = 0.82f) else Color.White.copy(alpha = 0.92f)
    val borderColor = if (game.isFreeNow) {
        if (dark) Color(0xFF34D399).copy(alpha = 0.55f) else Color(0xFF10B981).copy(alpha = 0.65f)
    } else {
        if (dark) Color(0xFF818CF8).copy(alpha = 0.45f) else Color(0xFF6366F1).copy(alpha = 0.45f)
    }
    val dateLabel = formatEpicOfferDate(if (game.isFreeNow) game.endDateIso else game.startDateIso)

    Column(
        modifier = modifier
            .clip(cardShape)
            .background(cardBg)
            .border(1.dp, borderColor, cardShape)
            .clickable(onClick = onClick)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(3f / 4f)
                .background(Color(0xFF111827))
        ) {
            if (game.imageUrl.isNotBlank()) {
                AsyncImage(
                    model = game.imageUrl,
                    contentDescription = game.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
            // Status badge (FREE NOW / COMING SOON)
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = if (game.isFreeNow) Color(0xFF059669).copy(alpha = 0.95f) else Color(0xFF4F46E5).copy(alpha = 0.92f),
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(7.dp)
            ) {
                Text(
                    text = if (game.isFreeNow) "FREE NOW" else "COMING SOON",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color.White,
                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                )
            }
            // Epic Store indicator pill
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = Color(0xFF18181B).copy(alpha = 0.88f),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.25f)),
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(7.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Text(
                        text = "EPIC",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color.White
                    )
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                        contentDescription = null,
                        tint = Color.White.copy(alpha = 0.85f),
                        modifier = Modifier.size(10.dp)
                    )
                }
            }
        }
        Column(modifier = Modifier.padding(horizontal = 9.dp, vertical = 8.dp)) {
            Text(
                text = game.title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = if (dark) Color.White else Color(0xFF0F172A),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(2.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (game.originalPriceFormatted.isNotBlank()) {
                    Text(
                        text = game.originalPriceFormatted,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (dark) Color(0xFF94A3B8) else Color(0xFF64748B),
                        textDecoration = TextDecoration.LineThrough,
                        maxLines = 1
                    )
                }
                if (dateLabel.isNotBlank()) {
                    Text(
                        text = if (game.isFreeNow) "Until $dateLabel" else "Starts $dateLabel",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (game.isFreeNow) {
                            if (dark) Color(0xFF6EE7B7) else Color(0xFF047857)
                        } else {
                            if (dark) Color(0xFFA5B4FC) else Color(0xFF4338CA)
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

private fun formatEpicOfferDate(iso: String): String = runCatching {
    val instant = Instant.parse(iso)
    DateTimeFormatter.ofPattern("d MMM", Locale.US)
        .withZone(ZoneId.systemDefault())
        .format(instant)
}.getOrDefault("")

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
