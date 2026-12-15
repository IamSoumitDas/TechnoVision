package com.soumit.technovision.ui.screens.calls

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.soumit.technovision.data.model.CallLogModel
import com.soumit.technovision.data.model.EnquiryModel
import com.soumit.technovision.data.repository.AuthRepository
import com.soumit.technovision.data.repository.EnquiryRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import javax.inject.Inject

data class CallsUiState(
    val selectedTab: Int = 0, // 0: Enquiries, 1: Follow-ups Due, 2: Call Log
    val searchQuery: String = "",
    val selectedStatusFilter: String = "All",
    val enquiries: List<EnquiryModel> = emptyList(),
    val callLogs: List<CallLogModel> = emptyList(),
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
    val successMessage: String? = null,
    // Add/Edit sheet state
    val isAddEditSheetOpen: Boolean = false,
    val editingEnquiry: EnquiryModel? = null,
    val duplicatePhoneWarning: String? = null,
    // Quick Call Logger state
    val isCallLoggerOpen: Boolean = false,
    val activeCallLead: EnquiryModel? = null,
    // Quick Post-Call Prompt state
    val pendingPostCallLead: EnquiryModel? = null,
    val isPostCallPromptVisible: Boolean = false,
    // Bulk Import state
    val isBulkImportOpen: Boolean = false,
    // Selection mode state
    val isSelectionMode: Boolean = false,
    val selectedIds: Set<String> = emptySet(),
    // Calling queue mode
    val isQueueMode: Boolean = false,
    // Current user context
    val currentStaffName: String = "Staff"
) {
    val todayDateString: String = LocalDate.now().toString()

    val filteredEnquiries: List<EnquiryModel>
        get() {
            var list = enquiries.filter { !it.isDeleted }
            if (selectedStatusFilter != "All") {
                list = list.filter { it.status.equals(selectedStatusFilter, ignoreCase = true) }
            }
            if (searchQuery.isNotBlank()) {
                val q = searchQuery.trim().lowercase()
                list = list.filter {
                    it.name.lowercase().contains(q) ||
                    it.phone.contains(q) ||
                    it.courseOrClass.lowercase().contains(q) ||
                    it.notes.lowercase().contains(q)
                }
            }
            return list
        }

    val followUpsDueList: List<EnquiryModel>
        get() {
            return enquiries
                .filter { !it.isDeleted && it.nextFollowUpDate.isNotBlank() && it.status !in listOf("Admitted", "Closed") }
                .sortedWith(compareBy({ it.nextFollowUpDate }, { it.name.lowercase() }))
        }

    val dueTodayOrOverdueCount: Int
        get() {
            val today = todayDateString
            return enquiries.count {
                !it.isDeleted &&
                it.nextFollowUpDate.isNotBlank() &&
                it.nextFollowUpDate <= today &&
                it.status !in listOf("Admitted", "Closed")
            }
        }

    val callsTodayCount: Int
        get() {
            val today = LocalDate.now()
            return callLogs.count {
                !it.isDeleted &&
                Instant.ofEpochMilli(it.timestamp).atZone(ZoneId.systemDefault()).toLocalDate() == today
            }
        }

    val statusCounts: Map<String, Int>
        get() {
            val active = enquiries.filter { !it.isDeleted }
            val counts = mutableMapOf("All" to active.size)
            active.forEach { e ->
                counts[e.status] = (counts[e.status] ?: 0) + 1
            }
            return counts
        }

    val filteredFollowUpsDueList: List<EnquiryModel>
        get() {
            if (searchQuery.isBlank()) return followUpsDueList
            val q = searchQuery.trim().lowercase()
            return followUpsDueList.filter {
                it.name.lowercase().contains(q) ||
                it.phone.contains(q) ||
                it.courseOrClass.lowercase().contains(q) ||
                it.notes.lowercase().contains(q)
            }
        }

    val filteredCallLogs: List<CallLogModel>
        get() {
            val active = callLogs.filter { !it.isDeleted }
            if (searchQuery.isBlank()) return active
            val q = searchQuery.trim().lowercase()
            return active.filter {
                it.enquiryName.lowercase().contains(q) ||
                it.phone.contains(q) ||
                it.outcome.lowercase().contains(q) ||
                it.notes.lowercase().contains(q)
            }
        }
}

data class BulkImportPreview(
    val validCount: Int,
    val duplicateCount: Int,
    val invalidCount: Int
)

