package com.gamevault.core.data

import com.gamevault.core.model.GameSummary
import com.gamevault.core.model.LibraryGame
import com.gamevault.core.model.RecommendedGame
import com.gamevault.core.model.SteamOwnedGame
import com.gamevault.core.model.normalizeGameTitleKey
import java.time.LocalDate
import java.util.Locale
import kotlin.math.ln
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Pure on-device recommendation engine (zero secrets, zero external AI service, zero hallucinations).
 * Ranks verified IGDB catalog candidates using weighted signals from the user's Steam playtime,
 * Favorites, and custom Library categories, with diversity caps and human-readable reasons.
 */
object RecommendationEngine {

    data class SeedGame(
        val title: String,
        val normalizedKey: String,
        val genres: List<String>,
        val weight: Double,
        val steamHours: Int = 0,
        val isSteamRecent: Boolean = false
    )

    data class TasteProfile(
        val hasSignals: Boolean,
        val hasLibrarySignals: Boolean,
        val hasSteamSignals: Boolean,
        val hasSteamPlaytime: Boolean,
        val normalizedGenreWeights: Map<String, Double>,
        val topGenreNames: List<String>,
        val topSeeds: List<SeedGame>
    )

    data class RecommendationInput(
        val libraryGames: List<LibraryGame> = emptyList(),
        val steamOwnedGames: List<SteamOwnedGame> = emptyList(),
        val cachedGamesByTitleKey: Map<String, GameSummary> = emptyMap(),
        val seedSimilarGames: Map<String, List<GameSummary>> = emptyMap(),
        val candidates: List<GameSummary> = emptyList(),
        val todayIso: String = LocalDate.now().toString(),
        val currentYear: Int = LocalDate.now().year,
        val minReleaseYear: Int = LocalDate.now().year - 8,
        val maxResults: Int = 12
    )

    data class RecommendationOutput(
        val hasSignals: Boolean,
        val subtitle: String,
        val items: List<RecommendedGame>
    )

    private val FRANCHISE_STOP_WORDS = setOf("the", "a", "an", "super", "grand", "dark", "elder", "final")

    fun buildTasteProfile(input: RecommendationInput): TasteProfile {
        val libraryWithSignal = input.libraryGames.filter { it.isFavorite || it.categoryIds.isNotEmpty() }
        val hasLibrary = libraryWithSignal.isNotEmpty()
        val hasSteam = input.steamOwnedGames.isNotEmpty()
        val hasSteamPlaytime = input.steamOwnedGames.any { it.playtimeForeverMin > 0 || it.playtime2WeeksMin > 0 }
        val hasSignals = hasLibrary || hasSteam

        val seedByKey = mutableMapOf<String, SeedGame>()

        fun accumulate(title: String, genres: List<String>, addWeight: Double, steamHours: Int = 0, isSteamRecent: Boolean = false) {
            val key = normalizeGameTitleKey(title)
            if (key.isEmpty()) return
            val existing = seedByKey[key]
            if (existing == null) {
                seedByKey[key] = SeedGame(
                    title = title,
                    normalizedKey = key,
                    genres = genres.distinct(),
                    weight = addWeight,
                    steamHours = steamHours,
                    isSteamRecent = isSteamRecent
                )
            } else {
                seedByKey[key] = existing.copy(
                    genres = (existing.genres + genres).distinct(),
                    weight = existing.weight + addWeight,
                    steamHours = maxOf(existing.steamHours, steamHours),
                    isSteamRecent = existing.isSteamRecent || isSteamRecent
                )
            }
        }

        libraryWithSignal.forEach { lib ->
            var w = 0.0
            if (lib.isFavorite) w += 3.0
            if (lib.categoryIds.isNotEmpty()) w += 2.0
            accumulate(lib.game.title, lib.game.genres, w)
        }

        input.steamOwnedGames.forEach { owned ->
            val key = normalizeGameTitleKey(owned.name)
            val hoursFloat = owned.playtimeForeverMin / 60.0
            var w = if (owned.playtimeForeverMin > 0) {
                min(4.5, 1.0 + ln(1.0 + hoursFloat))
            } else {
                0.5
            }
            val recent = owned.playtime2WeeksMin > 0
            if (recent) w += 1.5
            val genres = input.cachedGamesByTitleKey[key]?.genres.orEmpty()
            accumulate(
                title = owned.name,
                genres = genres,
                addWeight = w,
                steamHours = hoursFloat.roundToInt(),
                isSteamRecent = recent
            )
        }

        val rawGenreScores = mutableMapOf<String, Double>()
        seedByKey.values.forEach { seed ->
            seed.genres.forEach { genre ->
                val clean = genre.trim()
                if (clean.isNotEmpty()) {
                    rawGenreScores[clean] = (rawGenreScores[clean] ?: 0.0) + seed.weight
                }
            }
        }

        val maxGenre = rawGenreScores.values.maxOrNull()?.takeIf { it > 0.0 } ?: 1.0
        val normalizedGenres = rawGenreScores.entries
            .sortedByDescending { it.value }
            .associate { it.key to (it.value / maxGenre) }

        val topSeeds = seedByKey.values
            .sortedByDescending { it.weight }
            .take(8)

        return TasteProfile(
            hasSignals = hasSignals,
            hasLibrarySignals = hasLibrary,
            hasSteamSignals = hasSteam,
            hasSteamPlaytime = hasSteamPlaytime,
            normalizedGenreWeights = normalizedGenres,
            topGenreNames = normalizedGenres.keys.take(4),
            topSeeds = topSeeds
        )
    }

