package com.gamevault.core.network

import com.gamevault.core.model.DiscoverFeed
import com.gamevault.core.model.DiscoverSection
import com.gamevault.core.model.FilterOption
import com.gamevault.core.model.FilterOptions
import com.gamevault.core.model.GameDetail
import com.gamevault.core.model.GameSummary
import com.gamevault.core.model.PagedResult
import com.gamevault.core.model.SearchSort
import com.gamevault.core.model.Trailer

/**
 * Lightweight zero-server fallback catalog used in Standalone Mode when no
 * Twitch Client ID / Secret are provided via local.properties.
 */
object InAppMockCatalog {
    private val genres = listOf(
        FilterOption(12, "RPG", "role-playing-rpg"),
        FilterOption(31, "Adventure", "adventure"),
        FilterOption(4, "Action", "action"),
        FilterOption(5, "Shooter", "shooter"),
        FilterOption(32, "Indie", "indie"),
        FilterOption(15, "Strategy", "strategy")
    )

    private val platforms = listOf(
        FilterOption(6, "PC", "pc"),
        FilterOption(167, "PS5", "ps5"),
        FilterOption(169, "Xbox Series X|S", "series-x"),
        FilterOption(130, "Switch", "switch")
    )

    private val games = listOf(
        GameDetail(
            id = 1001, title = "Elden Ring", coverUrl = "", backdropUrl = "",
            rating = 94.8, aggregatedRating = 96.0, ratingCount = 2410,
            releaseDate = "2022-02-25", releaseYear = 2022,
            summary = "Rise, Tarnished, and be guided by grace to brandish the power of the Elden Ring.",
            storyline = "A sweeping open-world action RPG crafted by FromSoftware across the Lands Between.",
            genres = listOf("RPG", "Action"), platforms = listOf("PC", "PS5", "Xbox Series X|S"),
            developers = listOf("FromSoftware"), publishers = listOf("Bandai Namco"),
            gameModes = listOf("Single player", "Co-op"), trailers = listOf(Trailer("Official Trailer", "E3Huy2cdih0"))
        ),
        GameDetail(
            id = 1002, title = "Baldur's Gate 3", coverUrl = "", backdropUrl = "",
            rating = 96.1, aggregatedRating = 96.5, ratingCount = 1980,
            releaseDate = "2023-08-03", releaseYear = 2023,
            summary = "Gather your party and return to the Forgotten Realms in a tale of fellowship and survival.",
            genres = listOf("RPG", "Strategy"), platforms = listOf("PC", "PS5", "Xbox Series X|S"),
            developers = listOf("Larian Studios"), publishers = listOf("Larian Studios"),
            gameModes = listOf("Single player", "Co-op"), trailers = listOf(Trailer("Launch Trailer", "1T22wNvoNiU"))
        ),
        GameDetail(
            id = 1003, title = "Hollow Knight: Silksong", coverUrl = "", backdropUrl = "",
            rating = 91.5, aggregatedRating = 92.0, ratingCount = 620,
            releaseDate = "2026-09-18", releaseYear = 2026,
            summary = "Ascend a haunted kingdom ruled by silk and song as Hornet.",
            genres = listOf("Action", "Indie"), platforms = listOf("PC", "PS5", "Switch"),
            developers = listOf("Team Cherry"), publishers = listOf("Team Cherry"),
            gameModes = listOf("Single player"), trailers = listOf(Trailer("Reveal Trailer", "pFAknD_9U7c"))
        ),
        GameDetail(
            id = 1004, title = "Grand Theft Auto VI", coverUrl = "", backdropUrl = "",
            rating = null, aggregatedRating = null, ratingCount = 0,
            releaseDate = "2027-05-26", releaseYear = 2027,
            summary = "Return to the neon-soaked streets of Vice City and the state of Leonida.",
            genres = listOf("Action", "Adventure"), platforms = listOf("PS5", "Xbox Series X|S"),
            developers = listOf("Rockstar Games"), publishers = listOf("Take-Two Interactive"),
            gameModes = listOf("Single player", "Multiplayer"), trailers = listOf(Trailer("Trailer 1", "QdBZY2fkU-0"))
        ),
        GameDetail(
            id = 1005, title = "Hades II", coverUrl = "", backdropUrl = "",
            rating = 92.6, aggregatedRating = 94.0, ratingCount = 890,
            releaseDate = "2026-06-12", releaseYear = 2026,
            summary = "Battle beyond the Underworld using dark sorcery to take on the Titan of Time.",
            genres = listOf("Action", "Indie", "RPG"), platforms = listOf("PC", "Switch"),
            developers = listOf("Supergiant Games"), publishers = listOf("Supergiant Games"),
            gameModes = listOf("Single player"), trailers = listOf(Trailer("Official Trailer", "l-iHDj3EwdI"))
        ),
        GameDetail(
            id = 1006, title = "Clair Obscur: Expedition 33", coverUrl = "", backdropUrl = "",
            rating = 93.4, aggregatedRating = 92.8, ratingCount = 760,
            releaseDate = "2026-04-24", releaseYear = 2026,
            summary = "Lead Expedition 33 to stop the Paintress before she paints death.",
            genres = listOf("RPG", "Adventure"), platforms = listOf("PC", "PS5", "Xbox Series X|S"),
            developers = listOf("Sandfall Interactive"), publishers = listOf("Kepler Interactive"),
            gameModes = listOf("Single player"), trailers = listOf(Trailer("Reveal Trailer", "ejgW-upPMgk"))
        ),
        GameDetail(
            id = 1007, title = "Cyberpunk 2077: Phantom Liberty", coverUrl = "", backdropUrl = "",
            rating = 89.7, aggregatedRating = 90.4, ratingCount = 1520,
            releaseDate = "2023-09-26", releaseYear = 2023,
            summary = "A spy-thriller expansion set in the walled district of Dogtown.",
            genres = listOf("RPG", "Shooter", "Action"), platforms = listOf("PC", "PS5", "Xbox Series X|S"),
            developers = listOf("CD Projekt Red"), publishers = listOf("CD Projekt"),
            gameModes = listOf("Single player")
        ),
        GameDetail(
            id = 1008, title = "The Witcher IV", coverUrl = "", backdropUrl = "",
            rating = null, aggregatedRating = null, ratingCount = 0,
            releaseDate = "2027-11-12", releaseYear = 2027,
            summary = "A new Witcher saga begins across uncharted northern kingdoms.",
            genres = listOf("RPG", "Action"), platforms = listOf("PC", "PS5", "Xbox Series X|S"),
            developers = listOf("CD Projekt Red"), publishers = listOf("CD Projekt"),
            gameModes = listOf("Single player")
        )
    )

