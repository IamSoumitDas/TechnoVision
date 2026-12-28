package com.soumit.technovision.data.local

import android.util.Log
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentChange
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.Source
import com.soumit.technovision.data.local.room.CallLogEntity
import com.soumit.technovision.data.local.room.EnquiryEntity
import com.soumit.technovision.data.local.room.SchoolEntity
import com.soumit.technovision.data.model.AttendanceRecordModel
import com.soumit.technovision.data.model.FeePaymentModel
import com.soumit.technovision.data.model.SessionCycle
import com.soumit.technovision.data.model.StudentModel
import com.soumit.technovision.data.model.TeacherAttendanceRequestModel
import com.soumit.technovision.util.getSafeLong
import kotlinx.coroutines.CancellationException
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
    private var ownsLiveSyncScope: Boolean = false
    private var isStartingLiveSync: Boolean = false
    private var liveSyncGeneration: Long = 0L

    private fun mutexFor(collection: String): Mutex =
        collectionMutexes.getOrPut(collection) { Mutex() }

    private fun isThrottled(collection: String, now: Long, force: Boolean): Boolean {
        if (force) return false
        val lastAttempt = lastSyncAttempt[collection] ?: return false
        return now >= lastAttempt && (now - lastAttempt) < SYNC_THROTTLE_MS
    }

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

    private fun getTimestampMillis(doc: DocumentSnapshot, field: String): Long? {
        val raw = doc.get(field, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        return when (raw) {
            is Timestamp -> raw.toDate().time
            is Number -> raw.toLong()
            else -> null
        }
    }

    private fun getServerTimestamp(doc: DocumentSnapshot, field: String): Timestamp? {
        val raw = doc.get(field)
        return raw as? Timestamp
    }

    suspend fun syncStudents(force: Boolean = false): Result<Int> = mutexFor("students").withLock {
        val now = System.currentTimeMillis()
        if (isThrottled("students", now, force)) {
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
                if (lastCursor == null && !snapshot.metadata.isFromCache) {
                    localDb.setLastSyncCursor("students", Timestamp(0, 0))
                }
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
        } catch (e: CancellationException) {
            lastSyncAttempt.remove("students")
            throw e
        } catch (e: Exception) {
            lastSyncAttempt.remove("students")
            Log.w(TAG, "Failed to sync students: ${e.localizedMessage}")
            Result.failure(e)
        }
    }

    suspend fun syncFees(force: Boolean = false): Result<Int> = mutexFor("fee_payments").withLock {
        val now = System.currentTimeMillis()
        if (isThrottled("fee_payments", now, force)) {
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
                if (lastCursor == null && !snapshot.metadata.isFromCache) {
                    localDb.setLastSyncCursor("fee_payments", Timestamp(0, 0))
                }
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
        } catch (e: CancellationException) {
            lastSyncAttempt.remove("fee_payments")
            throw e
        } catch (e: Exception) {
            lastSyncAttempt.remove("fee_payments")
            Log.w(TAG, "Failed to sync fees: ${e.localizedMessage}")
            Result.failure(e)
        }
    }

    suspend fun syncAttendance(force: Boolean = false): Result<Int> = mutexFor("attendance").withLock {
        val now = System.currentTimeMillis()
        if (isThrottled("attendance", now, force)) {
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
                if (lastCursor == null && !snapshot.metadata.isFromCache) {
                    localDb.setLastSyncCursor("attendance", Timestamp(0, 0))
                }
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
        } catch (e: CancellationException) {
            lastSyncAttempt.remove("attendance")
            throw e
        } catch (e: Exception) {
            lastSyncAttempt.remove("attendance")
            Log.w(TAG, "Failed to sync attendance: ${e.localizedMessage}")
            Result.failure(e)
        }
    }

    suspend fun syncTeacherAttendance(force: Boolean = false): Result<Int> = mutexFor("teacher_attendance").withLock {
        val now = System.currentTimeMillis()
        if (isThrottled("teacher_attendance", now, force)) {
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
                if (lastCursor == null && !snapshot.metadata.isFromCache) {
                    localDb.setLastSyncCursor("teacher_attendance", Timestamp(0, 0))
                }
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
        } catch (e: CancellationException) {
            lastSyncAttempt.remove("teacher_attendance")
            throw e
        } catch (e: Exception) {
            lastSyncAttempt.remove("teacher_attendance")
            Log.w(TAG, "Failed to sync teacher attendance: ${e.localizedMessage}")
            Result.failure(e)
        }
    }

    suspend fun syncEnquiries(force: Boolean = false): Result<Int> = mutexFor("enquiries").withLock {
        val now = System.currentTimeMillis()
        if (isThrottled("enquiries", now, force)) {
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
                if (lastCursor == null && !snapshot.metadata.isFromCache) {
                    localDb.setLastSyncCursor("enquiries", Timestamp(0, 0))
                }
                localDb.setLastSyncTime("enquiries", syncWallTime)
                return@withLock Result.success(0)
            }

            var count = 0
            var maxServerCursor: Timestamp? = lastCursor
            val entities = mutableListOf<EnquiryEntity>()
            val enquiryDao = localDb.roomDatabase.enquiryDao()

            for (doc in snapshot.documents) {
                val updatedAtMs = getTimestampMillis(doc, "updatedAt") ?: syncWallTime
                if (!doc.metadata.hasPendingWrites()) {
                    maxServerCursor = maxTimestamp(maxServerCursor, getServerTimestamp(doc, "updatedAt"))
                }

                if (doc.getBoolean("isDeleted") == true) {
                    enquiryDao.markDeleted(doc.id, updatedAtMs)
                } else {
                    entities.add(parseEnquiryEntity(doc))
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
        } catch (e: CancellationException) {
            lastSyncAttempt.remove("enquiries")
            throw e
        } catch (e: Exception) {
            lastSyncAttempt.remove("enquiries")
            Log.w(TAG, "Failed to sync enquiries: ${e.localizedMessage}")
            Result.failure(e)
        }
    }

    suspend fun syncCallLogs(force: Boolean = false): Result<Int> = mutexFor("call_logs").withLock {
        val now = System.currentTimeMillis()
        if (isThrottled("call_logs", now, force)) {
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
                if (lastCursor == null && !snapshot.metadata.isFromCache) {
                    localDb.setLastSyncCursor("call_logs", Timestamp(0, 0))
                }
                localDb.setLastSyncTime("call_logs", syncWallTime)
                return@withLock Result.success(0)
            }

            var count = 0
            var maxServerCursor: Timestamp? = lastCursor
            val entities = mutableListOf<CallLogEntity>()
            val callLogDao = localDb.roomDatabase.callLogDao()

            for (doc in snapshot.documents) {
                if (!doc.metadata.hasPendingWrites()) {
                    val docCursor = getServerTimestamp(doc, "updatedAt") ?: getServerTimestamp(doc, "timestamp")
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
        } catch (e: CancellationException) {
            lastSyncAttempt.remove("call_logs")
            throw e
        } catch (e: Exception) {
            lastSyncAttempt.remove("call_logs")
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

    suspend fun syncSchools(force: Boolean = false): Result<Int> = mutexFor("schools").withLock {
        val now = System.currentTimeMillis()
        if (isThrottled("schools", now, force)) {
            return@withLock Result.success(0)
        }
        lastSyncAttempt["schools"] = now

        return@withLock try {
            val snapshot = firestore.collection("schools").get(Source.SERVER).await()
            val syncWallTime = System.currentTimeMillis()
            val entities = snapshot.documents
                .filter { it.getBoolean("isDeleted") != true }
                .map { parseSchoolEntity(it, syncWallTime) }
            localDb.roomDatabase.schoolDao().replaceAll(entities)
            localDb.setLastSyncTime("schools", syncWallTime)
            Log.d(TAG, "Synced ${entities.size} schools")
            Result.success(entities.size)
        } catch (e: CancellationException) {
            lastSyncAttempt.remove("schools")
            throw e
        } catch (e: Exception) {
            lastSyncAttempt.remove("schools")
            Log.w(TAG, "Failed to sync schools: ${e.localizedMessage}")
            Result.failure(e)
        }
    }

    suspend fun syncAll(force: Boolean = false): Result<Unit> = coroutineScope {
        val jobs = listOf(
            async { syncSchools(force) },
            async { syncStudents(force) },
            async { syncFees(force) },
            async { syncAttendance(force) },
            async { syncTeacherAttendance(force) },
            async { syncEnquiries(force) },
            async { syncCallLogs(force) }
        )
        val results = jobs.map { it.await() }
        val firstFailure = results.firstOrNull { it.isFailure }?.exceptionOrNull()
        if (firstFailure != null) Result.failure(firstFailure) else Result.success(Unit)
    }

    fun startLiveDeltaSync(scope: CoroutineScope? = null) {
        val (activeScope, generation) = synchronized(listenerLock) {
            if (activeListeners.isNotEmpty() || isStartingLiveSync) {
                Log.d(TAG, "Live delta sync is already running.")
                return
            }
            val owned = scope == null
            val chosenScope = scope ?: CoroutineScope(Dispatchers.IO + SupervisorJob())
            liveSyncGeneration++
            liveSyncScope = chosenScope
            ownsLiveSyncScope = owned
            isStartingLiveSync = true
            Pair(chosenScope, liveSyncGeneration)
        }

        fun isCurrentSession(): Boolean = synchronized(listenerLock) {
            liveSyncGeneration == generation && liveSyncScope === activeScope
        }

        activeScope.launch {
            try {
                try {
                    syncAll(force = false)
                } catch (e: CancellationException) {
                    throw e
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
                    if (liveSyncGeneration != generation || liveSyncScope !== activeScope) {
                        return@launch
                    }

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
                            activeScope.launch {
                                mutexFor("students").withLock {
                                    if (!isCurrentSession()) return@withLock
                                    try {
                                        val wallNow = System.currentTimeMillis()
                                        var maxServerCursor: Timestamp? = null
                                        val batchUpserts = mutableListOf<Pair<StudentModel, Long>>()
                                        for (change in snapshot.documentChanges) {
                                            val doc = change.document
                                            val estimatedTs = doc.getTimestamp("updatedAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                                            val updatedAtMs = estimatedTs?.toDate()?.time ?: wallNow
                                            if (!doc.metadata.hasPendingWrites()) {
                                                maxServerCursor = maxTimestamp(maxServerCursor, getServerTimestamp(doc, "updatedAt"))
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
                                    } catch (e: CancellationException) {
                                        throw e
                                    } catch (e: Exception) {
                                        Log.w(TAG, "Failed processing live student updates: ${e.localizedMessage}")
                                    }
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
                            activeScope.launch {
                                mutexFor("fee_payments").withLock {
                                    if (!isCurrentSession()) return@withLock
                                    try {
                                        val wallNow = System.currentTimeMillis()
                                        var maxServerCursor: Timestamp? = null
                                        val batchUpserts = mutableListOf<Pair<FeePaymentModel, Long>>()
                                        for (change in snapshot.documentChanges) {
                                            val doc = change.document
                                            val estimatedTs = doc.getTimestamp("updatedAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                                            val updatedAtMs = estimatedTs?.toDate()?.time ?: wallNow
                                            if (!doc.metadata.hasPendingWrites()) {
                                                maxServerCursor = maxTimestamp(maxServerCursor, getServerTimestamp(doc, "updatedAt"))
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
                                    } catch (e: CancellationException) {
                                        throw e
                                    } catch (e: Exception) {
                                        Log.w(TAG, "Failed processing live fee updates: ${e.localizedMessage}")
                                    }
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
                            activeScope.launch {
                                mutexFor("attendance").withLock {
                                    if (!isCurrentSession()) return@withLock
                                    try {
                                        val wallNow = System.currentTimeMillis()
                                        var maxServerCursor: Timestamp? = null
                                        val batchUpserts = mutableListOf<Pair<AttendanceRecordModel, Long>>()
                                        for (change in snapshot.documentChanges) {
                                            val doc = change.document
                                            val estimatedTs = doc.getTimestamp("updatedAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                                            val updatedAtMs = estimatedTs?.toDate()?.time ?: wallNow
                                            if (!doc.metadata.hasPendingWrites()) {
                                                maxServerCursor = maxTimestamp(maxServerCursor, getServerTimestamp(doc, "updatedAt"))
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
                                    } catch (e: CancellationException) {
                                        throw e
                                    } catch (e: Exception) {
                                        Log.w(TAG, "Failed processing live attendance updates: ${e.localizedMessage}")
                                    }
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
                            activeScope.launch {
                                mutexFor("teacher_attendance").withLock {
                                    if (!isCurrentSession()) return@withLock
                                    try {
                                        val wallNow = System.currentTimeMillis()
                                        var maxServerCursor: Timestamp? = null
                                        val batchUpserts = mutableListOf<Pair<TeacherAttendanceRequestModel, Long>>()
                                        for (change in snapshot.documentChanges) {
                                            val doc = change.document
                                            val estimatedTs = doc.getTimestamp("updatedAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                                            val updatedAtMs = estimatedTs?.toDate()?.time ?: wallNow
                                            if (!doc.metadata.hasPendingWrites()) {
                                                maxServerCursor = maxTimestamp(maxServerCursor, getServerTimestamp(doc, "updatedAt"))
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
                                    } catch (e: CancellationException) {
                                        throw e
                                    } catch (e: Exception) {
                                        Log.w(TAG, "Failed processing live teacher attendance updates: ${e.localizedMessage}")
                                    }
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
                            activeScope.launch {
                                mutexFor("enquiries").withLock {
                                    if (!isCurrentSession()) return@withLock
                                    try {
                                        val wallNow = System.currentTimeMillis()
                                        var maxServerCursor: Timestamp? = null
                                        val entities = mutableListOf<EnquiryEntity>()
                                        val enquiryDao = localDb.roomDatabase.enquiryDao()
                                        for (change in snapshot.documentChanges) {
                                            val doc = change.document
                                            val updatedAtMs = getTimestampMillis(doc, "updatedAt") ?: wallNow
                                            if (!doc.metadata.hasPendingWrites()) {
                                                maxServerCursor = maxTimestamp(maxServerCursor, getServerTimestamp(doc, "updatedAt"))
                                            }
                                            if (change.type == DocumentChange.Type.REMOVED || doc.getBoolean("isDeleted") == true) {
                                                enquiryDao.markDeleted(doc.id, updatedAtMs)
                                            } else {
                                                entities.add(parseEnquiryEntity(doc))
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
                                    } catch (e: CancellationException) {
                                        throw e
                                    } catch (e: Exception) {
                                        Log.w(TAG, "Failed processing live enquiry updates: ${e.localizedMessage}")
                                    }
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
                            activeScope.launch {
                                mutexFor("call_logs").withLock {
                                    if (!isCurrentSession()) return@withLock
                                    try {
                                        val wallNow = System.currentTimeMillis()
                                        var maxServerCursor: Timestamp? = null
                                        val entities = mutableListOf<CallLogEntity>()
                                        val callLogDao = localDb.roomDatabase.callLogDao()
                                        for (change in snapshot.documentChanges) {
                                            val doc = change.document
                                            if (!doc.metadata.hasPendingWrites()) {
                                                val docCursor = getServerTimestamp(doc, "updatedAt") ?: getServerTimestamp(doc, "timestamp")
                                                maxServerCursor = maxTimestamp(maxServerCursor, docCursor)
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
                                    } catch (e: CancellationException) {
                                        throw e
                                    } catch (e: Exception) {
                                        Log.w(TAG, "Failed processing live call log updates: ${e.localizedMessage}")
                                    }
                                }
                            }
                        }

                    // Schools live listener (full collection so docs lacking updatedAt and hard deletes are caught)
                    val schoolsReg = firestore.collection("schools")
                        .addSnapshotListener { snapshot, error ->
                            if (error != null) {
                                Log.w(TAG, "Live schools stream error: ${error.localizedMessage}")
                                return@addSnapshotListener
                            }
                            if (snapshot == null) return@addSnapshotListener
                            if (snapshot.isEmpty && snapshot.metadata.isFromCache) return@addSnapshotListener
                            activeScope.launch {
                                mutexFor("schools").withLock {
                                    if (!isCurrentSession()) return@withLock
                                    try {
                                        val wallNow = System.currentTimeMillis()
                                        val entities = snapshot.documents
                                            .filter { it.getBoolean("isDeleted") != true }
                                            .map { parseSchoolEntity(it, wallNow) }
                                        localDb.roomDatabase.schoolDao().replaceAll(entities)
                                        localDb.setLastSyncTime("schools", wallNow)
                                    } catch (e: CancellationException) {
                                        throw e
                                    } catch (e: Exception) {
                                        Log.w(TAG, "Failed processing live school updates: ${e.localizedMessage}")
                                    }
                                }
                            }
                        }

                    activeListeners.add(schoolsReg)
                    activeListeners.add(studentsReg)
                    activeListeners.add(feesReg)
                    activeListeners.add(attendanceReg)
                    activeListeners.add(teacherAttendanceReg)
                    activeListeners.add(enquiriesReg)
                    activeListeners.add(callLogsReg)
                    isStartingLiveSync = false
                }
                Log.d(TAG, "Started live delta sync listeners after catch-up.")
            } catch (e: CancellationException) {
                synchronized(listenerLock) {
                    if (liveSyncGeneration == generation) {
                        isStartingLiveSync = false
                    }
                }
                throw e
            } catch (e: Exception) {
                synchronized(listenerLock) {
                    if (liveSyncGeneration == generation) {
                        isStartingLiveSync = false
                    }
                }
                Log.w(TAG, "Failed to start live delta sync: ${e.localizedMessage}")
            }
        }
    }

    fun stopLiveDeltaSync() {
        val scopeToCancel: CoroutineScope?
        synchronized(listenerLock) {
            liveSyncGeneration++
            isStartingLiveSync = false
            for (listener in activeListeners) {
                try {
                    listener.remove()
                } catch (e: Exception) {
                    Log.w(TAG, "Error removing listener: ${e.localizedMessage}")
                }
            }
            activeListeners.clear()
            scopeToCancel = if (ownsLiveSyncScope) liveSyncScope else null
            liveSyncScope = null
            ownsLiveSyncScope = false
        }
        scopeToCancel?.coroutineContext?.get(kotlinx.coroutines.Job)?.cancel()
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
            schoolId = doc.getString("schoolId") ?: "",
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
            totalPaid = doc.getSafeLong("totalPaid", 0L),
            status = doc.getString("status") ?: com.soumit.technovision.data.model.StudentStatus.ACTIVE.name,
            statusUpdatedAt = doc.getSafeLong("statusUpdatedAt", 0L),
            sessionCycle = doc.getString("sessionCycle") ?: com.soumit.technovision.data.model.SessionCycle.APR_MAR.name,
            sessionYear = doc.getString("sessionYear") ?: "",
            sessionStartDate = doc.getString("sessionStartDate") ?: "",
            dropoutDate = doc.getString("dropoutDate") ?: "",
            dropoutReason = doc.getString("dropoutReason") ?: "",
            sessionEndDate = doc.getString("sessionEndDate") ?: "",
            previousSessionDue = doc.getSafeLong("previousSessionDue", 0L),
            currentSessionPaid = doc.getSafeLong("currentSessionPaid", 0L)
        )
    }

    private fun parseFeePayment(doc: DocumentSnapshot): FeePaymentModel {
        return FeePaymentModel(
            id = doc.id,
            studentId = doc.getString("studentId") ?: "",
            studentName = "",
            amountPaid = doc.getSafeLong("amountPaid", 0L),
            remarks = doc.getString("remarks") ?: "",
            receivedBy = doc.getString("receivedByUid") ?: "",
            timestamp = doc.getTimestamp("timestamp", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        )
    }

    private fun parseAttendance(doc: DocumentSnapshot): AttendanceRecordModel {
        val submittedByUid = doc.getString("submittedByUid") ?: ""
        val presentIds = (doc.get("presentStudentIds") as? List<*>)?.filterIsInstance<String>() ?: emptyList()
        val absentIds = (doc.get("absentStudentIds") as? List<*>)?.filterIsInstance<String>() ?: emptyList()
        val additionalIds = (doc.get("additionalStudentIds") as? List<*>)?.filterIsInstance<String>() ?: emptyList()

        return AttendanceRecordModel(
            id = doc.id,
            date = doc.getString("date") ?: "",
            timeSlot = doc.getString("timeSlot") ?: "",
            presentStudentIds = presentIds,
            absentStudentIds = absentIds,
            additionalStudentIds = additionalIds,
            totalPresent = presentIds.size,
            totalAbsent = absentIds.size,
            submittedBy = "",
            submittedByUid = submittedByUid,
            submittedByEmail = "",
            timestamp = doc.getTimestamp("timestamp", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        )
    }

    private fun parseTeacherAttendance(doc: DocumentSnapshot): TeacherAttendanceRequestModel {
        return TeacherAttendanceRequestModel(
            id = doc.id,
            teacherId = doc.getString("teacherId") ?: "",
            date = doc.getString("date") ?: "",
            timeSlot = doc.getString("timeSlot") ?: "",
            status = doc.getString("status") ?: "Pending",
            timestamp = doc.getTimestamp("timestamp", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE),
            verifiedBy = doc.getString("verifiedByUid") ?: "",
            rejectedBy = doc.getString("rejectedByUid") ?: ""
        )
    }

    private fun parseEnquiryEntity(doc: DocumentSnapshot): EnquiryEntity {
        val name = doc.getString("name") ?: ""
        val createdAt = getTimestampMillis(doc, "createdAt") ?: System.currentTimeMillis()
        val updatedAt = getTimestampMillis(doc, "updatedAt") ?: System.currentTimeMillis()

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
        val timestamp = getTimestampMillis(doc, "timestamp") ?: System.currentTimeMillis()
        return CallLogEntity(
            id = doc.id,
            enquiryId = doc.getString("enquiryId") ?: "",
            enquiryName = "",
            phone = doc.getString("phone") ?: "",
            callType = doc.getString("callType") ?: "Outgoing",
            outcome = doc.getString("outcome") ?: "Answered",
            notes = doc.getString("notes") ?: "",
            callerStaffName = "",
            callerStaffId = doc.getString("callerStaffId") ?: "",
            timestamp = timestamp,
            isDeleted = if (doc.getBoolean("isDeleted") == true) 1 else 0
        )
    }

    private fun parseSchoolEntity(doc: DocumentSnapshot, fallbackUpdatedAt: Long): SchoolEntity {
        val updatedAtMillis = getTimestampMillis(doc, "updatedAt") ?: fallbackUpdatedAt
        return SchoolEntity(
            id = doc.id,
            name = doc.getString("name") ?: "",
            board = doc.getString("board") ?: "",
            sessionCycle = doc.getString("sessionCycle") ?: SessionCycle.APR_MAR.name,
            currentSessionYear = doc.getString("currentSessionYear") ?: "",
            isActive = if (doc.getBoolean("isActive") == false) 0 else 1,
            updatedAt = updatedAtMillis
        )
    }
}
