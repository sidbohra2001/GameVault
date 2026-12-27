package com.gamevault.core.network

import com.gamevault.core.model.BackendHealth
import com.gamevault.core.model.DiscoverFeed
import com.gamevault.core.model.DiscoverSection
import com.gamevault.core.model.FilterOption
import com.gamevault.core.model.FilterOptions
import com.gamevault.core.model.GameDetail
import com.gamevault.core.model.GameSummary
import com.gamevault.core.model.PagedResult
import com.gamevault.core.model.SearchSort
import com.gamevault.core.model.Trailer
import com.google.gson.JsonArray
import com.google.gson.JsonElement
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

/**
 * On-device IGDB v4 client for personal/standalone installs (zero external server required).
 * Handles Twitch OAuth2 client_credentials token caching/refresh, <=4 req/s rate limiting,
 * Apicalypse query building, short-TTL in-memory caching, and offline mock fallback.
 *
 * NOTE: Never logs or exposes Client-Secret or Bearer tokens.
 */
class DirectIgdbClient(
    initialClientId: String,
    initialClientSecret: String,
    private val okHttp: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()
) {
    private data class CacheEntry<T>(val value: T, val expiresAtMs: Long)

    @Volatile
    private var clientId: String = initialClientId.trim()
    @Volatile
    private var clientSecret: String = initialClientSecret.trim()

    private val apiBase = "https://api.igdb.com/v4"
    private val tokenUrl = "https://id.twitch.tv/oauth2/token"
    private val plainMedia = "text/plain; charset=utf-8".toMediaType()
    private val emptyBody = ByteArray(0).toRequestBody(null)
    private val dateFmt = DateTimeFormatter.ISO_LOCAL_DATE

    private val tokenMutex = Mutex()
    private val rateMutex = Mutex()
    private var cachedToken: String = ""
    private var tokenExpiresAtMs: Long = 0L
    private var lastRequestMs: Long = 0L

    private val discoverCache = ConcurrentHashMap<String, CacheEntry<DiscoverFeed>>()
    private val searchCache = ConcurrentHashMap<String, CacheEntry<PagedResult<GameSummary>>>()
    private val detailCache = ConcurrentHashMap<Long, CacheEntry<GameDetail>>()
    private val filterCache = ConcurrentHashMap<String, CacheEntry<FilterOptions>>()
    private val recommendationCache = ConcurrentHashMap<String, CacheEntry<List<GameSummary>>>()

    val isLiveConfigured: Boolean
        get() = clientId.isNotBlank() && clientSecret.isNotBlank()

    fun updateCredentials(newClientId: String, newClientSecret: String) {
        clientId = newClientId.trim()
        clientSecret = newClientSecret.trim()
        cachedToken = ""
        tokenExpiresAtMs = 0L
        discoverCache.clear()
        searchCache.clear()
        detailCache.clear()
        filterCache.clear()
        recommendationCache.clear()
    }

    fun clearCredentials() {
        updateCredentials("", "")
    }

    fun activeMode(): String = if (isLiveConfigured) "LIVE" else "MOCK"

    suspend fun health(): BackendHealth = withContext(Dispatchers.IO) {
        val counts = mapOf(
            "metaFilters" to filterCache.size.toLong(),
            "gameDetails" to detailCache.size.toLong(),
            "discoverFeed" to discoverCache.size.toLong(),
            "gameSearch" to searchCache.size.toLong()
        )
        if (!isLiveConfigured) {
            return@withContext BackendHealth(
                status = "ok",
                mode = "MOCK",
                authSource = "standalone_no_credentials",
                liveConfigured = false,
                cacheEntries = counts
            )
        }
        // Validate token acquisition without returning token value
        getOrFetchToken()
        BackendHealth(
            status = "ok",
            mode = "LIVE",
            authSource = "standalone_twitch_oauth2",
            liveConfigured = true,
            cacheEntries = counts
        )
    }

    suspend fun discover(): DiscoverFeed = withContext(Dispatchers.IO) {
        val key = activeMode()
        getCached(discoverCache, key)?.let { return@withContext it }
        val result = if (!isLiveConfigured) {
            InAppMockCatalog.discover()
        } else {
            val trending = queryGames(buildTrending(12))
            val topRated = queryGames(buildTopRated(12))
            val upcoming = queryGames(buildUpcoming(12))
            val recent = queryGames(buildRecent(12))
            DiscoverFeed("LIVE", trending, topRated, upcoming, recent)
        }
        putCached(discoverCache, key, result, ttlMs = 30L * 60_000L)
        result
    }

    suspend fun discoverSection(
        section: DiscoverSection,
        page: Int,
        size: Int
    ): PagedResult<GameSummary> = withContext(Dispatchers.IO) {
        val safePage = page.coerceAtLeast(0)
        val safeSize = size.coerceIn(1, 50)
        val offset = safePage * safeSize
        val key = "sec|${section.name}|$safePage|$safeSize|${activeMode()}"
        getCached(searchCache, key)?.let { return@withContext it }

        val result = if (!isLiveConfigured) {
            InAppMockCatalog.discoverSection(section, safePage, safeSize)
        } else {
            val query = when (section) {
                DiscoverSection.TRENDING -> buildTrending(safeSize, offset)
                DiscoverSection.TOP_RATED -> buildTopRated(safeSize, offset)
                DiscoverSection.UPCOMING -> buildUpcoming(safeSize, offset)
                DiscoverSection.RECENT -> buildRecent(safeSize, offset)
            }
            val items = queryGames(query)
            val hasNext = items.size >= safeSize
            PagedResult(items, safePage, safeSize, offset + items.size + if (hasNext) 1 else 0, hasNext)
        }
        putCached(searchCache, key, result, ttlMs = 15L * 60_000L)
        result
    }

    suspend fun recommendedGames(
        genreIds: List<Long>,
        excludeIds: Set<Long> = emptySet(),
        limit: Int = 40
    ): List<GameSummary> = withContext(Dispatchers.IO) {
        val safeGenreIds = genreIds.filter { it > 0 }.distinct().sorted().take(4)
        val safeLimit = limit.coerceIn(1, 50)
        val excludeKey = excludeIds.sorted().take(40).hashCode()
        val key = "rec_v2|${safeGenreIds.joinToString(",")}|$excludeKey|$safeLimit|${activeMode()}"
        getCached(recommendationCache, key)?.let { return@withContext it }

        val result = if (!isLiveConfigured) {
            InAppMockCatalog.recommended(safeGenreIds, excludeIds, safeLimit)
        } else {
            queryGames(buildRecommended(safeGenreIds, excludeIds, safeLimit))
        }
        putCached(recommendationCache, key, result, ttlMs = 30L * 60_000L)
        result
    }

    suspend fun search(
        query: String?,
        genreId: Long?,
        platformId: Long?,
        year: Int?,
        sort: SearchSort,
        page: Int,
        size: Int
    ): PagedResult<GameSummary> = withContext(Dispatchers.IO) {
        val safePage = page.coerceAtLeast(0)
        val safeSize = size.coerceIn(1, 50)
        val key = "${query.orEmpty().trim().lowercase()}|$genreId|$platformId|$year|${sort.apiValue}|$safePage|$safeSize|${activeMode()}"
        getCached(searchCache, key)?.let { return@withContext it }

        val result = if (!isLiveConfigured) {
            InAppMockCatalog.search(query, genreId, platformId, year, sort, safePage, safeSize)
        } else {
            val items = queryGames(buildSearch(query, genreId, platformId, year, sort, safePage, safeSize))
            val hasNext = items.size >= safeSize
            PagedResult(items, safePage, safeSize, safePage * safeSize + items.size + if (hasNext) 1 else 0, hasNext)
        }
        putCached(searchCache, key, result, ttlMs = 10L * 60_000L)
        result
    }

    suspend fun detail(id: Long): GameDetail = withContext(Dispatchers.IO) {
        getCached(detailCache, id)?.let { return@withContext it }
        val result = if (!isLiveConfigured) {
            InAppMockCatalog.detail(id) ?: throw IllegalArgumentException("Game not found")
        } else {
            val arr = postIgdb("/games", buildDetailById(id))
            if (arr.isEmpty) throw IllegalArgumentException("Game not found")
            mapDetail(arr[0].asJsonObject)
        }
        putCached(detailCache, id, result, ttlMs = 60L * 60_000L)
        result
    }

    suspend fun filters(): FilterOptions = withContext(Dispatchers.IO) {
        val key = activeMode()
        getCached(filterCache, key)?.let { return@withContext it }
        val result = if (!isLiveConfigured) {
            InAppMockCatalog.filters()
        } else {
            val genres = mapFilters(postIgdb("/genres", "fields id,name,slug; sort name asc; limit 50;"))
            val platforms = mapFilters(
                postIgdb("/platforms", "fields id,name,slug,abbreviation; where category = (1,4,5,6); sort name asc; limit 50;")
            )
            FilterOptions(genres, platforms)
        }
        putCached(filterCache, key, result, ttlMs = 24L * 60L * 60_000L)
        result
    }

    private suspend fun queryGames(body: String): List<GameSummary> {
        val arr = postIgdb("/games", body)
        return mapSummaryList(arr)
    }

    private suspend fun postIgdb(path: String, apicalypseBody: String, allowRetry: Boolean = true): JsonArray {
        awaitRateSlot()
        val token = getOrFetchToken()
        val req = Request.Builder()
            .url(apiBase + path)
            .header("Client-ID", clientId.trim())
            .header("Authorization", "Bearer $token")
            .header("Accept", "application/json")
            .post(apicalypseBody.toRequestBody(plainMedia))
            .build()

        okHttp.newCall(req).execute().use { resp ->
            if (resp.code == 401 && allowRetry) {
                tokenMutex.withLock {
                    cachedToken = ""
                    tokenExpiresAtMs = 0L
                }
                return postIgdb(path, apicalypseBody, allowRetry = false)
            }
            if (!resp.isSuccessful) {
                throw IllegalStateException("IGDB request failed (HTTP ${resp.code})")
            }
            val raw = resp.body?.string().orEmpty()
            val parsed = JsonParser.parseString(raw)
            return if (parsed.isJsonArray) parsed.asJsonArray else JsonArray()
        }
    }

    private suspend fun getOrFetchToken(): String {
        val now = System.currentTimeMillis()
        if (cachedToken.isNotEmpty() && now < tokenExpiresAtMs) {
            return cachedToken
        }
        return tokenMutex.withLock {
            if (cachedToken.isNotEmpty() && System.currentTimeMillis() < tokenExpiresAtMs) {
                return@withLock cachedToken
            }
            val url = tokenUrl.toHttpUrl().newBuilder()
                .addQueryParameter("client_id", clientId.trim())
                .addQueryParameter("client_secret", clientSecret.trim())
                .addQueryParameter("grant_type", "client_credentials")
                .build()
            val req = Request.Builder().url(url).post(emptyBody).build()
            okHttp.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    throw IllegalStateException("Twitch OAuth2 failed (HTTP ${resp.code})")
                }
                val json = JsonParser.parseString(resp.body?.string().orEmpty()).asJsonObject
                val accessToken = json.optString("access_token")
                if (accessToken.isBlank()) {
                    throw IllegalStateException("Twitch OAuth2 returned an empty token")
                }
                val expiresInSec = json.optLong("expires_in") ?: 3600L
                val ttlMs = ((expiresInSec - 300L).coerceAtLeast(60L)) * 1000L
                cachedToken = accessToken
                tokenExpiresAtMs = System.currentTimeMillis() + ttlMs
                cachedToken
            }
        }
    }

    private suspend fun awaitRateSlot() {
        val minIntervalMs = 260L // Slightly under IGDB's 4 req/sec limit
        rateMutex.withLock {
            val now = System.currentTimeMillis()
            val wait = (lastRequestMs + minIntervalMs) - now
            if (wait > 0) delay(wait)
            lastRequestMs = System.currentTimeMillis()
        }
    }

    private fun mapSummaryList(arr: JsonArray): List<GameSummary> =
        arr.mapNotNull { el ->
            if (!el.isJsonObject) return@mapNotNull null
            val obj = el.asJsonObject
            if (!obj.has("id") || !obj.has("name")) return@mapNotNull null
            mapSummary(obj)
        }

    private fun mapSummary(o: JsonObject): GameSummary {
        val coverId = o.optObject("cover")?.optString("image_id").orEmpty()
        val (date, year) = parseRelease(o.optLong("first_release_date"))
        return GameSummary(
            id = o.optLong("id") ?: 0L,
            title = o.optString("name").ifBlank { "Untitled" },
            coverUrl = imageUrl(coverId, "t_cover_big"),
            rating = o.optDouble("rating")?.round1(),
            aggregatedRating = o.optDouble("aggregated_rating")?.round1(),
            releaseDate = date,
            releaseYear = year,
            genres = o.optNames("genres", "name"),
            platforms = o.optPlatforms("platforms"),
            summary = o.optString("summary")
        )
    }

    private fun mapDetail(o: JsonObject): GameDetail {
        val coverId = o.optObject("cover")?.optString("image_id").orEmpty()
        val screenshots = o.optArray("screenshots").mapNotNull { el ->
            el.asJsonObjectOrNull()?.optString("image_id")?.takeIf { it.isNotBlank() }?.let {
                imageUrl(it, "t_screenshot_big")
            }
        }
        val artworkId = o.optArray("artworks").firstOrNull()
            ?.asJsonObjectOrNull()?.optString("image_id").orEmpty()
        val backdrop = when {
            artworkId.isNotBlank() -> imageUrl(artworkId, "t_1080p")
            screenshots.isNotEmpty() -> screenshots.first()
            else -> imageUrl(coverId, "t_1080p")
        }

        val devs = mutableListOf<String>()
        val pubs = mutableListOf<String>()
        o.optArray("involved_companies").forEach { el ->
            val ic = el.asJsonObjectOrNull() ?: return@forEach
            val name = ic.optObject("company")?.optString("name").orEmpty()
            if (name.isBlank()) return@forEach
            if (ic.optBool("developer") && !devs.contains(name)) devs.add(name)
            if (ic.optBool("publisher") && !pubs.contains(name)) pubs.add(name)
        }

        val trailers = o.optArray("videos").mapNotNull { el ->
            val v = el.asJsonObjectOrNull() ?: return@mapNotNull null
            val vid = v.optString("video_id")
            if (vid.isBlank()) null else Trailer(v.optString("name").ifBlank { "Trailer" }, vid)
        }

        var website = ""
        for (el in o.optArray("websites")) {
            val s = el.asJsonObjectOrNull() ?: continue
            val u = s.optString("url")
            if (u.isNotBlank()) {
                website = u
                if (s.optInt("category") == 1) break
            }
        }

        val (date, year) = parseRelease(o.optLong("first_release_date"))
        return GameDetail(
            id = o.optLong("id") ?: 0L,
            title = o.optString("name").ifBlank { "Untitled" },
            coverUrl = imageUrl(coverId, "t_cover_big"),
            backdropUrl = backdrop,
            rating = o.optDouble("rating")?.round1(),
            aggregatedRating = o.optDouble("aggregated_rating")?.round1(),
            ratingCount = o.optInt("rating_count"),
            releaseDate = date,
            releaseYear = year,
            summary = o.optString("summary"),
            storyline = o.optString("storyline"),
            genres = o.optNames("genres", "name"),
            platforms = o.optPlatforms("platforms"),
            developers = devs,
            publishers = pubs,
            gameModes = o.optNames("game_modes", "name"),
            themes = o.optNames("themes", "name"),
            screenshots = screenshots,
            trailers = trailers,
            similarGames = mapSummaryList(o.optArray("similar_games")),
            websiteUrl = website
        )
    }

    private fun mapFilters(arr: JsonArray): List<FilterOption> =
        arr.mapNotNull { el ->
            val o = el.asJsonObjectOrNull() ?: return@mapNotNull null
            val id = o.optLong("id") ?: return@mapNotNull null
            val name = o.optString("abbreviation").ifBlank { o.optString("name") }
            if (name.isBlank()) null else FilterOption(id, name, o.optString("slug"))
        }

    private fun parseRelease(epochSec: Long?): Pair<String, Int?> {
        if (epochSec == null) return "TBA" to null
        val d = Instant.ofEpochSecond(epochSec).atZone(ZoneOffset.UTC).toLocalDate()
        return dateFmt.format(d) to d.year
    }

    private fun <K, V> getCached(map: ConcurrentHashMap<K, CacheEntry<V>>, key: K): V? {
        val entry = map[key] ?: return null
        return if (System.currentTimeMillis() < entry.expiresAtMs) entry.value else {
            map.remove(key)
            null
        }
    }

    private fun <K, V> putCached(map: ConcurrentHashMap<K, CacheEntry<V>>, key: K, value: V, ttlMs: Long) {
        map[key] = CacheEntry(value, System.currentTimeMillis() + ttlMs)
    }

    companion object {
        internal const val SUMMARY_FIELDS =
            "id,name,summary,rating,aggregated_rating,first_release_date,cover.image_id,genres.name,platforms.name,platforms.abbreviation"

        internal const val DETAIL_FIELDS =
            "$SUMMARY_FIELDS,storyline,rating_count,screenshots.image_id,artworks.image_id," +
                "videos.name,videos.video_id,game_modes.name,themes.name," +
                "involved_companies.developer,involved_companies.publisher,involved_companies.company.name," +
                "websites.url,websites.category," +
                "similar_games.id,similar_games.name,similar_games.rating,similar_games.aggregated_rating," +
                "similar_games.first_release_date,similar_games.cover.image_id,similar_games.genres.name," +
                "similar_games.platforms.name,similar_games.platforms.abbreviation,similar_games.summary"

        internal fun sanitizeSearch(raw: String?): String =
            raw.orEmpty().replace("\"", "").replace("\\", "").replace(";", "").trim()

        internal fun buildTrending(limit: Int, offset: Int = 0): String {
            val now = Instant.now().epochSecond
            return "fields $SUMMARY_FIELDS; where cover != null & first_release_date <= $now & rating_count > 15; sort hypes desc; limit ${limit.coerceIn(1, 50)}; offset ${offset.coerceAtLeast(0)};"
        }

        internal fun buildTopRated(limit: Int, offset: Int = 0): String =
            "fields $SUMMARY_FIELDS; where cover != null & aggregated_rating != null & total_rating_count > 50; sort aggregated_rating desc; limit ${limit.coerceIn(1, 50)}; offset ${offset.coerceAtLeast(0)};"

        internal fun buildUpcoming(limit: Int, offset: Int = 0): String {
            val now = Instant.now().epochSecond
            return "fields $SUMMARY_FIELDS; where cover != null & first_release_date > $now; sort first_release_date asc; limit ${limit.coerceIn(1, 50)}; offset ${offset.coerceAtLeast(0)};"
        }

        internal fun buildRecent(limit: Int, offset: Int = 0): String {
            val now = Instant.now().epochSecond
            return "fields $SUMMARY_FIELDS; where cover != null & first_release_date != null & first_release_date <= $now; sort first_release_date desc; limit ${limit.coerceIn(1, 50)}; offset ${offset.coerceAtLeast(0)};"
        }

        internal fun buildRecommended(
            genreIds: List<Long>,
            excludeIds: Set<Long>,
            limit: Int = 40
        ): String {
            val now = Instant.now().epochSecond
            val minReleaseEpoch = LocalDate.now(ZoneOffset.UTC)
                .minusYears(8)
                .atStartOfDay()
                .toEpochSecond(ZoneOffset.UTC)
            val clauses = mutableListOf(
                "cover != null",
                "first_release_date != null",
                "first_release_date <= $now",
                "first_release_date >= $minReleaseEpoch",
                "total_rating_count >= 20",
                "(aggregated_rating >= 70 | rating >= 74)"
            )
            val safeGenres = genreIds.filter { it > 0 }.distinct().take(4)
            if (safeGenres.isNotEmpty()) {
                clauses.add("genres = (${safeGenres.joinToString(",")})")
            }
            val safeExclude = excludeIds.filter { it > 0 }.distinct().sorted().take(40)
            if (safeExclude.isNotEmpty()) {
                clauses.add("id != (${safeExclude.joinToString(",")})")
            }
            return "fields $SUMMARY_FIELDS; where ${clauses.joinToString(" & ")}; sort total_rating desc; limit ${limit.coerceIn(1, 50)};"
        }

        internal fun buildDetailById(id: Long): String =
            "fields $DETAIL_FIELDS; where id = $id; limit 1;"

        internal fun buildSearch(
            query: String?,
            genreId: Long?,
            platformId: Long?,
            year: Int?,
            sort: SearchSort,
            page: Int,
            size: Int
        ): String {
            val safeSize = size.coerceIn(1, 50)
            val offset = page.coerceAtLeast(0) * safeSize
            val clean = sanitizeSearch(query)
            val where = mutableListOf("cover != null")
            if (genreId != null && genreId > 0) where.add("genres = ($genreId)")
            if (platformId != null && platformId > 0) where.add("platforms = ($platformId)")
            if (year != null && year in 1970..2100) {
                val start = LocalDate.of(year, 1, 1).atStartOfDay().toEpochSecond(ZoneOffset.UTC)
                val end = LocalDate.of(year, 12, 31).atTime(23, 59, 59).toEpochSecond(ZoneOffset.UTC)
                where.add("first_release_date >= $start & first_release_date <= $end")
            }
            val sb = StringBuilder("fields $SUMMARY_FIELDS; ")
            if (clean.isNotEmpty()) sb.append("search \"$clean\"; ")
            sb.append("where ").append(where.joinToString(" & ")).append("; ")
            if (clean.isEmpty()) {
                val sortClause = when (sort) {
                    SearchSort.RATING -> "aggregated_rating desc"
                    SearchSort.NEWEST -> "first_release_date desc"
                    SearchSort.OLDEST -> "first_release_date asc"
                    SearchSort.TITLE -> "name asc"
                    SearchSort.POPULAR -> "total_rating_count desc"
                }
                sb.append("sort $sortClause; ")
            }
            sb.append("limit $safeSize; offset $offset;")
            return sb.toString()
        }

        private fun imageUrl(imageId: String, size: String): String =
            if (imageId.isBlank()) "" else "https://images.igdb.com/igdb/image/upload/$size/$imageId.jpg"
    }
}

