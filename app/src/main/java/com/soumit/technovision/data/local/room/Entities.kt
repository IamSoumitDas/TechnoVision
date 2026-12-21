package com.soumit.technovision.data.local.room

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "students",
    indices = [
        Index(value = ["full_name"], name = "idx_students_name"),
        Index(value = ["student_class"], name = "idx_students_class"),
        Index(value = ["phone"], name = "idx_students_phone"),
        Index(value = ["is_deleted"], name = "idx_students_deleted"),
        Index(value = ["is_deleted", "full_name"], name = "idx_students_deleted_name")
    ]
)
data class StudentEntity(
    @PrimaryKey
    val id: String,
    @ColumnInfo(name = "full_name")
    val fullName: String,
    @ColumnInfo(name = "student_class", defaultValue = "''")
    val studentClass: String = "",
    @ColumnInfo(name = "school_id", defaultValue = "''")
    val schoolId: String = "",
    @ColumnInfo(name = "school", defaultValue = "''")
    val school: String = "",
    @ColumnInfo(name = "dob", defaultValue = "''")
    val dob: String = "",
    @ColumnInfo(name = "gender", defaultValue = "''")
    val gender: String = "",
    @ColumnInfo(name = "father_name", defaultValue = "''")
    val fatherName: String = "",
    @ColumnInfo(name = "mother_name", defaultValue = "''")
    val motherName: String = "",
    @ColumnInfo(name = "monthly_installment", defaultValue = "500")
    val monthlyInstallment: Long = 500L,
    @ColumnInfo(name = "phone", defaultValue = "''")
    val phone: String = "",
    @ColumnInfo(name = "alt_phone", defaultValue = "''")
    val altPhone: String = "",
    @ColumnInfo(name = "email", defaultValue = "''")
    val email: String = "",
    @ColumnInfo(name = "batch_time_slot", defaultValue = "''")
    val batchTimeSlot: String = "",
    @ColumnInfo(name = "weekly_schedule_json", defaultValue = "'{}'")
    val weeklyScheduleJson: String = "{}",
    @ColumnInfo(name = "admission_date", defaultValue = "''")
    val admissionDate: String = "",
    @ColumnInfo(name = "total_paid", defaultValue = "0")
    val totalPaid: Long = 0L,
    @ColumnInfo(name = "status", defaultValue = "'ACTIVE'")
    val status: String = "ACTIVE",
    @ColumnInfo(name = "status_updated_at", defaultValue = "0")
    val statusUpdatedAt: Long = 0L,
    @ColumnInfo(name = "session_cycle", defaultValue = "'APR_MAR'")
    val sessionCycle: String = "APR_MAR",
    @ColumnInfo(name = "session_year", defaultValue = "''")
    val sessionYear: String = "",
    @ColumnInfo(name = "session_start_date", defaultValue = "''")
    val sessionStartDate: String = "",
    @ColumnInfo(name = "dropout_date", defaultValue = "''")
    val dropoutDate: String = "",
    @ColumnInfo(name = "dropout_reason", defaultValue = "''")
    val dropoutReason: String = "",
    @ColumnInfo(name = "session_end_date", defaultValue = "''")
    val sessionEndDate: String = "",
    @ColumnInfo(name = "previous_session_due", defaultValue = "0")
    val previousSessionDue: Long = 0L,
    @ColumnInfo(name = "current_session_paid", defaultValue = "0")
    val currentSessionPaid: Long = 0L,
    @ColumnInfo(name = "data_json", defaultValue = "''")
    val dataJson: String = "",
    @ColumnInfo(name = "updated_at")
    val updatedAt: Long,
    @ColumnInfo(name = "is_deleted", defaultValue = "0")
    val isDeleted: Int = 0
)

