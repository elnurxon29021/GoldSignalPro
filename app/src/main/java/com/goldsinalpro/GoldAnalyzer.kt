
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

    private const val MAX_SCORE = 12
    private const val MIN_SIGNAL_SCORE = 9

    private fun ema(values: List<Double>, period: Int): Double {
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

        val result = MutableList(values.size) { Double.NaN }
        val multiplier = 2.0 / (period + 1)

        var current = values.take(period).average()
        result[period - 1] = current

        for (i in period until values.size) {
            current += (values[i] - current) * multiplier
            result[i] = current
        }

        return result
    }

    private fun rsi(values: List<Double>): Double {
        require(values.size > 14)

        val changes = values.zipWithNext { a, b -> b - a }

        var gain = changes.take(14)
            .map { max(it, 0.0) }.average()

        var loss = changes.take(14)
            .map { max(-it, 0.0) }.average()

        for (i in 14 until changes.size) {
            gain = (gain * 13.0 + max(changes[i], 0.0)) / 14.0
            loss = (loss * 13.0 + max(-changes[i], 0.0)) / 14.0
        }

        if (gain == 0.0 && loss == 0.0) return 50.0
        if (loss == 0.0) return 100.0
        if (gain == 0.0) return 0.0

        return 100.0 - 100.0 / (1.0 + gain / loss)
    }

    private fun atr(candles: List<Candle>): Double {
        val ranges = candles.zipWithNext { previous, current ->
            max(
                current.high - current.low,
                max(
                    abs(current.high - previous.close),
                    abs(current.low - previous.close)
                )
            )
        }

        require(ranges.size >= 14)

        var result = ranges.take(14).average()

        for (i in 14 until ranges.size) {
            result = (result * 13.0 + ranges[i]) / 14.0
        }

        return result
    }

    private fun macdHistogram(values: List<Double>): Double {
        require(values.size >= 60)

        val fast = emaSeries(values, 12)
        val slow = emaSeries(values, 26)

        val macd = (25 until values.size).map {
            fast[it] - slow[it]
        }

        val signal = emaSeries(macd, 9)

        return macd.last() - signal.last()
    }

    private fun bollinger(values: List<Double>): Pair<Double, Double> {
        val recent = values.takeLast(20)
        val average = recent.average()

        val deviation = sqrt(
            recent.map {
                (it - average) * (it - average)
            }.average()
        )

        return Pair(
            average + 2.0 * deviation,
            average - 2.0 * deviation
        )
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

        if (
            body > 0.0 &&
            lowerWick >= body * 2.0 &&
            upperWick <= body &&
            current.close > current.open
        ) return "BULLISH_PIN_BAR"

        if (
            body > 0.0 &&
            upperWick >= body * 2.0 &&
            lowerWick <= body &&
            current.close < current.open
        ) return "BEARISH_PIN_BAR"

        return "NONE"
    }

    private fun analyzeTimeframe(
        name: String,
        candles: List<Candle>
    ): TimeframeAnalysis {

        val required = when (name) {
            "H1" -> 101
            "M30", "M15" -> 150
            else -> 200
        }

        val sorted = candles.sortedBy { it.time }

        require(sorted.size >= required) {
            "$name: kamida $required ta sham kerak."
        }

        require(sorted.zipWithNext().all {
            it.first.time < it.second.time
        }) {
            "$name: shamlar vaqti takrorlangan."
        }

        require(sorted.all {
            it.open.isFinite() &&
            it.high.isFinite() &&
            it.low.isFinite() &&
            it.close.isFinite() &&
            it.open > 0.0 &&
            it.close > 0.0 &&
            it.high >= max(it.open, it.close) &&
            it.low <= min(it.open, it.close) &&
            it.high >= it.low &&
            it.volume >= 0
        }) {
            "$name: noto'g'ri sham ma'lumoti."
        }

        val closes = sorted.map { it.close }
        val current = closes.last()

        val e20 = ema(closes, 20)
        val e50 = ema(closes, 50)
        val e100 = ema(closes, 100)

        val useEma200 = name == "D1" || name == "M5"

        val e200 = if (useEma200) {
            ema(closes, 200)
        } else null

        val bullishTrend = if (useEma200) {
            e50 > e100 && e100 > e200!!
        } else {
            e50 > e100
        }

        val bearishTrend = if (useEma200) {
            e50 < e100 && e100 < e200!!
        } else {
            e50 < e100
        }

        val currentRsi = rsi(closes)
        val currentMacd = macdHistogram(closes)
        val currentAtr = atr(sorted)
        val bands = bollinger(closes)
        val middle = (bands.first + bands.second) / 2.0

        // Yaqin 20 ta yopilgan sham asosida struktura.
        val recent = sorted.takeLast(20)
        val support = recent.minOf { it.low }
        val resistance = recent.maxOf { it.high }

        val pattern = candlePattern(sorted)

        val bullish = listOf(
            bullishTrend,
            e20 > e50,
            current > e20,
            currentMacd > 0.0,
            currentRsi in 50.0..70.0,
            current > middle,
            current > e100,
            pattern == "BULLISH_ENGULFING" ||
                pattern == "BULLISH_PIN_BAR"
        )

        val bearish = listOf(
            bearishTrend,
            e20 < e50,
            current < e20,
            currentMacd < 0.0,
            currentRsi in 30.0..50.0,
            current < middle,
            current < e100,
            pattern == "BEARISH_ENGULFING" ||
                pattern == "BEARISH_PIN_BAR"
        )

        val buyScore = bullish.count { it }
        val sellScore = bearish.count { it }

        val direction = when {
            buyScore >= 5 && buyScore - sellScore >= 2 ->
                GoldSignal.BUY

            sellScore >= 5 && sellScore - buyScore >= 2 ->
                GoldSignal.SELL

            else -> GoldSignal.WAIT
        }

        return TimeframeAnalysis(
            timeframe = name,
            direction = direction,
            confirmations = max(buyScore, sellScore),
            rsi = currentRsi,
            ema20 = e20,
            ema50 = e50,
            ema100 = e100,
            ema200 = e200,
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

    fun analyze(snapshot: MarketSnapshot): GoldAnalysisResult {

        val quote = snapshot.quote

        if (quote.stale || quote.marketState != "open") {
            return waitResult(
                0,
                emptyList(),
                "Narx eskirgan yoki bozor yopiq."
            )
        }

        if (
            !quote.bid.isFinite() ||
            !quote.ask.isFinite() ||
            !quote.mid.isFinite() ||
            quote.bid <= 0.0 ||
            quote.ask < quote.bid ||
            quote.mid <= 0.0
        ) {
            return waitResult(
                0,
                emptyList(),
                "Narx ma'lumotlari noto'g'ri."
            )
        }

        val analyses = mutableListOf<TimeframeAnalysis>()

        val timeframeData = listOf(
            "D1" to snapshot.d1,
            "H1" to snapshot.h1,
            "M30" to snapshot.m30,
            "M15" to snapshot.m15,
            "M5" to snapshot.m5
        )

        for ((name, candles) in timeframeData) {
            try {
                analyses.add(analyzeTimeframe(name, candles))
            } catch (e: Exception) {
                return waitResult(
                    0,
                    analyses,
                    "$name tahlil xatosi: ${e.message}"
                )
            }
        }

        val d1 = analyses[0]
        val h1 = analyses[1]
        val m30 = analyses[2]
        val m15 = analyses[3]
        val m5 = analyses[4]

        val buyScore =
            (if (h1.direction == GoldSignal.BUY) 4 else 0) +
            (if (m30.direction == GoldSignal.BUY) 3 else 0) +
            (if (m15.direction == GoldSignal.BUY) 2 else 0) +
            (if (m5.direction == GoldSignal.BUY) 2 else 0) +
            (if (d1.direction == GoldSignal.BUY) 1 else 0)

        val sellScore =
            (if (h1.direction == GoldSignal.SELL) 4 else 0) +
            (if (m30.direction == GoldSignal.SELL) 3 else 0) +
            (if (m15.direction == GoldSignal.SELL) 2 else 0) +
            (if (m5.direction == GoldSignal.SELL) 2 else 0) +
            (if (d1.direction == GoldSignal.SELL) 1 else 0)

        val bestScore = max(buyScore, sellScore)

        val buyConfirmed =
            h1.direction == GoldSignal.BUY &&
            m30.direction == GoldSignal.BUY &&
            m15.direction == GoldSignal.BUY &&
            m5.direction == GoldSignal.BUY &&
            d1.direction != GoldSignal.SELL

        val sellConfirmed =
            h1.direction == GoldSignal.SELL &&
            m30.direction == GoldSignal.SELL &&
            m15.direction == GoldSignal.SELL &&
            m5.direction == GoldSignal.SELL &&
            d1.direction != GoldSignal.BUY

        val direction = when {
            buyScore >= MIN_SIGNAL_SCORE && buyConfirmed ->
                GoldSignal.BUY

            sellScore >= MIN_SIGNAL_SCORE && sellConfirmed ->
                GoldSignal.SELL

            else -> GoldSignal.WAIT
        }

        if (direction == GoldSignal.WAIT) {
            return waitResult(
                bestScore,
                analyses,
                "Trend tasdiqlari yetarli emas. Kutish kerak."
            )
        }

        val entry = if (direction == GoldSignal.BUY) {
            quote.ask
        } else {
            quote.bid
        }

        val spread = quote.ask - quote.bid
        val executionAtr = m15.atr

        if (!executionAtr.isFinite() || executionAtr <= 0.0) {
            return waitResult(bestScore, analyses, "M15 ATR noto'g'ri.")
        }

        if (spread > executionAtr * 0.15) {
            return waitResult(bestScore, analyses, "Spread juda katta.")
        }

        // Kechikkan kirish va haddan tashqari cho'zilgan narx filtri.
        if (
            direction == GoldSignal.BUY &&
            (m5.rsi >= 70.0 || entry - m5.ema20 > executionAtr)
        ) {
            return waitResult(
                bestScore,
                analyses,
                "BUY kechikkan. Yangi tasdiq kuting."
            )
        }

        if (
            direction == GoldSignal.SELL &&
            (m5.rsi <= 30.0 || m5.ema20 - entry > executionAtr)
        ) {
            return waitResult(
                bestScore,
                analyses,
                "SELL kechikkan. Yangi tasdiq kuting."
            )
        }

        val structuralStop: Double
        val structuralRisk: Double

        if (direction == GoldSignal.BUY) {
            structuralStop = m15.support - executionAtr * 0.2
            structuralRisk = entry - structuralStop
        } else {
            structuralStop = m15.resistance + executionAtr * 0.2
            structuralRisk = structuralStop - entry
        }

        if (
            !structuralRisk.isFinite() ||
            structuralRisk <= 0.0 ||
            structuralRisk > executionAtr * 3.0
        ) {
            return waitResult(
                bestScore,
                analyses,
                "Yaroqli strukturaviy Stop Loss topilmadi."
            )
        }

        val risk = max(
            structuralRisk,
            executionAtr * 1.2
        )

        if (risk > executionAtr * 3.0) {
            return waitResult(
                bestScore,
                analyses,
                "Stop Loss masofasi juda katta."
            )
        }

        val stopLoss: Double
        val tp1: Double
        val tp2: Double
        val tp3: Double

        if (direction == GoldSignal.BUY) {
            stopLoss = entry - risk
            tp1 = entry + risk * 1.5
            tp2 = entry + risk * 2.0
            tp3 = entry + risk * 3.0
        } else {
            stopLoss = entry + risk
            tp1 = entry - risk * 1.5
            tp2 = entry - risk * 2.0
            tp3 = entry - risk * 3.0
        }

        if (
            !stopLoss.isFinite() ||
            !tp1.isFinite() ||
            !tp2.isFinite() ||
            !tp3.isFinite()
        ) {
            return waitResult(
                bestScore,
                analyses,
                "SL/TP hisoblashda xato."
            )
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
                "D1 yo'nalishi, H1 trend, M30 struktura, M15 va M5 tasdiqlari, RSI, MACD, ATR va kechikkan kirish filtri tekshirildi.",
            analyses = analyses
        )
    }
}
