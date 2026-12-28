package com.soumit.technovision.data.repository

import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import java.util.Date
import com.soumit.technovision.TechnoVisionApplication
import com.soumit.technovision.data.local.DeltaSyncManager
import com.soumit.technovision.data.local.LocalDatabase
import com.soumit.technovision.data.model.StudentModel
import com.soumit.technovision.util.getSafeLong
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

enum class SessionEndOutcome {
    PROMOTE_CONTINUING,
    PROMOTE_WITH_BREAK,
    COMPLETE,
    DROP_OUT
}

data class SessionEndAction(
    val student: StudentModel,
    val outcome: SessionEndOutcome,
    val nextClass: String = student.studentClass,
    val nextSessionYear: String = "",
    val sessionStartDate: String = "",
    val sessionEndDate: String = "",
    val carryForwardDue: Long = 0L
)

data class SessionHistoryEntry(
    val id: String = "",
    val sessionYear: String = "",
    val sessionCycle: String = "",
    val school: String = "",
    val studentClass: String = "",
    val outcome: String = "",
    val nextClass: String = "",
    val nextSessionYear: String = "",
    val carryForwardDue: Long = 0L,
    val paidInSession: Long = 0L,
    val sessionEndDate: String = "",
    val endedAt: Long = 0L
)

interface StudentRepository {
    fun getStudentsStream(): Flow<List<StudentModel>>
    suspend fun getStudentsOnce(): Result<List<StudentModel>>
    fun getStudentStream(studentId: String): Flow<StudentModel?>
    suspend fun getStudent(studentId: String): Result<StudentModel>
    suspend fun enrollStudent(student: StudentModel): Result<String>
    suspend fun updateStudent(student: StudentModel): Result<Unit>
    suspend fun deleteStudent(studentId: String, fullName: String): Result<Unit>
    suspend fun markStudentDroppedOut(studentId: String, dropoutDate: String, reason: String): Result<Unit>
    suspend fun reactivateStudent(studentId: String): Result<Unit>
    suspend fun processSessionEndBatch(actions: List<SessionEndAction>): Result<Int>
    suspend fun getSessionHistory(studentId: String): Result<List<SessionHistoryEntry>> = Result.success(emptyList())
    suspend fun prewarm(): Result<Unit> = Result.success(Unit)
}

