package com.soumit.technovision.data.model

enum class StudentStatus(val label: String) {
    ACTIVE("Active"),
    DROPPED_OUT("Dropped Out"),
    COMPLETED("Completed")
}

enum class SessionCycle(val label: String, val startMonth: Int, val endMonth: Int) {
    JAN_DEC("Jan – Dec", 1, 12),
    APR_MAR("Apr – Mar", 4, 3)
}

data class StudentModel(
    val id: String = "",
    val fullName: String = "",
    val studentClass: String = "",
    val schoolId: String = "",
    val school: String = "",
    val dob: String = "",
    val gender: String = "",
    val fatherName: String = "",
    val motherName: String = "",
    val monthlyInstallment: Long = 500L,
    val phone: String = "",
    val altPhone: String = "",
    val email: String = "",
    val batchTimeSlot: String = "",
    val weeklySchedule: Map<String, String> = emptyMap(),
    val admissionDate: String = "",
    val totalPaid: Long = 0L,
    val status: String = StudentStatus.ACTIVE.name,
    val statusUpdatedAt: Long = 0L,
    val sessionCycle: String = SessionCycle.APR_MAR.name,
    val sessionYear: String = "",
    val sessionStartDate: String = "",
    val dropoutDate: String = "",
    val dropoutReason: String = "",
    val sessionEndDate: String = "",
    val previousSessionDue: Long = 0L,
    val currentSessionPaid: Long = 0L
)
