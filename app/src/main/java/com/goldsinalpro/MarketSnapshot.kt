
package com.goldsinalpro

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
    val d1: List<Candle>,
    val h4: List<Candle>,
    val h1: List<Candle>,
    val m30: List<Candle>,
    val m15: List<Candle>,
    val m5: List<Candle>
)
