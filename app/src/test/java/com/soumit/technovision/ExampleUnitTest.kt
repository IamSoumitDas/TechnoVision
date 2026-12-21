package com.soumit.technovision

import com.soumit.technovision.util.BillingUtils
import org.junit.Test
import org.junit.Assert.*

class ExampleUnitTest {
    @Test
    fun addition_isCorrect() {
        assertEquals(4, 2 + 2)
    }

    @Test
    fun billingUtils_handlesSlashAndHyphenDates() {
        val (monthsSlash, amountSlash) = BillingUtils.calculateBillingMonths("15/01/2024", 500L)
        val (monthsHyphen, amountHyphen) = BillingUtils.calculateBillingMonths("15-01-2024", 500L)
        assertEquals(monthsSlash, monthsHyphen)
        assertEquals(amountSlash, amountHyphen)
        assertTrue(monthsSlash > 0)
    }

    @Test
    fun billingUtils_handlesEmptyAndMalformedDatesGracefully() {
        val (monthsEmpty, amountEmpty) = BillingUtils.calculateBillingMonths("", 500L)
        assertEquals(0, monthsEmpty)
        assertEquals(0L, amountEmpty)

        val (monthsBad, amountBad) = BillingUtils.calculateBillingMonths("invalid-date", 500L)
        assertEquals(0, monthsBad)
        assertEquals(0L, amountBad)
    }

    @Test
    fun billingUtils_handlesIsoAndTwoDigitYearsCorrectly() {
        // ISO format YYYY-MM-DD
        val (monthsIso, amountIso) = BillingUtils.calculateBillingMonths("2024-01-15", 500L)
        val (monthsStandard, amountStandard) = BillingUtils.calculateBillingMonths("15/01/2024", 500L)
        assertEquals(monthsStandard, monthsIso)
        assertEquals(amountStandard, amountIso)

        // 2-digit year (e.g. 24 -> 2024)
        val (months2Digit, amount2Digit) = BillingUtils.calculateBillingMonths("15/01/24", 500L)
        assertEquals(monthsStandard, months2Digit)
        assertEquals(amountStandard, amount2Digit)
    }

    @Test
    fun parseSlotDurationHours_handlesOvernightAndStandardDurations() {
        val stdDuration = com.soumit.technovision.util.AttendanceUtils.parseSlotDurationHours("9:00 AM - 11:00 AM")
        assertEquals(2.0, stdDuration, 0.01)

        val afternoonDuration = com.soumit.technovision.util.AttendanceUtils.parseSlotDurationHours("11:00 AM - 1:00 PM")
        assertEquals(2.0, afternoonDuration, 0.01)

        val crossMidnightDuration = com.soumit.technovision.util.AttendanceUtils.parseSlotDurationHours("11:00 PM - 1:00 AM")
        assertEquals(2.0, crossMidnightDuration, 0.01)
    }

