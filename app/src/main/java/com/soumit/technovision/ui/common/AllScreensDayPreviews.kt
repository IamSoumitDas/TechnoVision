package com.soumit.technovision.ui.common

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import com.google.firebase.Timestamp
import com.soumit.technovision.data.local.ThemeMode
import com.soumit.technovision.data.model.AppUpdateInfo
import com.soumit.technovision.data.model.CallLogModel
import com.soumit.technovision.data.model.DownloadStatus
import com.soumit.technovision.data.model.EnquiryModel
import com.soumit.technovision.data.model.FeePaymentModel
import com.soumit.technovision.data.model.PortalRoleSections
import com.soumit.technovision.ui.screens.activityhistory.ActivityHistoryContent
import com.soumit.technovision.ui.screens.activityhistory.ActivityHistoryUiState
import com.soumit.technovision.ui.screens.attendance.AttendanceHistoryContent
import com.soumit.technovision.ui.screens.attendance.AttendanceHistoryUiState
import com.soumit.technovision.ui.screens.attendance.AttendanceRecordContent
import com.soumit.technovision.ui.screens.attendance.AttendanceRecordUiState
import com.soumit.technovision.ui.screens.attendance.GiveAttendanceContent
import com.soumit.technovision.ui.screens.attendance.GiveAttendanceUiState
import com.soumit.technovision.ui.screens.attendance.TakeAttendanceContent
import com.soumit.technovision.ui.screens.attendance.TakeAttendanceUiState
import com.soumit.technovision.ui.screens.attendance.VerifyAttendanceContent
import com.soumit.technovision.ui.screens.attendance.VerifyAttendanceUiState
import com.soumit.technovision.ui.screens.auth.AuthContent
import com.soumit.technovision.ui.screens.auth.AuthUiState
import com.soumit.technovision.ui.screens.calls.CallsContent
import com.soumit.technovision.ui.screens.calls.CallsUiState
import com.soumit.technovision.ui.screens.classtimings.ClassTimingsContent
import com.soumit.technovision.ui.screens.classtimings.ClassTimingsUiState
import com.soumit.technovision.ui.screens.dashboard.PortalDashboardContent
import com.soumit.technovision.ui.screens.payments.PaymentHistoryContent
import com.soumit.technovision.ui.screens.payments.PaymentHistoryUiState
import com.soumit.technovision.ui.screens.payments.PaymentsContent
import com.soumit.technovision.ui.screens.payments.PaymentsUiState
import com.soumit.technovision.ui.screens.settings.SettingsContent
import com.soumit.technovision.ui.screens.settings.SettingsUiState
import com.soumit.technovision.ui.screens.staff.ManageStaffContent
import com.soumit.technovision.ui.screens.staff.ManageStaffUiState
import com.soumit.technovision.ui.screens.students.AddStudentContent
import com.soumit.technovision.ui.screens.students.AddStudentUiState
import com.soumit.technovision.ui.screens.students.AllStudentsContent
import com.soumit.technovision.ui.screens.students.AllStudentsUiState
import com.soumit.technovision.ui.screens.students.BirthdayCalendarContent
import com.soumit.technovision.ui.screens.students.BirthdayCalendarUiState
import com.soumit.technovision.ui.screens.students.BirthdayUtils
import com.soumit.technovision.ui.screens.students.StudentViewerContent
import com.soumit.technovision.ui.screens.students.StudentViewerUiState
import com.soumit.technovision.ui.screens.students.UpdateDeleteStudentContent
import com.soumit.technovision.ui.screens.students.UpdateDeleteStudentUiState
import com.soumit.technovision.ui.screens.update.UpdateContent
import com.soumit.technovision.ui.screens.update.UpdateUiState
import com.soumit.technovision.ui.theme.TechnoVisionTheme
import java.io.File
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Calendar
import java.util.Date
import java.util.Locale

// ---------------------------------------------------------------------------
// Shared helper data for day-theme all-situations previews
// ---------------------------------------------------------------------------

private val sampleUpdateInfo = AppUpdateInfo(
    versionName = "2.2.0",
    changelog = "- Performance improvements\n- Updated attendance filters\n- Bug fixes",
    downloadUrl = "https://example.com/TechnoVision-2.2.0.apk",
    apkName = "TechnoVision-2.2.0.apk",
    sizeBytes = 15_800_000L
)

private val sampleDayEnquiries = listOf(
    EnquiryModel(
        id = "1",
        name = "New Enquiry",
        phone = "9876543210",
        courseOrClass = "",
        status = "New",
        leadSource = "Management",
        nextFollowUpDate = LocalDate.now().toString(),
        notes = "Number list entry from management. Receptionist to call and verify name and school."
    ),
    EnquiryModel(
        id = "2",
        name = "Priya Roy",
        phone = "9830011223",
        courseOrClass = "Class 10 ICSE",
        status = "Contacted",
        leadSource = "Student Referral",
        nextFollowUpDate = LocalDate.now().minusDays(1).toString(),
        notes = "Called mother. Requested callback on school computer book syllabus."
    ),
    EnquiryModel(
        id = "3",
        name = "Aman Das",
        phone = "9812345678",
        courseOrClass = "Class 9 CBSE",
        status = "Admitted",
        leadSource = "Banner / Poster",
        nextFollowUpDate = "",
        notes = "Admitted for Class 9 Computer applications."
    ),
    EnquiryModel(
        id = "4",
        name = "Sneha Mukherjee",
        phone = "9899887766",
        courseOrClass = "Class 8 Computer",
        status = "New",
        leadSource = "Phone Call",
        nextFollowUpDate = LocalDate.now().plusDays(2).toString(),
        notes = "Interested in weekend school computer batch."
    )
)

private val sampleDayCallLogs = listOf(
    CallLogModel(
        id = "c1",
        enquiryId = "1",
        enquiryName = "Rahul Sharma",
        phone = "9876543210",
        callType = "Outgoing",
        outcome = "Answered",
        notes = "Learned student is in Class 9 ICSE. Interested in weekend batch.",
        callerStaffName = "Anita (Reception)",
        timestamp = System.currentTimeMillis() - 1000 * 60 * 45
    ),
    CallLogModel(
        id = "c2",
        enquiryId = "2",
        enquiryName = "Priya Roy",
        phone = "9830011223",
        callType = "Outgoing",
        outcome = "Callback Requested",
        notes = "Father was in meeting. Asked to call back in evening.",
        callerStaffName = "Anita (Reception)",
        timestamp = System.currentTimeMillis() - 1000 * 60 * 180
    )
)

