package com.gamevault.core.network

import com.gamevault.core.model.CurrencyOption
import com.gamevault.core.model.EpicFreeGame
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import java.time.Instant
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

/**
 * Public, zero-API-key Epic Games Store free-promotions client.
 * Uses Valve-independent official storefront JSON feed:
 * https://store-site-backend-static.ak.epicgames.com/freeGamesPromotions
 */
class EpicFreeGamesClient(
    private val okHttp: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(12, TimeUnit.SECONDS)
        .build()
) {
    private data class CachedList(val items: List<EpicFreeGame>, val expiresAtMs: Long)

    private val cache = ConcurrentHashMap<String, CachedList>()

    companion object {
        private const val TTL_MS = 30 * 60 * 1000L
        private const val FALLBACK_STORE_URL = "https://store.epicgames.com/en-US/free-games"

        fun parseFreeGamesJson(
            json: String,
            nowEpochMs: Long = System.currentTimeMillis()
        ): List<EpicFreeGame> {
            val root = runCatching { JsonParser.parseString(json) }.getOrNull()
                ?.takeIf { it.isJsonObject }?.asJsonObject ?: return emptyList()
            val elements = root.get("data")?.takeIf { it.isJsonObject }?.asJsonObject
                ?.get("Catalog")?.takeIf { it.isJsonObject }?.asJsonObject
                ?.get("searchStore")?.takeIf { it.isJsonObject }?.asJsonObject
                ?.get("elements")?.takeIf { it.isJsonArray }?.asJsonArray
                ?: return emptyList()

            val results = mutableListOf<EpicFreeGame>()
            elements.forEach { el ->
                val obj = el.takeIf { it.isJsonObject }?.asJsonObject ?: return@forEach
                val id = obj.optString("id")
                val title = obj.optString("title")
                if (id.isBlank() || title.isBlank()) return@forEach

                val promotions = obj.get("promotions")?.takeIf { it.isJsonObject }?.asJsonObject
                    ?: return@forEach

                val activeOffer = findZeroPriceOffer(promotions, "promotionalOffers", nowEpochMs, requireActive = true)
                val upcomingOffer = if (activeOffer == null) {
                    findZeroPriceOffer(promotions, "upcomingPromotionalOffers", nowEpochMs, requireActive = false)
                } else null

                val chosen = activeOffer ?: upcomingOffer ?: return@forEach
                val isFreeNow = activeOffer != null

                val imageUrl = pickBestImageUrl(obj)
                val storeUrl = resolveStoreUrl(obj)
                val origPrice = obj.get("price")?.takeIf { it.isJsonObject }?.asJsonObject
                    ?.get("totalPrice")?.takeIf { it.isJsonObject }?.asJsonObject
                    ?.let { tp ->
                        val rawOrig = tp.get("originalPrice")?.takeIf { it.isJsonPrimitive }
                            ?.runCatching { asLong }?.getOrDefault(0L) ?: 0L
                        val fmt = tp.get("fmtPrice")?.takeIf { it.isJsonObject }?.asJsonObject
                            ?.get("originalPrice")?.takeIf { it.isJsonPrimitive }?.asString.orEmpty()
                        if (rawOrig > 0L && fmt.isNotBlank() && fmt != "0") fmt else ""
                    }.orEmpty()

                results.add(
                    EpicFreeGame(
                        id = id,
                        title = title,
                        description = obj.optString("description"),
                        imageUrl = imageUrl,
                        storeUrl = storeUrl,
                        isFreeNow = isFreeNow,
                        originalPriceFormatted = origPrice,
                        startDateIso = chosen.first,
                        endDateIso = chosen.second
                    )
                )
            }

            return results.sortedWith(
                compareByDescending<EpicFreeGame> { it.isFreeNow }
                    .thenBy { it.startDateIso }
            )
        }

        private fun findZeroPriceOffer(
            promotions: JsonObject,
            outerKey: String,
            nowEpochMs: Long,
            requireActive: Boolean
        ): Pair<String, String>? {
            val outer = promotions.get(outerKey)?.takeIf { it.isJsonArray }?.asJsonArray ?: return null
            for (groupEl in outer) {
                val group = groupEl.takeIf { it.isJsonObject }?.asJsonObject ?: continue
                val inner = group.get("promotionalOffers")?.takeIf { it.isJsonArray }?.asJsonArray ?: continue
                for (offerEl in inner) {
                    val offer = offerEl.takeIf { it.isJsonObject }?.asJsonObject ?: continue
                    val pct = offer.get("discountSetting")?.takeIf { it.isJsonObject }?.asJsonObject
                        ?.get("discountPercentage")?.takeIf { it.isJsonPrimitive }
                        ?.runCatching { asInt }?.getOrDefault(-1) ?: -1
                    if (pct != 0) continue

                    val startIso = offer.optString("startDate")
                    val endIso = offer.optString("endDate")
                    if (requireActive) {
                        val startMs = runCatching { Instant.parse(startIso).toEpochMilli() }.getOrNull() ?: continue
                        val endMs = runCatching { Instant.parse(endIso).toEpochMilli() }.getOrNull() ?: continue
                        if (nowEpochMs in startMs..endMs) {
                            return startIso to endIso
                        }
                    } else {
                        return startIso to endIso
                    }
                }
            }
            return null
        }

        private fun pickBestImageUrl(obj: JsonObject): String {
            val images = obj.get("keyImages")?.takeIf { it.isJsonArray }?.asJsonArray ?: return ""
            val byType = mutableMapOf<String, String>()
            images.forEach { el ->
                val img = el.takeIf { it.isJsonObject }?.asJsonObject ?: return@forEach
                val type = img.optString("type")
                val url = img.optString("url")
                if (type.isNotBlank() && url.isNotBlank()) byType[type] = url
            }
            val priority = listOf(
                "OfferImageTall",
                "DieselStoreFrontTall",
                "Thumbnail",
                "OfferImageWide",
                "DieselStoreFrontWide"
            )
            for (t in priority) {
                byType[t]?.let { return it }
            }
            return byType.values.firstOrNull().orEmpty()
        }

        private fun resolveStoreUrl(obj: JsonObject): String {
            fun validSlug(raw: String): String? =
                raw.trim().takeIf { it.isNotEmpty() && it != "[]" && !it.startsWith("[") }

            val offerSlug = obj.get("offerMappings")?.takeIf { it.isJsonArray }?.asJsonArray
                ?.firstOrNull()?.takeIf { it.isJsonObject }?.asJsonObject
                ?.optString("pageSlug")?.let(::validSlug)
            val nsSlug = obj.get("catalogNs")?.takeIf { it.isJsonObject }?.asJsonObject
                ?.get("mappings")?.takeIf { it.isJsonArray }?.asJsonArray
                ?.firstOrNull()?.takeIf { it.isJsonObject }?.asJsonObject
                ?.optString("pageSlug")?.let(::validSlug)
            val prodSlug = obj.optString("productSlug").let(::validSlug)
                ?.substringBefore("/home")

            val slug = offerSlug ?: nsSlug ?: prodSlug ?: return FALLBACK_STORE_URL
            return "https://store.epicgames.com/en-US/p/$slug"
        }

        private fun JsonObject.optString(key: String): String =
            get(key)?.takeIf { it.isJsonPrimitive }?.asString.orEmpty()
    }

    suspend fun fetchFreeGames(
        currencyOption: CurrencyOption,
        forceRefresh: Boolean = false
    ): List<EpicFreeGame> = withContext(Dispatchers.IO) {
        val cc = SteamPriceClient.countryCodeFor(currencyOption).uppercase(Locale.US)
        val now = System.currentTimeMillis()
        if (!forceRefresh) {
            cache[cc]?.let { if (it.expiresAtMs > now) return@withContext it.items }
        }

        val url = "https://store-site-backend-static.ak.epicgames.com/freeGamesPromotions".toHttpUrl()
            .newBuilder()
            .addQueryParameter("locale", "en-US")
            .addQueryParameter("country", cc)
            .addQueryParameter("allowCountries", cc)
            .build()

        val items = runCatching {
            val req = Request.Builder()
                .url(url)
                .header("User-Agent", "GameVault-Android/1.0")
                .header("Accept", "application/json")
                .build()
            okHttp.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use emptyList()
                parseFreeGamesJson(resp.body?.string().orEmpty())
            }
        }.getOrDefault(emptyList())

        if (items.isNotEmpty()) {
            cache[cc] = CachedList(items, System.currentTimeMillis() + TTL_MS)
        }
        items
    }
}
