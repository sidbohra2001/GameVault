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
import com.gamevault.core.database.PriceHistoryDao
import com.gamevault.core.database.PriceHistoryEntity
import com.gamevault.core.database.RecentSearchEntity
import com.gamevault.core.database.UserCategoryEntity
import com.gamevault.core.model.AppSettings
import com.gamevault.core.model.BackendHealth
import com.gamevault.core.model.CurrencyOption
import com.gamevault.core.model.DiscoverFeed
import com.gamevault.core.model.DiscoverSection
import com.gamevault.core.model.FilterOptions
import com.gamevault.core.model.GameDetail
import com.gamevault.core.model.GameSummary
import com.gamevault.core.model.LibraryGame
import com.gamevault.core.model.PagedResult
import com.gamevault.core.model.PriceHistoryPoint
import com.gamevault.core.model.SearchSort
import com.gamevault.core.model.ThemeMode
import com.gamevault.core.model.UserCategory
import com.gamevault.core.network.DirectIgdbClient
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

private val Context.settingsDataStore by preferencesDataStore(name = "gamevault_settings")

class SettingsRepository(
    private val context: Context
) {
    private val keyTheme = stringPreferencesKey("theme_mode")
    private val keyDynamic = booleanPreferencesKey("dynamic_color")
    private val keyCurrency = stringPreferencesKey("currency_option")

    val settings: Flow<AppSettings> = context.settingsDataStore.data.map { prefs ->
        val mode = prefs[keyTheme]?.let { raw ->
            runCatching { ThemeMode.valueOf(raw) }.getOrNull()
        } ?: ThemeMode.LIGHT
        val currency = prefs[keyCurrency]?.let { raw ->
            runCatching { CurrencyOption.valueOf(raw) }.getOrNull()
        } ?: CurrencyOption.AUTO
        AppSettings(
            themeMode = mode,
            dynamicColor = prefs[keyDynamic] ?: false,
            currency = currency
        )
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.settingsDataStore.edit { it[keyTheme] = mode.name }
    }

    suspend fun setDynamicColor(enabled: Boolean) {
        context.settingsDataStore.edit { it[keyDynamic] = enabled }
    }

    suspend fun setCurrency(option: CurrencyOption) {
        context.settingsDataStore.edit { it[keyCurrency] = option.name }
    }
}

