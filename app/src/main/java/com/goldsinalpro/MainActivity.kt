package com.goldsinalpro

import android.app.Activity
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.graphics.Color
import android.view.Gravity
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Button
import android.widget.ScrollView
import java.util.Locale
import java.util.concurrent.Executors

class MainActivity : Activity() {

    private val executor = Executors.newSingleThreadExecutor()
    private val handler = Handler(Looper.getMainLooper())

    private lateinit var status: TextView
    private lateinit var price: TextView
    private lateinit var details: TextView
    private lateinit var refreshButton: Button

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(24, 35, 24, 24)
            setBackgroundColor(Color.rgb(12, 18, 32))
        }

        fun makeText(size: Float, color: Int): TextView {
            return TextView(this).apply {
                textSize = size
                setTextColor(color)
                gravity = Gravity.CENTER
                setPadding(8, 12, 8, 12)
            }
        }

        val title = makeText(27f, Color.WHITE)
        title.text = "GOLD SIGNAL PRO"

        status = makeText(17f, Color.YELLOW)
        status.text = "MARKET DATA: READY"

        price = makeText(34f, Color.GREEN)
        price.text = "XAUUSD: --"

        details = makeText(15f, Color.LTGRAY)
        details.gravity = Gravity.START

        refreshButton = Button(this).apply {
            text = "GOLD NARXINI YANGILASH"
            setOnClickListener {
                loadMarketData()
            }
        }

        layout.addView(title)
        layout.addView(status)
        layout.addView(price)
        layout.addView(details)
        layout.addView(refreshButton)

        val scroll = ScrollView(this)
        scroll.addView(layout)
        setContentView(scroll)

        loadMarketData()
    }

    private fun loadMarketData() {

        status.text = "MA'LUMOT OLINMOQDA..."
        status.setTextColor(Color.YELLOW)
        refreshButton.isEnabled = false

        executor.execute {

            try {
                val data = MarketDataClient.getFullSnapshot()
                val analysis = GoldAnalyzer.analyze(data)

                val result = buildString {

                    appendLine("INSTRUMENT: XAUUSD")
                    appendLine("BID: ${data.quote.bid}")
                    appendLine("ASK: ${data.quote.ask}")
                    appendLine(
                        "MID: ${String.format(Locale.US, "%.2f", data.quote.mid)}"
                    )

                    appendLine()
                    appendLine("MANBA: ${data.quote.source}")
                    appendLine("VAQT: ${data.quote.timestamp}")
                    appendLine("HOLAT: ${data.quote.marketState}")

                    appendLine()
                    appendLine("GOLD SIGNAL")
                    appendLine("--------------------")

                    appendLine("SIGNAL: ${analysis.signal}")
                    appendLine(
                        "TASDIQLASH: ${analysis.confirmationScore}/${analysis.maximumScore}"
                    )

                    appendLine()
                    appendLine("ENTRY: ${analysis.entry ?: "--"}")
                    appendLine("STOP LOSS: ${analysis.stopLoss ?: "--"}")
                    appendLine("TP1: ${analysis.takeProfit1 ?: "--"}")
                    appendLine("TP2: ${analysis.takeProfit2 ?: "--"}")
                    appendLine("TP3: ${analysis.takeProfit3 ?: "--"}")

                    appendLine()
                    appendLine("IZOH:")
                    appendLine(analysis.explanation)

                    appendLine()
                    appendLine("TIMEFRAME TAHLILI")
                    appendLine("--------------------")

                    analysis.analyses.forEach { item ->

                        appendLine()
                        appendLine("${item.timeframe}: ${item.direction}")
                        appendLine("Tasdiqlar: ${item.confirmations}/8")
                        appendLine("RSI: ${String.format(Locale.US, "%.2f", item.rsi)}")
                        appendLine("EMA20: ${item.ema20}")
                        appendLine("EMA50: ${item.ema50}")
                        appendLine("EMA100: ${item.ema100}")
                        appendLine("EMA200: ${item.ema200}")
                        appendLine("MACD: ${item.macdHistogram}")
                        appendLine("ATR: ${item.atr}")
                        appendLine("Pattern: ${item.candlePattern}")
                    }
                }

                handler.post {

                    price.text = String.format(
                        Locale.US,
                        "GOLD: %.2f",
                        data.quote.mid
                    )

                    details.text = result

                    status.text = when (analysis.signal) {
                        GoldSignal.BUY -> "BUY SIGNAL"
                        GoldSignal.SELL -> "SELL SIGNAL"
                        GoldSignal.WAIT -> "WAITING"
                    }

                    status.setTextColor(
                        when (analysis.signal) {
                            GoldSignal.BUY -> Color.GREEN
                            GoldSignal.SELL -> Color.RED
                            GoldSignal.WAIT -> Color.YELLOW
                        }
                    )

                    refreshButton.isEnabled = true
                }

            } catch (e: Exception) {

                handler.post {
                    status.text = "ANALYSIS ERROR"
                    status.setTextColor(Color.RED)
                    details.text = e.message ?: "Noma'lum xatolik"
                    refreshButton.isEnabled = true
                }
            }
        }
    }

    override fun onDestroy() {
        executor.shutdownNow()
        handler.removeCallbacksAndMessages(null)
        super.onDestroy()
    }
}
