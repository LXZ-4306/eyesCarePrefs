package com.example.myapplication876000

import android.content.Context
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.example.myapplication876000.worker.EyeCareReminderWorker
import java.util.concurrent.TimeUnit

object EyeCareReminderScheduler {
    private const val UNIQUE_WORK_NAME = "eye_care_periodic_reminder"

    // WorkManager PeriodicWorkRequest has a minimum interval of 15 minutes.
    private const val MIN_INTERVAL_MINUTES = 15L

    fun sync(context: Context) {
        val wm = WorkManager.getInstance(context)

        if (!EyeCarePrefs.isEnabled(context)) {
            wm.cancelUniqueWork(UNIQUE_WORK_NAME)
            return
        }

        val intervalMinutes = EyeCarePrefs.intervalMinutes(context).coerceAtLeast(MIN_INTERVAL_MINUTES)

        val constraints = Constraints.Builder()
            .setRequiresBatteryNotLow(true)
            .build()

        val request = PeriodicWorkRequestBuilder<EyeCareReminderWorker>(
            intervalMinutes,
            TimeUnit.MINUTES
        )
            // Give the user some time after enabling before the first reminder.
            .setInitialDelay(intervalMinutes, TimeUnit.MINUTES)
            .setConstraints(constraints)
            .build()

        wm.enqueueUniquePeriodicWork(
            UNIQUE_WORK_NAME,
            ExistingPeriodicWorkPolicy.UPDATE,
            request
        )
    }
}
