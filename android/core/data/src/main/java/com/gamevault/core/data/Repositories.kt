package com.gamevault.core.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.gamevault.core.database.CacheDao
import com.gamevault.core.database.DiscoverCacheEntity
import com.gamevault.core.database.FavoriteEntity
import com.gamevault.core.database.GameCacheEntity
import com.gamevault.core.database.GameCategoryCrossRef
import com.gamevault.core.database.LibraryDao
import com.gamevault.core.database.RecentSearchEntity
import com.gamevault.core.database.UserCategoryEntity
import com.gamevault.core.model.AppSettings
import com.gamevault.core.model.BackendHealth
import com.gamevault.core.model.ConnectionMode
import com.gamevault.core.model.DiscoverFeed
import com.gamevault.core.model.FilterOptions
import com.gamevault.core.model.GameDetail
import com.gamevault.core.model.GameSummary
import com.gamevault.core.model.LibraryGame
import com.gamevault.core.model.PagedResult
import com.gamevault.core.model.SearchSort
import com.gamevault.core.model.ThemeMode
import com.gamevault.core.model.UserCategory
import com.gamevault.core.network.DirectIgdbClient
import com.gamevault.core.network.DynamicBaseUrlInterceptor
import com.gamevault.core.network.GameVaultApi
import com.gamevault.core.network.toDomain
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

private val Context.settingsDataStore by preferencesDataStore(name = "gamevault_settings")

class SettingsRepository(
    private val context: Context,
    private val baseUrlInterceptor: DynamicBaseUrlInterceptor
) {
    private val keyTheme = stringPreferencesKey("theme_mode")
    private val keyDynamic = booleanPreferencesKey("dynamic_color")
    private val keyConnMode = stringPreferencesKey("connection_mode")
    private val keyBaseUrl = stringPreferencesKey("backend_base_url")

    @Volatile
    private var currentConnectionMode: ConnectionMode = ConnectionMode.STANDALONE

    fun activeConnectionMode(): ConnectionMode = currentConnectionMode

    val settings: Flow<AppSettings> = context.settingsDataStore.data.map { prefs ->
        val mode = prefs[keyTheme]?.let { raw ->
            runCatching { ThemeMode.valueOf(raw) }.getOrNull()
        } ?: ThemeMode.LIGHT
        val connMode = prefs[keyConnMode]?.let { raw ->
            runCatching { ConnectionMode.valueOf(raw) }.getOrNull()
        } ?: ConnectionMode.STANDALONE
        currentConnectionMode = connMode
        val url = prefs[keyBaseUrl]?.ifBlank { AppSettings.DEFAULT_BACKEND_URL }
            ?: AppSettings.DEFAULT_BACKEND_URL
        baseUrlInterceptor.setBaseUrl(url)
        AppSettings(
            themeMode = mode,
            dynamicColor = prefs[keyDynamic] ?: false,
            connectionMode = connMode,
            backendBaseUrl = url
        )
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.settingsDataStore.edit { it[keyTheme] = mode.name }
    }

    suspend fun setDynamicColor(enabled: Boolean) {
        context.settingsDataStore.edit { it[keyDynamic] = enabled }
    }

    suspend fun setConnectionMode(mode: ConnectionMode) {
        currentConnectionMode = mode
        context.settingsDataStore.edit { it[keyConnMode] = mode.name }
    }

    suspend fun setBackendBaseUrl(rawUrl: String) {
        val normalized = DynamicBaseUrlInterceptor.normalizeBaseUrl(rawUrl)
        baseUrlInterceptor.setBaseUrl(normalized)
        context.settingsDataStore.edit { it[keyBaseUrl] = normalized }
    }
}

