package com.gamevault

import com.gamevault.core.model.normalizeGameTitleKey
import com.gamevault.core.network.SteamLibraryClient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SteamLibraryClientTest {

    @Test
    fun parseSteamIdOrVanity_parsesId64ProfilesUrlVanityUrlAndBareName() {
        val id64 = SteamLibraryClient.parseSteamIdOrVanity("76561198000000001")
        assertTrue(id64 is SteamLibraryClient.ParsedSteamInput.SteamId64)
        assertEquals("76561198000000001", (id64 as SteamLibraryClient.ParsedSteamInput.SteamId64).id)

        val prof = SteamLibraryClient.parseSteamIdOrVanity("https://steamcommunity.com/profiles/76561198000000002/")
        assertEquals("76561198000000002", (prof as SteamLibraryClient.ParsedSteamInput.SteamId64).id)

        val vanityUrl = SteamLibraryClient.parseSteamIdOrVanity("https://steamcommunity.com/id/my_gamer_tag/")
        assertEquals("my_gamer_tag", (vanityUrl as SteamLibraryClient.ParsedSteamInput.Vanity).name)

        val bare = SteamLibraryClient.parseSteamIdOrVanity("my_gamer_tag")
        assertEquals("my_gamer_tag", (bare as SteamLibraryClient.ParsedSteamInput.Vanity).name)

        assertNull(SteamLibraryClient.parseSteamIdOrVanity("   "))
    }

    @Test
    fun parseVanityJson_handlesSuccessAndFailure() {
        assertEquals(
            "76561198000000003",
            SteamLibraryClient.parseVanityJson("""{"response":{"steamid":"76561198000000003","success":1}}""")
        )
        assertNull(SteamLibraryClient.parseVanityJson("""{"response":{"success":42,"message":"No match"}}"""))
    }

    @Test
    fun parseOwnedGamesJson_extractsPlaytimeAndLastPlayed() {
        val json = """
            {
              "response": {
                "game_count": 2,
                "games": [
                  {"appid": 1245620, "name": "ELDEN RING", "playtime_forever": 8550, "playtime_2weeks": 320, "rtime_last_played": 1766000000, "img_icon_url": "abc123"},
                  {"appid": 730, "name": "Counter-Strike 2", "playtime_forever": 45, "rtime_last_played": 0}
                ]
              }
            }
        """.trimIndent()
        val games = SteamLibraryClient.parseOwnedGamesJson(json)
        assertEquals(2, games.size)
        assertEquals("1245620", games[0].appId)
        assertEquals(8550, games[0].playtimeForeverMin)
        assertEquals(320, games[0].playtime2WeeksMin)
        assertEquals("elden ring", normalizeGameTitleKey(games[0].name))
        assertEquals("730", games[1].appId)
        assertEquals(0L, games[1].lastPlayedEpochSec)
    }

    @Test
    fun parseAchievementsJson_countsUnlockedAndTotal() {
        val json = """
            {
              "playerstats": {
                "success": true,
                "achievements": [
                  {"apiname": "a1", "achieved": 1},
                  {"apiname": "a2", "achieved": 0},
                  {"apiname": "a3", "achieved": 1}
                ]
              }
            }
        """.trimIndent()
        val ach = SteamLibraryClient.parseAchievementsJson(json)
        assertNotNull(ach)
        assertEquals(2, ach!!.unlocked)
        assertEquals(3, ach.total)
        assertNull(SteamLibraryClient.parseAchievementsJson("""{"playerstats":{"success":false}}"""))
    }

    @Test
    fun posterCandidates_includesVerticalCapsuleAndHeaderWithoutTinyIcon() {
        val g = com.gamevault.core.model.SteamOwnedGame(appId = "730", name = "Counter-Strike 2", iconHash = "abc123")
        val list = g.posterCandidates
        assertEquals(6, list.size)
        assertTrue(list[0].contains("library_600x900.jpg"))
        assertTrue(list[2].contains("capsule_616x353.jpg"))
        assertTrue(list[4].contains("header.jpg"))
        assertTrue(list.none { it.contains("abc123.jpg") })
    }

    @Test
    fun parseStoreBrowseAssetsJson_resolvesHashedAndLegacyVerticalPosters() {
        val json = """
            {
              "response": {
                "store_items": [
                  {
                    "appid": 3059520,
                    "assets": {
                      "asset_url_format": "steam/apps/3059520/${'$'}{FILENAME}?t=1786646076",
                      "library_capsule": "660d69e1717e93fcabc23f85100d123892ace85c/library_capsule.jpg",
                      "header_2x": "76dc8ac45f1bd6dec26e04434ca1c8814e7bb330/header_2x.jpg"
                    }
                  },
                  {
                    "appid": 730,
                    "assets": {
                      "asset_url_format": "steam/apps/730/${'$'}{FILENAME}?t=1793054556",
                      "library_capsule": "library_600x900.jpg",
                      "main_capsule_2x": "6328493f/capsule_616x353_2x.jpg"
                    }
                  }
                ]
              }
            }
        """.trimIndent()
        val assets = SteamLibraryClient.parseStoreBrowseAssetsJson(json)
        assertEquals(2, assets.size)
        assertEquals(
            "https://shared.akamai.steamstatic.com/store_item_assets/steam/apps/3059520/660d69e1717e93fcabc23f85100d123892ace85c/library_capsule.jpg?t=1786646076",
            assets["3059520"]?.first
        )
        assertEquals(
            "https://shared.akamai.steamstatic.com/store_item_assets/steam/apps/730/library_600x900.jpg?t=1793054556",
            assets["730"]?.first
        )
    }
}
