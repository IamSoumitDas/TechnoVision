package com.soumit.technovision.ui.screens.enquiry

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

data class EnquiryUiState(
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
}

@HiltViewModel
class EnquiryManagerViewModel @Inject constructor(
    private val enquiryRepository: EnquiryRepository,
    private val authRepository: AuthRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(EnquiryUiState())
    val uiState: StateFlow<EnquiryUiState> = _uiState.asStateFlow()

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
        _uiState.update { it.copy(selectedTab = index) }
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
                        it.copy(duplicatePhoneWarning = "Notice: Number already saved for ${match.name} (${match.status})")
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
        val cleanPhone = phone.filter { it.isDigit() }
        if (cleanPhone.length < 10) {
            _uiState.update { it.copy(errorMessage = "Please enter a valid 10-digit mobile number") }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            val existing = _uiState.value.editingEnquiry
            val model = existing?.copy(
                name = name.trim(),
                phone = cleanPhone,
                courseOrClass = courseOrClass.trim(),
                status = status,
                leadSource = leadSource,
                nextFollowUpDate = nextFollowUpDate.trim(),
                notes = notes.trim()
            ) ?: EnquiryModel(
                name = name.trim(),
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
                        successMessage = if (existing == null) "Enquiry added successfully" else "Enquiry updated"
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
            enquiryRepository.deleteEnquiry(enquiry.id, enquiry.name)
            _uiState.update { it.copy(successMessage = "Enquiry removed") }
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
        nextFollowUpDate: String?
    ) {
        viewModelScope.launch {
            val callLog = CallLogModel(
                enquiryId = enquiry?.id ?: "",
                enquiryName = enquiry?.name ?: "General Call",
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
                nextFollowUpDate = nextFollowUpDate
            )

            if (result.isSuccess) {
                _uiState.update {
                    it.copy(
                        isCallLoggerOpen = false,
                        activeCallLead = null,
                        successMessage = "Call record logged"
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

    fun reportError(message: String) {
        _uiState.update { it.copy(errorMessage = message) }
    }

    fun clearMessages() {
        _uiState.update { it.copy(errorMessage = null, successMessage = null) }
    }
}
