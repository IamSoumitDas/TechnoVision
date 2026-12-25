package com.soumit.technovision.ui.screens.migration

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import dagger.hilt.android.lifecycle.HiltViewModel
import java.text.SimpleDateFormat
import java.util.Locale
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import javax.inject.Inject

enum class MigrationCollection(
    val firestoreName: String,
    val title: String,
    val description: String
) {
    FEE_PAYMENTS(
        firestoreName = "fee_payments",
        title = "Fee Payments",
        description = "Backfill receivedByUid; remove studentName and matched receivedBy."
    ),
    ATTENDANCE(
        firestoreName = "attendance",
        title = "Attendance",
        description = "Backfill submittedByUid; remove submittedBy, submittedByEmail, totalPresent, totalAbsent."
    ),
    TEACHER_ATTENDANCE(
        firestoreName = "teacher_attendance",
        title = "Teacher Attendance",
        description = "Backfill verifiedByUid / rejectedByUid; remove teacherName and matched name fields."
    ),
    SYSTEM_LOGS(
        firestoreName = "system_logs",
        title = "System Logs",
        description = "Convert legacy logs to compact schema (a, by, ts, m); remove old fields."
    ),
    CALL_LOGS(
        firestoreName = "call_logs",
        title = "Call Logs",
        description = "Remove redundant id, enquiryName, and callerStaffName fields."
    ),
    STUDENTS(
        firestoreName = "students",
        title = "Students",
        description = "Remove redundant school name field (keeps schoolId and role)."
    )
}

enum class MigrationStatus {
    IDLE,
    SCANNING,
    READY,
    MIGRATING,
    DONE,
    PARTIAL,
    ERROR
}

data class UnmatchedEntry(
    val docId: String,
    val value: String,
    val timestampLabel: String
)

data class CollectionMigrationState(
    val collection: MigrationCollection,
    val status: MigrationStatus = MigrationStatus.IDLE,
    val totalDocs: Int = 0,
    val alreadyClean: Int = 0,
    val readyToMigrate: Int = 0,
    val migratedCount: Int = 0,
    val unmatchedValues: List<UnmatchedEntry> = emptyList(),
    val errorMessage: String? = null
)

data class DataMigrationUiState(
    val cards: Map<MigrationCollection, CollectionMigrationState> =
        MigrationCollection.entries.associateWith { CollectionMigrationState(it) },
    val isLoadingLookups: Boolean = false,
    val staffCount: Int = 0
)

private data class StaffLookups(
    val emailToUid: Map<String, String>,
    val nameToUid: Map<String, String>,
    val validUids: Set<String>
)

private data class PendingUpdate(
    val docId: String,
    val updates: Map<String, Any>
)

