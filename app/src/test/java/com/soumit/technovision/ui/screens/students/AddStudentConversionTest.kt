package com.soumit.technovision.ui.screens.students

import com.soumit.technovision.data.model.CallLogModel
import com.soumit.technovision.data.model.EnquiryModel
import com.soumit.technovision.data.model.StudentModel
import com.soumit.technovision.data.repository.AuditLogRepository
import com.soumit.technovision.data.repository.EnquiryRepository
import com.soumit.technovision.data.repository.StudentRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class AddStudentConversionTest {

    private val testDispatcher = StandardTestDispatcher()

    private val fakeStudentRepo = object : StudentRepository {
        override fun getStudentsStream(): Flow<List<StudentModel>> = MutableStateFlow(emptyList())
        override suspend fun getStudentsOnce(): Result<List<StudentModel>> = Result.success(emptyList())
        override fun getStudentStream(studentId: String): Flow<StudentModel?> = MutableStateFlow(null)
        override suspend fun getStudent(studentId: String): Result<StudentModel> = Result.failure(Exception())
        override suspend fun enrollStudent(student: StudentModel): Result<String> = Result.success("student-12345")
        override suspend fun updateStudent(student: StudentModel): Result<Unit> = Result.success(Unit)
        override suspend fun deleteStudent(studentId: String, fullName: String): Result<Unit> = Result.success(Unit)
        override suspend fun markStudentDroppedOut(studentId: String, dropoutDate: String, reason: String): Result<Unit> = Result.success(Unit)
        override suspend fun reactivateStudent(studentId: String): Result<Unit> = Result.success(Unit)
        override suspend fun processSessionEndBatch(actions: List<com.soumit.technovision.data.repository.SessionEndAction>): Result<Int> = Result.success(actions.size)
    }

    private val fakeAuditLogRepo = object : AuditLogRepository {
        override fun getLogsStream() = MutableStateFlow(emptyList<com.soumit.technovision.data.model.LogModel>())
        override fun log(action: com.soumit.technovision.data.model.AuditAction, targetId: String, meta: Map<String, Any>) {}
    }

    private val fakeEnquiryRepo = object : EnquiryRepository {
        var admittedEnquiryId: String? = null
        var admittedStudentId: String? = null

        override fun getEnquiriesStream(): Flow<List<EnquiryModel>> = MutableStateFlow(emptyList())
        override fun getCallLogsStream(): Flow<List<CallLogModel>> = MutableStateFlow(emptyList())
        override fun getCallLogsForEnquiryStream(enquiryId: String): Flow<List<CallLogModel>> = MutableStateFlow(emptyList())
        override suspend fun saveEnquiry(enquiry: EnquiryModel): Result<String> = Result.success("enq-1")
        override suspend fun deleteEnquiry(enquiryId: String, enquiryName: String): Result<Unit> = Result.success(Unit)
        override suspend fun logCall(
            callLog: CallLogModel,
            updateEnquiryStatus: String?,
            nextFollowUpDate: String?,
            updateEnquiryName: String?,
            updateEnquiryClass: String?
        ): Result<String> = Result.success("c-1")
        override suspend fun saveBulkEnquiries(enquiries: List<EnquiryModel>): Result<Int> = Result.success(enquiries.size)
        override suspend fun findEnquiryByPhone(phone: String, excludeId: String?): EnquiryModel? = null

        override suspend fun markEnquiryAdmitted(enquiryId: String, studentId: String): Result<Unit> {
            admittedEnquiryId = enquiryId
            admittedStudentId = studentId
            return Result.success(Unit)
        }
    }

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun testEnrollStudentAutoMarksEnquiryAdmitted() = runTest(testDispatcher) {
        val vm = AddStudentViewModel(
            studentRepository = fakeStudentRepo,
            auditLogRepository = fakeAuditLogRepo,
            networkMonitor = null,
            enquiryRepository = fakeEnquiryRepo
        )

        // Prefill from lead
        vm.prefill(name = "Rahul Sharma", phone = "9876543210", course = "Class 10", enquiryId = "enq-lead-99")

        // Fill remaining required fields
        vm.onSchoolChanged("St. Xavier's")
        vm.onGenderChanged("Male")
        vm.onDobChanged("2010-05-15")
        vm.onAdmissionDateChanged("2026-11-29")
        vm.onFatherNameChanged("Rajesh Sharma")
        vm.onMotherNameChanged("Sunita Sharma")
        vm.onMonthlyInstallmentChanged("700")
        vm.onDayScheduleChanged("Monday", "5:00 PM - 6:00 PM")
        vm.onDayScheduleChanged("Wednesday", "5:00 PM - 6:00 PM")

        var enrolledId: String? = null
        vm.enrollStudent { id -> enrolledId = id }
        advanceUntilIdle()

        assertEquals("student-12345", enrolledId)
        assertEquals("enq-lead-99", fakeEnquiryRepo.admittedEnquiryId)
        assertEquals("student-12345", fakeEnquiryRepo.admittedStudentId)
    }
}
