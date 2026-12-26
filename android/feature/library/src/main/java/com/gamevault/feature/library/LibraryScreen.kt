package com.gamevault.feature.library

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bookmarks
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.gamevault.core.model.CurrencyRate
import com.gamevault.core.model.GamePriceInfo
import com.gamevault.core.model.GameSummary
import com.gamevault.core.model.normalizeGameTitleKey
import com.gamevault.core.model.LibraryGame
import com.gamevault.core.model.LibrarySort
import com.gamevault.core.model.UserCategory
import java.util.Locale
import com.gamevault.core.ui.components.CategoryColors
import com.gamevault.core.ui.components.CategoryEditorDialog
import com.gamevault.core.ui.components.CategoryIcons
import com.gamevault.core.ui.components.EmptyStateView
import com.gamevault.core.ui.components.GameCard
import com.gamevault.core.ui.components.GlassCard
import com.gamevault.core.ui.components.categoryIconFor
import com.gamevault.core.ui.components.parseHexColor

sealed interface LibraryFilter {
    data object AllSaved : LibraryFilter
    data object Favorites : LibraryFilter
    data class CustomCategory(val categoryId: Long) : LibraryFilter
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LibraryScreen(
    libraryGames: List<LibraryGame>,
    categories: List<UserCategory>,
    onGameClick: (GameSummary) -> Unit,
    onToggleFavorite: (GameSummary) -> Unit,
    onOpenLists: (GameSummary) -> Unit,
    onCreateCategory: (name: String, colorHex: String, iconKey: String) -> Unit,
    onUpdateCategory: (id: Long, name: String, colorHex: String, iconKey: String) -> Unit,
    onDeleteCategory: (id: Long) -> Unit,
    onExploreClick: () -> Unit,
    modifier: Modifier = Modifier,
    priceMap: Map<String, GamePriceInfo?> = emptyMap(),
    currencyRate: CurrencyRate = CurrencyRate(),
    steamOwnedKeys: Set<String> = emptySet(),
    gridState: LazyGridState = rememberLazyGridState()
) {
    var activeFilter by remember { mutableStateOf<LibraryFilter>(LibraryFilter.AllSaved) }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var sort by rememberSaveable { mutableStateOf(LibrarySort.RECENT) }
    var sortMenuExpanded by remember { mutableStateOf(false) }
    var showCreateDialog by remember { mutableStateOf(false) }
    var showManageSheet by remember { mutableStateOf(false) }
    var editingCategory by remember { mutableStateOf<UserCategory?>(null) }
    var deletingCategory by remember { mutableStateOf<UserCategory?>(null) }

    // If the currently selected category was deleted, fall back to All Saved
    val resolvedFilter = when (val f = activeFilter) {
        is LibraryFilter.CustomCategory ->
            if (categories.any { it.id == f.categoryId }) f else LibraryFilter.AllSaved
        else -> f
    }

    val favoritesCount = remember(libraryGames) { libraryGames.count { it.isFavorite } }

    val filteredGames = remember(libraryGames, resolvedFilter, searchQuery, sort) {
        val q = searchQuery.trim().lowercase()
        val subset = libraryGames.filter { entry ->
            val matchesFilter = when (resolvedFilter) {
                LibraryFilter.AllSaved -> true
                LibraryFilter.Favorites -> entry.isFavorite
                is LibraryFilter.CustomCategory -> entry.categoryIds.contains(resolvedFilter.categoryId)
            }
            val matchesQuery = q.isEmpty() || entry.game.title.lowercase().contains(q)
            matchesFilter && matchesQuery
        }
        when (sort) {
            LibrarySort.RECENT -> subset.sortedByDescending { it.savedAt }
            LibrarySort.TITLE -> subset.sortedBy { it.game.title.lowercase() }
            LibrarySort.RATING -> subset.sortedByDescending { it.game.displayRating ?: -1.0 }
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Transparent)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 6.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        "My Library",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        "${libraryGames.size} saved • ${categories.size} categories",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = { showManageSheet = true }) {
                    Icon(Icons.Rounded.Settings, contentDescription = "Manage categories")
                }
                Surface(
                    onClick = { showCreateDialog = true },
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.primary
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            Icons.Rounded.Add,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            "New",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                    }
                }
            }

            // Search + Sort row
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Filter saved games...") },
                    leadingIcon = { Icon(Icons.Rounded.Search, null, Modifier.size(20.dp)) },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(Icons.Rounded.Close, "Clear", Modifier.size(18.dp))
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant
                    ),
                    modifier = Modifier.weight(1f)
                )

                Box {
                    Surface(
                        onClick = { sortMenuExpanded = true },
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.size(52.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.AutoMirrored.Rounded.Sort, contentDescription = "Sort")
                        }
                    }
                    DropdownMenu(
                        expanded = sortMenuExpanded,
                        onDismissRequest = { sortMenuExpanded = false }
                    ) {
                        LibrarySort.entries.forEach { option ->
                            DropdownMenuItem(
                                text = { Text(option.label) },
                                onClick = {
                                    sort = option
                                    sortMenuExpanded = false
                                }
                            )
                        }
                    }
                }
            }

            // Category chips row
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    FilterChip(
                        selected = resolvedFilter == LibraryFilter.AllSaved,
                        onClick = { activeFilter = LibraryFilter.AllSaved },
                        label = { Text("All (${libraryGames.size})") },
                        leadingIcon = { Icon(Icons.Rounded.Bookmarks, null, Modifier.size(16.dp)) }
                    )
                }
                item {
                    FilterChip(
                        selected = resolvedFilter == LibraryFilter.Favorites,
                        onClick = { activeFilter = LibraryFilter.Favorites },
                        label = { Text("Favorites ($favoritesCount)") },
                        leadingIcon = {
                            Icon(
                                Icons.Rounded.Favorite,
                                null,
                                tint = Color(0xFFF43F5E),
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    )
                }
                items(categories, key = { it.id }) { cat ->
                    val accent = parseHexColor(cat.colorHex)
                    val selected = resolvedFilter == LibraryFilter.CustomCategory(cat.id)
                    FilterChip(
                        selected = selected,
                        onClick = { activeFilter = LibraryFilter.CustomCategory(cat.id) },
                        label = { Text("${cat.name} (${cat.gameCount})") },
                        leadingIcon = {
                            Icon(
                                categoryIconFor(cat.iconKey),
                                contentDescription = null,
                                tint = accent,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = accent.copy(alpha = 0.18f),
                            selectedLabelColor = MaterialTheme.colorScheme.onSurface
                        )
                    )
                }
            }
        }

        LazyVerticalGrid(
            state = gridState,
            columns = GridCells.Adaptive(minSize = 152.dp),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 112.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.weight(1f)
        ) {
            if (filteredGames.isEmpty()) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    val emptyMsg = when (resolvedFilter) {
                        LibraryFilter.AllSaved -> "Tap the heart or bookmark icon on any game to organize it here."
                        LibraryFilter.Favorites -> "Mark games with the heart icon to see your favorites here."
                        is LibraryFilter.CustomCategory -> "No games in this category yet. Bookmark a game to add it."
                    }
                    EmptyStateView(
                        icon = Icons.Rounded.FolderOpen,
                        title = "Nothing saved here yet",
                        message = emptyMsg,
                        actionLabel = "Discover Games",
                        onAction = onExploreClick
                    )
                }
            } else {
                items(filteredGames, key = { it.game.id }) { entry ->
                    val price = priceMap[entry.game.title.lowercase(Locale.US)]
                    GameCard(
                        game = entry.game,
                        isFavorite = entry.isFavorite,
                        isCategorized = entry.categoryIds.isNotEmpty(),
                        onClick = { onGameClick(entry.game) },
                        onToggleFavorite = { onToggleFavorite(entry.game) },
                        onOpenLists = { onOpenLists(entry.game) },
                        priceLabel = price?.cardPriceLabel(currencyRate),
                        isDiscounted = (price?.bestSavingsPercent ?: 0) > 0 || price?.isFreeToPlay == true,
                        isOwnedOnSteam = steamOwnedKeys.contains(normalizeGameTitleKey(entry.game.title))
                    )
                }
            }
        }
    }

    if (showCreateDialog) {
        CategoryEditorDialog(
            title = "Create Category",
            initialName = "",
            initialColor = CategoryColors.first(),
            initialIcon = CategoryIcons.first(),
            onDismiss = { showCreateDialog = false },
            onSave = { name, color, icon ->
                onCreateCategory(name, color, icon)
                showCreateDialog = false
            }
        )
    }

    editingCategory?.let { cat ->
        CategoryEditorDialog(
            title = "Edit Category",
            initialName = cat.name,
            initialColor = cat.colorHex,
            initialIcon = cat.iconKey,
            onDismiss = { editingCategory = null },
            onSave = { name, color, icon ->
                onUpdateCategory(cat.id, name, color, icon)
                editingCategory = null
            }
        )
    }

    deletingCategory?.let { cat ->
        AlertDialog(
            onDismissRequest = { deletingCategory = null },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            title = { Text("Delete \"${cat.name}\"?") },
            text = { Text("Games stay in your library and Favorites; only this category list will be removed.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeleteCategory(cat.id)
                        deletingCategory = null
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                ) { Text("Delete") }
            },
            dismissButton = {
                TextButton(onClick = { deletingCategory = null }) { Text("Cancel") }
            }
        )
    }

    if (showManageSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showManageSheet = false },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("Manage Categories", style = MaterialTheme.typography.titleLarge)
                if (categories.isEmpty()) {
                    Text(
                        "No categories yet. Tap New to create your first list.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    categories.forEach { cat ->
                        val accent = parseHexColor(cat.colorHex)
                        GlassCard(
                            shape = RoundedCornerShape(14.dp),
                            elevation = 2.dp,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(CircleShape)
                                        .background(accent.copy(alpha = 0.2f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(categoryIconFor(cat.iconKey), null, tint = accent, modifier = Modifier.size(18.dp))
                                }
                                Spacer(Modifier.width(12.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(cat.name, style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        "${cat.gameCount} game${if (cat.gameCount == 1) "" else "s"}",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                IconButton(onClick = { editingCategory = cat }) {
                                    Icon(Icons.Rounded.Edit, contentDescription = "Edit")
                                }
                                IconButton(onClick = { deletingCategory = cat }) {
                                    Icon(
                                        Icons.Rounded.DeleteOutline,
                                        contentDescription = "Delete",
                                        tint = MaterialTheme.colorScheme.error
                                    )
                                }
                            }
                        }
                    }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                TextButton(
                    onClick = {
                        showManageSheet = false
                        showCreateDialog = true
                    },
                    modifier = Modifier.align(Alignment.End)
                ) {
                    Icon(Icons.Rounded.Add, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Add Category")
                }
            }
        }
    }
}
