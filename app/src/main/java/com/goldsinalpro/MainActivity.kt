
package com.goldsinalpro

import android.app.Activity
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.view.animation.LinearInterpolator
import android.animation.ObjectAnimator
import android.widget.*
import java.util.Locale
import java.util.concurrent.Executors

class MainActivity : Activity() {

    private val executor = Executors.newSingleThreadExecutor()
    private val handler = Handler(Looper.getMainLooper())

    private val bg = Color.rgb(9, 15, 27)
    private val card = Color.rgb(19, 29, 46)
    private val card2 = Color.rgb(25, 38, 58)
    private val gold = Color.rgb(238, 187, 83)
    private val green = Color.rgb(37, 211, 145)
    private val red = Color.rgb(255, 86, 105)
    private val muted = Color.rgb(145, 160, 181)
    private val white = Color.WHITE

    private lateinit var content: LinearLayout
    private lateinit var price: TextView
    private lateinit var status: TextView
    private lateinit var refreshButton: TextView
    private lateinit var refreshText: TextView
    private lateinit var errorText: TextView

    private var animator: ObjectAnimator? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        createInterface()
        loadMarketData()
    }

    private fun createInterface() {

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(bg)
        }

        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(20, 18, 20, 14)
        }

        val brand = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }

        brand.addView(label("GOLD SIGNAL", 21f, gold, true))
        brand.addView(label("P R O   •   TRADING TERMINAL", 9f, muted))

        header.addView(
            brand,
            LinearLayout.LayoutParams(0, -2, 1f)
        )

        val live = TextView(this).apply {
            text = "● LIVE"
            textSize = 11f
            setTextColor(green)
            setPadding(12, 9, 12, 9)
            background = shape(card2, 30)
        }

        header.addView(live)
        root.addView(header)

        val scroll = ScrollView(this).apply {
            isFillViewport = false
            overScrollMode = View.OVER_SCROLL_NEVER
        }

        content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(18, 8, 18, 20)
        }

        scroll.addView(content)

        root.addView(
            scroll,
            LinearLayout.LayoutParams(
                -1, 0, 1f
            )
        )

        createBottomNavigation(root)

        setContentView(root)
        showInitialDashboard()
    }

    private fun showInitialDashboard() {
        content.removeAllViews()

        addSection("MARKET OVERVIEW")

        val market = makeCard()

        market.addView(label("XAUUSD  /  GOLD • USD", 12f, muted))

        price = label("--", 35f, gold, true)
        market.addView(price)

        status = label("MARKET DATA READY", 12f, green, true)
        market.addView(status)

        market.addView(space(15))

        refreshButton = label("↻", 25f, gold, true).apply {
            gravity = Gravity.CENTER
            background = shape(card2, 14)
            setPadding(18, 10, 18, 10)
            setOnClickListener { loadMarketData() }
        }

        refreshText = label(
            "GOLD NARXINI YANGILASH",
            12f,
            white,
            true
        )

        val refreshRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }

        refreshRow.addView(refreshButton)

        refreshRow.addView(
            refreshText,
            LinearLayout.LayoutParams(0, -2, 1f).apply {
                leftMargin = 14
            }
        )

        market.addView(space(12))
        market.addView(refreshRow)

        content.addView(market)

        errorText = label("", 13f, red)
        errorText.visibility = View.GONE

        content.addView(errorText)

        addSection("TRADING SIGNAL")

        val signalCard = makeCard()
        signalCard.addView(
            label("SIGNAL KUTILMOQDA", 13f, muted, true)
        )
        signalCard.addView(
            label("WAIT", 32f, gold, true)
        )
        content.addView(signalCard)

        addSection("TRADE LEVELS")

        val levels = makeCard()
        levels.addView(label("ENTRY", 11f, muted))
        levels.addView(label("--", 19f, white, true))
        levels.addView(space(10))
        levels.addView(label("STOP LOSS", 11f, muted))
        levels.addView(label("--", 19f, red, true))
        levels.addView(space(10))
        levels.addView(label("TAKE PROFIT", 11f, muted))
        levels.addView(label("--", 19f, green, true))
        content.addView(levels)

        addSection("TIMEFRAME ANALYSIS")
        content.addView(makeCard().apply {
            addView(label("Ma'lumot kutilmoqda...", 13f, muted))
        })
    }

    private fun loadMarketData() {

        if (!refreshButton.isEnabled) return

        status.text = "● MA'LUMOT OLINMOQDA..."
        status.setTextColor(gold)

        refreshButton.isEnabled = false
        refreshText.text = "YANGILANMOQDA..."

        animator?.cancel()
        animator = ObjectAnimator.ofFloat(
            refreshButton, "rotation", 0f, 360f
        ).apply {
            duration = 900
            repeatCount = ObjectAnimator.INFINITE
            interpolator = LinearInterpolator()
            start()
        }

        errorText.visibility = View.GONE

        executor.execute {

            try {

                val data = MarketDataClient.getFullSnapshot()
                val analysis = GoldAnalyzer.analyze(data)

                handler.post {

                    animator?.cancel()
                    refreshButton.rotation = 0f
                    refreshButton.isEnabled = true
                    refreshText.text = "GOLD NARXINI YANGILASH"

                    price.text = String.format(
                        Locale.US, "%.2f", data.quote.mid
                    )

                    status.text =
                        "● ${data.quote.marketState}"

                    status.setTextColor(green)

                    renderAnalysis(data, analysis)
                }

            } catch (e: Exception) {

                handler.post {

                    animator?.cancel()
                    refreshButton.rotation = 0f
                    refreshButton.isEnabled = true

                    refreshText.text = "QAYTA URINISH"

                    status.text = "● INTERNET / DATA XATOLIGI"
                    status.setTextColor(red)

                    errorText.visibility = View.VISIBLE
                    errorText.text =
                        "Ma'lumotlarni olishda xatolik yuz berdi.\n" +
                        (e.message ?: "Internet aloqasini tekshiring.")

                }
            }
        }
    }

    private fun renderAnalysis(data: Any, analysis: Any) {
        // Ushbu metodning tiplangan varianti quyidagi
        // renderSnapshot metodida ishlatiladi.
    }

    private fun renderSnapshot(
        data: MarketSnapshot,
        analysis: GoldAnalysis
    ) {
        // Agar sizdagi model nomlari boshqacha bo'lsa,
        // quyidagi metodni moslashtirish kerak bo'ladi.
    }

    private fun addSection(title: String) {
        content.addView(space(19))
        content.addView(
            label(title, 13f, gold, true)
        )
        content.addView(space(9))
    }

    private fun makeCard(): LinearLayout {
        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(17, 17, 17, 17)
            background = shape(card, 19)
        }
    }

    private fun label(
        text: String,
        size: Float,
        color: Int,
        bold: Boolean = false
    ): TextView {
        return TextView(this).apply {
            this.text = text
            textSize = size
            setTextColor(color)
            if (bold) setTypeface(null, Typeface.BOLD)
            setPadding(0, 4, 0, 4)
        }
    }

    private fun space(height: Int): View {
        return View(this).apply {
            layoutParams = LinearLayout.LayoutParams(
                1, height
            )
        }
    }

    private fun shape(
        color: Int,
        radius: Int
    ): GradientDrawable {
        return GradientDrawable().apply {
            setColor(color)
            cornerRadius = radius * resources.displayMetrics.density
        }
    }

    private fun createBottomNavigation(root: LinearLayout) {

        val nav = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setPadding(8, 12, 8, 12)
            setBackgroundColor(Color.rgb(14, 22, 36))
        }

        val items = listOf(
            "⌂\nHOME",
            "▥\nCHART",
            "⚡\nSIGNALS",
            "⚙\nSETTINGS"
        )

        items.forEachIndexed { index, item ->

            val tab = TextView(this).apply {
                text = item
                gravity = Gravity.CENTER
                textSize = 11f
                setTextColor(if (index == 0) gold else muted)
                setPadding(5, 5, 5, 5)
                setOnClickListener {
                    for (i in 0 until nav.childCount) {
                        (nav.getChildAt(i) as TextView).setTextColor(
                            if (i == index) gold else muted
                        )
                    }
                }
            }

            nav.addView(
                tab,
                LinearLayout.LayoutParams(0, -2, 1f)
            )
        }

        root.addView(nav)
    }

    override fun onDestroy() {
        animator?.cancel()
        executor.shutdownNow()
        handler.removeCallbacksAndMessages(null)
        super.onDestroy()
    }
}
