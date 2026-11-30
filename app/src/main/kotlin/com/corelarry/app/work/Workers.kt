package com.corelarry.app.work

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.corelarry.data.AnalysisService
import com.corelarry.health.HealthSyncRepository
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject

/** Pulls new Health Connect data using the incremental changes token. */
@HiltWorker
class HealthSyncWorker @AssistedInject constructor(
    @Assisted context: Context,
    @Assisted params: WorkerParameters,
    private val sync: HealthSyncRepository,
) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result = try {
        sync.sync()
        Result.success() // permission / availability problems are surfaced in the UI, not retried
    } catch (e: java.io.IOException) {
        Result.retry()
    } catch (e: Exception) {
        Result.failure()
    }
}

/** Recomputes all correlations and caches them in the CorrelationResult table. */
@HiltWorker
class AnalysisWorker @AssistedInject constructor(
    @Assisted context: Context,
    @Assisted params: WorkerParameters,
    private val analysis: AnalysisService,
) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result = try {
        analysis.run()
        Result.success()
    } catch (e: Exception) {
        if (runAttemptCount < 3) Result.retry() else Result.failure()
    }
}