class GameRepository(
    private val api: GameVaultApi,
    private val directClient: DirectIgdbClient,
    private val connectionModeProvider: () -> ConnectionMode,
    private val cacheDao: CacheDao,
    private val libraryDao: LibraryDao
) {
    private val gson = Gson()
    @Volatile
    private var cachedFilters: FilterOptions? = null
    @Volatile
    private var cachedFiltersMode: ConnectionMode? = null

    val recentSearches: Flow<List<String>> = cacheDao.observeRecentSearches()

    private val isStandalone: Boolean
        get() = connectionModeProvider() == ConnectionMode.STANDALONE

    suspend fun getHealth(): Result<BackendHealth> = withContext(Dispatchers.IO) {
        runCatching {
            if (isStandalone) directClient.health() else api.health().toDomain()
        }
    }

    suspend fun getCachedDiscover(): DiscoverFeed? = withContext(Dispatchers.IO) {
        val cached = cacheDao.getDiscoverCache() ?: return@withContext null
        runCatching {
            gson.fromJson(cached.payloadJson, DiscoverFeed::class.java)?.copy(isFromCache = true)
        }.getOrNull()
    }

    suspend fun fetchDiscover(): Result<DiscoverFeed> = withContext(Dispatchers.IO) {
        runCatching {
            val feed = if (isStandalone) directClient.discover() else api.discover().toDomain()
            cacheDao.saveDiscoverCache(
                DiscoverCacheEntity(
                    id = 1,
                    payloadJson = gson.toJson(feed),
                    cachedAt = System.currentTimeMillis()
                )
            )
            val uniqueGames = (feed.trending + feed.topRated + feed.upcoming + feed.recentlyReleased)
                .distinctBy { it.id }
            libraryDao.upsertGames(uniqueGames.map { it.toEntity(gson) })
            feed
        }
    }

    suspend fun searchGames(
        query: String,
        genreId: Long? = null,
        platformId: Long? = null,
        year: Int? = null,
        sort: SearchSort = SearchSort.POPULAR,
        page: Int = 0,
        size: Int = 20,
        recordSearch: Boolean = true
    ): Result<PagedResult<GameSummary>> = withContext(Dispatchers.IO) {
        runCatching {
            val trimmed = query.trim()
            if (recordSearch && trimmed.length >= 2 && page == 0) {
                cacheDao.insertRecentSearch(RecentSearchEntity(trimmed, System.currentTimeMillis()))
            }
            if (isStandalone) {
                directClient.search(
                    query = trimmed.ifEmpty { null },
                    genreId = genreId,
                    platformId = platformId,
                    year = year,
                    sort = sort,
                    page = page,
                    size = size
                )
            } else {
                api.search(
                    query = trimmed.ifEmpty { null },
                    genreId = genreId,
                    platformId = platformId,
                    year = year,
                    sort = sort.apiValue,
                    page = page,
                    size = size
                ).toDomain()
            }
        }
    }

    suspend fun getGameDetail(id: Long): Result<GameDetail> = withContext(Dispatchers.IO) {
        runCatching {
            val detail = if (isStandalone) directClient.detail(id) else api.detail(id).toDomain()
            libraryDao.upsertGame(detail.toSummary().toEntity(gson))
            detail
        }
    }

    suspend fun getFilters(forceRefresh: Boolean = false): Result<FilterOptions> = withContext(Dispatchers.IO) {
        val activeMode = connectionModeProvider()
        if (!forceRefresh && cachedFiltersMode == activeMode) {
            cachedFilters?.let { return@withContext Result.success(it) }
        }
        runCatching {
            val opts = if (isStandalone) directClient.filters() else api.filters().toDomain()
            cachedFilters = opts
            cachedFiltersMode = activeMode
            opts
        }
    }

    suspend fun deleteRecentSearch(query: String) = withContext(Dispatchers.IO) {
        cacheDao.deleteRecentSearch(query)
    }

    suspend fun clearRecentSearches() = withContext(Dispatchers.IO) {
        cacheDao.clearRecentSearches()
    }
}