private fun buildDayBirthdayUiState(
    showMonthView: Boolean = false,
    selectedTab: Int = 0
): BirthdayCalendarUiState {
    val today = LocalDate.now()
    val ym = YearMonth.from(today)
    val dobFormatter = DateTimeFormatter.ofPattern("dd/MM/yyyy", Locale.US)
    val monthDayA = ym.atDay(if (today.dayOfMonth != 15) 15 else 20)
    val monthDayB = ym.atDay(if (today.dayOfMonth != 25) 25 else 10)

    val previewDates = listOf(
        today.minusYears(16),
        today.plusDays(1).minusYears(18),
        today.plusDays(4).minusYears(17),
        today.plusDays(12).minusYears(15),
        monthDayA.minusYears(16),
        monthDayB.minusYears(15),
        today.plusMonths(2).minusYears(14),
        today.plusMonths(4).minusYears(17)
    )

    val students = PreviewData.students.mapIndexed { index, student ->
        val overrideDob = previewDates.getOrNull(index)?.format(dobFormatter)
        if (overrideDob != null) student.copy(dob = overrideDob) else student
    }

    val items = students.mapNotNull { BirthdayUtils.calculateBirthdayItem(it, today) }
    val classes = listOf("All") + students.map { it.studentClass.trim() }
        .filter { it.isNotBlank() }
        .distinct()
        .sorted()
    val todays = items.filter { it.isToday }
    val nextUpcoming = items.filter { !it.isToday }.minByOrNull { it.daysUntilNextBirthday }
    val inCurrentMonth = items.filter { it.birthMonth == ym.monthValue }.sortedBy { it.birthDay }
    val byDay = inCurrentMonth.groupBy { it.birthDay }
    val onSelected = byDay[today.dayOfMonth] ?: emptyList()
    val timelineItems = items.sortedBy { it.daysUntilNextBirthday }

    return BirthdayCalendarUiState(
        allItems = items,
        currentYearMonth = ym,
        selectedDate = today,
        availableClasses = classes,
        selectedTab = selectedTab,
        showMonthView = showMonthView,
        isLoading = false,
        todaysBirthdays = todays,
        nextUpcomingCelebration = nextUpcoming,
        filteredItems = items,
        birthdaysInCurrentMonth = inCurrentMonth,
        birthdaysByDayInCurrentMonth = byDay,
        birthdaysOnSelectedDate = onSelected,
        timelineUpcomingItems = timelineItems
    )
}

@Composable
private fun DayDashboardPreviewContainer(role: String) {
    val normalizedRole = role.lowercase()
    val sections = PortalRoleSections.getSectionsForRole(role)
    val portalTitle = when (normalizedRole) {
        "faculty" -> "Faculty Portal"
        "receptionist" -> "Receptionist Portal"
        else -> "Owner Portal"
    }
    val staff = when (normalizedRole) {
        "faculty" -> PreviewData.facultyStaff1
        "receptionist" -> PreviewData.receptionistStaff
        else -> PreviewData.ownerStaff
    }

    PreviewAdaptiveNavScaffold(
        selectedTab = PreviewNavTab.HOME,
        role = normalizedRole
    ) {
        PortalDashboardContent(
            portalTitle = portalTitle,
            roleSubtitle = "Techno Vision Portal",
            sections = sections,
            userName = staff.fullName,
            userEmail = staff.email,
            showEmailSubtitle = true
        )
    }
}

// ---------------------------------------------------------------------------
// 1. Auth
// ---------------------------------------------------------------------------

@Preview(name = "Auth - Default", group = "1. Auth", showBackground = true)
@Composable
private fun DayAuthDefaultPreview() {
    TechnoVisionTheme(darkTheme = false) {
        Surface(modifier = Modifier.fillMaxSize()) {
            AuthContent(
                uiState = AuthUiState(email = "teacher@technovision.com"),
                onEmailChange = {},
                onPasswordChange = {},
                onTogglePasswordVisibility = {},
                onLogin = {},
                onForgotPassword = {}
            )
        }
    }
}

@Preview(name = "Auth - Loading / Status", group = "1. Auth", showBackground = true)
@Composable
private fun DayAuthStatusPreview() {
    TechnoVisionTheme(darkTheme = false) {
        Surface(modifier = Modifier.fillMaxSize()) {
            AuthContent(
                uiState = AuthUiState(
                    email = "faculty@technovision.com",
                    statusMessage = "Signed in"
                ),
                onEmailChange = {},
                onPasswordChange = {},
                onTogglePasswordVisibility = {},
                onLogin = {},
                onForgotPassword = {}
            )
        }
    }
}

// ---------------------------------------------------------------------------
// 2. Dashboard (all roles)
// ---------------------------------------------------------------------------

@Preview(name = "Dashboard - Owner", group = "2. Dashboard", showBackground = true)
@Composable
private fun DayDashboardOwnerPreview() {
    TechnoVisionTheme(darkTheme = false) {
        DayDashboardPreviewContainer(role = "Owner")
    }
}

@Preview(name = "Dashboard - Faculty", group = "2. Dashboard", showBackground = true)
@Composable
private fun DayDashboardFacultyPreview() {
    TechnoVisionTheme(darkTheme = false) {
        DayDashboardPreviewContainer(role = "Faculty")
    }
}

@Preview(name = "Dashboard - Receptionist", group = "2. Dashboard", showBackground = true)
@Composable
private fun DayDashboardReceptionistPreview() {
    TechnoVisionTheme(darkTheme = false) {
        DayDashboardPreviewContainer(role = "Receptionist")
    }
}

// ---------------------------------------------------------------------------
// 3. Students
// ---------------------------------------------------------------------------

@Preview(name = "All Students - Populated", group = "3. Students", showBackground = true)
@Composable
private fun DayAllStudentsPreview() {
    TechnoVisionTheme(darkTheme = false) {
        PreviewAdaptiveNavScaffold(selectedTab = PreviewNavTab.STUDENTS) {
            AllStudentsContent(
                uiState = AllStudentsUiState(
                    students = PreviewData.students,
                    outstandingBalances = PreviewData.outstandingBalances,
                    isLoading = false,
                    userRole = "owner"
                ),
                onSearchQueryChange = {},
                onBack = {},
                onNavigateToUpdateDelete = {},
                onNavigateToViewer = {}
            )
        }
    }
}

