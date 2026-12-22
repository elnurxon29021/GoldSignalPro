package com.goldsinalpro

data class BacktestTrade(
    val signal: GoldSignal,
    val entry: Double,
    val stopLoss: Double,
    val takeProfit: Double,
    val exitPrice: Double,
    val isWin: Boolean,
    val profitR: Double
)

data class BacktestResult(
    val totalTrades: Int,
    val winningTrades: Int,
    val losingTrades: Int,
    val winRate: Double,
    val averageProfitR: Double,
    val totalProfitR: Double
)

object BacktestEngine {

    fun calculate(trades: List<BacktestTrade>): BacktestResult {

        val completed = trades.filter {
            it.entry > 0 &&
            it.stopLoss > 0 &&
            it.takeProfit > 0 &&
            it.exitPrice > 0 &&
            it.signal != GoldSignal.WAIT &&
            it.profitR.isFinite()
        }

        val wins = completed.count { it.isWin }
        val losses = completed.size - wins

        val totalR = completed.sumOf { it.profitR }

        val winRate = if (completed.isNotEmpty()) {
            wins.toDouble() / completed.size * 100.0
        } else {
            0.0
        }

        val averageR = if (completed.isNotEmpty()) {
            totalR / completed.size
        } else {
            0.0
        }

        return BacktestResult(
            totalTrades = completed.size,
            winningTrades = wins,
            losingTrades = losses,
            winRate = winRate,
            averageProfitR = averageR,
            totalProfitR = totalR
        )
    }
}
