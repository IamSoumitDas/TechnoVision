package com.soumit.technovision.data.repository

import android.util.Log
import com.google.firebase.Timestamp
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import com.soumit.technovision.data.local.room.CallLogDao
import com.soumit.technovision.data.local.room.CallLogEntity
import com.soumit.technovision.data.local.room.EnquiryDao
import com.soumit.technovision.data.local.room.EnquiryEntity
import com.soumit.technovision.data.model.CallLogModel
import com.soumit.technovision.data.model.EnquiryModel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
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
    suspend fun hardDeleteEnquiries(enquiryIds: List<String>): Result<Int> = Result.success(0)
    suspend fun hardDeleteCallLogs(callLogIds: List<String>): Result<Int> = Result.success(0)
    suspend fun findEnquiryByPhone(phone: String, excludeId: String? = null): EnquiryModel?
}

class FirestoreEnquiryRepository(
    private val firestore: FirebaseFirestore = FirebaseFirestore.getInstance(),
    private val enquiryDao: EnquiryDao,
    private val callLogDao: CallLogDao,
    private val auditLogRepository: AuditLogRepository? = null
) : EnquiryRepository {

    companion object {
        private const val TAG = "EnquiryRepository"
        private const val ENQUIRIES_COLLECTION = "enquiries"
        private const val CALL_LOGS_COLLECTION = "call_logs"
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
                    convertedStudentId = entity.convertedStudentId,
                    folderName = entity.folderName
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
            convertedStudentId = updatedEnquiry.convertedStudentId,
            folderName = updatedEnquiry.folderName
        )

        // 1. Save to Room immediately
        enquiryDao.upsert(entity)

        // 2. Push to Firestore (bounded wait so offline persistence doesn't block UI)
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
                "createdAt" to if (enquiry.id.isBlank()) FieldValue.serverTimestamp() else Timestamp(Date(updatedEnquiry.createdAt)),
                "updatedAt" to FieldValue.serverTimestamp(),
                "isDeleted" to updatedEnquiry.isDeleted,
                "convertedStudentId" to updatedEnquiry.convertedStudentId,
                "folderName" to updatedEnquiry.folderName
            )
            val task = firestore.collection(ENQUIRIES_COLLECTION).document(enquiryId).set(map, SetOptions.merge())
            if (isNetworkOnline()) {
                kotlinx.coroutines.withTimeoutOrNull(2500L) { task.await() }
            }

            auditLogRepository?.log(
                action = if (enquiry.id.isBlank()) {
                    com.soumit.technovision.data.model.AuditAction.ENQ_ADD
                } else {
                    com.soumit.technovision.data.model.AuditAction.ENQ_EDIT
                },
                targetId = enquiryId,
                meta = mapOf("status" to updatedEnquiry.status)
            )
            return Result.success(enquiryId)
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Offline save for enquiry $enquiryId, Firestore push deferred", e)
            return Result.success(enquiryId)
        }
    }

    override suspend fun deleteEnquiry(enquiryId: String, enquiryName: String): Result<Unit> {
        val now = System.currentTimeMillis()
        enquiryDao.markDeleted(enquiryId, now)
        try {
            val purgeAt = Timestamp(Date(now + 30L * 24 * 60 * 60 * 1000)) // 30 days tombstone
            val task = firestore.collection(ENQUIRIES_COLLECTION).document(enquiryId).set(
                mapOf(
                    "isDeleted" to true,
                    "updatedAt" to FieldValue.serverTimestamp(),
                    "purgeAt" to purgeAt
                ),
                SetOptions.merge()
            )
            if (isNetworkOnline()) {
                kotlinx.coroutines.withTimeoutOrNull(2500L) { task.await() }
            }
            auditLogRepository?.log(
                action = com.soumit.technovision.data.model.AuditAction.ENQ_DEL,
                targetId = enquiryId
            )
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Offline deletion for enquiry $enquiryId", e)
        }
        return Result.success(Unit)
    }

    override suspend fun hardDeleteEnquiries(enquiryIds: List<String>): Result<Int> {
        if (enquiryIds.isEmpty()) return Result.success(0)
        val now = System.currentTimeMillis()
        val purgeAt = Timestamp(Date(now + 24L * 60 * 60 * 1000)) // Tombstone propagated to other devices, purged by TTL
        enquiryIds.forEach { id ->
            enquiryDao.markDeleted(id, now)
        }
        return try {
            val tombstone = mapOf(
                "isDeleted" to true,
                "updatedAt" to FieldValue.serverTimestamp(),
                "purgeAt" to purgeAt
            )
            enquiryIds.chunked(500).forEach { chunk ->
                val batch = firestore.batch()
                chunk.forEach { id ->
                    batch.set(
                        firestore.collection(ENQUIRIES_COLLECTION).document(id),
                        tombstone,
                        SetOptions.merge()
                    )
                }
                val task = batch.commit()
                if (isNetworkOnline()) {
                    kotlinx.coroutines.withTimeoutOrNull(3000L) { task.await() }
                }
            }
            auditLogRepository?.log(
                action = com.soumit.technovision.data.model.AuditAction.ENQ_BULK_DEL,
                meta = mapOf("n" to enquiryIds.size)
            )
            Result.success(enquiryIds.size)
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Offline or partial bulk delete for enquiries", e)
            Result.success(enquiryIds.size)
        }
    }

    override suspend fun hardDeleteCallLogs(callLogIds: List<String>): Result<Int> {
        if (callLogIds.isEmpty()) return Result.success(0)
        val now = System.currentTimeMillis()
        val purgeAt = Timestamp(Date(now + 24L * 60 * 60 * 1000)) // Tombstone propagated to other devices, purged by TTL
        callLogIds.forEach { id ->
            callLogDao.markDeleted(id)
        }
        return try {
            val tombstone = mapOf(
                "isDeleted" to true,
                "updatedAt" to FieldValue.serverTimestamp(),
                "purgeAt" to purgeAt
            )
            callLogIds.chunked(500).forEach { chunk ->
                val batch = firestore.batch()
                chunk.forEach { id ->
                    batch.set(
                        firestore.collection(CALL_LOGS_COLLECTION).document(id),
                        tombstone,
                        SetOptions.merge()
                    )
                }
                val task = batch.commit()
                if (isNetworkOnline()) {
                    kotlinx.coroutines.withTimeoutOrNull(3000L) { task.await() }
                }
            }
            auditLogRepository?.log(
                action = com.soumit.technovision.data.model.AuditAction.CALL_BULK_DEL,
                meta = mapOf("n" to callLogIds.size)
            )
            Result.success(callLogIds.size)
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Offline or partial bulk delete for call logs", e)
            Result.success(callLogIds.size)
        }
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
            val task = firestore.collection(ENQUIRIES_COLLECTION).document(enquiryId).set(
                hashMapOf(
                    "id" to updated.id,
                    "name" to updated.name,
                    "phone" to updated.phone,
                    "courseOrClass" to updated.courseOrClass,
                    "leadSource" to updated.leadSource,
                    "notes" to updated.notes,
                    "status" to "Admitted",
                    "convertedStudentId" to studentId,
                    "nextFollowUpDate" to "",
                    "updatedAt" to FieldValue.serverTimestamp()
                ),
                SetOptions.merge()
            )
            if (isNetworkOnline()) {
                kotlinx.coroutines.withTimeoutOrNull(2500L) { task.await() }
            }
            auditLogRepository?.log(
                action = com.soumit.technovision.data.model.AuditAction.ENQ_CONVERT,
                targetId = studentId,
                meta = mapOf("enqId" to enquiryId)
            )
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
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
                convertedStudentId = null,
                folderName = enquiry.folderName
            )
        }

        // 1. Bulk insert in Room
        enquiryDao.upsertAll(entities)

        // 2. Batch commit to Firestore (chunked under 500-op Firestore batch limit)
        try {
            val online = isNetworkOnline()
            entities.chunked(450).forEach { chunk ->
                val batch = firestore.batch()
                chunk.forEach { entity ->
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
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                        "isDeleted" to false,
                        "convertedStudentId" to null,
                        "folderName" to entity.folderName
                    )
                    batch.set(docRef, map)
                }
                val task = batch.commit()
                if (online) {
                    kotlinx.coroutines.withTimeoutOrNull(4000L) { task.await() }
                }
            }

            auditLogRepository?.log(
                action = com.soumit.technovision.data.model.AuditAction.ENQ_IMPORT,
                meta = mapOf("n" to entities.size)
            )
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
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

        val online = isNetworkOnline()

        // 2. Optionally update Enquiry status, follow up date, name or class
        val hasEnquiryUpdates = updateEnquiryStatus != null ||
                nextFollowUpDate != null ||
                !updateEnquiryName.isNullOrBlank() ||
                !updateEnquiryClass.isNullOrBlank()

        var enquiryUpdates: Pair<String, Map<String, Any>>? = null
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
                enquiryUpdates = callLog.enquiryId to mapOf(
                    "id" to updatedEnquiry.id,
                    "name" to newName,
                    "phone" to updatedEnquiry.phone,
                    "courseOrClass" to newClass,
                    "status" to updatedEnquiry.status,
                    "leadSource" to updatedEnquiry.leadSource,
                    "nextFollowUpDate" to updatedEnquiry.nextFollowUpDate,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            }
        }

        // 3. Push Call (and Enquiry update atomically) to Firestore
        try {
            val map = hashMapOf(
                "enquiryId" to updatedCall.enquiryId,
                "phone" to updatedCall.phone,
                "callType" to updatedCall.callType,
                "outcome" to updatedCall.outcome,
                "notes" to updatedCall.notes,
                "callerStaffId" to updatedCall.callerStaffId,
                "timestamp" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
                "isDeleted" to false
            )
            val batch = firestore.batch()
            batch.set(firestore.collection(CALL_LOGS_COLLECTION).document(callId), map)
            if (enquiryUpdates != null) {
                batch.set(
                    firestore.collection(ENQUIRIES_COLLECTION).document(enquiryUpdates.first),
                    enquiryUpdates.second,
                    SetOptions.merge()
                )
            }
            val task = batch.commit()
            if (online) {
                kotlinx.coroutines.withTimeoutOrNull(2500L) { task.await() }
            }

            auditLogRepository?.log(
                action = com.soumit.technovision.data.model.AuditAction.CALL_LOG,
                targetId = updatedCall.enquiryId,
                meta = mapOf("type" to updatedCall.callType, "out" to updatedCall.outcome)
            )
            return Result.success(callId)
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Offline call log $callId, Firestore push deferred", e)
            return Result.success(callId)
        }
    }

    private fun isNetworkOnline(): Boolean {
        return com.soumit.technovision.TechnoVisionApplication.instance
            ?.container?.networkMonitor?.isOnline?.value ?: true
    }

    override suspend fun findEnquiryByPhone(phone: String, excludeId: String?): EnquiryModel? {
        val cleanPhone = phone.filter { it.isDigit() }
        if (cleanPhone.isBlank()) return null
        val all = enquiryDao.getAllEnquiries()
        val matchedEntity = all.firstOrNull { entity ->
            val entityDigits = entity.phone.filter { it.isDigit() }
            entity.isDeleted == 0 && entity.id != excludeId && (entityDigits == cleanPhone ||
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
            convertedStudentId = matchedEntity.convertedStudentId,
            folderName = matchedEntity.folderName
        )
    }
}
