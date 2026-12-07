package com.soumit.technovision.data.repository

import android.util.Log
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentChange
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.soumit.technovision.data.model.LogModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.onCompletion
import kotlinx.coroutines.flow.shareIn
import java.util.Date

interface AuditLogRepository {
    fun getLogsStream(): Flow<List<LogModel>>
    fun log(action: String, details: String)
    fun clearCache() {}
}

class FirestoreAuditLogRepository(
    private val firestore: FirebaseFirestore = FirebaseFirestore.getInstance(),
    private val auth: FirebaseAuth = FirebaseAuth.getInstance()
) : AuditLogRepository {

    companion object {
        private const val MAX_LOGS = 150L
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val cacheLock = Any()

    @Volatile
    private var cachedLogs: List<LogModel> = emptyList()

    @Volatile
    private var latestLogTimestamp: Timestamp? = null

    @Volatile
    private var sharedStream: Flow<List<LogModel>>? = null

    private fun buildSharedLogsStream(): Flow<List<LogModel>> = callbackFlow {
        val (snapshotCache, cursorTs) = synchronized(cacheLock) {
            Pair(cachedLogs, latestLogTimestamp)
        }
        if (snapshotCache.isNotEmpty()) {
            trySend(snapshotCache)
        }

        val query = if (cursorTs != null) {
            firestore.collection("system_logs")
                .whereGreaterThan("timestamp", cursorTs)
                .orderBy("timestamp", Query.Direction.DESCENDING)
                .limit(MAX_LOGS)
        } else {
            firestore.collection("system_logs")
                .orderBy("timestamp", Query.Direction.DESCENDING)
                .limit(MAX_LOGS)
        }

        val subscription = query.addSnapshotListener { snapshot, error ->
            if (error != null) {
                close(error)
                return@addSnapshotListener
            }
            if (snapshot != null && !snapshot.documentChanges.isEmpty()) {
                val updatedList = synchronized(cacheLock) {
                    val map = cachedLogs.associateBy { it.id }.toMutableMap()
                    var newest = latestLogTimestamp

                    for (change in snapshot.documentChanges) {
                        val doc = change.document
                        if (change.type == DocumentChange.Type.REMOVED) {
                            map.remove(doc.id)
                        } else {
                            val ts = doc.getTimestamp("timestamp")
                            if (ts != null && !doc.metadata.hasPendingWrites()) {
                                val currentNewest = newest
                                if (currentNewest == null ||
                                    ts.seconds > currentNewest.seconds ||
                                    (ts.seconds == currentNewest.seconds && ts.nanoseconds > currentNewest.nanoseconds)
                                ) {
                                    newest = ts
                                }
                            }
                            map[doc.id] = LogModel(
                                id = doc.id,
                                action = doc.getString("action") ?: "",
                                details = doc.getString("details") ?: "",
                                performedBy = doc.getString("performedBy") ?: "",
                                timestamp = ts
                            )
                        }
                    }

                    val sorted = map.values
                        .sortedByDescending { it.timestamp?.seconds ?: Long.MAX_VALUE }
                        .take(MAX_LOGS.toInt())
                    cachedLogs = sorted
                    latestLogTimestamp = newest
                    sorted
                }
                trySend(updatedList)
            } else if (snapshot != null && snapshotCache.isEmpty()) {
                trySend(emptyList())
            }
        }
        awaitClose { subscription.remove() }
    }.onCompletion { cause ->
        if (cause != null) {
            synchronized(cacheLock) {
                sharedStream = null
            }
        }
    }.shareIn(
        scope = scope,
        started = SharingStarted.WhileSubscribed(stopTimeoutMillis = 5_000L),
        replay = 1
    )

    override fun getLogsStream(): Flow<List<LogModel>> =
        sharedStream ?: synchronized(cacheLock) {
            sharedStream ?: buildSharedLogsStream().also { sharedStream = it }
        }

    override fun log(action: String, details: String) {
        try {
            val currentUser = auth.currentUser
            val performedBy = currentUser?.email ?: currentUser?.uid ?: "System"
            val expireAt = Timestamp(Date(System.currentTimeMillis() + 90L * 24 * 60 * 60 * 1000)) // 90 days TTL

            val logData = hashMapOf(
                "action" to action,
                "details" to details,
                "performedBy" to performedBy,
                "timestamp" to FieldValue.serverTimestamp(),
                "expireAt" to expireAt
            )

            firestore.collection("system_logs").add(logData)
                .addOnFailureListener { e ->
                    Log.w("AuditLogRepository", "Failed to record audit log: ${e.localizedMessage}")
                }
        } catch (e: Exception) {
            Log.w("AuditLogRepository", "Error executing audit log: ${e.localizedMessage}")
        }
    }

    override fun clearCache() {
        synchronized(cacheLock) {
            cachedLogs = emptyList()
            latestLogTimestamp = null
            sharedStream = null
        }
    }
}
