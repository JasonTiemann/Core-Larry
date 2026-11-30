package com.corelarry.app.work

import android.content.Context
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import java.time.Duration
import java.time.LocalDateTime
import java.time.LocalTime

object WorkScheduler {
    private const val HEALTH_PERIODIC = "health_sync_periodic"
    private const val HEALTH_NOW = "health_sync_now"
    private const val NIGHTLY = "nightly_analysis"

    fun schedule(context: Context) {
        val wm = WorkManager.getInstance(context)

        // Health Connect: every 3 hours.
        wm.enqueueUniquePeriodicWork(
            HEALTH_PERIODIC,
            ExistingPeriodicWorkPolicy.KEEP,
            PeriodicWorkRequestBuilder<HealthSyncWorker>(Duration.ofHours(3)).build(),
        )

        // Analysis: once a day, first run at about 03:00, only when the device is idle and charging.
        val now = LocalDateTime.now()
        var next = now.with(LocalTime.of(3, 0))
        if (!next.isAfter(now)) next = next.plusDays(1)
        wm.enqueueUniquePeriodicWork(
            NIGHTLY,
            ExistingPeriodicWorkPolicy.KEEP,
            PeriodicWorkRequestBuilder<AnalysisWorker>(Duration.ofDays(1))
                .setInitialDelay(Duration.between(now, next))
                .setConstraints(Constraints.Builder().setRequiresCharging(true).setRequiresDeviceIdle(true).build())
                .build(),
        )
    }

    /** Foreground sync, e.g. when the app opens (background reads need an extra permission). */
    fun syncHealthNow(context: Context) {
        WorkManager.getInstance(context).enqueueUniqueWork(
            HEALTH_NOW, ExistingWorkPolicy.REPLACE, OneTimeWorkRequestBuilder<HealthSyncWorker>().build(),
        )
    }
}