class GameRepository(
    private val directClient: DirectIgdbClient,
    private val cacheDao: CacheDao,
    private val libraryDao: LibraryDao
) {
    private val gson = Gson()
    @Volatile
    private var cachedFilters: FilterOptions? = null

    val recentSearches: Flow<List<String>> = cacheDao.observeRecentSearches()

    suspend fun getHealth(): Result<BackendHealth> = withContext(Dispatchers.IO) {
        runCatching { directClient.health() }
    }

    suspend fun getCachedDiscover(): DiscoverFeed? = withContext(Dispatchers.IO) {
        val cached = cacheDao.getDiscoverCache() ?: return@withContext null
        runCatching {
            gson.fromJson(cached.payloadJson, DiscoverFeed::class.java)?.copy(isFromCache = true)
        }.getOrNull()
    }

    suspend fun fetchDiscover(): Result<DiscoverFeed> = withContext(Dispatchers.IO) {
        runCatching {
            val feed = directClient.discover()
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

    suspend fun fetchDiscoverSection(
        section: DiscoverSection,
        page: Int = 0,
        size: Int = 20
    ): Result<PagedResult<GameSummary>> = withContext(Dispatchers.IO) {
        runCatching {
            val res = directClient.discoverSection(section, page, size)
            if (res.items.isNotEmpty()) {
                libraryDao.upsertGames(res.items.map { it.toEntity(gson) })
            }
            res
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
            directClient.search(
                query = trimmed.ifEmpty { null },
                genreId = genreId,
                platformId = platformId,
                year = year,
                sort = sort,
                page = page,
                size = size
            )
        }
    }

    suspend fun getGameDetail(id: Long): Result<GameDetail> = withContext(Dispatchers.IO) {
        runCatching {
            val detail = directClient.detail(id)
            libraryDao.upsertGame(detail.toSummary().toEntity(gson))
            detail
        }
    }

    suspend fun getRecommendedGames(
        genreIds: List<Long>,
        excludeIds: Set<Long> = emptySet(),
        limit: Int = 30
    ): Result<List<GameSummary>> = withContext(Dispatchers.IO) {
        runCatching {
            val items = directClient.recommendedGames(genreIds, excludeIds, limit)
            if (items.isNotEmpty()) {
                libraryDao.upsertGames(items.map { it.toEntity(gson) })
            }
            items
        }
    }

    suspend fun getFilters(forceRefresh: Boolean = false): Result<FilterOptions> = withContext(Dispatchers.IO) {
        if (!forceRefresh) {
            cachedFilters?.let { return@withContext Result.success(it) }
        }
        runCatching {
            directClient.filters().also { cachedFilters = it }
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

class PriceHistoryRepository(
    private val dao: PriceHistoryDao
) {
    companion object {
        private const val PRICE_EPSILON = 0.01

        /** Local calendar day key (e.g. 20261226) used to bucket snapshots to one minimum price per day. */
        fun dayKeyFor(epochMs: Long, timeZone: java.util.TimeZone = java.util.TimeZone.getDefault()): Int {
            val cal = java.util.Calendar.getInstance(timeZone).apply { timeInMillis = epochMs }
            return cal.get(java.util.Calendar.YEAR) * 10_000 +
                (cal.get(java.util.Calendar.MONTH) + 1) * 100 +
                cal.get(java.util.Calendar.DAY_OF_MONTH)
        }

        /**
         * Collapses raw `live_snapshot` entries into at most one minimum-price entry per calendar day,
         * and drops consecutive days whose minimum price did not change since the previous recorded day.
         */
        fun collapseSnapshotsToDailyMinChanges(
            snapshots: List<PriceHistoryPoint>,
            timeZone: java.util.TimeZone = java.util.TimeZone.getDefault()
        ): List<PriceHistoryPoint> {
            val perDayMin = snapshots
                .sortedBy { it.recordedAtMs }
                .groupBy { dayKeyFor(it.recordedAtMs, timeZone) }
                .toSortedMap()
                .values
                .map { dayEntries -> dayEntries.minBy { it.priceUsd } }

            val result = mutableListOf<PriceHistoryPoint>()
            for (entry in perDayMin) {
                val prev = result.lastOrNull()
                if (prev == null || kotlin.math.abs(prev.priceUsd - entry.priceUsd) > PRICE_EPSILON) {
                    result.add(entry)
                }
            }
            return result
        }
    }

    suspend fun recordAndLoad(
        gameId: Long,
        currentUsd: Double,
        cheapestEverUsd: Double?,
        cheapestEverEpochSec: Long?,
        nowMs: Long = System.currentTimeMillis(),
        timeZone: java.util.TimeZone = java.util.TimeZone.getDefault()
    ): List<PriceHistoryPoint> = withContext(Dispatchers.IO) {
        val existing = dao.getForGame(gameId)

        // Seed the verified all-time low point once if available
        if (cheapestEverUsd != null && cheapestEverEpochSec != null && cheapestEverEpochSec > 0L) {
            val lowMs = cheapestEverEpochSec * 1000L
            val hasLow = existing.any { it.source == "cheapshark_low" }
            if (!hasLow) {
                dao.insert(
                    PriceHistoryEntity(
                        gameId = gameId,
                        priceUsd = cheapestEverUsd,
                        recordedAtMs = lowMs,
                        source = "cheapshark_low"
                    )
                )
            }
        }

        // Collapse any existing duplicate same-day live_snapshot rows and apply daily-min / changed-since-last-day rule
        val allSnapshots = existing.filter { it.source == "live_snapshot" }.sortedBy { it.recordedAtMs }
        val idsToDelete = mutableListOf<Long>()
        val keptByDay = sortedMapOf<Int, PriceHistoryEntity>()

        for ((dayKey, dayRows) in allSnapshots.groupBy { dayKeyFor(it.recordedAtMs, timeZone) }.toSortedMap()) {
            val minRow = dayRows.minBy { it.priceUsd }
            keptByDay[dayKey] = minRow
            dayRows.filter { it.id != minRow.id }.forEach { idsToDelete.add(it.id) }
        }

        // Drop consecutive days whose minimum price equals the previous recorded day (skip today until updated below)
        val todayKey = dayKeyFor(nowMs, timeZone)
        val prevDaysKept = mutableListOf<PriceHistoryEntity>()
        for ((dayKey, row) in keptByDay) {
            if (dayKey == todayKey) continue
            val prev = prevDaysKept.lastOrNull()
            if (prev == null || kotlin.math.abs(prev.priceUsd - row.priceUsd) > PRICE_EPSILON) {
                prevDaysKept.add(row)
            } else {
                idsToDelete.add(row.id)
            }
        }

        if (currentUsd >= 0.0) {
            val todayRow = keptByDay[todayKey]
            val prevDayRow = prevDaysKept.lastOrNull()
            val candidateMin = if (todayRow != null) minOf(todayRow.priceUsd, currentUsd) else currentUsd
            val changedFromPrevDay = prevDayRow == null ||
                kotlin.math.abs(prevDayRow.priceUsd - candidateMin) > PRICE_EPSILON

            when {
                todayRow != null && !changedFromPrevDay -> {
                    // Today's minimum ended up matching the previous recorded day -> remove redundant point
                    idsToDelete.add(todayRow.id)
                }
                todayRow != null -> {
                    if (kotlin.math.abs(candidateMin - todayRow.priceUsd) > PRICE_EPSILON) {
                        dao.update(todayRow.copy(priceUsd = candidateMin, recordedAtMs = nowMs))
                    }
                }
                changedFromPrevDay -> {
                    dao.insert(
                        PriceHistoryEntity(
                            gameId = gameId,
                            priceUsd = candidateMin,
                            recordedAtMs = nowMs,
                            source = "live_snapshot"
                        )
                    )
                }
            }
        }

        if (idsToDelete.isNotEmpty()) {
            dao.deleteByIds(idsToDelete)
        }

        val reloaded = dao.getForGame(gameId)
        val lows = reloaded
            .filter { it.source == "cheapshark_low" }
            .map { PriceHistoryPoint(it.priceUsd, it.recordedAtMs, it.source) }
        val dailySnapshots = collapseSnapshotsToDailyMinChanges(
            reloaded
                .filter { it.source == "live_snapshot" }
                .map { PriceHistoryPoint(it.priceUsd, it.recordedAtMs, it.source) },
            timeZone
        )
        (lows + dailySnapshots).sortedBy { it.recordedAtMs }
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