    @Test
    fun resolveTeacherName_authoritativeAttribution() {
        val userMap = mapOf(
            "faculty1_uid" to "Rahul Sharma",
            "faculty2_uid" to "Amitabha Roy",
            "faculty1@technovision.com" to "Rahul Sharma",
            "faculty2@technovision.com" to "Amitabha Roy"
        )

        // Case 1: Record taken by faculty 1 (UID present)
        val record1 = com.soumit.technovision.data.model.AttendanceRecordModel(
            date = "15-11-2026",
            timeSlot = "9:00 AM - 11:00 AM",
            submittedByUid = "faculty1_uid",
            submittedBy = "Faculty",
            submittedByEmail = "faculty1@technovision.com"
        )
        val resolved1 = com.soumit.technovision.ui.screens.attendance.resolveTeacherName(record1, userMap)
        assertEquals("Rahul Sharma", resolved1)

        // Case 2: Record taken by faculty 2 (name direct)
        val record2 = com.soumit.technovision.data.model.AttendanceRecordModel(
            date = "15-11-2026",
            timeSlot = "9:00 AM - 11:00 AM",
            submittedBy = "Amitabha Roy"
        )
        val resolved2 = com.soumit.technovision.ui.screens.attendance.resolveTeacherName(record2, emptyMap())
        assertEquals("Amitabha Roy", resolved2)

        // Case 3: Email formatting when userMap not populated
        val record3 = com.soumit.technovision.data.model.AttendanceRecordModel(
            date = "15-11-2026",
            timeSlot = "9:00 AM - 11:00 AM",
            submittedByEmail = "priya.das@technovision.com"
        )
        val resolved3 = com.soumit.technovision.ui.screens.attendance.resolveTeacherName(record3, emptyMap())
        assertEquals("Priya Das", resolved3)

        // Case 4: Historical record with empty fields resolved via teacherAttendanceMap
        val record4 = com.soumit.technovision.data.model.AttendanceRecordModel(
            date = "15-11-2026",
            timeSlot = "9:00 AM - 11:00 AM"
        )
        val teacherAttendanceMap = mapOf(
            "15-11-2026_9:00 am - 11:00 am" to "Soumit Das"
        )
        val resolved4 = com.soumit.technovision.ui.screens.attendance.resolveTeacherName(record4, emptyMap(), teacherAttendanceMap)
        assertEquals("Soumit Das", resolved4)

        // Case 5: Legacy takenBy mapped to submittedByEmail as a person's name
        val record5 = com.soumit.technovision.data.model.AttendanceRecordModel(
            date = "15-11-2026",
            timeSlot = "9:00 AM - 11:00 AM",
            submittedByEmail = "Amitabha Roy"
        )
        val resolved5 = com.soumit.technovision.ui.screens.attendance.resolveTeacherName(record5, emptyMap())
        assertEquals("Amitabha Roy", resolved5)

        // Case 6: Record with placeholder "unknown" or "Unknown Faculty" falls back or resolves via teacherAttendanceMap
        val record6 = com.soumit.technovision.data.model.AttendanceRecordModel(
            date = "15-11-2026",
            timeSlot = "9:00 AM - 11:00 AM",
            submittedBy = "unknown"
        )
        val resolved6 = com.soumit.technovision.ui.screens.attendance.resolveTeacherName(record6, emptyMap(), teacherAttendanceMap)
        assertEquals("Soumit Das", resolved6)

        // Case 7: ISO date format YYYY-MM-DD matches normalized teacherAttendanceMap
        val record7 = com.soumit.technovision.data.model.AttendanceRecordModel(
            date = "2026-11-15",
            timeSlot = "9:00 AM - 11:00 AM",
            submittedBy = "Faculty"
        )
        val resolved7 = com.soumit.technovision.ui.screens.attendance.resolveTeacherName(record7, emptyMap(), teacherAttendanceMap)
        assertEquals("Soumit Das", resolved7)

        // Case 8: Time slot with leading zero (09:00 AM - 11:00 AM) and en-dash matches normalized slot
        val record8 = com.soumit.technovision.data.model.AttendanceRecordModel(
            date = "15-11-2026",
            timeSlot = "09:00 AM – 11:00 AM",
            submittedBy = "Faculty"
        )
        val resolved8 = com.soumit.technovision.ui.screens.attendance.resolveTeacherName(record8, emptyMap(), teacherAttendanceMap)
        assertEquals("Soumit Das", resolved8)

        // Case 9: Record with placeholder "Faculty" and no matches returns "Unknown Faculty" instead of "Faculty"
        val record9 = com.soumit.technovision.data.model.AttendanceRecordModel(
            date = "15-11-2026",
            timeSlot = "9:00 AM - 11:00 AM",
            submittedBy = "Faculty"
        )
        val resolved9 = com.soumit.technovision.ui.screens.attendance.resolveTeacherName(record9, emptyMap(), emptyMap())
        assertEquals("Unknown Faculty", resolved9)

        // Case 10: Historical record with no submittedBy and unverified teacherAttendanceMap falls back to fallbackTeacherMap
        val record10 = com.soumit.technovision.data.model.AttendanceRecordModel(
            id = "24-11-2026_5_00_PM___7_00_PM",
            date = "24-11-2026",
            timeSlot = "5:00 PM - 7:00 PM"
        )
        val fallbackMap = mapOf(
            "24-11-2026_5:00 pm - 7:00 pm" to "Rinki Das"
        )
        val resolved10 = com.soumit.technovision.ui.screens.attendance.resolveTeacherName(
            record = record10,
            userMap = emptyMap(),
            teacherAttendanceMap = emptyMap(),
            fallbackTeacherMap = fallbackMap
        )
        assertEquals("Rinki Das", resolved10)
    }

    @Test
    fun extractDateAndSlotFromLog_parsesCorrectly() {
        val log1 = "Recorded attendance for 24-11-2026 [5:00 PM - 7:00 PM]. Present: 12, Absent: 14"
        val parsed1 = com.soumit.technovision.util.AttendanceUtils.extractDateAndSlotFromLog(log1)
        assertEquals(Pair("24-11-2026", "5:00 PM - 7:00 PM"), parsed1)

        val log2 = "Submitted verification request for [9:00 AM - 11:00 AM] on 15/11/2026 (Teacher: Soumit Das)"
        val parsed2 = com.soumit.technovision.util.AttendanceUtils.extractDateAndSlotFromLog(log2)
        assertEquals(Pair("15/11/2026", "9:00 AM - 11:00 AM"), parsed2)
    }

