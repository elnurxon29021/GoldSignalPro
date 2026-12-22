package com.goldsinalpro

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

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
    val atr: Double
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

    private const val MIN_CANDLES = 100

    private fun ema(
        values: List<Double>,
        period: Int
    ): Double {
        require(values.size >= period)

        val multiplier = 2.0 / (period + 1)
        var result = values.take(period).average()

        for (i in period until values.size) {
            result = (values[i] - result) *
                    multiplier + result
        }

        return result
    }

    private fun rsi(
        candles: List<Candle>,
        period: Int = 14
    ): Double {
        val closes = candles.map { it.close }

        var gains = 0.0
        var losses = 0.0

        for (i in 1..period) {
            val change = closes[i] - closes[i - 1]

            if (change > 0) gains += change
            else losses += abs(change)
        }

        var avgGain = gains / period
        var avgLoss = losses / period

        for (i in period + 1 until closes.size) {
            val change = closes[i] - closes[i - 1]

            avgGain = (
                avgGain * (period - 1) +
                max(change, 0.0)
            ) / period

            avgLoss = (
                avgLoss * (period - 1) +
                max(-change, 0.0)
            ) / period
        }

        if (avgLoss == 0.0) return 100.0

        val rs = avgGain / avgLoss

        return 100.0 - (100.0 / (1.0 + rs))
    }

    private fun atr(
        candles: List<Candle>,
        period: Int = 14
    ): Double {
        val ranges = mutableListOf<Double>()

        for (i in 1 until candles.size) {
            val current = candles[i]
            val previous = candles[i - 1]

            val range = max(
                current.high - current.low,
                max(
                    abs(current.high - previous.close),
                    abs(current.low - previous.close)
                )
            )

            ranges.add(range)
        }

        return ranges.takeLast(period).average()
    }

    private fun macdHistogram(
        candles: List<Candle>
    ): Double {
        val closes = candles.map { it.close }

        fun calculateEmaSeries(
            values: List<Double>,
            period: Int
        ): List<Double> {
            val multiplier = 2.0 / (period + 1)
            val output = mutableListOf<Double>()

            var current = values.first()

            for (value in values) {
                current += (value - current) * multiplier
                output.add(current)
            }

            return output
        }

        val ema12 = calculateEmaSeries(closes, 12)
        val ema26 = calculateEmaSeries(closes, 26)

        val macd = ema12.indices.map {
            ema12[it] - ema26[it]
        }

        val signal = calculateEmaSeries(macd, 9)

        return macd.last() - signal.last()
    }

    private fun roundPrice(value: Double): Double {
        return kotlin.math.round(value * 100.0) / 100.0
    }

    private fun analyzeTimeframe(
        name: String,
        candles: List<Candle>
    ): TimeframeAnalysis {

        require(candles.size >= MIN_CANDLES) {
            "$name: shamlar yetarli emas"
        }

        val sorted = candles.sortedBy { it.time }

        require(sorted.all {
            it.open.isFinite() &&
            it.high.isFinite() &&
            it.low.isFinite() &&
            it.close.isFinite() &&
            it.high >= max(it.open, it.close) &&
            it.low <= min(it.open, it.close) &&
            it.high >= it.low
        }) {
            "$name: sham ma'lumotlari noto'g'ri"
        }

        val closes = sorted.map { it.close }

        val ema50 = ema(closes, 50)
        val ema100 = ema(closes, 100)
        val currentClose = closes.last()

        val currentRsi = rsi(sorted)
        val currentMacd = macdHistogram(sorted)
        val currentAtr = atr(sorted)

        val bullishChecks = listOf(
            ema50 > ema100,
            currentClose > ema50,
            currentMacd > 0,
            currentRsi in 50.0..70.0
        )

        val bearishChecks = listOf(
            ema50 < ema100,
            currentClose < ema50,
            currentMacd < 0,
            currentRsi in 30.0..50.0
        )

        val bullScore = bullishChecks.count { it }
        val bearScore = bearishChecks.count { it }

        val direction = when {
            bullScore >= 3 && bullScore > bearScore ->
                GoldSignal.BUY

            bearScore >= 3 && bearScore > bullScore ->
                GoldSignal.SELL

            else -> GoldSignal.WAIT
        }

        return TimeframeAnalysis(
            timeframe = name,
            direction = direction,
            confirmations = max(bullScore, bearScore),
            rsi = currentRsi,
            ema50 = ema50,
            ema100 = ema100,
            macdHistogram = currentMacd,
            atr = currentAtr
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

        require(snapshot.quote.bid > 0 &&
                snapshot.quote.ask >= snapshot.quote.bid) {
            "Narx ma'lumotlari noto'g'ri"
        }

        val h1 = analyzeTimeframe("H1", snapshot.h1)
        val m30 = analyzeTimeframe("M30", snapshot.m30)
        val m15 = analyzeTimeframe("M15", snapshot.m15)
        val m5 = analyzeTimeframe("M5", snapshot.m5)

        val all = listOf(h1, m30, m15, m5)

        val weights = listOf(2, 2, 1, 1)

        val buyScore = all.indices.sumOf {
            (if (all[it].direction == GoldSignal.BUY)
                all[it].confirmations else 0) * weights[it]
        }

        val sellScore = all.indices.sumOf {
            (if (all[it].direction == GoldSignal.SELL)
                all[it].confirmations else 0) * weights[it]
        }

        val maxScore = 24

        val direction = when {
            h1.direction == GoldSignal.BUY &&
            m30.direction == GoldSignal.BUY &&
            m15.direction == GoldSignal.BUY &&
            m5.direction == GoldSignal.BUY &&
            buyScore >= 18 -> GoldSignal.BUY

            h1.direction == GoldSignal.SELL &&
            m30.direction == GoldSignal.SELL &&
            m15.direction == GoldSignal.SELL &&
            m5.direction == GoldSignal.SELL &&
            sellScore >= 18 -> GoldSignal.SELL

            else -> GoldSignal.WAIT
        }

        if (direction == GoldSignal.WAIT) {
            return GoldAnalysisResult(
                signal = GoldSignal.WAIT,
                confirmationScore = max(buyScore, sellScore),
                maximumScore = maxScore,
                entry = null,
                stopLoss = null,
                takeProfit1 = null,
                takeProfit2 = null,
                takeProfit3 = null,
                explanation = "Timeframe tasdiqlari yetarli emas. Kuting.",
                analyses = all
            )
        }

        val entry = snapshot.quote.mid
        val risk = m5.atr * 1.5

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
            confirmationScore = if (direction == GoldSignal.BUY)
                buyScore else sellScore,
            maximumScore = maxScore,
            entry = roundPrice(entry),
            stopLoss = roundPrice(stopLoss),
            takeProfit1 = roundPrice(tp1),
            takeProfit2 = roundPrice(tp2),
            takeProfit3 = roundPrice(tp3),
            explanation = "H1, M30, M15 va M5 yo'nalishlari tasdiqlandi.",
            analyses = all
        )
    }
}
