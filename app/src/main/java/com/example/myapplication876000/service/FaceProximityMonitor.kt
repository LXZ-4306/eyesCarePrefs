package com.example.myapplication876000.service

import android.content.Context
import android.content.Intent
import androidx.camera.core.ExperimentalGetImage
import androidx.core.content.ContextCompat

object FaceProximityMonitor {
    @OptIn(ExperimentalGetImage::class)
    fun start(context: Context) {
        val appContext = context.applicationContext
        val intent = Intent(appContext, FaceProximityMonitorService::class.java)
        ContextCompat.startForegroundService(appContext, intent)
    }

    @OptIn(ExperimentalGetImage::class)
    fun stop(context: Context) {
        val appContext = context.applicationContext
        val intent = Intent(appContext, FaceProximityMonitorService::class.java)
        appContext.stopService(intent)
    }
}
