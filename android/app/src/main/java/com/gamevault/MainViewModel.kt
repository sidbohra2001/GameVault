package com.gamevault

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.gamevault.core.model.AppSettings
import com.gamevault.core.model.GameSummary
import com.gamevault.core.model.LibraryGame
import com.gamevault.core.model.SearchSort
import com.gamevault.core.model.ThemeMode
import com.gamevault.core.model.UserCategory
import com.gamevault.feature.detail.DetailUiState
import com.gamevault.feature.home.HomeUiState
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

    private val _searchState = MutableStateFlow(SearchUiState())
    val searchState: StateFlow<SearchUiState> = _searchState.asStateFlow()

    private val _detailState = MutableStateFlow(DetailUiState())
    val detailState: StateFlow<DetailUiState> = _detailState.asStateFlow()

    private val _selectedGameId = MutableStateFlow<Long?>(null)
    val selectedGameId: StateFlow<Long?> = _selectedGameId.asStateFlow()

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

    init {
        viewModelScope.launch {
            container.gameRepository.recentSearches.collect { terms ->
                _searchState.update { it.copy(recentSearches = terms) }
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
                }
                .onFailure { ex ->
                    _homeState.update {
                        it.copy(
                            isLoading = false,
                            isRefreshing = false,
                            error = ex.localizedMessage ?: "Backend unreachable"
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
            }.onFailure { ex ->
                _searchState.update {
                    it.copy(
                        isLoading = false,
                        isLoadingMore = false,
                        error = ex.localizedMessage ?: "Search failed"
                    )
                }
            }
        }
    }

    fun openGameDetail(gameId: Long) {
        _selectedGameId.value = gameId
        loadDetail(gameId)
    }

    fun clearSelectedGame() {
        _selectedGameId.value = null
    }

    fun retryDetail() {
        _selectedGameId.value?.let { loadDetail(it) }
    }

    private fun loadDetail(gameId: Long) {
        viewModelScope.launch {
            _detailState.value = DetailUiState(isLoading = true)
            container.gameRepository.getGameDetail(gameId)
                .onSuccess { detail ->
                    _detailState.value = DetailUiState(isLoading = false, detail = detail)
                }
                .onFailure { ex ->
                    _detailState.value = DetailUiState(
                        isLoading = false,
                        error = ex.localizedMessage ?: "Could not load details"
                    )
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
                        error = ex.localizedMessage ?: "Connection failed"
                    )
                }
        }
    }

    class Factory(private val container: AppContainer) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T = MainViewModel(container) as T
    }
}