@Preview(name = "All Students - Empty", group = "3. Students", showBackground = true)
@Composable
private fun DayAllStudentsEmptyPreview() {
    TechnoVisionTheme(darkTheme = false) {
        PreviewAdaptiveNavScaffold(selectedTab = PreviewNavTab.STUDENTS) {
            AllStudentsContent(
                uiState = AllStudentsUiState(
                    students = emptyList(),
                    isLoading = false,
                    userRole = "owner"
                ),
                onSearchQueryChange = {},
                onBack = {},
                onNavigateToUpdateDelete = {},
                onNavigateToViewer = {}
            )
        }
    }
}

@Preview(name = "Add Student - Filled", group = "3. Students", showBackground = true)
@Composable
private fun DayAddStudentPreview() {
    val sample = PreviewData.sampleStudent
    TechnoVisionTheme(darkTheme = false) {
        PreviewAdaptiveNavScaffold(selectedTab = PreviewNavTab.STUDENTS) {
            AddStudentContent(
                uiState = AddStudentUiState(
                    fullName = sample.fullName,
                    selectedClass = sample.studentClass,
                    selectedSchool = sample.school,
                    selectedGender = sample.gender,
                    dob = sample.dob,
                    admissionDate = sample.admissionDate,
                    fatherName = sample.fatherName,
                    motherName = sample.motherName,
                    monthlyInstallment = sample.monthlyInstallment.toString(),
                    phone = sample.phone,
                    altPhone = sample.altPhone,
                    daySchedules = sample.weeklySchedule
                ),
                onBack = {},
                onFullNameChanged = {},
                onClassChanged = {},
                onSchoolChanged = {},
                onGenderChanged = {},
                onDobChanged = {},
                onAdmissionDateChanged = {},
                onFatherNameChanged = {},
                onMotherNameChanged = {},
                onMonthlyInstallmentChanged = {},
                onPhoneChanged = {},
                onAltPhoneChanged = {},
                onDayScheduleChanged = { _, _ -> },
                onEnrollClicked = {}
            )
        }
    }
}

@Preview(name = "Student Viewer - Populated", group = "3. Students", showBackground = true)
@Composable
private fun DayStudentViewerPreview() {
    val sample = PreviewData.sampleStudent
    val samplePayments = listOf(
        PreviewData.feePayments.first(),
        FeePaymentModel(
            id = "pay_prev_2",
            studentId = sample.id,
            studentName = sample.fullName,
            amountPaid = 500L,
            paymentMethod = "UPI",
            remarks = "September fee",
            receivedBy = "Soumit Das",
            timestamp = Timestamp(Date(System.currentTimeMillis() - 2592000000L))
        )
    )
    TechnoVisionTheme(darkTheme = false) {
        PreviewAdaptiveNavScaffold(selectedTab = PreviewNavTab.STUDENTS) {
            StudentViewerContent(
                uiState = StudentViewerUiState(
                    student = sample,
                    weeklySchedule = sample.weeklySchedule,
                    paymentHistory = samplePayments,
                    totalPaid = sample.totalPaid,
                    calculatedMonthsDue = 8,
                    expectedTotalFees = 4000L,
                    userRole = "owner",
                    isLoading = false
                ),
                onBack = {},
                onDial = {}
            )
        }
    }
}

@Preview(name = "Update / Delete Student", group = "3. Students", showBackground = true)
@Composable
private fun DayUpdateDeleteStudentPreview() {
    val sample = PreviewData.sampleStudent
    TechnoVisionTheme(darkTheme = false) {
        PreviewAdaptiveNavScaffold(selectedTab = PreviewNavTab.STUDENTS) {
            UpdateDeleteStudentContent(
                uiState = UpdateDeleteStudentUiState(
                    fullName = sample.fullName,
                    selectedClass = sample.studentClass,
                    selectedSchool = sample.school,
                    selectedGender = sample.gender,
                    dob = sample.dob,
                    admissionDate = sample.admissionDate,
                    fatherName = sample.fatherName,
                    motherName = sample.motherName,
                    monthlyInstallment = sample.monthlyInstallment.toString(),
                    phone = sample.phone,
                    daySchedules = sample.weeklySchedule,
                    isLoading = false
                ),
                onBack = {},
                onFullNameChanged = {},
                onClassChanged = {},
                onSchoolChanged = {},
                onGenderChanged = {},
                onDobChanged = {},
                onAdmissionDateChanged = {},
                onFatherNameChanged = {},
                onMotherNameChanged = {},
                onMonthlyInstallmentChanged = {},
                onPhoneChanged = {},
                onAltPhoneChanged = {},
                onDayScheduleChanged = { _, _ -> },
                onUpdateClicked = {},
                onDeleteConfirmed = {}
            )
        }
    }
}

@Preview(name = "Birthday Calendar - List", group = "3. Students", showBackground = true)
@Composable
private fun DayBirthdayCalendarListPreview() {
    TechnoVisionTheme(darkTheme = false) {
        PreviewAdaptiveNavScaffold {
            BirthdayCalendarContent(
                uiState = buildDayBirthdayUiState(showMonthView = false),
                onBack = {},
                onStudentClick = {},
                onPreviousMonth = {},
                onNextMonth = {},
                onJumpToToday = {},
                onDateSelected = {},
                onSearchQueryChange = {},
                onClassFilterSelected = {},
                onTabSelected = {},
                onCallStudent = {},
                onWhatsAppWish = { _, _ -> }
            )
        }
    }
}

@Preview(name = "Birthday Calendar - Month View", group = "3. Students", showBackground = true)
@Composable
private fun DayBirthdayCalendarMonthViewPreview() {
    TechnoVisionTheme(darkTheme = false) {
        PreviewAdaptiveNavScaffold {
            BirthdayCalendarContent(
                uiState = buildDayBirthdayUiState(showMonthView = true, selectedTab = 0),
                onBack = {},
                onStudentClick = {},
                onPreviousMonth = {},
                onNextMonth = {},
                onJumpToToday = {},
                onDateSelected = {},
                onSearchQueryChange = {},
                onClassFilterSelected = {},
                onTabSelected = {},
                onCallStudent = {},
                onWhatsAppWish = { _, _ -> }
            )
        }
    }
}

// ---------------------------------------------------------------------------
// 4. Attendance
// ---------------------------------------------------------------------------

