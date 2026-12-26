package com.gamevault.feature.home

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.gamevault.core.model.CurrencyRate
import com.gamevault.core.model.DiscoverSection
import com.gamevault.core.model.GamePriceInfo
import com.gamevault.core.model.GameSummary
import com.gamevault.core.model.normalizeGameTitleKey
import com.gamevault.core.ui.components.EmptyStateView
import com.gamevault.core.ui.components.ErrorBanner
import com.gamevault.core.ui.components.GameCard
import com.gamevault.core.ui.components.ShimmerGameCard
import java.util.Locale

data class SectionUiState(
    val section: DiscoverSection,
    val items: List<GameSummary> = emptyList(),
    val page: Int = 0,
    val hasNext: Boolean = false,
    val isLoading: Boolean = true,
    val isLoadingMore: Boolean = false,
    val error: String? = null
)

@Composable
fun HomeSectionScreen(
    state: SectionUiState,
    favoriteIds: Set<Long>,
    categorizedIds: Set<Long>,
    priceMap: Map<String, GamePriceInfo?>,
    currencyRate: CurrencyRate,
    steamOwnedKeys: Set<String> = emptySet(),
    onBack: () -> Unit,
    onLoadMore: () -> Unit,
    onRetry: () -> Unit,
    onGameClick: (GameSummary) -> Unit,
    onToggleFavorite: (GameSummary) -> Unit,
    onOpenLists: (GameSummary) -> Unit,
    modifier: Modifier = Modifier,
    gridState: LazyGridState = rememberLazyGridState()
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Transparent)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 6.dp, end = 16.dp, top = 12.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            IconButton(onClick = onBack) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Back",
                    tint = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.size(24.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = state.section.title,
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = state.section.subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        state.error?.let { err ->
            ErrorBanner(
                message = err,
                onRetry = onRetry,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
            )
        }

        LazyVerticalGrid(
            state = gridState,
            columns = GridCells.Adaptive(minSize = 152.dp),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 112.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.weight(1f)
        ) {
            if (state.isLoading && state.items.isEmpty()) {
                items(8) { ShimmerGameCard() }
            } else if (state.items.isEmpty()) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    EmptyStateView(
                        icon = Icons.Rounded.SportsEsports,
                        title = "No games found",
                        message = "No more titles are available in this category right now.",
                        actionLabel = "Retry",
                        onAction = onRetry
                    )
                }
            } else {
                items(state.items, key = { it.id }) { game ->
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
                        isOwnedOnSteam = steamOwnedKeys.contains(normalizeGameTitleKey(game.title))
                    )
                }
                if (state.hasNext) {
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        OutlinedButton(
                            onClick = onLoadMore,
                            enabled = !state.isLoadingMore,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 8.dp)
                        ) {
                            Text(if (state.isLoadingMore) "Loading..." else "Load more games")
                        }
                    }
                }
            }
        }
    }
}
