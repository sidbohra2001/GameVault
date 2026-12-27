package com.gamevault.core.model

data class GameSummary(
    val id: Long,
    val title: String,
    val coverUrl: String,
    val rating: Double? = null,
    val aggregatedRating: Double? = null,
    val releaseDate: String = "TBA",
    val releaseYear: Int? = null,
    val genres: List<String> = emptyList(),
    val platforms: List<String> = emptyList(),
    val summary: String = ""
) {
    val displayRating: Double?
        get() = aggregatedRating ?: rating
}

data class Trailer(
    val name: String,
    val youtubeId: String
)

data class GameDetail(
    val id: Long,
    val title: String,
    val coverUrl: String,
    val backdropUrl: String,
    val rating: Double? = null,
    val aggregatedRating: Double? = null,
    val ratingCount: Int = 0,
    val releaseDate: String = "TBA",
    val releaseYear: Int? = null,
    val summary: String = "",
    val storyline: String = "",
    val genres: List<String> = emptyList(),
    val platforms: List<String> = emptyList(),
    val developers: List<String> = emptyList(),
    val publishers: List<String> = emptyList(),
    val gameModes: List<String> = emptyList(),
    val themes: List<String> = emptyList(),
    val screenshots: List<String> = emptyList(),
    val trailers: List<Trailer> = emptyList(),
    val similarGames: List<GameSummary> = emptyList(),
    val websiteUrl: String = ""
) {
    val displayRating: Double?
        get() = aggregatedRating ?: rating

    fun toSummary(): GameSummary = GameSummary(
        id = id,
        title = title,
        coverUrl = coverUrl,
        rating = rating,
        aggregatedRating = aggregatedRating,
        releaseDate = releaseDate,
        releaseYear = releaseYear,
        genres = genres,
        platforms = platforms,
        summary = summary
    )
}

enum class DiscoverSection(val title: String, val subtitle: String) {
    TRENDING("Trending Now", "Most talked-about titles"),
    TOP_RATED("Top Rated", "Critically acclaimed hits"),
    UPCOMING("Upcoming Releases", "On the radar"),
    RECENT("Recently Released", "Freshly launched")
}

data class DiscoverFeed(
    val mode: String,
    val trending: List<GameSummary>,
    val topRated: List<GameSummary>,
    val upcoming: List<GameSummary>,
    val recentlyReleased: List<GameSummary>,
    val isFromCache: Boolean = false
)

data class RecommendedGame(
    val game: GameSummary,
    val score: Double,
    val reason: String
)

data class FilterOption(
    val id: Long,
    val name: String,
    val slug: String
)

data class FilterOptions(
    val genres: List<FilterOption>,
    val platforms: List<FilterOption>
)

data class PagedResult<T>(
    val items: List<T>,
    val page: Int,
    val size: Int,
    val totalItems: Int,
    val hasNext: Boolean
)

data class BackendHealth(
    val status: String,
    val mode: String,
    val authSource: String,
    val liveConfigured: Boolean,
    val cacheEntries: Map<String, Long>
)

data class UserCategory(
    val id: Long,
    val name: String,
    val colorHex: String,
    val iconKey: String,
    val gameCount: Int = 0,
    val sortOrder: Int = 0
)

data class StoreDeal(
    val storeId: String,
    val storeName: String,
    val price: Double,
    val retailPrice: Double,
    val savingsPercent: Int,
    val dealUrl: String
)

data class SteamRegionalPrice(
    val currencyCode: String,
    val initialPrice: Double,
    val finalPrice: Double,
    val discountPercent: Int,
    val initialFormatted: String,
    val finalFormatted: String,
    val isFree: Boolean = false
)

data class PriceHistoryPoint(
    val priceUsd: Double,
    val recordedAtMs: Long,
    val source: String
)

data class GamePriceInfo(
    val cheapSharkGameId: String,
    val title: String,
    val steamAppId: String?,
    val currentBestPrice: Double,
    val retailPrice: Double,
    val bestSavingsPercent: Int,
    val cheapestEverPrice: Double?,
    val cheapestEverDateEpochSec: Long?,
    val deals: List<StoreDeal> = emptyList(),
    val hasActiveDeals: Boolean = true,
    val steamRegionalPrice: SteamRegionalPrice? = null,
    val localHistory: List<PriceHistoryPoint> = emptyList(),
    val isFreeToPlay: Boolean = false,
    val fetchedAtMs: Long = System.currentTimeMillis()
) {
    fun cardPriceLabel(currencyRate: CurrencyRate): String? = when {
        isFreeToPlay -> "Free to Play"
        steamRegionalPrice != null -> steamRegionalPrice.finalFormatted
        hasActiveDeals -> currencyRate.format(currentBestPrice)
        else -> null
    }
}

data class EpicFreeGame(
    val id: String,
    val title: String,
    val description: String,
    val imageUrl: String,
    val storeUrl: String,
    val isFreeNow: Boolean,
    val originalPriceFormatted: String = "",
    val startDateIso: String = "",
    val endDateIso: String = ""
)

