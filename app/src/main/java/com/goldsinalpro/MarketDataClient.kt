package com.goldsinalpro

import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.time.Instant

data class MarketQuote(
    val symbol: String,
    val bid: Double,
    val ask: Double,
    val mid: Double,
    val timestamp: String,
    val source: String,
    val marketState: String,
    val stale: Boolean,
    val ageSeconds: Long
)

data class MarketSnapshot(
    val quote: MarketQuote,
    val h1: List<Candle>,
    val m30: List<Candle>,
    val m15: List<Candle>,
    val m5: List<Candle>
)

object MarketDataClient {

    private const val BASE_URL = "https://biquote.io/api"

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

        val allowed = setOf("5m", "15m", "30m", "1h")

        require(interval in allowed) {
            "Noto'g'ri timeframe"
        }

        require(limit in 1..1000)

        val json = getJson(
            "/XAUUSD/ohlc?interval=$interval&limit=$limit"
        )

        val bars = json.getJSONArray("bars")
        val candles = mutableListOf<Candle>()

        for (i in 0 until bars.length()) {
            val bar = bars.getJSONObject(i)

            // Hali yopilmagan shamni tahlilga qo'shmaymiz.
            if (bar.optBoolean("isOpen", false)) continue

            val time = Instant.parse(
                bar.getString("openTime")
            ).toEpochMilli()

            candles.add(
                Candle(
                    time = time,
                    open = bar.getDouble("open"),
                    high = bar.getDouble("high"),
                    low = bar.getDouble("low"),
                    close = bar.getDouble("close"),
                    volume = bar.optLong("tickVolume", 0L)
                )
            )
        }

        return candles.sortedBy { it.time }
    }

    fun getFullSnapshot(): MarketSnapshot {

        val quote = getGoldPrice()

        if (quote.stale || quote.marketState != "open") {
            throw Exception("Bozor narxi eskirgan yoki yopiq")
        }

        return MarketSnapshot(
            quote = quote,
            h1 = getCandles("1h", 200),
            m30 = getCandles("30m", 200),
            m15 = getCandles("15m", 200),
            m5 = getCandles("5m", 200)
        )
    }
}
