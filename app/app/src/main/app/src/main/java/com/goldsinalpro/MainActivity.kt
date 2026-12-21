
package com.goldsinalpro

import android.app.Activity
import android.os.Bundle
import android.graphics.Color
import android.view.Gravity
import android.widget.LinearLayout
import android.widget.TextView

class MainActivity : Activity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val layout = LinearLayout(this)
        layout.orientation = LinearLayout.VERTICAL
        layout.gravity = Gravity.CENTER
        layout.setPadding(24, 24, 24, 24)
        layout.setBackgroundColor(Color.rgb(12, 18, 32))

        val title = TextView(this)
        title.text = "GOLD SIGNAL PRO"
        title.textSize = 28f
        title.setTextColor(Color.WHITE)
        title.gravity = Gravity.CENTER

        val subtitle = TextView(this)
        subtitle.text = "XAUUSD SMART SIGNAL SYSTEM"
        subtitle.textSize = 15f
        subtitle.setTextColor(Color.LTGRAY)
        subtitle.gravity = Gravity.CENTER

        val status = TextView(this)
        status.text = "SYSTEM READY"
        status.textSize = 20f
        status.setTextColor(Color.GREEN)
        status.gravity = Gravity.CENTER

        val buy = TextView(this)
        buy.text = "BUY SIGNAL: WAITING"
        buy.textSize = 20f
        buy.setTextColor(Color.GREEN)
        buy.gravity = Gravity.CENTER

        val sell = TextView(this)
        sell.text = "SELL SIGNAL: WAITING"
        sell.textSize = 20f
        sell.setTextColor(Color.RED)
        sell.gravity = Gravity.CENTER

        layout.addView(title)
        layout.addView(subtitle)
        layout.addView(status)
        layout.addView(buy)
        layout.addView(sell)

        setContentView(layout)
    }
}
