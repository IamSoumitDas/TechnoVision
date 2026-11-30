package com.soumit.technovision.data.repository

import android.util.Log
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.soumit.technovision.data.local.room.CallLogDao
import com.soumit.technovision.data.local.room.CallLogEntity
import com.soumit.technovision.data.local.room.EnquiryDao
import com.soumit.technovision.data.local.room.EnquiryEntity
import com.soumit.technovision.data.model.CallLogModel
import com.soumit.technovision.data.model.EnquiryModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import java.util.Date
import java.util.UUID

interface EnquiryRepository {
    fun getEnquiriesStream(): Flow<List<EnquiryModel>>
    fun getCallLogsStream(): Flow<List<CallLogModel>>
    fun getCallLogsForEnquiryStream(enquiryId: String): Flow<List<CallLogModel>>
    suspend fun saveEnquiry(enquiry: EnquiryModel): Result<String>
    suspend fun deleteEnquiry(enquiryId: String, enquiryName: String): Result<Unit>
    suspend fun markEnquiryAdmitted(enquiryId: String, studentId: String): Result<Unit>
    suspend fun logCall(
        callLog: CallLogModel,
        updateEnquiryStatus: String? = null,
        nextFollowUpDate: String? = null,
        updateEnquiryName: String? = null,
        updateEnquiryClass: String? = null
    ): Result<String>
    suspend fun saveBulkEnquiries(enquiries: List<EnquiryModel>): Result<Int>
    suspend fun findEnquiryByPhone(phone: String, excludeId: String? = null): EnquiryModel?
}

