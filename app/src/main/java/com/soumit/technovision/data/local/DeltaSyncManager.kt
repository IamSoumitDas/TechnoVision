package com.soumit.technovision.data.local

import android.util.Log
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentChange
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.Query
import com.soumit.technovision.data.local.room.CallLogEntity
import com.soumit.technovision.data.local.room.EnquiryEntity
import com.soumit.technovision.data.model.AttendanceRecordModel
import com.soumit.technovision.data.model.FeePaymentModel
import com.soumit.technovision.data.model.StudentModel
import com.soumit.technovision.data.model.TeacherAttendanceRequestModel
import com.soumit.technovision.util.getSafeLong
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import java.util.concurrent.ConcurrentHashMap

class DeltaSyncManager(
    private val localDb: LocalDatabase,
    private val firestore: FirebaseFirestore = FirebaseFirestore.getInstance()
) {

    companion object {
        private const val TAG = "DeltaSyncManager"
        private const val SYNC_THROTTLE_MS = 30_000L // 30-second cooldown per collection
        private const val CALL_LOGS_INITIAL_LIMIT = 200L
    }

    private val lastSyncAttempt = ConcurrentHashMap<String, Long>()
    private val collectionMutexes = ConcurrentHashMap<String, Mutex>()
    private val activeListeners = mutableListOf<ListenerRegistration>()
    private val listenerLock = Any()
    private var liveSyncScope: CoroutineScope? = null
    private val flushMutex = Mutex()

    private fun mutexFor(collection: String): Mutex =
        collectionMutexes.getOrPut(collection) { Mutex() }

    private fun isNewerTimestamp(candidate: Timestamp, baseline: Timestamp?): Boolean {
        if (baseline == null) return true
        return candidate.seconds > baseline.seconds ||
            (candidate.seconds == baseline.seconds && candidate.nanoseconds > baseline.nanoseconds)
    }

    private fun maxTimestamp(a: Timestamp?, b: Timestamp?): Timestamp? {
        if (a == null) return b
        if (b == null) return a
        return if (isNewerTimestamp(a, b)) a else b
    }

    suspend fun syncStudents(force: Boolean = false): Result<Int> = mutexFor("students").withLock {
        val now = System.currentTimeMillis()
        val lastAttempt = lastSyncAttempt["students"] ?: 0L
        if (!force && now - lastAttempt < SYNC_THROTTLE_MS) {
            return@withLock Result.success(0)
        }
        lastSyncAttempt["students"] = now

        return@withLock try {
            val lastCursor = localDb.getLastSyncCursor("students")
            val query = if (lastCursor != null) {
                firestore.collection("students")
                    .whereGreaterThan("updatedAt", lastCursor)
            } else {
                firestore.collection("students")
            }

            val snapshot = query.get().await()
            val syncWallTime = System.currentTimeMillis()
            if (snapshot.isEmpty) {
                if (lastCursor == null) localDb.setLastSyncCursor("students", Timestamp(0, 0))
                localDb.setLastSyncTime("students", syncWallTime)
                return@withLock Result.success(0)
            }

            var count = 0
            var maxServerCursor: Timestamp? = lastCursor
            val batchUpserts = mutableListOf<Pair<StudentModel, Long>>()

            for (doc in snapshot.documents) {
                val estimatedTs = doc.getTimestamp("updatedAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                val updatedAtMs = estimatedTs?.toDate()?.time ?: syncWallTime
                if (!doc.metadata.hasPendingWrites()) {
                    maxServerCursor = maxTimestamp(maxServerCursor, doc.getTimestamp("updatedAt"))
                }

                if (doc.getBoolean("isDeleted") == true) {
                    localDb.markStudentDeleted(doc.id, updatedAtMs)
                } else {
                    batchUpserts.add(Pair(parseStudent(doc), updatedAtMs))
                }
                count++
            }

            if (batchUpserts.isNotEmpty()) {
                localDb.upsertStudentsBatch(batchUpserts, forceTotalPaid = true)
            }

            if (maxServerCursor != null && isNewerTimestamp(maxServerCursor, lastCursor)) {
                localDb.setLastSyncCursor("students", maxServerCursor)
            }
            localDb.setLastSyncTime("students", syncWallTime)
            Log.d(TAG, "Synced $count student updates")
            Result.success(count)
        } catch (e: Exception) {
            Log.w(TAG, "Failed to sync students: ${e.localizedMessage}")
            Result.failure(e)
        }
    }

    suspend fun syncFees(force: Boolean = false): Result<Int> = mutexFor("fee_payments").withLock {
        val now = System.currentTimeMillis()
        val lastAttempt = lastSyncAttempt["fee_payments"] ?: 0L
        if (!force && now - lastAttempt < SYNC_THROTTLE_MS) {
            return@withLock Result.success(0)
        }
        lastSyncAttempt["fee_payments"] = now

        return@withLock try {
            val lastCursor = localDb.getLastSyncCursor("fee_payments")
            val query = if (lastCursor != null) {
                firestore.collection("fee_payments")
                    .whereGreaterThan("updatedAt", lastCursor)
            } else {
                firestore.collection("fee_payments")
            }

            val snapshot = query.get().await()
            val syncWallTime = System.currentTimeMillis()
            if (snapshot.isEmpty) {
                if (lastCursor == null) localDb.setLastSyncCursor("fee_payments", Timestamp(0, 0))
                localDb.setLastSyncTime("fee_payments", syncWallTime)
                return@withLock Result.success(0)
            }

            var count = 0
            var maxServerCursor: Timestamp? = lastCursor
            val batchUpserts = mutableListOf<Pair<FeePaymentModel, Long>>()

            for (doc in snapshot.documents) {
                val estimatedTs = doc.getTimestamp("updatedAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                val updatedAtMs = estimatedTs?.toDate()?.time ?: syncWallTime
                if (!doc.metadata.hasPendingWrites()) {
                    maxServerCursor = maxTimestamp(maxServerCursor, doc.getTimestamp("updatedAt"))
                }

                if (doc.getBoolean("isDeleted") == true) {
                    localDb.markFeePaymentDeleted(doc.id, updatedAtMs)
                } else {
                    batchUpserts.add(Pair(parseFeePayment(doc), updatedAtMs))
                }
                count++
            }

            if (batchUpserts.isNotEmpty()) {
                localDb.upsertFeePaymentsBatch(batchUpserts)
            }

            if (maxServerCursor != null && isNewerTimestamp(maxServerCursor, lastCursor)) {
                localDb.setLastSyncCursor("fee_payments", maxServerCursor)
            }
            localDb.setLastSyncTime("fee_payments", syncWallTime)
            Log.d(TAG, "Synced $count fee updates")
            Result.success(count)
        } catch (e: Exception) {
            Log.w(TAG, "Failed to sync fees: ${e.localizedMessage}")
            Result.failure(e)
        }
    }

    suspend fun syncAttendance(force: Boolean = false): Result<Int> = mutexFor("attendance").withLock {
        val now = System.currentTimeMillis()
        val lastAttempt = lastSyncAttempt["attendance"] ?: 0L
        if (!force && now - lastAttempt < SYNC_THROTTLE_MS) {
            return@withLock Result.success(0)
        }
        lastSyncAttempt["attendance"] = now

        return@withLock try {
            val lastCursor = localDb.getLastSyncCursor("attendance")
            val query = if (lastCursor != null) {
                firestore.collection("attendance")
                    .whereGreaterThan("updatedAt", lastCursor)
            } else {
                firestore.collection("attendance")
            }

            val snapshot = query.get().await()
            val syncWallTime = System.currentTimeMillis()
            if (snapshot.isEmpty) {
                if (lastCursor == null) localDb.setLastSyncCursor("attendance", Timestamp(0, 0))
                localDb.setLastSyncTime("attendance", syncWallTime)
                return@withLock Result.success(0)
            }

            var count = 0
            var maxServerCursor: Timestamp? = lastCursor
            val batchUpserts = mutableListOf<Pair<AttendanceRecordModel, Long>>()

            for (doc in snapshot.documents) {
                val estimatedTs = doc.getTimestamp("updatedAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                val updatedAtMs = estimatedTs?.toDate()?.time ?: syncWallTime
                if (!doc.metadata.hasPendingWrites()) {
                    maxServerCursor = maxTimestamp(maxServerCursor, doc.getTimestamp("updatedAt"))
                }

                if (doc.getBoolean("isDeleted") == true) {
                    localDb.markAttendanceDeleted(doc.id, updatedAtMs)
                } else {
                    batchUpserts.add(Pair(parseAttendance(doc), updatedAtMs))
                }
                count++
            }

            if (batchUpserts.isNotEmpty()) {
                localDb.upsertAttendanceBatch(batchUpserts)
            }

            if (maxServerCursor != null && isNewerTimestamp(maxServerCursor, lastCursor)) {
                localDb.setLastSyncCursor("attendance", maxServerCursor)
            }
            localDb.setLastSyncTime("attendance", syncWallTime)
            Log.d(TAG, "Synced $count attendance updates")
            Result.success(count)
        } catch (e: Exception) {
            Log.w(TAG, "Failed to sync attendance: ${e.localizedMessage}")
            Result.failure(e)
        }
    }

    suspend fun syncTeacherAttendance(force: Boolean = false): Result<Int> = mutexFor("teacher_attendance").withLock {
        val now = System.currentTimeMillis()
        val lastAttempt = lastSyncAttempt["teacher_attendance"] ?: 0L
        if (!force && now - lastAttempt < SYNC_THROTTLE_MS) {
            return@withLock Result.success(0)
        }
        lastSyncAttempt["teacher_attendance"] = now

        return@withLock try {
            val lastCursor = localDb.getLastSyncCursor("teacher_attendance")
            val query = if (lastCursor != null) {
                firestore.collection("teacher_attendance")
                    .whereGreaterThan("updatedAt", lastCursor)
            } else {
                firestore.collection("teacher_attendance")
            }

            val snapshot = query.get().await()
            val syncWallTime = System.currentTimeMillis()
            if (snapshot.isEmpty) {
                if (lastCursor == null) localDb.setLastSyncCursor("teacher_attendance", Timestamp(0, 0))
                localDb.setLastSyncTime("teacher_attendance", syncWallTime)
                return@withLock Result.success(0)
            }

            var count = 0
            var maxServerCursor: Timestamp? = lastCursor
            val batchUpserts = mutableListOf<Pair<TeacherAttendanceRequestModel, Long>>()

            for (doc in snapshot.documents) {
                val estimatedTs = doc.getTimestamp("updatedAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                val updatedAtMs = estimatedTs?.toDate()?.time ?: syncWallTime
                if (!doc.metadata.hasPendingWrites()) {
                    maxServerCursor = maxTimestamp(maxServerCursor, doc.getTimestamp("updatedAt"))
                }

                if (doc.getBoolean("isDeleted") == true) {
                    localDb.markTeacherAttendanceDeleted(doc.id, updatedAtMs)
                } else {
                    batchUpserts.add(Pair(parseTeacherAttendance(doc), updatedAtMs))
                }
                count++
            }

            if (batchUpserts.isNotEmpty()) {
                localDb.upsertTeacherAttendanceBatch(batchUpserts)
            }

            if (maxServerCursor != null && isNewerTimestamp(maxServerCursor, lastCursor)) {
                localDb.setLastSyncCursor("teacher_attendance", maxServerCursor)
            }
            localDb.setLastSyncTime("teacher_attendance", syncWallTime)
            Log.d(TAG, "Synced $count teacher attendance updates")
            Result.success(count)
        } catch (e: Exception) {
            Log.w(TAG, "Failed to sync teacher attendance: ${e.localizedMessage}")
            Result.failure(e)
        }
    }

    suspend fun syncEnquiries(force: Boolean = false): Result<Int> = mutexFor("enquiries").withLock {
        val now = System.currentTimeMillis()
        val lastAttempt = lastSyncAttempt["enquiries"] ?: 0L
        if (!force && now - lastAttempt < SYNC_THROTTLE_MS) {
            return@withLock Result.success(0)
        }
        lastSyncAttempt["enquiries"] = now

        return@withLock try {
            val lastCursor = localDb.getLastSyncCursor("enquiries")
            val query = if (lastCursor != null) {
                firestore.collection("enquiries")
                    .whereGreaterThan("updatedAt", lastCursor)
            } else {
                firestore.collection("enquiries")
            }

            val snapshot = query.get().await()
            val syncWallTime = System.currentTimeMillis()
            if (snapshot.isEmpty) {
                if (lastCursor == null) localDb.setLastSyncCursor("enquiries", Timestamp(0, 0))
                localDb.setLastSyncTime("enquiries", syncWallTime)
                return@withLock Result.success(0)
            }

            var count = 0
            var maxServerCursor: Timestamp? = lastCursor
            val entities = mutableListOf<EnquiryEntity>()
            val enquiryDao = localDb.roomDatabase.enquiryDao()

            for (doc in snapshot.documents) {
                val estimatedTs = doc.getTimestamp("updatedAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                val updatedAtMs = estimatedTs?.toDate()?.time ?: syncWallTime
                if (!doc.metadata.hasPendingWrites()) {
                    maxServerCursor = maxTimestamp(maxServerCursor, doc.getTimestamp("updatedAt"))
                }

                if (doc.getBoolean("isDeleted") == true) {
                    enquiryDao.markDeleted(doc.id, updatedAtMs)
                } else {
                    parseEnquiryEntity(doc)?.let { entities.add(it) }
                }
                count++
            }

            if (entities.isNotEmpty()) {
                entities.chunked(100).forEach { enquiryDao.upsertAll(it) }
            }

            if (maxServerCursor != null && isNewerTimestamp(maxServerCursor, lastCursor)) {
                localDb.setLastSyncCursor("enquiries", maxServerCursor)
            }
            localDb.setLastSyncTime("enquiries", syncWallTime)
            Log.d(TAG, "Synced $count enquiry updates")
            Result.success(count)
        } catch (e: Exception) {
            Log.w(TAG, "Failed to sync enquiries: ${e.localizedMessage}")
            Result.failure(e)
        }
    }

    suspend fun syncCallLogs(force: Boolean = false): Result<Int> = mutexFor("call_logs").withLock {
        val now = System.currentTimeMillis()
        val lastAttempt = lastSyncAttempt["call_logs"] ?: 0L
        if (!force && now - lastAttempt < SYNC_THROTTLE_MS) {
            return@withLock Result.success(0)
        }
        lastSyncAttempt["call_logs"] = now

        return@withLock try {
            val lastCursor = localDb.getLastSyncCursor("call_logs")
            val query = if (lastCursor != null) {
                firestore.collection("call_logs")
                    .whereGreaterThan("updatedAt", lastCursor)
            } else {
                firestore.collection("call_logs")
                    .orderBy("timestamp", Query.Direction.DESCENDING)
                    .limit(CALL_LOGS_INITIAL_LIMIT)
            }

            val snapshot = query.get().await()
            val syncWallTime = System.currentTimeMillis()
            if (snapshot.isEmpty) {
                if (lastCursor == null) localDb.setLastSyncCursor("call_logs", Timestamp(0, 0))
                localDb.setLastSyncTime("call_logs", syncWallTime)
                return@withLock Result.success(0)
            }

            var count = 0
            var maxServerCursor: Timestamp? = lastCursor
            val entities = mutableListOf<CallLogEntity>()
            val callLogDao = localDb.roomDatabase.callLogDao()

            for (doc in snapshot.documents) {
                if (!doc.metadata.hasPendingWrites()) {
                    val docCursor = doc.getTimestamp("updatedAt") ?: doc.getTimestamp("timestamp")
                    maxServerCursor = maxTimestamp(maxServerCursor, docCursor)
                }

                if (doc.getBoolean("isDeleted") == true) {
                    callLogDao.markDeleted(doc.id)
                } else {
                    entities.add(parseCallLogEntity(doc))
                }
                count++
            }

            if (entities.isNotEmpty()) {
                entities.chunked(100).forEach { callLogDao.upsertAll(it) }
            }

            if (maxServerCursor != null && isNewerTimestamp(maxServerCursor, lastCursor)) {
                localDb.setLastSyncCursor("call_logs", maxServerCursor)
            }
            localDb.setLastSyncTime("call_logs", syncWallTime)
            Log.d(TAG, "Synced $count call log updates")
            Result.success(count)
        } catch (e: Exception) {
            Log.w(TAG, "Failed to sync call logs: ${e.localizedMessage}")
            Result.failure(e)
        }
    }

    /**
     * Retained as a no-op for API compatibility.
     * Cloud documents now carry `expireAt` / `purgeAt` fields managed by Firestore TTL policies.
     */
    @Suppress("unused")
    fun purgeExpiredRecords(): Result<Int> = Result.success(0)

    suspend fun syncAll(force: Boolean = false): Result<Unit> = coroutineScope {
        val jobs = listOf(
            async { syncStudents(force) },
            async { syncFees(force) },
            async { syncAttendance(force) },
            async { syncTeacherAttendance(force) },
            async { syncEnquiries(force) },
            async { syncCallLogs(force) }
        )
        jobs.forEach { it.await() }
        Result.success(Unit)
    }

    fun startLiveDeltaSync(scope: CoroutineScope = CoroutineScope(Dispatchers.IO + SupervisorJob())) {
        synchronized(listenerLock) {
            if (activeListeners.isNotEmpty()) {
                Log.d(TAG, "Live delta sync is already running.")
                return
            }
            liveSyncScope = scope
        }

        scope.launch {
            try {
                flushOfflineSyncQueue()
                syncAll(force = false)
            } catch (e: Exception) {
                Log.w(TAG, "Initial delta catch-up failed: ${e.localizedMessage}")
            }

            val zeroTs = Timestamp(0, 0)
            val studentsStart = localDb.getLastSyncCursor("students") ?: zeroTs
            val feesStart = localDb.getLastSyncCursor("fee_payments") ?: zeroTs
            val attendanceStart = localDb.getLastSyncCursor("attendance") ?: zeroTs
            val teacherAttendanceStart = localDb.getLastSyncCursor("teacher_attendance") ?: zeroTs
            val enquiriesStart = localDb.getLastSyncCursor("enquiries") ?: zeroTs
            val callLogsStart = localDb.getLastSyncCursor("call_logs") ?: zeroTs

            synchronized(listenerLock) {
                if (liveSyncScope == null) return@launch

                for (l in activeListeners) {
                    try { l.remove() } catch (_: Exception) {}
                }
                activeListeners.clear()

                // Students live listener (only incremental documentChanges)
                val studentsReg = firestore.collection("students")
                    .whereGreaterThan("updatedAt", studentsStart)
                    .addSnapshotListener { snapshot, error ->
                        if (error != null) {
                            Log.w(TAG, "Live students stream error: ${error.localizedMessage}")
                            return@addSnapshotListener
                        }
                        if (snapshot == null || snapshot.documentChanges.isEmpty()) return@addSnapshotListener
                        scope.launch {
                            try {
                                val wallNow = System.currentTimeMillis()
                                var maxServerCursor: Timestamp? = null
                                val batchUpserts = mutableListOf<Pair<StudentModel, Long>>()
                                for (change in snapshot.documentChanges) {
                                    val doc = change.document
                                    val estimatedTs = doc.getTimestamp("updatedAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                                    val updatedAtMs = estimatedTs?.toDate()?.time ?: wallNow
                                    if (!doc.metadata.hasPendingWrites()) {
                                        maxServerCursor = maxTimestamp(maxServerCursor, doc.getTimestamp("updatedAt"))
                                    }
                                    if (change.type == DocumentChange.Type.REMOVED || doc.getBoolean("isDeleted") == true) {
                                        localDb.markStudentDeleted(doc.id, updatedAtMs)
                                    } else {
                                        batchUpserts.add(Pair(parseStudent(doc), updatedAtMs))
                                    }
                                }
                                if (batchUpserts.isNotEmpty()) {
                                    localDb.upsertStudentsBatch(batchUpserts, forceTotalPaid = true)
                                }
                                if (maxServerCursor != null) {
                                    val current = localDb.getLastSyncCursor("students")
                                    if (isNewerTimestamp(maxServerCursor, current)) {
                                        localDb.setLastSyncCursor("students", maxServerCursor)
                                    }
                                }
                                localDb.setLastSyncTime("students", wallNow)
                            } catch (e: Exception) {
                                Log.w(TAG, "Failed processing live student updates: ${e.localizedMessage}")
                            }
                        }
                    }

                // Fee payments live listener
                val feesReg = firestore.collection("fee_payments")
                    .whereGreaterThan("updatedAt", feesStart)
                    .addSnapshotListener { snapshot, error ->
                        if (error != null) {
                            Log.w(TAG, "Live fee stream error: ${error.localizedMessage}")
                            return@addSnapshotListener
                        }
                        if (snapshot == null || snapshot.documentChanges.isEmpty()) return@addSnapshotListener
                        scope.launch {
                            try {
                                val wallNow = System.currentTimeMillis()
                                var maxServerCursor: Timestamp? = null
                                val batchUpserts = mutableListOf<Pair<FeePaymentModel, Long>>()
                                for (change in snapshot.documentChanges) {
                                    val doc = change.document
                                    val estimatedTs = doc.getTimestamp("updatedAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                                    val updatedAtMs = estimatedTs?.toDate()?.time ?: wallNow
                                    if (!doc.metadata.hasPendingWrites()) {
                                        maxServerCursor = maxTimestamp(maxServerCursor, doc.getTimestamp("updatedAt"))
                                    }
                                    if (change.type == DocumentChange.Type.REMOVED || doc.getBoolean("isDeleted") == true) {
                                        localDb.markFeePaymentDeleted(doc.id, updatedAtMs)
                                    } else {
                                        batchUpserts.add(Pair(parseFeePayment(doc), updatedAtMs))
                                    }
                                }
                                if (batchUpserts.isNotEmpty()) {
                                    localDb.upsertFeePaymentsBatch(batchUpserts)
                                }
                                if (maxServerCursor != null) {
                                    val current = localDb.getLastSyncCursor("fee_payments")
                                    if (isNewerTimestamp(maxServerCursor, current)) {
                                        localDb.setLastSyncCursor("fee_payments", maxServerCursor)
                                    }
                                }
                                localDb.setLastSyncTime("fee_payments", wallNow)
                            } catch (e: Exception) {
                                Log.w(TAG, "Failed processing live fee updates: ${e.localizedMessage}")
                            }
                        }
                    }

                // Attendance live listener
                val attendanceReg = firestore.collection("attendance")
                    .whereGreaterThan("updatedAt", attendanceStart)
                    .addSnapshotListener { snapshot, error ->
                        if (error != null) {
                            Log.w(TAG, "Live attendance stream error: ${error.localizedMessage}")
                            return@addSnapshotListener
                        }
                        if (snapshot == null || snapshot.documentChanges.isEmpty()) return@addSnapshotListener
                        scope.launch {
                            try {
                                val wallNow = System.currentTimeMillis()
                                var maxServerCursor: Timestamp? = null
                                val batchUpserts = mutableListOf<Pair<AttendanceRecordModel, Long>>()
                                for (change in snapshot.documentChanges) {
                                    val doc = change.document
                                    val estimatedTs = doc.getTimestamp("updatedAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                                    val updatedAtMs = estimatedTs?.toDate()?.time ?: wallNow
                                    if (!doc.metadata.hasPendingWrites()) {
                                        maxServerCursor = maxTimestamp(maxServerCursor, doc.getTimestamp("updatedAt"))
                                    }
                                    if (change.type == DocumentChange.Type.REMOVED || doc.getBoolean("isDeleted") == true) {
                                        localDb.markAttendanceDeleted(doc.id, updatedAtMs)
                                    } else {
                                        batchUpserts.add(Pair(parseAttendance(doc), updatedAtMs))
                                    }
                                }
                                if (batchUpserts.isNotEmpty()) {
                                    localDb.upsertAttendanceBatch(batchUpserts)
                                }
                                if (maxServerCursor != null) {
                                    val current = localDb.getLastSyncCursor("attendance")
                                    if (isNewerTimestamp(maxServerCursor, current)) {
                                        localDb.setLastSyncCursor("attendance", maxServerCursor)
                                    }
                                }
                                localDb.setLastSyncTime("attendance", wallNow)
                            } catch (e: Exception) {
                                Log.w(TAG, "Failed processing live attendance updates: ${e.localizedMessage}")
                            }
                        }
                    }

                // Teacher attendance live listener
                val teacherAttendanceReg = firestore.collection("teacher_attendance")
                    .whereGreaterThan("updatedAt", teacherAttendanceStart)
                    .addSnapshotListener { snapshot, error ->
                        if (error != null) {
                            Log.w(TAG, "Live teacher attendance stream error: ${error.localizedMessage}")
                            return@addSnapshotListener
                        }
                        if (snapshot == null || snapshot.documentChanges.isEmpty()) return@addSnapshotListener
                        scope.launch {
                            try {
                                val wallNow = System.currentTimeMillis()
                                var maxServerCursor: Timestamp? = null
                                val batchUpserts = mutableListOf<Pair<TeacherAttendanceRequestModel, Long>>()
                                for (change in snapshot.documentChanges) {
                                    val doc = change.document
                                    val estimatedTs = doc.getTimestamp("updatedAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                                    val updatedAtMs = estimatedTs?.toDate()?.time ?: wallNow
                                    if (!doc.metadata.hasPendingWrites()) {
                                        maxServerCursor = maxTimestamp(maxServerCursor, doc.getTimestamp("updatedAt"))
                                    }
                                    if (change.type == DocumentChange.Type.REMOVED || doc.getBoolean("isDeleted") == true) {
                                        localDb.markTeacherAttendanceDeleted(doc.id, updatedAtMs)
                                    } else {
                                        batchUpserts.add(Pair(parseTeacherAttendance(doc), updatedAtMs))
                                    }
                                }
                                if (batchUpserts.isNotEmpty()) {
                                    localDb.upsertTeacherAttendanceBatch(batchUpserts)
                                }
                                if (maxServerCursor != null) {
                                    val current = localDb.getLastSyncCursor("teacher_attendance")
                                    if (isNewerTimestamp(maxServerCursor, current)) {
                                        localDb.setLastSyncCursor("teacher_attendance", maxServerCursor)
                                    }
                                }
                                localDb.setLastSyncTime("teacher_attendance", wallNow)
                            } catch (e: Exception) {
                                Log.w(TAG, "Failed processing live teacher attendance updates: ${e.localizedMessage}")
                            }
                        }
                    }

                // Enquiries live delta listener
                val enquiriesReg = firestore.collection("enquiries")
                    .whereGreaterThan("updatedAt", enquiriesStart)
                    .addSnapshotListener { snapshot, error ->
                        if (error != null) {
                            Log.w(TAG, "Live enquiries stream error: ${error.localizedMessage}")
                            return@addSnapshotListener
                        }
                        if (snapshot == null || snapshot.documentChanges.isEmpty()) return@addSnapshotListener
                        scope.launch {
                            try {
                                val wallNow = System.currentTimeMillis()
                                var maxServerCursor: Timestamp? = null
                                val entities = mutableListOf<EnquiryEntity>()
                                val enquiryDao = localDb.roomDatabase.enquiryDao()
                                for (change in snapshot.documentChanges) {
                                    val doc = change.document
                                    val estimatedTs = doc.getTimestamp("updatedAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                                    val updatedAtMs = estimatedTs?.toDate()?.time ?: wallNow
                                    if (!doc.metadata.hasPendingWrites()) {
                                        maxServerCursor = maxTimestamp(maxServerCursor, doc.getTimestamp("updatedAt"))
                                    }
                                    if (change.type == DocumentChange.Type.REMOVED || doc.getBoolean("isDeleted") == true) {
                                        enquiryDao.markDeleted(doc.id, updatedAtMs)
                                    } else {
                                        parseEnquiryEntity(doc)?.let { entities.add(it) }
                                    }
                                }
                                if (entities.isNotEmpty()) {
                                    entities.chunked(100).forEach { enquiryDao.upsertAll(it) }
                                }
                                if (maxServerCursor != null) {
                                    val current = localDb.getLastSyncCursor("enquiries")
                                    if (isNewerTimestamp(maxServerCursor, current)) {
                                        localDb.setLastSyncCursor("enquiries", maxServerCursor)
                                    }
                                }
                                localDb.setLastSyncTime("enquiries", wallNow)
                            } catch (e: Exception) {
                                Log.w(TAG, "Failed processing live enquiry updates: ${e.localizedMessage}")
                            }
                        }
                    }

                // Call logs live delta listener (bounded when starting from epoch 0)
                val isBoundedCallLogs = callLogsStart == zeroTs
                val callLogsQuery = if (isBoundedCallLogs) {
                    firestore.collection("call_logs")
                        .orderBy("timestamp", Query.Direction.DESCENDING)
                        .limit(CALL_LOGS_INITIAL_LIMIT)
                } else {
                    firestore.collection("call_logs")
                        .whereGreaterThan("updatedAt", callLogsStart)
                }
                val callLogsReg = callLogsQuery
                    .addSnapshotListener { snapshot, error ->
                        if (error != null) {
                            Log.w(TAG, "Live call logs stream error: ${error.localizedMessage}")
                            return@addSnapshotListener
                        }
                        if (snapshot == null || snapshot.documentChanges.isEmpty()) return@addSnapshotListener
                        scope.launch {
                            try {
                                val wallNow = System.currentTimeMillis()
                                var maxServerCursor: Timestamp? = null
                                val entities = mutableListOf<CallLogEntity>()
                                val callLogDao = localDb.roomDatabase.callLogDao()
                                for (change in snapshot.documentChanges) {
                                    val doc = change.document
                                    if (!doc.metadata.hasPendingWrites()) {
                                        maxServerCursor = maxTimestamp(maxServerCursor, doc.getTimestamp("timestamp"))
                                    }
                                    val isExplicitDelete = doc.getBoolean("isDeleted") == true
                                    val isWindowEviction = isBoundedCallLogs && change.type == DocumentChange.Type.REMOVED && !isExplicitDelete
                                    if (isExplicitDelete || (!isWindowEviction && change.type == DocumentChange.Type.REMOVED)) {
                                        callLogDao.markDeleted(doc.id)
                                    } else if (!isWindowEviction) {
                                        entities.add(parseCallLogEntity(doc))
                                    }
                                }
                                if (entities.isNotEmpty()) {
                                    entities.chunked(100).forEach { callLogDao.upsertAll(it) }
                                }
                                if (maxServerCursor != null) {
                                    val current = localDb.getLastSyncCursor("call_logs")
                                    if (isNewerTimestamp(maxServerCursor, current)) {
                                        localDb.setLastSyncCursor("call_logs", maxServerCursor)
                                    }
                                }
                                localDb.setLastSyncTime("call_logs", wallNow)
                            } catch (e: Exception) {
                                Log.w(TAG, "Failed processing live call log updates: ${e.localizedMessage}")
                            }
                        }
                    }

                activeListeners.add(studentsReg)
                activeListeners.add(feesReg)
                activeListeners.add(attendanceReg)
                activeListeners.add(teacherAttendanceReg)
                activeListeners.add(enquiriesReg)
                activeListeners.add(callLogsReg)
            }
            Log.d(TAG, "Started live delta sync listeners after catch-up.")
        }
    }

    suspend fun flushOfflineSyncQueue(): Result<Int> = withContext(Dispatchers.IO) {
        if (!flushMutex.tryLock()) {
            Log.d(TAG, "flushOfflineSyncQueue already running, skipping concurrent trigger.")
            return@withContext Result.success(0)
        }
        try {
            val pending = localDb.getPendingSyncItems()
            if (pending.isEmpty()) return@withContext Result.success(0)

            var flushedCount = 0
            for (item in pending) {
                if (item.entityType == "TEACHER_ATTENDANCE") {
                    val req = localDb.teacherAttendanceFromJsonPublic(item.payloadJson)
                    if (req != null) {
                        try {
                            localDb.syncQueueDao.updateStatus(item.id, "PROCESSING")
                            val nowMs = System.currentTimeMillis()
                            val serverNow = FieldValue.serverTimestamp()
                            val data = hashMapOf(
                                "teacherId" to req.teacherId,
                                "teacherName" to req.teacherName,
                                "date" to req.date,
                                "timeSlot" to req.timeSlot,
                                "status" to req.status.replace(" (Offline)", ""),
                                "timestamp" to (req.timestamp ?: serverNow),
                                "updatedAt" to serverNow,
                                "isDeleted" to false
                            )
                            val docRef = if (req.id.isNotBlank()) {
                                firestore.collection("teacher_attendance").document(req.id)
                            } else {
                                firestore.collection("teacher_attendance").document()
                            }

                            withTimeout(7000L) {
                                docRef.set(data).await()
                            }

                            val updatedReq = req.copy(
                                id = docRef.id,
                                status = req.status.replace(" (Offline)", ""),
                                timestamp = req.timestamp ?: Timestamp(java.util.Date(nowMs))
                            )
                            if (req.id != docRef.id) {
                                localDb.deleteTeacherAttendancePermanently(req.id)
                            }
                            localDb.upsertTeacherAttendance(updatedReq, nowMs)
                            localDb.removeSyncItem(item.id)
                            flushedCount++
                        } catch (e: kotlinx.coroutines.TimeoutCancellationException) {
                            Log.w(TAG, "Timed out syncing item ${item.id}: ${e.localizedMessage}")
                            localDb.syncQueueDao.updateStatus(item.id, "PENDING")
                        } catch (e: kotlinx.coroutines.CancellationException) {
                            localDb.syncQueueDao.updateStatus(item.id, "PENDING")
                            throw e
                        } catch (e: Exception) {
                            Log.w(TAG, "Failed syncing item ${item.id}: ${e.localizedMessage}")
                            localDb.syncQueueDao.updateStatus(item.id, "PENDING")
                        }
                    } else {
                        localDb.removeSyncItem(item.id)
                    }
                }
            }
            Result.success(flushedCount)
        } catch (e: Exception) {
            Result.failure(e)
        } finally {
            flushMutex.unlock()
        }
    }

    fun stopLiveDeltaSync() {
        synchronized(listenerLock) {
            for (listener in activeListeners) {
                try {
                    listener.remove()
                } catch (e: Exception) {
                    Log.w(TAG, "Error removing listener: ${e.localizedMessage}")
                }
            }
            activeListeners.clear()
            liveSyncScope = null
        }
        Log.d(TAG, "Stopped live delta sync listeners.")
    }

    // --- Document Parsers ---

    private fun parseStudent(doc: DocumentSnapshot): StudentModel {
        val rawSched = doc.get("weeklySchedule") as? Map<*, *> ?: emptyMap<String, String>()
        val schedMap = mutableMapOf<String, String>()
        for ((k, v) in rawSched) {
            if (k is String && v is String) {
                schedMap[k] = v
            }
        }
        return StudentModel(
            id = doc.id,
            fullName = doc.getString("fullName") ?: "",
            studentClass = doc.getString("studentClass") ?: "",
            school = doc.getString("school") ?: "",
            dob = doc.getString("dob") ?: "",
            gender = doc.getString("gender") ?: "",
            admissionDate = doc.getString("admissionDate") ?: "",
            fatherName = doc.getString("fatherName") ?: "",
            motherName = doc.getString("motherName") ?: "",
            monthlyInstallment = doc.getSafeLong("monthlyInstallment", 500L),
            phone = doc.getString("phone") ?: "",
            altPhone = doc.getString("altPhone") ?: "",
            email = doc.getString("email") ?: "",
            batchTimeSlot = doc.getString("batchTimeSlot") ?: "",
            weeklySchedule = schedMap,
            totalPaid = doc.getSafeLong("totalPaid", 0L)
        )
    }

    private fun parseFeePayment(doc: DocumentSnapshot): FeePaymentModel {
        return FeePaymentModel(
            id = doc.id,
            studentId = doc.getString("studentId") ?: "",
            studentName = doc.getString("studentName") ?: "",
            amountPaid = doc.getSafeLong("amountPaid", 0L),
            paymentMethod = doc.getString("paymentMethod") ?: "",
            remarks = doc.getString("remarks") ?: "",
            receivedBy = doc.getString("receivedBy") ?: "",
            timestamp = doc.getTimestamp("timestamp")
        )
    }

    private fun parseAttendance(doc: DocumentSnapshot): AttendanceRecordModel {
        val submittedBy = doc.getString("submittedBy")
            ?: doc.getString("submittedByName")
            ?: doc.getString("teacherName")
            ?: doc.getString("facultyName")
            ?: doc.getString("staffName")
            ?: doc.getString("userName")
            ?: doc.getString("recordedBy")
            ?: doc.getString("createdBy")
            ?: doc.getString("takenBy")?.takeIf { !it.contains("@") }
            ?: ""
        val submittedByEmail = doc.getString("submittedByEmail")
            ?: doc.getString("facultyEmail")
            ?: doc.getString("teacherEmail")
            ?: doc.getString("email")
            ?: doc.getString("userEmail")
            ?: doc.getString("takenBy")?.takeIf { it.contains("@") }
            ?: ""
        val submittedByUid = doc.getString("submittedByUid")
            ?: doc.getString("teacherId")
            ?: doc.getString("facultyId")
            ?: doc.getString("userId")
            ?: doc.getString("uid")
            ?: doc.getString("staffId")
            ?: ""

        return AttendanceRecordModel(
            id = doc.id,
            date = doc.getString("date") ?: "",
            timeSlot = doc.getString("timeSlot") ?: "",
            presentStudentIds = (doc.get("presentStudentIds") as? List<*>)?.filterIsInstance<String>() ?: emptyList(),
            absentStudentIds = (doc.get("absentStudentIds") as? List<*>)?.filterIsInstance<String>() ?: emptyList(),
            additionalStudentIds = (doc.get("additionalStudentIds") as? List<*>)?.filterIsInstance<String>() ?: emptyList(),
            totalPresent = doc.getSafeLong("totalPresent", 0L).toInt(),
            totalAbsent = doc.getSafeLong("totalAbsent", 0L).toInt(),
            submittedBy = submittedBy,
            submittedByUid = submittedByUid,
            submittedByEmail = submittedByEmail,
            timestamp = doc.getTimestamp("timestamp")
        )
    }

    private fun parseTeacherAttendance(doc: DocumentSnapshot): TeacherAttendanceRequestModel {
        return TeacherAttendanceRequestModel(
            id = doc.id,
            teacherId = doc.getString("teacherId")
                ?: doc.getString("facultyId")
                ?: doc.getString("userId")
                ?: doc.getString("uid")
                ?: "",
            teacherName = doc.getString("teacherName")
                ?: doc.getString("facultyName")
                ?: doc.getString("name")
                ?: doc.getString("fullName")
                ?: "",
            date = doc.getString("date") ?: "",
            timeSlot = doc.getString("timeSlot") ?: "",
            status = doc.getString("status") ?: "Pending",
            timestamp = doc.getTimestamp("timestamp"),
            verifiedBy = doc.getString("verifiedBy") ?: "",
            rejectedBy = doc.getString("rejectedBy") ?: ""
        )
    }

    private fun parseEnquiryEntity(doc: DocumentSnapshot): EnquiryEntity? {
        val name = doc.getString("name") ?: return null
        val createdAt = doc.getTimestamp("createdAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)?.toDate()?.time
            ?: doc.getLong("createdAt")
            ?: System.currentTimeMillis()
        val updatedAt = doc.getTimestamp("updatedAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)?.toDate()?.time
            ?: doc.getLong("updatedAt")
            ?: System.currentTimeMillis()

        return EnquiryEntity(
            id = doc.id,
            name = name,
            phone = doc.getString("phone") ?: "",
            courseOrClass = doc.getString("courseOrClass") ?: "",
            status = doc.getString("status") ?: "New",
            leadSource = doc.getString("leadSource") ?: "Walk-in",
            nextFollowUpDate = doc.getString("nextFollowUpDate") ?: "",
            notes = doc.getString("notes") ?: "",
            createdAt = createdAt,
            updatedAt = updatedAt,
            isDeleted = if (doc.getBoolean("isDeleted") == true) 1 else 0,
            convertedStudentId = doc.getString("convertedStudentId"),
            folderName = doc.getString("folderName") ?: ""
        )
    }

    private fun parseCallLogEntity(doc: DocumentSnapshot): CallLogEntity {
        val timestamp = doc.getTimestamp("timestamp", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)?.toDate()?.time
            ?: doc.getLong("timestamp")
            ?: System.currentTimeMillis()
        return CallLogEntity(
            id = doc.id,
            enquiryId = doc.getString("enquiryId") ?: "",
            enquiryName = doc.getString("enquiryName") ?: "",
            phone = doc.getString("phone") ?: "",
            callType = doc.getString("callType") ?: "Outgoing",
            outcome = doc.getString("outcome") ?: "Answered",
            notes = doc.getString("notes") ?: "",
            callerStaffName = doc.getString("callerStaffName") ?: "",
            callerStaffId = doc.getString("callerStaffId") ?: "",
            timestamp = timestamp,
            isDeleted = if (doc.getBoolean("isDeleted") == true) 1 else 0
        )
    }
}
