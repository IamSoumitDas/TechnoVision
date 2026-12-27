package com.soumit.technovision.ui.screens.calls

import com.google.firebase.auth.FirebaseUser
import com.soumit.technovision.data.model.CallLogModel
import com.soumit.technovision.data.model.EnquiryModel
import com.soumit.technovision.data.repository.AuthRepository
import com.soumit.technovision.data.repository.EnquiryRepository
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
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.LocalDate

@OptIn(ExperimentalCoroutinesApi::class)
class CallsViewModelTest {

    private val testDispatcher = StandardTestDispatcher()
    private val enquiriesFlow = MutableStateFlow<List<EnquiryModel>>(emptyList())
    private val callLogsFlow = MutableStateFlow<List<CallLogModel>>(emptyList())

    private val fakeEnquiryRepo = object : EnquiryRepository {
        val savedEnquiries = mutableListOf<EnquiryModel>()
        val savedCalls = mutableListOf<CallLogModel>()

        override fun getEnquiriesStream(): Flow<List<EnquiryModel>> = enquiriesFlow
        override fun getCallLogsStream(): Flow<List<CallLogModel>> = callLogsFlow
        override fun getCallLogsForEnquiryStream(enquiryId: String): Flow<List<CallLogModel>> = callLogsFlow

        override suspend fun saveEnquiry(enquiry: EnquiryModel): Result<String> {
            val id = enquiry.id.ifBlank { "test-${savedEnquiries.size + 1}" }
            val model = enquiry.copy(id = id)
            savedEnquiries.removeAll { it.id == id }
            savedEnquiries.add(model)
            enquiriesFlow.value = savedEnquiries.toList()
            return Result.success(id)
        }

        override suspend fun deleteEnquiry(enquiryId: String, enquiryName: String): Result<Unit> {
            savedEnquiries.removeAll { it.id == enquiryId }
            enquiriesFlow.value = savedEnquiries.toList()
            return Result.success(Unit)
        }

        override suspend fun markEnquiryAdmitted(enquiryId: String, studentId: String): Result<Unit> {
            val idx = savedEnquiries.indexOfFirst { it.id == enquiryId }
            if (idx != -1) {
                savedEnquiries[idx] = savedEnquiries[idx].copy(
                    status = "Admitted",
                    convertedStudentId = studentId,
                    nextFollowUpDate = ""
                )
                enquiriesFlow.value = savedEnquiries.toList()
            }
            return Result.success(Unit)
        }

        override suspend fun logCall(
            callLog: CallLogModel,
            updateEnquiryStatus: String?,
            nextFollowUpDate: String?,
            updateEnquiryName: String?,
            updateEnquiryClass: String?
        ): Result<String> {
            val id = callLog.id.ifBlank { "call-${savedCalls.size + 1}" }
            savedCalls.add(callLog.copy(id = id))
            callLogsFlow.value = savedCalls.toList()

            if (callLog.enquiryId.isNotBlank()) {
                val idx = savedEnquiries.indexOfFirst { it.id == callLog.enquiryId }
                if (idx != -1) {
                    val current = savedEnquiries[idx]
                    val updated = current.copy(
                        name = if (!updateEnquiryName.isNullOrBlank()) updateEnquiryName else current.name,
                        courseOrClass = if (!updateEnquiryClass.isNullOrBlank()) updateEnquiryClass else current.courseOrClass,
                        status = updateEnquiryStatus ?: current.status,
                        nextFollowUpDate = nextFollowUpDate ?: current.nextFollowUpDate
                    )
                    savedEnquiries[idx] = updated
                    enquiriesFlow.value = savedEnquiries.toList()
                }
            }
            return Result.success(id)
        }

        override suspend fun saveBulkEnquiries(enquiries: List<EnquiryModel>): Result<Int> {
            enquiries.forEach { enquiry ->
                val id = enquiry.id.ifBlank { "test-${savedEnquiries.size + 1}" }
                savedEnquiries.add(enquiry.copy(id = id))
            }
            enquiriesFlow.value = savedEnquiries.toList()
            return Result.success(enquiries.size)
        }

        override suspend fun findEnquiryByPhone(phone: String, excludeId: String?): EnquiryModel? {
            return savedEnquiries.firstOrNull { it.phone == phone && it.id != excludeId }
        }
    }

