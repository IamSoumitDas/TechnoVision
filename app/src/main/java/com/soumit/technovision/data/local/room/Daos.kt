package com.soumit.technovision.data.local.room

import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Dao
interface SchoolDao {
    @Query("SELECT * FROM schools ORDER BY name COLLATE NOCASE ASC")
    fun getAllSchoolsFlow(): Flow<List<SchoolEntity>>

    @Query("SELECT * FROM schools ORDER BY name COLLATE NOCASE ASC")
    suspend fun getAllSchools(): List<SchoolEntity>

    @Query("SELECT * FROM schools WHERE is_active = 1 ORDER BY name COLLATE NOCASE ASC")
    fun getActiveSchoolsFlow(): Flow<List<SchoolEntity>>

    @Query("SELECT * FROM schools WHERE id = :schoolId LIMIT 1")
    suspend fun getSchool(schoolId: String): SchoolEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: SchoolEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(entities: List<SchoolEntity>)

    @Query("DELETE FROM schools WHERE id = :schoolId")
    suspend fun deleteById(schoolId: String)

    @Query("DELETE FROM schools")
    suspend fun clearAll()

    @Transaction
    suspend fun replaceAll(entities: List<SchoolEntity>) {
        clearAll()
        if (entities.isNotEmpty()) {
            upsertAll(entities)
        }
    }
}

@Dao
interface StudentDao {
    @Query("SELECT * FROM students WHERE is_deleted = 0 ORDER BY full_name COLLATE NOCASE ASC")
    fun getAllStudentsFlow(): Flow<List<StudentEntity>>

    @Query("SELECT * FROM students WHERE is_deleted = 0 ORDER BY full_name COLLATE NOCASE ASC")
    suspend fun getAllStudents(): List<StudentEntity>

    @Query("SELECT * FROM students WHERE id = :studentId AND is_deleted = 0 LIMIT 1")
    fun getStudentFlow(studentId: String): Flow<StudentEntity?>

    @Query("SELECT * FROM students WHERE id = :studentId AND is_deleted = 0 LIMIT 1")
    suspend fun getStudent(studentId: String): StudentEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: StudentEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(entities: List<StudentEntity>)

    @Query("UPDATE students SET is_deleted = 1, updated_at = :updatedAt WHERE id = :studentId")
    suspend fun markDeleted(studentId: String, updatedAt: Long)
}

@Dao
interface FeePaymentDao {
    @Query("SELECT * FROM fee_payments WHERE is_deleted = 0 ORDER BY timestamp_millis DESC")
    fun getAllFeePaymentsFlow(): Flow<List<FeePaymentEntity>>

    @Query("SELECT * FROM fee_payments WHERE is_deleted = 0 ORDER BY timestamp_millis DESC")
    suspend fun getAllFeePayments(): List<FeePaymentEntity>

    @Query("SELECT * FROM fee_payments WHERE student_id = :studentId AND is_deleted = 0 ORDER BY timestamp_millis DESC")
    fun getFeePaymentsForStudentFlow(studentId: String): Flow<List<FeePaymentEntity>>

    @Query("SELECT * FROM fee_payments WHERE student_id = :studentId AND is_deleted = 0 ORDER BY timestamp_millis DESC")
    suspend fun getFeePaymentsForStudent(studentId: String): List<FeePaymentEntity>

    @Query("SELECT * FROM fee_payments WHERE id = :paymentId AND is_deleted = 0 LIMIT 1")
    suspend fun getFeePayment(paymentId: String): FeePaymentEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: FeePaymentEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(entities: List<FeePaymentEntity>)

    @Query("UPDATE fee_payments SET is_deleted = 1, updated_at = :updatedAt WHERE id = :paymentId")
    suspend fun markDeleted(paymentId: String, updatedAt: Long)
}

@Dao
interface AttendanceDao {
    @Query("SELECT * FROM attendance WHERE is_deleted = 0 ORDER BY timestamp_millis DESC")
    fun getAllAttendanceFlow(): Flow<List<AttendanceEntity>>

    @Query("SELECT * FROM attendance WHERE is_deleted = 0 ORDER BY timestamp_millis DESC")
    suspend fun getAllAttendance(): List<AttendanceEntity>

    @Query("SELECT * FROM attendance WHERE (date = :date OR date = :altDate) AND time_slot = :timeSlot AND is_deleted = 0 LIMIT 1")
    suspend fun getExistingAttendance(date: String, altDate: String, timeSlot: String): AttendanceEntity?

    @Query("SELECT * FROM attendance WHERE (date = :date OR date = :altDate OR date = :normDate) AND is_deleted = 0")
    suspend fun getAttendanceByDateCandidates(date: String, altDate: String, normDate: String): List<AttendanceEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: AttendanceEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(entities: List<AttendanceEntity>)

