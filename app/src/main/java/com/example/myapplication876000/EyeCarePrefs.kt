package com.example.myapplication876000

import android.content.Context
import androidx.preference.PreferenceManager

object EyeCarePrefs {
    const val KEY_ENABLED = "eye_care_enabled"
    const val KEY_INTERVAL_MINUTES = "eye_care_interval_minutes"
    const val KEY_DND_START_HOUR = "eye_care_dnd_start_hour"
    const val KEY_DND_END_HOUR = "eye_care_dnd_end_hour"

    fun isEnabled(context: Context): Boolean {
        val sp = PreferenceManager.getDefaultSharedPreferences(context)
        return sp.getBoolean(KEY_ENABLED, true)
    }

    fun intervalMinutes(context: Context): Long {
        val sp = PreferenceManager.getDefaultSharedPreferences(context)
        val v = sp.getString(KEY_INTERVAL_MINUTES, "20") ?: "20"
        return v.toLongOrNull()?.coerceIn(15L, 12 * 60L) ?: 20L
    }

    fun dndStartHour(context: Context): Int {
        val sp = PreferenceManager.getDefaultSharedPreferences(context)
        val v = sp.getString(KEY_DND_START_HOUR, "22") ?: "22"
        return v.toIntOrNull()?.coerceIn(0, 23) ?: 22
    }

    fun dndEndHour(context: Context): Int {
        val sp = PreferenceManager.getDefaultSharedPreferences(context)
        val v = sp.getString(KEY_DND_END_HOUR, "8") ?: "8"
        return v.toIntOrNull()?.coerceIn(0, 23) ?: 8
    }
}

