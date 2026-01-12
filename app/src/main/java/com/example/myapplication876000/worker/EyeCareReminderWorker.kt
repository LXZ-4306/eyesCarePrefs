package com.example.myapplication876000.worker

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.example.myapplication876000.EyeCarePrefs
import com.example.myapplication876000.notification.EyeCareNotifications
import java.time.LocalTime

class EyeCareReminderWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        if (!EyeCarePrefs.isEnabled(applicationContext)) return Result.success()

        val start = EyeCarePrefs.dndStartHour(applicationContext)
        val end = EyeCarePrefs.dndEndHour(applicationContext)
        val nowHour = LocalTime.now().hour

        if (!isInDndWindow(startHour = start, endHour = end, nowHour = nowHour)) {
            EyeCareNotifications.notifyNow(applicationContext)
        }

        return Result.success()
    }

    companion object {
        /**
         * @param startHour 0..23
         * @param endHour 0..23
         * @param nowHour 0..23
         * DND is treated as a half-open interval: [start, end)
         */
        fun isInDndWindow(startHour: Int, endHour: Int, nowHour: Int): Boolean {
            if (startHour !in 0..23 || endHour !in 0..23 || nowHour !in 0..23) return false
            if (startHour == endHour) return false

            return if (startHour < endHour) {
                nowHour in startHour until endHour
            } else {
                // crosses midnight, e.g. 22 -> 8 means [22..24) U [0..8)
                nowHour >= startHour || nowHour < endHour
            }
        }
    }
}
