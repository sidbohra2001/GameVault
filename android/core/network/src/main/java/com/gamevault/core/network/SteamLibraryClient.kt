package com.gamevault.core.network

import com.gamevault.core.model.SteamAccountProfile
import com.gamevault.core.model.SteamAchievementsSummary
import com.gamevault.core.model.SteamOwnedGame
import com.google.gson.JsonParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import java.util.concurrent.TimeUnit

/**
 * Direct standalone Steam Web API client for personal on-device library sync.
 * Uses only the user's own locally encrypted Steam Web API Key and never logs keys or URLs.
 */
class SteamLibraryClient(
    private val okHttp: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()
) {
    sealed class ParsedSteamInput {
        data class SteamId64(val id: String) : ParsedSteamInput()
        data class Vanity(val name: String) : ParsedSteamInput()
    }

    data class SteamSyncResult(
        val profile: SteamAccountProfile,
        val ownedGames: List<SteamOwnedGame>
    )

    data class SteamBasicMetadata(
        val shortDescription: String = "",
        val headerImage: String = "",
        val developers: List<String> = emptyList(),
        val publishers: List<String> = emptyList(),
        val genres: List<String> = emptyList(),
        val releaseDate: String = "TBA"
    )

    companion object {
        private const val API_BASE = "https://api.steampowered.com"
        private val STEAM_ID64_REGEX = Regex("^\\d{17}$")
        private val PROFILES_URL_REGEX = Regex("steamcommunity\\.com/profiles/(\\d{17})", RegexOption.IGNORE_CASE)
        private val VANITY_URL_REGEX = Regex("steamcommunity\\.com/id/([^/?#]+)", RegexOption.IGNORE_CASE)

        fun parseSteamIdOrVanity(raw: String): ParsedSteamInput? {
            val clean = raw.trim()
            if (clean.isEmpty()) return null
            if (STEAM_ID64_REGEX.matches(clean)) return ParsedSteamInput.SteamId64(clean)
            PROFILES_URL_REGEX.find(clean)?.groupValues?.getOrNull(1)?.let {
                return ParsedSteamInput.SteamId64(it)
            }
            VANITY_URL_REGEX.find(clean)?.groupValues?.getOrNull(1)?.trim()?.takeIf { it.isNotEmpty() }?.let {
                return ParsedSteamInput.Vanity(it)
            }
            // Treat bare alphanumeric/slug string as a Steam custom URL vanity name
            val stripped = clean.trim('/')
            return if (stripped.isNotEmpty() && !stripped.contains("/")) {
                ParsedSteamInput.Vanity(stripped)
            } else null
        }

        fun parseVanityJson(json: String): String? {
            val root = runCatching { JsonParser.parseString(json) }.getOrNull()
                ?.takeIf { it.isJsonObject }?.asJsonObject ?: return null
            val response = root.get("response")?.takeIf { it.isJsonObject }?.asJsonObject ?: return null
            val success = response.get("success")?.takeIf { it.isJsonPrimitive }?.asInt ?: return null
            if (success != 1) return null
            return response.get("steamid")?.takeIf { it.isJsonPrimitive }?.asString?.takeIf { STEAM_ID64_REGEX.matches(it) }
        }

        fun parsePlayerSummaryJson(steamId64: String, json: String): SteamAccountProfile {
            val root = runCatching { JsonParser.parseString(json) }.getOrNull()
                ?.takeIf { it.isJsonObject }?.asJsonObject
            val players = root?.get("response")?.takeIf { it.isJsonObject }?.asJsonObject
                ?.get("players")?.takeIf { it.isJsonArray }?.asJsonArray
            val p = players?.firstOrNull()?.takeIf { it.isJsonObject }?.asJsonObject
            val name = p?.get("personaname")?.takeIf { it.isJsonPrimitive }?.asString.orEmpty()
                .ifBlank { "Steam User" }
            val avatar = p?.get("avatarfull")?.takeIf { it.isJsonPrimitive }?.asString.orEmpty()
                .ifBlank { p?.get("avatarmedium")?.takeIf { it.isJsonPrimitive }?.asString.orEmpty() }
            val profileUrl = p?.get("profileurl")?.takeIf { it.isJsonPrimitive }?.asString.orEmpty()
                .ifBlank { "https://steamcommunity.com/profiles/$steamId64/" }
            return SteamAccountProfile(steamId64, name, avatar, profileUrl)
        }

        fun parseOwnedGamesJson(json: String): List<SteamOwnedGame> {
            val root = runCatching { JsonParser.parseString(json) }.getOrNull()
                ?.takeIf { it.isJsonObject }?.asJsonObject ?: return emptyList()
            val response = root.get("response")?.takeIf { it.isJsonObject }?.asJsonObject ?: return emptyList()
            val gamesArr = response.get("games")?.takeIf { it.isJsonArray }?.asJsonArray ?: return emptyList()
            return gamesArr.mapNotNull { el ->
                val obj = el.takeIf { it.isJsonObject }?.asJsonObject ?: return@mapNotNull null
                val appId = obj.get("appid")?.takeIf { it.isJsonPrimitive }?.asString ?: return@mapNotNull null
                val name = obj.get("name")?.takeIf { it.isJsonPrimitive }?.asString?.trim().orEmpty()
                if (name.isEmpty()) return@mapNotNull null
                val forever = obj.get("playtime_forever")?.takeIf { it.isJsonPrimitive }?.runCatching { asInt }?.getOrDefault(0) ?: 0
                val twoWeeks = obj.get("playtime_2weeks")?.takeIf { it.isJsonPrimitive }?.runCatching { asInt }?.getOrDefault(0) ?: 0
                val lastPlayed = obj.get("rtime_last_played")?.takeIf { it.isJsonPrimitive }?.runCatching { asLong }?.getOrDefault(0L) ?: 0L
                val iconHash = obj.get("img_icon_url")?.takeIf { it.isJsonPrimitive }?.asString.orEmpty()
                SteamOwnedGame(
                    appId = appId,
                    name = name,
                    playtimeForeverMin = forever.coerceAtLeast(0),
                    playtime2WeeksMin = twoWeeks.coerceAtLeast(0),
                    lastPlayedEpochSec = lastPlayed.coerceAtLeast(0L),
                    iconHash = iconHash
                )
            }
        }

        fun parseAchievementsJson(json: String): SteamAchievementsSummary? {
            val root = runCatching { JsonParser.parseString(json) }.getOrNull()
                ?.takeIf { it.isJsonObject }?.asJsonObject ?: return null
            val stats = root.get("playerstats")?.takeIf { it.isJsonObject }?.asJsonObject ?: return null
            if (stats.get("success")?.takeIf { it.isJsonPrimitive }?.asBoolean != true) return null
            val arr = stats.get("achievements")?.takeIf { it.isJsonArray }?.asJsonArray ?: return null
            if (arr.size() == 0) return null
            var unlocked = 0
            arr.forEach { el ->
                val obj = el.takeIf { it.isJsonObject }?.asJsonObject ?: return@forEach
                val achieved = obj.get("achieved")?.takeIf { it.isJsonPrimitive }?.runCatching { asInt }?.getOrDefault(0) ?: 0
                if (achieved == 1) unlocked += 1
            }
            return SteamAchievementsSummary(unlocked = unlocked, total = arr.size())
        }

        /**
         * Parses Valve's IStoreBrowseService/GetItems/v1 response into exact hashed CDN URLs
         * (works for 2025/2026+ Steam games whose unhashed library_600x900.jpg returns 404).
         * Returns map of appId -> (verticalPosterUrl, landscapeHeaderUrl).
         */
        fun parseStoreBrowseAssetsJson(json: String): Map<String, Pair<String, String>> {
            val out = mutableMapOf<String, Pair<String, String>>()
            val root = runCatching { JsonParser.parseString(json) }.getOrNull()
                ?.takeIf { it.isJsonObject }?.asJsonObject ?: return out
            val items = root.get("response")?.takeIf { it.isJsonObject }?.asJsonObject
                ?.get("store_items")?.takeIf { it.isJsonArray }?.asJsonArray ?: return out
            val cdnBase = "https://shared.akamai.steamstatic.com/store_item_assets/"
            items.forEach { el ->
                val obj = el.takeIf { it.isJsonObject }?.asJsonObject ?: return@forEach
                val appId = obj.get("appid")?.takeIf { it.isJsonPrimitive }?.asString
                    ?: obj.get("id")?.takeIf { it.isJsonPrimitive }?.asString
                    ?: return@forEach
                val assets = obj.get("assets")?.takeIf { it.isJsonObject }?.asJsonObject ?: return@forEach
                val fmt = assets.get("asset_url_format")?.takeIf { it.isJsonPrimitive }?.asString
                    ?: return@forEach

                fun resolve(vararg keys: String): String {
                    for (k in keys) {
                        val file = assets.get(k)?.takeIf { it.isJsonPrimitive }?.asString.orEmpty()
                        if (file.isNotBlank()) {
                            return cdnBase + fmt.replace("\${FILENAME}", file)
                        }
                    }
                    return ""
                }

                val vertical = resolve("library_capsule", "library_capsule_2x")
                val header = resolve("main_capsule_2x", "main_capsule", "header_2x", "header")
                if (vertical.isNotBlank() || header.isNotBlank()) {
                    out[appId] = vertical to header
                }
            }
            return out
        }
    }

    suspend fun syncAccountAndLibrary(
        apiKey: String,
        steamIdInput: String,
        onProgress: (synced: Int, total: Int, stage: String) -> Unit = { _, _, _ -> }
    ): SteamSyncResult = withContext(Dispatchers.IO) {
        val cleanKey = apiKey.trim()
        require(cleanKey.isNotEmpty()) { "Steam API key is required" }
        val parsed = parseSteamIdOrVanity(steamIdInput)
            ?: throw IllegalArgumentException("Enter a valid SteamID64 or Steam profile URL")

        onProgress(0, 0, "Connecting to Steam…")
        val steamId64 = when (parsed) {
            is ParsedSteamInput.SteamId64 -> parsed.id
            is ParsedSteamInput.Vanity -> resolveVanityUrl(cleanKey, parsed.name)
        }

        onProgress(0, 0, "Loading Steam profile…")
        val profile = fetchPlayerSummary(cleanKey, steamId64)
        onProgress(0, 0, "Fetching owned games…")
        val rawGames = fetchOwnedGames(cleanKey, steamId64)
        // Batch-resolve exact hashed vertical posters via IStoreBrowseService (zero extra API key needed!)
        onProgress(0, rawGames.size, "Loading game posters…")
        val assetsByAppId = fetchStoreAssetsBatch(rawGames.map { it.appId })
        val ownedGames = rawGames.map { g ->
            val asset = assetsByAppId[g.appId]
            if (asset != null) {
                g.copy(resolvedPosterUrl = asset.first, resolvedHeaderUrl = asset.second)
            } else g
        }
        SteamSyncResult(profile = profile, ownedGames = ownedGames)
    }

    private fun fetchStoreAssetsBatch(appIds: List<String>): Map<String, Pair<String, String>> {
        val numericIds = appIds.mapNotNull { it.toLongOrNull() }.distinct()
        if (numericIds.isEmpty()) return emptyMap()
        val combined = mutableMapOf<String, Pair<String, String>>()
        numericIds.chunked(50).forEach { chunk ->
            val idsJson = chunk.joinToString(",") { """{"appid":$it}""" }
            val inputJson = """{"ids":[$idsJson],"context":{"language":"english","country_code":"US"},"data_request":{"include_assets":true}}"""
            val url = "$API_BASE/IStoreBrowseService/GetItems/v1/".toHttpUrl().newBuilder()
                .addQueryParameter("input_json", inputJson)
                .build()
            runCatching {
                val req = Request.Builder()
                    .url(url)
                    .header("User-Agent", "GameVault-Android/1.0")
                    .header("Accept", "application/json")
                    .build()
                okHttp.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) return@use
                    val body = resp.body?.string().orEmpty()
                    combined.putAll(parseStoreBrowseAssetsJson(body))
                }
            }
        }
        return combined
    }

    /** Lightweight metadata fallback from Steam Store when an owned app is missing from IGDB. */
    suspend fun fetchBasicMetadata(appId: String): SteamBasicMetadata? = withContext(Dispatchers.IO) {
        val id = appId.trim()
        if (id.isEmpty()) return@withContext null
        val url = "https://store.steampowered.com/api/appdetails?appids=$id&l=english"
        runCatching {
            val req = Request.Builder()
                .url(url)
                .header("User-Agent", "GameVault-Android/1.0")
                .header("Accept", "application/json")
                .build()
            okHttp.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use null
                val body = resp.body?.string().orEmpty()
                val root = JsonParser.parseString(body).takeIf { it.isJsonObject }?.asJsonObject ?: return@use null
                val appObj = root.get(id)?.takeIf { it.isJsonObject }?.asJsonObject ?: return@use null
                if (appObj.get("success")?.takeIf { it.isJsonPrimitive }?.asBoolean != true) return@use null
                val data = appObj.get("data")?.takeIf { it.isJsonObject }?.asJsonObject ?: return@use null
                val shortDesc = data.get("short_description")?.takeIf { it.isJsonPrimitive }?.asString.orEmpty()
                val header = data.get("header_image")?.takeIf { it.isJsonPrimitive }?.asString.orEmpty()
                val devs = data.get("developers")?.takeIf { it.isJsonArray }?.asJsonArray
                    ?.mapNotNull { it.takeIf { e -> e.isJsonPrimitive }?.asString } ?: emptyList()
                val pubs = data.get("publishers")?.takeIf { it.isJsonArray }?.asJsonArray
                    ?.mapNotNull { it.takeIf { e -> e.isJsonPrimitive }?.asString } ?: emptyList()
                val genres = data.get("genres")?.takeIf { it.isJsonArray }?.asJsonArray
                    ?.mapNotNull {
                        it.takeIf { e -> e.isJsonObject }?.asJsonObject
                            ?.get("description")?.takeIf { d -> d.isJsonPrimitive }?.asString
                    } ?: emptyList()
                val relDate = data.get("release_date")?.takeIf { it.isJsonObject }?.asJsonObject
                    ?.get("date")?.takeIf { it.isJsonPrimitive }?.asString.orEmpty().ifBlank { "TBA" }
                SteamBasicMetadata(shortDesc, header, devs, pubs, genres, relDate)
            }
        }.getOrNull()
    }

    suspend fun fetchAchievements(
        apiKey: String,
        steamId64: String,
        appId: String
    ): SteamAchievementsSummary? = withContext(Dispatchers.IO) {
        val cleanKey = apiKey.trim()
        if (cleanKey.isEmpty() || steamId64.isBlank() || appId.isBlank()) return@withContext null
        val url = "$API_BASE/ISteamUserStats/GetPlayerAchievements/v1/".toHttpUrl().newBuilder()
            .addQueryParameter("appid", appId.trim())
            .addQueryParameter("key", cleanKey)
            .addQueryParameter("steamid", steamId64.trim())
            .build()
        runCatching {
            val req = Request.Builder()
                .url(url)
                .header("User-Agent", "GameVault-Android/1.0")
                .header("Accept", "application/json")
                .build()
            okHttp.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use null
                parseAchievementsJson(resp.body?.string().orEmpty())
            }
        }.getOrNull()
    }

    private fun resolveVanityUrl(apiKey: String, vanityName: String): String {
        val url = "$API_BASE/ISteamUser/ResolveVanityURL/v1/".toHttpUrl().newBuilder()
            .addQueryParameter("key", apiKey)
            .addQueryParameter("vanityurl", vanityName)
            .build()
        val body = executeGet(url.toString(), "Steam profile lookup")
        return parseVanityJson(body)
            ?: throw IllegalStateException("Could not resolve Steam profile \"$vanityName\"")
    }

    private fun fetchPlayerSummary(apiKey: String, steamId64: String): SteamAccountProfile {
        val url = "$API_BASE/ISteamUser/GetPlayerSummaries/v2/".toHttpUrl().newBuilder()
            .addQueryParameter("key", apiKey)
            .addQueryParameter("steamids", steamId64)
            .build()
        val body = executeGet(url.toString(), "Steam profile summary")
        return parsePlayerSummaryJson(steamId64, body)
    }

    private fun fetchOwnedGames(apiKey: String, steamId64: String): List<SteamOwnedGame> {
        val url = "$API_BASE/IPlayerService/GetOwnedGames/v1/".toHttpUrl().newBuilder()
            .addQueryParameter("key", apiKey)
            .addQueryParameter("steamid", steamId64)
            .addQueryParameter("include_appinfo", "true")
            .addQueryParameter("include_played_free_games", "true")
            .build()
        val body = executeGet(url.toString(), "Steam owned games")
        return parseOwnedGamesJson(body)
    }

    private fun executeGet(url: String, opLabel: String): String {
        val req = Request.Builder()
            .url(url)
            .header("User-Agent", "GameVault-Android/1.0")
            .header("Accept", "application/json")
            .build()
        return okHttp.newCall(req).execute().use { resp ->
            when (resp.code) {
                401, 403 -> throw IOException("$opLabel unauthorized (HTTP ${resp.code}) — check your Steam API key")
                429 -> throw IOException("$opLabel rate-limited (HTTP 429)")
                !in 200..299 -> throw IOException("$opLabel failed (HTTP ${resp.code})")
            }
            resp.body?.string().orEmpty()
        }
    }
}
