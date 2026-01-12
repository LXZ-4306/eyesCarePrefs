package com.example.myapplication876000

import android.os.Bundle
import android.view.WindowManager
import android.widget.Button
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import java.util.Locale

/**
 * Small dialog-like Activity used as a "popup" warning when the user is too close to the screen.
 *
 * Note: showing over other apps requires the user to enable "Display over other apps"
 * (SYSTEM_ALERT_WINDOW). If not granted, we silently do nothing.
 */
class TooCloseAlertActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Make sure it can appear even when the device is locked (best-effort).
        @Suppress("DEPRECATION")
        window.addFlags(
            WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON or
                WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON or
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED
        )

        setContentView(R.layout.activity_too_close_alert)

        val ratio = intent?.getFloatExtra(EXTRA_RATIO, 0f) ?: 0f
        val ratioText = String.format(Locale.getDefault(), "%.2f", ratio)
        findViewById<TextView>(R.id.detail).text = getString(R.string.too_close_detail, ratioText)

        findViewById<Button>(R.id.okButton).setOnClickListener { finish() }

        // Tap the dimmed background to dismiss.
        findViewById<android.view.View>(android.R.id.content).setOnClickListener { finish() }
    }

    override fun onPause() {
        super.onPause()
        // Auto-dismiss so it doesn't linger.
        finish()
    }

    companion object {
        const val EXTRA_RATIO = "extra_ratio"
    }
}