@Preview(name = "Take Attendance", group = "4. Attendance", showBackground = true)
@Composable
private fun DayTakeAttendancePreview() {
    TechnoVisionTheme(darkTheme = false) {
        PreviewAdaptiveNavScaffold(selectedTab = PreviewNavTab.ATTENDANCE) {
            TakeAttendanceContent(
                uiState = TakeAttendanceUiState(
                    allStudents = PreviewData.students,
                    attendanceStates = mapOf(
                        "student_01" to true,
                        "student_04" to true,
                        "student_09" to false
                    ),
                    userMap = PreviewData.userMap,
                    currentUserName = PreviewData.facultyStaff1.fullName,
                    isLoadingStudents = false
                ),
                onBack = {},
                onNavigateToHistory = {},
                onSelectTimeSlot = {},
                onToggleAttendance = {},
                onSetAllAttendance = {},
                onAddAdditionalStudent = {},
                onRemoveAdditionalStudent = {},
                onSearchQueryChange = {},
                onSetSearchExpanded = {},
                onSaveAttendance = {}
            )
        }
    }
}

@Preview(name = "Attendance History", group = "4. Attendance", showBackground = true)
@Composable
private fun DayAttendanceHistoryPreview() {
    TechnoVisionTheme(darkTheme = false) {
        PreviewAdaptiveNavScaffold(selectedTab = PreviewNavTab.ATTENDANCE) {
            AttendanceHistoryContent(
                uiState = AttendanceHistoryUiState(
                    attendanceRecords = PreviewData.attendanceRecords,
                    studentsMap = PreviewData.studentsMap,
                    userMap = PreviewData.userMap,
                    isLoading = false
                ),
                onBack = {},
                onOpenDetail = {},
                onCloseDetail = {}
            )
        }
    }
}

@Preview(name = "Give Attendance (Faculty)", group = "4. Attendance", showBackground = true)
@Composable
private fun DayGiveAttendancePreview() {
    TechnoVisionTheme(darkTheme = false) {
        PreviewAdaptiveNavScaffold(selectedTab = PreviewNavTab.ATTENDANCE, role = "faculty") {
            GiveAttendanceContent(
                uiState = GiveAttendanceUiState(
                    requests = PreviewData.teacherAttendanceRequests,
                    teacherName = PreviewData.facultyStaff1.fullName,
                    teacherId = PreviewData.facultyStaff1.id,
                    isLoading = false
                ),
                onBack = {},
                onNavigateToViewer = null,
                onDateSelected = {},
                onTimeSlotSelected = {},
                onSubmitRequest = {}
            )
        }
    }
}

@Preview(name = "Verify Attendance (Admin)", group = "4. Attendance", showBackground = true)
@Composable
private fun DayVerifyAttendancePreview() {
    TechnoVisionTheme(darkTheme = false) {
        PreviewAdaptiveNavScaffold(selectedTab = PreviewNavTab.ATTENDANCE) {
            VerifyAttendanceContent(
                uiState = VerifyAttendanceUiState(
                    requests = PreviewData.teacherAttendanceRequests,
                    userMap = PreviewData.userMap,
                    currentAdminName = PreviewData.ownerStaff.fullName,
                    isLoading = false
                ),
                onBack = {},
                onNavigateToViewer = null,
                onVerify = {},
                onReject = {}
            )
        }
    }
}

@Preview(name = "Attendance Record - Populated", group = "4. Attendance", showBackground = true)
@Composable
private fun DayAttendanceRecordPopulatedPreview() {
    TechnoVisionTheme(darkTheme = false) {
        PreviewAdaptiveNavScaffold(selectedTab = PreviewNavTab.ATTENDANCE) {
            AttendanceRecordContent(
                uiState = AttendanceRecordUiState(
                    requests = PreviewData.teacherAttendanceRequests,
                    userMap = PreviewData.userMap,
                    selectedYear = 2026,
                    selectedMonth = Calendar.NOVEMBER,
                    isLoading = false
                ),
                onBack = {},
                onMonthChanged = { _, _ -> }
            )
        }
    }
}

@Preview(name = "Attendance Record - Filtered", group = "4. Attendance", showBackground = true)
@Composable
private fun DayAttendanceRecordFilteredPreview() {
    TechnoVisionTheme(darkTheme = false) {
        PreviewAdaptiveNavScaffold(selectedTab = PreviewNavTab.ATTENDANCE) {
            AttendanceRecordContent(
                uiState = AttendanceRecordUiState(
                    requests = PreviewData.teacherAttendanceRequests,
                    userMap = PreviewData.userMap,
                    selectedYear = 2026,
                    selectedMonth = Calendar.NOVEMBER,
                    isLoading = false
                ),
                onBack = {},
                onMonthChanged = { _, _ -> },
                initialSelectedDayInMonth = 18,
                initialSelectedTeacherFilter = PreviewData.facultyStaff1.fullName,
                initialSelectedStatusFilter = "Verified"
            )
        }
    }
}

@Preview(name = "Attendance Record - Empty", group = "4. Attendance", showBackground = true)
@Composable
private fun DayAttendanceRecordEmptyPreview() {
    TechnoVisionTheme(darkTheme = false) {
        PreviewAdaptiveNavScaffold(selectedTab = PreviewNavTab.ATTENDANCE) {
            AttendanceRecordContent(
                uiState = AttendanceRecordUiState(
                    requests = emptyList(),
                    userMap = PreviewData.userMap,
                    selectedYear = 2026,
                    selectedMonth = Calendar.AUGUST,
                    isLoading = false
                ),
                onBack = {},
                onMonthChanged = { _, _ -> }
            )
        }
    }
}

@Preview(name = "Attendance Record - Loading", group = "4. Attendance", showBackground = true)
@Composable
private fun DayAttendanceRecordLoadingPreview() {
    TechnoVisionTheme(darkTheme = false) {
        PreviewAdaptiveNavScaffold(selectedTab = PreviewNavTab.ATTENDANCE) {
            AttendanceRecordContent(
                uiState = AttendanceRecordUiState(
                    requests = emptyList(),
                    userMap = PreviewData.userMap,
                    selectedYear = 2026,
                    selectedMonth = Calendar.NOVEMBER,
                    isLoading = true
                ),
                onBack = {},
                onMonthChanged = { _, _ -> }
            )
        }
    }
}

// ---------------------------------------------------------------------------
// 5. Calls & Enquiries (all tabs)
// ---------------------------------------------------------------------------

