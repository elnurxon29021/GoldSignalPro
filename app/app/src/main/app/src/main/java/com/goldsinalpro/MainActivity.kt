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
    private lateinit var signal: TextView
    private lateinit var details: TextView
    private lateinit var refreshButton: Button

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(24, 30, 24, 30)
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

        val title = makeText(28f, Color.WHITE)
        title.text = "GOLD SIGNAL PRO"

        val subtitle = makeText(14f, Color.LTGRAY)
        subtitle.text = "XAUUSD SMART ANALYSIS 2.0"

        status = makeText(17f, Color.YELLOW)
        status.text = "SYSTEM READY"

        price = makeText(32f, Color.GREEN)
        price.text = "GOLD: --"

        signal = makeText(27f, Color.YELLOW)
        signal.text = "SIGNAL: WAIT"

        details = makeText(14f, Color.LTGRAY)
        details.gravity = Gravity.START

        refreshButton = Button(this).apply {
            text = "BOZORNI TAHLIL QILISH"
            setOnClickListener {
                loadMarketData()
            }
        }

        layout.addView(title)
        layout.addView(subtitle)
        layout.addView(status)
        layout.addView(price)
        layout.addView(signal)
        layout.addView(details)
        layout.addView(refreshButton)

        val scroll = ScrollView(this)
        scroll.addView(layout)
        setContentView(scroll)

        loadMarketData()
    }

    private fun loadMarketData() {

        status.text = "BOZOR MA'LUMOTLARI OLINMOQDA..."
        status.setTextColor(Color.YELLOW)
        refreshButton.isEnabled = false

        executor.execute {
            try {
                // 1. Bozor ma'lumotlarini olish
                val snapshot = MarketDataClient.getFullSnapshot()

                // 2. Texnik tahlilni bajarish
                val analysis = GoldAnalyzer.analyze(snapshot)

                // 3. Natijalarni tayyorlash
                val result = buildString {

                    appendLine("INSTRUMENT: XAUUSD")
                    appendLine("BID: ${snapshot.quote.bid}")
                    appendLine("ASK: ${snapshot.quote.ask}")
                    appendLine("MID: ${snapshot.quote.mid}")
                    appendLine("MANBA: ${snapshot.quote.source}")
                    appendLine("VAQT: ${snapshot.quote.timestamp}")
                    appendLine()

                    appendLine("===== SIGNAL TAHLILI =====")
                    appendLine("SIGNAL: ${analysis.signal}")
                    appendLine(
                        "TASDIQ: ${analysis.confirmationScore} / ${analysis.maximumScore}"
                    )
                    appendLine()
                    appendLine("===== SAVDO DARAJALARI =====")

                    appendLine(
                        "ENTRY: ${analysis.entry?.let { format(it) } ?: "--"}"
                    )
                    appendLine(
                        "STOP LOSS: ${analysis.stopLoss?.let { format(it) } ?: "--"}"
                    )
                    appendLine(
                        "TAKE PROFIT 1: ${analysis.takeProfit1?.let { format(it) } ?: "--"}"
                    )
                    appendLine(
                        "TAKE PROFIT 2: ${analysis.takeProfit2?.let { format(it) } ?: "--"}"
                    )
                    appendLine(
                        "TAKE PROFIT 3: ${analysis.takeProfit3?.let { format(it) } ?: "--"}"
                    )

                    appendLine()
                    appendLine("===== TIMEFRAME TAHLILI =====")

                    analysis.analyses.forEach { item ->
                        appendLine()
                        appendLine("--- ${item.timeframe} ---")
                        appendLine("YO'NALISH: ${item.direction}")
                        appendLine("TASDIQLAR: ${item.confirmations}/8")
                        appendLine("RSI: ${format(item.rsi)}")
                        appendLine("EMA 20: ${format(item.ema20)}")
                        appendLine("EMA 50: ${format(item.ema50)}")
                        appendLine("EMA 100: ${format(item.ema100)}")
                        appendLine("EMA 200: ${format(item.ema200)}")
                        appendLine("MACD: ${format(item.macdHistogram)}")
                        appendLine("ATR: ${format(item.atr)}")
                        appendLine(
                            "BOLLINGER UPPER: ${format(item.bollingerUpper)}"
                        )
                        appendLine(
                            "BOLLINGER LOWER: ${format(item.bollingerLower)}"
                        )
                        appendLine("SUPPORT: ${format(item.support)}")
                        appendLine("RESISTANCE: ${format(item.resistance)}")
                        appendLine("SHAM: ${item.candlePattern}")
                    }

                    appendLine()
                    appendLine("===== XULOSA =====")
                    appendLine(analysis.explanation)
                    appendLine()
                    appendLine(
                        "ESLATMA: Signal avtomatik savdo buyrug'i emas."
                    )
                }

                handler.post {
                    price.text = String.format(
                        Locale.US,
                        "GOLD: %.2f",
                        snapshot.quote.mid
                    )

                    signal.text = "SIGNAL: ${analysis.signal}"

                    signal.setTextColor(
                        when (analysis.signal) {
                            GoldSignal.BUY -> Color.GREEN
                            GoldSignal.SELL -> Color.RED
                            GoldSignal.WAIT -> Color.YELLOW
                        }
                    )

                    details.text = result
                    status.text = "MARKET DATA: CONNECTED"
                    status.setTextColor(Color.GREEN)
                    refreshButton.isEnabled = true
                }

            } catch (e: Exception) {

                handler.post {
                    status.text = "ANALYSIS ERROR"
                    status.setTextColor(Color.RED)

                    signal.text = "SIGNAL: WAIT"
                    signal.setTextColor(Color.YELLOW)

                    details.text = e.message
                        ?: "Noma'lum xatolik"

                    refreshButton.isEnabled = true
                }
            }
        }
    }

    private fun format(value: Double): String {
        return String.format(Locale.US, "%.2f", value)
    }

    override fun onDestroy() {
        executor.shutdownNow()
        handler.removeCallbacksAndMessages(null)
        super.onDestroy()
    }
}
