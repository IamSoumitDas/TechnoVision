package com.soumit.technovision.ui.common

import androidx.compose.runtime.Composable
import com.soumit.technovision.ui.screens.activityhistory.ActivityHistoryScreenPreviewDark
import com.soumit.technovision.ui.screens.activityhistory.ActivityHistoryScreenPreviewLight
import com.soumit.technovision.ui.screens.attendance.AttendanceHistoryScreenPreviewDark
import com.soumit.technovision.ui.screens.attendance.AttendanceHistoryScreenPreviewLight
import com.soumit.technovision.ui.screens.attendance.AttendanceRecordScreenPreview
import com.soumit.technovision.ui.screens.attendance.GiveAttendanceScreenPreviewDark
import com.soumit.technovision.ui.screens.attendance.GiveAttendanceScreenPreviewLight
import com.soumit.technovision.ui.screens.attendance.TakeAttendanceScreenPreviewDark
import com.soumit.technovision.ui.screens.attendance.TakeAttendanceScreenPreviewLight
import com.soumit.technovision.ui.screens.attendance.VerifyAttendanceScreenPreviewDark
import com.soumit.technovision.ui.screens.attendance.VerifyAttendanceScreenPreviewLight
import com.soumit.technovision.ui.screens.auth.AuthScreenPreviewDark
import com.soumit.technovision.ui.screens.auth.AuthScreenPreviewLight
import com.soumit.technovision.ui.screens.calls.CallsScreenPreviewDark
import com.soumit.technovision.ui.screens.calls.CallsScreenPreviewLight
import com.soumit.technovision.ui.screens.classtimings.ClassTimingsScreenPreviewDark
import com.soumit.technovision.ui.screens.classtimings.ClassTimingsScreenPreviewLight
import com.soumit.technovision.ui.screens.dashboard.PortalDashboardPreview
import com.soumit.technovision.ui.screens.payments.PaymentHistoryScreenPreviewDark
import com.soumit.technovision.ui.screens.payments.PaymentHistoryScreenPreviewLight
import com.soumit.technovision.ui.screens.payments.PaymentsScreenPreviewDark
import com.soumit.technovision.ui.screens.payments.PaymentsScreenPreviewLight
import com.soumit.technovision.ui.screens.settings.SettingsScreenPreviewDark
import com.soumit.technovision.ui.screens.settings.SettingsScreenPreviewLight
import com.soumit.technovision.ui.screens.staff.ManageStaffScreenPreviewDark
import com.soumit.technovision.ui.screens.staff.ManageStaffScreenPreviewLight
import com.soumit.technovision.ui.screens.students.AddStudentScreenPreviewDark
import com.soumit.technovision.ui.screens.students.AddStudentScreenPreviewLight
import com.soumit.technovision.ui.screens.students.AllStudentsScreenPreviewDark
import com.soumit.technovision.ui.screens.students.AllStudentsScreenPreviewLight
import com.soumit.technovision.ui.screens.students.BirthdayCalendarMonthViewPreview
import com.soumit.technovision.ui.screens.students.BirthdayCalendarPreview
import com.soumit.technovision.ui.screens.students.SessionEndScreenPreviewDark
import com.soumit.technovision.ui.screens.students.SessionEndScreenPreviewLight
import com.soumit.technovision.ui.screens.students.StudentViewerScreenPreview
import com.soumit.technovision.ui.screens.students.UpdateDeleteScreenPreviewDark
import com.soumit.technovision.ui.screens.students.UpdateDeleteScreenPreviewLight
import com.soumit.technovision.ui.screens.update.StartupUpdateRequiredPreview
import com.soumit.technovision.ui.screens.update.UpdateAvailablePreview
import com.soumit.technovision.ui.screens.update.UpdateDownloadingPreview
import com.soumit.technovision.ui.screens.update.UpdateUpToDatePreview

// ---------------------------------------------------------------------------
// 1. Auth
// ---------------------------------------------------------------------------

@TabletAndTvLightPreviews
@Composable
private fun TabletTvAuthLightPreview() {
    AuthScreenPreviewLight()
}

@TabletAndTvDarkPreviews
@Composable
private fun TabletTvAuthDarkPreview() {
    AuthScreenPreviewDark()
}

// ---------------------------------------------------------------------------
// 2. Dashboard
// ---------------------------------------------------------------------------

@TabletAndTvLightPreviews
@TabletAndTvDarkPreviews
@Composable
private fun TabletTvPortalDashboardPreview() {
    PortalDashboardPreview()
}

// ---------------------------------------------------------------------------
// 3. Students
// ---------------------------------------------------------------------------

@TabletAndTvLightPreviews
@Composable
private fun TabletTvAllStudentsLightPreview() {
    AllStudentsScreenPreviewLight()
}

@TabletAndTvDarkPreviews
@Composable
private fun TabletTvAllStudentsDarkPreview() {
    AllStudentsScreenPreviewDark()
}

@TabletAndTvLightPreviews
@Composable
private fun TabletTvAddStudentLightPreview() {
    AddStudentScreenPreviewLight()
}

@TabletAndTvDarkPreviews
@Composable
private fun TabletTvAddStudentDarkPreview() {
    AddStudentScreenPreviewDark()
}

@TabletAndTvLightPreviews
@TabletAndTvDarkPreviews
@Composable
private fun TabletTvStudentViewerPreview() {
    StudentViewerScreenPreview()
}

@TabletAndTvLightPreviews
@Composable
private fun TabletTvUpdateDeleteStudentLightPreview() {
    UpdateDeleteScreenPreviewLight()
}

@TabletAndTvDarkPreviews
@Composable
private fun TabletTvUpdateDeleteStudentDarkPreview() {
    UpdateDeleteScreenPreviewDark()
}