@Entity(
    tableName = "fee_payments",
    indices = [
        Index(value = ["student_id"], name = "idx_fees_student"),
        Index(value = ["timestamp_millis"], name = "idx_fees_time"),
        Index(value = ["is_deleted"], name = "idx_fees_deleted"),
        Index(value = ["is_deleted", "timestamp_millis"], name = "idx_fees_deleted_time"),
        Index(value = ["student_id", "is_deleted", "timestamp_millis"], name = "idx_fees_student_deleted_time")
    ]
)
data class FeePaymentEntity(
    @PrimaryKey
    val id: String,
    @ColumnInfo(name = "student_id")
    val studentId: String,
    @ColumnInfo(name = "student_name", defaultValue = "''")
    val studentName: String = "",
    @ColumnInfo(name = "amount_paid")
    val amountPaid: Long,
    @ColumnInfo(name = "payment_method", defaultValue = "''")
    val paymentMethod: String = "",
    @ColumnInfo(name = "remarks", defaultValue = "''")
    val remarks: String = "",
    @ColumnInfo(name = "received_by", defaultValue = "''")
    val receivedBy: String = "",
    @ColumnInfo(name = "timestamp_millis")
    val timestampMillis: Long,
    @ColumnInfo(name = "data_json", defaultValue = "''")
    val dataJson: String = "",
    @ColumnInfo(name = "updated_at")
    val updatedAt: Long,
    @ColumnInfo(name = "is_deleted", defaultValue = "0")
    val isDeleted: Int = 0
)

@Entity(
    tableName = "attendance",
    indices = [
        Index(value = ["date", "time_slot"], name = "idx_att_date_slot"),
        Index(value = ["timestamp_millis"], name = "idx_att_time"),
        Index(value = ["is_deleted"], name = "idx_att_deleted"),
        Index(value = ["is_deleted", "timestamp_millis"], name = "idx_att_deleted_time"),
        Index(value = ["date", "time_slot", "is_deleted"], name = "idx_att_date_slot_deleted")
    ]
)
data class AttendanceEntity(
    @PrimaryKey
    val id: String,
    val date: String,
    @ColumnInfo(name = "time_slot")
    val timeSlot: String,
    @ColumnInfo(name = "timestamp_millis")
    val timestampMillis: Long,
    @ColumnInfo(name = "present_ids_csv", defaultValue = "''")
    val presentIdsCsv: String = "",
    @ColumnInfo(name = "absent_ids_csv", defaultValue = "''")
    val absentIdsCsv: String = "",
    @ColumnInfo(name = "additional_ids_csv", defaultValue = "''")
    val additionalIdsCsv: String = "",
    @ColumnInfo(name = "total_present", defaultValue = "0")
    val totalPresent: Int = 0,
    @ColumnInfo(name = "total_absent", defaultValue = "0")
    val totalAbsent: Int = 0,
    @ColumnInfo(name = "submitted_by", defaultValue = "''")
    val submittedBy: String = "",
    @ColumnInfo(name = "submitted_by_uid", defaultValue = "''")
    val submittedByUid: String = "",
    @ColumnInfo(name = "submitted_by_email", defaultValue = "''")
    val submittedByEmail: String = "",
    @ColumnInfo(name = "data_json", defaultValue = "''")
    val dataJson: String = "",
    @ColumnInfo(name = "updated_at")
    val updatedAt: Long,
    @ColumnInfo(name = "is_deleted", defaultValue = "0")
    val isDeleted: Int = 0
)

@Entity(
    tableName = "teacher_attendance",
    indices = [
        Index(value = ["teacher_id"], name = "idx_tatt_teacher"),
        Index(value = ["timestamp_millis"], name = "idx_tatt_time"),
        Index(value = ["is_deleted"], name = "idx_tatt_deleted"),
        Index(value = ["teacher_id", "is_deleted", "timestamp_millis"], name = "idx_tatt_teacher_deleted_time"),
        Index(value = ["is_deleted", "timestamp_millis"], name = "idx_tatt_deleted_time")
    ]
)
data class TeacherAttendanceEntity(
    @PrimaryKey
    val id: String,
    @ColumnInfo(name = "teacher_id")
    val teacherId: String,
    @ColumnInfo(name = "teacher_name", defaultValue = "''")
    val teacherName: String = "",
    val date: String,
    @ColumnInfo(name = "time_slot")
    val timeSlot: String,
    val status: String,
    @ColumnInfo(name = "timestamp_millis")
    val timestampMillis: Long,
    @ColumnInfo(name = "verified_by", defaultValue = "''")
    val verifiedBy: String = "",
    @ColumnInfo(name = "rejected_by", defaultValue = "''")
    val rejectedBy: String = "",
    @ColumnInfo(name = "data_json", defaultValue = "''")
    val dataJson: String = "",
    @ColumnInfo(name = "updated_at")
    val updatedAt: Long,
    @ColumnInfo(name = "is_deleted", defaultValue = "0")
    val isDeleted: Int = 0
)

