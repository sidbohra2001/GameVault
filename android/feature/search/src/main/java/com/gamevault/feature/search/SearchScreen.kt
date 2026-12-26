package com.gamevault.feature.search

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.gamevault.core.model.CurrencyRate
import com.gamevault.core.model.FilterOptions
import com.gamevault.core.model.GamePriceInfo
import com.gamevault.core.model.GameSummary
import com.gamevault.core.model.normalizeGameTitleKey
import com.gamevault.core.model.SearchSort
import java.util.Locale
import com.gamevault.core.ui.components.EmptyStateView
import com.gamevault.core.ui.components.ErrorBanner
import com.gamevault.core.ui.components.GameCard
import com.gamevault.core.ui.components.ShimmerGameCard

data class SearchUiState(
    val query: String = "",
    val selectedGenreId: Long? = null,
    val selectedPlatformId: Long? = null,
    val selectedYear: Int? = null,
    val sort: SearchSort = SearchSort.POPULAR,
    val filters: FilterOptions = FilterOptions(emptyList(), emptyList()),
    val recentSearches: List<String> = emptyList(),
    val items: List<GameSummary> = emptyList(),
    val totalItems: Int = 0,
    val page: Int = 0,
    val hasNext: Boolean = false,
    val isLoading: Boolean = false,
    val isLoadingMore: Boolean = false,
    val error: String? = null
) {
    val activeFilterCount: Int
        get() = listOfNotNull(selectedGenreId, selectedPlatformId, selectedYear).size +
            if (sort != SearchSort.POPULAR) 1 else 0
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SearchScreen(
    state: SearchUiState,
    favoriteIds: Set<Long>,
    categorizedIds: Set<Long>,
    onQueryChange: (String) -> Unit,
    onApplyFilters: (genreId: Long?, platformId: Long?, year: Int?, sort: SearchSort) -> Unit,
    onClearFilters: () -> Unit,
    onSelectRecent: (String) -> Unit,
    onDeleteRecent: (String) -> Unit,
    onLoadMore: () -> Unit,
    onRetry: () -> Unit,
    onGameClick: (GameSummary) -> Unit,
    onToggleFavorite: (GameSummary) -> Unit,
    onOpenLists: (GameSummary) -> Unit,
    modifier: Modifier = Modifier,
    priceMap: Map<String, GamePriceInfo?> = emptyMap(),
    currencyRate: CurrencyRate = CurrencyRate(),
    steamOwnedKeys: Set<String> = emptySet()
) {
    var showFilterSheet by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(androidx.compose.ui.graphics.Color.Transparent)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                "Explore",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground
            )

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = state.query,
                    onValueChange = onQueryChange,
                    placeholder = { Text("Search games, genres...") },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                    trailingIcon = {
                        if (state.query.isNotEmpty()) {
                            IconButton(onClick = { onQueryChange("") }) {
                                Icon(Icons.Rounded.Close, contentDescription = "Clear search")
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                        focusedBorderColor = MaterialTheme.colorScheme.primary
                    ),
                    modifier = Modifier.weight(1f)
                )

                Surface(
                    onClick = { showFilterSheet = true },
                    shape = RoundedCornerShape(16.dp),
                    color = if (state.activeFilterCount > 0) MaterialTheme.colorScheme.primaryContainer
                    else MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(
                        1.dp,
                        if (state.activeFilterCount > 0) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.outlineVariant
                    ),
                    modifier = Modifier.size(54.dp)
                ) {
                    BadgedBox(
                        badge = {
                            if (state.activeFilterCount > 0) {
                                Badge { Text(state.activeFilterCount.toString()) }
                            }
                        },
                        modifier = Modifier.padding(14.dp)
                    ) {
                        Icon(
                            Icons.Rounded.Tune,
                            contentDescription = "Filters",
                            tint = if (state.activeFilterCount > 0) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            // Recent searches
            if (state.query.isBlank() && state.recentSearches.isNotEmpty()) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(state.recentSearches, key = { it }) { term ->
                        InputChip(
                            selected = false,
                            onClick = { onSelectRecent(term) },
                            label = { Text(term) },
                            leadingIcon = {
                                Icon(Icons.Rounded.History, contentDescription = null, modifier = Modifier.size(16.dp))
                            },
                            trailingIcon = {
                                IconButton(
                                    onClick = { onDeleteRecent(term) },
                                    modifier = Modifier.size(18.dp)
                                ) {
                                    Icon(Icons.Rounded.Close, contentDescription = "Remove", modifier = Modifier.size(14.dp))
                                }
                            }
                        )
                    }
                }
            }

            // Active filter summary chips
            if (state.activeFilterCount > 0) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    state.selectedGenreId?.let { id ->
                        val label = state.filters.genres.firstOrNull { it.id == id }?.name ?: "Genre"
                        item {
                            InputChip(
                                selected = true,
                                onClick = { onApplyFilters(null, state.selectedPlatformId, state.selectedYear, state.sort) },
                                label = { Text(label) },
                                trailingIcon = { Icon(Icons.Rounded.Close, null, Modifier.size(14.dp)) }
                            )
                        }
                    }
                    state.selectedPlatformId?.let { id ->
                        val label = state.filters.platforms.firstOrNull { it.id == id }?.name ?: "Platform"
                        item {
                            InputChip(
                                selected = true,
                                onClick = { onApplyFilters(state.selectedGenreId, null, state.selectedYear, state.sort) },
                                label = { Text(label) },
                                trailingIcon = { Icon(Icons.Rounded.Close, null, Modifier.size(14.dp)) }
                            )
                        }
                    }
                    state.selectedYear?.let { yr ->
                        item {
                            InputChip(
                                selected = true,
                                onClick = { onApplyFilters(state.selectedGenreId, state.selectedPlatformId, null, state.sort) },
                                label = { Text(yr.toString()) },
                                trailingIcon = { Icon(Icons.Rounded.Close, null, Modifier.size(14.dp)) }
                            )
                        }
                    }
                    if (state.sort != SearchSort.POPULAR) {
                        item {
                            InputChip(
                                selected = true,
                                onClick = { onApplyFilters(state.selectedGenreId, state.selectedPlatformId, state.selectedYear, SearchSort.POPULAR) },
                                label = { Text(state.sort.label) },
                                trailingIcon = { Icon(Icons.Rounded.Close, null, Modifier.size(14.dp)) }
                            )
                        }
                    }
                    item {
                        TextButton(onClick = onClearFilters) { Text("Clear all") }
                    }
                }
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
            columns = GridCells.Adaptive(minSize = 152.dp),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 112.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.weight(1f)
        ) {
            if (state.isLoading && state.items.isEmpty()) {
                items(6) { ShimmerGameCard() }
            } else if (state.items.isEmpty()) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    EmptyStateView(
                        icon = Icons.Rounded.Search,
                        title = "No games found",
                        message = "Try a different title or relax your active filters.",
                        actionLabel = if (state.activeFilterCount > 0) "Clear filters" else null,
                        onAction = if (state.activeFilterCount > 0) onClearFilters else null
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

    if (showFilterSheet) {
        SearchFilterSheet(
            state = state,
            onDismiss = { showFilterSheet = false },
            onApply = { genreId, platformId, year, sort ->
                onApplyFilters(genreId, platformId, year, sort)
                showFilterSheet = false
            },
            onReset = {
                onClearFilters()
                showFilterSheet = false
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun SearchFilterSheet(
    state: SearchUiState,
    onDismiss: () -> Unit,
    onApply: (Long?, Long?, Int?, SearchSort) -> Unit,
    onReset: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var genreId by remember { mutableStateOf(state.selectedGenreId) }
    var platformId by remember { mutableStateOf(state.selectedPlatformId) }
    var year by remember { mutableStateOf(state.selectedYear) }
    var sort by remember { mutableStateOf(state.sort) }
    val yearOptions = remember { listOf(2027, 2026, 2025, 2024, 2023, 2022, 2019, 2018, 2015) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text("Filter & Sort", style = MaterialTheme.typography.titleLarge)

            Text("Sort By", style = MaterialTheme.typography.labelLarge)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                SearchSort.entries.forEach { option ->
                    FilterChip(
                        selected = sort == option,
                        onClick = { sort = option },
                        label = { Text(option.label) }
                    )
                }
            }

            if (state.filters.genres.isNotEmpty()) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Text("Genre", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    state.filters.genres.forEach { g ->
                        FilterChip(
                            selected = genreId == g.id,
                            onClick = { genreId = if (genreId == g.id) null else g.id },
                            label = { Text(g.name) }
                        )
                    }
                }
            }

            if (state.filters.platforms.isNotEmpty()) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Text("Platform", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    state.filters.platforms.forEach { p ->
                        FilterChip(
                            selected = platformId == p.id,
                            onClick = { platformId = if (platformId == p.id) null else p.id },
                            label = { Text(p.name) }
                        )
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Text("Release Year", style = MaterialTheme.typography.labelLarge)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                yearOptions.forEach { y ->
                    FilterChip(
                        selected = year == y,
                        onClick = { year = if (year == y) null else y },
                        label = { Text(y.toString()) }
                    )
                }
            }

            Spacer(Modifier.height(4.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(onClick = onReset, modifier = Modifier.weight(1f)) { Text("Reset") }
                Button(onClick = { onApply(genreId, platformId, year, sort) }, modifier = Modifier.weight(1f)) {
                    Text("Apply")
                }
            }
        }
    }
}
