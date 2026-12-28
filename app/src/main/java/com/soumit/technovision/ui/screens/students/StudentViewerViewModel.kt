package com.soumit.technovision.ui.screens.students

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import com.soumit.technovision.data.model.FeePaymentModel
import com.soumit.technovision.data.model.StudentModel
import com.soumit.technovision.data.repository.AuthRepository
import com.soumit.technovision.data.repository.FeeRepository
import com.soumit.technovision.data.repository.SessionHistoryEntry
import com.soumit.technovision.data.repository.StaffRepository
import com.soumit.technovision.data.repository.StudentRepository
import com.soumit.technovision.navigation.Screen
import com.soumit.technovision.util.BillingUtils
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class StudentViewerUiState(
    val student: StudentModel? = null,
    val weeklySchedule: Map<String, String> = emptyMap(),
    val paymentHistory: List<FeePaymentModel> = emptyList(),
    val sessionHistory: List<SessionHistoryEntry> = emptyList(),
    val totalPaid: Long = 0L,
    val paidInSession: Long = 0L,
    val calculatedMonthsDue: Int = 0,
    val expectedTotalFees: Long = 0L,
    val userRole: String = "",
    val isLoading: Boolean = true,
    val isUpdatingStatus: Boolean = false,
    val statusMessage: String? = null,
    val errorMessage: String? = null
) {
    val outstandingDue: Long
        get() = (expectedTotalFees - paidInSession + (student?.previousSessionDue ?: 0L)).coerceAtLeast(0L)

    val canEditStudent: Boolean
        get() = userRole.equals("owner", ignoreCase = true) ||
            userRole.equals("admin", ignoreCase = true) ||
            userRole.equals("receptionist", ignoreCase = true)
}

@HiltViewModel
class StudentViewerViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val studentRepository: StudentRepository,
    private val feeRepository: FeeRepository,
    private val defaultDispatcher: CoroutineDispatcher,
    private val authRepository: AuthRepository? = null,
    private val staffRepository: StaffRepository? = null
) : ViewModel() {

    private val studentId: String = savedStateHandle.get<String>("studentId")
        ?: runCatching { savedStateHandle.toRoute<Screen.StudentViewer>().studentId }.getOrDefault("")

    private val _uiState = MutableStateFlow(StudentViewerUiState())
    val uiState: StateFlow<StudentViewerUiState> = _uiState.asStateFlow()

    init {
        loadUserRole()
        loadStudentData()
        loadSessionHistory()
    }

    private fun loadSessionHistory() {
        if (studentId.isBlank()) return
        viewModelScope.launch {
            studentRepository.getSessionHistory(studentId).onSuccess { history ->
                _uiState.update { it.copy(sessionHistory = history) }
            }
        }
    }

    private fun loadUserRole() {
        val currentUserId = authRepository?.currentUserId ?: return
        viewModelScope.launch {
            val role = authRepository.getUserRole(currentUserId)
                .getOrDefault("")
                .trim()
                .lowercase()
            _uiState.update { it.copy(userRole = role) }
        }
    }

    private fun loadStudentData() {
        if (studentId.isBlank()) {
            _uiState.update { it.copy(isLoading = false, errorMessage = "Invalid student ID") }
            return
        }

        viewModelScope.launch {
            val usersFlow = staffRepository?.getUsersMapStream()?.catch { emit(emptyMap()) }
                ?: kotlinx.coroutines.flow.flowOf(emptyMap())
            combine(
                studentRepository.getStudentStream(studentId),
                feeRepository.getPaymentsForStudentStream(studentId),
                usersFlow
            ) { student, payments, usersMap ->
                if (student != null) {
                    val sessionDues = BillingUtils.calculateSessionDues(student)
                    val sortedPayments = payments
                        .sortedByDescending { it.timestamp?.seconds ?: 0L }
                        .map { p ->
                            p.copy(
                                receivedBy = usersMap[p.receivedBy]
                                    ?: usersMap[p.receivedBy.lowercase()]
                                    ?: p.receivedBy
                            )
                        }
                    val allTimePaid = sortedPayments.sumOf { it.amountPaid }
                    val effectivePaidInSession = if (student.sessionYear.isNotBlank() || student.currentSessionPaid > 0L) {
                        sessionDues.paidInSession
                    } else {
                        allTimePaid
                    }
                    StudentViewerUiState(
                        student = student,
                        weeklySchedule = student.weeklySchedule,
                        paymentHistory = sortedPayments,
                        totalPaid = allTimePaid,
                        paidInSession = effectivePaidInSession,
                        calculatedMonthsDue = sessionDues.billableMonths,
                        expectedTotalFees = sessionDues.expectedSessionFee,
                        isLoading = false
                    )
                } else {
                    StudentViewerUiState(
                        student = null,
                        isLoading = false,
                        errorMessage = "Student not found"
                    )
                }
            }.flowOn(defaultDispatcher)
            .catch { error ->
                _uiState.update { it.copy(isLoading = false, errorMessage = error.localizedMessage) }
            }.collect { newState ->
                _uiState.update { current ->
                    newState.copy(
                        sessionHistory = current.sessionHistory,
                        userRole = current.userRole,
                        isUpdatingStatus = current.isUpdatingStatus,
                        statusMessage = current.statusMessage
                    )
                }
            }
        }
    }

    fun markDroppedOut(dropoutDate: String, reason: String) {
        if (studentId.isBlank() || _uiState.value.isUpdatingStatus) return
        viewModelScope.launch {
            _uiState.update { it.copy(isUpdatingStatus = true, statusMessage = null) }
            val result = studentRepository.markStudentDroppedOut(studentId, dropoutDate, reason)
            _uiState.update {
                it.copy(
                    isUpdatingStatus = false,
                    statusMessage = if (result.isSuccess) "Student marked as Dropped Out" else result.exceptionOrNull()?.localizedMessage ?: "Failed to update status"
                )
            }
        }
    }

    fun reactivateStudent() {
        if (studentId.isBlank() || _uiState.value.isUpdatingStatus) return
        viewModelScope.launch {
            _uiState.update { it.copy(isUpdatingStatus = true, statusMessage = null) }
            val result = studentRepository.reactivateStudent(studentId)
            _uiState.update {
                it.copy(
                    isUpdatingStatus = false,
                    statusMessage = if (result.isSuccess) "Student reactivated" else result.exceptionOrNull()?.localizedMessage ?: "Failed to reactivate"
                )
            }
        }
    }

    fun clearStatusMessage() {
        _uiState.update { it.copy(statusMessage = null) }
    }
}
