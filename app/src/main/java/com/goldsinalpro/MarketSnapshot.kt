package com.goldsinalpro

data class MarketQuote(
    val bid: Double,
    val ask: Double,
    val stale: Boolean,
    val marketState: String
) {
    val mid: Double
        get() = (bid + ask) / 2.0
}

data class MarketSnapshot(
    val quote: MarketQuote,
    val d1: List<Candle>,
    val h1: List<Candle>,
    val m15: List<Candle>,
    val m5: List<Candle>
)