@TabletAndTvLightPreviews
@TabletAndTvDarkPreviews
@Composable
private fun TabletTvBirthdayCalendarPreview() {
    BirthdayCalendarPreview()
}

@TabletAndTvLightPreviews
@TabletAndTvDarkPreviews
@Composable
private fun TabletTvBirthdayCalendarMonthViewPreview() {
    BirthdayCalendarMonthViewPreview()
}

@TabletAndTvLightPreviews
@Composable
private fun TabletTvSessionEndLightPreview() {
    SessionEndScreenPreviewLight()
}

@TabletAndTvDarkPreviews
@Composable
private fun TabletTvSessionEndDarkPreview() {
    SessionEndScreenPreviewDark()
}

// ---------------------------------------------------------------------------
// 4. Attendance
// ---------------------------------------------------------------------------

@TabletAndTvLightPreviews
@Composable
private fun TabletTvTakeAttendanceLightPreview() {
    TakeAttendanceScreenPreviewLight()
}

@TabletAndTvDarkPreviews
@Composable
private fun TabletTvTakeAttendanceDarkPreview() {
    TakeAttendanceScreenPreviewDark()
}

@TabletAndTvLightPreviews
@Composable
private fun TabletTvAttendanceHistoryLightPreview() {
    AttendanceHistoryScreenPreviewLight()
}

@TabletAndTvDarkPreviews
@Composable
private fun TabletTvAttendanceHistoryDarkPreview() {
    AttendanceHistoryScreenPreviewDark()
}

@TabletAndTvLightPreviews
@Composable
private fun TabletTvGiveAttendanceLightPreview() {
    GiveAttendanceScreenPreviewLight()
}

@TabletAndTvDarkPreviews
@Composable
private fun TabletTvGiveAttendanceDarkPreview() {
    GiveAttendanceScreenPreviewDark()
}

@TabletAndTvLightPreviews
@Composable
private fun TabletTvVerifyAttendanceLightPreview() {
    VerifyAttendanceScreenPreviewLight()
}

@TabletAndTvDarkPreviews
@Composable
private fun TabletTvVerifyAttendanceDarkPreview() {
    VerifyAttendanceScreenPreviewDark()
}

@TabletAndTvLightPreviews
@TabletAndTvDarkPreviews
@Composable
private fun TabletTvAttendanceRecordPreview() {
    AttendanceRecordScreenPreview()
}

// ---------------------------------------------------------------------------
// 5. Calls
// ---------------------------------------------------------------------------

@TabletAndTvLightPreviews
@Composable
private fun TabletTvCallsLightPreview() {
    CallsScreenPreviewLight()
}

@TabletAndTvDarkPreviews
@Composable
private fun TabletTvCallsDarkPreview() {
    CallsScreenPreviewDark()
}

// ---------------------------------------------------------------------------
// 6. Payments
// ---------------------------------------------------------------------------

@TabletAndTvLightPreviews
@Composable
private fun TabletTvPaymentsLightPreview() {
    PaymentsScreenPreviewLight()
}

@TabletAndTvDarkPreviews
@Composable
private fun TabletTvPaymentsDarkPreview() {
    PaymentsScreenPreviewDark()
}

@TabletAndTvLightPreviews
@Composable
private fun TabletTvPaymentHistoryLightPreview() {
    PaymentHistoryScreenPreviewLight()
}

@TabletAndTvDarkPreviews
@Composable
private fun TabletTvPaymentHistoryDarkPreview() {
    PaymentHistoryScreenPreviewDark()
}

// ---------------------------------------------------------------------------
// 7. Operations
// ---------------------------------------------------------------------------

@TabletAndTvLightPreviews
@Composable
private fun TabletTvClassTimingsLightPreview() {
    ClassTimingsScreenPreviewLight()
}

@TabletAndTvDarkPreviews
@Composable
private fun TabletTvClassTimingsDarkPreview() {
    ClassTimingsScreenPreviewDark()
}

@TabletAndTvLightPreviews
@Composable
private fun TabletTvManageStaffLightPreview() {
    ManageStaffScreenPreviewLight()
}

@TabletAndTvDarkPreviews
@Composable
private fun TabletTvManageStaffDarkPreview() {
    ManageStaffScreenPreviewDark()
}

@TabletAndTvLightPreviews
@Composable
private fun TabletTvActivityHistoryLightPreview() {
    ActivityHistoryScreenPreviewLight()
}

@TabletAndTvDarkPreviews
@Composable
private fun TabletTvActivityHistoryDarkPreview() {
    ActivityHistoryScreenPreviewDark()
}

@TabletAndTvLightPreviews
@Composable
private fun TabletTvSettingsLightPreview() {
    SettingsScreenPreviewLight()
}

@TabletAndTvDarkPreviews
@Composable
private fun TabletTvSettingsDarkPreview() {
    SettingsScreenPreviewDark()
}

// ---------------------------------------------------------------------------
// 8. Update
// ---------------------------------------------------------------------------

@TabletAndTvLightPreviews
@TabletAndTvDarkPreviews
@Composable
private fun TabletTvUpdateUpToDatePreview() {
    UpdateUpToDatePreview()
}

@TabletAndTvLightPreviews
@TabletAndTvDarkPreviews
@Composable
private fun TabletTvUpdateAvailablePreview() {
    UpdateAvailablePreview()
}

@TabletAndTvLightPreviews
@TabletAndTvDarkPreviews
@Composable
private fun TabletTvUpdateDownloadingPreview() {
    UpdateDownloadingPreview()
}

@TabletAndTvLightPreviews
@TabletAndTvDarkPreviews
@Composable
private fun TabletTvStartupUpdateRequiredPreview() {
    StartupUpdateRequiredPreview()
}
