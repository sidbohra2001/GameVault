package com.gamevault.core.network

import com.gamevault.core.model.GamePriceInfo
import com.gamevault.core.model.StoreDeal
import com.google.gson.JsonArray
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import java.text.Normalizer
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

/**
 * Free, zero-API-key CheapShark client for live PC game pricing, store comparison,
 * and recorded all-time lowest price.
 * Uses CheapShark's required descriptive User-Agent header and official deal redirect URLs.
 */
class CheapSharkClient(
    private val okHttp: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(12, TimeUnit.SECONDS)
        .build()
) {
    private data class CachedPrice(val value: GamePriceInfo?, val expiresAtMs: Long)

    private val baseUrl = "https://www.cheapshark.com/api/1.0"
    private val userAgent = "GameVault-Android/1.0"

    private val priceCache = ConcurrentHashMap<String, CachedPrice>()
    private val storeNames = ConcurrentHashMap<String, String>()
    private val storesMutex = Mutex()
    private val rateMutex = Mutex()
    @Volatile
    private var lastRequestMs: Long = 0L
    @Volatile
    private var rateLimitedUntilMs: Long = 0L
    @Volatile
    private var storesExpiresAtMs: Long = 0L

    companion object {
        private const val POSITIVE_TTL_MS = 30 * 60 * 1000L   // 30 min
        private const val NEGATIVE_TTL_MS = 10 * 60 * 1000L   // 10 min
        private const val STORES_TTL_MS = 24 * 60 * 60 * 1000L // 24 hr
        private const val MIN_GAP_DETAIL_MS = 650L
        private const val MIN_GAP_CARD_MS = 1_100L
        private const val COOLDOWN_ON_429_MS = 45_000L

        fun normalizeTitleKey(title: String): String {
            val noAccents = Normalizer.normalize(title, Normalizer.Form.NFD)
                .replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "")
            return noAccents.lowercase(Locale.US)
                .replace(Regex("[™®:]"), " ")
                .replace(Regex("[^a-z0-9\\s]"), "")
                .replace(Regex("\\s+"), " ")
                .trim()
        }

        fun pickBestMatchIndex(targetTitle: String, candidates: List<String>): Int? {
            if (candidates.isEmpty()) return null
            val targetKey = normalizeTitleKey(targetTitle)
            if (targetKey.isEmpty()) return 0

            // 1. Exact normalized match
            candidates.indexOfFirst { normalizeTitleKey(it) == targetKey }
                .takeIf { it >= 0 }?.let { return it }

            // 2. Avoid Deluxe/GOTY/Soundtrack/DLC mismatches when base game is requested
            val extraWords = listOf("deluxe", "edition", "bundle", "dlc", "soundtrack", "artbook", "season pass", "upgrade", "goty")
            val wantsExtra = extraWords.any { targetKey.contains(it) }
            val filteredIndices = candidates.indices.filter { idx ->
                val cKey = normalizeTitleKey(candidates[idx])
                cKey.contains(targetKey) && (wantsExtra || extraWords.none { cKey.contains(it) })
            }
            if (filteredIndices.isNotEmpty()) {
                return filteredIndices.minByOrNull { candidates[it].length }
            }

            // 3. Fallback to first result containing major tokens
            val targetTokens = targetKey.split(" ").filter { it.length > 1 }.toSet()
            if (targetTokens.isEmpty()) return null
            val best = candidates.indices.maxByOrNull { idx ->
                val cTokens = normalizeTitleKey(candidates[idx]).split(" ").toSet()
                targetTokens.intersect(cTokens).size
            } ?: return null
            val overlap = normalizeTitleKey(candidates[best]).split(" ").toSet().intersect(targetTokens).size
            return if (overlap == targetTokens.size) best else null
        }

        fun formatUsd(amount: Double): String =
            if (amount <= 0.0) "Free" else String.format(Locale.US, "$%.2f", amount)

        fun parseGameDetailJson(
            gameId: String,
            json: String,
            storeLookup: (String) -> String
        ): GamePriceInfo? {
            val root = runCatching { JsonParser.parseString(json) }.getOrNull()
                ?.takeIf { it.isJsonObject }?.asJsonObject ?: return null
            val info = root.get("info")?.takeIf { it.isJsonObject }?.asJsonObject ?: return null
            val title = info.get("title")?.takeIf { it.isJsonPrimitive }?.asString.orEmpty()
            val steamAppId = info.get("steamAppID")?.takeIf { it.isJsonPrimitive }?.asString?.takeIf { it.isNotBlank() }

            val cheapestEverObj = root.get("cheapestPriceEver")?.takeIf { it.isJsonObject }?.asJsonObject
            val cheapestEverPrice = cheapestEverObj?.get("price")?.takeIf { it.isJsonPrimitive }?.asString?.toDoubleOrNull()
            val cheapestEverDate = cheapestEverObj?.get("date")?.takeIf { it.isJsonPrimitive }?.asLong

            val dealsArray: JsonArray = root.get("deals")?.takeIf { it.isJsonArray }?.asJsonArray ?: JsonArray()
            val deals = dealsArray.mapNotNull { el ->
                if (!el.isJsonObject) return@mapNotNull null
                val obj: JsonObject = el.asJsonObject
                val storeId = obj.get("storeID")?.takeIf { !it.isJsonNull }?.asString.orEmpty()
                val dealId = obj.get("dealID")?.takeIf { !it.isJsonNull }?.asString.orEmpty()
                val price = obj.get("price")?.takeIf { !it.isJsonNull }?.asString?.toDoubleOrNull() ?: return@mapNotNull null
                val retail = obj.get("retailPrice")?.takeIf { !it.isJsonNull }?.asString?.toDoubleOrNull() ?: price
                val savingsRaw = obj.get("savings")?.takeIf { !it.isJsonNull }?.asString?.toDoubleOrNull() ?: 0.0
                StoreDeal(
                    storeId = storeId,
                    storeName = storeLookup(storeId),
                    price = price,
                    retailPrice = retail,
                    savingsPercent = savingsRaw.toInt().coerceIn(0, 100),
                    dealUrl = if (dealId.isNotBlank()) "https://www.cheapshark.com/redirect?dealID=$dealId" else ""
                )
            }.sortedBy { it.price }

            // Keep cheapestPriceEver even when there are no active deals so the history graph still renders
            if (deals.isEmpty() && cheapestEverPrice == null) return null
            val best = deals.firstOrNull()
            return GamePriceInfo(
                cheapSharkGameId = gameId,
                title = title,
                steamAppId = steamAppId,
                currentBestPrice = best?.price ?: cheapestEverPrice ?: 0.0,
                retailPrice = deals.maxOfOrNull { it.retailPrice } ?: best?.retailPrice ?: cheapestEverPrice ?: 0.0,
                bestSavingsPercent = best?.savingsPercent ?: 0,
                cheapestEverPrice = cheapestEverPrice,
                cheapestEverDateEpochSec = cheapestEverDate,
                deals = deals,
                hasActiveDeals = deals.isNotEmpty()
            )
        }
    }

    fun getCachedPrice(title: String): GamePriceInfo? {
        val key = normalizeTitleKey(title)
        val entry = priceCache[key] ?: return null
        return if (entry.expiresAtMs > System.currentTimeMillis()) entry.value else null
    }

    fun hasFreshCache(title: String): Boolean {
        val key = normalizeTitleKey(title)
        val entry = priceCache[key] ?: return false
        return entry.expiresAtMs > System.currentTimeMillis()
    }

    fun remainingCooldownMs(): Long =
        (rateLimitedUntilMs - System.currentTimeMillis()).coerceAtLeast(0L)

    private suspend fun awaitRateSlot(isBackgroundCard: Boolean): Boolean {
        return rateMutex.withLock {
            val now = System.currentTimeMillis()
            if (now < rateLimitedUntilMs) {
                return@withLock false
            }
            val gap = if (isBackgroundCard) MIN_GAP_CARD_MS else MIN_GAP_DETAIL_MS
            val waitMs = (lastRequestMs + gap) - now
            if (waitMs > 0) delay(waitMs)
            lastRequestMs = System.currentTimeMillis()
            true
        }
    }

    private fun noteRateLimited(retryAfterSec: Long?) {
        val cooldown = ((retryAfterSec ?: 45L).coerceIn(10L, 120L)) * 1000L
        rateLimitedUntilMs = System.currentTimeMillis() + maxOf(cooldown, COOLDOWN_ON_429_MS)
    }

    suspend fun fetchBestPriceForCard(title: String): GamePriceInfo? = withContext(Dispatchers.IO) {
        val key = normalizeTitleKey(title)
        if (key.isEmpty()) return@withContext null
        val now = System.currentTimeMillis()
        priceCache[key]?.let { if (it.expiresAtMs > now) return@withContext it.value }
        if (now < rateLimitedUntilMs) return@withContext null
        if (!awaitRateSlot(isBackgroundCard = true)) return@withContext null

        val result = runCatching {
            val match = searchBestGame(title) ?: return@runCatching null
            val price = match.cheapest
            val dealId = match.cheapestDealId
            GamePriceInfo(
                cheapSharkGameId = match.gameId,
                title = match.title,
                steamAppId = match.steamAppId,
                currentBestPrice = price,
                retailPrice = price,
                bestSavingsPercent = 0,
                cheapestEverPrice = null,
                cheapestEverDateEpochSec = null,
                deals = if (dealId.isNotBlank()) {
                    listOf(
                        StoreDeal(
                            storeId = "",
                            storeName = "Best PC Deal",
                            price = price,
                            retailPrice = price,
                            savingsPercent = 0,
                            dealUrl = "https://www.cheapshark.com/redirect?dealID=$dealId"
                        )
                    )
                } else emptyList()
            )
        }.getOrNull()

        if (System.currentTimeMillis() >= rateLimitedUntilMs) {
            priceCache[key] = CachedPrice(
                value = result,
                expiresAtMs = System.currentTimeMillis() + if (result != null) 15 * 60 * 1000L else NEGATIVE_TTL_MS
            )
        }
        result
    }

    data class PricingLookupResult(
        val info: GamePriceInfo?,
        val diagnostic: String? = null
    )

    suspend fun fetchDetailedPricingWithReason(title: String): PricingLookupResult = withContext(Dispatchers.IO) {
        val key = normalizeTitleKey(title)
        if (key.isEmpty()) return@withContext PricingLookupResult(null, "Empty game title")
        val now = System.currentTimeMillis()
        priceCache[key]?.let { cached ->
            if (cached.expiresAtMs > now && cached.value != null && cached.value.cheapestEverPrice != null) {
                return@withContext PricingLookupResult(cached.value)
            }
        }
        if (now < rateLimitedUntilMs) {
            return@withContext PricingLookupResult(null, "CheapShark rate-limited")
        }

        try {
            ensureStoresLoaded()
            if (!awaitRateSlot(isBackgroundCard = false)) {
                return@withContext PricingLookupResult(null, "CheapShark rate-limited")
            }
            var match = searchBestGameStrict(title)
            if (match == null && title.contains(":")) {
                if (!awaitRateSlot(isBackgroundCard = false)) {
                    return@withContext PricingLookupResult(null, "CheapShark rate-limited")
                }
                match = searchBestGameStrict(title.substringBefore(":").trim())
            }
            if (match == null) {
                val msg = "Not listed on CheapShark for \"$title\""
                return@withContext PricingLookupResult(null, msg)
            }
            if (!awaitRateSlot(isBackgroundCard = false)) {
                return@withContext PricingLookupResult(null, "CheapShark rate-limited")
            }
            val url = "$baseUrl/games".toHttpUrl().newBuilder()
                .addQueryParameter("id", match.gameId)
                .build()
            val body = getJsonStrict(url.toString())
            val info = parseGameDetailJson(match.gameId, body) { storeId ->
                storeNames[storeId] ?: fallbackStoreName(storeId)
            }
            if (info == null) {
                return@withContext PricingLookupResult(null, "CheapShark returned no deals/history for \"$title\"")
            }
            priceCache[key] = CachedPrice(info, System.currentTimeMillis() + POSITIVE_TTL_MS)
            PricingLookupResult(info)
        } catch (e: Exception) {
            PricingLookupResult(null, "CheapShark error: ${e.message ?: e.javaClass.simpleName}")
        }
    }

    suspend fun fetchDetailedPricing(title: String): GamePriceInfo? =
        fetchDetailedPricingWithReason(title).info

    private data class SearchMatch(
        val gameId: String,
        val title: String,
        val steamAppId: String?,
        val cheapest: Double,
        val cheapestDealId: String
    )

    private fun searchBestGame(title: String): SearchMatch? =
        runCatching { searchBestGameStrict(title) }.getOrNull()

    private fun searchBestGameStrict(title: String): SearchMatch? {
        val url = "$baseUrl/games".toHttpUrl().newBuilder()
            .addQueryParameter("title", title)
            .addQueryParameter("limit", "6")
            .build()
        val body = getJsonStrict(url.toString())
        val arr = JsonParser.parseString(body).asJsonArray
        val objects = arr.mapNotNull { if (it.isJsonObject) it.asJsonObject else null }
        val titles = objects.map { it.get("external")?.takeIf { e -> !e.isJsonNull }?.asString.orEmpty() }
        val bestIdx = pickBestMatchIndex(title, titles) ?: return null
        val obj = objects[bestIdx]
        val gameId = obj.get("gameID")?.takeIf { !it.isJsonNull }?.asString ?: return null
        val cheapest = obj.get("cheapest")?.takeIf { !it.isJsonNull }?.asString?.toDoubleOrNull() ?: return null
        val dealId = obj.get("cheapestDealID")?.takeIf { !it.isJsonNull }?.asString.orEmpty()
        val steamId = obj.get("steamAppID")?.takeIf { !it.isJsonNull }?.asString?.takeIf { it.isNotBlank() }
        return SearchMatch(gameId, titles[bestIdx], steamId, cheapest, dealId)
    }

    private suspend fun ensureStoresLoaded() {
        val now = System.currentTimeMillis()
        if (storeNames.isNotEmpty() && storesExpiresAtMs > now) return
        storesMutex.withLock {
            if (storeNames.isNotEmpty() && storesExpiresAtMs > System.currentTimeMillis()) return
            if (!awaitRateSlot(isBackgroundCard = false)) return
            val body = getJson("$baseUrl/stores") ?: return
            val arr = runCatching { JsonParser.parseString(body).asJsonArray }.getOrNull() ?: return
            arr.forEach { el ->
                if (!el.isJsonObject) return@forEach
                val obj = el.asJsonObject
                val id = obj.get("storeID")?.takeIf { !it.isJsonNull }?.asString ?: return@forEach
                val name = obj.get("storeName")?.takeIf { !it.isJsonNull }?.asString ?: return@forEach
                storeNames[id] = name
            }
            storesExpiresAtMs = System.currentTimeMillis() + STORES_TTL_MS
        }
    }

    private fun getJsonStrict(url: String): String {
        val req = Request.Builder()
            .url(url)
            .header("User-Agent", userAgent)
            .header("Accept", "application/json")
            .build()
        return okHttp.newCall(req).execute().use { resp ->
            if (resp.code == 429) {
                noteRateLimited(resp.header("Retry-After")?.toLongOrNull())
                throw IOException("HTTP 429 (rate limited)")
            }
            if (!resp.isSuccessful) {
                throw IOException("HTTP ${resp.code} ${resp.message}")
            }
            resp.body?.string() ?: throw IOException("Empty response body")
        }
    }

    private fun getJson(url: String): String? =
        runCatching { getJsonStrict(url) }.getOrNull()

    private fun fallbackStoreName(id: String): String = when (id) {
        "1" -> "Steam"
        "2" -> "GamersGate"
        "3" -> "GreenManGaming"
        "7" -> "GOG"
        "8" -> "Origin"
        "11" -> "Humble Store"
        "13" -> "Uplay"
        "15" -> "Fanatical"
        "21" -> "WinGameStore"
        "23" -> "GameBillet"
        "25" -> "Epic Games Store"
        "27" -> "Gamesplanet"
        "30" -> "IndieGala"
        "35" -> "DreamGame"
        else -> "Store #$id"
    }
}