@Preview(name = "Calls - All Enquiries Tab", group = "5. Calls", showBackground = true)
@Composable
private fun DayCallsAllEnquiriesPreview() {
    TechnoVisionTheme(darkTheme = false) {
        PreviewAdaptiveNavScaffold(selectedTab = PreviewNavTab.CALLS) {
            CallsContent(
                uiState = CallsUiState(
                    selectedTab = 0,
                    enquiries = sampleDayEnquiries,
                    callLogs = sampleDayCallLogs,
                    currentStaffName = "Reception Desk"
                ),
                onBack = {},
                onSelectTab = {},
                onSearchChange = {},
                onStatusFilterSelect = {},
                onOpenNewEnquiry = {},
                onOpenEditEnquiry = {},
                onCloseAddEditSheet = {},
                onPhoneChange = {},
                onSaveEnquiry = { _, _, _, _, _, _, _, _ -> },
                onDeleteEnquiry = {},
                onOpenCallLogger = {},
                onCloseCallLogger = {},
                onSaveCallRecord = { _, _, _, _, _, _, _, _ -> },
                onOpenBulkImport = {},
                onCloseBulkImport = {},
                onImportBulkNumbers = { _, _, _, _ -> },
                onDialLead = {},
                onWhatsAppPhone = {},
                onDismissPostCallPrompt = {},
                onQuickLogCall = {},
                onOpenCallLoggerFromPrompt = {},
                onEnrollStudent = { _, _, _, _ -> }
            )
        }
    }
}

@Preview(name = "Calls - Follow-ups Due Tab", group = "5. Calls", showBackground = true)
@Composable
private fun DayCallsFollowUpsPreview() {
    TechnoVisionTheme(darkTheme = false) {
        PreviewAdaptiveNavScaffold(selectedTab = PreviewNavTab.CALLS) {
            CallsContent(
                uiState = CallsUiState(
                    selectedTab = 1,
                    enquiries = sampleDayEnquiries,
                    callLogs = sampleDayCallLogs,
                    currentStaffName = "Reception Desk"
                ),
                onBack = {},
                onSelectTab = {},
                onSearchChange = {},
                onStatusFilterSelect = {},
                onOpenNewEnquiry = {},
                onOpenEditEnquiry = {},
                onCloseAddEditSheet = {},
                onPhoneChange = {},
                onSaveEnquiry = { _, _, _, _, _, _, _, _ -> },
                onDeleteEnquiry = {},
                onOpenCallLogger = {},
                onCloseCallLogger = {},
                onSaveCallRecord = { _, _, _, _, _, _, _, _ -> },
                onOpenBulkImport = {},
                onCloseBulkImport = {},
                onImportBulkNumbers = { _, _, _, _ -> },
                onDialLead = {},
                onWhatsAppPhone = {},
                onDismissPostCallPrompt = {},
                onQuickLogCall = {},
                onOpenCallLoggerFromPrompt = {},
                onEnrollStudent = { _, _, _, _ -> }
            )
        }
    }
}

@Preview(name = "Calls - Call Log Tab", group = "5. Calls", showBackground = true)
@Composable
private fun DayCallsCallLogPreview() {
    TechnoVisionTheme(darkTheme = false) {
        PreviewAdaptiveNavScaffold(selectedTab = PreviewNavTab.CALLS) {
            CallsContent(
                uiState = CallsUiState(
                    selectedTab = 2,
                    enquiries = sampleDayEnquiries,
                    callLogs = sampleDayCallLogs,
                    currentStaffName = "Reception Desk"
                ),
                onBack = {},
                onSelectTab = {},
                onSearchChange = {},
                onStatusFilterSelect = {},
                onOpenNewEnquiry = {},
                onOpenEditEnquiry = {},
                onCloseAddEditSheet = {},
                onPhoneChange = {},
                onSaveEnquiry = { _, _, _, _, _, _, _, _ -> },
                onDeleteEnquiry = {},
                onOpenCallLogger = {},
                onCloseCallLogger = {},
                onSaveCallRecord = { _, _, _, _, _, _, _, _ -> },
                onOpenBulkImport = {},
                onCloseBulkImport = {},
                onImportBulkNumbers = { _, _, _, _ -> },
                onDialLead = {},
                onWhatsAppPhone = {},
                onDismissPostCallPrompt = {},
                onQuickLogCall = {},
                onOpenCallLoggerFromPrompt = {},
                onEnrollStudent = { _, _, _, _ -> }
            )
        }
    }
}

// ---------------------------------------------------------------------------
// 6. Payments
// ---------------------------------------------------------------------------

@Preview(name = "Payments - Default", group = "6. Payments", showBackground = true)
@Composable
private fun DayPaymentsPreview() {
    TechnoVisionTheme(darkTheme = false) {
        PreviewAdaptiveNavScaffold(selectedTab = PreviewNavTab.PAYMENTS) {
            PaymentsContent(
                uiState = PaymentsUiState(
                    studentList = PreviewData.students,
                    selectedStudent = PreviewData.students[0],
                    expectedTotalFees = 4000L,
                    totalPaid = 3500L,
                    amountPaid = "500",
                    paymentHistory = PreviewData.feePayments,
                    isLoadingStudents = false,
                    currentUserRole = "owner"
                ),
                onBack = {},
                onNavigateToGlobalHistory = {},
                onSelectStudent = {},
                onChangeStudent = {},
                onSearchQueryChange = {},
                onAmountChange = {},
                onMethodChange = {},
                onRemarksChange = {},
                onPaymentDateChange = {},
                onSetDatePickerVisible = {},
                onSetMethodExpanded = {},
                onSetPaymentToDelete = {},
                onSubmitPayment = {},
                onConfirmDeletePayment = {}
            )
        }
    }
}

@Preview(name = "Payment History", group = "6. Payments", showBackground = true)
@Composable
private fun DayPaymentHistoryPreview() {
    TechnoVisionTheme(darkTheme = false) {
        PreviewAdaptiveNavScaffold(selectedTab = PreviewNavTab.PAYMENTS) {
            PaymentHistoryContent(
                uiState = PaymentHistoryUiState(
                    paymentHistory = PreviewData.feePayments,
                    studentsMap = PreviewData.studentsMap,
                    isLoading = false,
                    currentUserRole = "owner"
                ),
                onBack = {},
                onSearchQueryChange = {},
                onMethodFilterChange = {},
                onSetPaymentToDelete = {},
                onConfirmDeletePayment = {}
            )
        }
    }
}

// ---------------------------------------------------------------------------
// 7. Timings, Staff, Activity History, Settings
// ---------------------------------------------------------------------------

@Preview(name = "Class Timings", group = "7. Operations", showBackground = true)
@Composable
private fun DayClassTimingsPreview() {
    TechnoVisionTheme(darkTheme = false) {
        PreviewAdaptiveNavScaffold(selectedTab = PreviewNavTab.TIMINGS) {
            ClassTimingsContent(
                uiState = ClassTimingsUiState(
                    studentList = PreviewData.students,
                    isLoading = false
                ),
                onBack = {},
                onViewSelected = {}
            )
        }
    }
}

