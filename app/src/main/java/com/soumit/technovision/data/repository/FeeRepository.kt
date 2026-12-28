package com.soumit.technovision.data.repository

import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import java.util.Date
import com.soumit.technovision.TechnoVisionApplication
import com.soumit.technovision.data.local.DeltaSyncManager
import com.soumit.technovision.data.local.LocalDatabase
import com.soumit.technovision.data.model.FeePaymentModel
import com.soumit.technovision.util.getSafeLong
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

interface FeeRepository {
    fun getFeePaymentsStream(): Flow<List<FeePaymentModel>>
    fun getPaymentsForStudentStream(studentId: String): Flow<List<FeePaymentModel>>
    suspend fun recordPayment(payment: FeePaymentModel): Result<String>
    suspend fun deletePayment(paymentId: String): Result<Unit>
    suspend fun syncAllStudentsTotalPaid(): Result<Unit>
    suspend fun prewarm(): Result<Unit> = Result.success(Unit)
}

@OptIn(ExperimentalCoroutinesApi::class)
class FirestoreFeeRepository(
    private val firestore: FirebaseFirestore = FirebaseFirestore.getInstance(),
    private val localDb: LocalDatabase? = null,
    private val syncManager: DeltaSyncManager? = null
) : FeeRepository {

    private val db: LocalDatabase?
        get() = localDb ?: TechnoVisionApplication.instance?.container?.localDatabase

    private val sync: DeltaSyncManager?
        get() = syncManager ?: TechnoVisionApplication.instance?.container?.deltaSyncManager

    private val repositoryScope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    private val _feePaymentsFlow = MutableStateFlow<List<FeePaymentModel>>(emptyList())
    private val _isLoaded = MutableStateFlow(false)

    init {
        repositoryScope.launch {
            val database = db
            if (database != null) {
                database.feePaymentsFlow.collect { payments ->
                    _feePaymentsFlow.value = payments
                    _isLoaded.value = true
                }
            } else {
                _isLoaded.value = true
            }
        }
    }

    override suspend fun prewarm(): Result<Unit> {
        val database = db
        if (database != null) {
            val cached = database.getAllFeePayments()
            if (cached.isNotEmpty()) {
                _feePaymentsFlow.value = cached
                _isLoaded.value = true
            }
        }
        return Result.success(Unit)
    }

    override fun getFeePaymentsStream(): Flow<List<FeePaymentModel>> {
        if (db == null) {
            return callbackFlow {
                val subscription = firestore.collection("fee_payments")
                    .orderBy("timestamp", Query.Direction.DESCENDING)
                    .addSnapshotListener { snapshot, error ->
                        if (error != null) {
                            close(error)
                            return@addSnapshotListener
                        }
                        if (snapshot != null) {
                            val payments = snapshot.documents
                                .filter { it.getBoolean("isDeleted") != true }
                                .map { doc -> parseFeePayment(doc) }
                            trySend(payments)
                        }
                    }
                awaitClose { subscription.remove() }
            }
        }
        return _isLoaded.filter { it }.flatMapLatest { _feePaymentsFlow }
    }

    override fun getPaymentsForStudentStream(studentId: String): Flow<List<FeePaymentModel>> {
        if (studentId.isBlank()) return flowOf(emptyList())

        if (db == null) {
            return callbackFlow {
                val subscription = firestore.collection("fee_payments")
                    .whereEqualTo("studentId", studentId)
                    .addSnapshotListener { snapshot, error ->
                        if (error != null) {
                            close(error)
                            return@addSnapshotListener
                        }
                        if (snapshot != null) {
                            val payments = snapshot.documents
                                .filter { it.getBoolean("isDeleted") != true }
                                .map { doc -> parseFeePayment(doc) }
                                .sortedByDescending { it.timestamp?.seconds ?: 0L }
                            trySend(payments)
                        }
                    }
                awaitClose { subscription.remove() }
            }
        }
        return _isLoaded.filter { it }.flatMapLatest {
            _feePaymentsFlow.map { list ->
                list.filter { it.studentId == studentId }.sortedByDescending { it.timestamp?.seconds ?: 0L }
            }
        }
    }

    override suspend fun recordPayment(payment: FeePaymentModel): Result<String> {
        return try {
            val now = Timestamp.now()
            val nowMs = now.toDate().time
            val serverNow = FieldValue.serverTimestamp()
            val receivedByUid = com.google.firebase.auth.FirebaseAuth.getInstance().currentUser?.uid.orEmpty()
            val effectiveTimestamp = payment.timestamp ?: now
            val paymentData = hashMapOf<String, Any>(
                "studentId" to payment.studentId,
                "amountPaid" to payment.amountPaid,
                "remarks" to payment.remarks,
                "receivedByUid" to receivedByUid,
                "timestamp" to (payment.timestamp ?: serverNow),
                "updatedAt" to serverNow,
                "isDeleted" to false
            )
            val docRef = firestore.collection("fee_payments").document()
            var updatedSessionPaid = false

            if (payment.studentId.isNotBlank() && payment.amountPaid > 0L) {
                val studentDocRef = firestore.collection("students").document(payment.studentId)
                updatedSessionPaid = firestore.runTransaction { tx ->
                    val studentSnap = tx.get(studentDocRef)
                    val shouldUpdateSession = if (studentSnap.exists()) {
                        isPaymentInCurrentSession(studentSnap, effectiveTimestamp)
                    } else {
                        false
                    }
                    paymentData["appliedToCurrentSession"] = shouldUpdateSession
                    tx.set(docRef, paymentData)
                    if (studentSnap.exists()) {
                        val currentTotal = studentSnap.getSafeLong("totalPaid", 0L)
                        val updates = mutableMapOf<String, Any>(
                            "totalPaid" to (currentTotal + payment.amountPaid),
                            "updatedAt" to serverNow
                        )
                        if (shouldUpdateSession) {
                            val currentSessionPaid = studentSnap.getSafeLong("currentSessionPaid", 0L)
                            updates["currentSessionPaid"] = currentSessionPaid + payment.amountPaid
                        }
                        tx.update(studentDocRef, updates)
                    }
                    shouldUpdateSession
                }.await()
            } else {
                docRef.set(paymentData).await()
            }

            // Save in local SQLite
            val savedPayment = payment.copy(id = docRef.id, timestamp = effectiveTimestamp)
            db?.upsertFeePayment(savedPayment, nowMs)
            _feePaymentsFlow.value = (listOf(savedPayment) + _feePaymentsFlow.value.filter { it.id != savedPayment.id })
                .sortedByDescending { it.timestamp?.seconds ?: 0L }

            // Update student totalPaid (and currentSessionPaid when in a tracked session) in local SQLite
            val student = db?.getStudent(payment.studentId)
            if (student != null) {
                val updatedStudent = student.copy(
                    totalPaid = student.totalPaid + payment.amountPaid,
                    currentSessionPaid = if (updatedSessionPaid) {
                        student.currentSessionPaid + payment.amountPaid
                    } else {
                        student.currentSessionPaid
                    }
                )
                db?.upsertStudent(updatedStudent, nowMs, forceTotalPaid = true)
            }

            Result.success(docRef.id)
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private data class DeleteTxResult(
        val studentId: String,
        val amountPaid: Long,
        val newTotalPaid: Long?,
        val newCurrentSessionPaid: Long?
    )

    private fun isPaymentInCurrentSession(
        studentSnap: com.google.firebase.firestore.DocumentSnapshot,
        paymentTs: Timestamp?
    ): Boolean {
        val sessionYear = studentSnap.getString("sessionYear").orEmpty()
        if (sessionYear.isBlank()) return false
        val sessionStartYm = com.soumit.technovision.util.BillingUtils.parseYearMonth(
            studentSnap.getString("sessionStartDate").orEmpty()
        )
        return if (sessionStartYm != null && paymentTs != null) {
            val cal = java.util.Calendar.getInstance().apply { time = paymentTs.toDate() }
            val payIdx = cal.get(java.util.Calendar.YEAR) * 12 + (cal.get(java.util.Calendar.MONTH) + 1)
            val startIdx = sessionStartYm.first * 12 + sessionStartYm.second
            payIdx >= startIdx
        } else {
            true
        }
    }

    override suspend fun deletePayment(paymentId: String): Result<Unit> {
        if (paymentId.isBlank()) {
            return Result.failure(IllegalArgumentException("Invalid payment ID"))
        }
        return try {
            val nowMs = System.currentTimeMillis()
            val serverNow = FieldValue.serverTimestamp()
            val purgeAt = Timestamp(Date(nowMs + 30L * 24 * 60 * 60 * 1000)) // 30 days tombstone
            val paymentTombstone = mapOf("isDeleted" to true, "updatedAt" to serverNow, "purgeAt" to purgeAt)
            val paymentRef = firestore.collection("fee_payments").document(paymentId)

            val txResult = firestore.runTransaction { tx ->
                val paymentSnap = tx.get(paymentRef)
                if (!paymentSnap.exists() || paymentSnap.getBoolean("isDeleted") == true) {
                    return@runTransaction null
                }
                val studentId = paymentSnap.getString("studentId").orEmpty()
                val amountPaid = paymentSnap.getSafeLong("amountPaid", 0L)
                val paymentTs = paymentSnap.getTimestamp("timestamp")
                val recordedFlag = paymentSnap.getBoolean("appliedToCurrentSession")

                val studentSnap = if (studentId.isNotBlank() && amountPaid > 0L) {
                    tx.get(firestore.collection("students").document(studentId))
                } else {
                    null
                }

                tx.set(paymentRef, paymentTombstone, com.google.firebase.firestore.SetOptions.merge())

                var newTotal: Long? = null
                var newSessionPaid: Long? = null
                if (studentSnap != null && studentSnap.exists() && amountPaid > 0L) {
                    val curTotal = studentSnap.getSafeLong("totalPaid", 0L)
                    newTotal = (curTotal - amountPaid).coerceAtLeast(0L)
                    val updates = mutableMapOf<String, Any>(
                        "totalPaid" to newTotal,
                        "updatedAt" to serverNow
                    )
                    val shouldDecrementSession = recordedFlag
                        ?: isPaymentInCurrentSession(studentSnap, paymentTs)
                    if (shouldDecrementSession && studentSnap.getString("sessionYear").orEmpty().isNotBlank()) {
                        val curSessionPaid = studentSnap.getSafeLong("currentSessionPaid", 0L)
                        newSessionPaid = (curSessionPaid - amountPaid).coerceAtLeast(0L)
                        updates["currentSessionPaid"] = newSessionPaid
                    }
                    tx.update(studentSnap.reference, updates)
                }

                DeleteTxResult(
                    studentId = studentId,
                    amountPaid = amountPaid,
                    newTotalPaid = newTotal,
                    newCurrentSessionPaid = newSessionPaid
                )
            }.await()

            // Update local SQLite
            db?.markFeePaymentDeleted(paymentId, nowMs)
            _feePaymentsFlow.value = _feePaymentsFlow.value.filter { it.id != paymentId }

            if (txResult != null && txResult.studentId.isNotBlank()) {
                val student = db?.getStudent(txResult.studentId)
                if (student != null) {
                    db?.upsertStudent(
                        student.copy(
                            totalPaid = txResult.newTotalPaid ?: (student.totalPaid - txResult.amountPaid).coerceAtLeast(0L),
                            currentSessionPaid = txResult.newCurrentSessionPaid ?: student.currentSessionPaid
                        ),
                        nowMs,
                        forceTotalPaid = true
                    )
                }
            }

            Result.success(Unit)
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun parseFeePayment(doc: DocumentSnapshot): FeePaymentModel {
        return FeePaymentModel(
            id = doc.id,
            studentId = doc.getString("studentId") ?: "",
            studentName = "",
            amountPaid = doc.getSafeLong("amountPaid", 0L),
            remarks = doc.getString("remarks") ?: "",
            receivedBy = doc.getString("receivedByUid") ?: "",
            timestamp = doc.getTimestamp("timestamp")
        )
    }

    override suspend fun syncAllStudentsTotalPaid(): Result<Unit> {
        return try {
            if (db?.isMigrationDone("sync_total_paid") == true) {
                return Result.success(Unit)
            }

            val paymentsSnapshot = firestore.collection("fee_payments")
                .get(com.google.firebase.firestore.Source.SERVER)
                .await()
            val studentSums = mutableMapOf<String, Long>()
            for (doc in paymentsSnapshot.documents) {
                if (doc.getBoolean("isDeleted") == true) continue
                val sId = doc.getString("studentId") ?: continue
                val amt = doc.getSafeLong("amountPaid", 0L)
                studentSums[sId] = (studentSums[sId] ?: 0L) + amt
            }

            val studentsSnapshot = firestore.collection("students")
                .get(com.google.firebase.firestore.Source.SERVER)
                .await()
            if (studentsSnapshot.isEmpty) {
                db?.setMigrationDone("sync_total_paid")
                return Result.success(Unit)
            }

            val batches = mutableListOf(firestore.batch())
            var operationCount = 0
            val nowMs = System.currentTimeMillis()
            val serverNow = FieldValue.serverTimestamp()
            val pendingLocalUpdates = mutableListOf<Pair<String, Long>>()

            for (doc in studentsSnapshot.documents) {
                if (doc.getBoolean("isDeleted") == true) continue
                val correctTotal = studentSums[doc.id] ?: 0L
                val currentTotal = doc.getSafeLong("totalPaid", 0L)
                val hasTotalPaidField = doc.contains("totalPaid")
                if (!hasTotalPaidField || currentTotal != correctTotal) {
                    if (operationCount >= 450) {
                        batches.add(firestore.batch())
                        operationCount = 0
                    }
                    batches.last().update(doc.reference, mapOf("totalPaid" to correctTotal, "updatedAt" to serverNow))
                    operationCount++
                    pendingLocalUpdates.add(doc.id to correctTotal)
                }
            }

            if (operationCount > 0 || batches.size > 1) {
                for (b in batches) {
                    b.commit().await()
                }
            }

            for ((studentId, correctTotal) in pendingLocalUpdates) {
                val studentInLocal = db?.getStudent(studentId)
                if (studentInLocal != null) {
                    db?.upsertStudent(studentInLocal.copy(totalPaid = correctTotal), nowMs, forceTotalPaid = true)
                }
            }
            db?.setMigrationDone("sync_total_paid")
            Result.success(Unit)
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
