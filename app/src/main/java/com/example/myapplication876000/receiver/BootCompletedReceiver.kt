package com.example.myapplication876000.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.camera.core.ExperimentalGetImage
import com.example.myapplication876000.EyeCarePrefs
import com.example.myapplication876000.service.FaceProximityMonitor

/**
 * Re-start proximity monitoring after device reboot so it stays "always on" when enabled.
 */
class BootCompletedReceiver : BroadcastReceiver() {
    @OptIn(ExperimentalGetImage::class)
    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action != Intent.ACTION_BOOT_COMPLETED) return
        if (!EyeCarePrefs.isEnabled(context)) return
        FaceProximityMonitor.start(context)
    }
}
