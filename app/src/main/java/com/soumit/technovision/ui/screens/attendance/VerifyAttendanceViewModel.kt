package com.soumit.technovision.ui.screens.attendance

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.soumit.technovision.data.model.TeacherAttendanceRequestModel
import com.soumit.technovision.data.repository.AttendanceRepository
import com.soumit.technovision.data.repository.AuditLogRepository
import com.soumit.technovision.data.repository.AuthRepository
import com.soumit.technovision.data.repository.StaffRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class VerifyAttendanceUiState(
    val requests: List<TeacherAttendanceRequestModel> = emptyList(),
    val userMap: Map<String, String> = emptyMap(),
    val currentAdminName: String = "Admin",
    val isLoading: Boolean = true,
    val processingRequestId: String? = null,
    val isOnline: Boolean = true,
    val userMessage: String? = null
) {
    val pendingRequests: List<TeacherAttendanceRequestModel>
        get() = requests.filter { it.status.equals("Pending", ignoreCase = true) }

    val resolvedRequests: List<TeacherAttendanceRequestModel>
        get() = requests.filter { !it.status.equals("Pending", ignoreCase = true) }
}

@dagger.hilt.android.lifecycle.HiltViewModel
class VerifyAttendanceViewModel @javax.inject.Inject constructor(
    private val attendanceRepository: AttendanceRepository,
    private val staffRepository: StaffRepository,
    private val authRepository: AuthRepository,
    private val auditLogRepository: AuditLogRepository,
    private val networkMonitor: com.soumit.technovision.util.NetworkMonitor? = null
) : ViewModel() {

    private val _uiState = MutableStateFlow(VerifyAttendanceUiState())
    val uiState: StateFlow<VerifyAttendanceUiState> = _uiState.asStateFlow()

    init {
        loadAdminName()
        observeData()
        observeNetwork()
    }

    private fun observeNetwork() {
        if (networkMonitor == null) return
        viewModelScope.launch {
            networkMonitor.isOnline.collect { online ->
                _uiState.update { it.copy(isOnline = online) }
            }
        }
    }

    private var adminNameFromMap = false

    private fun loadAdminName() {
        viewModelScope.launch {
            val user = authRepository.currentUser
            if (user != null) {
                val userMap = staffRepository.getUsersMap().getOrDefault(emptyMap())
                val emailLower = user.email?.lowercase()
                val mapped = userMap[user.uid]
                    ?: userMap[user.email]
                    ?: emailLower?.let { userMap[it] }
                if (!mapped.isNullOrBlank()) {
                    adminNameFromMap = true
                }
                val resolved = mapped
                    ?: user.displayName?.takeIf { it.isNotBlank() }
                    ?: user.email?.substringBefore("@")
                    ?: "Admin"
                _uiState.update { state ->
                    if (!mapped.isNullOrBlank() || !adminNameFromMap) {
                        state.copy(currentAdminName = resolved)
                    } else {
                        state
                    }
                }
            }
        }
    }

    private fun observeData() {
        viewModelScope.launch {
            combine(
                attendanceRepository.getTeacherAttendanceRequestsStream(),
                staffRepository.getUsersMapStream()
            ) { reqs, users ->
                Pair(reqs, users)
            }.catch { e ->
                _uiState.update { it.copy(isLoading = false, userMessage = "Error: ${e.localizedMessage}") }
            }.collect { (reqs, users) ->
                val user = authRepository.currentUser
                val currentAdmin = _uiState.value.currentAdminName
                val mappedAdmin = if (user != null) {
                    val emailLower = user.email?.lowercase()
                    users[user.uid] ?: users[user.email] ?: emailLower?.let { users[it] }
                } else null
                val resolvedAdmin = if (!mappedAdmin.isNullOrBlank()) {
                    adminNameFromMap = true
                    mappedAdmin
                } else if (!adminNameFromMap && currentAdmin == "Admin" && user != null) {
                    user.displayName?.takeIf { it.isNotBlank() }
                        ?: user.email?.substringBefore("@")
                        ?: currentAdmin
                } else currentAdmin
                _uiState.update {
                    it.copy(
                        requests = reqs,
                        userMap = users,
                        currentAdminName = resolvedAdmin,
                        isLoading = false
                    )
                }
            }
        }
    }

    fun clearUserMessage() {
        _uiState.update { it.copy(userMessage = null) }
    }

    fun verifyRequest(request: TeacherAttendanceRequestModel) {
        if (_uiState.value.processingRequestId != null) return
        if (!_uiState.value.isOnline) {
            _uiState.update { it.copy(userMessage = "Connect to the internet to review requests") }
            return
        }
        val adminName = _uiState.value.currentAdminName
        _uiState.update { it.copy(processingRequestId = request.id) }

        viewModelScope.launch {
            val result = attendanceRepository.verifyTeacherAttendance(request.id, adminName)
            if (result.isSuccess) {
                auditLogRepository.log(
                    action = com.soumit.technovision.data.model.AuditAction.TATT_OK,
                    targetId = request.teacherId,
                    meta = mapOf("date" to request.date, "slot" to request.timeSlot)
                )
                _uiState.update { state ->
                    val updatedList = state.requests.map {
                        if (it.id == request.id) it.copy(status = "Verified", verifiedBy = adminName) else it
                    }
                    state.copy(
                        requests = updatedList,
                        processingRequestId = null,
                        userMessage = "Attendance approved"
                    )
                }
            } else {
                _uiState.update {
                    it.copy(
                        processingRequestId = null,
                        userMessage = "Verification failed: ${result.exceptionOrNull()?.localizedMessage}"
                    )
                }
            }
        }
    }

    fun rejectRequest(request: TeacherAttendanceRequestModel) {
        if (_uiState.value.processingRequestId != null) return
        if (!_uiState.value.isOnline) {
            _uiState.update { it.copy(userMessage = "Connect to the internet to review requests") }
            return
        }
        val adminName = _uiState.value.currentAdminName
        _uiState.update { it.copy(processingRequestId = request.id) }

        viewModelScope.launch {
            val result = attendanceRepository.rejectTeacherAttendance(request.id, adminName)
            if (result.isSuccess) {
                auditLogRepository.log(
                    action = com.soumit.technovision.data.model.AuditAction.TATT_NO,
                    targetId = request.teacherId,
                    meta = mapOf("date" to request.date, "slot" to request.timeSlot)
                )
                _uiState.update { state ->
                    val updatedList = state.requests.map {
                        if (it.id == request.id) it.copy(status = "Rejected", rejectedBy = adminName) else it
                    }
                    state.copy(
                        requests = updatedList,
                        processingRequestId = null,
                        userMessage = "Attendance rejected"
                    )
                }
            } else {
                _uiState.update {
                    it.copy(
                        processingRequestId = null,
                        userMessage = "Rejection failed: ${result.exceptionOrNull()?.localizedMessage}"
                    )
                }
            }
        }
    }
}