    @Query("UPDATE attendance SET is_deleted = 1, updated_at = :updatedAt WHERE id = :id")
    suspend fun markDeleted(id: String, updatedAt: Long)
}

@Dao
interface TeacherAttendanceDao {
    @Query("SELECT * FROM teacher_attendance WHERE is_deleted = 0 ORDER BY timestamp_millis DESC")
    fun getAllTeacherAttendanceFlow(): Flow<List<TeacherAttendanceEntity>>

    @Query("SELECT * FROM teacher_attendance WHERE is_deleted = 0 ORDER BY timestamp_millis DESC")
    suspend fun getAllTeacherAttendance(): List<TeacherAttendanceEntity>

    @Query("SELECT * FROM teacher_attendance WHERE teacher_id = :teacherId AND is_deleted = 0 ORDER BY timestamp_millis DESC")
    fun getTeacherAttendanceForTeacherFlow(teacherId: String): Flow<List<TeacherAttendanceEntity>>

    @Query("SELECT * FROM teacher_attendance WHERE teacher_id = :teacherId AND is_deleted = 0 ORDER BY timestamp_millis DESC")
    suspend fun getTeacherAttendanceForTeacher(teacherId: String): List<TeacherAttendanceEntity>

    @Query("SELECT * FROM teacher_attendance WHERE id = :id AND is_deleted = 0 LIMIT 1")
    suspend fun getTeacherAttendance(id: String): TeacherAttendanceEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: TeacherAttendanceEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(entities: List<TeacherAttendanceEntity>)

    @Query("UPDATE teacher_attendance SET is_deleted = 1, updated_at = :updatedAt WHERE id = :id")
    suspend fun markDeleted(id: String, updatedAt: Long)

    @Query("DELETE FROM teacher_attendance WHERE id = :id")
    suspend fun deletePermanently(id: String)
}

@Dao
interface SyncMetadataDao {
    @Query("SELECT last_sync_time FROM sync_metadata WHERE collection_name = :collectionName LIMIT 1")
    suspend fun getLastSyncTime(collectionName: String): Long?

    @Query("SELECT MAX(last_sync_time) FROM sync_metadata WHERE collection_name IN ('schools', 'students', 'fee_payments', 'attendance', 'teacher_attendance', 'enquiries', 'call_logs') AND last_sync_time > 0")
    fun getLatestSyncTimeFlow(): Flow<Long?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun setLastSyncTime(entity: SyncMetadataEntity)
}

@Dao
interface EnquiryDao {
    @Query("SELECT * FROM enquiries WHERE is_deleted = 0 ORDER BY updated_at DESC")
    fun getAllEnquiriesFlow(): Flow<List<EnquiryEntity>>

    @Query("SELECT * FROM enquiries WHERE is_deleted = 0 ORDER BY updated_at DESC")
    suspend fun getAllEnquiries(): List<EnquiryEntity>

    @Query("SELECT * FROM enquiries WHERE id = :id AND is_deleted = 0 LIMIT 1")
    fun getEnquiryFlow(id: String): Flow<EnquiryEntity?>

    @Query("SELECT * FROM enquiries WHERE id = :id AND is_deleted = 0 LIMIT 1")
    suspend fun getEnquiry(id: String): EnquiryEntity?

    @Query("SELECT * FROM enquiries WHERE phone = :phone AND is_deleted = 0")
    suspend fun findEnquiriesByPhone(phone: String): List<EnquiryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: EnquiryEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(entities: List<EnquiryEntity>)

    @Query("UPDATE enquiries SET is_deleted = 1, updated_at = :updatedAt WHERE id = :id")
    suspend fun markDeleted(id: String, updatedAt: Long)
}

@Dao
interface CallLogDao {
    @Query("SELECT * FROM call_logs WHERE is_deleted = 0 ORDER BY timestamp DESC")
    fun getAllCallLogsFlow(): Flow<List<CallLogEntity>>

    @Query("SELECT * FROM call_logs WHERE is_deleted = 0 ORDER BY timestamp DESC")
    suspend fun getAllCallLogs(): List<CallLogEntity>

    @Query("SELECT * FROM call_logs WHERE enquiry_id = :enquiryId AND is_deleted = 0 ORDER BY timestamp DESC")
    fun getCallLogsForEnquiryFlow(enquiryId: String): Flow<List<CallLogEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: CallLogEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(entities: List<CallLogEntity>)

    @Query("UPDATE call_logs SET is_deleted = 1 WHERE id = :id")
    suspend fun markDeleted(id: String)
}

