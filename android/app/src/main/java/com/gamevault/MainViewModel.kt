package com.gamevault

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.gamevault.core.model.AppSettings
import com.gamevault.core.model.CurrencyOption
import com.gamevault.core.model.CurrencyRate
import com.gamevault.core.model.DiscoverSection
import com.gamevault.core.model.GamePriceInfo
import com.gamevault.core.model.GameSummary
import java.util.Locale
import com.gamevault.core.model.LibraryGame
import com.gamevault.core.model.SearchSort
import com.gamevault.core.model.ThemeMode
import com.gamevault.core.model.UserCategory
import com.gamevault.feature.detail.DetailUiState
import com.gamevault.feature.home.HomeUiState
import com.gamevault.feature.home.SectionUiState
import com.gamevault.feature.search.SearchUiState
import com.gamevault.feature.settings.HealthCheckState
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class MainViewModel(private val container: AppContainer) : ViewModel() {

    val settings: StateFlow<AppSettings> = container.settingsRepository.settings
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AppSettings())

    val favoriteIds: StateFlow<Set<Long>> = container.libraryRepository.favoriteIds
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptySet())

    val categories: StateFlow<List<UserCategory>> = container.libraryRepository.categories
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val libraryGames: StateFlow<List<LibraryGame>> = container.libraryRepository.libraryGames
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val categorizedIds: StateFlow<Set<Long>> = libraryGames
        .combine(categories) { games, _ -> games.filter { it.categoryIds.isNotEmpty() }.map { it.game.id }.toSet() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptySet())

    private val _homeState = MutableStateFlow(HomeUiState())
    val homeState: StateFlow<HomeUiState> = _homeState.asStateFlow()

    private val _sectionState = MutableStateFlow<SectionUiState?>(null)
    val sectionState: StateFlow<SectionUiState?> = _sectionState.asStateFlow()

    private val _searchState = MutableStateFlow(SearchUiState())
    val searchState: StateFlow<SearchUiState> = _searchState.asStateFlow()

    private val _detailState = MutableStateFlow(DetailUiState())
    val detailState: StateFlow<DetailUiState> = _detailState.asStateFlow()

    private val _selectedGameId = MutableStateFlow<Long?>(null)
    val selectedGameId: StateFlow<Long?> = _selectedGameId.asStateFlow()

    // Live PC game prices keyed by lowercase title (Steam-first hybrid + optional CheapShark enrichment)
    private val _priceMap = MutableStateFlow<Map<String, GamePriceInfo?>>(emptyMap())
    val priceMap: StateFlow<Map<String, GamePriceInfo?>> = _priceMap.asStateFlow()
    private val requestedPriceKeys = mutableSetOf<String>()

    private val _currencyRate = MutableStateFlow(CurrencyRate())
    val currencyRate: StateFlow<CurrencyRate> = _currencyRate.asStateFlow()

    private val _healthState = MutableStateFlow(HealthCheckState())
    val healthState: StateFlow<HealthCheckState> = _healthState.asStateFlow()

    private val _sheetGame = MutableStateFlow<GameSummary?>(null)
    val sheetGame: StateFlow<GameSummary?> = _sheetGame.asStateFlow()

    private val _hasCredentials = MutableStateFlow(container.credentialStore.hasCredentials())
    val hasCredentials: StateFlow<Boolean> = _hasCredentials.asStateFlow()

    private val _hasStoredCredentials = MutableStateFlow(container.credentialStore.hasStoredDeviceCredentials())
    val hasStoredCredentials: StateFlow<Boolean> = _hasStoredCredentials.asStateFlow()

    private val _showCredentialEditor = MutableStateFlow(false)
    val showCredentialEditor: StateFlow<Boolean> = _showCredentialEditor.asStateFlow()

    private var searchJob: Job? = null
    private var priceRetryJob: Job? = null

    init {
        viewModelScope.launch {
            container.gameRepository.recentSearches.collect { terms ->
                _searchState.update { it.copy(recentSearches = terms) }
            }
        }
        viewModelScope.launch {
            libraryGames.collect { games ->
                prefetchPricesFor(games.map { it.game.title }.take(8))
            }
        }
        viewModelScope.launch {
            settings.collect { s ->
                _currencyRate.value = container.exchangeRateClient.getRateFor(s.currency)
            }
        }
        if (_hasCredentials.value) {
            loadHome(isRefresh = false)
            loadFilters()
            executeSearch(page = 0, append = false, recordSearch = false)
        }
    }

    fun loadHome(isRefresh: Boolean = true) {
        viewModelScope.launch {
            if (!isRefresh) {
                // Stale-while-revalidate: render cached snapshot instantly before network finishes
                container.gameRepository.getCachedDiscover()?.let { cached ->
                    _homeState.update { it.copy(feed = cached, isLoading = false) }
                }
            }
            _homeState.update {
                it.copy(
                    isLoading = it.feed == null,
                    isRefreshing = isRefresh,
                    error = null
                )
            }
            container.gameRepository.fetchDiscover()
                .onSuccess { feed ->
                    _homeState.update {
                        it.copy(isLoading = false, isRefreshing = false, feed = feed, error = null)
                    }
                    val titles = (feed.trending + feed.topRated + feed.recentlyReleased)
                        .distinctBy { it.id }
                        .map { it.title }
                        .take(10)
                    prefetchPricesFor(titles)
                }
                .onFailure { ex ->
                    _homeState.update {
                        it.copy(
                            isLoading = false,
                            isRefreshing = false,
                            error = formatError(
                                ex,
                                debugFallback = "Home feed request failed",
                                releaseMessage = "Couldn't load games right now. Check your connection and try again."
                            )
                        )
                    }
                }
        }
    }

    fun openDiscoverSection(section: DiscoverSection) {
        _sectionState.value = SectionUiState(section = section, isLoading = true)
        loadSectionPage(section = section, page = 0, append = false)
    }

    fun closeDiscoverSection() {
        _sectionState.value = null
    }

    fun loadMoreSection() {
        val cur = _sectionState.value ?: return
        if (cur.isLoading || cur.isLoadingMore || !cur.hasNext) return
        loadSectionPage(section = cur.section, page = cur.page + 1, append = true)
    }

    fun retrySection() {
        val cur = _sectionState.value ?: return
        loadSectionPage(section = cur.section, page = 0, append = false)
    }

    private fun loadSectionPage(section: DiscoverSection, page: Int, append: Boolean) {
        viewModelScope.launch {
            _sectionState.update { prev ->
                if (prev?.section != section) return@update prev
                prev.copy(
                    isLoading = !append,
                    isLoadingMore = append,
                    error = null
                )
            }
            container.gameRepository.fetchDiscoverSection(section, page = page, size = 20)
                .onSuccess { res ->
                    _sectionState.update { prev ->
                        if (prev?.section != section) return@update prev
                        prev.copy(
                            items = if (append) (prev.items + res.items).distinctBy { it.id } else res.items,
                            page = res.page,
                            hasNext = res.hasNext,
                            isLoading = false,
                            isLoadingMore = false,
                            error = null
                        )
                    }
                    prefetchPricesFor(res.items.map { it.title }.take(8))
                }
                .onFailure { ex ->
                    _sectionState.update { prev ->
                        if (prev?.section != section) return@update prev
                        prev.copy(
                            isLoading = false,
                            isLoadingMore = false,
                            error = formatError(
                                ex,
                                debugFallback = "Failed to load ${section.title}",
                                releaseMessage = "Couldn't load more games right now. Please try again."
                            )
                        )
                    }
                }
        }
    }

    private fun loadFilters() {
        viewModelScope.launch {
            container.gameRepository.getFilters().onSuccess { opts ->
                _searchState.update { it.copy(filters = opts) }
            }
        }
    }

    fun onSearchQueryChange(newQuery: String) {
        _searchState.update { it.copy(query = newQuery) }
        searchJob?.cancel()
        searchJob = viewModelScope.launch {
            delay(320)
            executeSearch(page = 0, append = false, recordSearch = newQuery.trim().length >= 2)
        }
    }

    fun applyFilters(genreId: Long?, platformId: Long?, year: Int?, sort: SearchSort) {
        _searchState.update {
            it.copy(
                selectedGenreId = genreId,
                selectedPlatformId = platformId,
                selectedYear = year,
                sort = sort
            )
        }
        executeSearch(page = 0, append = false, recordSearch = false)
    }

    fun clearFilters() {
        _searchState.update {
            it.copy(
                selectedGenreId = null,
                selectedPlatformId = null,
                selectedYear = null,
                sort = SearchSort.POPULAR
            )
        }
        executeSearch(page = 0, append = false, recordSearch = false)
    }

    fun selectRecentSearch(term: String) {
        _searchState.update { it.copy(query = term) }
        executeSearch(page = 0, append = false, recordSearch = true)
    }

    fun deleteRecentSearch(term: String) {
        viewModelScope.launch { container.gameRepository.deleteRecentSearch(term) }
    }

    fun loadMoreSearch() {
        val current = _searchState.value
        if (current.isLoadingMore || !current.hasNext) return
        executeSearch(page = current.page + 1, append = true, recordSearch = false)
    }

    fun retrySearch() {
        executeSearch(page = 0, append = false, recordSearch = false)
    }

    private fun executeSearch(page: Int, append: Boolean, recordSearch: Boolean) {
        viewModelScope.launch {
            val s = _searchState.value
            _searchState.update {
                it.copy(
                    isLoading = !append,
                    isLoadingMore = append,
                    error = null
                )
            }
            container.gameRepository.searchGames(
                query = s.query,
                genreId = s.selectedGenreId,
                platformId = s.selectedPlatformId,
                year = s.selectedYear,
                sort = s.sort,
                page = page,
                size = 20,
                recordSearch = recordSearch
            ).onSuccess { result ->
                _searchState.update { prev ->
                    prev.copy(
                        items = if (append) (prev.items + result.items).distinctBy { it.id } else result.items,
                        totalItems = result.totalItems,
                        page = result.page,
                        hasNext = result.hasNext,
                        isLoading = false,
                        isLoadingMore = false,
                        error = null
                    )
                }
                prefetchPricesFor(result.items.map { it.title }.take(8))
            }.onFailure { ex ->
                _searchState.update {
                    it.copy(
                        isLoading = false,
                        isLoadingMore = false,
                        error = formatError(
                            ex,
                            debugFallback = "Search failed",
                            releaseMessage = "Search is temporarily unavailable. Please try again."
                        )
                    )
                }
            }
        }
    }

    fun openGameDetail(gameId: Long) {
        priceRetryJob?.cancel()
        _selectedGameId.value = gameId
        loadDetail(gameId)
    }

    fun clearSelectedGame() {
        priceRetryJob?.cancel()
        _selectedGameId.value = null
    }

    fun retryDetail() {
        _selectedGameId.value?.let { loadDetail(it) }
    }

    fun retryPricing() {
        priceRetryJob?.cancel()
        val gameId = _selectedGameId.value ?: return
        val title = _detailState.value.detail?.title ?: return
        viewModelScope.launch {
            _detailState.update { it.copy(isPriceLoading = true, priceDiagnostic = null) }
            loadPricingFor(gameId, title, allowAutoRetry = true)
        }
    }

    private fun prefetchPricesFor(titles: List<String>) {
        // Card badges use Steam Official storesearch only (1 lightweight call, zero CheapShark quota)
        val freshTitles = titles.filter { title ->
            val key = title.lowercase(Locale.US)
            key.isNotBlank() && requestedPriceKeys.add(key)
        }
        if (freshTitles.isEmpty()) return
        viewModelScope.launch {
            val currency = settings.value.currency
            for (title in freshTitles) {
                if (_selectedGameId.value != null) break
                val key = title.lowercase(Locale.US)
                val price = container.steamPriceClient.fetchBestPriceForCard(title, currency)
                if (price != null) {
                    _priceMap.update { it + (key to price) }
                }
            }
        }
    }

    private fun loadDetail(gameId: Long) {
        viewModelScope.launch {
            _detailState.value = DetailUiState(isLoading = true, isPriceLoading = true)
            container.gameRepository.getGameDetail(gameId)
                .onSuccess { detail ->
                    _detailState.value = DetailUiState(
                        isLoading = false,
                        detail = detail,
                        isPriceLoading = true
                    )
                    // Prefetch a few similar games gently without tripping rate limits
                    prefetchPricesFor(detail.similarGames.map { it.title }.take(4))

                    // Load CheapShark details + official Steam regional price (with Steam storesearch fallback) + Room history
                    loadPricingFor(gameId, detail.title, allowAutoRetry = true)
                }
                .onFailure { ex ->
                    _detailState.value = DetailUiState(
                        isLoading = false,
                        isPriceLoading = false,
                        error = formatError(
                            ex,
                            debugFallback = "Could not load details",
                            releaseMessage = "Couldn't load game details right now. Please try again."
                        )
                    )
                }
        }
    }

    private suspend fun loadPricingFor(
        gameId: Long,
        title: String,
        allowAutoRetry: Boolean
    ) {
        val currency = settings.value.currency
        // 1. Steam Official FIRST: instant true regional price & Free-to-Play detection (zero CheapShark quota)
        val steamLookup = container.steamPriceClient.searchAndFetchRegionalPriceWithReason(
            title = title,
            option = currency
        )
        val steamAppId = steamLookup.appId
        val steamReg = steamLookup.price
        val usdRate = container.exchangeRateClient.getRateFor(currency).rateFromUsd
            .takeIf { it > 0.0 } ?: 1.0

        val steamPriceInfo: com.gamevault.core.model.GamePriceInfo? = if (steamAppId != null && steamReg != null) {
            val approxUsd = if (steamReg.isFree || steamReg.currencyCode == "USD") {
                steamReg.finalPrice
            } else {
                steamReg.finalPrice / usdRate
            }
            val approxRetailUsd = if (steamReg.isFree || steamReg.currencyCode == "USD") {
                steamReg.initialPrice
            } else {
                steamReg.initialPrice / usdRate
            }
            val history = if (!steamReg.isFree) {
                container.priceHistoryRepository.recordAndLoad(
                    gameId = gameId,
                    currentUsd = approxUsd,
                    cheapestEverUsd = null,
                    cheapestEverEpochSec = null
                )
            } else emptyList()

            com.gamevault.core.model.GamePriceInfo(
                cheapSharkGameId = "",
                title = title,
                steamAppId = steamAppId,
                currentBestPrice = approxUsd,
                retailPrice = approxRetailUsd,
                bestSavingsPercent = steamReg.discountPercent,
                cheapestEverPrice = null,
                cheapestEverDateEpochSec = null,
                deals = emptyList(),
                hasActiveDeals = false,
                steamRegionalPrice = steamReg,
                localHistory = history,
                isFreeToPlay = steamReg.isFree
            )
        } else null

        if (_selectedGameId.value != gameId) return

        // Show Steam price immediately before attempting optional CheapShark enrichment
        if (steamPriceInfo != null) {
            _detailState.update {
                it.copy(
                    priceInfo = steamPriceInfo,
                    priceDiagnostic = null,
                    isPriceRetryable = false,
                    isPriceLoading = false
                )
            }
            _priceMap.update { it + (title.lowercase(Locale.US) to steamPriceInfo) }
        }

        // Skip CheapShark for confirmed Free-to-Play games
        if (steamReg?.isFree == true) return

        // 2. Optional CheapShark enrichment (single on-demand call for All-Time Low & multi-store comparison)
        val csLookup = container.cheapSharkClient.fetchDetailedPricingWithReason(title)
        val csInfo = csLookup.info
        if (_selectedGameId.value != gameId) return

        if (csInfo != null) {
            val resolvedSteamAppId = steamAppId ?: csInfo.steamAppId
            val resolvedSteamReg = steamReg ?: csInfo.steamAppId?.let { appId ->
                container.steamPriceClient.fetchRegionalPrice(appId, currency)
            }
            val isFree = resolvedSteamReg?.isFree == true
            val steamUsd = resolvedSteamReg?.takeIf { !it.isFree }?.let { reg ->
                if (reg.currencyCode.equals("USD", ignoreCase = true)) reg.finalPrice
                else reg.finalPrice / usdRate
            }
            val effectiveCurrentUsd = if (steamUsd != null && steamUsd < csInfo.currentBestPrice) {
                steamUsd
            } else {
                csInfo.currentBestPrice
            }
            val history = if (!isFree) {
                container.priceHistoryRepository.recordAndLoad(
                    gameId = gameId,
                    currentUsd = effectiveCurrentUsd,
                    cheapestEverUsd = csInfo.cheapestEverPrice,
                    cheapestEverEpochSec = csInfo.cheapestEverDateEpochSec
                )
            } else emptyList()
            val merged = csInfo.copy(
                steamAppId = resolvedSteamAppId,
                steamRegionalPrice = resolvedSteamReg,
                localHistory = history,
                isFreeToPlay = isFree
            )
            _detailState.update {
                it.copy(
                    priceInfo = merged,
                    priceDiagnostic = null,
                    isPriceRetryable = false,
                    isPriceLoading = false
                )
            }
            _priceMap.update { it + (title.lowercase(Locale.US) to merged) }
            return
        }

        // Steam already succeeded — keep showing Steam cleanly without surfacing CheapShark errors
        if (steamPriceInfo != null) return

        // 3. Neither source had pricing: clean message when simply unlisted, detailed in DEBUG for real errors
        val cooldownMs = container.cheapSharkClient.remainingCooldownMs()
        val notFoundAnywhere = cooldownMs <= 0L &&
            (csLookup.diagnostic?.startsWith("Not listed") == true ||
                csLookup.diagnostic?.startsWith("CheapShark returned no") == true) &&
            (steamLookup.reason == "Not found on Steam" ||
                steamLookup.reason?.contains("no price listed") == true)

        val combinedDiagnostic = when {
            notFoundAnywhere -> "Unable to find prices for PC"
            BuildConfig.DEBUG -> {
                val primary = csLookup.diagnostic ?: "Unavailable on CheapShark"
                val steamPart = steamLookup.reason?.let { "Steam: $it." } ?: "Steam: no price found."
                if (cooldownMs > 0L && allowAutoRetry) {
                    val secs = ((cooldownMs + 999L) / 1000L).coerceAtLeast(1L)
                    "$primary (${secs}s cooldown). $steamPart Auto-retrying when cooldown ends."
                } else if (cooldownMs > 0L) {
                    val secs = ((cooldownMs + 999L) / 1000L).coerceAtLeast(1L)
                    "$primary (${secs}s cooldown). $steamPart"
                } else {
                    "$primary. $steamPart"
                }
            }
            cooldownMs > 0L && allowAutoRetry -> "Pricing is temporarily unavailable. Retrying shortly…"
            else -> "Unable to find prices for PC"
        }

        _detailState.update {
            it.copy(
                priceInfo = null,
                priceDiagnostic = combinedDiagnostic,
                isPriceRetryable = !notFoundAnywhere,
                isPriceLoading = false
            )
        }
        if (cooldownMs > 0L && allowAutoRetry) {
            priceRetryJob?.cancel()
            priceRetryJob = viewModelScope.launch {
                delay(cooldownMs + 500L)
                if (_selectedGameId.value == gameId && _detailState.value.detail?.title == title) {
                    _detailState.update { it.copy(isPriceLoading = true, priceDiagnostic = null) }
                    loadPricingFor(gameId, title, allowAutoRetry = false)
                }
            }
        }
    }

    fun toggleFavorite(game: GameSummary) {
        viewModelScope.launch {
            val isFav = favoriteIds.value.contains(game.id)
            container.libraryRepository.toggleFavorite(game, isFav)
        }
    }

    fun openListsSheet(game: GameSummary) {
        _sheetGame.value = game
    }

    fun closeListsSheet() {
        _sheetGame.value = null
    }

    fun toggleGameInCategory(game: GameSummary, categoryId: Long) {
        viewModelScope.launch {
            val existing = libraryGames.value.firstOrNull { it.game.id == game.id }
            val inCat = existing?.categoryIds?.contains(categoryId) == true
            container.libraryRepository.toggleGameInCategory(game, categoryId, inCat)
        }
    }

    fun createCategory(name: String, colorHex: String, iconKey: String) {
        viewModelScope.launch {
            container.libraryRepository.createCategory(name, colorHex, iconKey)
        }
    }

    fun updateCategory(id: Long, name: String, colorHex: String, iconKey: String) {
        viewModelScope.launch {
            container.libraryRepository.updateCategory(id, name, colorHex, iconKey)
        }
    }

    fun deleteCategory(id: Long) {
        viewModelScope.launch {
            container.libraryRepository.deleteCategory(id)
        }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { container.settingsRepository.setThemeMode(mode) }
    }

    fun setDynamicColor(enabled: Boolean) {
        viewModelScope.launch { container.settingsRepository.setDynamicColor(enabled) }
    }

    fun setCurrency(option: CurrencyOption) {
        viewModelScope.launch {
            container.settingsRepository.setCurrency(option)
            _currencyRate.value = container.exchangeRateClient.getRateFor(option)
            requestedPriceKeys.clear()
            // Refresh official Steam regional price for currently open game
            val currentGameId = _selectedGameId.value
            val currentTitle = _detailState.value.detail?.title
            val currentDetail = _detailState.value.priceInfo
            val appId = currentDetail?.steamAppId
            if (currentDetail != null && !appId.isNullOrBlank()) {
                val steamReg = container.steamPriceClient.fetchRegionalPrice(appId, option)
                _detailState.update { state ->
                    state.copy(
                        priceInfo = state.priceInfo?.copy(
                            steamRegionalPrice = steamReg,
                            isFreeToPlay = steamReg?.isFree == true
                        )
                    )
                }
            } else if (currentGameId != null && !currentTitle.isNullOrBlank()) {
                _detailState.update { it.copy(isPriceLoading = true, priceDiagnostic = null) }
                loadPricingFor(currentGameId, currentTitle, allowAutoRetry = true)
            }
        }
    }

    fun openCredentialEditor() {
        _showCredentialEditor.value = true
    }

    fun closeCredentialEditor() {
        _showCredentialEditor.value = false
    }

    fun saveTwitchCredentials(clientId: String, clientSecret: String) {
        viewModelScope.launch {
            container.credentialStore.saveCredentials(clientId, clientSecret)
            container.directClient.updateCredentials(clientId, clientSecret)
            _hasCredentials.value = container.credentialStore.hasCredentials()
            _hasStoredCredentials.value = container.credentialStore.hasStoredDeviceCredentials()
            _showCredentialEditor.value = false
            testBackendConnection()
            loadHome(isRefresh = true)
            loadFilters()
            executeSearch(page = 0, append = false, recordSearch = false)
        }
    }

    fun clearTwitchCredentials() {
        viewModelScope.launch {
            container.credentialStore.clearCredentials()
            val fallback = container.credentialStore.loadCredentials()
            container.directClient.updateCredentials(
                fallback?.clientId.orEmpty(),
                fallback?.clientSecret.orEmpty()
            )
            _hasCredentials.value = container.credentialStore.hasCredentials()
            _hasStoredCredentials.value = container.credentialStore.hasStoredDeviceCredentials()
            testBackendConnection()
        }
    }

    fun testBackendConnection() {
        viewModelScope.launch {
            _healthState.value = HealthCheckState(isChecking = true)
            container.gameRepository.getHealth()
                .onSuccess { h -> _healthState.value = HealthCheckState(isChecking = false, health = h) }
                .onFailure { ex ->
                    _healthState.value = HealthCheckState(
                        isChecking = false,
                        error = formatError(
                            ex,
                            debugFallback = "Connection failed",
                            releaseMessage = "Unable to connect right now. Check your internet connection and credentials."
                        )
                    )
                }
        }
    }

    private fun formatError(
        ex: Throwable?,
        debugFallback: String,
        releaseMessage: String
    ): String = if (BuildConfig.DEBUG) {
        ex?.localizedMessage?.takeIf { it.isNotBlank() } ?: debugFallback
    } else {
        releaseMessage
    }

    class Factory(private val container: AppContainer) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T = MainViewModel(container) as T
    }
}
