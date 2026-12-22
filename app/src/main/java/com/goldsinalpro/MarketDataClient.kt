
package com.goldsinalpro

import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.time.Instant

object MarketDataClient {

    private const val BASE_URL = "https://biquote.io/api"

    private val allowedIntervals =
        setOf("5m", "15m", "30m", "1h", "4h", "1d")

    private fun getJson(endpoint: String): JSONObject {
        val connection = URL("$BASE_URL$endpoint")
            .openConnection() as HttpURLConnection

        try {
            connection.requestMethod = "GET"
            connection.connectTimeout = 10000
            connection.readTimeout = 20000
            connection.setRequestProperty(
                "Accept", "application/json"
            )

            val status = connection.responseCode

            if (status !in 200..299) {
                throw Exception("API HTTP xatosi: $status")
            }

            val response = connection.inputStream
                .bufferedReader()
                .use { it.readText() }

            return JSONObject(response)

        } finally {
            connection.disconnect()
        }
    }

    fun getGoldPrice(): MarketQuote {
        val json = getJson("/XAUUSD?allowStale=false")

        val quote = MarketQuote(
            symbol = json.getString("symbol"),
            bid = json.getDouble("bid"),
            ask = json.getDouble("ask"),
            mid = json.getDouble("mid"),
            timestamp = json.getString("timestamp"),
            source = json.optString("source", "Unknown"),
            marketState = json.optString(
                "marketState", "unknown"
            ),
            stale = json.optBoolean("stale", true),
            ageSeconds = json.optLong(
                "quoteAgeSeconds", -1
            )
        )

        require(
            quote.bid.isFinite() &&
            quote.ask.isFinite() &&
            quote.mid.isFinite() &&
            quote.bid > 0 &&
            quote.ask >= quote.bid &&
            quote.mid > 0
        ) {
            "API noto'g'ri narx qaytardi"
        }

        return quote
    }

    fun getCandles(
        interval: String,
        limit: Int = 200
    ): List<Candle> {

        require(interval in allowedIntervals) {
            "Noto'g'ri timeframe: $interval"
        }

        require(limit in 1..1000) {
            "Limit 1 dan 1000 gacha bo'lishi kerak"
        }

        val json = getJson(
            "/XAUUSD/ohlc?interval=$interval&limit=$limit"
        )

        val bars = json.getJSONArray("bars")
        val candles = mutableListOf<Candle>()

        for (i in 0 until bars.length()) {
            val bar = bars.getJSONObject(i)

            if (!bar.has("isOpen")) {
                throw Exception(
                    "$interval: API isOpen bermadi"
                )
            }

            if (bar.getBoolean("isOpen")) continue

            val time = Instant.parse(
                bar.getString("openTime")
            ).toEpochMilli()

            val candle = Candle(
                time = time,
                open = bar.getDouble("open"),
                high = bar.getDouble("high"),
                low = bar.getDouble("low"),
                close = bar.getDouble("close"),
                volume = bar.optLong("tickVolume", 0L)
            )

            require(
                candle.open.isFinite() &&
                candle.high.isFinite() &&
                candle.low.isFinite() &&
                candle.close.isFinite() &&
                candle.open > 0 &&
                candle.close > 0 &&
                candle.high >= maxOf(
                    candle.open, candle.close
                ) &&
                candle.low <= minOf(
                    candle.open, candle.close
                ) &&
                candle.high >= candle.low
            ) {
                "$interval: noto'g'ri candle"
            }

            candles.add(candle)
        }

        val result = candles
            .distinctBy { it.time }
            .sortedBy { it.time }

        require(result.size >= minOf(limit, 100)) {
            "$interval: yetarli yopilgan sham kelmadi. " +
                "Olingan: ${result.size}"
        }

        return result
    }

    fun getHistoricalCandles(
        interval: String,
        limit: Int = 200
    ): List<Candle> {
        return getCandles(interval, limit)
    }

    fun getFullSnapshot(): MarketSnapshot {

        val quote = getGoldPrice()

        require(!quote.stale) {
            "Narx ma'lumoti eskirgan"
        }

        require(quote.marketState == "open") {
            "Bozor yopiq"
        }

        return MarketSnapshot(
            quote = quote,
            d1 = getHistoricalCandles("1d", 400),
            h4 = getHistoricalCandles("4h", 300),
            h1 = getHistoricalCandles("1h", 250),
            m30 = getHistoricalCandles("30m", 200),
            m15 = getHistoricalCandles("15m", 200),
            m5 = getHistoricalCandles("5m", 200)
        )
    }
}