@HiltViewModel
class DataMigrationViewModel @Inject constructor(
    private val firestore: FirebaseFirestore
) : ViewModel() {

    private val _uiState = MutableStateFlow(DataMigrationUiState())
    val uiState: StateFlow<DataMigrationUiState> = _uiState.asStateFlow()

    private var cachedLookups: StaffLookups? = null
    private val pendingUpdates = mutableMapOf<MigrationCollection, List<PendingUpdate>>()

    private suspend fun getOrLoadLookups(): StaffLookups {
        cachedLookups?.let { return it }
        _uiState.update { it.copy(isLoadingLookups = true) }
        val emailToUid = mutableMapOf<String, String>()
        val nameToUid = mutableMapOf<String, String>()
        val validUids = mutableSetOf<String>()

        val staffSnap = firestore.collection("users").get().await()
        for (doc in staffSnap.documents) {
            val uid = doc.id
            validUids.add(uid)
            doc.getString("email")?.trim()?.lowercase()?.takeIf { it.isNotBlank() }?.let {
                emailToUid[it] = uid
            }
            listOf("name", "fullName", "displayName").forEach { field ->
                doc.getString(field)?.trim()?.lowercase()?.takeIf { it.isNotBlank() }?.let {
                    nameToUid[it] = uid
                }
            }
            doc.getString("uid")?.trim()?.takeIf { it.isNotBlank() }?.let { innerUid ->
                validUids.add(innerUid)
                doc.getString("email")?.trim()?.lowercase()?.takeIf { it.isNotBlank() }?.let {
                    emailToUid[it] = innerUid
                }
                listOf("name", "fullName", "displayName").forEach { field ->
                    doc.getString(field)?.trim()?.lowercase()?.takeIf { it.isNotBlank() }?.let {
                        nameToUid[it] = innerUid
                    }
                }
            }
        }

        // Backup lookup from system_logs: extract "(by Name)" / "(Verified by Name)" + performedBy email/uid
        val byNameRegex = Regex("\\((?:verified\\s+)?by\\s+([^)]+)\\)", RegexOption.IGNORE_CASE)
        try {
            val logsSnap = firestore.collection("system_logs").get().await()
            for (logDoc in logsSnap.documents) {
                val details = logDoc.getString("details").orEmpty()
                val match = byNameRegex.find(details) ?: continue
                val name = match.groupValues[1].trim().lowercase()
                if (name.isBlank() || name in nameToUid) continue

                val uidFromLog = logDoc.getString("performedByUid")?.trim()?.takeIf { it in validUids }
                    ?: logDoc.getString("performedBy")?.trim()?.lowercase()?.let { emailToUid[it] }
                if (uidFromLog != null) {
                    nameToUid[name] = uidFromLog
                }
            }
        } catch (_: Exception) {
            // Optional fallback lookup; ignore if logs can't be read
        }

        val lookups = StaffLookups(emailToUid, nameToUid, validUids)
        cachedLookups = lookups
        _uiState.update { it.copy(isLoadingLookups = false, staffCount = validUids.size) }
        return lookups
    }

    private fun formatTimestamp(doc: DocumentSnapshot): String {
        val ts = doc.getTimestamp("timestamp") ?: doc.getTimestamp("updatedAt") ?: return "No timestamp"
        val formatter = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault())
        return formatter.format(ts.toDate())
    }

    private fun resolveUid(raw: String?, lookups: StaffLookups): String? {
        val value = raw?.trim().orEmpty()
        if (value.isBlank()) return null
        if (value in lookups.validUids) return value
        val lower = value.lowercase()
        return lookups.emailToUid[lower] ?: lookups.nameToUid[lower]
    }

    fun scan(collection: MigrationCollection) {
        viewModelScope.launch {
            updateCard(collection) {
                it.copy(status = MigrationStatus.SCANNING, errorMessage = null, migratedCount = 0)
            }
            try {
                val lookups = getOrLoadLookups()
                val snapshot = firestore.collection(collection.firestoreName).get().await()
                val ops = mutableListOf<PendingUpdate>()
                val unmatched = mutableListOf<UnmatchedEntry>()
                var cleanCount = 0

                for (doc in snapshot.documents) {
                    val result = buildUpdateForDoc(collection, doc, lookups)
                    unmatched.addAll(result.unmatched)
                    if (result.updates.isEmpty()) {
                        cleanCount++
                    } else {
                        ops.add(PendingUpdate(doc.id, result.updates))
                    }
                }

                pendingUpdates[collection] = ops
                val nextStatus = when {
                    ops.isNotEmpty() -> MigrationStatus.READY
                    unmatched.isNotEmpty() -> MigrationStatus.PARTIAL
                    else -> MigrationStatus.DONE
                }
                updateCard(collection) {
                    it.copy(
                        status = nextStatus,
                        totalDocs = snapshot.size(),
                        alreadyClean = cleanCount,
                        readyToMigrate = ops.size,
                        unmatchedValues = unmatched
                    )
                }
            } catch (e: Exception) {
                updateCard(collection) {
                    it.copy(
                        status = MigrationStatus.ERROR,
                        errorMessage = e.localizedMessage ?: "Scan failed"
                    )
                }
            }
        }
    }

    fun migrate(collection: MigrationCollection) {
        val ops = pendingUpdates[collection].orEmpty()
        if (ops.isEmpty()) return

        viewModelScope.launch {
            updateCard(collection) {
                it.copy(status = MigrationStatus.MIGRATING, errorMessage = null)
            }
            try {
                var committed = 0
                for (chunk in ops.chunked(400)) {
                    val batch = firestore.batch()
                    for (op in chunk) {
                        val ref = firestore.collection(collection.firestoreName).document(op.docId)
                        batch.update(ref, op.updates)
                    }
                    batch.commit().await()
                    committed += chunk.size
                    updateCard(collection) { it.copy(migratedCount = committed) }
                }

                pendingUpdates.remove(collection)
                updateCard(collection) {
                    it.copy(
                        status = if (it.unmatchedValues.isEmpty()) MigrationStatus.DONE else MigrationStatus.PARTIAL,
                        readyToMigrate = 0,
                        alreadyClean = it.alreadyClean + committed,
                        migratedCount = committed
                    )
                }
            } catch (e: Exception) {
                updateCard(collection) {
                    it.copy(
                        status = MigrationStatus.ERROR,
                        errorMessage = e.localizedMessage ?: "Migration failed"
                    )
                }
            }
        }
    }

    private data class DocPlan(
        val updates: Map<String, Any>,
        val unmatched: List<UnmatchedEntry>
    )

    private fun buildUpdateForDoc(
        collection: MigrationCollection,
        doc: DocumentSnapshot,
        lookups: StaffLookups
    ): DocPlan {
        val updates = mutableMapOf<String, Any>()
        val unmatched = mutableListOf<UnmatchedEntry>()
        val tsLabel by lazy { formatTimestamp(doc) }

        when (collection) {
            MigrationCollection.FEE_PAYMENTS -> {
                if (!doc.contains("isDeleted")) {
                    updates["isDeleted"] = false
                }
                if (doc.contains("paymentMethod")) {
                    updates["paymentMethod"] = FieldValue.delete()
                }
                val hasStudentId = !doc.getString("studentId").isNullOrBlank()
                if (hasStudentId && doc.contains("studentName")) {
                    updates["studentName"] = FieldValue.delete()
                }
                val existingUid = doc.getString("receivedByUid")?.takeIf { it.isNotBlank() }
                val legacyReceivedBy = doc.getString("receivedBy")
                if (existingUid != null) {
                    if (doc.contains("receivedBy")) updates["receivedBy"] = FieldValue.delete()
                } else if (!legacyReceivedBy.isNullOrBlank()) {
                    val resolved = resolveUid(legacyReceivedBy, lookups)
                    if (resolved != null) {
                        updates["receivedByUid"] = resolved
                        updates["receivedBy"] = FieldValue.delete()
                    } else {
                        unmatched.add(UnmatchedEntry(doc.id, legacyReceivedBy, tsLabel))
                    }
                }
            }

            MigrationCollection.ATTENDANCE -> {
                val existingUid = doc.getString("submittedByUid")?.takeIf { it.isNotBlank() }
                val legacyEmail = doc.getString("submittedByEmail")
                val legacyName = doc.getString("submittedBy")
                val resolvedUid = existingUid
                    ?: resolveUid(legacyEmail, lookups)
                    ?: resolveUid(legacyName, lookups)

                if (resolvedUid != null) {
                    if (existingUid == null) updates["submittedByUid"] = resolvedUid
                    if (doc.contains("submittedBy")) updates["submittedBy"] = FieldValue.delete()
                    if (doc.contains("submittedByEmail")) updates["submittedByEmail"] = FieldValue.delete()
                } else if (!legacyName.isNullOrBlank() || !legacyEmail.isNullOrBlank()) {
                    val label = legacyEmail?.takeIf { it.isNotBlank() } ?: legacyName.orEmpty()
                    unmatched.add(UnmatchedEntry(doc.id, label, tsLabel))
                }
                if (doc.contains("totalPresent")) updates["totalPresent"] = FieldValue.delete()
                if (doc.contains("totalAbsent")) updates["totalAbsent"] = FieldValue.delete()
            }

            MigrationCollection.TEACHER_ATTENDANCE -> {
                if (!doc.contains("isDeleted")) {
                    updates["isDeleted"] = false
                }
                val hasTeacherId = !doc.getString("teacherId").isNullOrBlank()
                if (hasTeacherId && doc.contains("teacherName")) {
                    updates["teacherName"] = FieldValue.delete()
                }
                val existingVerifiedUid = doc.getString("verifiedByUid")?.takeIf { it.isNotBlank() }
                val legacyVerifiedBy = doc.getString("verifiedBy")
                if (existingVerifiedUid != null) {
                    if (doc.contains("verifiedBy")) updates["verifiedBy"] = FieldValue.delete()
                } else if (!legacyVerifiedBy.isNullOrBlank()) {
                    val resolved = resolveUid(legacyVerifiedBy, lookups)
                    if (resolved != null) {
                        updates["verifiedByUid"] = resolved
                        updates["verifiedBy"] = FieldValue.delete()
                    } else {
                        unmatched.add(UnmatchedEntry(doc.id, legacyVerifiedBy, tsLabel))
                    }
                }
                val existingRejectedUid = doc.getString("rejectedByUid")?.takeIf { it.isNotBlank() }
                val legacyRejectedBy = doc.getString("rejectedBy")
                if (existingRejectedUid != null) {
                    if (doc.contains("rejectedBy")) updates["rejectedBy"] = FieldValue.delete()
                } else if (!legacyRejectedBy.isNullOrBlank()) {
                    val resolved = resolveUid(legacyRejectedBy, lookups)
                    if (resolved != null) {
                        updates["rejectedByUid"] = resolved
                        updates["rejectedBy"] = FieldValue.delete()
                    } else {
                        unmatched.add(UnmatchedEntry(doc.id, legacyRejectedBy, tsLabel))
                    }
                }
            }

            MigrationCollection.SYSTEM_LOGS -> {
                val alreadyCompact = doc.contains("a") && doc.contains("by") && doc.contains("ts") &&
                    !doc.contains("action") && !doc.contains("details") && !doc.contains("performedBy")
                if (!alreadyCompact) {
                    val legacyAction = doc.getString("action").orEmpty()
                    val code = when (legacyAction) {
                        "Payment Recorded" -> "FEE_ADD"
                        "Payment Receipt Deleted" -> "FEE_DEL"
                        "Batch Attendance Saved" -> "ATT_SAVED"
                        "Faculty Attendance Requested" -> "TATT_REQ"
                        "Attendance Verified" -> "TATT_OK"
                        "Attendance Rejected" -> "TATT_NO"
                        "Student Enrolled" -> "STU_ADD"
                        "Student Profile Updated" -> "STU_EDIT"
                        "Student Deleted" -> "STU_DEL"
                        "Session End Completed" -> "SESSION_END"
                        "Staff Added" -> "STAFF_ADD"
                        "Staff Updated" -> "STAFF_EDIT"
                        "Staff Deleted" -> "STAFF_DEL"
                        "CREATE_ENQUIRY" -> "ENQ_ADD"
                        "UPDATE_ENQUIRY" -> "ENQ_EDIT"
                        "DELETE_ENQUIRY" -> "ENQ_DEL"
                        "CONVERT_ENQUIRY" -> "ENQ_CONVERT"
                        "BULK_DELETE_ENQUIRIES" -> "ENQ_BULK_DEL"
                        "BULK_IMPORT_ENQUIRIES" -> "ENQ_IMPORT"
                        "LOG_CALL" -> "CALL_LOG"
                        "BULK_DELETE_CALL_LOGS" -> "CALL_BULK_DEL"
                        else -> doc.getString("a") ?: legacyAction.ifBlank { "LOG" }
                    }
                    val existingUid = doc.getString("by")?.takeIf { it.isNotBlank() }
                        ?: doc.getString("performedByUid")?.takeIf { it.isNotBlank() }
                    val legacyActor = doc.getString("performedBy")
                    val resolvedBy = existingUid ?: when {
                        legacyActor.isNullOrBlank() -> "System"
                        legacyActor.equals("System", ignoreCase = true) -> "System"
                        else -> resolveUid(legacyActor, lookups)
                    }
                    if (resolvedBy != null) {
                        updates["a"] = code
                        updates["by"] = resolvedBy
                        doc.getTimestamp("timestamp")?.let { updates["ts"] = it }
                        if (doc.contains("action")) updates["action"] = FieldValue.delete()
                        if (doc.contains("details")) updates["details"] = FieldValue.delete()
                        if (doc.contains("performedBy")) updates["performedBy"] = FieldValue.delete()
                        if (doc.contains("performedByUid")) updates["performedByUid"] = FieldValue.delete()
                        if (doc.contains("timestamp")) updates["timestamp"] = FieldValue.delete()
                    } else if (!legacyActor.isNullOrBlank()) {
                        unmatched.add(UnmatchedEntry(doc.id, legacyActor, tsLabel))
                    }
                }
            }

            MigrationCollection.CALL_LOGS -> {
                if (doc.contains("id")) updates["id"] = FieldValue.delete()
                if (!doc.getString("enquiryId").isNullOrBlank() && doc.contains("enquiryName")) {
                    updates["enquiryName"] = FieldValue.delete()
                }
                if (!doc.getString("callerStaffId").isNullOrBlank() && doc.contains("callerStaffName")) {
                    updates["callerStaffName"] = FieldValue.delete()
                }
            }

            MigrationCollection.STUDENTS -> {
                if (!doc.getString("schoolId").isNullOrBlank() && doc.contains("school")) {
                    updates["school"] = FieldValue.delete()
                }
            }
        }

        if (updates.isNotEmpty() && collection != MigrationCollection.SYSTEM_LOGS) {
            updates["updatedAt"] = FieldValue.serverTimestamp()
        }
        return DocPlan(updates, unmatched)
    }

    private fun updateCard(
        collection: MigrationCollection,
        transform: (CollectionMigrationState) -> CollectionMigrationState
    ) {
        _uiState.update { state ->
            val current = state.cards[collection] ?: CollectionMigrationState(collection)
            state.copy(cards = state.cards + (collection to transform(current)))
        }
    }
}
