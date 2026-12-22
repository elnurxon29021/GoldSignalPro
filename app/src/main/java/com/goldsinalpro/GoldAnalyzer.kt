
package com.goldsinalpro

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt
import kotlin.math.round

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
    val ema200: Double? = null,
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

    private const val RSI_PERIOD = 14
    private const val ATR_PERIOD = 14
    private const val MIN_CANDLES = 200

    private const val MAX_SCORE = 15
    private const val MIN_SIGNAL_SCORE = 12

    private fun ema(
        values: List<Double>,
        period: Int
    ): Double {

        require(values.size >= period)

        val multiplier = 2.0 / (period + 1)

        var result = values.take(period).average()

        for (i in period until values.size) {
            result += (values[i] - result) * multiplier
        }

        return result
    }

    private fun emaSeries(
        values: List<Double>,
        period: Int
    ): List<Double> {

        require(values.size >= period)

        val result = MutableList(values.size) {
            Double.NaN
        }

        val multiplier = 2.0 / (period + 1)

        var current = values.take(period).average()

        result[period - 1] = current

        for (i in period until values.size) {
            current += (values[i] - current) * multiplier
            result[i] = current
        }

        return result
    }

    // Standard Wilder RSI (RMA smoothing)
    private fun rsi(
        values: List<Double>
    ): Double {

        require(values.size > RSI_PERIOD)

        val changes = values.zipWithNext { previous, current ->
            current - previous
        }

        var avgGain = changes
            .take(RSI_PERIOD)
            .map { max(it, 0.0) }
            .average()

        var avgLoss = changes
            .take(RSI_PERIOD)
            .map { max(-it, 0.0) }
            .average()

        for (i in RSI_PERIOD until changes.size) {

            val change = changes[i]

            val gain = max(change, 0.0)
            val loss = max(-change, 0.0)

            avgGain =
                (avgGain * (RSI_PERIOD - 1) + gain) /
                    RSI_PERIOD

            avgLoss =
                (avgLoss * (RSI_PERIOD - 1) + loss) /
                    RSI_PERIOD
        }

        if (avgGain == 0.0 && avgLoss == 0.0) return 50.0
        if (avgLoss == 0.0) return 100.0
        if (avgGain == 0.0) return 0.0

        val rs = avgGain / avgLoss

        return 100.0 - 100.0 / (1.0 + rs)
    }

    private fun atr(
        candles: List<Candle>
    ): Double {

        val ranges = candles.zipWithNext {
            previous, current ->

            max(
                current.high - current.low,
                max(
                    abs(current.high - previous.close),
                    abs(current.low - previous.close)
                )
            )
        }

        require(ranges.size >= ATR_PERIOD)

        var result = ranges
            .take(ATR_PERIOD)
            .average()

        for (i in ATR_PERIOD until ranges.size) {

            result =
                (result * (ATR_PERIOD - 1) +
                    ranges[i]) / ATR_PERIOD
        }

        return result
    }

    private fun macdHistogram(
        values: List<Double>
    ): Double {

        require(values.size >= 35)

        val fast = emaSeries(values, 12)
        val slow = emaSeries(values, 26)

        val macd = mutableListOf<Double>()

        for (i in 25 until values.size) {
            macd.add(fast[i] - slow[i])
        }

        val signal = emaSeries(macd, 9)

        return macd.last() - signal.last()
    }

    private fun bollinger(
        values: List<Double>
    ): Pair<Double, Double> {

        val recent = values.takeLast(20)

        val average = recent.average()

        val variance = recent.map {
            (it - average) * (it - average)
        }.average()

        val deviation = sqrt(variance)

        return Pair(
            average + 2.0 * deviation,
            average - 2.0 * deviation
        )
    }

    private fun candlePattern(
        candles: List<Candle>
    ): String {

        val previous = candles[candles.lastIndex - 1]
        val current = candles.last()

        val body = abs(current.close - current.open)
        val range = current.high - current.low

        if (range <= 0.0) return "NONE"

        val lowerWick =
            min(current.open, current.close) - current.low

        val upperWick =
            current.high - max(current.open, current.close)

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

        if (
            body > 0 &&
            lowerWick >= body * 2 &&
            upperWick <= body
        ) return "BULLISH_PIN_BAR"

        if (
            body > 0 &&
            upperWick >= body * 2 &&
            lowerWick <= body
        ) return "BEARISH_PIN_BAR"

        return "NONE"
    }

    private fun analyzeTimeframe(
        name: String,
        candles: List<Candle>
    ): TimeframeAnalysis {

        val minimumRequired =
            if (name == "H1") 100 else MIN_CANDLES

        require(candles.size >= minimumRequired) {
            "$name: kamida $minimumRequired ta yopilgan sham kerak"
        }

        val sorted = candles.sortedBy { it.time }

        require(sorted.zipWithNext().all {
            it.first.time < it.second.time
        }) {
            "$name: takrorlangan yoki noto'g'ri vaqt"
        }

        require(sorted.all {
            it.open.isFinite() &&
            it.high.isFinite() &&
            it.low.isFinite() &&
            it.close.isFinite() &&
            it.open > 0 &&
            it.close > 0 &&
            it.high >= max(it.open, it.close) &&
            it.low <= min(it.open, it.close) &&
            it.high >= it.low &&
            it.volume >= 0
        }) {
            "$name: noto'g'ri candle ma'lumoti"
        }

        val closes = sorted.map { it.close }
        val current = closes.last()

        val ema20 = ema(closes, 20)
        val ema50 = ema(closes, 50)
        val ema100 = ema(closes, 100)

        val ema200 = if (name == "H1") {
            null
        } else {
            ema(closes, 200)
        }

        val ema100Previous = if (name == "H1") {
            ema(closes.dropLast(1), 100)
        } else {
            null
        }

        val bullishTrend = if (name == "H1") {
            ema50 > ema100 &&
                ema100 > ema100Previous!!
        } else {
            ema50 > ema100 &&
                ema100 > ema200!!
        }

        val bearishTrend = if (name == "H1") {
            ema50 < ema100 &&
                ema100 < ema100Previous!!
        } else {
            ema50 < ema100 &&
                ema100 < ema200!!
        }

        val currentRsi = rsi(closes)
        val currentMacd = macdHistogram(closes)
        val currentAtr = atr(sorted)

        val bands = bollinger(closes)

        val middleBand =
            (bands.first + bands.second) / 2.0

        val recent = sorted.takeLast(50)

        val support = recent.minOf { it.low }
        val resistance = recent.maxOf { it.high }

        val pattern = candlePattern(sorted)

        val bullish = listOf(
            bullishTrend,
            ema20 > ema50,
            current > ema20,
            currentMacd > 0,
            currentRsi > 50 && currentRsi < 70,
            current > middleBand,
            pattern == "BULLISH_ENGULFING" ||
                pattern == "BULLISH_PIN_BAR"
        )

        val bearish = listOf(
            bearishTrend,
            ema20 < ema50,
            current < ema20,
            currentMacd < 0,
            currentRsi < 50 && currentRsi > 30,
            current < middleBand,
            pattern == "BEARISH_ENGULFING" ||
                pattern == "BEARISH_PIN_BAR"
        )

        val buyScore = bullish.count { it }
        val sellScore = bearish.count { it }

        val direction = when {

            buyScore >= 5 &&
                buyScore - sellScore >= 2 ->
                GoldSignal.BUY

            sellScore >= 5 &&
                sellScore - buyScore >= 2 ->
                GoldSignal.SELL

            else -> GoldSignal.WAIT
        }

        return TimeframeAnalysis(
            timeframe = name,
            direction = direction,
            confirmations = max(buyScore, sellScore),
            rsi = currentRsi,
            ema20 = ema20,
            ema50 = ema50,
            ema100 = ema100,
            ema200 = ema200,
            macdHistogram = currentMacd,
            atr = currentAtr,
            bollingerUpper = bands.first,
            bollingerLower = bands.second,
            support = support,
            resistance = resistance,
            candlePattern = pattern
        )
    }

    private fun roundPrice(value: Double): Double {
        return round(value * 100.0) / 100.0
    }

    private fun waitResult(
        score: Int,
        analyses: List<TimeframeAnalysis>,
        reason: String
    ): GoldAnalysisResult {

        return GoldAnalysisResult(
            signal = GoldSignal.WAIT,
            confirmationScore = score,
            maximumScore = MAX_SCORE,
            entry = null,
            stopLoss = null,
            takeProfit1 = null,
            takeProfit2 = null,
            takeProfit3 = null,
            explanation = reason,
            analyses = analyses
        )
    }

    fun analyze(
        snapshot: MarketSnapshot
    ): GoldAnalysisResult {

        require(!snapshot.quote.stale) {
            "Narx ma'lumoti eskirgan"
        }

        require(snapshot.quote.marketState == "open") {
            "Bozor yopiq"
        }

        val quote = snapshot.quote

        require(
            quote.bid.isFinite() &&
            quote.ask.isFinite() &&
            quote.mid.isFinite() &&
            quote.bid > 0 &&
            quote.ask >= quote.bid &&
            quote.mid > 0
        ) {
            "Narx ma'lumotlari noto'g'ri"
        }

        val d1 = analyzeTimeframe("D1", snapshot.d1)
        val h1 = analyzeTimeframe("H1", snapshot.h1)
        val m30 = analyzeTimeframe("M30", snapshot.m30)
        val m15 = analyzeTimeframe("M15", snapshot.m15)
        val m5 = analyzeTimeframe("M5", snapshot.m5)

        val analyses = listOf(
            d1, h1, m30, m15, m5
        )

        val buyScore =
            (if (d1.direction == GoldSignal.BUY) 5 else 0) +
            (if (h1.direction == GoldSignal.BUY) 4 else 0) +
            (if (m30.direction == GoldSignal.BUY) 3 else 0) +
            (if (m15.direction == GoldSignal.BUY) 2 else 0) +
            (if (m5.direction == GoldSignal.BUY) 1 else 0)

        val sellScore =
            (if (d1.direction == GoldSignal.SELL) 5 else 0) +
            (if (h1.direction == GoldSignal.SELL) 4 else 0) +
            (if (m30.direction == GoldSignal.SELL) 3 else 0) +
            (if (m15.direction == GoldSignal.SELL) 2 else 0) +
            (if (m5.direction == GoldSignal.SELL) 1 else 0)

        val bestScore = max(buyScore, sellScore)

        val higherBuy =
            d1.direction == GoldSignal.BUY &&
            h1.direction == GoldSignal.BUY

        val higherSell =
            d1.direction == GoldSignal.SELL &&
            h1.direction == GoldSignal.SELL

        val buyEntryConfirmed =
            m15.direction == GoldSignal.BUY &&
            m5.direction == GoldSignal.BUY &&
            m30.direction != GoldSignal.SELL

        val sellEntryConfirmed =
            m15.direction == GoldSignal.SELL &&
            m5.direction == GoldSignal.SELL &&
            m30.direction != GoldSignal.BUY

        val direction = when {

            buyScore >= MIN_SIGNAL_SCORE &&
                higherBuy &&
                buyEntryConfirmed ->
                GoldSignal.BUY

            sellScore >= MIN_SIGNAL_SCORE &&
                higherSell &&
                sellEntryConfirmed ->
                GoldSignal.SELL

            else -> GoldSignal.WAIT
        }

        if (direction == GoldSignal.WAIT) {
            return waitResult(
                bestScore,
                analyses,
                "Trend yoki kirish tasdiqlari yetarli emas. Kuting."
            )
        }

        val entry = if (direction == GoldSignal.BUY) {
            quote.ask
        } else {
            quote.bid
        }

        val spread = quote.ask - quote.bid
        val executionAtr = m15.atr

        if (
            !executionAtr.isFinite() ||
            executionAtr <= 0
        ) {
            return waitResult(
                bestScore,
                analyses,
                "M15 ATR noto'g'ri."
            )
        }

        if (spread > executionAtr * 0.20) {
            return waitResult(
                bestScore,
                analyses,
                "Spread M15 ATR ga nisbatan juda katta."
            )
        }

        val stopLoss: Double
        val tp1: Double
        val tp2: Double
        val tp3: Double

        if (direction == GoldSignal.BUY) {

            val structuralStop =
                m15.support - executionAtr * 0.2

            val structuralRisk = entry - structuralStop

            if (
                structuralRisk <= 0 ||
                structuralRisk > executionAtr * 2.5
            ) {
                return waitResult(
                    bestScore,
                    analyses,
                    "BUY uchun xavfsiz Stop Loss zonasi topilmadi."
                )
            }

            val risk = max(
                executionAtr * 1.2,
                structuralRisk
            )

            stopLoss = entry - risk
            tp1 = entry + risk * 1.5
            tp2 = entry + risk * 2.5
            tp3 = entry + risk * 3.5

        } else {

            val structuralStop =
                m15.resistance + executionAtr * 0.2

            val structuralRisk = structuralStop - entry

            if (
                structuralRisk <= 0 ||
                structuralRisk > executionAtr * 2.5
            ) {
                return waitResult(
                    bestScore,
                    analyses,
                    "SELL uchun xavfsiz Stop Loss zonasi topilmadi."
                )
            }

            val risk = max(
                executionAtr * 1.2,
                structuralRisk
            )

            stopLoss = entry + risk
            tp1 = entry - risk * 1.5
            tp2 = entry - risk * 2.5
            tp3 = entry - risk * 3.5
        }

        return GoldAnalysisResult(
            signal = direction,
            confirmationScore = bestScore,
            maximumScore = MAX_SCORE,
            entry = roundPrice(entry),
            stopLoss = roundPrice(stopLoss),
            takeProfit1 = roundPrice(tp1),
            takeProfit2 = roundPrice(tp2),
            takeProfit3 = roundPrice(tp3),
            explanation =
                "D1 va H1 trendi, M30 vaziyati, M15 va M5 kirish tasdiqlari tekshirildi.",
            analyses = analyses
        )
    }
}
