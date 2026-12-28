package com.soumit.technovision.navigation

import kotlinx.serialization.Serializable

/**
 * Type-safe navigation destinations matching Google's recommended standard for Jetpack Navigation Compose.
 */
sealed interface Screen {
    @Serializable
    data object Auth : Screen

    @Serializable
    data object OwnerHome : Screen

    @Serializable
    data object FacultyHome : Screen

    @Serializable
    data object ReceptionistHome : Screen

    @Serializable
    data object AddStudent : Screen

    @Serializable
    data class AddStudentWithPrefill(
        val initialName: String = "",
        val initialPhone: String = "",
        val initialCourse: String = "",
        val enquiryId: String? = null,
        val initialSchool: String = ""
    ) : Screen

    @Serializable
    data object Calls : Screen

    @Serializable
    data class StudentViewer(val studentId: String) : Screen

    @Serializable
    data object ManageStaff : Screen

    @Serializable
    data object TakeAttendance : Screen

    @Serializable
    data object AttendanceHistory : Screen

    @Serializable
    data object AllStudents : Screen

    @Serializable
    data object SessionEnd : Screen

    @Serializable
    data class UpdateDeleteStudent(val studentId: String) : Screen

    @Serializable
    data object ClassTimings : Screen

    @Serializable
    data object ActivityHistory : Screen

    @Serializable
    data object GiveAttendance : Screen

    @Serializable
    data object VerifyAttendance : Screen

    @Serializable
    data object Payments : Screen

    @Serializable
    data class PaymentsForStudent(val studentId: String) : Screen

    @Serializable
    data object PaymentHistory : Screen

    @Serializable
    data object AttendanceRecord : Screen

    @Serializable
    data object BirthdayCalendar : Screen

    @Serializable
    data object Update : Screen

    @Serializable
    data object Settings : Screen

    @Serializable
    data object Profile : Screen

    @Serializable
    data object BulkImport : Screen
}

object Routes {
    const val AUTH = "auth"
    const val OWNER_HOME = "owner_home"
    const val FACULTY_HOME = "faculty_home"
    const val RECEPTIONIST_HOME = "receptionist_home"
    const val CALLS = "calls"
    const val BULK_IMPORT = "bulk_import"
    const val ADD_STUDENT = "add_student"
    const val STUDENT_VIEWER = "student_viewer/{studentId}"
    const val MANAGE_STAFF = "manage_staff"
    const val TAKE_ATTENDANCE = "take_attendance"
    const val ATTENDANCE_HISTORY = "attendance_history"
    const val ALL_STUDENTS = "all_students"
    const val UPDATE_DELETE_STUDENT = "update_delete_student/{studentId}"
    const val CLASS_TIMINGS = "class_timings"
    const val ACTIVITY_HISTORY = "activity_history"
    const val GIVE_ATTENDANCE = "give_attendance"
    const val VERIFY_ATTENDANCE = "verify_attendance"
    const val PAYMENTS = "payments"
    const val PAYMENT_HISTORY = "payment_history"
    const val ATTENDANCE_RECORD = "attendance_record"
    const val BIRTHDAY_CALENDAR = "birthday_calendar"
    const val UPDATE = "update"
    const val SETTINGS = "settings"

    fun studentViewer(studentId: String) = "student_viewer/$studentId"
    fun updateDeleteStudent(studentId: String) = "update_delete_student/$studentId"
}
