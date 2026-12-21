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

        val status = TextView(this)
        status.text = "SYSTEM READY"
        status.textSize = 20f
        status.setTextColor(Color.GREEN)
        status.gravity = Gravity.CENTER

        val info = TextView(this)
        info.text = "XAUUSD SIGNAL SYSTEM"
        info.textSize = 16f
        info.setTextColor(Color.LTGRAY)
        info.gravity = Gravity.CENTER

        layout.addView(title)
        layout.addView(status)
        layout.addView(info)

        setContentView(layout)
    }
}