    fun recommend(input: RecommendationInput): RecommendationOutput {
        val profile = buildTasteProfile(input)
        val subtitle = buildSubtitle(profile)
        if (!profile.hasSignals) {
            return RecommendationOutput(hasSignals = false, subtitle = subtitle, items = emptyList())
        }

        val excludedIds = input.libraryGames
            .filter { it.isFavorite || it.categoryIds.isNotEmpty() }
            .map { it.game.id }
            .toSet()

        val excludedKeys = buildSet {
            input.libraryGames
                .filter { it.isFavorite || it.categoryIds.isNotEmpty() }
                .forEach { add(normalizeGameTitleKey(it.game.title)) }
            input.steamOwnedGames
                .forEach { add(normalizeGameTitleKey(it.name)) }
        }.filter { it.isNotEmpty() }.toSet()

        // Track seed source for IGDB similarGames candidates
        val seedSourceByTitleKey = mutableMapOf<String, String>()
        val mergedPool = mutableListOf<GameSummary>()
        input.seedSimilarGames.forEach { (seedTitle, sims) ->
            sims.forEach { sim ->
                val simKey = normalizeGameTitleKey(sim.title)
                if (simKey.isNotEmpty() && !seedSourceByTitleKey.containsKey(simKey)) {
                    seedSourceByTitleKey[simKey] = seedTitle
                }
                mergedPool.add(sim)
            }
        }
        mergedPool.addAll(input.candidates)

        val releasedPool = mergedPool
            .distinctBy { it.id }
            .filterNot { excludedIds.contains(it.id) }
            .filterNot { excludedKeys.contains(normalizeGameTitleKey(it.title)) }
            .filter { isAlreadyReleased(it, input.todayIso, input.currentYear) }
            .distinctBy { normalizeGameTitleKey(it.title) }

        // Prefer modern titles (e.g. last ~8 years); widen gently only if pool is too sparse (< 4 games)
        val modernCandidates = releasedPool.filter { isModernEnough(it, input.minReleaseYear) }
        val uniqueCandidates = if (modernCandidates.size >= 4) {
            modernCandidates
        } else {
            val widened = releasedPool.filter { isModernEnough(it, input.minReleaseYear - 4) }
            if (widened.isNotEmpty()) widened else releasedPool
        }

        val genreLookupLower = profile.normalizedGenreWeights.entries
            .associate { it.key.lowercase(Locale.US) to (it.key to it.value) }

        val steamSeedsWithGenres = profile.topSeeds
            .filter { it.steamHours >= 1 && it.genres.isNotEmpty() }
            .sortedByDescending { it.weight }

        val scored = uniqueCandidates.map { game ->
            val titleKey = normalizeGameTitleKey(game.title)
            val similarSeedTitle = seedSourceByTitleKey[titleKey]

            val matchedGenres = game.genres.mapNotNull { g ->
                genreLookupLower[g.trim().lowercase(Locale.US)]
            }.sortedByDescending { it.second }

            val genreScore = if (matchedGenres.isEmpty()) {
                0.0
            } else {
                val best = matchedGenres.first().second
                val avg = matchedGenres.sumOf { it.second } / game.genres.size.coerceAtLeast(1)
                50.0 * (0.65 * best + 0.35 * avg)
            }

            val qualityScore = ((game.displayRating ?: 65.0).coerceIn(0.0, 100.0) / 100.0) * 22.0
            val similarityBonus = if (similarSeedTitle != null) 18.0 else 0.0
            val year = game.releaseYear
            val freshnessBonus = when {
                year == null -> 0.0
                year >= input.currentYear - 1 -> 14.0
                year >= input.currentYear - 3 -> 10.0
                year >= input.currentYear - 5 -> 6.0
                year >= input.currentYear - 8 -> 2.0
                else -> 0.0
            }

            val totalScore = genreScore + qualityScore + similarityBonus + freshnessBonus
            val reason = buildReason(
                game = game,
                similarSeedTitle = similarSeedTitle,
                matchedGenreNames = matchedGenres.map { it.first },
                steamSeedsWithGenres = steamSeedsWithGenres
            )
            RecommendedGame(game = game, score = totalScore, reason = reason)
        }.sortedByDescending { it.score }

        val diverse = applyDiversityCap(scored, input.maxResults.coerceAtLeast(1))
        return RecommendationOutput(hasSignals = true, subtitle = subtitle, items = diverse)
    }

