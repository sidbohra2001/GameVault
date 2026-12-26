package com.gamevault.core.network

import com.gamevault.core.model.CurrencyOption
import com.gamevault.core.model.CurrencyRate
import com.google.gson.JsonParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.Currency
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

/**
 * Free, zero-API-key USD exchange rate client (https://open.er-api.com/v6/latest/USD).
 * Converts CheapShark USD deals into the device locale's currency or the user's selected currency.
 */
class ExchangeRateClient(
    private val okHttp: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(10, TimeUnit.SECONDS)
        .build()
) {
    private val rates = ConcurrentHashMap<String, Double>()
    private val mutex = Mutex()
    @Volatile
    private var expiresAtMs: Long = 0L

    companion object {
        private const val TTL_MS = 12 * 60 * 60 * 1000L // 12 hr
        private const val URL = "https://open.er-api.com/v6/latest/USD"

        private val fallbackRates = mapOf(
            "USD" to 1.0,
            "INR" to 85.0,
            "EUR" to 0.92,
            "GBP" to 0.79,
            "CAD" to 1.40,
            "AUD" to 1.52,
            "JPY" to 155.0,
            "BRL" to 5.80,
            "SGD" to 1.34,
            "AED" to 3.67
        )

        fun resolveCurrencyCode(option: CurrencyOption): String {
            if (option != CurrencyOption.AUTO) return option.code
            return runCatching {
                Currency.getInstance(Locale.getDefault()).currencyCode
            }.getOrNull()?.takeIf { it.isNotBlank() } ?: "USD"
        }

        fun symbolFor(code: String): String = when (code.uppercase(Locale.US)) {
            "USD" -> "$"
            "INR" -> "₹"
            "EUR" -> "€"
            "GBP" -> "£"
            "JPY" -> "¥"
            "BRL" -> "R$"
            "CAD" -> "CA$"
            "AUD" -> "A$"
            "SGD" -> "S$"
            "AED" -> "AED "
            else -> runCatching { Currency.getInstance(code).getSymbol(Locale.US) }.getOrNull() ?: "$code "
        }
    }

    suspend fun getRateFor(option: CurrencyOption): CurrencyRate = withContext(Dispatchers.IO) {
        val code = resolveCurrencyCode(option).uppercase(Locale.US)
        if (code == "USD") return@withContext CurrencyRate("USD", 1.0, "$")

        ensureRatesLoaded()
        val rate = rates[code] ?: fallbackRates[code] ?: 1.0
        val resolvedCode = if (rates.containsKey(code) || fallbackRates.containsKey(code)) code else "USD"
        CurrencyRate(
            code = resolvedCode,
            rateFromUsd = rate,
            symbol = symbolFor(resolvedCode)
        )
    }

    private suspend fun ensureRatesLoaded() {
        val now = System.currentTimeMillis()
        if (rates.isNotEmpty() && expiresAtMs > now) return
        mutex.withLock {
            if (rates.isNotEmpty() && expiresAtMs > System.currentTimeMillis()) return
            runCatching {
                val req = Request.Builder()
                    .url(URL)
                    .header("User-Agent", "GameVault-Android/1.0")
                    .header("Accept", "application/json")
                    .build()
                okHttp.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) return@use
                    val body = resp.body?.string() ?: return@use
                    val root = JsonParser.parseString(body).asJsonObject
                    val ratesObj = root.getAsJsonObject("rates") ?: return@use
                    ratesObj.entrySet().forEach { (k, v) ->
                        if (v.isJsonPrimitive && v.asJsonPrimitive.isNumber) {
                            rates[k.uppercase(Locale.US)] = v.asDouble
                        }
                    }
                    expiresAtMs = System.currentTimeMillis() + TTL_MS
                }
            }
        }
    }
}
