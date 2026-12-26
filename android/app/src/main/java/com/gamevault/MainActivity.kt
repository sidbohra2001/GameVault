package com.gamevault

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Bookmarks
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.Bookmarks
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.Text
import androidx.compose.material3.windowsizeclass.ExperimentalMaterial3WindowSizeClassApi
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.material3.windowsizeclass.calculateWindowSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.gamevault.core.ui.components.EmptyStateView
import com.gamevault.core.ui.components.SaveToListsBottomSheet
import com.gamevault.core.ui.theme.GameVaultTheme
import com.gamevault.feature.detail.DetailScreen
import com.gamevault.feature.home.HomeScreen
import com.gamevault.feature.library.LibraryScreen
import com.gamevault.feature.search.SearchScreen
import com.gamevault.feature.settings.SettingsScreen
import com.gamevault.feature.settings.TwitchCredentialsSetupScreen

enum class TopTab(
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    HOME("Home", Icons.Rounded.Home, Icons.Outlined.Home),
    EXPLORE("Explore", Icons.Rounded.Explore, Icons.Outlined.Explore),
    LIBRARY("Library", Icons.Rounded.Bookmarks, Icons.Outlined.Bookmarks),
    SETTINGS("Settings", Icons.Rounded.Settings, Icons.Outlined.Settings)
}

class MainActivity : ComponentActivity() {
    @OptIn(ExperimentalMaterial3WindowSizeClassApi::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val app = application as GameVaultApp
        setContent {
            val windowSizeClass = calculateWindowSizeClass(this)
            val vm: MainViewModel = viewModel(factory = MainViewModel.Factory(app.container))
            val settings by vm.settings.collectAsStateWithLifecycle()

            GameVaultTheme(
                themeMode = settings.themeMode,
                dynamicColor = settings.dynamicColor
            ) {
                GameVaultRoot(
                    viewModel = vm,
                    widthSizeClass = windowSizeClass.widthSizeClass
                )
            }
        }
    }
}

