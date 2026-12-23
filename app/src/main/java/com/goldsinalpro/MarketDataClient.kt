
package com.goldsinalpro

import android.util.Log
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.time.Instant

object MarketDataClient {

    private const val BASE_URL = "https://biquote.io/api"
    private const val TAG = "GOLD_DATA"

    private val allowedIntervals = setOf(
        "5m", "15m", "30m", "1h", "1d"
    )

    private fun minimumCandles(interval: String): Int {
        return when (interval) {
            "1d" -> 200
            "1h" -> 101
            "30m", "15m", "5m" -> 200
            else -> throw IllegalArgumentException(
                "Noto'g'ri timeframe: $interval"
            )
        }
    }

    private fun requestedCandles(interval: String): Int {
        return when (interval) {
            "1d" -> 300
            "1h" -> 200
            "30m" -> 400
            "15m" -> 350
            "5m" -> 350
            else -> 300
        }
    }

    private fun getJson(endpoint: String): JSONObject {
        val connection = URL("$BASE_URL$endpoint")
            .openConnection() as HttpURLConnection

        try {
            connection.requestMethod = "GET"
            connection.connectTimeout = 10000
            connection.readTimeout = 20000

            connection.setRequestProperty(
                "Accept",
                "application/json"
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
            marketState = json.optString("marketState", "unknown"),
            stale = json.optBoolean("stale", true),
            ageSeconds = json.optLong("quoteAgeSeconds", -1)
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
        limit: Int = requestedCandles(interval)
    ): List<Candle> {

        require(interval in allowedIntervals) {
            "Noto'g'ri timeframe: $interval"
        }

        require(limit in 1..1000) {
            "Limit 1 dan 1000 gacha bo'lishi kerak"
        }

        val required = minimumCandles(interval)

        require(limit >= required) {
            "$interval uchun so'ralgan limit yetarli emas"
        }

        Log.i(
            TAG,
            "$interval ma'lumotlari so'ralmoqda. Limit=$limit"
        )

        val json = getJson(
            "/XAUUSD/ohlc?interval=$interval&limit=$limit"
        )
Log.i(
    TAG,
    "API TEKSHIRUV: interval=$interval, " +
    "limit=$limit, qaytgan shamlar=${json.getJSONArray("bars").length()}"
)
        val bars = json.getJSONArray("bars")

        val candles = mutableListOf<Candle>()

        var openCount = 0
        var invalidCount = 0

        for (i in 0 until bars.length()) {
            try {
                val bar = bars.getJSONObject(i)

                if (!bar.has("isOpen")) {
                    throw IllegalArgumentException(
                        "$interval: API isOpen bermadi"
                    )
                }

                if (bar.getBoolean("isOpen")) {
                    openCount++
                    continue
                }

                val candle = Candle(
                    time = Instant.parse(
                        bar.getString("openTime")
                    ).toEpochMilli(),
                    open = bar.getDouble("open"),
                    high = bar.getDouble("high"),
                    low = bar.getDouble("low"),
                    close = bar.getDouble("close"),
                    volume = bar.optLong("tickVolume", 0L)
                )

                val valid =
                    candle.open.isFinite() &&
                    candle.high.isFinite() &&
                    candle.low.isFinite() &&
                    candle.close.isFinite() &&
                    candle.open > 0 &&
                    candle.close > 0 &&
                    candle.high >= maxOf(
                        candle.open,
                        candle.close
                    ) &&
                    candle.low <= minOf(
                        candle.open,
                        candle.close
                    ) &&
                    candle.high >= candle.low &&
                    candle.volume >= 0

                if (valid) {
                    candles.add(candle)
                } else {
                    invalidCount++
                }

            } catch (e: Exception) {
                if (e.message?.contains("isOpen") == true) {
                    throw e
                }

                invalidCount++
            }
        }

        val result = candles
            .distinctBy { it.time }
            .sortedBy { it.time }

        val duplicateCount =
            candles.size - result.size

        Log.i(
            TAG,
            """
            ==========================
            TIMEFRAME: $interval
            REQUESTED: $limit
            API BARS: ${bars.length()}
            CLOSED: ${candles.size}
            OPEN: $openCount
            INVALID: $invalidCount
            DUPLICATES: $duplicateCount
            FINAL: ${result.size}
            REQUIRED: $required
            ==========================
            """.trimIndent()
        )

        require(result.size >= required) {
            "$interval: kamida $required ta yopilgan sham kerak. " +
                "Olingan: ${result.size}. " +
                "API: ${bars.length()}, " +
                "ochiq: $openCount, " +
                "noto'g'ri: $invalidCount, " +
                "takroriy: $duplicateCount"
        }

        return result
    }

    fun getHistoricalCandles(
        interval: String,
        limit: Int = requestedCandles(interval)
    ): List<Candle> {

        return getCandles(
            interval = interval,
            limit = limit
        )
    }

    fun getFullSnapshot(): MarketSnapshot {

        val quote = getGoldPrice()

        require(!quote.stale) {
            "Narx ma'lumoti eskirgan"
        }

        require(quote.marketState == "open") {
            "Bozor yopiq"
        }

        Log.i(
            TAG,
            "XAUUSD ma'lumotlari olinmoqda"
        )

        val d1 = getHistoricalCandles("1d")
        val h1 = getHistoricalCandles("1h")
        val m30 = getHistoricalCandles("30m")
        val m15 = getHistoricalCandles("15m")
        val m5 = getHistoricalCandles("5m")

        Log.i(
            TAG,
            """
            ==========================
            SNAPSHOT TAYYOR
            D1: ${d1.size}
            H1: ${h1.size}
            M30: ${m30.size}
            M15: ${m15.size}
            M5: ${m5.size}
            ==========================
            """.trimIndent()
        )

        return MarketSnapshot(
            quote = quote,
            d1 = d1,
            h4 = emptyList(),
            h1 = h1,
            m30 = m30,
            m15 = m15,
            m5 = m5
        )
    }
}
