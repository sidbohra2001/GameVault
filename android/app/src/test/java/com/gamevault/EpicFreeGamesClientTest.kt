package com.gamevault

import com.gamevault.core.network.EpicFreeGamesClient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant

class EpicFreeGamesClientTest {

    @Test
    fun parseFreeGamesJson_extractsActiveAndUpcomingFreeGamesAndHandlesMysterySlug() {
        val json = """
            {
              "data": {
                "Catalog": {
                  "searchStore": {
                    "elements": [
                      {
                        "id": "mystery12",
                        "title": "Mystery Game 12 - Holiday Sale 2026",
                        "description": "Mystery Game 12",
                        "productSlug": "[]",
                        "keyImages": [
                          {"type": "OfferImageTall", "url": "https://cdn1.epicgames.com/teaser-tall.jpg"}
                        ],
                        "price": {"totalPrice": {"originalPrice": 0, "fmtPrice": {"originalPrice": "0"}}},
                        "promotions": {
                          "promotionalOffers": [],
                          "upcomingPromotionalOffers": [
                            {"promotionalOffers": [{"startDate": "2026-12-27T16:00:00.000Z", "endDate": "2026-12-28T16:00:00.000Z", "discountSetting": {"discountPercentage": 0}}]}
                          ]
                        }
                      },
                      {
                        "id": "unbeatable",
                        "title": "UNBEATABLE",
                        "description": "UNBEATABLE",
                        "productSlug": "unbeatable-e0ea49",
                        "keyImages": [
                          {"type": "OfferImageTall", "url": "https://cdn1.epicgames.com/unbeatable-tall.jpg"}
                        ],
                        "price": {"totalPrice": {"originalPrice": 149900, "fmtPrice": {"originalPrice": "₹1,499.00"}}},
                        "promotions": {
                          "promotionalOffers": [
                            {"promotionalOffers": [{"startDate": "2026-12-26T16:00:00.000Z", "endDate": "2026-12-27T16:00:00.000Z", "discountSetting": {"discountPercentage": 0}}]}
                          ],
                          "upcomingPromotionalOffers": []
                        }
                      }
                    ]
                  }
                }
              }
            }
        """.trimIndent()

        val nowMs = Instant.parse("2026-12-26T19:00:00.000Z").toEpochMilli()
        val parsed = EpicFreeGamesClient.parseFreeGamesJson(json, nowMs)
        assertEquals(2, parsed.size)

        // Active FREE NOW sorted first
        assertEquals("UNBEATABLE", parsed[0].title)
        assertTrue(parsed[0].isFreeNow)
        assertEquals("https://cdn1.epicgames.com/unbeatable-tall.jpg", parsed[0].imageUrl)
        assertEquals("https://store.epicgames.com/en-US/p/unbeatable-e0ea49", parsed[0].storeUrl)
        assertEquals("₹1,499.00", parsed[0].originalPriceFormatted)

        // Upcoming mystery game sorted second with safe fallback URL
        assertEquals("Mystery Game 12 - Holiday Sale 2026", parsed[1].title)
        assertFalse(parsed[1].isFreeNow)
        assertEquals("https://store.epicgames.com/en-US/free-games", parsed[1].storeUrl)
        assertEquals("", parsed[1].originalPriceFormatted)
    }
}
