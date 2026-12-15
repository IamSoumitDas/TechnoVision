package com.soumit.technovision.ui.screens.students

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.soumit.technovision.data.model.SessionCycle
import com.soumit.technovision.data.model.StudentModel
import com.soumit.technovision.data.model.StudentStatus
import com.soumit.technovision.data.repository.SessionEndAction
import com.soumit.technovision.data.repository.SessionEndOutcome
import com.soumit.technovision.data.repository.StudentRepository
import com.soumit.technovision.util.BillingUtils
import com.soumit.technovision.util.SessionDuesSummary
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.Calendar
import java.util.Locale
import javax.inject.Inject

data class SessionEndStudentItem(
    val student: StudentModel,
    val dues: SessionDuesSummary,
    val selectedOutcome: SessionEndOutcome? = SessionEndOutcome.PROMOTE,
    val nextClass: String = student.studentClass
)

data class SessionEndUiState(
    val selectedCycle: SessionCycle = SessionCycle.APR_MAR,
    val nextSessionYear: String = "",
    val items: List<SessionEndStudentItem> = emptyList(),
    val isLoading: Boolean = true,
    val isProcessing: Boolean = false,
    val resultMessage: String? = null
)

@HiltViewModel
class SessionEndViewModel @Inject constructor(
    private val studentRepository: StudentRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(SessionEndUiState())
    val uiState: StateFlow<SessionEndUiState> = _uiState.asStateFlow()

    private var allActiveStudents: List<StudentModel> = emptyList()

    init {
        val currentYear = Calendar.getInstance().get(Calendar.YEAR)
        _uiState.update { it.copy(nextSessionYear = "${currentYear + 1}") }
        observeStudents()
    }

    private fun observeStudents() {
        viewModelScope.launch {
            studentRepository.getStudentsStream().collect { students ->
                allActiveStudents = students.filter { it.status == StudentStatus.ACTIVE.name }
                rebuildItems()
            }
        }
    }

    fun selectCycle(cycle: SessionCycle) {
        val currentYear = Calendar.getInstance().get(Calendar.YEAR)
        val defaultNextYear = if (cycle == SessionCycle.JAN_DEC) {
            "${currentYear + 1}"
        } else {
            "${currentYear + 1}-${(currentYear + 2) % 100}"
        }
        _uiState.update { it.copy(selectedCycle = cycle, nextSessionYear = defaultNextYear) }
        rebuildItems()
    }

    fun updateNextSessionYear(year: String) {
        _uiState.update { it.copy(nextSessionYear = year) }
    }

    fun setOutcomeForStudent(studentId: String, outcome: SessionEndOutcome?) {
        _uiState.update { state ->
            state.copy(
                items = state.items.map { item ->
                    if (item.student.id == studentId) item.copy(selectedOutcome = outcome) else item
                }
            )
        }
    }

    fun setNextClassForStudent(studentId: String, nextClass: String) {
        _uiState.update { state ->
            state.copy(
                items = state.items.map { item ->
                    if (item.student.id == studentId) item.copy(nextClass = nextClass) else item
                }
            )
        }
    }

    fun setBulkOutcome(outcome: SessionEndOutcome?) {
        _uiState.update { state ->
            state.copy(items = state.items.map { it.copy(selectedOutcome = outcome) })
        }
    }

    fun executeSessionEnd() {
        val state = _uiState.value
        val today = Calendar.getInstance().let { cal ->
            String.format(
                Locale.US,
                "%04d-%02d-%02d",
                cal.get(Calendar.YEAR),
                cal.get(Calendar.MONTH) + 1,
                cal.get(Calendar.DAY_OF_MONTH)
            )
        }
        val actions = state.items.mapNotNull { item ->
            val outcome = item.selectedOutcome ?: return@mapNotNull null
            SessionEndAction(
                student = item.student,
                outcome = outcome,
                nextClass = item.nextClass.ifBlank { item.student.studentClass },
                nextSessionYear = state.nextSessionYear,
                sessionEndDate = today,
                carryForwardDue = item.dues.totalDue
            )
        }
        if (actions.isEmpty()) return

        viewModelScope.launch {
            _uiState.update { it.copy(isProcessing = true, resultMessage = null) }
            val result = studentRepository.processSessionEndBatch(actions)
            _uiState.update {
                it.copy(
                    isProcessing = false,
                    resultMessage = if (result.isSuccess) {
                        "Processed ${result.getOrDefault(0)} students for ${state.selectedCycle.label}"
                    } else {
                        result.exceptionOrNull()?.localizedMessage ?: "Session end failed"
                    }
                )
            }
        }
    }

    fun clearResultMessage() {
        _uiState.update { it.copy(resultMessage = null) }
    }

    private fun rebuildItems() {
        val cycle = _uiState.value.selectedCycle
        val filtered = allActiveStudents
            .filter { it.sessionCycle == cycle.name }
            .map { student ->
                val dues = BillingUtils.calculateSessionDues(student)
                SessionEndStudentItem(
                    student = student,
                    dues = dues,
                    selectedOutcome = SessionEndOutcome.PROMOTE,
                    nextClass = suggestNextClass(student.studentClass)
                )
            }
        _uiState.update { it.copy(items = filtered, isLoading = false) }
    }

    private fun suggestNextClass(currentClass: String): String {
        val num = currentClass.filter { it.isDigit() }.toIntOrNull() ?: return currentClass
        return currentClass.replace(num.toString(), (num + 1).toString())
    }
}
