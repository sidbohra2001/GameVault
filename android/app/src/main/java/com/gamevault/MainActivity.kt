package com.gamevault

import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.outlined.AccountCircle
import androidx.compose.material.icons.outlined.Bookmarks
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.Bookmarks
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.Text
import androidx.compose.material3.windowsizeclass.ExperimentalMaterial3WindowSizeClassApi
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.material3.windowsizeclass.calculateWindowSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.gamevault.core.model.ThemeMode
import com.gamevault.core.ui.components.AmbientGlassBackdrop
import com.gamevault.core.ui.components.SaveToListsBottomSheet
import com.gamevault.core.ui.components.SteamLogoIcon
import com.gamevault.core.ui.components.glassBorderStroke
import com.gamevault.core.ui.components.glassFillBrush
import com.gamevault.core.ui.components.glassFrostSheenBrush
import com.gamevault.core.ui.components.isAmoledDark
import com.gamevault.core.ui.theme.GameVaultTheme
import com.gamevault.feature.detail.DetailScreen
import com.gamevault.feature.home.HomeScreen
import com.gamevault.feature.home.HomeSectionScreen
import com.gamevault.feature.library.AccountsScreen
import com.gamevault.feature.library.LibraryScreen
import com.gamevault.feature.search.SearchScreen
import com.gamevault.feature.settings.SettingsScreen
import com.gamevault.feature.settings.SteamCredentialsSetupScreen
import com.gamevault.feature.settings.TwitchCredentialsSetupScreen

enum class TopTab(
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    HOME("Home", Icons.Rounded.Home, Icons.Outlined.Home),
    EXPLORE("Explore", Icons.Rounded.Explore, Icons.Outlined.Explore),
    LIBRARY("Library", Icons.Rounded.Bookmarks, Icons.Outlined.Bookmarks),
    ACCOUNTS("Accounts", Icons.Rounded.AccountCircle, Icons.Outlined.AccountCircle),
    SETTINGS("Settings", Icons.Rounded.Settings, Icons.Outlined.Settings)
}

