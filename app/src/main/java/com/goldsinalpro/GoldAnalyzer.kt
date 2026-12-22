package com.goldsinalpro

import kotlin.math.abs

data class Candle(
    val time: Long,
    val open: Double,
    val high: Double,
    val low: Double,
    val close: Double,
    val volume: Long = 0L
)

enum class Signal {
    BUY, SELL, WAIT
}

data class TimeframeAnalysis(
    val signal: Signal,
    val score: Int,
    val ema50: Double,
    val ema200: Double,
    val rsi: Double,
    val macd: Double,
    val atr: Double
)

data class GoldAnalysis(
    val signal: Signal,
    val confirmations: Int,
    val h1: TimeframeAnalysis,
    val m30: TimeframeAnalysis,
    val m15: TimeframeAnalysis,
    val m5: TimeframeAnalysis
)

object GoldAnalyzer {

    private const val MIN_CANDLES = 200

    private fun ema(values: List<Double>, period: Int): Double {
        require(values.size >= period)

        val alpha = 2.0 / (period + 1)
        var result = values.take(period).average()

        for (value in values.drop(period)) {
            result = alpha * value + (1 - alpha) * result
        }

        return result
    }

    private fun rsi(
        values: List<Double>,
        period: Int = 14
    ): Double {
        require(values.size > period)

        val changes = values.zipWithNext { a, b -> b - a }

        var gain = changes.take(period)
            .sumOf { it.coerceAtLeast(0.0) } / period

        var loss = changes.take(period)
            .sumOf { (-it).coerceAtLeast(0.0) } / period

        for (change in changes.drop(period)) {
            gain = (gain * (period - 1) +
                change.coerceAtLeast(0.0)) / period

            loss = (loss * (period - 1) +
                (-change).coerceAtLeast(0.0)) / period
        }

        if (loss == 0.0) return 100.0

        val rs = gain / loss
        return 100.0 - (100.0 / (1.0 + rs))
    }

    private fun emaSeries(
        values: List<Double>,
        period: Int
    ): List<Double> {
        val alpha = 2.0 / (period + 1)
        var current = values.first()

        return values.mapIndexed { index, value ->
            if (index == 0) {
                current = value
            } else {
                current = alpha * value + (1 - alpha) * current
            }
            current
        }
    }

    private fun macdHistogram(values: List<Double>): Double {
        require(values.size >= 35)

        val fast = emaSeries(values, 12)
        val slow = emaSeries(values, 26)

        val macdLine = fast.zip(slow) { a, b -> a - b }
        val signalLine = emaSeries(macdLine, 9)

        return macdLine.last() - signalLine.last()
    }

    private fun atr(
        candles: List<Candle>,
        period: Int = 14
    ): Double {
        require(candles.size > period)

        val ranges = candles.zipWithNext { previous, current ->
            maxOf(
                current.high - current.low,
                abs(current.high - previous.close),
                abs(current.low - previous.close)
            )
        }

        return ranges.takeLast(period).average()
    }

    private fun analyzeTimeframe(
        candles: List<Candle>
    ): TimeframeAnalysis {

        require(candles.size >= MIN_CANDLES) {
            "Kamida 200 ta candle kerak"
        }

        require(candles.all {
            it.high >= it.low &&
            it.close > 0.0 &&
            it.open > 0.0
        }) {
            "Candle ma'lumotlari noto'g'ri"
        }

        val sorted = candles.sortedBy { it.time }
        val closes = sorted.map { it.close }

        val ema50 = ema(closes, 50)
        val ema200 = ema(closes, 200)
        val rsiValue = rsi(closes)
        val macdValue = macdHistogram(closes)
        val atrValue = atr(sorted)

        var score = 0

        if (ema50 > ema200) score += 2
        if (ema50 < ema200) score -= 2

        if (closes.last() > ema50) score += 1
        if (closes.last() < ema50) score -= 1

        if (rsiValue in 50.0..70.0) score += 1
        if (rsiValue in 30.0..50.0) score -= 1

        if (macdValue > 0) score += 1
        if (macdValue < 0) score -= 1

        val signal = when {
            score >= 3 -> Signal.BUY
            score <= -3 -> Signal.SELL
            else -> Signal.WAIT
        }

        return TimeframeAnalysis(
            signal = signal,
            score = score,
            ema50 = ema50,
            ema200 = ema200,
            rsi = rsiValue,
            macd = macdValue,
            atr = atrValue
        )
    }

    fun analyze(
        h1Candles: List<Candle>,
        m30Candles: List<Candle>,
        m15Candles: List<Candle>,
        m5Candles: List<Candle>
    ): GoldAnalysis {

        val h1 = analyzeTimeframe(h1Candles)
        val m30 = analyzeTimeframe(m30Candles)
        val m15 = analyzeTimeframe(m15Candles)
        val m5 = analyzeTimeframe(m5Candles)

        val results = listOf(h1, m30, m15, m5)

        val buyCount = results.count { it.signal == Signal.BUY }
        val sellCount = results.count { it.signal == Signal.SELL }

        val totalScore =
            h1.score * 4 +
            m30.score * 3 +
            m15.score * 2 +
            m5.score

        val finalSignal = when {
            buyCount == 4 && totalScore >= 24 -> Signal.BUY
            sellCount == 4 && totalScore <= -24 -> Signal.SELL
            else -> Signal.WAIT
        }

        val confirmations = when (finalSignal) {
            Signal.BUY -> buyCount
            Signal.SELL -> sellCount
            Signal.WAIT -> maxOf(buyCount, sellCount)
        }

        return GoldAnalysis(
            signal = finalSignal,
            confirmations = confirmations,
            h1 = h1,
            m30 = m30,
            m15 = m15,
            m5 = m5
        )
    }
}
