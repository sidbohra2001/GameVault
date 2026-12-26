package com.gamevault

import com.gamevault.core.model.CurrencyOption
import com.gamevault.core.model.CurrencyRate
import com.gamevault.core.network.CheapSharkClient
import com.gamevault.core.network.ExchangeRateClient
import com.gamevault.core.network.SteamPriceClient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class CheapSharkClientTest {

    @Test
    fun pickBestMatchIndex_prefersExactBaseGameOverDeluxeOrSequel() {
        val candidates = listOf(
            "ELDEN RING Deluxe Edition",
            "ELDEN RING NIGHTREIGN",
            "ELDEN RING"
        )
        assertEquals(2, CheapSharkClient.pickBestMatchIndex("Elden Ring", candidates))
    }

    @Test
    fun pickBestMatchIndex_returnsNullWhenNoRelevantMatch() {
        assertNull(CheapSharkClient.pickBestMatchIndex("Nonexistent Game XYZ", listOf("Hades", "Celeste")))
    }

    @Test
    fun parseGameDetailJson_parsesDealsLowestEverAndSteamAppId() {
        val json = """
            {
              "info": {"title": "ELDEN RING", "steamAppID": "1245620"},
              "cheapestPriceEver": {"price": "29.95", "date": 1751353695},
              "deals": [
                {"storeID": "1", "dealID": "steam1", "price": "38.99", "retailPrice": "59.99", "savings": "35.01"},
                {"storeID": "23", "dealID": "gb1", "price": "33.90", "retailPrice": "59.99", "savings": "43.49"}
              ]
            }
        """.trimIndent()

        val parsed = CheapSharkClient.parseGameDetailJson("236717", json) { id ->
            if (id == "1") "Steam" else "GameBillet"
        }
        assertNotNull(parsed)
        assertEquals("1245620", parsed!!.steamAppId)
        assertEquals(33.90, parsed.currentBestPrice, 0.001)
        assertEquals(59.99, parsed.retailPrice, 0.001)
        assertEquals(43, parsed.bestSavingsPercent)
        assertEquals(29.95, parsed.cheapestEverPrice!!, 0.001)
        assertEquals("GameBillet", parsed.deals.first().storeName)
        assertEquals("https://www.cheapshark.com/redirect?dealID=gb1", parsed.deals.first().dealUrl)
    }

    @Test
    fun currencyRateFormat_formatsUsdInrEurAndFree() {
        val usd = CurrencyRate("USD", 1.0, "$")
        assertEquals("$33.90", usd.format(33.90))
        assertEquals("Free", usd.format(0.0))

        val inr = CurrencyRate("INR", 90.0, "₹")
        assertEquals("₹3,051", inr.format(33.90))

        val eur = CurrencyRate("EUR", 0.9, "€")
        assertEquals("€30.51", eur.format(33.90))

        assertEquals("INR", ExchangeRateClient.resolveCurrencyCode(CurrencyOption.INR))
        assertEquals("£", ExchangeRateClient.symbolFor("GBP"))
    }

    @Test
    fun parseGameDetailJson_keepsHistoricalLowWhenNoActiveDeals() {
        val json = """
            {
              "info": {"title": "Old Game", "steamAppID": "999"},
              "cheapestPriceEver": {"price": "4.99", "date": 1700000000},
              "deals": []
            }
        """.trimIndent()
        val parsed = CheapSharkClient.parseGameDetailJson("1", json) { "Store" }
        assertNotNull(parsed)
        assertEquals(false, parsed!!.hasActiveDeals)
        assertEquals(4.99, parsed.cheapestEverPrice!!, 0.001)
    }

    @Test
    fun parseSteamPriceJson_extractsRegionalInrPricing() {
        val json = """
            {"1245620":{"success":true,"data":{"price_overview":{"currency":"INR","initial":359900,"final":233900,"discount_percent":35,"initial_formatted":"₹ 3,599","final_formatted":"₹ 2,339"}}}}
        """.trimIndent()
        val steam = SteamPriceClient.parseSteamPriceJson("1245620", json)
        assertNotNull(steam)
        assertEquals("INR", steam!!.currencyCode)
        assertEquals(2339.0, steam.finalPrice, 0.01)
        assertEquals("₹ 2,339", steam.finalFormatted)
        assertEquals(35, steam.discountPercent)
        assertEquals("in", SteamPriceClient.countryCodeFor(CurrencyOption.INR))
    }

    @Test
    fun parseSteamPriceJson_handlesEmptyDataArrayWithoutThrowing() {
        val json = """{"730":{"success":true,"data":[]}}"""
        assertNull(SteamPriceClient.parseSteamPriceJson("730", json))
    }

    @Test
    fun parseSteamIsFreeJson_detectsFreeToPlayTitle() {
        val freeJson = """{"730":{"success":true,"data":{"type":"game","name":"Counter-Strike 2","is_free":true}}}"""
        val paidJson = """{"1245620":{"success":true,"data":{"type":"game","name":"ELDEN RING","is_free":false}}}"""
        assertEquals(true, SteamPriceClient.parseSteamIsFreeJson("730", freeJson))
        assertEquals(false, SteamPriceClient.parseSteamIsFreeJson("1245620", paidJson))
    }

    @Test
    fun cardPriceLabel_prefersFreeAndSteamRegionalPrice() {
        val usd = CurrencyRate("USD", 1.0, "$")
        val free = com.gamevault.core.model.GamePriceInfo(
            cheapSharkGameId = "",
            title = "Counter-Strike 2",
            steamAppId = "730",
            currentBestPrice = 0.0,
            retailPrice = 0.0,
            bestSavingsPercent = 0,
            cheapestEverPrice = null,
            cheapestEverDateEpochSec = null,
            hasActiveDeals = false,
            isFreeToPlay = true
        )
        assertEquals("Free to Play", free.cardPriceLabel(usd))

        val steamPaid = free.copy(
            title = "ELDEN RING",
            isFreeToPlay = false,
            steamRegionalPrice = com.gamevault.core.model.SteamRegionalPrice(
                currencyCode = "INR",
                initialPrice = 3599.0,
                finalPrice = 2339.0,
                discountPercent = 35,
                initialFormatted = "₹ 3,599",
                finalFormatted = "₹ 2,339"
            )
        )
        assertEquals("₹ 2,339", steamPaid.cardPriceLabel(usd))
    }

    @Test
    fun collapseSnapshotsToDailyMinChanges_keepsDailyMinAndDropsUnchangedDays() {
        val utc = java.util.TimeZone.getTimeZone("UTC")
        fun ms(day: Int, hour: Int): Long =
            java.util.Calendar.getInstance(utc).apply {
                clear()
                set(2026, java.util.Calendar.DECEMBER, day, hour, 0, 0)
            }.timeInMillis

        val raw = listOf(
            // Day 24: reopened twice -> min is 29.99
            com.gamevault.core.model.PriceHistoryPoint(34.99, ms(24, 9), "live_snapshot"),
            com.gamevault.core.model.PriceHistoryPoint(29.99, ms(24, 15), "live_snapshot"),
            // Day 25: same min as day 24 -> dropped!
            com.gamevault.core.model.PriceHistoryPoint(29.99, ms(25, 10), "live_snapshot"),
            // Day 26: Steam 25.15 then CheapShark 24.99 -> kept min 24.99
            com.gamevault.core.model.PriceHistoryPoint(25.15, ms(26, 8), "live_snapshot"),
            com.gamevault.core.model.PriceHistoryPoint(24.99, ms(26, 8), "live_snapshot")
        )

        val collapsed = com.gamevault.core.data.PriceHistoryRepository.collapseSnapshotsToDailyMinChanges(raw, utc)
        assertEquals(2, collapsed.size)
        assertEquals(29.99, collapsed[0].priceUsd, 0.001)
        assertEquals(24.99, collapsed[1].priceUsd, 0.001)
    }

    @Test
    fun normalizeTitleKey_stripsDiacriticsAndPunctuation() {
        assertEquals("god of war ragnarok", CheapSharkClient.normalizeTitleKey("God of War Ragnarök"))
        assertEquals("witcher 3 wild hunt", CheapSharkClient.normalizeTitleKey("Witcher 3: Wild Hunt®"))
    }
}
