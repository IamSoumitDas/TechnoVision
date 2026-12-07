package com.soumit.technovision.data.worker

import android.content.Context
import android.util.Log
import androidx.work.*
import com.soumit.technovision.TechnoVisionApplication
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
            val flushResult = syncManager.flushOfflineSyncQueue()
            Log.d(TAG, "Flushed offline sync queue: flushed ${flushResult.getOrNull()} items")

            val isQueueFlushOnly = inputData.getBoolean(KEY_QUEUE_FLUSH_ONLY, false)
            if (!isQueueFlushOnly) {
                val lastStudentsSync = localDb.getLastSyncTime("students")
                val isStale = (System.currentTimeMillis() - lastStudentsSync) >= PERIODIC_STALE_MS
                if (lastStudentsSync == 0L || isStale) {
                    val studentsResult = syncManager.syncStudents(force = false)
                    val feesResult = syncManager.syncFees(force = false)
                    val attendanceResult = syncManager.syncAttendance(force = false)
                    val teacherAttendanceResult = syncManager.syncTeacherAttendance(force = false)
                    val enquiriesResult = syncManager.syncEnquiries(force = false)
                    val callLogsResult = syncManager.syncCallLogs(force = false)

                    val anyFailed = studentsResult.isFailure ||
                        feesResult.isFailure ||
                        attendanceResult.isFailure ||
                        teacherAttendanceResult.isFailure ||
                        enquiriesResult.isFailure ||
                        callLogsResult.isFailure

                    if (anyFailed) {
                        Log.w(TAG, "One or more delta sync operations failed during WorkManager run.")
                        return@withContext Result.retry()
                    }
                }
            }

            if (flushResult.isFailure) {
                Result.retry()
            } else {
                Log.d(TAG, "Background sync check completed successfully.")
                Result.success()
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error executing background sync check: ${e.localizedMessage}", e)
            Result.retry()
        }
    }

    companion object {
        private const val TAG = "DeltaSyncWorker"
        const val WORK_NAME = "technovision_delta_sync_work"
        private const val KEY_QUEUE_FLUSH_ONLY = "queue_flush_only"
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

        fun enqueueOneTimeSync(context: Context) {
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()

            val oneTimeRequest = OneTimeWorkRequestBuilder<DeltaSyncWorker>()
                .setConstraints(constraints)
                .setInputData(workDataOf(KEY_QUEUE_FLUSH_ONLY to true))
                .build()

            WorkManager.getInstance(context).enqueue(oneTimeRequest)
            Log.d(TAG, "Enqueued immediate one-time offline queue flush.")
        }
    }
}
