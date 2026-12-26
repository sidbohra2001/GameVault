package com.gamevault.core.network

import com.gamevault.core.model.BackendHealth
import com.gamevault.core.model.DiscoverFeed
import com.gamevault.core.model.FilterOption
import com.gamevault.core.model.FilterOptions
import com.gamevault.core.model.GameDetail
import com.gamevault.core.model.GameSummary
import com.gamevault.core.model.PagedResult
import com.gamevault.core.model.Trailer
import retrofit2.http.GET
import retrofit2.http.Path
import retrofit2.http.Query

data class GameSummaryDto(
    val id: Long = 0,
    val title: String = "",
    val coverUrl: String? = null,
    val rating: Double? = null,
    val aggregatedRating: Double? = null,
    val releaseDate: String? = null,
    val releaseYear: Int? = null,
    val genres: List<String>? = null,
    val platforms: List<String>? = null,
    val summary: String? = null
)

data class TrailerDto(
    val name: String? = null,
    val youtubeId: String? = null
)

data class GameDetailDto(
    val id: Long = 0,
    val title: String = "",
    val coverUrl: String? = null,
    val backdropUrl: String? = null,
    val rating: Double? = null,
    val aggregatedRating: Double? = null,
    val ratingCount: Int? = null,
    val releaseDate: String? = null,
    val releaseYear: Int? = null,
    val summary: String? = null,
    val storyline: String? = null,
    val genres: List<String>? = null,
    val platforms: List<String>? = null,
    val developers: List<String>? = null,
    val publishers: List<String>? = null,
    val gameModes: List<String>? = null,
    val themes: List<String>? = null,
    val screenshots: List<String>? = null,
    val trailers: List<TrailerDto>? = null,
    val similarGames: List<GameSummaryDto>? = null,
    val websiteUrl: String? = null
)

data class DiscoverResponseDto(
    val mode: String? = null,
    val trending: List<GameSummaryDto>? = null,
    val topRated: List<GameSummaryDto>? = null,
    val upcoming: List<GameSummaryDto>? = null,
    val recentlyReleased: List<GameSummaryDto>? = null
)

data class FilterOptionDto(
    val id: Long = 0,
    val name: String = "",
    val slug: String? = null
)

data class FilterOptionsDto(
    val genres: List<FilterOptionDto>? = null,
    val platforms: List<FilterOptionDto>? = null
)

data class PagedResponseDto<T>(
    val items: List<T>? = null,
    val page: Int = 0,
    val size: Int = 20,
    val totalItems: Int = 0,
    val hasNext: Boolean = false
)

data class HealthResponseDto(
    val status: String? = null,
    val mode: String? = null,
    val authSource: String? = null,
    val liveConfigured: Boolean = false,
    val cacheEntries: Map<String, Long>? = null
)

interface GameVaultApi {
    @GET("api/v1/health")
    suspend fun health(): HealthResponseDto

    @GET("api/v1/games/discover")
    suspend fun discover(): DiscoverResponseDto

    @GET("api/v1/games/search")
    suspend fun search(
        @Query("q") query: String? = null,
        @Query("genreId") genreId: Long? = null,
        @Query("platformId") platformId: Long? = null,
        @Query("year") year: Int? = null,
        @Query("sort") sort: String = "popular",
        @Query("page") page: Int = 0,
        @Query("size") size: Int = 20
    ): PagedResponseDto<GameSummaryDto>

    @GET("api/v1/games/{id}")
    suspend fun detail(@Path("id") id: Long): GameDetailDto

    @GET("api/v1/meta/filters")
    suspend fun filters(): FilterOptionsDto
}

fun GameSummaryDto.toDomain(): GameSummary = GameSummary(
    id = id,
    title = title,
    coverUrl = coverUrl.orEmpty(),
    rating = rating,
    aggregatedRating = aggregatedRating,
    releaseDate = releaseDate ?: "TBA",
    releaseYear = releaseYear,
    genres = genres.orEmpty(),
    platforms = platforms.orEmpty(),
    summary = summary.orEmpty()
)

fun GameDetailDto.toDomain(): GameDetail = GameDetail(
    id = id,
    title = title,
    coverUrl = coverUrl.orEmpty(),
    backdropUrl = backdropUrl.orEmpty(),
    rating = rating,
    aggregatedRating = aggregatedRating,
    ratingCount = ratingCount ?: 0,
    releaseDate = releaseDate ?: "TBA",
    releaseYear = releaseYear,
    summary = summary.orEmpty(),
    storyline = storyline.orEmpty(),
    genres = genres.orEmpty(),
    platforms = platforms.orEmpty(),
    developers = developers.orEmpty(),
    publishers = publishers.orEmpty(),
    gameModes = gameModes.orEmpty(),
    themes = themes.orEmpty(),
    screenshots = screenshots.orEmpty(),
    trailers = trailers.orEmpty()
        .filter { !it.youtubeId.isNullOrBlank() }
        .map { Trailer(name = it.name ?: "Trailer", youtubeId = it.youtubeId!!) },
    similarGames = similarGames.orEmpty().map { it.toDomain() },
    websiteUrl = websiteUrl.orEmpty()
)

fun DiscoverResponseDto.toDomain(): DiscoverFeed = DiscoverFeed(
    mode = mode ?: "MOCK",
    trending = trending.orEmpty().map { it.toDomain() },
    topRated = topRated.orEmpty().map { it.toDomain() },
    upcoming = upcoming.orEmpty().map { it.toDomain() },
    recentlyReleased = recentlyReleased.orEmpty().map { it.toDomain() }
)

fun FilterOptionsDto.toDomain(): FilterOptions = FilterOptions(
    genres = genres.orEmpty().map { FilterOption(it.id, it.name, it.slug.orEmpty()) },
    platforms = platforms.orEmpty().map { FilterOption(it.id, it.name, it.slug.orEmpty()) }
)

fun PagedResponseDto<GameSummaryDto>.toDomain(): PagedResult<GameSummary> = PagedResult(
    items = items.orEmpty().map { it.toDomain() },
    page = page,
    size = size,
    totalItems = totalItems,
    hasNext = hasNext
)

fun HealthResponseDto.toDomain(): BackendHealth = BackendHealth(
    status = status ?: "unknown",
    mode = mode ?: "UNKNOWN",
    authSource = authSource ?: "unknown",
    liveConfigured = liveConfigured,
    cacheEntries = cacheEntries.orEmpty()
)
