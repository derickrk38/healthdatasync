package com.healthsync.app

import android.os.Bundle
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity

class MainActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val textView = TextView(this).apply {
            text = "HealthSync Server Ready"
            textSize = 24f
            setPadding(48, 120, 48, 48)
        }
        setContentView(textView)
    }
}