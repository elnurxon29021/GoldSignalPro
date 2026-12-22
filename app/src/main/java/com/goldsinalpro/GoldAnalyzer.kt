package com.goldsinalpro

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

enum class GoldSignal {
    BUY, SELL, WAIT
}

data class TimeframeAnalysis(
    val timeframe: String,
    val direction: GoldSignal,
    val confirmations: Int,
    val rsi: Double,
    val ema50: Double,
    val ema100: Double,
    val macdHistogram: Double,
    val atr: Double,
    val ema20: Double = 0.0,
    val ema200: Double = 0.0,
    val bollingerUpper: Double = 0.0,
    val bollingerLower: Double = 0.0,
    val support: Double = 0.0,
    val resistance: Double = 0.0,
    val candlePattern: String = "NONE"
)

data class GoldAnalysisResult(
    val signal: GoldSignal,
    val confirmationScore: Int,
    val maximumScore: Int,
    val entry: Double?,
    val stopLoss: Double?,
    val takeProfit1: Double?,
    val takeProfit2: Double?,
    val takeProfit3: Double?,
    val explanation: String,
    val analyses: List<TimeframeAnalysis>
)

object GoldAnalyzer {

    private const val D1_MIN_CANDLES = 200
private const val H1_MIN_CANDLES = 150
private const val M30_MIN_CANDLES = 120
private const val M15_MIN_CANDLES = 120
private const val M5_MIN_CANDLES = 120

private const val RSI_PERIOD = 14
private const val ATR_PERIOD = 14

    private fun ema(values: List<Double>, period: Int): Double {
        require(values.size >= period)

        val multiplier = 2.0 / (period + 1)
        var result = values.take(period).average()

        for (i in period until values.size) {
            result += (values[i] - result) * multiplier
        }

        return result
    }

    private fun rsi(values: List<Double>): Double {
        var gain = 0.0
        var loss = 0.0

        for (i in 1..RSI_PERIOD) {
            val change = values[i] - values[i - 1]
            gain += max(change, 0.0)
            loss += max(-change, 0.0)
        }

        var avgGain = gain / RSI_PERIOD
        var avgLoss = loss / RSI_PERIOD

        for (i in RSI_PERIOD + 1 until values.size) {
            val change = values[i] - values[i - 1]

            avgGain = (avgGain * 13 + max(change, 0.0)) / 14
            avgLoss = (avgLoss * 13 + max(-change, 0.0)) / 14
        }

        if (avgLoss == 0.0) return 100.0

        val rs = avgGain / avgLoss
        return 100.0 - 100.0 / (1.0 + rs)
    }

    private fun atr(candles: List<Candle>): Double {
        val ranges = candles.zipWithNext().map { (previous, current) ->
            max(
                current.high - current.low,
                max(
                    abs(current.high - previous.close),
                    abs(current.low - previous.close)
                )
            )
        }

        return ranges.takeLast(ATR_PERIOD).average()
    }

    private fun emaSeries(values: List<Double>, period: Int): List<Double> {
        val multiplier = 2.0 / (period + 1)
        var current = values.first()

        return values.map { value ->
            current += (value - current) * multiplier
            current
        }
    }

    private fun macdHistogram(values: List<Double>): Double {
        val fast = emaSeries(values, 12)
        val slow = emaSeries(values, 26)

        val macd = values.indices.map { fast[it] - slow[it] }
        val signal = emaSeries(macd, 9)

        return macd.last() - signal.last()
    }

    private fun bollinger(values: List<Double>): Pair<Double, Double> {
        val recent = values.takeLast(20)
        val average = recent.average()

        val variance = recent.map {
            (it - average) * (it - average)
        }.average()

        val deviation = sqrt(variance)

        return Pair(
            average + 2 * deviation,
            average - 2 * deviation
        )
    }

    private fun support(candles: List<Candle>): Double {
        return candles.takeLast(50).minOf { it.low }
    }