@Preview(name = "Manage Staff", group = "7. Operations", showBackground = true)
@Composable
private fun DayManageStaffPreview() {
    TechnoVisionTheme(darkTheme = false) {
        PreviewAdaptiveNavScaffold {
            ManageStaffContent(
                uiState = ManageStaffUiState(
                    staffList = PreviewData.allStaff,
                    isLoading = false
                ),
                onBack = {},
                onCreateStaff = { _, _, _, _, _, _ -> },
                onUpdateStaff = { _, _, _, _, _ -> },
                onDeleteStaff = { _, _ -> }
            )
        }
    }
}

@Preview(name = "Activity History", group = "7. Operations", showBackground = true)
@Composable
private fun DayActivityHistoryPreview() {
    TechnoVisionTheme(darkTheme = false) {
        PreviewAdaptiveNavScaffold {
            ActivityHistoryContent(
                uiState = ActivityHistoryUiState(
                    logs = PreviewData.systemLogs,
                    userMap = PreviewData.userMap,
                    isLoading = false
                ),
                onBack = {},
                onShowAllHistoryChanged = {},
                onCustomDateSelected = {},
                onTimeSlotSelected = {},
                onCategorySelected = {}
            )
        }
    }
}

@Preview(name = "Settings - Online", group = "7. Operations", showBackground = true)
@Composable
private fun DaySettingsOnlinePreview() {
    TechnoVisionTheme(darkTheme = false, dynamicColor = false) {
        PreviewAdaptiveNavScaffold(selectedTab = PreviewNavTab.SETTINGS, role = "owner") {
            SettingsContent(
                uiState = SettingsUiState(
                    userName = "Soumit Das",
                    userEmail = "soumit@technovision.com",
                    userRole = "owner",
                    themeMode = ThemeMode.LIGHT,
                    dynamicColor = true,
                    supportsDynamicColor = true,
                    isOnline = true,
                    lastSyncedMillis = 1764667000000L,
                    currentVersionName = "3.2.3",
                    currentVersionCode = 30203L
                ),
                onBack = {},
                onThemeModeSelected = {},
                onDynamicColorChanged = {},
                onSyncNow = {},
                onSignOut = {}
            )
        }
    }
}

@Preview(name = "Settings - Offline", group = "7. Operations", showBackground = true)
@Composable
private fun DaySettingsOfflinePreview() {
    TechnoVisionTheme(darkTheme = false, dynamicColor = false, isOnline = false) {
        PreviewAdaptiveNavScaffold(selectedTab = PreviewNavTab.SETTINGS, role = "faculty") {
            SettingsContent(
                uiState = SettingsUiState(
                    userName = "Ananya Roy",
                    userEmail = "ananya@technovision.com",
                    userRole = "faculty",
                    themeMode = ThemeMode.LIGHT,
                    dynamicColor = false,
                    supportsDynamicColor = true,
                    isOnline = false,
                    pendingSyncCount = 2,
                    currentVersionName = "3.2.3",
                    currentVersionCode = 30203L
                ),
                onBack = {},
                onThemeModeSelected = {},
                onDynamicColorChanged = {},
                onSyncNow = {},
                onSignOut = {}
            )
        }
    }
}

// ---------------------------------------------------------------------------
// 8. App Update (all 9 situations)
// ---------------------------------------------------------------------------

@Preview(name = "Update - 1. Checking", group = "8. Update", showBackground = true)
@Composable
private fun DayUpdateCheckingPreview() {
    TechnoVisionTheme(darkTheme = false) {
        PreviewAdaptiveNavScaffold {
            UpdateContent(
                uiState = UpdateUiState(
                    currentVersionName = "2.1.0",
                    currentVersionCode = 21,
                    isChecking = true
                ),
                onBack = {},
                onCheckForUpdates = {},
                onStartDownload = {}
            )
        }
    }
}

@Preview(name = "Update - 2. Check Error", group = "8. Update", showBackground = true)
@Composable
private fun DayUpdateErrorPreview() {
    TechnoVisionTheme(darkTheme = false) {
        PreviewAdaptiveNavScaffold {
            UpdateContent(
                uiState = UpdateUiState(
                    currentVersionName = "2.1.0",
                    currentVersionCode = 21,
                    errorMessage = "Unable to connect to the update server. Check your internet connection."
                ),
                onBack = {},
                onCheckForUpdates = {},
                onStartDownload = {}
            )
        }
    }
}

@Preview(name = "Update - 3. Up To Date", group = "8. Update", showBackground = true)
@Composable
private fun DayUpdateUpToDatePreview() {
    TechnoVisionTheme(darkTheme = false) {
        PreviewAdaptiveNavScaffold {
            UpdateContent(
                uiState = UpdateUiState(
                    currentVersionName = "2.1.0",
                    currentVersionCode = 21,
                    isUpToDate = true
                ),
                onBack = {},
                onCheckForUpdates = {},
                onStartDownload = {}
            )
        }
    }
}

@Preview(name = "Update - 4. Available", group = "8. Update", showBackground = true)
@Composable
private fun DayUpdateAvailablePreview() {
    TechnoVisionTheme(darkTheme = false) {
        PreviewAdaptiveNavScaffold {
            UpdateContent(
                uiState = UpdateUiState(
                    currentVersionName = "2.1.0",
                    currentVersionCode = 21,
                    updateInfo = sampleUpdateInfo
                ),
                onBack = {},
                onCheckForUpdates = {},
                onStartDownload = {}
            )
        }
    }
}

@Preview(name = "Update - 5. Downloading", group = "8. Update", showBackground = true)
@Composable
private fun DayUpdateDownloadingPreview() {
    TechnoVisionTheme(darkTheme = false) {
        PreviewAdaptiveNavScaffold {
            UpdateContent(
                uiState = UpdateUiState(
                    currentVersionName = "2.1.0",
                    currentVersionCode = 21,
                    updateInfo = sampleUpdateInfo,
                    downloadStatus = DownloadStatus.Progress(
                        downloadedBytes = 7_110_000L,
                        totalBytes = 15_800_000L,
                        progress = 0.45f
                    )
                ),
                onBack = {},
                onCheckForUpdates = {},
                onStartDownload = {}
            )
        }
    }
}