class LibraryRepository(
    private val libraryDao: LibraryDao
) {
    private val gson = Gson()

    val favoriteIds: Flow<Set<Long>> = libraryDao.observeFavoriteIds().map { it.toSet() }

    val categories: Flow<List<UserCategory>> = libraryDao.observeCategoriesWithCount().map { rows ->
        rows.map {
            UserCategory(
                id = it.id,
                name = it.name,
                colorHex = it.colorHex,
                iconKey = it.iconKey,
                gameCount = it.gameCount,
                sortOrder = it.sortOrder
            )
        }
    }

    val libraryGames: Flow<List<LibraryGame>> = combine(
        libraryDao.observeAllCachedGames(),
        libraryDao.observeFavorites(),
        libraryDao.observeAllCrossRefs()
    ) { cachedGames, favorites, crossRefs ->
        val favMap = favorites.associateBy { it.gameId }
        val refMap = crossRefs.groupBy({ it.gameId }, { it.categoryId })
        val refTimes = crossRefs.groupBy { it.gameId }
            .mapValues { (_, refs) -> refs.maxOfOrNull { it.addedAt } ?: 0L }

        cachedGames.mapNotNull { entity ->
            val isFav = favMap.containsKey(entity.gameId)
            val catIds = refMap[entity.gameId].orEmpty().toSet()
            if (!isFav && catIds.isEmpty()) {
                null
            } else {
                val savedAt = maxOf(favMap[entity.gameId]?.addedAt ?: 0L, refTimes[entity.gameId] ?: 0L)
                LibraryGame(
                    game = entity.toDomain(gson),
                    isFavorite = isFav,
                    categoryIds = catIds,
                    savedAt = savedAt
                )
            }
        }.sortedByDescending { it.savedAt }
    }

    fun observeCategoryIdsForGame(gameId: Long): Flow<Set<Long>> =
        libraryDao.observeCategoryIdsForGame(gameId).map { it.toSet() }

    suspend fun toggleFavorite(game: GameSummary, currentlyFavorite: Boolean): Boolean = withContext(Dispatchers.IO) {
        libraryDao.upsertGame(game.toEntity(gson))
        if (currentlyFavorite) {
            libraryDao.deleteFavorite(game.id)
            false
        } else {
            libraryDao.insertFavorite(FavoriteEntity(game.id, System.currentTimeMillis()))
            true
        }
    }

    suspend fun toggleGameInCategory(game: GameSummary, categoryId: Long, currentlyInCategory: Boolean): Boolean =
        withContext(Dispatchers.IO) {
            libraryDao.upsertGame(game.toEntity(gson))
            if (currentlyInCategory) {
                libraryDao.removeGameFromCategory(game.id, categoryId)
                false
            } else {
                libraryDao.addGameToCategory(
                    GameCategoryCrossRef(game.id, categoryId, System.currentTimeMillis())
                )
                true
            }
        }

    suspend fun createCategory(name: String, colorHex: String, iconKey: String): Result<Long> =
        withContext(Dispatchers.IO) {
            val clean = name.trim()
            if (clean.isEmpty()) {
                return@withContext Result.failure(IllegalArgumentException("Category name cannot be empty"))
            }
            runCatching {
                libraryDao.insertCategory(
                    UserCategoryEntity(
                        name = clean,
                        colorHex = colorHex,
                        iconKey = iconKey,
                        sortOrder = 100,
                        createdAt = System.currentTimeMillis()
                    )
                )
            }
        }

    suspend fun updateCategory(id: Long, name: String, colorHex: String, iconKey: String): Result<Unit> =
        withContext(Dispatchers.IO) {
            val clean = name.trim()
            if (clean.isEmpty()) {
                return@withContext Result.failure(IllegalArgumentException("Category name cannot be empty"))
            }
            runCatching {
                val existing = libraryDao.getCategory(id)
                    ?: throw IllegalArgumentException("Category not found")
                libraryDao.updateCategory(existing.copy(name = clean, colorHex = colorHex, iconKey = iconKey))
            }
        }

    suspend fun deleteCategory(id: Long) = withContext(Dispatchers.IO) {
        libraryDao.deleteCategory(id)
    }
}

private val stringListType = object : TypeToken<List<String>>() {}.type

private fun GameSummary.toEntity(gson: Gson): GameCacheEntity = GameCacheEntity(
    gameId = id,
    title = title,
    coverUrl = coverUrl,
    rating = rating,
    aggregatedRating = aggregatedRating,
    releaseDate = releaseDate,
    releaseYear = releaseYear,
    genresJson = gson.toJson(genres),
    platformsJson = gson.toJson(platforms),
    summary = summary,
    cachedAt = System.currentTimeMillis()
)

private fun GameCacheEntity.toDomain(gson: Gson): GameSummary = GameSummary(
    id = gameId,
    title = title,
    coverUrl = coverUrl,
    rating = rating,
    aggregatedRating = aggregatedRating,
    releaseDate = releaseDate,
    releaseYear = releaseYear,
    genres = runCatching<List<String>> { gson.fromJson(genresJson, stringListType) }.getOrDefault(emptyList()),
    platforms = runCatching<List<String>> { gson.fromJson(platformsJson, stringListType) }.getOrDefault(emptyList()),
    summary = summary
)