    private fun resistance(candles: List<Candle>): Double {
        return candles.takeLast(50).maxOf { it.high }
    }

    private fun candlePattern(candles: List<Candle>): String {
        val previous = candles[candles.lastIndex - 1]
        val current = candles.last()

        val body = abs(current.close - current.open)
        val range = current.high - current.low

        if (range <= 0.0) return "NONE"

        val lowerWick = min(current.open, current.close) - current.low
        val upperWick = current.high - max(current.open, current.close)

        if (
            current.close > current.open &&
            previous.close < previous.open &&
            current.close >= previous.open &&
            current.open <= previous.close
        ) return "BULLISH_ENGULFING"

        if (
            current.close < current.open &&
            previous.close > previous.open &&
            current.open >= previous.close &&
            current.close <= previous.open
        ) return "BEARISH_ENGULFING"

        if (lowerWick >= body * 2 && upperWick <= body) {
            return "BULLISH_PIN_BAR"
        }

        if (upperWick >= body * 2 && lowerWick <= body) {
            return "BEARISH_PIN_BAR"
        }

        return "NONE"
    }

    private fun analyzeTimeframe(
        name: String,
        candles: List<Candle>
    ): TimeframeAnalysis {

        val minimumCandles = when (name) {
    "D1" -> D1_MIN_CANDLES
    "H1" -> H1_MIN_CANDLES
    "M30" -> M30_MIN_CANDLES
    "M15" -> M15_MIN_CANDLES
    "M5" -> M5_MIN_CANDLES
    else -> 200
}

require(candles.size >= minimumCandles) {
    "$name: kamida $minimumCandles ta tarixiy sham kerak"
}

        val sorted = candles.sortedBy { it.time }

        require(sorted.all {
            it.open.isFinite() &&
            it.high.isFinite() &&
            it.low.isFinite() &&
            it.close.isFinite() &&
            it.high >= max(it.open, it.close) &&
            it.low <= min(it.open, it.close) &&
            it.high >= it.low &&
            it.volume >= 0
        }) {
            "$name: noto'g'ri sham ma'lumotlari"
        }

        val closes = sorted.map { it.close }

        val current = closes.last()
        val ema20 = ema(closes, 20)
        val ema50 = ema(closes, 50)
        val ema100 = ema(closes, 100)
        val ema200 = if (closes.size >= 200) {
    ema(closes, 200)
} else {
    ema(closes, 100)
}

        val currentRsi = rsi(closes)
        val currentMacd = macdHistogram(closes)
        val currentAtr = atr(sorted)

        val bands = bollinger(closes)
        val support = support(sorted)
        val resistance = resistance(sorted)
        val pattern = candlePattern(sorted)

        val bullish = listOf(
            ema20 > ema50,
            ema50 > ema100,
            ema100 > ema200,
            current > ema20,
            currentMacd > 0,
            currentRsi in 50.0..70.0,
            current > (bands.first + bands.second) / 2,
            pattern == "BULLISH_ENGULFING" ||
                    pattern == "BULLISH_PIN_BAR"
        )

        val bearish = listOf(
            ema20 < ema50,
            ema50 < ema100,
            ema100 < ema200,
            current < ema20,
            currentMacd < 0,
            currentRsi in 30.0..50.0,
            current < (bands.first + bands.second) / 2,
            pattern == "BEARISH_ENGULFING" ||
                    pattern == "BEARISH_PIN_BAR"
        )

        val buyScore = bullish.count { it }
        val sellScore = bearish.count { it }

        val direction = when {
            buyScore >= 5 && buyScore > sellScore -> GoldSignal.BUY
            sellScore >= 5 && sellScore > buyScore -> GoldSignal.SELL
            else -> GoldSignal.WAIT
        }

        return TimeframeAnalysis(
            timeframe = name,
            direction = direction,
            confirmations = max(buyScore, sellScore),
            rsi = currentRsi,
            ema50 = ema50,
            ema100 = ema100,
            macdHistogram = currentMacd,
            atr = currentAtr,
            ema20 = ema20,
            ema200 = ema200,
            bollingerUpper = bands.first,
            bollingerLower = bands.second,
            support = support,
            resistance = resistance,
            candlePattern = pattern
        )
    }