@Entity(tableName = "sync_metadata")
data class SyncMetadataEntity(
    @PrimaryKey
    @ColumnInfo(name = "collection_name")
    val collectionName: String,
    @ColumnInfo(name = "last_sync_time", defaultValue = "0")
    val lastSyncTime: Long = 0L
)

@Entity(
    tableName = "sync_queue",
    indices = [
        Index(value = ["status"], name = "idx_sq_status"),
        Index(value = ["created_at"], name = "idx_sq_created")
    ]
)
data class SyncQueueEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    @ColumnInfo(name = "entity_type")
    val entityType: String,
    @ColumnInfo(name = "doc_id")
    val docId: String,
    @ColumnInfo(name = "payload_json")
    val payloadJson: String,
    @ColumnInfo(name = "status")
    val status: String = "PENDING",
    @ColumnInfo(name = "attempts", defaultValue = "0")
    val attempts: Int = 0,
    @ColumnInfo(name = "created_at")
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "enquiries",
    indices = [
        Index(value = ["phone"], name = "idx_enquiry_phone"),
        Index(value = ["status"], name = "idx_enquiry_status"),
        Index(value = ["next_follow_up_date"], name = "idx_enquiry_followup"),
        Index(value = ["is_deleted"], name = "idx_enquiry_deleted")
    ]
)
data class EnquiryEntity(
    @PrimaryKey
    val id: String,
    val name: String,
    val phone: String,
    @ColumnInfo(name = "course_or_class", defaultValue = "''")
    val courseOrClass: String = "",
    @ColumnInfo(name = "status", defaultValue = "'New'")
    val status: String = "New",
    @ColumnInfo(name = "lead_source", defaultValue = "'Walk-in'")
    val leadSource: String = "Walk-in",
    @ColumnInfo(name = "next_follow_up_date", defaultValue = "''")
    val nextFollowUpDate: String = "",
    @ColumnInfo(name = "notes", defaultValue = "''")
    val notes: String = "",
    @ColumnInfo(name = "created_at")
    val createdAt: Long = System.currentTimeMillis(),
    @ColumnInfo(name = "updated_at")
    val updatedAt: Long = System.currentTimeMillis(),
    @ColumnInfo(name = "is_deleted", defaultValue = "0")
    val isDeleted: Int = 0,
    @ColumnInfo(name = "converted_student_id")
    val convertedStudentId: String? = null,
    @ColumnInfo(name = "folder_name", defaultValue = "''")
    val folderName: String = ""
)

@Entity(
    tableName = "call_logs",
    indices = [
        Index(value = ["enquiry_id"], name = "idx_call_enquiry"),
        Index(value = ["timestamp"], name = "idx_call_time"),
        Index(value = ["is_deleted"], name = "idx_call_deleted")
    ]
)
data class CallLogEntity(
    @PrimaryKey
    val id: String,
    @ColumnInfo(name = "enquiry_id", defaultValue = "''")
    val enquiryId: String = "",
    @ColumnInfo(name = "enquiry_name", defaultValue = "''")
    val enquiryName: String = "",
    @ColumnInfo(name = "phone", defaultValue = "''")
    val phone: String = "",
    @ColumnInfo(name = "call_type", defaultValue = "'Outgoing'")
    val callType: String = "Outgoing",
    @ColumnInfo(name = "outcome", defaultValue = "'Answered'")
    val outcome: String = "Answered",
    @ColumnInfo(name = "notes", defaultValue = "''")
    val notes: String = "",
    @ColumnInfo(name = "caller_staff_name", defaultValue = "''")
    val callerStaffName: String = "",
    @ColumnInfo(name = "caller_staff_id", defaultValue = "''")
    val callerStaffId: String = "",
    val timestamp: Long = System.currentTimeMillis(),
    @ColumnInfo(name = "is_deleted", defaultValue = "0")
    val isDeleted: Int = 0
)