    private fun buildSubtitle(profile: TasteProfile): String = when {
        !profile.hasSignals -> "Personalized from your Steam library, favorites & saved games"
        profile.hasSteamSignals && profile.hasLibrarySignals && profile.hasSteamPlaytime ->
            "Generated from your Steam playtime, favorites & lists"
        profile.hasSteamSignals && profile.hasLibrarySignals ->
            "Generated from your Steam library, favorites & lists"
        profile.hasSteamSignals && profile.hasSteamPlaytime ->
            "Generated from your Steam playtime & recent activity"
        profile.hasSteamSignals ->
            "Generated from your Steam library activity"
        else ->
            "Generated from your favorites & saved lists"
    }

    private fun buildReason(
        game: GameSummary,
        similarSeedTitle: String?,
        matchedGenreNames: List<String>,
        steamSeedsWithGenres: List<SeedGame>
    ): String {
        if (!similarSeedTitle.isNullOrBlank()) {
            return "Similar to $similarSeedTitle"
        }
        val candidateGenresLower = game.genres.map { it.trim().lowercase(Locale.US) }.toSet()
        val matchingSteamSeed = steamSeedsWithGenres.firstOrNull { seed ->
            seed.genres.any { it.trim().lowercase(Locale.US) in candidateGenresLower }
        }
        if (matchingSteamSeed != null && matchingSteamSeed.steamHours >= 1) {
            return "Because you played ${matchingSteamSeed.title} (${matchingSteamSeed.steamHours}h)"
        }
        return when {
            matchedGenreNames.size >= 2 -> "Based on your ${matchedGenreNames[0]} & ${matchedGenreNames[1]} activity"
            matchedGenreNames.size == 1 -> "Matches your ${matchedGenreNames[0]} activity"
            else -> "Top-rated pick for you"
        }
    }

    private fun applyDiversityCap(
        sorted: List<RecommendedGame>,
        maxResults: Int
    ): List<RecommendedGame> {
        val selected = mutableListOf<RecommendedGame>()
        val deferred = mutableListOf<RecommendedGame>()
        val genreCounts = mutableMapOf<String, Int>()
        val prefixCounts = mutableMapOf<String, Int>()

        for (item in sorted) {
            if (selected.size >= maxResults) break
            val primaryGenre = item.game.genres.firstOrNull()?.trim()?.lowercase(Locale.US).orEmpty()
            val prefix = franchisePrefix(item.game.title)
            val genreOk = primaryGenre.isEmpty() || (genreCounts[primaryGenre] ?: 0) < 4
            val prefixOk = prefix.isEmpty() || (prefixCounts[prefix] ?: 0) < 2
            if (genreOk && prefixOk) {
                selected.add(item)
                if (primaryGenre.isNotEmpty()) genreCounts[primaryGenre] = (genreCounts[primaryGenre] ?: 0) + 1
                if (prefix.isNotEmpty()) prefixCounts[prefix] = (prefixCounts[prefix] ?: 0) + 1
            } else {
                deferred.add(item)
            }
        }
        // Fill remaining slots only if strict diversity left fewer items than requested
        for (item in deferred) {
            if (selected.size >= maxResults) break
            selected.add(item)
        }
        return selected
    }

    private val ISO_DATE_REGEX = Regex("^\\d{4}-\\d{2}-\\d{2}$")

    private fun isAlreadyReleased(game: GameSummary, todayIso: String, currentYear: Int): Boolean {
        val rawDate = game.releaseDate.trim()
        if (rawDate.isEmpty() || rawDate.equals("TBA", ignoreCase = true)) return false
        if (ISO_DATE_REGEX.matches(rawDate) && rawDate > todayIso) return false
        val year = game.releaseYear
        if (year != null && year > currentYear) return false
        return true
    }

    private fun isModernEnough(game: GameSummary, minReleaseYear: Int): Boolean {
        val year = game.releaseYear ?: return false
        return year >= minReleaseYear
    }

    private fun franchisePrefix(title: String): String {
        val base = title.substringBefore(":").substringBefore(" - ").trim()
        val tokens = normalizeGameTitleKey(base).split(" ").filter { it.isNotEmpty() }
        val meaningful = tokens.firstOrNull { it !in FRANCHISE_STOP_WORDS && !it.all(Char::isDigit) }.orEmpty()
        return if (meaningful.length >= 4) meaningful else ""
    }
}