@Preview(name = "Update - 6. Ready To Install", group = "8. Update", showBackground = true)
@Composable
private fun DayUpdateReadyToInstallPreview() {
    TechnoVisionTheme(darkTheme = false) {
        PreviewAdaptiveNavScaffold {
            UpdateContent(
                uiState = UpdateUiState(
                    currentVersionName = "2.1.0",
                    currentVersionCode = 21,
                    updateInfo = sampleUpdateInfo,
                    downloadStatus = DownloadStatus.Completed(File("TechnoVision.apk"))
                ),
                onBack = {},
                onCheckForUpdates = {},
                onStartDownload = {}
            )
        }
    }
}

@Preview(name = "Update - 7. Install Permission Needed", group = "8. Update", showBackground = true)
@Composable
private fun DayUpdatePermissionNeededPreview() {
    TechnoVisionTheme(darkTheme = false) {
        Surface(modifier = Modifier.fillMaxSize()) {
            UpdateContent(
                uiState = UpdateUiState(
                    currentVersionName = "2.1.0",
                    currentVersionCode = 21,
                    updateInfo = sampleUpdateInfo,
                    downloadStatus = DownloadStatus.Completed(File("TechnoVision.apk")),
                    showPermissionGuidance = true
                ),
                isForced = true,
                onBack = {},
                onCheckForUpdates = {},
                onStartDownload = {}
            )
        }
    }
}

@Preview(name = "Update - 8. Download Failed", group = "8. Update", showBackground = true)
@Composable
private fun DayUpdateDownloadFailedPreview() {
    TechnoVisionTheme(darkTheme = false) {
        PreviewAdaptiveNavScaffold {
            UpdateContent(
                uiState = UpdateUiState(
                    currentVersionName = "2.1.0",
                    currentVersionCode = 21,
                    updateInfo = sampleUpdateInfo,
                    downloadStatus = DownloadStatus.Failed("Connection lost during download")
                ),
                onBack = {},
                onCheckForUpdates = {},
                onStartDownload = {}
            )
        }
    }
}

@Preview(name = "Update - 9. Startup Update Required (Forced)", group = "8. Update", showBackground = true)
@Composable
private fun DayStartupUpdateRequiredPreview() {
    TechnoVisionTheme(darkTheme = false) {
        Surface(modifier = Modifier.fillMaxSize()) {
            UpdateContent(
                uiState = UpdateUiState(
                    currentVersionName = "2.1.0",
                    currentVersionCode = 21,
                    updateInfo = sampleUpdateInfo
                ),
                isForced = true,
                onBack = {},
                onCheckForUpdates = {},
                onStartDownload = {}
            )
        }
    }
}

// ---------------------------------------------------------------------------
// 9. Extra Situations & Edge States (Day Theme)
// ---------------------------------------------------------------------------

@Preview(name = "Auth - Loading", group = "9. Extra Situations", showBackground = true)
@Composable
private fun DayAuthLoadingPreview() {
    TechnoVisionTheme(darkTheme = false) {
        Surface(modifier = Modifier.fillMaxSize()) {
            AuthContent(
                uiState = AuthUiState(
                    email = "soumit@technovision.com",
                    password = "••••••••",
                    isLoading = true
                ),
                onEmailChange = {},
                onPasswordChange = {},
                onTogglePasswordVisibility = {},
                onLogin = {},
                onForgotPassword = {}
            )
        }
    }
}

@Preview(name = "Auth - Error", group = "9. Extra Situations", showBackground = true)
@Composable
private fun DayAuthErrorPreview() {
    TechnoVisionTheme(darkTheme = false) {
        Surface(modifier = Modifier.fillMaxSize()) {
            AuthContent(
                uiState = AuthUiState(
                    email = "wrong@technovision.com",
                    password = "••••••",
                    statusMessage = "Invalid email or password. Please try again.",
                    isError = true
                ),
                onEmailChange = {},
                onPasswordChange = {},
                onTogglePasswordVisibility = {},
                onLogin = {},
                onForgotPassword = {}
            )
        }
    }
}

@Preview(name = "All Students - Loading", group = "9. Extra Situations", showBackground = true)
@Composable
private fun DayAllStudentsLoadingPreview() {
    TechnoVisionTheme(darkTheme = false) {
        PreviewAdaptiveNavScaffold(selectedTab = PreviewNavTab.STUDENTS) {
            AllStudentsContent(
                uiState = AllStudentsUiState(
                    isLoading = true,
                    userRole = "owner"
                ),
                onSearchQueryChange = {},
                onBack = {},
                onNavigateToUpdateDelete = {},
                onNavigateToViewer = {}
            )
        }
    }
}

@Preview(name = "Add Student - Validation Error", group = "9. Extra Situations", showBackground = true)
@Composable
private fun DayAddStudentErrorPreview() {
    TechnoVisionTheme(darkTheme = false) {
        PreviewAdaptiveNavScaffold(selectedTab = PreviewNavTab.STUDENTS) {
            AddStudentContent(
                uiState = AddStudentUiState(
                    fullName = "Aarav",
                    attemptedSubmit = true,
                    errorMessage = "Please fill in all required fields and select at least one batch day."
                ),
                onBack = {},
                onFullNameChanged = {},
                onClassChanged = {},
                onSchoolChanged = {},
                onGenderChanged = {},
                onDobChanged = {},
                onAdmissionDateChanged = {},
                onFatherNameChanged = {},
                onMotherNameChanged = {},
                onMonthlyInstallmentChanged = {},
                onPhoneChanged = {},
                onAltPhoneChanged = {},
                onDayScheduleChanged = { _, _ -> },
                onEnrollClicked = {}
            )
        }
    }
}

@Preview(name = "Add Student - Offline", group = "9. Extra Situations", showBackground = true)
@Composable
private fun DayAddStudentOfflinePreview() {
    TechnoVisionTheme(darkTheme = false, isOnline = false) {
        PreviewAdaptiveNavScaffold(selectedTab = PreviewNavTab.STUDENTS) {
            AddStudentContent(
                uiState = AddStudentUiState(
                    fullName = PreviewData.sampleStudent.fullName,
                    selectedClass = PreviewData.sampleStudent.studentClass,
                    isOnline = false
                ),
                onBack = {},
                onFullNameChanged = {},
                onClassChanged = {},
                onSchoolChanged = {},
                onGenderChanged = {},
                onDobChanged = {},
                onAdmissionDateChanged = {},
                onFatherNameChanged = {},
                onMotherNameChanged = {},
                onMonthlyInstallmentChanged = {},
                onPhoneChanged = {},
                onAltPhoneChanged = {},
                onDayScheduleChanged = { _, _ -> },
                onEnrollClicked = {}
            )
        }
    }
}

