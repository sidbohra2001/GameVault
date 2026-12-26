package com.gamevault

import com.gamevault.core.model.SearchSort
import com.gamevault.core.network.DirectIgdbClient
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GameVaultUnitTest {

    @Test
    fun directClientMocksWithoutCredsAndTogglesLiveMode() = runBlocking {
        val client = DirectIgdbClient(initialClientId = "", initialClientSecret = "")
        assertEquals("MOCK", client.activeMode())

        val health = client.health()
        assertEquals("ok", health.status)
        assertEquals("MOCK", health.mode)

        val feed = client.discover()
        assertTrue(feed.trending.isNotEmpty())

        val search = client.search("elden", null, null, null, SearchSort.POPULAR, 0, 10)
        assertEquals("Elden Ring", search.items.first().title)

        // Updating both creds switches to live-configured; clearing reverts to MOCK
        client.updateCredentials("dummy-id", "dummy-secret")
        assertEquals("LIVE", client.activeMode())
        client.clearCredentials()
        assertEquals("MOCK", client.activeMode())
    }
}
