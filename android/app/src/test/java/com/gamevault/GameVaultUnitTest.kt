package com.gamevault

import com.gamevault.core.model.GameSummary
import com.gamevault.core.model.SearchSort
import com.gamevault.core.network.DirectIgdbClient
import com.gamevault.core.network.DynamicBaseUrlInterceptor
import com.gamevault.core.network.GameSummaryDto
import com.gamevault.core.network.toDomain
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GameVaultUnitTest {

    @Test
    fun normalizeBaseUrlAddsSchemeAndTrailingSlash() {
        assertEquals(
            "http://10.0.2.2:8095/",
            DynamicBaseUrlInterceptor.normalizeBaseUrl("10.0.2.2:8095")
        )
        assertEquals(
            "https://api.example.com/",
            DynamicBaseUrlInterceptor.normalizeBaseUrl("https://api.example.com/")
        )
    }

    @Test
    fun dtoMapsAndPrefersAggregatedRating() {
        val dto = GameSummaryDto(
            id = 42,
            title = "Test Game",
            coverUrl = "http://10.0.2.2:8095/api/v1/mock-art/42/cover.svg",
            rating = 88.0,
            aggregatedRating = 91.5,
            releaseDate = "2026-05-01",
            releaseYear = 2026,
            genres = listOf("RPG"),
            platforms = listOf("PC", "PS5")
        )
        val model: GameSummary = dto.toDomain()
        assertEquals(91.5, model.displayRating ?: 0.0, 0.001)
        assertEquals("RPG", model.genres.first())
    }

    @Test
    fun directClientFallsBackToMockWhenUnconfigured() = runBlocking {
        val client = DirectIgdbClient(clientId = "", clientSecret = "")
        assertEquals("MOCK", client.activeMode())
        val health = client.health()
        assertEquals("ok", health.status)
        assertEquals("MOCK", health.mode)
        val feed = client.discover()
        assertTrue(feed.trending.isNotEmpty())
        val search = client.search("elden", null, null, null, SearchSort.POPULAR, 0, 10)
        assertEquals("Elden Ring", search.items.first().title)
    }
}