@Preview(name = "Take Attendance - Loading", group = "9. Extra Situations", showBackground = true)
@Composable
private fun DayTakeAttendanceLoadingPreview() {
    TechnoVisionTheme(darkTheme = false) {
        PreviewAdaptiveNavScaffold(selectedTab = PreviewNavTab.ATTENDANCE) {
            TakeAttendanceContent(
                uiState = TakeAttendanceUiState(
                    isLoadingStudents = true,
                    currentUserName = PreviewData.facultyStaff1.fullName
                ),
                onBack = {},
                onNavigateToHistory = {},
                onSelectTimeSlot = {},
                onToggleAttendance = {},
                onSetAllAttendance = {},
                onAddAdditionalStudent = {},
                onRemoveAdditionalStudent = {},
                onSearchQueryChange = {},
                onSetSearchExpanded = {},
                onSaveAttendance = {}
            )
        }
    }
}

@Preview(name = "Give Attendance - Empty", group = "9. Extra Situations", showBackground = true)
@Composable
private fun DayGiveAttendanceEmptyPreview() {
    TechnoVisionTheme(darkTheme = false) {
        PreviewAdaptiveNavScaffold(selectedTab = PreviewNavTab.ATTENDANCE, role = "faculty") {
            GiveAttendanceContent(
                uiState = GiveAttendanceUiState(
                    requests = emptyList(),
                    teacherName = PreviewData.facultyStaff1.fullName,
                    teacherId = PreviewData.facultyStaff1.id,
                    isLoading = false
                ),
                onBack = {},
                onNavigateToViewer = null,
                onDateSelected = {},
                onTimeSlotSelected = {},
                onSubmitRequest = {}
            )
        }
    }
}

@Preview(name = "Verify Attendance - Empty", group = "9. Extra Situations", showBackground = true)
@Composable
private fun DayVerifyAttendanceEmptyPreview() {
    TechnoVisionTheme(darkTheme = false) {
        PreviewAdaptiveNavScaffold(selectedTab = PreviewNavTab.ATTENDANCE) {
            VerifyAttendanceContent(
                uiState = VerifyAttendanceUiState(
                    requests = emptyList(),
                    userMap = PreviewData.userMap,
                    currentAdminName = PreviewData.ownerStaff.fullName,
                    isLoading = false
                ),
                onBack = {},
                onNavigateToViewer = null,
                onVerify = {},
                onReject = {}
            )
        }
    }
}

@Preview(name = "Payments - No Student Selected", group = "9. Extra Situations", showBackground = true)
@Composable
private fun DayPaymentsPickerPreview() {
    TechnoVisionTheme(darkTheme = false) {
        PreviewAdaptiveNavScaffold(selectedTab = PreviewNavTab.PAYMENTS) {
            PaymentsContent(
                uiState = PaymentsUiState(
                    studentList = PreviewData.students,
                    selectedStudent = null,
                    isLoadingStudents = false,
                    currentUserRole = "owner"
                ),
                onBack = {},
                onNavigateToGlobalHistory = {},
                onSelectStudent = {},
                onChangeStudent = {},
                onSearchQueryChange = {},
                onAmountChange = {},
                onMethodChange = {},
                onRemarksChange = {},
                onPaymentDateChange = {},
                onSetDatePickerVisible = {},
                onSetMethodExpanded = {},
                onSetPaymentToDelete = {},
                onSubmitPayment = {},
                onConfirmDeletePayment = {}
            )
        }
    }
}

@Preview(name = "Payments - Loading", group = "9. Extra Situations", showBackground = true)
@Composable
private fun DayPaymentsLoadingPreview() {
    TechnoVisionTheme(darkTheme = false) {
        PreviewAdaptiveNavScaffold(selectedTab = PreviewNavTab.PAYMENTS) {
            PaymentsContent(
                uiState = PaymentsUiState(
                    isLoadingStudents = true,
                    currentUserRole = "owner"
                ),
                onBack = {},
                onNavigateToGlobalHistory = {},
                onSelectStudent = {},
                onChangeStudent = {},
                onSearchQueryChange = {},
                onAmountChange = {},
                onMethodChange = {},
                onRemarksChange = {},
                onPaymentDateChange = {},
                onSetDatePickerVisible = {},
                onSetMethodExpanded = {},
                onSetPaymentToDelete = {},
                onSubmitPayment = {},
                onConfirmDeletePayment = {}
            )
        }
    }
}

@Preview(name = "Payment History - Filtered (UPI)", group = "9. Extra Situations", showBackground = true)
@Composable
private fun DayPaymentHistoryUpiPreview() {
    TechnoVisionTheme(darkTheme = false) {
        PreviewAdaptiveNavScaffold(selectedTab = PreviewNavTab.PAYMENTS) {
            PaymentHistoryContent(
                uiState = PaymentHistoryUiState(
                    paymentHistory = PreviewData.feePayments,
                    studentsMap = PreviewData.studentsMap,
                    selectedMethodFilter = "UPI",
                    filteredPayments = PreviewData.feePayments.filter { it.paymentMethod.equals("UPI", ignoreCase = true) },
                    isLoading = false,
                    currentUserRole = "owner"
                ),
                onBack = {},
                onSearchQueryChange = {},
                onMethodFilterChange = {},
                onSetPaymentToDelete = {},
                onConfirmDeletePayment = {}
            )
        }
    }
}

@Preview(name = "Settings - Syncing", group = "9. Extra Situations", showBackground = true)
@Composable
private fun DaySettingsSyncingPreview() {
    TechnoVisionTheme(darkTheme = false, dynamicColor = false) {
        PreviewAdaptiveNavScaffold(selectedTab = PreviewNavTab.SETTINGS, role = "owner") {
            SettingsContent(
                uiState = SettingsUiState(
                    userName = "Soumit Das",
                    userEmail = "soumit@technovision.com",
                    userRole = "owner",
                    themeMode = ThemeMode.LIGHT,
                    dynamicColor = true,
                    supportsDynamicColor = true,
                    isOnline = true,
                    isSyncing = true,
                    pendingSyncCount = 3,
                    lastSyncedMillis = 1764667000000L,
                    currentVersionName = "3.2.3",
                    currentVersionCode = 30203L
                ),
                onBack = {},
                onThemeModeSelected = {},
                onDynamicColorChanged = {},
                onSyncNow = {},
                onSignOut = {}
            )
        }
    }
}