@Composable
private fun GameVaultRoot(
    viewModel: MainViewModel,
    widthSizeClass: WindowWidthSizeClass
) {
    var activeTab by rememberSaveable { mutableStateOf(TopTab.HOME) }

    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val homeState by viewModel.homeState.collectAsStateWithLifecycle()
    val searchState by viewModel.searchState.collectAsStateWithLifecycle()
    val detailState by viewModel.detailState.collectAsStateWithLifecycle()
    val selectedGameId by viewModel.selectedGameId.collectAsStateWithLifecycle()
    val favoriteIds by viewModel.favoriteIds.collectAsStateWithLifecycle()
    val categorizedIds by viewModel.categorizedIds.collectAsStateWithLifecycle()
    val categories by viewModel.categories.collectAsStateWithLifecycle()
    val libraryGames by viewModel.libraryGames.collectAsStateWithLifecycle()
    val healthState by viewModel.healthState.collectAsStateWithLifecycle()
    val sheetGame by viewModel.sheetGame.collectAsStateWithLifecycle()
    val hasCredentials by viewModel.hasCredentials.collectAsStateWithLifecycle()
    val hasStoredCredentials by viewModel.hasStoredCredentials.collectAsStateWithLifecycle()
    val showCredentialEditor by viewModel.showCredentialEditor.collectAsStateWithLifecycle()

    val needsSetupPrompt = !hasCredentials

    if (needsSetupPrompt || showCredentialEditor) {
        Scaffold(containerColor = MaterialTheme.colorScheme.background) { setupPadding ->
            TwitchCredentialsSetupScreen(
                isInitialSetup = needsSetupPrompt && !showCredentialEditor,
                onSubmit = viewModel::saveTwitchCredentials,
                onDismiss = if (showCredentialEditor && !needsSetupPrompt) {
                    { viewModel.closeCredentialEditor() }
                } else null,
                modifier = Modifier.padding(setupPadding)
            )
        }
        return
    }

    val useRail = widthSizeClass != WindowWidthSizeClass.Compact
    val isTwoPane = widthSizeClass == WindowWidthSizeClass.Expanded

    // Back gesture closes full-screen Detail pane on phones/medium screens
    BackHandler(enabled = selectedGameId != null && !isTwoPane) {
        viewModel.clearSelectedGame()
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            if (!useRail && selectedGameId == null) {
                Column {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                        tonalElevation = 0.dp
                    ) {
                        TopTab.entries.forEach { tab ->
                            val selected = activeTab == tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = {
                                    activeTab = tab
                                    viewModel.clearSelectedGame()
                                },
                                icon = {
                                    Icon(
                                        if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label) }
                            )
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            if (useRail) {
                NavigationRail(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                ) {
                    Spacer(Modifier.weight(1f))
                    TopTab.entries.forEach { tab ->
                        val selected = activeTab == tab
                        NavigationRailItem(
                            selected = selected,
                            onClick = {
                                activeTab = tab
                                if (!isTwoPane) viewModel.clearSelectedGame()
                            },
                            icon = {
                                Icon(
                                    if (selected) tab.selectedIcon else tab.unselectedIcon,
                                    contentDescription = tab.label
                                )
                            },
                            label = { Text(tab.label) }
                        )
                    }
                    Spacer(Modifier.weight(1f))
                }
                VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            }

            if (isTwoPane && activeTab != TopTab.SETTINGS) {
                // Tablet / expanded landscape: two-pane list-detail layout
                Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    PrimaryTabContent(
                        activeTab = activeTab,
                        homeState = homeState,
                        searchState = searchState,
                        libraryGames = libraryGames,
                        categories = categories,
                        settings = settings,
                        healthState = healthState,
                        hasStoredCredentials = hasStoredCredentials,
                        favoriteIds = favoriteIds,
                        categorizedIds = categorizedIds,
                        isWideScreen = true,
                        onNavigateExplore = { activeTab = TopTab.EXPLORE },
                        viewModel = viewModel
                    )
                }
                VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    if (selectedGameId != null) {
                        val currentDetailId = detailState.detail?.id
                        val assignedCount = currentDetailId?.let { id ->
                            libraryGames.firstOrNull { it.game.id == id }?.categoryIds?.size ?: 0
                        } ?: 0
                        DetailScreen(
                            state = detailState,
                            isFavorite = currentDetailId != null && favoriteIds.contains(currentDetailId),
                            assignedCategoryCount = assignedCount,
                            favoriteIds = favoriteIds,
                            categorizedIds = categorizedIds,
                            showBackButton = false,
                            onBack = { viewModel.clearSelectedGame() },
                            onRetry = { viewModel.retryDetail() },
                            onToggleFavorite = viewModel::toggleFavorite,
                            onOpenLists = viewModel::openListsSheet,
                            onSimilarGameClick = { viewModel.openGameDetail(it.id) }
                        )
                    } else {
                        EmptyStateView(
                            icon = Icons.Rounded.SportsEsports,
                            title = "Select a game",
                            message = "Tap any title on the left to view ratings, screenshots, trailers, and list options."
                        )
                    }
                }
            } else if (selectedGameId != null) {
                val currentDetailId = detailState.detail?.id
                val assignedCount = currentDetailId?.let { id ->
                    libraryGames.firstOrNull { it.game.id == id }?.categoryIds?.size ?: 0
                } ?: 0
                DetailScreen(
                    state = detailState,
                    isFavorite = currentDetailId != null && favoriteIds.contains(currentDetailId),
                    assignedCategoryCount = assignedCount,
                    favoriteIds = favoriteIds,
                    categorizedIds = categorizedIds,
                    showBackButton = true,
                    onBack = { viewModel.clearSelectedGame() },
                    onRetry = { viewModel.retryDetail() },
                    onToggleFavorite = viewModel::toggleFavorite,
                    onOpenLists = viewModel::openListsSheet,
                    onSimilarGameClick = { viewModel.openGameDetail(it.id) },
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                PrimaryTabContent(
                    activeTab = activeTab,
                    homeState = homeState,
                    searchState = searchState,
                    libraryGames = libraryGames,
                    categories = categories,
                    settings = settings,
                    healthState = healthState,
                    hasStoredCredentials = hasStoredCredentials,
                    favoriteIds = favoriteIds,
                    categorizedIds = categorizedIds,
                    isWideScreen = useRail,
                    onNavigateExplore = { activeTab = TopTab.EXPLORE },
                    viewModel = viewModel,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
    }

    sheetGame?.let { game ->
        val assigned = libraryGames.firstOrNull { it.game.id == game.id }?.categoryIds.orEmpty()
        SaveToListsBottomSheet(
            game = game,
            isFavorite = favoriteIds.contains(game.id),
            assignedCategoryIds = assigned,
            categories = categories,
            onToggleFavorite = { viewModel.toggleFavorite(game) },
            onToggleCategory = { catId -> viewModel.toggleGameInCategory(game, catId) },
            onCreateCategory = { name, color, icon -> viewModel.createCategory(name, color, icon) },
            onDismiss = { viewModel.closeListsSheet() }
        )
    }
}

@Composable
private fun PrimaryTabContent(
    activeTab: TopTab,
    homeState: com.gamevault.feature.home.HomeUiState,
    searchState: com.gamevault.feature.search.SearchUiState,
    libraryGames: List<com.gamevault.core.model.LibraryGame>,
    categories: List<com.gamevault.core.model.UserCategory>,
    settings: com.gamevault.core.model.AppSettings,
    healthState: com.gamevault.feature.settings.HealthCheckState,
    hasStoredCredentials: Boolean,
    favoriteIds: Set<Long>,
    categorizedIds: Set<Long>,
    isWideScreen: Boolean,
    onNavigateExplore: () -> Unit,
    viewModel: MainViewModel,
    modifier: Modifier = Modifier
) {
    when (activeTab) {
        TopTab.HOME -> HomeScreen(
            state = homeState,
            favoriteIds = favoriteIds,
            categorizedIds = categorizedIds,
            isWideScreen = isWideScreen,
            onRefresh = { viewModel.loadHome(isRefresh = true) },
            onOpenSearch = onNavigateExplore,
            onGameClick = { viewModel.openGameDetail(it.id) },
            onToggleFavorite = viewModel::toggleFavorite,
            onOpenLists = viewModel::openListsSheet,
            modifier = modifier
        )

        TopTab.EXPLORE -> SearchScreen(
            state = searchState,
            favoriteIds = favoriteIds,
            categorizedIds = categorizedIds,
            onQueryChange = viewModel::onSearchQueryChange,
            onApplyFilters = viewModel::applyFilters,
            onClearFilters = viewModel::clearFilters,
            onSelectRecent = viewModel::selectRecentSearch,
            onDeleteRecent = viewModel::deleteRecentSearch,
            onLoadMore = viewModel::loadMoreSearch,
            onRetry = viewModel::retrySearch,
            onGameClick = { viewModel.openGameDetail(it.id) },
            onToggleFavorite = viewModel::toggleFavorite,
            onOpenLists = viewModel::openListsSheet,
            modifier = modifier
        )

        TopTab.LIBRARY -> LibraryScreen(
            libraryGames = libraryGames,
            categories = categories,
            onGameClick = { viewModel.openGameDetail(it.id) },
            onToggleFavorite = viewModel::toggleFavorite,
            onOpenLists = viewModel::openListsSheet,
            onCreateCategory = viewModel::createCategory,
            onUpdateCategory = viewModel::updateCategory,
            onDeleteCategory = viewModel::deleteCategory,
            onExploreClick = onNavigateExplore,
            modifier = modifier
        )

        TopTab.SETTINGS -> SettingsScreen(
            settings = settings,
            healthState = healthState,
            hasStoredCredentials = hasStoredCredentials,
            onThemeChange = viewModel::setThemeMode,
            onDynamicColorChange = viewModel::setDynamicColor,
            onOpenCredentialsSetup = viewModel::openCredentialEditor,
            onClearCredentials = viewModel::clearTwitchCredentials,
            onTestConnection = viewModel::testBackendConnection,
            modifier = modifier
        )
    }
}