class FirestoreEnquiryRepository(
    private val firestore: FirebaseFirestore = FirebaseFirestore.getInstance(),
    private val enquiryDao: EnquiryDao,
    private val callLogDao: CallLogDao,
    private val auditLogRepository: AuditLogRepository? = null
) : EnquiryRepository {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    companion object {
        private const val TAG = "EnquiryRepository"
        private const val ENQUIRIES_COLLECTION = "enquiries"
        private const val CALL_LOGS_COLLECTION = "call_logs"
    }

    init {
        startRealtimeSync()
    }

    private fun startRealtimeSync() {
        // Real-time listener for Enquiries
        firestore.collection(ENQUIRIES_COLLECTION)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    Log.e(TAG, "Error syncing enquiries from Firestore", error)
                    return@addSnapshotListener
                }
                if (snapshot != null) {
                    scope.launch {
                        val entities = snapshot.documents.mapNotNull { doc ->
                            parseEnquiryDocument(doc)
                        }
                        if (entities.isNotEmpty()) {
                            enquiryDao.upsertAll(entities)
                        }
                    }
                }
            }

        // Real-time listener for Call Logs
        firestore.collection(CALL_LOGS_COLLECTION)
            .orderBy("timestamp", Query.Direction.DESCENDING)
            .limit(200)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    Log.e(TAG, "Error syncing call logs from Firestore", error)
                    return@addSnapshotListener
                }
                if (snapshot != null) {
                    scope.launch {
                        val entities = snapshot.documents.mapNotNull { doc ->
                            parseCallLogDocument(doc)
                        }
                        if (entities.isNotEmpty()) {
                            callLogDao.upsertAll(entities)
                        }
                    }
                }
            }
    }

    private fun parseEnquiryDocument(doc: DocumentSnapshot): EnquiryEntity? {
        val id = doc.id
        val name = doc.getString("name") ?: return null
        val phone = doc.getString("phone") ?: ""
        val courseOrClass = doc.getString("courseOrClass") ?: ""
        val status = doc.getString("status") ?: "New"
        val leadSource = doc.getString("leadSource") ?: "Walk-in"
        val nextFollowUpDate = doc.getString("nextFollowUpDate") ?: ""
        val notes = doc.getString("notes") ?: ""
        val createdAt = doc.getTimestamp("createdAt")?.toDate()?.time ?: doc.getLong("createdAt") ?: System.currentTimeMillis()
        val updatedAt = doc.getTimestamp("updatedAt")?.toDate()?.time ?: doc.getLong("updatedAt") ?: System.currentTimeMillis()
        val isDeleted = if (doc.getBoolean("isDeleted") == true) 1 else 0
        val convertedStudentId = doc.getString("convertedStudentId")

        return EnquiryEntity(
            id = id,
            name = name,
            phone = phone,
            courseOrClass = courseOrClass,
            status = status,
            leadSource = leadSource,
            nextFollowUpDate = nextFollowUpDate,
            notes = notes,
            createdAt = createdAt,
            updatedAt = updatedAt,
            isDeleted = isDeleted,
            convertedStudentId = convertedStudentId
        )
    }

    private fun parseCallLogDocument(doc: DocumentSnapshot): CallLogEntity? {
        val id = doc.id
        val enquiryId = doc.getString("enquiryId") ?: ""
        val enquiryName = doc.getString("enquiryName") ?: ""
        val phone = doc.getString("phone") ?: ""
        val callType = doc.getString("callType") ?: "Outgoing"
        val outcome = doc.getString("outcome") ?: "Answered"
        val notes = doc.getString("notes") ?: ""
        val callerStaffName = doc.getString("callerStaffName") ?: ""
        val callerStaffId = doc.getString("callerStaffId") ?: ""
        val timestamp = doc.getTimestamp("timestamp")?.toDate()?.time ?: doc.getLong("timestamp") ?: System.currentTimeMillis()
        val isDeleted = if (doc.getBoolean("isDeleted") == true) 1 else 0

        return CallLogEntity(
            id = id,
            enquiryId = enquiryId,
            enquiryName = enquiryName,
            phone = phone,
            callType = callType,
            outcome = outcome,
            notes = notes,
            callerStaffName = callerStaffName,
            callerStaffId = callerStaffId,
            timestamp = timestamp,
            isDeleted = isDeleted
        )
    }

    override fun getEnquiriesStream(): Flow<List<EnquiryModel>> {
        return enquiryDao.getAllEnquiriesFlow().map { entities ->
            entities.map { entity ->
                EnquiryModel(
                    id = entity.id,
                    name = entity.name,
                    phone = entity.phone,
                    courseOrClass = entity.courseOrClass,
                    status = entity.status,
                    leadSource = entity.leadSource,
                    nextFollowUpDate = entity.nextFollowUpDate,
                    notes = entity.notes,
                    createdAt = entity.createdAt,
                    updatedAt = entity.updatedAt,
                    isDeleted = entity.isDeleted == 1,
                    convertedStudentId = entity.convertedStudentId
                )
            }
        }
    }

    override fun getCallLogsStream(): Flow<List<CallLogModel>> {
        return callLogDao.getAllCallLogsFlow().map { entities ->
            entities.map { entity ->
                CallLogModel(
                    id = entity.id,
                    enquiryId = entity.enquiryId,
                    enquiryName = entity.enquiryName,
                    phone = entity.phone,
                    callType = entity.callType,
                    outcome = entity.outcome,
                    notes = entity.notes,
                    callerStaffName = entity.callerStaffName,
                    callerStaffId = entity.callerStaffId,
                    timestamp = entity.timestamp,
                    isDeleted = entity.isDeleted == 1
                )
            }
        }
    }

    override fun getCallLogsForEnquiryStream(enquiryId: String): Flow<List<CallLogModel>> {
        return callLogDao.getCallLogsForEnquiryFlow(enquiryId).map { entities ->
            entities.map { entity ->
                CallLogModel(
                    id = entity.id,
                    enquiryId = entity.enquiryId,
                    enquiryName = entity.enquiryName,
                    phone = entity.phone,
                    callType = entity.callType,
                    outcome = entity.outcome,
                    notes = entity.notes,
                    callerStaffName = entity.callerStaffName,
                    callerStaffId = entity.callerStaffId,
                    timestamp = entity.timestamp,
                    isDeleted = entity.isDeleted == 1
                )
            }
        }
    }

    override suspend fun saveEnquiry(enquiry: EnquiryModel): Result<String> {
        val enquiryId = enquiry.id.ifBlank { UUID.randomUUID().toString() }
        val now = System.currentTimeMillis()
        val updatedEnquiry = enquiry.copy(
            id = enquiryId,
            updatedAt = now,
            createdAt = if (enquiry.createdAt > 0L) enquiry.createdAt else now
        )

        val entity = EnquiryEntity(
            id = updatedEnquiry.id,
            name = updatedEnquiry.name,
            phone = updatedEnquiry.phone,
            courseOrClass = updatedEnquiry.courseOrClass,
            status = updatedEnquiry.status,
            leadSource = updatedEnquiry.leadSource,
            nextFollowUpDate = updatedEnquiry.nextFollowUpDate,
            notes = updatedEnquiry.notes,
            createdAt = updatedEnquiry.createdAt,
            updatedAt = updatedEnquiry.updatedAt,
            isDeleted = if (updatedEnquiry.isDeleted) 1 else 0,
            convertedStudentId = updatedEnquiry.convertedStudentId
        )

        // 1. Save to Room immediately
        enquiryDao.upsert(entity)

        // 2. Push to Firestore
        try {
            val map = hashMapOf(
                "id" to updatedEnquiry.id,
                "name" to updatedEnquiry.name,
                "phone" to updatedEnquiry.phone,
                "courseOrClass" to updatedEnquiry.courseOrClass,
                "status" to updatedEnquiry.status,
                "leadSource" to updatedEnquiry.leadSource,
                "nextFollowUpDate" to updatedEnquiry.nextFollowUpDate,
                "notes" to updatedEnquiry.notes,
                "createdAt" to Timestamp(Date(updatedEnquiry.createdAt)),
                "updatedAt" to Timestamp(Date(updatedEnquiry.updatedAt)),
                "isDeleted" to updatedEnquiry.isDeleted,
                "convertedStudentId" to updatedEnquiry.convertedStudentId
            )
            firestore.collection(ENQUIRIES_COLLECTION).document(enquiryId).set(map).await()

            auditLogRepository?.log(
                action = if (enquiry.id.isBlank()) "CREATE_ENQUIRY" else "UPDATE_ENQUIRY",
                details = "Enquiry: ${updatedEnquiry.name} (${updatedEnquiry.phone}) - Course: ${updatedEnquiry.courseOrClass}, Status: ${updatedEnquiry.status}"
            )
            return Result.success(enquiryId)
        } catch (e: Exception) {
            Log.w(TAG, "Offline save for enquiry $enquiryId, Firestore push deferred", e)
            return Result.success(enquiryId)
        }
    }

    override suspend fun deleteEnquiry(enquiryId: String, enquiryName: String): Result<Unit> {
        val now = System.currentTimeMillis()
        enquiryDao.markDeleted(enquiryId, now)
        try {
            firestore.collection(ENQUIRIES_COLLECTION).document(enquiryId).update(
                "isDeleted", true,
                "updatedAt", Timestamp(Date(now))
            ).await()
            auditLogRepository?.log(
                action = "DELETE_ENQUIRY",
                details = "Deleted enquiry $enquiryName ($enquiryId)"
            )
        } catch (e: Exception) {
            Log.w(TAG, "Offline deletion for enquiry $enquiryId", e)
        }
        return Result.success(Unit)
    }

    override suspend fun markEnquiryAdmitted(enquiryId: String, studentId: String): Result<Unit> {
        val existing = enquiryDao.getEnquiry(enquiryId) ?: return Result.failure(Exception("Enquiry not found"))
        val now = System.currentTimeMillis()
        val updated = existing.copy(
            status = "Admitted",
            convertedStudentId = studentId,
            nextFollowUpDate = "", // Clear pending follow-ups once enrolled
            updatedAt = now
        )
        enquiryDao.upsert(updated)
        try {
            firestore.collection(ENQUIRIES_COLLECTION).document(enquiryId).update(
                "status", "Admitted",
                "convertedStudentId", studentId,
                "nextFollowUpDate", "",
                "updatedAt", Timestamp(Date(now))
            ).await()
            auditLogRepository?.log(
                action = "CONVERT_ENQUIRY",
                details = "Enquiry ${existing.name} converted to enrolled student (ID: $studentId)"
            )
        } catch (e: Exception) {
            Log.w(TAG, "Offline mark admitted for enquiry $enquiryId", e)
        }
        return Result.success(Unit)
    }

    override suspend fun saveBulkEnquiries(enquiries: List<EnquiryModel>): Result<Int> {
        if (enquiries.isEmpty()) return Result.success(0)
        val now = System.currentTimeMillis()
        val entities = enquiries.map { enquiry ->
            val id = enquiry.id.ifBlank { UUID.randomUUID().toString() }
            EnquiryEntity(
                id = id,
                name = enquiry.name.ifBlank { "New Enquiry" },
                phone = enquiry.phone,
                courseOrClass = enquiry.courseOrClass,
                status = enquiry.status.ifBlank { "New" },
                leadSource = enquiry.leadSource.ifBlank { "Management" },
                nextFollowUpDate = enquiry.nextFollowUpDate,
                notes = enquiry.notes,
                createdAt = if (enquiry.createdAt > 0L) enquiry.createdAt else now,
                updatedAt = now,
                isDeleted = 0,
                convertedStudentId = null
            )
        }

        // 1. Bulk insert in Room
        enquiryDao.upsertAll(entities)

        // 2. Batch commit to Firestore
        try {
            val batch = firestore.batch()
            entities.forEach { entity ->
                val docRef = firestore.collection(ENQUIRIES_COLLECTION).document(entity.id)
                val map = hashMapOf(
                    "id" to entity.id,
                    "name" to entity.name,
                    "phone" to entity.phone,
                    "courseOrClass" to entity.courseOrClass,
                    "status" to entity.status,
                    "leadSource" to entity.leadSource,
                    "nextFollowUpDate" to entity.nextFollowUpDate,
                    "notes" to entity.notes,
                    "createdAt" to Timestamp(Date(entity.createdAt)),
                    "updatedAt" to Timestamp(Date(entity.updatedAt)),
                    "isDeleted" to false,
                    "convertedStudentId" to null
                )
                batch.set(docRef, map)
            }
            batch.commit().await()

            auditLogRepository?.log(
                action = "BULK_IMPORT_ENQUIRIES",
                details = "Bulk imported ${entities.size} student phone numbers"
            )
        } catch (e: Exception) {
            Log.w(TAG, "Offline bulk import: saved ${entities.size} entities locally, Firestore sync deferred", e)
        }

        return Result.success(entities.size)
    }

    override suspend fun logCall(
        callLog: CallLogModel,
        updateEnquiryStatus: String?,
        nextFollowUpDate: String?,
        updateEnquiryName: String?,
        updateEnquiryClass: String?
    ): Result<String> {
        val callId = callLog.id.ifBlank { UUID.randomUUID().toString() }
        val now = System.currentTimeMillis()
        val effectiveEnquiryName = updateEnquiryName?.trim()?.ifBlank { null } ?: callLog.enquiryName
        val updatedCall = callLog.copy(id = callId, enquiryName = effectiveEnquiryName, timestamp = now)

        val entity = CallLogEntity(
            id = updatedCall.id,
            enquiryId = updatedCall.enquiryId,
            enquiryName = updatedCall.enquiryName,
            phone = updatedCall.phone,
            callType = updatedCall.callType,
            outcome = updatedCall.outcome,
            notes = updatedCall.notes,
            callerStaffName = updatedCall.callerStaffName,
            callerStaffId = updatedCall.callerStaffId,
            timestamp = updatedCall.timestamp,
            isDeleted = 0
        )

        // 1. Save Call to Room
        callLogDao.upsert(entity)

        // 2. Optionally update Enquiry status, follow up date, name or class
        val hasEnquiryUpdates = updateEnquiryStatus != null ||
                nextFollowUpDate != null ||
                !updateEnquiryName.isNullOrBlank() ||
                !updateEnquiryClass.isNullOrBlank()

        if (callLog.enquiryId.isNotBlank() && hasEnquiryUpdates) {
            val existing = enquiryDao.getEnquiry(callLog.enquiryId)
            if (existing != null) {
                val newName = if (!updateEnquiryName.isNullOrBlank()) updateEnquiryName.trim() else existing.name
                val newClass = if (!updateEnquiryClass.isNullOrBlank()) updateEnquiryClass.trim() else existing.courseOrClass
                val updatedEnquiry = existing.copy(
                    name = newName,
                    courseOrClass = newClass,
                    status = updateEnquiryStatus ?: existing.status,
                    nextFollowUpDate = nextFollowUpDate ?: existing.nextFollowUpDate,
                    updatedAt = now
                )
                enquiryDao.upsert(updatedEnquiry)

                try {
                    val updates = mutableMapOf<String, Any>(
                        "updatedAt" to Timestamp(Date(now))
                    )
                    if (updateEnquiryStatus != null) updates["status"] = updateEnquiryStatus
                    if (nextFollowUpDate != null) updates["nextFollowUpDate"] = nextFollowUpDate
                    if (!updateEnquiryName.isNullOrBlank()) updates["name"] = newName
                    if (!updateEnquiryClass.isNullOrBlank()) updates["courseOrClass"] = newClass
                    firestore.collection(ENQUIRIES_COLLECTION).document(callLog.enquiryId).update(updates).await()
                } catch (e: Exception) {
                    Log.w(TAG, "Offline enquiry update on call log", e)
                }
            }
        }

        // 3. Push Call to Firestore
        try {
            val map = hashMapOf(
                "id" to updatedCall.id,
                "enquiryId" to updatedCall.enquiryId,
                "enquiryName" to updatedCall.enquiryName,
                "phone" to updatedCall.phone,
                "callType" to updatedCall.callType,
                "outcome" to updatedCall.outcome,
                "notes" to updatedCall.notes,
                "callerStaffName" to updatedCall.callerStaffName,
                "callerStaffId" to updatedCall.callerStaffId,
                "timestamp" to Timestamp(Date(updatedCall.timestamp)),
                "isDeleted" to false
            )
            firestore.collection(CALL_LOGS_COLLECTION).document(callId).set(map).await()

            auditLogRepository?.log(
                action = "LOG_CALL",
                details = "${updatedCall.callType} call with ${updatedCall.enquiryName} (${updatedCall.phone}) - Outcome: ${updatedCall.outcome}"
            )
            return Result.success(callId)
        } catch (e: Exception) {
            Log.w(TAG, "Offline call log $callId, Firestore push deferred", e)
            return Result.success(callId)
        }
    }

    override suspend fun findEnquiryByPhone(phone: String, excludeId: String?): EnquiryModel? {
        val cleanPhone = phone.filter { it.isDigit() }
        if (cleanPhone.isBlank()) return null
        val all = enquiryDao.getAllEnquiries()
        val matchedEntity = all.firstOrNull { entity ->
            val entityDigits = entity.phone.filter { it.isDigit() }
            entity.id != excludeId && (entityDigits == cleanPhone ||
                    (cleanPhone.length >= 10 && entityDigits.endsWith(cleanPhone.takeLast(10))) ||
                    (entityDigits.length >= 10 && cleanPhone.endsWith(entityDigits.takeLast(10))))
        } ?: return null
        return EnquiryModel(
            id = matchedEntity.id,
            name = matchedEntity.name,
            phone = matchedEntity.phone,
            courseOrClass = matchedEntity.courseOrClass,
            status = matchedEntity.status,
            leadSource = matchedEntity.leadSource,
            nextFollowUpDate = matchedEntity.nextFollowUpDate,
            notes = matchedEntity.notes,
            createdAt = matchedEntity.createdAt,
            updatedAt = matchedEntity.updatedAt,
            isDeleted = matchedEntity.isDeleted == 1,
            convertedStudentId = matchedEntity.convertedStudentId
        )
    }
}