data class SteamAccountProfile(
    val steamId64: String,
    val personaName: String,
    val avatarUrl: String = "",
    val profileUrl: String = ""
)

data class SteamOwnedGame(
    val appId: String,
    val name: String,
    val playtimeForeverMin: Int = 0,
    val playtime2WeeksMin: Int = 0,
    val lastPlayedEpochSec: Long = 0L,
    val iconHash: String = "",
    val resolvedPosterUrl: String = "",
    val resolvedHeaderUrl: String = ""
) {
    val iconUrl: String
        get() = if (iconHash.isBlank()) "" else {
            "https://media.steampowered.com/steamcommunity/public/images/apps/$appId/$iconHash.jpg"
        }

    val capsuleUrl: String
        get() = resolvedPosterUrl.ifBlank {
            "https://shared.akamai.steamstatic.com/store_item_assets/steam/apps/$appId/library_600x900.jpg"
        }

    /** Ordered high-res fallback URLs: exact hashed Steam poster -> legacy 600x900 -> HD capsule -> header art. */
    val posterCandidates: List<String>
        get() = buildList {
            if (resolvedPosterUrl.isNotBlank()) add(resolvedPosterUrl)
            add("https://shared.akamai.steamstatic.com/store_item_assets/steam/apps/$appId/library_600x900.jpg")
            add("https://cdn.cloudflare.steamstatic.com/steam/apps/$appId/library_600x900.jpg")
            if (resolvedHeaderUrl.isNotBlank()) add(resolvedHeaderUrl)
            add("https://shared.akamai.steamstatic.com/store_item_assets/steam/apps/$appId/capsule_616x353.jpg")
            add("https://cdn.cloudflare.steamstatic.com/steam/apps/$appId/capsule_616x353.jpg")
            add("https://shared.akamai.steamstatic.com/store_item_assets/steam/apps/$appId/header.jpg")
            add("https://cdn.cloudflare.steamstatic.com/steam/apps/$appId/header.jpg")
        }.distinct()
}

data class SteamAchievementsSummary(
    val unlocked: Int,
    val total: Int
)

data class SteamPlayData(
    val ownedGame: SteamOwnedGame,
    val achievements: SteamAchievementsSummary? = null
)

fun normalizeGameTitleKey(title: String): String {
    val noAccents = java.text.Normalizer.normalize(title, java.text.Normalizer.Form.NFD)
        .replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "")
    return noAccents.lowercase(java.util.Locale.US)
        .replace(Regex("[™®:]"), " ")
        .replace(Regex("[^a-z0-9\\s]"), "")
        .replace(Regex("\\s+"), " ")
        .trim()
}

data class LibraryGame(
    val game: GameSummary,
    val isFavorite: Boolean,
    val categoryIds: Set<Long>,
    val savedAt: Long
)

enum class ThemeMode {
    LIGHT,
    AMOLED_DARK,
    SYSTEM
}

enum class CurrencyOption(val code: String, val label: String) {
    AUTO("AUTO", "Auto"),
    USD("USD", "USD ($)"),
    INR("INR", "INR (₹)"),
    EUR("EUR", "EUR (€)"),
    GBP("GBP", "GBP (£)"),
    CAD("CAD", "CAD ($)"),
    AUD("AUD", "AUD ($)"),
    JPY("JPY", "JPY (¥)"),
    BRL("BRL", "BRL (R$)"),
    SGD("SGD", "SGD ($)"),
    AED("AED", "AED")
}

data class CurrencyRate(
    val code: String = "USD",
    val rateFromUsd: Double = 1.0,
    val symbol: String = "$"
) {
    fun format(usdAmount: Double): String {
        if (usdAmount <= 0.0) return "Free"
        val converted = usdAmount * rateFromUsd
        return when (code.uppercase()) {
            "JPY", "KRW" -> String.format(java.util.Locale.US, "%s%,.0f", symbol, converted)
            "INR" -> String.format(java.util.Locale.US, "%s%,.0f", symbol, converted)
            "AED" -> String.format(java.util.Locale.US, "AED %.2f", converted)
            else -> String.format(java.util.Locale.US, "%s%.2f", symbol, converted)
        }
    }
}

data class AppSettings(
    val themeMode: ThemeMode = ThemeMode.LIGHT,
    val dynamicColor: Boolean = false,
    val currency: CurrencyOption = CurrencyOption.AUTO
)

enum class SearchSort(val apiValue: String, val label: String) {
    POPULAR("popular", "Popular"),
    RATING("rating", "Top Rated"),
    NEWEST("newest", "Newest"),
    OLDEST("oldest", "Oldest"),
    TITLE("title", "Title A–Z")
}

enum class LibrarySort(val label: String) {
    RECENT("Recently Added"),
    TITLE("Title A–Z"),
    RATING("Top Rated")
}

sealed interface UiResult<out T> {
    data object Loading : UiResult<Nothing>
    data class Success<T>(val data: T) : UiResult<T>
    data class Error(val message: String, val cause: Throwable? = null) : UiResult<Nothing>
}
