package com.soumit.technovision.navigation

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Assignment
import androidx.compose.material.icons.automirrored.filled.FactCheck
import androidx.compose.material.icons.automirrored.filled.PhoneCallback
import androidx.compose.material.icons.filled.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.toRoute
import com.soumit.technovision.data.model.PortalAction
import com.soumit.technovision.data.model.PortalSectionModel
import com.soumit.technovision.ui.screens.activityhistory.ActivityHistoryScreen
import com.soumit.technovision.ui.screens.attendance.AttendanceHistoryScreen
import com.soumit.technovision.ui.screens.attendance.AttendanceRecordScreen
import com.soumit.technovision.ui.screens.attendance.GiveAttendanceScreen
import com.soumit.technovision.ui.screens.attendance.TakeAttendanceScreen
import com.soumit.technovision.ui.screens.attendance.VerifyAttendanceScreen
import com.soumit.technovision.ui.screens.auth.AuthScreen
import com.soumit.technovision.ui.screens.calls.CallsScreen
import com.soumit.technovision.ui.screens.classtimings.ClassTimingsScreen
import com.soumit.technovision.ui.screens.dashboard.PortalDashboardScreen
import com.soumit.technovision.ui.screens.payments.PaymentHistoryScreen
import com.soumit.technovision.ui.screens.payments.PaymentsScreen
import com.soumit.technovision.ui.screens.settings.SettingsScreen
import com.soumit.technovision.ui.screens.staff.ManageStaffScreen
import com.soumit.technovision.ui.screens.students.AddStudentScreen
import com.soumit.technovision.ui.screens.students.AllStudentsScreen
import com.soumit.technovision.ui.screens.students.BirthdayCalendarScreen
import com.soumit.technovision.ui.screens.students.StudentViewerScreen
import com.soumit.technovision.ui.screens.students.UpdateDeleteStudentScreen
import com.soumit.technovision.ui.screens.update.UpdateScreen