class MainActivity : ComponentActivity() {
    @OptIn(ExperimentalMaterial3WindowSizeClassApi::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        requestHighestRefreshRate()
        val app = application as GameVaultApp
        setContent {
            val windowSizeClass = calculateWindowSizeClass(this)
            val vm: MainViewModel = viewModel(factory = MainViewModel.Factory(app.container))
            val settings by vm.settings.collectAsStateWithLifecycle()
            val systemDark = isSystemInDarkTheme()
            val useDark = when (settings.themeMode) {
                ThemeMode.LIGHT -> false
                ThemeMode.AMOLED_DARK -> true
                ThemeMode.SYSTEM -> systemDark
            }

            // Keep system status bar & nav bar icons legible whenever theme changes
            LaunchedEffect(useDark) {
                val style = if (useDark) {
                    SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
                } else {
                    SystemBarStyle.light(
                        android.graphics.Color.TRANSPARENT,
                        android.graphics.Color.TRANSPARENT
                    )
                }
                enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
            }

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

    override fun onResume() {
        super.onResume()
        requestHighestRefreshRate()
    }

    /**
     * Requests the highest refresh rate mode available at the device's current native resolution
     * (e.g., 90Hz / 120Hz / 144Hz) so OEM skins don't throttle the app to 60Hz.
     */
    private fun requestHighestRefreshRate() {
        val currentDisplay = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            display
        } else {
            @Suppress("DEPRECATION")
            windowManager.defaultDisplay
        } ?: return

        val currentMode = currentDisplay.mode ?: return
        val bestMode = currentDisplay.supportedModes
            .filter {
                it.physicalWidth == currentMode.physicalWidth &&
                    it.physicalHeight == currentMode.physicalHeight
            }
            .maxByOrNull { it.refreshRate }
            ?: return

        val params = window.attributes
        if (params.preferredDisplayModeId != bestMode.modeId) {
            params.preferredDisplayModeId = bestMode.modeId
            params.preferredRefreshRate = bestMode.refreshRate
            window.attributes = params
        }
    }
}

@Composable
private fun GameVaultRoot(
    viewModel: MainViewModel,
    widthSizeClass: WindowWidthSizeClass
) {
    var activeTab by rememberSaveable { mutableStateOf(TopTab.HOME) }
    // Hoisted scroll states preserve exact scroll positions across opening games & switching tabs
    val homeListState = rememberLazyListState()
    val sectionGridState = rememberLazyGridState()
    val searchGridState = rememberLazyGridState()
    val libraryGridState = rememberLazyGridState()
    val accountsGridState = rememberLazyGridState()
    val settingsListState = rememberLazyListState()

    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val homeState by viewModel.homeState.collectAsStateWithLifecycle()
    val sectionState by viewModel.sectionState.collectAsStateWithLifecycle()
    var lastSectionName by rememberSaveable { mutableStateOf<String?>(null) }
    LaunchedEffect(sectionState?.section) {
        val name = sectionState?.section?.name
        if (name != null && name != lastSectionName) {
            sectionGridState.scrollToItem(0)
        }
        lastSectionName = name
    }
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
    val steamState by viewModel.steamState.collectAsStateWithLifecycle()
    val showSteamSetup by viewModel.showSteamSetup.collectAsStateWithLifecycle()
    val steamOwnedKeys by viewModel.steamOwnedKeys.collectAsStateWithLifecycle()
    val steamOwnedGames by viewModel.steamOwnedGames.collectAsStateWithLifecycle()
    var steamPromoDismissed by rememberSaveable { mutableStateOf(false) }
    val priceMap by viewModel.priceMap.collectAsStateWithLifecycle()
    val currencyRate by viewModel.currencyRate.collectAsStateWithLifecycle()

    val needsSetupPrompt = !hasCredentials

    if (needsSetupPrompt || showCredentialEditor) {
        BackHandler(enabled = showCredentialEditor && !needsSetupPrompt) {
            viewModel.closeCredentialEditor()
        }
        AmbientGlassBackdrop {
            Scaffold(containerColor = Color.Transparent) { setupPadding ->
                TwitchCredentialsSetupScreen(
                    isInitialSetup = needsSetupPrompt && !showCredentialEditor,
                    onSubmit = viewModel::saveTwitchCredentials,
                    onDismiss = if (showCredentialEditor && !needsSetupPrompt) {
                        { viewModel.closeCredentialEditor() }
                    } else null,
                    modifier = Modifier.padding(setupPadding)
                )
            }
        }
        return
    }

    if (showSteamSetup) {
        BackHandler {
            viewModel.closeSteamSetup()
        }
        AmbientGlassBackdrop {
            Scaffold(containerColor = Color.Transparent) { setupPadding ->
                SteamCredentialsSetupScreen(
                    isUpdating = steamState.isConnected,
                    initialSteamIdInput = viewModel.savedSteamIdInput,
                    onSubmit = viewModel::saveSteamCredentialsAndSync,
                    onDismiss = viewModel::closeSteamSetup,
                    modifier = Modifier.padding(setupPadding)
                )
            }
        }
        return
    }

    val useRail = widthSizeClass != WindowWidthSizeClass.Compact
    val isTwoPane = widthSizeClass == WindowWidthSizeClass.Expanded

    // Back gesture closes Detail first, then any open Home "See all" list
    BackHandler(enabled = selectedGameId != null || (activeTab == TopTab.HOME && sectionState != null)) {
        if (selectedGameId != null) {
            viewModel.clearSelectedGame()
        } else {
            viewModel.closeDiscoverSection()
        }
    }

    AmbientGlassBackdrop {
        Scaffold(
            containerColor = Color.Transparent,
            contentWindowInsets = WindowInsets(0, 0, 0, 0)
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .statusBarsPadding()
                ) {
                    if (useRail) {
                        NavigationRail(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.72f)
                        ) {
                            Spacer(Modifier.weight(1f))
                            TopTab.entries.forEach { tab ->
                                val selected = activeTab == tab
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = {
                                        activeTab = tab
                                        if (tab == TopTab.HOME) viewModel.closeDiscoverSection()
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
                        // Tablet / landscape: dashboard uses full width until a game is selected,
                        // then smoothly squeezes to half while the detail pane slides open on the right.
                        val showDetailSplit = selectedGameId != null
                        val splitWeight by animateFloatAsState(
                            targetValue = if (showDetailSplit) 0.5f else 0.0001f,
                            animationSpec = tween(durationMillis = 280),
                            label = "splitWeight"
                        )
                        val primaryWeight = (1f - splitWeight).coerceAtLeast(0.5f)

                        Box(
                            modifier = Modifier
                                .weight(primaryWeight)
                                .fillMaxHeight()
                        ) {
                            PrimaryTabContent(
                                activeTab = activeTab,
                                homeState = homeState,
                                sectionState = sectionState,
                                searchState = searchState,
                                libraryGames = libraryGames,
                                categories = categories,
                                settings = settings,
                                healthState = healthState,
                                steamState = steamState,
                                hasStoredCredentials = hasStoredCredentials,
                                favoriteIds = favoriteIds,
                                categorizedIds = categorizedIds,
                                isWideScreen = true,
                                priceMap = priceMap,
                                currencyRate = currencyRate,
                                steamOwnedKeys = steamOwnedKeys,
                                steamOwnedGames = steamOwnedGames,
                                onNavigateExplore = { activeTab = TopTab.EXPLORE },
                                onOpenSteamLogin = {
                                    steamPromoDismissed = true
                                    activeTab = TopTab.SETTINGS
                                    viewModel.openSteamSetup()
                                },
                                onOpenSettings = {
                                    activeTab = TopTab.SETTINGS
                                },
                                homeListState = homeListState,
                                sectionGridState = sectionGridState,
                                searchGridState = searchGridState,
                                libraryGridState = libraryGridState,
                                accountsGridState = accountsGridState,
                                settingsListState = settingsListState,
                                viewModel = viewModel
                            )
                        }

                        AnimatedVisibility(
                            visible = showDetailSplit,
                            enter = expandHorizontally(expandFrom = Alignment.End, animationSpec = tween(280)) + fadeIn(tween(220)),
                            exit = shrinkHorizontally(shrinkTowards = Alignment.End, animationSpec = tween(240)) + fadeOut(tween(180)),
                            modifier = Modifier
                                .weight(splitWeight)
                                .fillMaxHeight()
                        ) {
                            Row(modifier = Modifier.fillMaxSize()) {
                                VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant)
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
                                    useCloseButton = true,
                                    priceMap = priceMap,
                                    currencyRate = currencyRate,
                                    steamOwnedKeys = steamOwnedKeys,
                                    onBack = { viewModel.clearSelectedGame() },
                                    onRetry = { viewModel.retryDetail() },
                                    onRetryPrice = { viewModel.retryPricing() },
                                    onToggleFavorite = viewModel::toggleFavorite,
                                    onOpenLists = viewModel::openListsSheet,
                                    onSimilarGameClick = { viewModel.openGameDetail(it.id) },
                                    modifier = Modifier.weight(1f).fillMaxHeight()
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
                            priceMap = priceMap,
                            currencyRate = currencyRate,
                            steamOwnedKeys = steamOwnedKeys,
                            onBack = { viewModel.clearSelectedGame() },
                            onRetry = { viewModel.retryDetail() },
                            onRetryPrice = { viewModel.retryPricing() },
                            onToggleFavorite = viewModel::toggleFavorite,
                            onOpenLists = viewModel::openListsSheet,
                            onSimilarGameClick = { viewModel.openGameDetail(it.id) },
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        PrimaryTabContent(
                            activeTab = activeTab,
                            homeState = homeState,
                            sectionState = sectionState,
                            searchState = searchState,
                            libraryGames = libraryGames,
                            categories = categories,
                            settings = settings,
                            healthState = healthState,
                            steamState = steamState,
                            hasStoredCredentials = hasStoredCredentials,
                            favoriteIds = favoriteIds,
                            categorizedIds = categorizedIds,
                            isWideScreen = useRail,
                            priceMap = priceMap,
                            currencyRate = currencyRate,
                            steamOwnedKeys = steamOwnedKeys,
                            steamOwnedGames = steamOwnedGames,
                            onNavigateExplore = { activeTab = TopTab.EXPLORE },
                            onOpenSteamLogin = {
                                steamPromoDismissed = true
                                activeTab = TopTab.SETTINGS
                                viewModel.openSteamSetup()
                            },
                            onOpenSettings = {
                                activeTab = TopTab.SETTINGS
                            },
                            homeListState = homeListState,
                            sectionGridState = sectionGridState,
                            searchGridState = searchGridState,
                            libraryGridState = libraryGridState,
                            accountsGridState = accountsGridState,
                            settingsListState = settingsListState,
                            viewModel = viewModel,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }

                // Custom clickable 10s bottom toast prompting non-Steam users to log in
                val showSteamPromo = !steamState.isConnected && !steamPromoDismissed
                AnimatedVisibility(
                    visible = showSteamPromo,
                    enter = fadeIn(tween(260)),
                    exit = fadeOut(tween(220)),
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding()
                        .padding(
                            start = 18.dp,
                            end = 18.dp,
                            bottom = if (!useRail && selectedGameId == null) 98.dp else 20.dp
                        )
                ) {
                    SteamPromoToast(
                        onClick = {
                            steamPromoDismissed = true
                            viewModel.clearSelectedGame()
                            activeTab = TopTab.SETTINGS
                            viewModel.openSteamSetup()
                        },
                        onDismiss = { steamPromoDismissed = true }
                    )
                }

                // Live bottom progress toast while Steam games are syncing (+ brief completion state)
                var showSyncDone by remember { mutableStateOf(false) }
                var wasSyncing by remember { mutableStateOf(false) }
                LaunchedEffect(steamState.isSyncing, steamState.syncTotal) {
                    if (steamState.isSyncing) {
                        wasSyncing = true
                        showSyncDone = false
                    } else if (wasSyncing && steamState.error == null && steamState.syncTotal > 0) {
                        wasSyncing = false
                        showSyncDone = true
                        kotlinx.coroutines.delay(2500L)
                        showSyncDone = false
                    } else {
                        wasSyncing = false
                    }
                }
                AnimatedVisibility(
                    visible = steamState.isSyncing || showSyncDone,
                    enter = fadeIn(tween(220)),
                    exit = fadeOut(tween(260)),
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding()
                        .padding(
                            start = 18.dp,
                            end = 18.dp,
                            bottom = if (!useRail && selectedGameId == null) 98.dp else 20.dp
                        )
                ) {
                    SteamSyncProgressToast(
                        isSyncing = steamState.isSyncing,
                        synced = steamState.syncSynced,
                        total = steamState.syncTotal,
                        stage = steamState.syncStage
                    )
                }

                // Floating glass capsule bottom navigation bar (phones)
                if (!useRail && selectedGameId == null) {
                    FloatingGlassCapsuleNavBar(
                        activeTab = activeTab,
                        onSelectTab = { tab ->
                            activeTab = tab
                            if (tab == TopTab.HOME) viewModel.closeDiscoverSection()
                            viewModel.clearSelectedGame()
                        },
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .navigationBarsPadding()
                            .padding(horizontal = 20.dp, vertical = 14.dp)
                    )
                }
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
private fun FloatingGlassCapsuleNavBar(
    activeTab: TopTab,
    onSelectTab: (TopTab) -> Unit,
    modifier: Modifier = Modifier
) {
    val capsuleShape = RoundedCornerShape(32.dp)
    val dark = isAmoledDark()
    val shadowColor = if (dark) Color(0xFF6366F1).copy(alpha = 0.34f) else Color(0xFF1E1B4B).copy(alpha = 0.22f)
    val blurModifier = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) {
        Modifier.blur(26.dp)
    } else {
        Modifier
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .widthIn(max = 420.dp)
            .shadow(
                elevation = 20.dp,
                shape = capsuleShape,
                ambientColor = shadowColor,
                spotColor = shadowColor
            )
            .clip(capsuleShape)
    ) {
        // Dedicated blurred frosted capsule layer (keeps icons & labels razor-sharp)
        Box(
            modifier = Modifier
                .matchParentSize()
                .then(blurModifier)
                .background(glassFillBrush(emphasized = true))
        )
        // Frosted inner top-edge sheen
        Box(
            modifier = Modifier
                .matchParentSize()
                .background(glassFrostSheenBrush())
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 7.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            TopTab.entries.forEach { tab ->
                val selected = activeTab == tab
                val pillColor by animateColorAsState(
                    targetValue = if (selected) {
                        if (dark) MaterialTheme.colorScheme.primary.copy(alpha = 0.26f)
                        else MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
                    } else Color.Transparent,
                    label = "pillColor"
                )
                val contentColor by animateColorAsState(
                    targetValue = if (selected) {
                        if (dark) Color(0xFFE0E7FF) else MaterialTheme.colorScheme.primary
                    } else MaterialTheme.colorScheme.onSurfaceVariant,
                    label = "contentColor"
                )
                val iconScale by animateFloatAsState(
                    targetValue = if (selected) 1.08f else 0.96f,
                    animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
                    label = "iconScale"
                )

                val itemShape = RoundedCornerShape(24.dp)
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(itemShape)
                        .background(pillColor)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = { onSelectTab(tab) }
                        )
                        .padding(vertical = 8.dp, horizontal = 2.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Icon(
                            imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                            contentDescription = tab.label,
                            tint = contentColor,
                            modifier = Modifier
                                .size(21.dp)
                                .scale(iconScale)
                        )
                        Text(
                            text = tab.label,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                            color = contentColor,
                            maxLines = 1
                        )
                    }
                }
            }
        }
        // Crisp rim-light capsule border drawn over the blurred layer
        Box(
            modifier = Modifier
                .matchParentSize()
                .border(glassBorderStroke(emphasized = true, width = 1.25.dp), capsuleShape)
        )
    }
}

@Composable
private fun PrimaryTabContent(
    activeTab: TopTab,
    homeState: com.gamevault.feature.home.HomeUiState,
    sectionState: com.gamevault.feature.home.SectionUiState?,
    searchState: com.gamevault.feature.search.SearchUiState,
    libraryGames: List<com.gamevault.core.model.LibraryGame>,
    categories: List<com.gamevault.core.model.UserCategory>,
    settings: com.gamevault.core.model.AppSettings,
    healthState: com.gamevault.feature.settings.HealthCheckState,
    steamState: com.gamevault.feature.settings.SteamAccountState,
    hasStoredCredentials: Boolean,
    favoriteIds: Set<Long>,
    categorizedIds: Set<Long>,
    isWideScreen: Boolean,
    priceMap: Map<String, com.gamevault.core.model.GamePriceInfo?>,
    currencyRate: com.gamevault.core.model.CurrencyRate,
    steamOwnedKeys: Set<String>,
    steamOwnedGames: List<com.gamevault.core.model.SteamOwnedGame>,
    onNavigateExplore: () -> Unit,
    onOpenSteamLogin: () -> Unit,
    onOpenSettings: () -> Unit,
    homeListState: LazyListState,
    sectionGridState: LazyGridState,
    searchGridState: LazyGridState,
    libraryGridState: LazyGridState,
    accountsGridState: LazyGridState,
    settingsListState: LazyListState,
    viewModel: MainViewModel,
    modifier: Modifier = Modifier
) {
    when (activeTab) {
        TopTab.HOME -> {
            if (sectionState != null) {
                HomeSectionScreen(
                    state = sectionState,
                    favoriteIds = favoriteIds,
                    categorizedIds = categorizedIds,
                    priceMap = priceMap,
                    currencyRate = currencyRate,
                    steamOwnedKeys = steamOwnedKeys,
                    onBack = viewModel::closeDiscoverSection,
                    onLoadMore = viewModel::loadMoreSection,
                    onRetry = viewModel::retrySection,
                    onGameClick = { viewModel.openGameDetail(it.id) },
                    onToggleFavorite = viewModel::toggleFavorite,
                    onOpenLists = viewModel::openListsSheet,
                    gridState = sectionGridState,
                    modifier = modifier
                )
            } else {
                HomeScreen(
                    state = homeState,
                    favoriteIds = favoriteIds,
                    categorizedIds = categorizedIds,
                    isWideScreen = isWideScreen,
                    priceMap = priceMap,
                    currencyRate = currencyRate,
                    steamOwnedKeys = steamOwnedKeys,
                    isSteamConnected = steamState.isConnected,
                    onRefreshRecommendations = { viewModel.refreshRecommendations(forceNetwork = true) },
                    onConnectSteam = onOpenSteamLogin,
                    listState = homeListState,
                    onRefresh = { viewModel.loadHome(isRefresh = true) },
                    onOpenSearch = onNavigateExplore,
                    onSeeAll = viewModel::openDiscoverSection,
                    onGameClick = { viewModel.openGameDetail(it.id) },
                    onToggleFavorite = viewModel::toggleFavorite,
                    onOpenLists = viewModel::openListsSheet,
                    modifier = modifier
                )
            }
        }

        TopTab.EXPLORE -> SearchScreen(
            state = searchState,
            favoriteIds = favoriteIds,
            categorizedIds = categorizedIds,
            priceMap = priceMap,
            currencyRate = currencyRate,
            steamOwnedKeys = steamOwnedKeys,
            gridState = searchGridState,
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
            priceMap = priceMap,
            currencyRate = currencyRate,
            steamOwnedKeys = steamOwnedKeys,
            gridState = libraryGridState,
            onGameClick = { viewModel.openGameDetail(it.id) },
            onToggleFavorite = viewModel::toggleFavorite,
            onOpenLists = viewModel::openListsSheet,
            onCreateCategory = viewModel::createCategory,
            onUpdateCategory = viewModel::updateCategory,
            onDeleteCategory = viewModel::deleteCategory,
            onExploreClick = onNavigateExplore,
            modifier = modifier
        )

        TopTab.ACCOUNTS -> {
            val fallbackCovers = remember(libraryGames, homeState.feed, searchState.items) {
                buildMap {
                    libraryGames.forEach { lg ->
                        if (lg.game.coverUrl.isNotBlank()) put(com.gamevault.core.model.normalizeGameTitleKey(lg.game.title), lg.game.coverUrl)
                    }
                    homeState.feed?.let { f ->
                        (f.trending + f.topRated + f.upcoming + f.recentlyReleased).forEach { g ->
                            if (g.coverUrl.isNotBlank()) putIfAbsent(com.gamevault.core.model.normalizeGameTitleKey(g.title), g.coverUrl)
                        }
                    }
                    searchState.items.forEach { g ->
                        if (g.coverUrl.isNotBlank()) putIfAbsent(com.gamevault.core.model.normalizeGameTitleKey(g.title), g.coverUrl)
                    }
                }
            }
            AccountsScreen(
                isSteamConnected = steamState.isConnected,
                steamProfile = steamState.profile,
                isSteamSyncing = steamState.isSyncing,
                steamOwnedGames = steamOwnedGames,
                fallbackCoversByKey = fallbackCovers,
                onSteamGameClick = viewModel::openSteamOwnedGame,
                onOpenSteamLogin = onOpenSteamLogin,
                onSyncSteam = viewModel::syncSteamLibrary,
                onOpenSettings = onOpenSettings,
                gridState = accountsGridState,
                modifier = modifier
            )
        }

        TopTab.SETTINGS -> SettingsScreen(
            settings = settings,
            currencyRate = currencyRate,
            healthState = healthState,
            hasStoredCredentials = hasStoredCredentials,
            steamState = steamState,
            listState = settingsListState,
            onOpenSteamSetup = viewModel::openSteamSetup,
            onSyncSteam = viewModel::syncSteamLibrary,
            onLogoutSteam = viewModel::logoutSteam,
            onThemeChange = viewModel::setThemeMode,
            onDynamicColorChange = viewModel::setDynamicColor,
            onCurrencyChange = viewModel::setCurrency,
            onOpenCredentialsSetup = viewModel::openCredentialEditor,
            onClearCredentials = viewModel::clearTwitchCredentials,
            onTestConnection = viewModel::testBackendConnection,
            modifier = modifier
        )
    }
}

@Composable
private fun SteamPromoToast(
    onClick: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    var secondsLeft by remember { mutableIntStateOf(10) }
    val shape = RoundedCornerShape(18.dp)
    val steamBlue = Color(0xFF66C0F4)
    val steamBg = Color(0xFF1B2838)

    LaunchedEffect(Unit) {
        while (secondsLeft > 0) {
            kotlinx.coroutines.delay(1000L)
            secondsLeft -= 1
        }
        onDismiss()
    }

    val progress by animateFloatAsState(
        targetValue = secondsLeft / 10f,
        animationSpec = tween(durationMillis = 900),
        label = "steamToastProgress"
    )

    Column(
        modifier = modifier
            .fillMaxWidth()
            .widthIn(max = 460.dp)
            .shadow(elevation = 14.dp, shape = shape)
            .clip(shape)
            .background(steamBg.copy(alpha = 0.96f))
            .border(1.2.dp, steamBlue.copy(alpha = 0.65f), shape)
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, end = 6.dp, top = 10.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color(0xFF2A475E)),
                contentAlignment = Alignment.Center
            ) {
                SteamLogoIcon(tint = steamBlue, modifier = Modifier.size(20.dp))
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Log in to Steam",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
                Text(
                    text = "Tap to unlock Steam features (${secondsLeft}s)",
                    style = MaterialTheme.typography.labelMedium,
                    color = Color(0xFFC7D5E0)
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                contentDescription = "Open Steam login",
                tint = steamBlue,
                modifier = Modifier.size(20.dp)
            )
            IconButton(
                onClick = onDismiss,
                modifier = Modifier.size(32.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Dismiss",
                    tint = Color(0xFFC7D5E0),
                    modifier = Modifier.size(16.dp)
                )
            }
        }
        LinearProgressIndicator(
            progress = { progress },
            color = steamBlue,
            trackColor = Color(0xFF2A475E),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 0.dp)
        )
    }
}

@Composable
private fun SteamSyncProgressToast(
    isSyncing: Boolean,
    synced: Int,
    total: Int,
    stage: String,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(18.dp)
    val steamBlue = Color(0xFF66C0F4)
    val steamBg = Color(0xFF1B2838)
    val okColor = Color(0xFF4ADE80)
    val hasDeterminate = total > 0
    val frac = if (hasDeterminate) (synced.toFloat() / total.toFloat()).coerceIn(0f, 1f) else 0f
    val animatedFrac by animateFloatAsState(
        targetValue = frac,
        animationSpec = tween(durationMillis = 180),
        label = "steamSyncFrac"
    )

    Column(
        modifier = modifier
            .fillMaxWidth()
            .widthIn(max = 460.dp)
            .shadow(elevation = 14.dp, shape = shape)
            .clip(shape)
            .background(steamBg.copy(alpha = 0.96f))
            .border(1.2.dp, (if (isSyncing) steamBlue else okColor).copy(alpha = 0.65f), shape)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (isSyncing) {
                CircularProgressIndicator(
                    modifier = Modifier.size(20.dp),
                    strokeWidth = 2.2.dp,
                    color = steamBlue
                )
            } else {
                Icon(
                    imageVector = Icons.Rounded.CheckCircle,
                    contentDescription = null,
                    tint = okColor,
                    modifier = Modifier.size(20.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (isSyncing) {
                        if (hasDeterminate) "Syncing Steam library" else stage.ifBlank { "Syncing Steam library…" }
                    } else {
                        "Steam library synced"
                    },
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
                Text(
                    text = if (hasDeterminate) {
                        "$synced / $total games synced (${(frac * 100).toInt()}%)"
                    } else {
                        "Preparing owned games list…"
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = Color(0xFFC7D5E0)
                )
            }
        }
        if (isSyncing && !hasDeterminate) {
            LinearProgressIndicator(
                color = steamBlue,
                trackColor = Color(0xFF2A475E),
                modifier = Modifier.fillMaxWidth()
            )
        } else {
            LinearProgressIndicator(
                progress = { if (isSyncing) animatedFrac else 1f },
                color = if (isSyncing) steamBlue else okColor,
                trackColor = Color(0xFF2A475E),
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}