    fun discover(): DiscoverFeed {
        val summaries = games.map { it.toSummary() }
        return DiscoverFeed(
            mode = "MOCK",
            trending = summaries.take(6),
            topRated = summaries.filter { it.displayRating != null }.sortedByDescending { it.displayRating },
            upcoming = summaries.filter { (it.releaseYear ?: 0) >= 2027 },
            recentlyReleased = summaries.filter { it.releaseYear == 2026 }
        )
    }

    fun discoverSection(section: DiscoverSection, page: Int, size: Int): PagedResult<GameSummary> {
        val summaries = games.map { it.toSummary() }
        val pool = when (section) {
            DiscoverSection.TRENDING -> summaries
            DiscoverSection.TOP_RATED -> summaries.filter { it.displayRating != null }.sortedByDescending { it.displayRating }
            DiscoverSection.UPCOMING -> summaries.filter { (it.releaseYear ?: 0) >= 2027 }
            DiscoverSection.RECENT -> summaries.filter { it.releaseYear == 2026 }
        }
        val safePage = page.coerceAtLeast(0)
        val safeSize = size.coerceIn(1, 50)
        val from = safePage * safeSize
        val slice = if (from >= pool.size) emptyList() else pool.subList(from, minOf(from + safeSize, pool.size))
        return PagedResult(
            items = slice,
            page = safePage,
            size = safeSize,
            totalItems = pool.size,
            hasNext = from + safeSize < pool.size
        )
    }

    fun search(
        query: String?,
        genreId: Long?,
        platformId: Long?,
        year: Int?,
        sort: SearchSort,
        page: Int,
        size: Int
    ): PagedResult<GameSummary> {
        val q = query.orEmpty().trim().lowercase()
        val genreName = genreId?.let { id -> genres.firstOrNull { it.id == id }?.name }
        val platName = platformId?.let { id -> platforms.firstOrNull { it.id == id }?.name }
        val filtered = games.map { it.toSummary() }
            .filter { q.isEmpty() || it.title.lowercase().contains(q) || it.summary.lowercase().contains(q) }
            .filter { genreName == null || it.genres.any { g -> g.equals(genreName, true) } }
            .filter { platName == null || it.platforms.any { p -> p.equals(platName, true) } }
            .filter { year == null || it.releaseYear == year }
        val sorted = when (sort) {
            SearchSort.RATING -> filtered.sortedByDescending { it.displayRating ?: -1.0 }
            SearchSort.NEWEST -> filtered.sortedByDescending { it.releaseDate }
            SearchSort.OLDEST -> filtered.sortedBy { it.releaseDate }
            SearchSort.TITLE -> filtered.sortedBy { it.title.lowercase() }
            SearchSort.POPULAR -> filtered
        }
        val from = (page * size).coerceAtMost(sorted.size)
        val to = (from + size).coerceAtMost(sorted.size)
        return PagedResult(sorted.subList(from, to), page, size, sorted.size, to < sorted.size)
    }

    fun detail(id: Long): GameDetail? = games.firstOrNull { it.id == id }
    fun filters(): FilterOptions = FilterOptions(genres, platforms)

    fun recommended(genreIds: List<Long>, excludeIds: Set<Long>, limit: Int = 40): List<GameSummary> {
        val today = java.time.LocalDate.now().toString()
        val minYear = java.time.LocalDate.now().year - 8
        val targetGenres = genreIds.mapNotNull { id -> genres.firstOrNull { it.id == id }?.name?.lowercase() }.toSet()
        return games
            .asSequence()
            .filterNot { excludeIds.contains(it.id) }
            .filter {
                val yr = it.releaseYear
                it.releaseDate.isNotBlank() &&
                    !it.releaseDate.equals("TBA", ignoreCase = true) &&
                    it.releaseDate <= today &&
                    (yr == null || yr >= minYear)
            }
            .map { it.toSummary() }
            .sortedByDescending { summary ->
                val matches = if (targetGenres.isEmpty()) 0 else summary.genres.count { it.lowercase() in targetGenres }
                matches * 100.0 + (summary.displayRating ?: 0.0)
            }
            .take(limit.coerceIn(1, 50))
            .toList()
    }
}