@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
class FirestoreStudentRepository(
    private val firestore: FirebaseFirestore = FirebaseFirestore.getInstance(),
    private val localDb: LocalDatabase? = null,
    private val syncManager: DeltaSyncManager? = null,
    private val schoolRepository: SchoolRepository? = null
) : StudentRepository {

    private val db: LocalDatabase?
        get() = localDb ?: TechnoVisionApplication.instance?.container?.localDatabase

    private val repositoryScope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    private val _studentsFlow = MutableStateFlow<List<StudentModel>>(emptyList())
    private val _isLoaded = MutableStateFlow(false)

    init {
        repositoryScope.launch {
            val database = db
            if (database != null) {
                val schoolsMapFlow = schoolRepository?.schoolsByIdFlow ?: flowOf(emptyMap())
                combine(database.studentsFlow, schoolsMapFlow) { students, schoolsById ->
                    students.map { student ->
                        resolveSchool(student, schoolsById)
                    }
                }.collect { resolvedStudents ->
                    _studentsFlow.value = resolvedStudents
                    _isLoaded.value = true
                }
            } else {
                _isLoaded.value = true
            }
        }
    }

    private fun resolveSchool(
        student: StudentModel,
        schoolsById: Map<String, com.soumit.technovision.data.model.SchoolModel>? = null
    ): StudentModel {
        val school = if (schoolsById != null) {
            schoolsById[student.schoolId.trim()]
        } else {
            schoolRepository?.resolveSchool(student.schoolId)
        }
        return if (school != null) {
            student.copy(
                school = school.name,
                sessionCycle = school.sessionCycle
            )
        } else {
            student
        }
    }

    override suspend fun prewarm(): Result<Unit> {
        val database = db
        if (database != null) {
            val cached = database.getAllStudents()
            if (cached.isNotEmpty()) {
                _studentsFlow.value = cached.map { resolveSchool(it) }
                _isLoaded.value = true
            }
        }
        return Result.success(Unit)
    }

    override fun getStudentsStream(): Flow<List<StudentModel>> {
        if (db == null) {
            return callbackFlow {
                val subscription = firestore.collection("students")
                    .orderBy("fullName", Query.Direction.ASCENDING)
                    .addSnapshotListener { snapshot, error ->
                        if (error != null) {
                            close(error)
                            return@addSnapshotListener
                        }
                        if (snapshot != null) {
                            val students = snapshot.documents
                                .filter { it.getBoolean("isDeleted") != true }
                                .map { doc -> parseStudent(doc) }
                            trySend(students)
                        }
                    }
                awaitClose { subscription.remove() }
            }
        }
        return _isLoaded.filter { it }.flatMapLatest { _studentsFlow }
    }

    override suspend fun getStudentsOnce(): Result<List<StudentModel>> {
        val inMemory = _studentsFlow.value
        if (inMemory.isNotEmpty()) {
            return Result.success(inMemory)
        }
        val database = db
        if (database != null) {
            val localList = database.getAllStudents()
            if (localList.isNotEmpty()) {
                return Result.success(localList.map { resolveSchool(it) })
            }
        }
        return try {
            val snapshot = firestore.collection("students")
                .orderBy("fullName", Query.Direction.ASCENDING)
                .get()
                .await()
            val list = snapshot.documents
                .filter { it.getBoolean("isDeleted") != true }
                .map { doc -> parseStudent(doc) }
            Result.success(list)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override fun getStudentStream(studentId: String): Flow<StudentModel?> {
        if (studentId.isBlank()) return flowOf(null)

        if (db == null) {
            return callbackFlow {
                val subscription = firestore.collection("students").document(studentId)
                    .addSnapshotListener { doc, error ->
                        if (error != null) {
                            close(error)
                            return@addSnapshotListener
                        }
                        if (doc != null && doc.exists() && doc.getBoolean("isDeleted") != true) {
                            trySend(parseStudent(doc))
                        } else {
                            trySend(null)
                        }
                    }
                awaitClose { subscription.remove() }
            }
        }
        return _isLoaded.filter { it }.flatMapLatest {
            _studentsFlow.map { list -> list.find { it.id == studentId } }
        }
    }

    override suspend fun getStudent(studentId: String): Result<StudentModel> {
        val inMemory = _studentsFlow.value.find { it.id == studentId }
        if (inMemory != null) {
            return Result.success(inMemory)
        }
        val local = db?.getStudent(studentId)
        if (local != null) {
            return Result.success(resolveSchool(local))
        }
        return try {
            val doc = firestore.collection("students").document(studentId).get().await()
            if (doc.exists() && doc.getBoolean("isDeleted") != true) {
                val student = parseStudent(doc)
                db?.upsertStudent(student)
                Result.success(student)
            } else {
                Result.failure(NoSuchElementException("Student record not found."))
            }
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun enrollStudent(student: StudentModel): Result<String> {
        return try {
            val newStudentId = firestore.collection("students").document().id
            val nowMs = System.currentTimeMillis()
            val serverNow = com.google.firebase.firestore.FieldValue.serverTimestamp()
            val data = hashMapOf(
                "fullName" to student.fullName.trim(),
                "studentClass" to student.studentClass.trim(),
                "schoolId" to student.schoolId.trim(),
                "dob" to student.dob.trim(),
                "gender" to student.gender.trim(),
                "admissionDate" to student.admissionDate.trim(),
                "fatherName" to student.fatherName.trim(),
                "motherName" to student.motherName.trim(),
                "monthlyInstallment" to student.monthlyInstallment,
                "phone" to student.phone.trim(),
                "altPhone" to student.altPhone.trim(),
                "email" to student.email.trim(),
                "batchTimeSlot" to student.batchTimeSlot.trim(),
                "weeklySchedule" to student.weeklySchedule,
                "status" to com.soumit.technovision.data.model.StudentStatus.ACTIVE.name,
                "totalPaid" to 0L,
                "isDeleted" to false,
                "updatedAt" to serverNow,
                "createdAt" to serverNow
            )
            firestore.collection("students").document(newStudentId).set(data).await()

            val enrolled = student.copy(id = newStudentId, totalPaid = 0L)
            db?.upsertStudent(enrolled, nowMs)
            _studentsFlow.value = (listOf(enrolled) + _studentsFlow.value.filter { it.id != newStudentId })
                .sortedBy { it.fullName.lowercase() }

            Result.success(newStudentId)
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun updateStudent(student: StudentModel): Result<Unit> {
        return try {
            val nowMs = System.currentTimeMillis()
            val data = hashMapOf(
                "fullName" to student.fullName.trim(),
                "studentClass" to student.studentClass.trim(),
                "schoolId" to student.schoolId.trim(),
                "dob" to student.dob.trim(),
                "gender" to student.gender.trim(),
                "admissionDate" to student.admissionDate.trim(),
                "fatherName" to student.fatherName.trim(),
                "motherName" to student.motherName.trim(),
                "monthlyInstallment" to student.monthlyInstallment,
                "phone" to student.phone.trim(),
                "altPhone" to student.altPhone.trim(),
                "email" to student.email.trim(),
                "batchTimeSlot" to student.batchTimeSlot.trim(),
                "weeklySchedule" to student.weeklySchedule,
                "status" to student.status,
                "statusUpdatedAt" to student.statusUpdatedAt,
                "sessionYear" to student.sessionYear.trim(),
                "sessionStartDate" to student.sessionStartDate.trim(),
                "dropoutDate" to student.dropoutDate.trim(),
                "dropoutReason" to student.dropoutReason.trim(),
                "sessionEndDate" to student.sessionEndDate.trim(),
                "previousSessionDue" to student.previousSessionDue,
                "updatedAt" to com.google.firebase.firestore.FieldValue.serverTimestamp()
            )
            firestore.collection("students").document(student.id)
                .set(data, com.google.firebase.firestore.SetOptions.merge())
                .await()

            val existingLocal = db?.getStudent(student.id)
            val resolvedStudent = student.copy(
                totalPaid = existingLocal?.totalPaid ?: student.totalPaid,
                currentSessionPaid = existingLocal?.currentSessionPaid ?: student.currentSessionPaid
            )
            db?.upsertStudent(resolvedStudent, nowMs, forceTotalPaid = true)
            _studentsFlow.value = _studentsFlow.value.map {
                if (it.id == resolvedStudent.id) resolvedStudent else it
            }

            Result.success(Unit)
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun deleteStudent(studentId: String, fullName: String): Result<Unit> {
        return try {
            val nowMs = System.currentTimeMillis()
            val purgeAt = Timestamp(Date(nowMs + 30L * 24 * 60 * 60 * 1000)) // 30 days tombstone
            val updates = mapOf(
                "isDeleted" to true,
                "updatedAt" to com.google.firebase.firestore.FieldValue.serverTimestamp(),
                "purgeAt" to purgeAt
            )
            firestore.collection("students").document(studentId)
                .set(updates, com.google.firebase.firestore.SetOptions.merge())
                .await()

            db?.markStudentDeleted(studentId, nowMs)
            _studentsFlow.value = _studentsFlow.value.filter { it.id != studentId }

            Result.success(Unit)
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun parseStudent(doc: DocumentSnapshot): StudentModel {
        val rawSchoolId = doc.getString("schoolId") ?: ""
        val matchedSchool = schoolRepository?.resolveSchool(rawSchoolId)
        val resolvedSchoolName = matchedSchool?.name
            ?: doc.getString("school")
            ?: rawSchoolId
        val resolvedSessionCycle = matchedSchool?.sessionCycle
            ?: com.soumit.technovision.data.model.SessionCycle.APR_MAR.name
        return StudentModel(
            id = doc.id,
            fullName = doc.getString("fullName") ?: "",
            studentClass = doc.getString("studentClass") ?: "",
            schoolId = rawSchoolId,
            school = resolvedSchoolName,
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
            weeklySchedule = parseWeeklySchedule(doc.get("weeklySchedule")),
            totalPaid = doc.getSafeLong("totalPaid", 0L),
            status = doc.getString("status") ?: com.soumit.technovision.data.model.StudentStatus.ACTIVE.name,
            statusUpdatedAt = doc.getSafeLong("statusUpdatedAt", 0L),
            sessionCycle = resolvedSessionCycle,
            sessionYear = doc.getString("sessionYear") ?: "",
            sessionStartDate = doc.getString("sessionStartDate") ?: "",
            dropoutDate = doc.getString("dropoutDate") ?: "",
            dropoutReason = doc.getString("dropoutReason") ?: "",
            sessionEndDate = doc.getString("sessionEndDate") ?: "",
            previousSessionDue = doc.getSafeLong("previousSessionDue", 0L),
            currentSessionPaid = doc.getSafeLong("currentSessionPaid", 0L)
        )
    }

    override suspend fun markStudentDroppedOut(
        studentId: String,
        dropoutDate: String,
        reason: String
    ): Result<Unit> {
        return try {
            val nowMs = System.currentTimeMillis()
            val updates = mapOf(
                "status" to com.soumit.technovision.data.model.StudentStatus.DROPPED_OUT.name,
                "statusUpdatedAt" to nowMs,
                "dropoutDate" to dropoutDate.trim(),
                "dropoutReason" to reason.trim(),
                "updatedAt" to com.google.firebase.firestore.FieldValue.serverTimestamp()
            )
            firestore.collection("students").document(studentId).update(updates).await()

            val existing = db?.getStudent(studentId) ?: _studentsFlow.value.find { it.id == studentId }
            if (existing != null) {
                val updated = existing.copy(
                    status = com.soumit.technovision.data.model.StudentStatus.DROPPED_OUT.name,
                    statusUpdatedAt = nowMs,
                    dropoutDate = dropoutDate.trim(),
                    dropoutReason = reason.trim()
                )
                db?.upsertStudent(updated, nowMs)
                _studentsFlow.value = _studentsFlow.value.map { if (it.id == studentId) updated else it }
            }
            Result.success(Unit)
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun reactivateStudent(studentId: String): Result<Unit> {
        return try {
            val nowMs = System.currentTimeMillis()
            val updates = mapOf(
                "status" to com.soumit.technovision.data.model.StudentStatus.ACTIVE.name,
                "statusUpdatedAt" to nowMs,
                "dropoutDate" to "",
                "dropoutReason" to "",
                "sessionEndDate" to "",
                "updatedAt" to com.google.firebase.firestore.FieldValue.serverTimestamp()
            )
            firestore.collection("students").document(studentId).update(updates).await()

            val existing = db?.getStudent(studentId) ?: _studentsFlow.value.find { it.id == studentId }
            if (existing != null) {
                val updated = existing.copy(
                    status = com.soumit.technovision.data.model.StudentStatus.ACTIVE.name,
                    statusUpdatedAt = nowMs,
                    dropoutDate = "",
                    dropoutReason = "",
                    sessionEndDate = ""
                )
                db?.upsertStudent(updated, nowMs)
                _studentsFlow.value = _studentsFlow.value.map { if (it.id == studentId) updated else it }
            }
            Result.success(Unit)
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun processSessionEndBatch(actions: List<SessionEndAction>): Result<Int> {
        if (actions.isEmpty()) return Result.success(0)
        return try {
            val nowMs = System.currentTimeMillis()
            val updatedMap = mutableMapOf<String, StudentModel>()

            actions.chunked(220).forEach { chunk ->
                val batch = firestore.batch()
                val chunkUpdates = mutableMapOf<String, StudentModel>()
                chunk.forEach { action ->
                    val ref = firestore.collection("students").document(action.student.id)
                    val safeSessionKey = action.student.sessionYear
                        .ifBlank { action.sessionEndDate }
                        .replace(Regex("[^A-Za-z0-9_-]"), "_")
                        .ifBlank { "session" }
                    val snapshotId = "${safeSessionKey}_${nowMs}"
                    val historyRef = ref.collection("sessionHistory").document(snapshotId)
                    val paidInSession = if (action.student.currentSessionPaid > 0L || action.student.sessionYear.isNotBlank()) {
                        action.student.currentSessionPaid
                    } else {
                        action.student.totalPaid
                    }
                    val historyData = mapOf(
                        "sessionYear" to action.student.sessionYear,
                        "sessionCycle" to action.student.sessionCycle,
                        "schoolId" to action.student.schoolId,
                        "studentClass" to action.student.studentClass,
                        "outcome" to action.outcome.name,
                        "nextClass" to if (action.outcome == SessionEndOutcome.PROMOTE_CONTINUING || action.outcome == SessionEndOutcome.PROMOTE_WITH_BREAK) action.nextClass.trim() else "",
                        "nextSessionYear" to if (action.outcome == SessionEndOutcome.PROMOTE_CONTINUING || action.outcome == SessionEndOutcome.PROMOTE_WITH_BREAK) action.nextSessionYear.trim() else "",
                        "carryForwardDue" to action.carryForwardDue,
                        "paidInSession" to paidInSession,
                        "sessionEndDate" to action.sessionEndDate.trim(),
                        "endedAt" to nowMs
                    )
                    batch.set(historyRef, historyData)

                    when (action.outcome) {
                        SessionEndOutcome.PROMOTE_CONTINUING,
                        SessionEndOutcome.PROMOTE_WITH_BREAK -> {
                            batch.update(
                                ref,
                                mapOf(
                                    "status" to com.soumit.technovision.data.model.StudentStatus.ACTIVE.name,
                                    "statusUpdatedAt" to nowMs,
                                    "studentClass" to action.nextClass.trim(),
                                    "sessionYear" to action.nextSessionYear.trim(),
                                    "sessionStartDate" to action.sessionStartDate.trim(),
                                    "previousSessionDue" to action.carryForwardDue,
                                    "currentSessionPaid" to 0L,
                                    "updatedAt" to com.google.firebase.firestore.FieldValue.serverTimestamp()
                                )
                            )
                            chunkUpdates[action.student.id] = action.student.copy(
                                status = com.soumit.technovision.data.model.StudentStatus.ACTIVE.name,
                                statusUpdatedAt = nowMs,
                                studentClass = action.nextClass.trim(),
                                sessionYear = action.nextSessionYear.trim(),
                                sessionStartDate = action.sessionStartDate.trim(),
                                previousSessionDue = action.carryForwardDue,
                                currentSessionPaid = 0L
                            )
                        }
                        SessionEndOutcome.COMPLETE -> {
                            // Do not overwrite previousSessionDue: sessionStartDate is not advanced,
                            // so BillingUtils.calculateSessionDues freezes at sessionEndDate and keeps
                            // currentSessionDue separate from previousSessionDue without double-counting.
                            batch.update(
                                ref,
                                mapOf(
                                    "status" to com.soumit.technovision.data.model.StudentStatus.COMPLETED.name,
                                    "statusUpdatedAt" to nowMs,
                                    "sessionEndDate" to action.sessionEndDate.trim(),
                                    "updatedAt" to com.google.firebase.firestore.FieldValue.serverTimestamp()
                                )
                            )
                            chunkUpdates[action.student.id] = action.student.copy(
                                status = com.soumit.technovision.data.model.StudentStatus.COMPLETED.name,
                                statusUpdatedAt = nowMs,
                                sessionEndDate = action.sessionEndDate.trim()
                            )
                        }
                        SessionEndOutcome.DROP_OUT -> {
                            // Do not overwrite previousSessionDue: BillingUtils freezes billing at dropoutDate.
                            batch.update(
                                ref,
                                mapOf(
                                    "status" to com.soumit.technovision.data.model.StudentStatus.DROPPED_OUT.name,
                                    "statusUpdatedAt" to nowMs,
                                    "dropoutDate" to action.sessionEndDate.trim(),
                                    "updatedAt" to com.google.firebase.firestore.FieldValue.serverTimestamp()
                                )
                            )
                            chunkUpdates[action.student.id] = action.student.copy(
                                status = com.soumit.technovision.data.model.StudentStatus.DROPPED_OUT.name,
                                statusUpdatedAt = nowMs,
                                dropoutDate = action.sessionEndDate.trim()
                            )
                        }
                    }
                }
                batch.commit().await()
                chunkUpdates.values.forEach { updated ->
                    db?.upsertStudent(updated, nowMs)
                }
                updatedMap.putAll(chunkUpdates)
                _studentsFlow.value = _studentsFlow.value.map { chunkUpdates[it.id] ?: it }
            }

            Result.success(updatedMap.size)
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun getSessionHistory(studentId: String): Result<List<SessionHistoryEntry>> {
        if (studentId.isBlank()) return Result.success(emptyList())
        return try {
            val snap = firestore.collection("students")
                .document(studentId)
                .collection("sessionHistory")
                .orderBy("endedAt", com.google.firebase.firestore.Query.Direction.DESCENDING)
                .get()
                .await()
            val list = snap.documents.map { doc ->
                val schoolId = doc.getString("schoolId") ?: ""
                val resolvedSchool = if (schoolId.isNotBlank()) {
                    schoolRepository?.resolveSchool(schoolId)?.name ?: doc.getString("school") ?: schoolId
                } else {
                    doc.getString("school") ?: ""
                }
                SessionHistoryEntry(
                    id = doc.id,
                    sessionYear = doc.getString("sessionYear") ?: "",
                    sessionCycle = doc.getString("sessionCycle") ?: "",
                    school = resolvedSchool,
                    studentClass = doc.getString("studentClass") ?: "",
                    outcome = doc.getString("outcome") ?: "",
                    nextClass = doc.getString("nextClass") ?: "",
                    nextSessionYear = doc.getString("nextSessionYear") ?: "",
                    carryForwardDue = doc.getSafeLong("carryForwardDue", 0L),
                    paidInSession = doc.getSafeLong("paidInSession", 0L),
                    sessionEndDate = doc.getString("sessionEndDate") ?: "",
                    endedAt = doc.getSafeLong("endedAt", 0L)
                )
            }
            Result.success(list)
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun parseWeeklySchedule(raw: Any?): Map<String, String> {
        val map = raw as? Map<*, *> ?: return emptyMap()
        val result = mutableMapOf<String, String>()
        for ((key, value) in map) {
            if (key is String && value is String) {
                result[key] = value
            }
        }
        return result
    }
}
