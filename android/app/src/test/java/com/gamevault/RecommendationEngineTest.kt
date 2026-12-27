package com.gamevault

import com.gamevault.core.data.RecommendationEngine
import com.gamevault.core.model.GameSummary
import com.gamevault.core.model.LibraryGame
import com.gamevault.core.model.SteamOwnedGame
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RecommendationEngineTest {

    private fun game(
        id: Long,
        title: String,
        genres: List<String>,
        rating: Double = 85.0,
        year: Int = 2024,
        releaseDate: String = "$year-06-01"
    ) = GameSummary(
        id = id,
        title = title,
        coverUrl = "",
        aggregatedRating = rating,
        releaseDate = releaseDate,
        releaseYear = year,
        genres = genres
    )

    @Test
    fun coldStartReturnsEmptyWithoutSignals() {
        val out = RecommendationEngine.recommend(
            RecommendationEngine.RecommendationInput(
                candidates = listOf(game(1, "Elden Ring", listOf("RPG", "Action")))
            )
        )
        assertFalse(out.hasSignals)
        assertTrue(out.items.isEmpty())
        assertTrue(out.subtitle.contains("Steam", ignoreCase = true))
    }

    @Test
    fun excludesOwnedSteamAndSavedGamesIncludingTrademarkVariants() {
        val eldenOwned = SteamOwnedGame(appId = "1245620", name = "ELDEN RING™", playtimeForeverMin = 6000)
        val fav = LibraryGame(
            game = game(10, "Hades", listOf("Action", "Indie")),
            isFavorite = true,
            categoryIds = emptySet(),
            savedAt = 1L
        )
        val candidates = listOf(
            game(10, "Hades", listOf("Action", "Indie")),
            game(20, "Elden Ring", listOf("RPG", "Action")),
            game(30, "Lies of P", listOf("RPG", "Action"), rating = 82.0)
        )
        val out = RecommendationEngine.recommend(
            RecommendationEngine.RecommendationInput(
                libraryGames = listOf(fav),
                steamOwnedGames = listOf(eldenOwned),
                candidates = candidates
            )
        )
        assertTrue(out.hasSignals)
        assertEquals(listOf(30L), out.items.map { it.game.id })
    }

    @Test
    fun playtimeAndRecencyDriveGenrePreferenceAndReason() {
        val heavyRpg = SteamOwnedGame(appId = "1", name = "Dark Souls III", playtimeForeverMin = 7200, playtime2WeeksMin = 120)
        val unplayedPuzzle = SteamOwnedGame(appId = "2", name = "Tiny Puzzle", playtimeForeverMin = 0)
        val cache = mapOf(
            "dark souls iii" to game(100, "Dark Souls III", listOf("RPG", "Action")),
            "tiny puzzle" to game(101, "Tiny Puzzle", listOf("Puzzle"))
        )
        val out = RecommendationEngine.recommend(
            RecommendationEngine.RecommendationInput(
                steamOwnedGames = listOf(heavyRpg, unplayedPuzzle),
                cachedGamesByTitleKey = cache,
                candidates = listOf(
                    game(201, "Lies of P", listOf("RPG", "Action"), rating = 84.0),
                    game(202, "Random Puzzle", listOf("Puzzle"), rating = 84.0)
                )
            )
        )
        assertEquals("Lies of P", out.items.first().game.title)
        assertTrue(out.items.first().reason.contains("Dark Souls III"))
        assertTrue(out.items.first().reason.contains("120h"))
    }

    @Test
    fun similarSeedBonusAddsReason() {
        val fav = LibraryGame(
            game = game(1, "Hollow Knight", listOf("Indie", "Platformer")),
            isFavorite = true,
            categoryIds = emptySet(),
            savedAt = 1L
        )
        val out = RecommendationEngine.recommend(
            RecommendationEngine.RecommendationInput(
                libraryGames = listOf(fav),
                seedSimilarGames = mapOf(
                    "Hollow Knight" to listOf(game(2, "Ori and the Will of the Wisps", listOf("Indie", "Platformer"), rating = 90.0))
                ),
                candidates = listOf(game(3, "Other Indie", listOf("Indie"), rating = 90.0))
            )
        )
        assertEquals("Ori and the Will of the Wisps", out.items.first().game.title)
        assertEquals("Similar to Hollow Knight", out.items.first().reason)
    }

    @Test
    fun diversityCapSpreadsFranchises() {
        val fav = LibraryGame(
            game = game(1, "Witcher 3", listOf("RPG")),
            isFavorite = true,
            categoryIds = emptySet(),
            savedAt = 1L
        )
        val candidates = listOf(
            game(10, "Assassin's Creed: Odyssey", listOf("RPG"), rating = 91.0),
            game(11, "Assassin's Creed: Origins", listOf("RPG"), rating = 90.0),
            game(12, "Assassin's Creed: Valhalla", listOf("RPG"), rating = 89.0),
            game(13, "Baldur's Gate 3", listOf("RPG", "Strategy"), rating = 96.0)
        )
        val out = RecommendationEngine.recommend(
            RecommendationEngine.RecommendationInput(
                libraryGames = listOf(fav),
                candidates = candidates,
                maxResults = 3
            )
        )
        val acCount = out.items.count { it.game.title.startsWith("Assassin's Creed") }
        assertTrue("Expected at most 2 games from same franchise in top 3, got $acCount", acCount <= 2)
    }

    @Test
    fun excludesUnreleasedAndTbaGamesEvenFromSimilarSeeds() {
        val fav = LibraryGame(
            game = game(1, "Elden Ring", listOf("RPG", "Action"), year = 2022),
            isFavorite = true,
            categoryIds = emptySet(),
            savedAt = 1L
        )
        val out = RecommendationEngine.recommend(
            RecommendationEngine.RecommendationInput(
                libraryGames = listOf(fav),
                todayIso = "2026-12-27",
                currentYear = 2026,
                minReleaseYear = 2018,
                seedSimilarGames = mapOf(
                    "Elden Ring" to listOf(
                        game(2, "Future Souls 2027", listOf("RPG", "Action"), year = 2027, releaseDate = "2027-05-26"),
                        game(3, "Late Dec Unreleased", listOf("RPG", "Action"), year = 2026, releaseDate = "2026-12-31"),
                        game(4, "TBA Action RPG", listOf("RPG", "Action"), year = 2026, releaseDate = "TBA")
                    )
                ),
                candidates = listOf(
                    game(5, "Released Modern RPG", listOf("RPG", "Action"), rating = 88.0, year = 2025, releaseDate = "2025-04-10")
                )
            )
        )
        assertEquals(listOf("Released Modern RPG"), out.items.map { it.game.title })
    }

    @Test
    fun filtersOldClassicsWhenModernPoolAvailableAndPrefersNewerHits() {
        val fav = LibraryGame(
            game = game(1, "Baldur's Gate 3", listOf("RPG"), year = 2023),
            isFavorite = true,
            categoryIds = emptySet(),
            savedAt = 1L
        )
        val out = RecommendationEngine.recommend(
            RecommendationEngine.RecommendationInput(
                libraryGames = listOf(fav),
                todayIso = "2026-12-27",
                currentYear = 2026,
                minReleaseYear = 2018,
                candidates = listOf(
                    game(10, "Ancient Classic 2001", listOf("RPG"), rating = 98.0, year = 2001),
                    game(11, "Modern Hit 2025", listOf("RPG"), rating = 86.0, year = 2025),
                    game(12, "Older Modern 2019", listOf("RPG"), rating = 86.0, year = 2019),
                    game(13, "Great RPG 2024", listOf("RPG"), rating = 88.0, year = 2024),
                    game(14, "Solid RPG 2023", listOf("RPG"), rating = 85.0, year = 2023)
                )
            )
        )
        assertFalse(out.items.any { it.game.title == "Ancient Classic 2001" })
        assertTrue(
            out.items.indexOfFirst { it.game.title == "Modern Hit 2025" } <
                out.items.indexOfFirst { it.game.title == "Older Modern 2019" }
        )
    }
}