    @Test
    fun resolveAdminName_directResolution() {
        val userMap = mapOf(
            "admin_uid" to "Soumit Das",
            "admin@technovision.com" to "Soumit Das"
        )
        val resolved = com.soumit.technovision.ui.screens.attendance.resolveAdminName("admin_uid", userMap)
        assertEquals("Soumit Das", resolved)

        val resolvedFromEmail = com.soumit.technovision.ui.screens.attendance.resolveAdminName("owner.soumit@technovision.com", emptyMap())
        assertEquals("Owner Soumit", resolvedFromEmail)
    }

    @Test
    fun attendanceUtils_directFunctionsMatch() {
        val stdDuration = com.soumit.technovision.util.AttendanceUtils.parseSlotDurationHours("9:00 AM - 11:00 AM")
        assertEquals(2.0, stdDuration, 0.01)

        val resolved = com.soumit.technovision.util.AttendanceUtils.resolveAdminName("admin_uid", mapOf("admin_uid" to "Soumit Das"))
        assertEquals("Soumit Das", resolved)
    }

    @Test
    fun billingUtils_handlesNonAsciiDigits() {
        // Arabic-Indic digits: ١٥/٠١/٢٠٢٤ (15/01/2024)
        val arabicDate = "١٥/٠١/٢٠٢٤"
        val (monthsArabic, amountArabic) = BillingUtils.calculateBillingMonths(arabicDate, 500L)
        val (monthsAscii, amountAscii) = BillingUtils.calculateBillingMonths("15/01/2024", 500L)
        assertEquals(monthsAscii, monthsArabic)
        assertEquals(amountAscii, amountArabic)
        assertTrue(monthsArabic > 0)

        // Devanagari digits: १५/०१/२०२४ (15/01/2024)
        val devanagariDate = "१५/०१/२०२४"
        val (monthsDev, amountDev) = BillingUtils.calculateBillingMonths(devanagariDate, 500L)
        assertEquals(monthsAscii, monthsDev)
        assertEquals(amountAscii, amountDev)
    }

    @Test
    fun attendanceUtils_parseRecordDate_handlesNonAsciiDigits() {
        // Arabic-Indic digits: ١٥-١١-٢٠٢٦ (15-11-2026)
        val triple = com.soumit.technovision.util.AttendanceUtils.parseRecordDate("١٥-١١-٢٠٢٦")
        assertNotNull(triple)
        assertEquals(2026, triple!!.first)
        assertEquals(10, triple.second) // 0-based month for November
        assertEquals(15, triple.third)
    }

    @Test
    fun birthdayUtils_parseDob_handlesVariousFormats() {
        val parsedSlash = com.soumit.technovision.ui.screens.students.BirthdayUtils.parseDob("15/05/2010")
        assertNotNull(parsedSlash)
        assertEquals(15, parsedSlash!!.day)
        assertEquals(5, parsedSlash.month)
        assertEquals(2010, parsedSlash.year)

        val parsedHyphen = com.soumit.technovision.ui.screens.students.BirthdayUtils.parseDob("05-12-2008")
        assertNotNull(parsedHyphen)
        assertEquals(5, parsedHyphen!!.day)
        assertEquals(12, parsedHyphen.month)
        assertEquals(2008, parsedHyphen.year)

        val parsedIso = com.soumit.technovision.ui.screens.students.BirthdayUtils.parseDob("2012-08-20")
        assertNotNull(parsedIso)
        assertEquals(20, parsedIso!!.day)
        assertEquals(8, parsedIso.month)
        assertEquals(2012, parsedIso.year)

        val parsed2Digit = com.soumit.technovision.ui.screens.students.BirthdayUtils.parseDob("10/04/10")
        assertNotNull(parsed2Digit)
        assertEquals(10, parsed2Digit!!.day)
        assertEquals(4, parsed2Digit.month)
        assertEquals(2010, parsed2Digit.year)

        val parsedInvalid = com.soumit.technovision.ui.screens.students.BirthdayUtils.parseDob("not-a-date")
        assertNull(parsedInvalid)
    }

    @Test
    fun birthdayUtils_calculateBirthdayItem_calculatesAgeAndUpcomingDays() {
        val today = java.time.LocalDate.of(2026, 11, 16)
        val studentToday = com.soumit.technovision.data.model.StudentModel(
            id = "s1",
            fullName = "Ananya Roy",
            dob = "16/11/2010"
        )
        val itemToday = com.soumit.technovision.ui.screens.students.BirthdayUtils.calculateBirthdayItem(studentToday, today)
        assertNotNull(itemToday)
        assertTrue(itemToday!!.isToday)
        assertEquals(0L, itemToday.daysUntilNextBirthday)
        assertEquals(16, itemToday.turningAge)

        val studentTomorrow = com.soumit.technovision.data.model.StudentModel(
            id = "s2",
            fullName = "Rohan Das",
            dob = "17/11/2012"
        )
        val itemTomorrow = com.soumit.technovision.ui.screens.students.BirthdayUtils.calculateBirthdayItem(studentTomorrow, today)
        assertNotNull(itemTomorrow)
        assertFalse(itemTomorrow!!.isToday)
        assertEquals(1L, itemTomorrow.daysUntilNextBirthday)
        assertEquals(14, itemTomorrow.turningAge)
    }

