package com.soumit.technovision.data.worker

import android.content.Context
import android.util.Log
import androidx.work.*
import com.soumit.technovision.TechnoVisionApplication
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.concurrent.TimeUnit

class DeltaSyncWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        val app = applicationContext as? TechnoVisionApplication
        val syncManager = app?.container?.deltaSyncManager
            ?: return@withContext Result.failure()
        if (app.container.authRepository.currentUser == null) {
            Log.d(TAG, "Skipping background sync while signed out.")
            return@withContext Result.success()
        }
        val localDb = app.container.localDatabase

        Log.d(TAG, "Starting background sync check via WorkManager...")

        try {
            val now = System.currentTimeMillis()
            val forceRetry = runAttemptCount > 0

            suspend fun isCollectionStale(collection: String): Boolean {
                val lastSync = localDb.getLastSyncTime(collection)
                return lastSync <= 0L || now < lastSync || (now - lastSync) >= PERIODIC_STALE_MS
            }

            val results = mutableListOf<kotlin.Result<Int>>()
            if (isCollectionStale("schools")) results.add(syncManager.syncSchools(force = forceRetry))
            if (isCollectionStale("students")) results.add(syncManager.syncStudents(force = forceRetry))
            if (isCollectionStale("fee_payments")) results.add(syncManager.syncFees(force = forceRetry))
            if (isCollectionStale("attendance")) results.add(syncManager.syncAttendance(force = forceRetry))
            if (isCollectionStale("teacher_attendance")) results.add(syncManager.syncTeacherAttendance(force = forceRetry))
            if (isCollectionStale("enquiries")) results.add(syncManager.syncEnquiries(force = forceRetry))
            if (isCollectionStale("call_logs")) results.add(syncManager.syncCallLogs(force = forceRetry))

            if (results.any { it.isFailure }) {
                Log.w(TAG, "One or more delta sync operations failed during WorkManager run.")
                return@withContext Result.retry()
            }

            Log.d(TAG, "Background sync check completed successfully.")
            Result.success()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Error executing background sync check: ${e.localizedMessage}", e)
            Result.retry()
        }
    }

    companion object {
        private const val TAG = "DeltaSyncWorker"
        const val WORK_NAME = "technovision_delta_sync_work"
        private const val PERIODIC_INTERVAL_HOURS = 6L
        private const val PERIODIC_STALE_MS = 6L * 60L * 60L * 1000L

        fun schedulePeriodicSync(context: Context) {
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .setRequiresBatteryNotLow(true)
                .build()

            val syncRequest = PeriodicWorkRequestBuilder<DeltaSyncWorker>(
                repeatInterval = PERIODIC_INTERVAL_HOURS,
                repeatIntervalTimeUnit = TimeUnit.HOURS
            )
                .setConstraints(constraints)
                .setBackoffCriteria(
                    BackoffPolicy.EXPONENTIAL,
                    WorkRequest.MIN_BACKOFF_MILLIS,
                    TimeUnit.MILLISECONDS
                )
                .build()

            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                WORK_NAME,
                ExistingPeriodicWorkPolicy.UPDATE,
                syncRequest
            )
            Log.d(TAG, "Scheduled unique periodic WorkManager task (${PERIODIC_INTERVAL_HOURS}h interval).")
        }
    }
}