@Composable
fun AppNavHost(
    navController: NavHostController,
    modifier: Modifier = Modifier,
    startDestination: Any = Screen.Auth
) {
    NavHost(
        navController = navController,
        startDestination = startDestination,
        modifier = modifier,
        enterTransition = {
            slideInHorizontally(
                initialOffsetX = { fullWidth -> fullWidth },
                animationSpec = tween(durationMillis = 300, easing = FastOutSlowInEasing)
            ) + fadeIn(animationSpec = tween(durationMillis = 300))
        },
        exitTransition = {
            slideOutHorizontally(
                targetOffsetX = { fullWidth -> -fullWidth },
                animationSpec = tween(durationMillis = 300, easing = FastOutSlowInEasing)
            ) + fadeOut(animationSpec = tween(durationMillis = 300))
        },
        popEnterTransition = {
            slideInHorizontally(
                initialOffsetX = { fullWidth -> -fullWidth },
                animationSpec = tween(durationMillis = 300, easing = FastOutSlowInEasing)
            ) + fadeIn(animationSpec = tween(durationMillis = 300))
        },
        popExitTransition = {
            slideOutHorizontally(
                targetOffsetX = { fullWidth -> fullWidth },
                animationSpec = tween(durationMillis = 300, easing = FastOutSlowInEasing)
            ) + fadeOut(animationSpec = tween(durationMillis = 300))
        },
        predictivePopEnterTransition = { _ ->
            slideInHorizontally(
                initialOffsetX = { fullWidth -> -fullWidth },
                animationSpec = tween(durationMillis = 300, easing = FastOutSlowInEasing)
            ) + fadeIn(animationSpec = tween(durationMillis = 300))
        },
        predictivePopExitTransition = { _ ->
            slideOutHorizontally(
                targetOffsetX = { fullWidth -> fullWidth },
                animationSpec = tween(durationMillis = 300, easing = FastOutSlowInEasing)
            ) + fadeOut(animationSpec = tween(durationMillis = 300))
        }
    ) {
        // Auth Screen
        composable<Screen.Auth> {
            AuthScreen(
                onLoginSuccess = { userRole ->
                    val destination: Any = when (userRole.lowercase()) {
                        "owner" -> Screen.OwnerHome
                        "faculty" -> Screen.FacultyHome
                        "receptionist" -> Screen.ReceptionistHome
                        else -> Screen.Auth
                    }
                    navController.navigate(destination) {
                        popUpTo<Screen.Auth> { inclusive = true }
                    }
                }
            )
        }

        // 1. Owner Portal Route
        composable<Screen.OwnerHome> {
            PortalDashboardScreen(
                portalTitle = "Owner Portal",
                roleSubtitle = "Techno Vision Portal",
                sections = listOf(
                    PortalSectionModel(
                        title = "Admission",
                        actions = listOf(
                            PortalAction("Calls", "Student queries and follow-up calls", Icons.AutoMirrored.Filled.PhoneCallback) { navController.navigate(Screen.Calls) }
                        )
                    ),
                    PortalSectionModel(
                        title = "Student Management",
                        actions = listOf(
                            PortalAction("Add Student", "Register a new student", Icons.Default.AppRegistration) { navController.navigate(Screen.AddStudent) },
                            PortalAction("All Students", "Directory and profiles", Icons.Default.People) { navController.navigate(Screen.AllStudents) },
                            PortalAction("Take Attendance", "Mark session attendance", Icons.Default.CheckCircle) { navController.navigate(Screen.TakeAttendance) },
                            PortalAction("Attendance History", "Past attendance sessions", Icons.AutoMirrored.Filled.Assignment) { navController.navigate(Screen.AttendanceHistory) },
                            PortalAction("Class Timings", "Timings and day assignments", Icons.Default.School) { navController.navigate(Screen.ClassTimings) },
                            PortalAction("Payments", "Record payments & dues", Icons.Default.Payment) { navController.navigate(Screen.Payments) },
                            PortalAction("Payment History", "View payment receipts", Icons.Default.History) { navController.navigate(Screen.PaymentHistory) },
                            PortalAction("Birthday Calendar", "Upcoming student birthdays", Icons.Default.Cake) { navController.navigate(Screen.BirthdayCalendar) }
                        )
                    ),
                    PortalSectionModel(
                        title = "Staff Management",
                        actions = listOf(
                            PortalAction("Manage Staff", "Staff accounts & permissions", Icons.Default.Badge) { navController.navigate(Screen.ManageStaff) },
                            PortalAction("Verify Attendance", "Review faculty requests", Icons.AutoMirrored.Filled.FactCheck) { navController.navigate(Screen.VerifyAttendance) },
                            PortalAction("Attendance Record", "Approved faculty logs", Icons.Default.EventAvailable) { navController.navigate(Screen.AttendanceRecord) }
                        )
                    ),
                    PortalSectionModel(
                        title = "System",
                        actions = listOf(
                            PortalAction("Activity History", "Center activity & audit trail", Icons.Default.History) { navController.navigate(Screen.ActivityHistory) },
                            PortalAction("Settings", "Preferences, sync & account", Icons.Default.Settings) { navController.navigate(Screen.Settings) },
                            PortalAction("Update", "Check & download releases", Icons.Default.SystemUpdate) { navController.navigate(Screen.Update) }
                        )
                    )
                )
            )
        }

        // 2. Faculty Portal Route
        composable<Screen.FacultyHome> {
            PortalDashboardScreen(
                portalTitle = "Faculty Portal",
                roleSubtitle = "Techno Vision Portal",
                sections = listOf(
                    PortalSectionModel(
                        title = "Student Management",
                        actions = listOf(
                            PortalAction("Take Attendance", "Mark session attendance", Icons.Default.CheckCircle) { navController.navigate(Screen.TakeAttendance) },
                            PortalAction("Attendance History", "Past attendance sessions", Icons.AutoMirrored.Filled.Assignment) { navController.navigate(Screen.AttendanceHistory) },
                            PortalAction("All Students", "Directory and profiles", Icons.Default.People) { navController.navigate(Screen.AllStudents) },
                            PortalAction("Class Timings", "Timings and day assignments", Icons.Default.School) { navController.navigate(Screen.ClassTimings) },
                            PortalAction("Birthday Calendar", "Upcoming student birthdays", Icons.Default.Cake) { navController.navigate(Screen.BirthdayCalendar) }
                        )
                    ),
                    PortalSectionModel(
                        title = "Faculty Management",
                        actions = listOf(
                            PortalAction("Give Attendance", "Submit attendance request", Icons.AutoMirrored.Filled.Assignment) { navController.navigate(Screen.GiveAttendance) },
                            PortalAction("Attendance Record", "Approved faculty logs", Icons.Default.EventAvailable) { navController.navigate(Screen.AttendanceRecord) }
                        )
                    ),
                    PortalSectionModel(
                        title = "System",
                        actions = listOf(
                            PortalAction("Activity History", "Center activity & audit trail", Icons.Default.History) { navController.navigate(Screen.ActivityHistory) },
                            PortalAction("Settings", "Preferences, sync & account", Icons.Default.Settings) { navController.navigate(Screen.Settings) },
                            PortalAction("Update", "Check & download releases", Icons.Default.SystemUpdate) { navController.navigate(Screen.Update) }
                        )
                    )
                )
            )
        }

        // 3. Receptionist Portal Route
        composable<Screen.ReceptionistHome> {
            PortalDashboardScreen(
                portalTitle = "Receptionist Portal",
                roleSubtitle = "Techno Vision Portal",
                sections = listOf(
                    PortalSectionModel(
                        title = "Admission",
                        actions = listOf(
                            PortalAction("Calls", "Student queries and follow-up calls", Icons.AutoMirrored.Filled.PhoneCallback) { navController.navigate(Screen.Calls) }
                        )
                    ),
                    PortalSectionModel(
                        title = "Student Management",
                        actions = listOf(
                            PortalAction("Add Student", "Register a new student", Icons.Default.AppRegistration) { navController.navigate(Screen.AddStudent) },
                            PortalAction("All Students", "Directory and profiles", Icons.Default.People) { navController.navigate(Screen.AllStudents) },
                            PortalAction("Attendance History", "Past attendance sessions", Icons.AutoMirrored.Filled.Assignment) { navController.navigate(Screen.AttendanceHistory) },
                            PortalAction("Class Timings", "Timings and day assignments", Icons.Default.School) { navController.navigate(Screen.ClassTimings) },
                            PortalAction("Payments", "Record payments & dues", Icons.Default.Payment) { navController.navigate(Screen.Payments) },
                            PortalAction("Payment History", "View payment receipts", Icons.Default.History) { navController.navigate(Screen.PaymentHistory) },
                            PortalAction("Birthday Calendar", "Upcoming student birthdays", Icons.Default.Cake) { navController.navigate(Screen.BirthdayCalendar) }
                        )
                    ),
                    PortalSectionModel(
                        title = "Staff Management",
                        actions = listOf(
                            PortalAction("Verify Attendance", "Review faculty requests", Icons.AutoMirrored.Filled.FactCheck) { navController.navigate(Screen.VerifyAttendance) },
                            PortalAction("Attendance Record", "Approved faculty logs", Icons.Default.EventAvailable) { navController.navigate(Screen.AttendanceRecord) }
                        )
                    ),
                    PortalSectionModel(
                        title = "System",
                        actions = listOf(
                            PortalAction("Activity History", "Center activity & audit trail", Icons.Default.History) { navController.navigate(Screen.ActivityHistory) },
                            PortalAction("Settings", "Preferences, sync & account", Icons.Default.Settings) { navController.navigate(Screen.Settings) },
                            PortalAction("Update", "Check & download releases", Icons.Default.SystemUpdate) { navController.navigate(Screen.Update) }
                        )
                    )
                )
            )
        }

        // Sub-screens & Functional Routes
        composable<Screen.Calls> {
            CallsScreen(
                onBack = { navController.popBackStack() },
                onEnrollStudent = { name, phone, course, enquiryId ->
                    navController.navigate(Screen.AddStudentWithPrefill(name, phone, course, enquiryId))
                }
            )
        }

        composable<Screen.AddStudent> {
            AddStudentScreen(
                onBack = { navController.popBackStack() },
                onStudentEnrolled = { studentId ->
                    navController.navigate(Screen.StudentViewer(studentId)) {
                        popUpTo<Screen.AddStudent> { inclusive = true }
                    }
                }
            )
        }

        composable<Screen.AddStudentWithPrefill> { backStackEntry ->
            val route = backStackEntry.toRoute<Screen.AddStudentWithPrefill>()
            AddStudentScreen(
                initialName = route.initialName,
                initialPhone = route.initialPhone,
                initialCourse = route.initialCourse,
                enquiryId = route.enquiryId,
                onBack = { navController.popBackStack() },
                onStudentEnrolled = { studentId ->
                    navController.navigate(Screen.StudentViewer(studentId)) {
                        popUpTo<Screen.AddStudentWithPrefill> { inclusive = true }
                    }
                }
            )
        }

        composable<Screen.StudentViewer> { backStackEntry ->
            val route = backStackEntry.toRoute<Screen.StudentViewer>()
            StudentViewerScreen(
                studentId = route.studentId,
                onBack = { navController.popBackStack() },
                onNavigateToEdit = { studentId ->
                    navController.navigate(Screen.UpdateDeleteStudent(studentId))
                },
                onNavigateToFeeCollection = {
                    navController.navigate(Screen.Payments)
                }
            )
        }

        composable<Screen.ManageStaff> {
            ManageStaffScreen(onBack = { navController.popBackStack() })
        }

        composable<Screen.TakeAttendance> {
            TakeAttendanceScreen(
                onBack = { navController.popBackStack() },
                onNavigateToHistory = { navController.navigate(Screen.AttendanceHistory) }
            )
        }

        composable<Screen.AttendanceHistory> {
            AttendanceHistoryScreen(onBack = { navController.popBackStack() })
        }

        composable<Screen.AllStudents> {
            AllStudentsScreen(
                onBack = { navController.popBackStack() },
                onNavigateToUpdateDelete = { studentId ->
                    navController.navigate(Screen.UpdateDeleteStudent(studentId))
                },
                onNavigateToViewer = { studentId ->
                    navController.navigate(Screen.StudentViewer(studentId))
                }
            )
        }

        composable<Screen.UpdateDeleteStudent> { backStackEntry ->
            val route = backStackEntry.toRoute<Screen.UpdateDeleteStudent>()
            UpdateDeleteStudentScreen(
                studentId = route.studentId,
                onBack = { navController.popBackStack() },
                onStudentDeleted = {
                    if (navController.previousBackStackEntry?.destination?.hasRoute<Screen.StudentViewer>() == true) {
                        navController.popBackStack<Screen.StudentViewer>(inclusive = true)
                    } else {
                        navController.popBackStack()
                    }
                }
            )
        }

        composable<Screen.ClassTimings> {
            ClassTimingsScreen(onBack = { navController.popBackStack() })
        }

        composable<Screen.ActivityHistory> {
            ActivityHistoryScreen(onBack = { navController.popBackStack() })
        }

        composable<Screen.GiveAttendance> {
            GiveAttendanceScreen(
                onBack = { navController.popBackStack() },
                onNavigateToViewer = { navController.navigate(Screen.AttendanceRecord) }
            )
        }

        composable<Screen.VerifyAttendance> {
            VerifyAttendanceScreen(
                onBack = { navController.popBackStack() },
                onNavigateToViewer = { navController.navigate(Screen.AttendanceRecord) }
            )
        }

        composable<Screen.AttendanceRecord> {
            AttendanceRecordScreen(
                onBack = { navController.popBackStack() },
                onNavigateToVerify = { navController.navigate(Screen.VerifyAttendance) }
            )
        }

        composable<Screen.Payments> {
            PaymentsScreen(
                onBack = { navController.popBackStack() },
                onNavigateToGlobalHistory = { navController.navigate(Screen.PaymentHistory) }
            )
        }

        composable<Screen.PaymentHistory> {
            PaymentHistoryScreen(onBack = { navController.popBackStack() })
        }

        composable<Screen.BirthdayCalendar> {
            BirthdayCalendarScreen(
                onBack = { navController.popBackStack() },
                onStudentClick = { studentId ->
                    navController.navigate(Screen.StudentViewer(studentId))
                }
            )
        }

        composable<Screen.Update> {
            UpdateScreen(
                onBack = { navController.popBackStack() }
            )
        }

        composable<Screen.Settings> {
            SettingsScreen(
                onBack = { navController.popBackStack<Screen.Settings>(inclusive = true) },
                onSignedOut = {
                    navController.navigate(Screen.Auth) {
                        popUpTo(navController.graph.id) { inclusive = true }
                        launchSingleTop = true
                    }
                }
            )
        }
    }
}