private fun Double.round1(): Double = Math.round(this * 10.0) / 10.0
private fun JsonElement.asJsonObjectOrNull(): JsonObject? = if (isJsonObject) asJsonObject else null
private fun JsonObject.optObject(key: String): JsonObject? = get(key)?.takeIf { it.isJsonObject }?.asJsonObject
private fun JsonObject.optArray(key: String): JsonArray = get(key)?.takeIf { it.isJsonArray }?.asJsonArray ?: JsonArray()
private fun JsonObject.optString(key: String): String = get(key)?.takeIf { !it.isJsonNull && it.isJsonPrimitive }?.asString.orEmpty()
private fun JsonObject.optLong(key: String): Long? = get(key)?.takeIf { !it.isJsonNull && it.isJsonPrimitive }?.runCatching { asLong }?.getOrNull()
private fun JsonObject.optDouble(key: String): Double? = get(key)?.takeIf { !it.isJsonNull && it.isJsonPrimitive }?.runCatching { asDouble }?.getOrNull()
private fun JsonObject.optInt(key: String): Int = get(key)?.takeIf { !it.isJsonNull && it.isJsonPrimitive }?.runCatching { asInt }?.getOrNull() ?: 0
private fun JsonObject.optBool(key: String): Boolean = get(key)?.takeIf { !it.isJsonNull && it.isJsonPrimitive }?.runCatching { asBoolean }?.getOrNull() ?: false
private fun JsonObject.optNames(key: String, field: String): List<String> =
    optArray(key).mapNotNull { it.asJsonObjectOrNull()?.optString(field)?.takeIf { s -> s.isNotBlank() } }.distinct()
private fun JsonObject.optPlatforms(key: String): List<String> =
    optArray(key).mapNotNull {
        val o = it.asJsonObjectOrNull() ?: return@mapNotNull null
        o.optString("abbreviation").ifBlank { o.optString("name") }.takeIf { s -> s.isNotBlank() }
    }.distinct()