    @Test
    fun birthdayUtils_parseDob_handlesNonAsciiDigits() {
        // Arabic-Indic digits: ١٥/٠٥/٢٠١٠ (15/05/2010)
        val parsedArabic = com.soumit.technovision.ui.screens.students.BirthdayUtils.parseDob("١٥/٠٥/٢٠١٠")
        assertNotNull(parsedArabic)
        assertEquals(15, parsedArabic!!.day)
        assertEquals(5, parsedArabic.month)
        assertEquals(2010, parsedArabic.year)

        // Devanagari digits: १५/०५/२०१० (15/05/2010)
        val parsedDev = com.soumit.technovision.ui.screens.students.BirthdayUtils.parseDob("१५/०५/२०१०")
        assertNotNull(parsedDev)
        assertEquals(15, parsedDev!!.day)
        assertEquals(5, parsedDev.month)
        assertEquals(2010, parsedDev.year)
    }

    @Test
    fun teacherAttendance_allowsResubmit_whenPreviouslyRejectedCaseInsensitive() {
        val requests = listOf(
            com.soumit.technovision.data.model.TeacherAttendanceRequestModel(
                id = "req_1",
                date = "20-11-2026",
                timeSlot = "9:00 AM - 11:00 AM",
                status = "rejected" // lower case
            )
        )
        val alreadyRequested = requests.any {
            it.date == "20-11-2026" &&
                    it.timeSlot == "9:00 AM - 11:00 AM" &&
                    !it.status.equals("Rejected", ignoreCase = true)
        }
        assertFalse("Should allow resubmission when existing request was rejected (case-insensitive)", alreadyRequested)
    }

    @Test
    fun repositoryPrewarm_contractReturnsSuccess() = kotlinx.coroutines.test.runTest {
        val fakeStudentRepo = object : com.soumit.technovision.data.repository.StudentRepository {
            override fun getStudentsStream() = kotlinx.coroutines.flow.flowOf(emptyList<com.soumit.technovision.data.model.StudentModel>())
            override suspend fun getStudentsOnce() = Result.success(emptyList<com.soumit.technovision.data.model.StudentModel>())
            override fun getStudentStream(studentId: String) = kotlinx.coroutines.flow.flowOf(null)
            override suspend fun getStudent(studentId: String) = Result.failure<com.soumit.technovision.data.model.StudentModel>(Exception())
            override suspend fun enrollStudent(student: com.soumit.technovision.data.model.StudentModel) = Result.success("id")
            override suspend fun updateStudent(student: com.soumit.technovision.data.model.StudentModel) = Result.success(Unit)
            override suspend fun deleteStudent(studentId: String, fullName: String) = Result.success(Unit)
            override suspend fun markStudentDroppedOut(studentId: String, dropoutDate: String, reason: String) = Result.success(Unit)
            override suspend fun reactivateStudent(studentId: String) = Result.success(Unit)
            override suspend fun processSessionEndBatch(actions: List<com.soumit.technovision.data.repository.SessionEndAction>) = Result.success(actions.size)
        }
        val fakeAttRepo = object : com.soumit.technovision.data.repository.AttendanceRepository {
            override fun getAttendanceRecordsStream() = kotlinx.coroutines.flow.flowOf(emptyList<com.soumit.technovision.data.model.AttendanceRecordModel>())
            override suspend fun getExistingAttendance(date: String, timeSlot: String) = Result.success(null)
            override suspend fun saveBatchAttendance(record: com.soumit.technovision.data.model.AttendanceRecordModel) = Result.success(Unit)
            override fun getTeacherAttendanceRequestsStream(teacherId: String?) = kotlinx.coroutines.flow.flowOf(emptyList<com.soumit.technovision.data.model.TeacherAttendanceRequestModel>())
            override suspend fun submitTeacherAttendanceRequest(request: com.soumit.technovision.data.model.TeacherAttendanceRequestModel) = Result.success("id")
            override suspend fun verifyTeacherAttendance(requestId: String, verifiedBy: String) = Result.success(Unit)
            override suspend fun rejectTeacherAttendance(requestId: String, rejectedBy: String) = Result.success(Unit)
        }

        assertTrue(fakeStudentRepo.prewarm().isSuccess)
        assertTrue(fakeAttRepo.prewarm().isSuccess)
    }
}