    private fun roundPrice(value: Double): Double {
        return kotlin.math.round(value * 100.0) / 100.0
    }

    fun analyze(snapshot: MarketSnapshot): GoldAnalysisResult {

        require(!snapshot.quote.stale) {
            "Narx ma'lumoti eskirgan"
        }

        require(snapshot.quote.marketState == "open") {
            "Bozor yopiq"
        }

        require(
            snapshot.quote.bid > 0 &&
            snapshot.quote.ask >= snapshot.quote.bid
        ) {
            "Narx ma'lumotlari noto'g'ri"
        }

        val analyses = listOf(
            analyzeTimeframe("H1", snapshot.h1),
            analyzeTimeframe("M30", snapshot.m30),
            analyzeTimeframe("M15", snapshot.m15),
            analyzeTimeframe("M5", snapshot.m5)
        )

        val weights = listOf(3, 3, 2, 1)

        val buyScore = analyses.indices.sumOf { index ->
            if (analyses[index].direction == GoldSignal.BUY) {
                analyses[index].confirmations * weights[index]
            } else 0
        }

        val sellScore = analyses.indices.sumOf { index ->
            if (analyses[index].direction == GoldSignal.SELL) {
                analyses[index].confirmations * weights[index]
            } else 0
        }

        val maximumScore = 72

        val direction = when {
            analyses[0].direction == GoldSignal.BUY &&
            analyses[1].direction == GoldSignal.BUY &&
            analyses[2].direction == GoldSignal.BUY &&
            analyses[3].direction == GoldSignal.BUY &&
            buyScore >= 50 -> GoldSignal.BUY

            analyses[0].direction == GoldSignal.SELL &&
            analyses[1].direction == GoldSignal.SELL &&
            analyses[2].direction == GoldSignal.SELL &&
            analyses[3].direction == GoldSignal.SELL &&
            sellScore >= 50 -> GoldSignal.SELL

            else -> GoldSignal.WAIT
        }

        if (direction == GoldSignal.WAIT) {
            return GoldAnalysisResult(
                signal = direction,
                confirmationScore = max(buyScore, sellScore),
                maximumScore = maximumScore,
                entry = null,
                stopLoss = null,
                takeProfit1 = null,
                takeProfit2 = null,
                takeProfit3 = null,
                explanation = "Trend va indikatorlar to'liq tasdiqlamadi. Kuting.",
                analyses = analyses
            )
        }

        val entry = snapshot.quote.mid
        val risk = analyses[3].atr * 1.5

        require(risk.isFinite() && risk > 0) {
            "ATR hisoblashda xatolik"
        }

        val stopLoss: Double
        val tp1: Double
        val tp2: Double
        val tp3: Double

        if (direction == GoldSignal.BUY) {
            stopLoss = entry - risk
            tp1 = entry + risk
            tp2 = entry + risk * 2
            tp3 = entry + risk * 3
        } else {
            stopLoss = entry + risk
            tp1 = entry - risk
            tp2 = entry - risk * 2
            tp3 = entry - risk * 3
        }

        return GoldAnalysisResult(
            signal = direction,
            confirmationScore = if (direction == GoldSignal.BUY) buyScore else sellScore,
            maximumScore = maximumScore,
            entry = roundPrice(entry),
            stopLoss = roundPrice(stopLoss),
            takeProfit1 = roundPrice(tp1),
            takeProfit2 = roundPrice(tp2),
            takeProfit3 = roundPrice(tp3),
            explanation = "H1, M30, M15 va M5 indikatorlari bir yo'nalishni tasdiqladi.",
            analyses = analyses
        )
    }
}