    private val fakeAuthRepo = object : AuthRepository {
        override val currentUser: FirebaseUser? = null
        override fun authStateStream(): Flow<FirebaseUser?> = MutableStateFlow(null)
        override suspend fun getUserRole(userId: String): Result<String> = Result.success("receptionist")
        override suspend fun getCurrentUserName(): Result<String> = Result.success("Pooja Sen")
        override suspend fun signIn(email: String, password: String): Result<String> = Result.success("receptionist")
        override suspend fun sendPasswordReset(email: String): Result<Unit> = Result.success(Unit)
        override fun signOut() {}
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
    fun testInitialStaffNameLoaded() = runTest(testDispatcher) {
        val vm = CallsViewModel(fakeEnquiryRepo, fakeAuthRepo)
        advanceUntilIdle()

        assertEquals("Pooja Sen", vm.uiState.value.currentStaffName)
    }

    @Test
    fun testSearchAndStatusFiltering() = runTest(testDispatcher) {
        val vm = CallsViewModel(fakeEnquiryRepo, fakeAuthRepo)
        advanceUntilIdle()

        vm.saveEnquiry(
            name = "Aman Das",
            phone = "9830012345",
            courseOrClass = "Python Course",
            status = "New",
            leadSource = "Walk-in",
            nextFollowUpDate = "2026-12-01",
            notes = "Morning batch"
        )
        vm.saveEnquiry(
            name = "Riya Mondal",
            phone = "9830054321",
            courseOrClass = "Class 10 Maths",
            status = "Interested",
            leadSource = "Student Referral",
            nextFollowUpDate = "2026-12-02",
            notes = "Wants weekend batch"
        )
        advanceUntilIdle()

        assertEquals(2, vm.uiState.value.enquiries.size)

        // Filter by Status: Interested
        vm.setStatusFilter("Interested")
        assertEquals(1, vm.uiState.value.filteredEnquiries.size)
        assertEquals("Riya Mondal", vm.uiState.value.filteredEnquiries.first().name)

        // Search by course: Python
        vm.setStatusFilter("All")
        vm.setSearchQuery("Python")
        assertEquals(1, vm.uiState.value.filteredEnquiries.size)
        assertEquals("Aman Das", vm.uiState.value.filteredEnquiries.first().name)
    }

    @Test
    fun testFollowUpsDueCalculations() = runTest(testDispatcher) {
        val vm = CallsViewModel(fakeEnquiryRepo, fakeAuthRepo)
        advanceUntilIdle()

        val today = LocalDate.now().toString()
        val yesterday = LocalDate.now().minusDays(1).toString()
        val nextWeek = LocalDate.now().plusDays(7).toString()

        vm.saveEnquiry("Overdue Student", "9000000001", "Class 9", "Contacted", "Walk-in", yesterday, "")
        vm.saveEnquiry("Today Student", "9000000002", "Class 10", "New", "Phone Call", today, "")
        vm.saveEnquiry("Future Student", "9000000003", "Class 11", "New", "Walk-in", nextWeek, "")
        vm.saveEnquiry("Admitted Student", "9000000004", "Class 12", "Admitted", "Walk-in", today, "")
        advanceUntilIdle()

        // Admitted should not be considered due even if date <= today
        assertEquals(2, vm.uiState.value.dueTodayOrOverdueCount)
        assertEquals(3, vm.uiState.value.followUpsDueList.size)
    }

    @Test
    fun testDuplicatePhoneNumberDetection() = runTest(testDispatcher) {
        val vm = CallsViewModel(fakeEnquiryRepo, fakeAuthRepo)
        advanceUntilIdle()

        vm.saveEnquiry("Sourav Paul", "9876543210", "Web Dev", "New", "Walk-in", "", "")
        advanceUntilIdle()

        // Checking same number
        vm.checkDuplicatePhone("9876543210")
        advanceUntilIdle()
        assertNotNull(vm.uiState.value.duplicatePhoneWarning)
        assertTrue(vm.uiState.value.duplicatePhoneWarning!!.contains("Sourav Paul"))

        // Checking fresh number
        vm.checkDuplicatePhone("9111111111")
        advanceUntilIdle()
        assertNull(vm.uiState.value.duplicatePhoneWarning)
    }

    @Test
    fun testLogCallUpdatesEnquiryStatusAndFollowUp() = runTest(testDispatcher) {
        val vm = CallsViewModel(fakeEnquiryRepo, fakeAuthRepo)
        advanceUntilIdle()

        vm.saveEnquiry("Priya Roy", "9831122334", "C++", "New", "Walk-in", "2026-11-20", "")
        advanceUntilIdle()
        val enquiry = vm.uiState.value.enquiries.first()

        val nextDate = "2026-12-05"
        vm.saveCallRecord(
            enquiry = enquiry,
            callType = "Outgoing",
            outcome = "Answered",
            notes = "Parent asked to call next Saturday",
            updatedStatus = "Contacted",
            nextFollowUpDate = nextDate
        )
        advanceUntilIdle()

        assertEquals(1, vm.uiState.value.callLogs.size)
        val updatedEnquiry = vm.uiState.value.enquiries.first()
        assertEquals("Contacted", updatedEnquiry.status)
        assertEquals(nextDate, updatedEnquiry.nextFollowUpDate)
    }

    @Test
    fun testSaveEnquiryWithoutNameDefaultsToNewEnquiry() = runTest(testDispatcher) {
        val vm = CallsViewModel(fakeEnquiryRepo, fakeAuthRepo)
        advanceUntilIdle()

        // Management enters phone number only without student name
        vm.saveEnquiry(
            name = "",
            phone = "9830099887",
            courseOrClass = "",
            status = "New",
            leadSource = "Management",
            nextFollowUpDate = "",
            notes = "Direct phone number from management"
        )
        advanceUntilIdle()

        assertEquals(1, vm.uiState.value.enquiries.size)
        val saved = vm.uiState.value.enquiries.first()
        assertEquals("New Enquiry", saved.name)
        assertEquals("9830099887", saved.phone)
        assertTrue(saved.isNamePending)
    }

    @Test
    fun testBulkImportPhoneNumbersFiltersDuplicatesAndParses() = runTest(testDispatcher) {
        val callsVm = CallsViewModel(fakeEnquiryRepo, fakeAuthRepo)
        val bulkVm = BulkImportViewModel(fakeEnquiryRepo)
        advanceUntilIdle()

        // Pre-existing number
        callsVm.saveEnquiry("Existing Student", "9830011111", "Class 10", "New", "Walk-in", "", "")
        advanceUntilIdle()

        val rawPastedText = """
            9830011111
            +91 9830022222
            9830033333, 9830022222
            invalid-number
            9830044444
        """.trimIndent()

        bulkVm.importBulkPhoneNumbers(
            rawText = rawPastedText,
            leadSource = "Management",
            defaultFollowUpDate = "2026-12-05",
            folderName = "Test Folder"
        )
        advanceUntilIdle()

        // 9830011111 was existing (skipped)
        // 9830022222 appeared twice (deduplicated)
        // 9830033333 and 9830044444 added
        // Total saved in repository: 1 (existing) + 3 (new) = 4
        assertEquals(4, bulkVm.uiState.value.enquiries.size)
        assertTrue(bulkVm.uiState.value.successMessage!!.contains("3 imported"))
    }

    @Test
    fun testLogCallEnrichesStudentNameAndClass() = runTest(testDispatcher) {
        val vm = CallsViewModel(fakeEnquiryRepo, fakeAuthRepo)
        advanceUntilIdle()

        // Initial lead was entered with phone only
        vm.saveEnquiry("", "9874561230", "", "New", "Management", "", "")
        advanceUntilIdle()

        val lead = vm.uiState.value.enquiries.first()
        assertTrue(lead.isNamePending)

        // Receptionist calls, learns name is "Debanjan Sen" and class is "Class 10 ICSE"
        vm.saveCallRecord(
            enquiry = lead,
            callType = "Outgoing",
            outcome = "Answered",
            notes = "Spoke with mother. Inquiring about Class 10 ICSE Computer applications book.",
            updatedStatus = "Interested",
            nextFollowUpDate = "2026-12-03",
            updatedName = "Debanjan Sen",
            updatedClass = "Class 10 ICSE"
        )
        advanceUntilIdle()

        val updated = vm.uiState.value.enquiries.first()
        assertEquals("Debanjan Sen", updated.name)
        assertEquals("Class 10 ICSE", updated.courseOrClass)
        assertEquals("Interested", updated.status)
        assertEquals("2026-12-03", updated.nextFollowUpDate)
        assertEquals(false, updated.isNamePending)

        // Call log also reflects the student's name
        assertEquals(1, vm.uiState.value.callLogs.size)
        assertEquals("Debanjan Sen", vm.uiState.value.callLogs.first().enquiryName)
    }

    @Test
    fun testInitiateCallAndResumeShowsPostCallPrompt() = runTest(testDispatcher) {
        val vm = CallsViewModel(fakeEnquiryRepo, fakeAuthRepo)
        advanceUntilIdle()

        vm.saveEnquiry("Pooja Saha", "9876500112", "Class 9", "New", "Management", "", "")
        advanceUntilIdle()
        val enquiry = vm.uiState.value.enquiries.first()

        // Receptionist taps Call button on card
        vm.onInitiatedCall(enquiry)
        assertEquals(enquiry, vm.uiState.value.pendingPostCallLead)
        assertEquals(false, vm.uiState.value.isPostCallPromptVisible)

        // App resumes after dialer closes
        vm.onAppResumed()
        assertEquals(true, vm.uiState.value.isPostCallPromptVisible)

        // Receptionist chooses to dismiss
        vm.dismissPostCallPrompt()
        assertNull(vm.uiState.value.pendingPostCallLead)
        assertEquals(false, vm.uiState.value.isPostCallPromptVisible)
    }

    @Test
    fun testQuickLogNoAnswerSetsFollowUpToTomorrow() = runTest(testDispatcher) {
        val vm = CallsViewModel(fakeEnquiryRepo, fakeAuthRepo)
        advanceUntilIdle()

        vm.saveEnquiry("Rohan Sen", "9830099112", "Class 8", "New", "Management", "", "")
        advanceUntilIdle()
        val enquiry = vm.uiState.value.enquiries.first()

        vm.onInitiatedCall(enquiry)
        vm.onAppResumed()

        // Quick log: No Answer
        vm.quickLogCall("No Answer")
        advanceUntilIdle()

        // Prompt dismissed
        assertNull(vm.uiState.value.pendingPostCallLead)
        assertEquals(false, vm.uiState.value.isPostCallPromptVisible)

        // Call log created
        assertEquals(1, vm.uiState.value.callLogs.size)
        val call = vm.uiState.value.callLogs.first()
        assertEquals("Outgoing", call.callType)
        assertEquals("No Answer", call.outcome)
        assertEquals("No answer on call", call.notes)

        // Enquiry status updated to Contacted and follow-up scheduled for tomorrow
        val updatedEnquiry = vm.uiState.value.enquiries.first()
        assertEquals("Contacted", updatedEnquiry.status)
        assertEquals(LocalDate.now().plusDays(1).toString(), updatedEnquiry.nextFollowUpDate)
    }

    @Test
    fun testOpenCallLoggerFromPromptPrefillsLead() = runTest(testDispatcher) {
        val vm = CallsViewModel(fakeEnquiryRepo, fakeAuthRepo)
        advanceUntilIdle()

        vm.saveEnquiry("Debu Roy", "9831122445", "Class 10", "New", "Management", "", "")
        advanceUntilIdle()
        val enquiry = vm.uiState.value.enquiries.first()

        vm.onInitiatedCall(enquiry)
        vm.onAppResumed()

        // User taps "Answered — Add Details"
        vm.openCallLoggerFromPrompt()

        assertEquals(true, vm.uiState.value.isCallLoggerOpen)
        assertEquals(enquiry, vm.uiState.value.activeCallLead)
        assertNull(vm.uiState.value.pendingPostCallLead)
        assertEquals(false, vm.uiState.value.isPostCallPromptVisible)
    }
}
