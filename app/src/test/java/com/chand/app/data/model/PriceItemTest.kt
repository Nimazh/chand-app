package com.chand.app.data.model

import org.junit.Assert.assertEquals
import org.junit.Test

class PriceItemTest {
    @Test
    fun calculatedChangeUsesThePreviousPriceInsteadOfTheCurrentPrice() {
        val item = PriceItem(
            id = "usd",
            nameFa = "دلار",
            symbol = "USD",
            category = PriceCategory.CURRENCY,
            priceTomans = 110,
            change24hPercent = 10.0,
            changeAmount = 0
        )

        assertEquals("↑10", item.arrowChangeFormatted)
    }

    @Test
    fun dollarPricedCryptoDisplaysPercentChangeRatherThanTomanDelta() {
        val item = PriceItem(
            id = "btc",
            nameFa = "بیت‌کوین",
            symbol = "BTC",
            category = PriceCategory.CRYPTO,
            priceTomans = 6_000_000_000,
            priceUsd = 60_000.0,
            change24hPercent = -1.25,
            changeAmount = -75_000_000
        )

        assertEquals("↓1.25%", item.arrowChangeFormatted)
    }

    @Test
    fun newerQuoteRecomputesChangeFromThePreviousClose() {
        val item = PriceItem(
            id = "usd",
            nameFa = "دلار",
            symbol = "USD",
            category = PriceCategory.CURRENCY,
            priceTomans = 100_000,
            change24hPercent = 2.04,
            high24h = 100_500,
            low24h = 98_000,
            changeAmount = 2_000
        )

        val updated = item.withLatestPrice(101_000, 1_000L)

        assertEquals(101_000L, updated.priceTomans)
        assertEquals(3_000L, updated.changeAmount)
        assertEquals(3.06, updated.change24hPercent, 0.0)
        assertEquals(101_000L, updated.high24h)
        assertEquals(98_000L, updated.low24h)
        assertEquals(1_000L, updated.lastUpdatedEpochMs)
    }

    @Test
    fun newerQuoteCanTurnTheDayNegativeAndExtendTheLow() {
        val item = PriceItem(
            id = "gold18",
            nameFa = "طلا",
            symbol = "GOLD18",
            category = PriceCategory.GOLD,
            priceTomans = 7_500_000,
            change24hPercent = 0.0,
            high24h = 7_550_000,
            low24h = 7_480_000,
            changeAmount = 0
        )

        val updated = item.withLatestPrice(7_400_000, 2_000L)

        assertEquals(-100_000L, updated.changeAmount)
        assertEquals(-1.33, updated.change24hPercent, 0.0)
        assertEquals(7_400_000L, updated.low24h)
        assertEquals(7_550_000L, updated.high24h)
    }

    @Test
    fun quoteWithoutAPreviousPriceOnlyUpdatesThePrice() {
        val item = PriceItem(
            id = "usdt",
            nameFa = "تتر",
            symbol = "USDT",
            category = PriceCategory.CRYPTO,
            priceTomans = 0,
            change24hPercent = 0.0
        )

        val updated = item.withLatestPrice(98_000, 3_000L)

        assertEquals(98_000L, updated.priceTomans)
        assertEquals(0.0, updated.change24hPercent, 0.0)
    }
}
