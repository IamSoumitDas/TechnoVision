package com.soumit.technovision.data.model

import com.google.firebase.Timestamp

enum class AuditAction(val code: String, val displayTitle: String) {
    FEE_ADD("FEE_ADD", "Payment Recorded"),
    FEE_DEL("FEE_DEL", "Payment Deleted"),
    ATT_SAVED("ATT_SAVED", "Batch Attendance Saved"),
    TATT_REQ("TATT_REQ", "Faculty Attendance Requested"),
    TATT_OK("TATT_OK", "Attendance Verified"),
    TATT_NO("TATT_NO", "Attendance Rejected"),
    STU_ADD("STU_ADD", "Student Enrolled"),
    STU_EDIT("STU_EDIT", "Student Updated"),
    STU_DEL("STU_DEL", "Student Deleted"),
    SESSION_END("SESSION_END", "Session End Completed"),
    STAFF_ADD("STAFF_ADD", "Staff Added"),
    STAFF_EDIT("STAFF_EDIT", "Staff Updated"),
    STAFF_DEL("STAFF_DEL", "Staff Deleted"),
    ENQ_ADD("ENQ_ADD", "Enquiry Created"),
    ENQ_EDIT("ENQ_EDIT", "Enquiry Updated"),
    ENQ_DEL("ENQ_DEL", "Enquiry Deleted"),
    ENQ_CONVERT("ENQ_CONVERT", "Enquiry Converted"),
    ENQ_BULK_DEL("ENQ_BULK_DEL", "Enquiries Bulk Deleted"),
    ENQ_IMPORT("ENQ_IMPORT", "Enquiries Imported"),
    CALL_LOG("CALL_LOG", "Call Logged"),
    CALL_BULK_DEL("CALL_BULK_DEL", "Call Logs Bulk Deleted");

    companion object {
        fun fromCode(code: String): AuditAction? = entries.firstOrNull { it.code == code }
    }
}

data class LogModel(
    val id: String = "",
    val action: String = "",
    val details: String = "",
    val performedBy: String = "",
    val targetId: String = "",
    val meta: Map<String, Any> = emptyMap(),
    val timestamp: Timestamp? = null
)
