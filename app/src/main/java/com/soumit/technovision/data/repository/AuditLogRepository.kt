package com.soumit.technovision.data.repository

import android.util.Log
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentChange
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.Query
import com.soumit.technovision.data.model.AuditAction
import com.soumit.technovision.data.model.LogModel
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.onCompletion
import kotlinx.coroutines.flow.shareIn
import java.util.Date

interface AuditLogRepository {
    fun getLogsStream(): Flow<List<LogModel>>
    fun log(action: AuditAction, targetId: String = "", meta: Map<String, Any> = emptyMap())
    fun clearCache() {}
}

class FirestoreAuditLogRepository(
    private val firestore: FirebaseFirestore = FirebaseFirestore.getInstance(),
    private val auth: FirebaseAuth = FirebaseAuth.getInstance()
) : AuditLogRepository {

    companion object {
        private const val MAX_LOGS = 150L
    }

    private val exceptionHandler = CoroutineExceptionHandler { _, throwable ->
        Log.w("AuditLogRepository", "Unhandled audit log stream error: ${throwable.localizedMessage}")
    }
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO + exceptionHandler)
    private val cacheLock = Any()

    @Volatile
    private var cachedLogs: List<LogModel> = emptyList()

    @Volatile
    private var latestLogTimestamp: Timestamp? = null

    @Volatile
    private var sharedStream: Flow<List<LogModel>>? = null

    @Volatile
    private var activeSubscription: ListenerRegistration? = null

    @Volatile
    private var cacheGeneration: Long = 0L

    private fun buildSharedLogsStream(): Flow<List<LogModel>> {
        val streamGeneration = synchronized(cacheLock) { cacheGeneration }
        return callbackFlow {
            val (snapshotCache, cursorTs) = synchronized(cacheLock) {
                Pair(cachedLogs, latestLogTimestamp)
            }
            if (snapshotCache.isNotEmpty()) {
                trySend(snapshotCache)
            }

            val query = if (cursorTs != null) {
                firestore.collection("system_logs")
                    .whereGreaterThanOrEqualTo("ts", cursorTs)
                    .orderBy("ts", Query.Direction.DESCENDING)
                    .limit(MAX_LOGS)
            } else {
                firestore.collection("system_logs")
                    .orderBy("ts", Query.Direction.DESCENDING)
                    .limit(MAX_LOGS)
            }

            val subscription = query.addSnapshotListener { snapshot, error ->
                if (error != null) {
                    Log.w("AuditLogRepository", "Audit log listener error: ${error.localizedMessage}")
                    synchronized(cacheLock) {
                        if (cacheGeneration == streamGeneration) {
                            sharedStream = null
                        }
                    }
                    close()
                    return@addSnapshotListener
                }
                val isStale = synchronized(cacheLock) { cacheGeneration != streamGeneration }
                if (isStale) {
                    close()
                    return@addSnapshotListener
                }
                if (snapshot != null && !snapshot.documentChanges.isEmpty()) {
                    val updatedList = synchronized(cacheLock) {
                        if (cacheGeneration != streamGeneration) return@synchronized null
                        val map = cachedLogs.associateBy { it.id }.toMutableMap()
                        var newest = latestLogTimestamp

                        for (change in snapshot.documentChanges) {
                            val doc = change.document
                            if (change.type == DocumentChange.Type.REMOVED) {
                                map.remove(doc.id)
                            } else {
                                val ts = doc.getTimestamp("ts")
                                if (ts != null && !doc.metadata.hasPendingWrites()) {
                                    val currentNewest = newest
                                    if (currentNewest == null ||
                                        ts.seconds > currentNewest.seconds ||
                                        (ts.seconds == currentNewest.seconds && ts.nanoseconds > currentNewest.nanoseconds)
                                    ) {
                                        newest = ts
                                    }
                                }
                                val code = doc.getString("a").orEmpty()
                                val parsedAction = AuditAction.fromCode(code)
                                val targetId = doc.getString("to").orEmpty()
                                @Suppress("UNCHECKED_CAST")
                                val meta = (doc.get("m") as? Map<String, Any>) ?: emptyMap()
                                val formattedDetails = formatCompactDetails(parsedAction, targetId, meta)

                                map[doc.id] = LogModel(
                                    id = doc.id,
                                    action = parsedAction?.displayTitle ?: code,
                                    details = formattedDetails,
                                    performedBy = doc.getString("by").orEmpty(),
                                    targetId = targetId,
                                    meta = meta,
                                    timestamp = ts
                                )
                            }
                        }

                        val sorted = map.values
                            .sortedWith(
                                compareByDescending<LogModel> { it.timestamp?.seconds ?: Long.MAX_VALUE }
                                    .thenByDescending { it.timestamp?.nanoseconds ?: Int.MAX_VALUE }
                            )
                            .take(MAX_LOGS.toInt())
                        cachedLogs = sorted
                        latestLogTimestamp = newest
                        sorted
                    }
                    if (updatedList != null) {
                        trySend(updatedList)
                    }
                } else if (snapshot != null && snapshotCache.isEmpty()) {
                    trySend(emptyList())
                }
            }
            val cancelled = synchronized(cacheLock) {
                if (cacheGeneration == streamGeneration) {
                    activeSubscription = subscription
                    false
                } else {
                    subscription.remove()
                    true
                }
            }
            if (cancelled) {
                close()
                return@callbackFlow
            }
            awaitClose {
                subscription.remove()
                synchronized(cacheLock) {
                    if (activeSubscription === subscription) {
                        activeSubscription = null
                    }
                }
            }
        }.catch { e ->
            Log.w("AuditLogRepository", "Audit log flow failed: ${e.localizedMessage}")
            synchronized(cacheLock) {
                if (cacheGeneration == streamGeneration) {
                    sharedStream = null
                }
            }
        }.onCompletion { cause ->
            if (cause != null) {
                synchronized(cacheLock) {
                    if (cacheGeneration == streamGeneration) {
                        sharedStream = null
                    }
                }
            }
        }.shareIn(
            scope = scope,
            started = SharingStarted.WhileSubscribed(stopTimeoutMillis = 5_000L),
            replay = 1
        )
    }

    override fun getLogsStream(): Flow<List<LogModel>> =
        sharedStream ?: synchronized(cacheLock) {
            sharedStream ?: buildSharedLogsStream().also { sharedStream = it }
        }

    override fun log(action: AuditAction, targetId: String, meta: Map<String, Any>) {
        try {
            val actorUid = auth.currentUser?.uid ?: "System"
            val expireAt = Timestamp(Date(System.currentTimeMillis() + 90L * 24 * 60 * 60 * 1000))

            val logData = hashMapOf<String, Any>(
                "a" to action.code,
                "by" to actorUid,
                "ts" to FieldValue.serverTimestamp(),
                "expireAt" to expireAt
            )
            if (targetId.isNotBlank()) logData["to"] = targetId
            if (meta.isNotEmpty()) logData["m"] = meta

            firestore.collection("system_logs").add(logData)
                .addOnFailureListener { e ->
                    Log.w("AuditLogRepository", "Failed to record audit log: ${e.localizedMessage}")
                }
        } catch (e: Exception) {
            Log.w("AuditLogRepository", "Error executing audit log: ${e.localizedMessage}")
        }
    }

    private fun formatCompactDetails(
        action: AuditAction?,
        targetId: String,
        meta: Map<String, Any>
    ): String {
        val parts = mutableListOf<String>()
        val hideTargetId = action in setOf(
            AuditAction.ATT_SAVED,
            AuditAction.TATT_REQ,
            AuditAction.TATT_OK,
            AuditAction.TATT_NO,
            AuditAction.SESSION_END,
            AuditAction.ENQ_BULK_DEL,
            AuditAction.ENQ_IMPORT,
            AuditAction.CALL_BULK_DEL
        )
        if (targetId.isNotBlank() && !hideTargetId) parts.add("ID: $targetId")
        meta.forEach { (k, v) ->
            when (k) {
                "amt" -> parts.add("₹$v")
                "date" -> parts.add(v.toString())
                "slot" -> parts.add("[$v]")
                "p" -> parts.add("Present: $v")
                "a" -> parts.add("Absent: $v")
                "n" -> parts.add("Count: $v")
                "role" -> parts.add(v.toString())
                "d" -> parts.add(v.toString())
                else -> parts.add("$k: $v")
            }
        }
        return if (parts.isNotEmpty()) parts.joinToString(" • ") else action?.displayTitle.orEmpty()
    }

    override fun clearCache() {
        val toRemove = synchronized(cacheLock) {
            cacheGeneration++
            cachedLogs = emptyList()
            latestLogTimestamp = null
            sharedStream = null
            val sub = activeSubscription
            activeSubscription = null
            sub
        }
        try {
            toRemove?.remove()
        } catch (_: Exception) {
        }
    }
}