@HiltViewModel
class CallsViewModel @Inject constructor(
    private val enquiryRepository: EnquiryRepository,
    private val authRepository: AuthRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(CallsUiState())
    val uiState: StateFlow<CallsUiState> = _uiState.asStateFlow()

    init {
        loadData()
        loadCurrentStaff()
    }

    private fun loadData() {
        viewModelScope.launch {
            enquiryRepository.getEnquiriesStream().collect { list ->
                _uiState.update { it.copy(enquiries = list) }
            }
        }
        viewModelScope.launch {
            enquiryRepository.getCallLogsStream().collect { list ->
                _uiState.update { it.copy(callLogs = list) }
            }
        }
    }

    private fun loadCurrentStaff() {
        viewModelScope.launch {
            val nameResult = authRepository.getCurrentUserName()
            val staffName = nameResult.getOrNull()?.ifBlank { "Staff" } ?: "Staff"
            _uiState.update { it.copy(currentStaffName = staffName) }
        }
    }

    fun selectTab(index: Int) {
        _uiState.update {
            it.copy(
                selectedTab = index,
                isSelectionMode = false,
                selectedIds = emptySet()
            )
        }
    }

    fun toggleSelectionMode() {
        _uiState.update {
            val next = !it.isSelectionMode
            it.copy(
                isSelectionMode = next,
                selectedIds = if (next) it.selectedIds else emptySet()
            )
        }
    }

    fun exitSelectionMode() {
        _uiState.update { it.copy(isSelectionMode = false, selectedIds = emptySet()) }
    }

    fun toggleItemSelection(id: String) {
        _uiState.update { state ->
            val updated = if (id in state.selectedIds) {
                state.selectedIds - id
            } else {
                state.selectedIds + id
            }
            state.copy(isSelectionMode = true, selectedIds = updated)
        }
    }

    fun selectAllInCurrentTab() {
        _uiState.update { state ->
            val currentIds = when (state.selectedTab) {
                0 -> state.filteredEnquiries.map { it.id }
                1 -> state.filteredFollowUpsDueList.map { it.id }
                else -> state.filteredCallLogs.map { it.id }
            }.toSet()

            val allSelected = currentIds.isNotEmpty() && state.selectedIds.containsAll(currentIds)
            state.copy(
                isSelectionMode = true,
                selectedIds = if (allSelected) emptySet() else currentIds
            )
        }
    }

    fun deleteSelectedItems() {
        val state = _uiState.value
        val ids = state.selectedIds.toList()
        if (ids.isEmpty()) return

        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true) }
            val result = if (state.selectedTab == 2) {
                enquiryRepository.hardDeleteCallLogs(ids)
            } else {
                enquiryRepository.hardDeleteEnquiries(ids)
            }
            result.onSuccess { count ->
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        isSelectionMode = false,
                        selectedIds = emptySet(),
                        successMessage = "Permanently deleted $count item(s) from Firestore"
                    )
                }
            }.onFailure { e ->
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        errorMessage = "Delete failed: ${e.message}"
                    )
                }
            }
        }
    }

    fun startCallingQueue(): EnquiryModel? {
        val next = getNextQueueLead(excludeId = null)
        if (next != null) {
            _uiState.update { it.copy(isQueueMode = true) }
        } else {
            _uiState.update { it.copy(errorMessage = "No uncalled 'New' leads in current list") }
        }
        return next
    }

    fun stopCallingQueue() {
        _uiState.update { it.copy(isQueueMode = false) }
    }

    fun getNextQueueLead(excludeId: String?): EnquiryModel? {
        val list = _uiState.value.filteredEnquiries
        return list.firstOrNull {
            it.id != excludeId && it.status.equals("New", ignoreCase = true)
        } ?: list.firstOrNull { it.id != excludeId }
    }

    fun previewBulkNumbers(rawText: String): BulkImportPreview {
        val lines = rawText.lines().map { it.trim() }.filter { it.isNotEmpty() }
        if (lines.isEmpty()) return BulkImportPreview(0, 0, 0)
        val existingPhones = _uiState.value.enquiries
            .filter { !it.isDeleted }
            .map { it.phone.filter { ch -> ch.isDigit() }.takeLast(10) }
            .toSet()

        var valid = 0
        var duplicate = 0
        var invalid = 0
        val seenInBatch = mutableSetOf<String>()

        for (line in lines) {
            val digits = line.filter { it.isDigit() }
            if (digits.length < 10) {
                invalid++
            } else {
                val normalized = digits.takeLast(10)
                if (normalized in existingPhones || !seenInBatch.add(normalized)) {
                    duplicate++
                } else {
                    valid++
                }
            }
        }
        return BulkImportPreview(valid, duplicate, invalid)
    }

    fun setSearchQuery(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
    }

    fun setStatusFilter(status: String) {
        _uiState.update { it.copy(selectedStatusFilter = status) }
    }

    fun openNewEnquirySheet() {
        _uiState.update {
            it.copy(
                isAddEditSheetOpen = true,
                editingEnquiry = null,
                duplicatePhoneWarning = null
            )
        }
    }

    fun openEditEnquirySheet(enquiry: EnquiryModel) {
        _uiState.update {
            it.copy(
                isAddEditSheetOpen = true,
                editingEnquiry = enquiry,
                duplicatePhoneWarning = null
            )
        }
    }

    fun closeAddEditSheet() {
        _uiState.update {
            it.copy(
                isAddEditSheetOpen = false,
                editingEnquiry = null,
                duplicatePhoneWarning = null
            )
        }
    }

    fun checkDuplicatePhone(phone: String) {
        val currentEditingId = _uiState.value.editingEnquiry?.id
        val digits = phone.filter { it.isDigit() }
        if (digits.length >= 10) {
            viewModelScope.launch {
                val match = enquiryRepository.findEnquiryByPhone(phone, excludeId = currentEditingId)
                if (match != null) {
                    _uiState.update {
                        it.copy(duplicatePhoneWarning = "Number already saved for ${match.name}")
                    }
                } else {
                    _uiState.update { it.copy(duplicatePhoneWarning = null) }
                }
            }
        } else {
            _uiState.update { it.copy(duplicatePhoneWarning = null) }
        }
    }

    fun saveEnquiry(
        name: String,
        phone: String,
        courseOrClass: String,
        status: String,
        leadSource: String,
        nextFollowUpDate: String,
        notes: String
    ) {
        if (_uiState.value.isLoading) return
        val digits = phone.filter { it.isDigit() }
        if (digits.length < 10) {
            _uiState.update { it.copy(errorMessage = "Please enter a valid 10-digit mobile number") }
            return
        }
        val cleanPhone = digits.takeLast(10)

        val effectiveName = name.trim().ifBlank { "New Enquiry" }

        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            val existing = _uiState.value.editingEnquiry
            val model = existing?.copy(
                name = effectiveName,
                phone = cleanPhone,
                courseOrClass = courseOrClass.trim(),
                status = status,
                leadSource = leadSource,
                nextFollowUpDate = nextFollowUpDate.trim(),
                notes = notes.trim()
            ) ?: EnquiryModel(
                name = effectiveName,
                phone = cleanPhone,
                courseOrClass = courseOrClass.trim(),
                status = status,
                leadSource = leadSource,
                nextFollowUpDate = nextFollowUpDate.trim(),
                notes = notes.trim()
            )

            val result = enquiryRepository.saveEnquiry(model)
            if (result.isSuccess) {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        isAddEditSheetOpen = false,
                        editingEnquiry = null,
                        successMessage = if (existing == null) "Enquiry saved" else "Changes saved"
                    )
                }
            } else {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        errorMessage = result.exceptionOrNull()?.message ?: "Failed to save enquiry"
                    )
                }
            }
        }
    }

    fun deleteEnquiry(enquiry: EnquiryModel) {
        viewModelScope.launch {
            val result = enquiryRepository.deleteEnquiry(enquiry.id, enquiry.name)
            if (result.isSuccess) {
                _uiState.update { it.copy(successMessage = "Enquiry deleted") }
            } else {
                _uiState.update {
                    it.copy(errorMessage = result.exceptionOrNull()?.message ?: "Failed to delete enquiry")
                }
            }
        }
    }

    fun openCallLogger(enquiry: EnquiryModel?) {
        _uiState.update {
            it.copy(
                isCallLoggerOpen = true,
                activeCallLead = enquiry
            )
        }
    }

    fun closeCallLogger() {
        _uiState.update {
            it.copy(
                isCallLoggerOpen = false,
                activeCallLead = null
            )
        }
    }

    fun saveCallRecord(
        enquiry: EnquiryModel?,
        callType: String,
        outcome: String,
        notes: String,
        updatedStatus: String?,
        nextFollowUpDate: String?,
        updatedName: String? = null,
        updatedClass: String? = null
    ) {
        if (_uiState.value.isLoading) return
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            val finalName = updatedName?.trim()?.ifBlank { null } ?: enquiry?.name ?: "General Call"
            val callLog = CallLogModel(
                enquiryId = enquiry?.id ?: "",
                enquiryName = finalName,
                phone = enquiry?.phone ?: "",
                callType = callType,
                outcome = outcome,
                notes = notes.trim(),
                callerStaffName = _uiState.value.currentStaffName,
                callerStaffId = authRepository.currentUserId ?: "",
                timestamp = System.currentTimeMillis()
            )

            val result = enquiryRepository.logCall(
                callLog = callLog,
                updateEnquiryStatus = updatedStatus,
                nextFollowUpDate = nextFollowUpDate,
                updateEnquiryName = updatedName,
                updateEnquiryClass = updatedClass
            )

            if (result.isSuccess) {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        isCallLoggerOpen = false,
                        activeCallLead = null,
                        successMessage = "Call logged"
                    )
                }
            } else {
                _uiState.update {
                    it.copy(
                        errorMessage = result.exceptionOrNull()?.message ?: "Failed to log call"
                    )
                }
            }
        }
    }

    fun openBulkImport() {
        _uiState.update { it.copy(isBulkImportOpen = true) }
    }

    fun closeBulkImport() {
        _uiState.update { it.copy(isBulkImportOpen = false) }
    }

    fun importBulkPhoneNumbers(
        rawText: String,
        leadSource: String,
        defaultFollowUpDate: String = ""
    ) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }

            // Extract all candidate phone numbers (10 digits)
            val tokens = rawText.split("\n", ",", ";", "\t", " ", "|")
            val candidateNumbers = mutableSetOf<String>()

            for (token in tokens) {
                val digits = token.filter { it.isDigit() }
                if (digits.length >= 10) {
                    val tenDigits = digits.takeLast(10)
                    if (tenDigits.length == 10 && tenDigits.first() in '6'..'9') {
                        candidateNumbers.add(tenDigits)
                    }
                }
            }

            if (candidateNumbers.isEmpty()) {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        errorMessage = "No 10-digit numbers found in pasted text"
                    )
                }
                return@launch
            }

            // Check existing numbers
            val currentPhones = _uiState.value.enquiries
                .filter { !it.isDeleted }
                .map { it.phone.filter { ch -> ch.isDigit() }.takeLast(10) }
                .toSet()

            val newNumbers = candidateNumbers.filter { it !in currentPhones }
            val duplicateCount = candidateNumbers.size - newNumbers.size

            if (newNumbers.isEmpty()) {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        isBulkImportOpen = false,
                        errorMessage = "All numbers are already saved in enquiries"
                    )
                }
                return@launch
            }

            val newEnquiries = newNumbers.map { phone ->
                EnquiryModel(
                    name = "New Enquiry",
                    phone = phone,
                    courseOrClass = "",
                    status = "New",
                    leadSource = leadSource.ifBlank { "Management" },
                    nextFollowUpDate = defaultFollowUpDate,
                    notes = "Imported from phone list"
                )
            }

            val result = enquiryRepository.saveBulkEnquiries(newEnquiries)
            if (result.isSuccess) {
                val addedCount = result.getOrNull() ?: newEnquiries.size
                val msg = if (duplicateCount > 0) {
                    "$addedCount numbers imported ($duplicateCount existing skipped)"
                } else {
                    "$addedCount numbers imported"
                }
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        isBulkImportOpen = false,
                        successMessage = msg
                    )
                }
            } else {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        errorMessage = result.exceptionOrNull()?.message ?: "Failed to import numbers"
                    )
                }
            }
        }
    }

    fun onInitiatedCall(enquiry: EnquiryModel) {
        _uiState.update {
            it.copy(
                pendingPostCallLead = enquiry,
                isPostCallPromptVisible = false
            )
        }
    }

    fun onAppResumed() {
        if (_uiState.value.pendingPostCallLead != null) {
            _uiState.update { it.copy(isPostCallPromptVisible = true) }
        }
    }

    fun dismissPostCallPrompt() {
        _uiState.update {
            it.copy(
                pendingPostCallLead = null,
                isPostCallPromptVisible = false
            )
        }
    }

    fun openCallLoggerFromPrompt() {
        val lead = _uiState.value.pendingPostCallLead
        _uiState.update {
            it.copy(
                pendingPostCallLead = null,
                isPostCallPromptVisible = false,
                isCallLoggerOpen = true,
                activeCallLead = lead
            )
        }
    }

    fun quickLogCall(outcome: String) {
        val lead = _uiState.value.pendingPostCallLead ?: return
        val tomorrow = LocalDate.now().plusDays(1).toString()
        val mappedOutcome = when (outcome) {
            "Busy" -> "Other"
            else -> outcome
        }
        val note = when (outcome) {
            "No Answer" -> "No answer on call"
            "Busy" -> "Call busy / rejected"
            else -> ""
        }
        val updatedStatus = if (lead.status == "New") "Contacted" else null

        // Clear prompt immediately
        _uiState.update {
            it.copy(
                pendingPostCallLead = null,
                isPostCallPromptVisible = false
            )
        }

        saveCallRecord(
            enquiry = lead,
            callType = "Outgoing",
            outcome = mappedOutcome,
            notes = note,
            updatedStatus = updatedStatus,
            nextFollowUpDate = tomorrow
        )
    }

    fun reportError(message: String) {
        _uiState.update { it.copy(errorMessage = message) }
    }

    fun clearMessages() {
        _uiState.update { it.copy(errorMessage = null, successMessage = null) }
    }
}
