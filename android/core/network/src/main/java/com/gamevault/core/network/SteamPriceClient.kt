package com.gamevault.core.network

import com.gamevault.core.model.CurrencyOption
import com.gamevault.core.model.GamePriceInfo
import com.gamevault.core.model.SteamRegionalPrice
import com.google.gson.JsonParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import java.text.NumberFormat
import java.util.Currency
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

/**
 * Fetches TRUE regional Steam pricing (and Free-to-Play status) straight from Valve's
 * official Store API. Zero API key required; returns exact regional prices rather than
 * converted USD.
 */
class SteamPriceClient(
    private val okHttp: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(12, TimeUnit.SECONDS)
        .build()
) {
    private data class CachedSteamPrice(val value: SteamRegionalPrice?, val expiresAtMs: Long)

    private val cache = ConcurrentHashMap<String, CachedSteamPrice>()
    private val cardCache = ConcurrentHashMap<String, Pair<GamePriceInfo?, Long>>()
    private val rateMutex = Mutex()
    @Volatile
    private var lastRequestMs: Long = 0L

    data class SteamLookupResult(
        val appId: String? = null,
        val price: SteamRegionalPrice? = null,
        val reason: String? = null
    )

    companion object {
        private const val TTL_MS = 30 * 60 * 1000L
        private const val FREE_TTL_MS = 6 * 60 * 60 * 1000L
        private const val NEGATIVE_TTL_MS = 5 * 60 * 1000L
        private const val CARD_MIN_GAP_MS = 350L

        fun countryCodeFor(option: CurrencyOption): String = when (option) {
            CurrencyOption.INR -> "in"
            CurrencyOption.USD -> "us"
            CurrencyOption.EUR -> "de"
            CurrencyOption.GBP -> "gb"
            CurrencyOption.CAD -> "ca"
            CurrencyOption.AUD -> "au"
            CurrencyOption.JPY -> "jp"
            CurrencyOption.BRL -> "br"
            CurrencyOption.SGD -> "sg"
            CurrencyOption.AED -> "ae"
            CurrencyOption.AUTO -> Locale.getDefault().country
                .lowercase(Locale.US)
                .takeIf { it.length == 2 } ?: "us"
        }

        fun currencyCodeFor(option: CurrencyOption): String = when (option) {
            CurrencyOption.AUTO -> ExchangeRateClient.resolveCurrencyCode(option)
            else -> option.code
        }

        fun formatCurrencyAmount(currencyCode: String, amount: Double): String {
            if (amount <= 0.0) return "Free"
            return runCatching {
                val fmt = NumberFormat.getCurrencyInstance(Locale.getDefault())
                fmt.currency = Currency.getInstance(currencyCode.uppercase(Locale.US))
                if (currencyCode.equals("INR", ignoreCase = true) ||
                    currencyCode.equals("JPY", ignoreCase = true) ||
                    currencyCode.equals("KRW", ignoreCase = true)
                ) {
                    fmt.maximumFractionDigits = 0
                }
                fmt.format(amount)
            }.getOrElse {
                String.format(Locale.US, "%s %.2f", currencyCode, amount)
            }
        }

        fun parseSteamIsFreeJson(appId: String, json: String): Boolean {
            val root = runCatching { JsonParser.parseString(json) }.getOrNull()
                ?.takeIf { it.isJsonObject }?.asJsonObject ?: return false
            val appObj = root.get(appId)?.takeIf { it.isJsonObject }?.asJsonObject ?: return false
            if (appObj.get("success")?.takeIf { it.isJsonPrimitive }?.asBoolean != true) return false
            val data = appObj.get("data")?.takeIf { it.isJsonObject }?.asJsonObject ?: return false
            return data.get("is_free")?.takeIf { it.isJsonPrimitive }?.asBoolean == true
        }

        fun parseSteamPriceJson(appId: String, json: String): SteamRegionalPrice? {
            val root = runCatching { JsonParser.parseString(json) }.getOrNull()
                ?.takeIf { it.isJsonObject }?.asJsonObject ?: return null
            val appObj = root.get(appId)?.takeIf { it.isJsonObject }?.asJsonObject ?: return null
            if (appObj.get("success")?.takeIf { it.isJsonPrimitive }?.asBoolean != true) return null
            // Valve returns "data": [] (JsonArray) when no price_overview exists (e.g., free-to-play or unreleased)
            val data = appObj.get("data")?.takeIf { it.isJsonObject }?.asJsonObject ?: return null
            val po = data.get("price_overview")?.takeIf { it.isJsonObject }?.asJsonObject ?: return null
            val currency = po.get("currency")?.takeIf { it.isJsonPrimitive }?.asString ?: return null
            val initial = (po.get("initial")?.takeIf { it.isJsonPrimitive }?.asDouble ?: 0.0) / 100.0
            val finalPrice = (po.get("final")?.takeIf { it.isJsonPrimitive }?.asDouble ?: 0.0) / 100.0
            val discount = po.get("discount_percent")?.takeIf { it.isJsonPrimitive }?.asInt ?: 0
            val initialFmt = po.get("initial_formatted")?.takeIf { it.isJsonPrimitive }?.asString.orEmpty()
                .ifBlank { po.get("final_formatted")?.takeIf { it.isJsonPrimitive }?.asString.orEmpty() }
            val finalFmt = po.get("final_formatted")?.takeIf { it.isJsonPrimitive }?.asString.orEmpty()
            if (finalFmt.isBlank()) return null
            return SteamRegionalPrice(
                currencyCode = currency,
                initialPrice = initial,
                finalPrice = finalPrice,
                discountPercent = discount,
                initialFormatted = initialFmt,
                finalFormatted = finalFmt,
                isFree = false
            )
        }
    }

    private suspend fun awaitCardRateSlot() {
        rateMutex.withLock {
            val now = System.currentTimeMillis()
            val wait = (lastRequestMs + CARD_MIN_GAP_MS) - now
            if (wait > 0) delay(wait)
            lastRequestMs = System.currentTimeMillis()
        }
    }

    /**
     * Lightweight single-call card lookup using Steam storesearch (returns regional price inline).
     * Only makes a second `filters=basic` call if `price` is absent, to detect Free-to-Play titles.
     */
    suspend fun fetchBestPriceForCard(
        title: String,
        option: CurrencyOption
    ): GamePriceInfo? = withContext(Dispatchers.IO) {
        val clean = title.trim()
        if (clean.isEmpty()) return@withContext null
        val cc = countryCodeFor(option)
        val cacheKey = "${CheapSharkClient.normalizeTitleKey(clean)}_$cc"
        val now = System.currentTimeMillis()
        cardCache[cacheKey]?.let { (cached, expiresAt) ->
            if (expiresAt > now) return@withContext cached
        }

        awaitCardRateSlot()
        val url = "https://store.steampowered.com/api/storesearch/".toHttpUrl().newBuilder()
            .addQueryParameter("term", clean)
            .addQueryParameter("l", "english")
            .addQueryParameter("cc", cc)
            .build()

        val result: GamePriceInfo? = runCatching {
            val req = Request.Builder()
                .url(url)
                .header("User-Agent", "GameVault-Android/1.0")
                .header("Accept", "application/json")
                .build()
            okHttp.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use null
                val body = resp.body?.string().orEmpty()
                val root = JsonParser.parseString(body).takeIf { it.isJsonObject }?.asJsonObject ?: return@use null
                val items = root.get("items")?.takeIf { it.isJsonArray }?.asJsonArray ?: return@use null
                val objs = items.mapNotNull { if (it.isJsonObject) it.asJsonObject else null }
                val names = objs.map { it.get("name")?.takeIf { e -> e.isJsonPrimitive }?.asString.orEmpty() }
                val idx = CheapSharkClient.pickBestMatchIndex(clean, names) ?: return@use null
                val obj = objs[idx]
                val appId = obj.get("id")?.takeIf { it.isJsonPrimitive }?.asString ?: return@use null
                val matchedName = names[idx].ifBlank { clean }
                val priceObj = obj.get("price")?.takeIf { it.isJsonObject }?.asJsonObject

                if (priceObj != null) {
                    val currency = priceObj.get("currency")?.takeIf { it.isJsonPrimitive }?.asString
                        ?: currencyCodeFor(option)
                    val initial = (priceObj.get("initial")?.takeIf { it.isJsonPrimitive }?.asDouble ?: 0.0) / 100.0
                    val finalPrice = (priceObj.get("final")?.takeIf { it.isJsonPrimitive }?.asDouble ?: 0.0) / 100.0
                    val discount = if (initial > 0.0 && finalPrice < initial) {
                        (((initial - finalPrice) / initial) * 100.0).toInt().coerceIn(0, 100)
                    } else 0
                    val steamReg = SteamRegionalPrice(
                        currencyCode = currency,
                        initialPrice = initial,
                        finalPrice = finalPrice,
                        discountPercent = discount,
                        initialFormatted = formatCurrencyAmount(currency, initial),
                        finalFormatted = formatCurrencyAmount(currency, finalPrice),
                        isFree = false
                    )
                    GamePriceInfo(
                        cheapSharkGameId = "",
                        title = matchedName,
                        steamAppId = appId,
                        currentBestPrice = finalPrice,
                        retailPrice = initial,
                        bestSavingsPercent = discount,
                        cheapestEverPrice = null,
                        cheapestEverDateEpochSec = null,
                        deals = emptyList(),
                        hasActiveDeals = false,
                        steamRegionalPrice = steamReg,
                        isFreeToPlay = false
                    )
                } else {
                    // Check if the game is Free-to-Play on Steam
                    val isFree = checkIsFree(appId, cc)
                    if (isFree) {
                        val freeReg = SteamRegionalPrice(
                            currencyCode = currencyCodeFor(option),
                            initialPrice = 0.0,
                            finalPrice = 0.0,
                            discountPercent = 0,
                            initialFormatted = "Free to Play",
                            finalFormatted = "Free to Play",
                            isFree = true
                        )
                        GamePriceInfo(
                            cheapSharkGameId = "",
                            title = matchedName,
                            steamAppId = appId,
                            currentBestPrice = 0.0,
                            retailPrice = 0.0,
                            bestSavingsPercent = 0,
                            cheapestEverPrice = null,
                            cheapestEverDateEpochSec = null,
                            deals = emptyList(),
                            hasActiveDeals = false,
                            steamRegionalPrice = freeReg,
                            isFreeToPlay = true
                        )
                    } else null
                }
            }
        }.getOrNull()

        val ttl = when {
            result?.isFreeToPlay == true -> FREE_TTL_MS
            result != null -> TTL_MS
            else -> NEGATIVE_TTL_MS
        }
        cardCache[cacheKey] = result to (System.currentTimeMillis() + ttl)
        result
    }

    suspend fun searchAndFetchRegionalPrice(
        title: String,
        option: CurrencyOption
    ): Pair<String, SteamRegionalPrice>? {
        val res = searchAndFetchRegionalPriceWithReason(title, option)
        return if (res.appId != null && res.price != null) res.appId to res.price else null
    }

    suspend fun searchAndFetchRegionalPriceWithReason(
        title: String,
        option: CurrencyOption
    ): SteamLookupResult = withContext(Dispatchers.IO) {
        val clean = title.trim()
        if (clean.isEmpty()) return@withContext SteamLookupResult(reason = "Empty title")
        val cc = countryCodeFor(option)

        val candidates = buildList {
            add(clean)
            if (clean.contains(":")) {
                val base = clean.substringBefore(":").trim()
                if (base.isNotEmpty() && base != clean) add(base)
            }
        }

        var foundAppId: String? = null
        var lastError: String? = null
        for (term in candidates) {
            val url = "https://store.steampowered.com/api/storesearch/".toHttpUrl().newBuilder()
                .addQueryParameter("term", term)
                .addQueryParameter("l", "english")
                .addQueryParameter("cc", cc)
                .build()
            try {
                val req = Request.Builder()
                    .url(url)
                    .header("User-Agent", "GameVault-Android/1.0")
                    .header("Accept", "application/json")
                    .build()
                okHttp.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) {
                        lastError = "Steam search HTTP ${resp.code}"
                    } else {
                        val body = resp.body?.string().orEmpty()
                        val root = JsonParser.parseString(body).takeIf { it.isJsonObject }?.asJsonObject
                        val items = root?.get("items")?.takeIf { it.isJsonArray }?.asJsonArray
                        if (items != null && items.size() > 0) {
                            val objs = items.mapNotNull { if (it.isJsonObject) it.asJsonObject else null }
                            val names = objs.map { it.get("name")?.takeIf { e -> e.isJsonPrimitive }?.asString.orEmpty() }
                            val idx = CheapSharkClient.pickBestMatchIndex(term, names)
                            if (idx != null) {
                                foundAppId = objs[idx].get("id")?.takeIf { it.isJsonPrimitive }?.asString
                            }
                        }
                    }
                }
            } catch (e: Exception) {
                lastError = "Steam search error: ${e.message ?: e.javaClass.simpleName}"
            }
            if (foundAppId != null) break
        }

        val appId = foundAppId
            ?: return@withContext SteamLookupResult(reason = lastError ?: "Not found on Steam")

        val priceResult = fetchRegionalPriceWithReason(appId, option)
        if (priceResult.price != null) {
            SteamLookupResult(appId = appId, price = priceResult.price)
        } else {
            SteamLookupResult(appId = appId, reason = priceResult.reason ?: "No regional price listed for AppID $appId")
        }
    }

    suspend fun fetchRegionalPrice(
        steamAppId: String,
        option: CurrencyOption
    ): SteamRegionalPrice? = fetchRegionalPriceWithReason(steamAppId, option).price

    private suspend fun fetchRegionalPriceWithReason(
        steamAppId: String,
        option: CurrencyOption
    ): SteamLookupResult = withContext(Dispatchers.IO) {
        val id = steamAppId.trim()
        if (id.isEmpty()) return@withContext SteamLookupResult(reason = "Empty Steam AppID")
        val cc = countryCodeFor(option)
        val cacheKey = "${id}_$cc"
        val now = System.currentTimeMillis()
        cache[cacheKey]?.let { cached ->
            if (cached.expiresAtMs > now) {
                return@withContext if (cached.value != null) {
                    SteamLookupResult(appId = id, price = cached.value)
                } else {
                    SteamLookupResult(
                        appId = id,
                        reason = "Found on Steam (AppID $id), no price listed (unreleased or region-locked)"
                    )
                }
            }
        }

        val url = "https://store.steampowered.com/api/appdetails?appids=$id&cc=$cc&filters=price_overview"
        var networkError: String? = null
        var result = try {
            val req = Request.Builder()
                .url(url)
                .header("User-Agent", "GameVault-Android/1.0")
                .header("Accept", "application/json")
                .build()
            okHttp.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    networkError = "Steam price HTTP ${resp.code}"
                    null
                } else {
                    val body = resp.body?.string().orEmpty()
                    parseSteamPriceJson(id, body)
                }
            }
        } catch (e: Exception) {
            networkError = "Steam price error: ${e.message ?: e.javaClass.simpleName}"
            null
        }

        // If Valve returned no price_overview (e.g., "data": []), check whether the title is Free-to-Play
        if (result == null && networkError == null) {
            if (checkIsFree(id, cc)) {
                result = SteamRegionalPrice(
                    currencyCode = currencyCodeFor(option),
                    initialPrice = 0.0,
                    finalPrice = 0.0,
                    discountPercent = 0,
                    initialFormatted = "Free to Play",
                    finalFormatted = "Free to Play",
                    isFree = true
                )
            }
        }

        if (networkError == null) {
            val ttl = when {
                result?.isFree == true -> FREE_TTL_MS
                result != null -> TTL_MS
                else -> NEGATIVE_TTL_MS
            }
            cache[cacheKey] = CachedSteamPrice(result, System.currentTimeMillis() + ttl)
        }
        if (result != null) {
            SteamLookupResult(appId = id, price = result)
        } else {
            SteamLookupResult(
                appId = id,
                reason = networkError
                    ?: "Found on Steam (AppID $id), no price listed (unreleased or region-locked)"
            )
        }
    }

    private fun checkIsFree(appId: String, cc: String): Boolean {
        val url = "https://store.steampowered.com/api/appdetails?appids=$appId&cc=$cc&filters=basic"
        return runCatching {
            val req = Request.Builder()
                .url(url)
                .header("User-Agent", "GameVault-Android/1.0")
                .header("Accept", "application/json")
                .build()
            okHttp.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use false
                val body = resp.body?.string().orEmpty()
                parseSteamIsFreeJson(appId, body)
            }
        }.getOrDefault(false)
    }
}
