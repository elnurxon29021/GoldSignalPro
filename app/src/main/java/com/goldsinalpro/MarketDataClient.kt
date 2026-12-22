package com.goldsinalpro

import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.time.Instant

object MarketDataClient {

    private const val BASE_URL = "https://biquote.io/api"

    private val allowedIntervals =
        setOf("5m", "15m", "30m", "1h", "1d")

    private fun getJson(endpoint: String): JSONObject {
        val connection = URL("$BASE_URL$endpoint")
            .openConnection() as HttpURLConnection

        try {
            connection.requestMethod = "GET"
            connection.connectTimeout = 10000
            connection.readTimeout = 15000
            connection.setRequestProperty(
                "Accept", "application/json"
            )

            val status = connection.responseCode

            val stream = if (status in 200..299) {
                connection.inputStream
            } else {
                connection.errorStream
                    ?: throw Exception("API xatosi: HTTP $status")
            }

            val response = stream.bufferedReader().use {
                it.readText()
            }

            if (status !in 200..299) {
                throw Exception("API xatosi: HTTP $status")
            }

            return JSONObject(response)

        } finally {
            connection.disconnect()
        }
    }

    fun getGoldPrice(): MarketQuote {
        val json = getJson("/XAUUSD?allowStale=false")

        return MarketQuote(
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
            ageSeconds = json.optLong("quoteAgeSeconds", -1)
        )
    }

    fun getCandles(
        interval: String,
        limit: Int = 200
    ): List<Candle> {

        require(interval in allowedIntervals) {
            "Noto'g'ri timeframe"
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
                    "API sham yopilganligini tasdiqlamadi"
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
                candle.high >= maxOf(candle.open, candle.close) &&
                candle.low <= minOf(candle.open, candle.close) &&
                candle.high >= candle.low
            ) {
                "API noto'g'ri sham ma'lumotini yubordi"
            }

            candles.add(candle)
        }

        return candles
            .distinctBy { it.time }
            .sortedBy { it.time }
    }

    // Tarixiy ma'lumotlarni olish uchun alohida funksiya.
    fun getHistoricalCandles(
        interval: String,
        limit: Int = 200
    ): List<Candle> {

        require(interval in allowedIntervals) {
            "Noto'g'ri timeframe"
        }

        require(limit in 1..1000)

        return getCandles(interval, limit)
    }

    fun getFullSnapshot(): MarketSnapshot {

        val quote = getGoldPrice()

        if (quote.stale || quote.marketState != "open") {
            throw Exception(
                "Bozor narxi eskirgan yoki yopiq"
            )
        }

        return MarketSnapshot(
            quote = quote,
            d1 = getCandles("1d", 200),
            h1 = getCandles("1h", 150),
            m30 = getCandles("30m", 120),
            m15 = getCandles("15m", 120),
            m5 = getCandles("5m", 120)
        )
    }
}
