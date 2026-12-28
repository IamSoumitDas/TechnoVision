package com.soumit.technovision.ui.screens.students

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.soumit.technovision.data.model.DEFAULT_SCHOOLS
import com.soumit.technovision.data.model.SchoolModel
import com.soumit.technovision.data.model.StudentModel
import com.soumit.technovision.data.model.StudentStatus
import com.soumit.technovision.data.model.defaultNextSessionYear
import com.soumit.technovision.data.repository.AuditLogRepository
import com.soumit.technovision.data.repository.SchoolRepository
import com.soumit.technovision.data.repository.SessionEndAction
import com.soumit.technovision.data.repository.SessionEndOutcome
import com.soumit.technovision.data.repository.StudentRepository
import com.soumit.technovision.util.BillingUtils
import com.soumit.technovision.util.NetworkMonitor
import com.soumit.technovision.util.SessionDuesSummary
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.Calendar
import java.util.Locale
import javax.inject.Inject

data class SessionEndStudentItem(
    val student: StudentModel,
    val dues: SessionDuesSummary,
    val maxBillableMonths: Int = 12,
    val selectedOutcome: SessionEndOutcome? = null,
    val nextClass: String = student.studentClass
)

data class SessionEndUiState(
    val schools: List<SchoolModel> = DEFAULT_SCHOOLS,
    val schoolActiveCounts: Map<String, Int> = emptyMap(),
    val selectedSchool: SchoolModel = DEFAULT_SCHOOLS.first(),
    val nextSessionYear: String = "",
    val alreadyEndedCount: Int = 0,
    val items: List<SessionEndStudentItem> = emptyList(),
    val isLoading: Boolean = true,
    val isProcessing: Boolean = false,
    val isOnline: Boolean = true,
    val resultMessage: String? = null
)

@HiltViewModel
class SessionEndViewModel @Inject constructor(
    private val studentRepository: StudentRepository,
    private val schoolRepository: SchoolRepository,
    private val auditLogRepository: AuditLogRepository,
    private val networkMonitor: NetworkMonitor? = null
) : ViewModel() {

    private val _uiState = MutableStateFlow(SessionEndUiState())
    val uiState: StateFlow<SessionEndUiState> = _uiState.asStateFlow()

    private var allActiveStudents: List<StudentModel> = emptyList()

    private val romanClasses = listOf("I", "II", "III", "IV", "V", "VI", "VII", "VIII", "IX", "X", "XI", "XII")

    init {
        val cal = Calendar.getInstance()
        val currentYear = cal.get(Calendar.YEAR)
        val currentMonth = cal.get(Calendar.MONTH) + 1
        val initialSchool = _uiState.value.selectedSchool
        _uiState.update {
            it.copy(nextSessionYear = initialSchool.cycleEnum.defaultNextSessionYear(currentYear, currentMonth))
        }
        observeSchools()
        observeStudents()
        observeNetwork()
    }

    private fun observeSchools() {
        viewModelScope.launch {
            schoolRepository.schoolsFlow
                .catch { e ->
                    _uiState.update { it.copy(resultMessage = e.localizedMessage ?: "Failed to load schools") }
                }
                .collect { schools ->
                    if (schools.isNotEmpty()) {
                        _uiState.update { state ->
                            val selected = schools.firstOrNull { it.id == state.selectedSchool.id } ?: schools.first()
                            state.copy(schools = schools, selectedSchool = selected)
                        }
                        rebuildItems()
                    }
                }
        }
    }

    private fun observeNetwork() {
        if (networkMonitor == null) return
        viewModelScope.launch {
            networkMonitor.isOnline.collect { online ->
                _uiState.update { it.copy(isOnline = online) }
            }
        }
    }

    private fun observeStudents() {
        viewModelScope.launch {
            studentRepository.getStudentsStream()
                .catch { e ->
                    _uiState.update { it.copy(isLoading = false, resultMessage = e.localizedMessage ?: "Failed to load students") }
                }
                .collect { students ->
                    allActiveStudents = students.filter { it.status == StudentStatus.ACTIVE.name }
                    rebuildItems()
                }
        }
    }

    fun selectSchool(school: SchoolModel) {
        val cal = Calendar.getInstance()
        val currentYear = cal.get(Calendar.YEAR)
        val currentMonth = cal.get(Calendar.MONTH) + 1
        val defaultNextYear = school.cycleEnum.defaultNextSessionYear(currentYear, currentMonth)
        _uiState.update { it.copy(selectedSchool = school, nextSessionYear = defaultNextYear) }
        rebuildItems()
    }

    fun updateNextSessionYear(year: String) {
        val school = _uiState.value.selectedSchool
        val alreadyEnded = allActiveStudents.count {
            matchesSchool(it, school) && year.isNotBlank() && it.sessionYear.equals(year.trim(), ignoreCase = true)
        }
        _uiState.update { it.copy(nextSessionYear = year, alreadyEndedCount = alreadyEnded) }
    }

    fun setOutcomeForStudent(studentId: String, outcome: SessionEndOutcome?) {
        val cap = maxMonthsFor(outcome)
        _uiState.update { state ->
            state.copy(
                items = state.items.map { item ->
                    if (item.student.id == studentId) {
                        item.copy(
                            selectedOutcome = outcome,
                            maxBillableMonths = cap,
                            dues = BillingUtils.calculateSessionDues(item.student, maxBillableMonths = cap)
                        )
                    } else item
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
        val cap = maxMonthsFor(outcome)
        _uiState.update { state ->
            state.copy(
                items = state.items.map { item ->
                    item.copy(
                        selectedOutcome = outcome,
                        maxBillableMonths = cap,
                        dues = BillingUtils.calculateSessionDues(item.student, maxBillableMonths = cap)
                    )
                }
            )
        }
    }

    fun executeSessionEnd() {
        val state = _uiState.value
        if (state.isProcessing) return
        if (!state.isOnline) {
            _uiState.update { it.copy(resultMessage = "Connect to the internet to run Session End.") }
            return
        }
        val nextYearTrimmed = state.nextSessionYear.trim()
        if (nextYearTrimmed.isBlank()) {
            _uiState.update { it.copy(resultMessage = "Please enter the next session year before continuing.") }
            return
        }
        val cal = Calendar.getInstance()
        val today = String.format(
            Locale.US,
            "%04d-%02d-%02d",
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH) + 1,
            cal.get(Calendar.DAY_OF_MONTH)
        )
        val startYear = Regex("\\d{4}").find(nextYearTrimmed)?.value?.toIntOrNull() ?: cal.get(Calendar.YEAR)
        val startMonth = state.selectedSchool.cycleEnum.startMonth
        val nextSessionStartDate = String.format(Locale.US, "%04d-%02d-01", startYear, startMonth)

        val actions = state.items.mapNotNull { item ->
            val outcome = item.selectedOutcome ?: return@mapNotNull null
            SessionEndAction(
                student = item.student,
                outcome = outcome,
                nextClass = item.nextClass.ifBlank { item.student.studentClass },
                nextSessionYear = nextYearTrimmed,
                sessionStartDate = if (outcome == SessionEndOutcome.PROMOTE_CONTINUING || outcome == SessionEndOutcome.PROMOTE_WITH_BREAK) nextSessionStartDate else "",
                sessionEndDate = today,
                carryForwardDue = item.dues.totalDue
            )
        }
        if (actions.isEmpty()) return

        viewModelScope.launch {
            _uiState.update { it.copy(isProcessing = true, resultMessage = null) }
            val result = studentRepository.processSessionEndBatch(actions)
            if (result.isSuccess) {
                val count = result.getOrDefault(0)
                auditLogRepository.log(
                    action = com.soumit.technovision.data.model.AuditAction.SESSION_END,
                    meta = mapOf("school" to state.selectedSchool.name, "n" to count)
                )
            }
            val processedIds = actions.map { it.student.id }.toSet()
            _uiState.update { current ->
                current.copy(
                    isProcessing = false,
                    items = if (result.isSuccess) {
                        current.items.map { item ->
                            if (item.student.id in processedIds) {
                                item.copy(selectedOutcome = null)
                            } else item
                        }
                    } else {
                        current.items
                    },
                    resultMessage = if (result.isSuccess) {
                        "Done! Updated ${result.getOrDefault(0)} students for ${state.selectedSchool.name}. Past session records have been saved."
                    } else {
                        result.exceptionOrNull()?.localizedMessage ?: "Couldn't finish session end. Please try again."
                    }
                )
            }
        }
    }

    fun clearResultMessage() {
        _uiState.update { it.copy(resultMessage = null) }
    }

    private fun maxMonthsFor(outcome: SessionEndOutcome?): Int = when (outcome) {
        SessionEndOutcome.PROMOTE_WITH_BREAK -> BillingUtils.MAX_SESSION_BILLABLE_MONTHS // 11
        else -> 12
    }

    private fun matchesSchool(student: StudentModel, school: SchoolModel): Boolean =
        if (student.schoolId.isNotBlank()) {
            student.schoolId == school.id
        } else {
            student.school.equals(school.name, ignoreCase = true)
        }

    private fun rebuildItems() {
        val currentState = _uiState.value
        val school = currentState.selectedSchool
        val existingById = currentState.items.associateBy { it.student.id }
        val counts = currentState.schools.associate { s ->
            s.id to allActiveStudents.count { matchesSchool(it, s) }
        }
        val filtered = allActiveStudents
            .filter { matchesSchool(it, school) }
            .map { student ->
                val existing = existingById[student.id]
                val preservedOutcome = existing?.selectedOutcome
                val cap = existing?.maxBillableMonths ?: maxMonthsFor(preservedOutcome)
                val dues = BillingUtils.calculateSessionDues(student, maxBillableMonths = cap)
                SessionEndStudentItem(
                    student = student,
                    dues = dues,
                    maxBillableMonths = cap,
                    selectedOutcome = preservedOutcome,
                    nextClass = existing?.nextClass ?: suggestNextClass(student.studentClass)
                )
            }
        val nextYear = currentState.nextSessionYear.trim()
        val alreadyEnded = filtered.count {
            nextYear.isNotBlank() && it.student.sessionYear.equals(nextYear, ignoreCase = true)
        }
        _uiState.update {
            it.copy(
                schoolActiveCounts = counts,
                alreadyEndedCount = alreadyEnded,
                items = filtered,
                isLoading = false
            )
        }
    }

    private fun suggestNextClass(currentClass: String): String {
        val trimmed = currentClass.trim()
        val exactRomanIdx = romanClasses.indexOfFirst { it.equals(trimmed, ignoreCase = true) }
        if (exactRomanIdx != -1) {
            return if (exactRomanIdx < romanClasses.lastIndex) romanClasses[exactRomanIdx + 1] else romanClasses.last()
        }
        val arabicMatch = Regex("""^(?:(?:class|grade|std\.?)\s+)?(\d{1,2})\b""", RegexOption.IGNORE_CASE).find(trimmed)
        if (arabicMatch != null) {
            val group = arabicMatch.groups[1] ?: return currentClass
            val num = group.value.toIntOrNull() ?: return currentClass
            if (num !in 1..12) return currentClass
            val nextNum = if (num < 12) num + 1 else 12
            return trimmed.replaceRange(group.range, nextNum.toString())
        }
        val romanMatch = Regex("""^(?:(?:class|grade|std\.?)\s+)?(XII|XI|IX|VIII|VII|VI|IV|V|III|II|I|X)(?:\s|$)""", RegexOption.IGNORE_CASE).find(trimmed)
        if (romanMatch != null) {
            val group = romanMatch.groups[1] ?: return currentClass
            val romanIdx = romanClasses.indexOfFirst { it.equals(group.value, ignoreCase = true) }
            if (romanIdx != -1) {
                val nextRoman = if (romanIdx < romanClasses.lastIndex) romanClasses[romanIdx + 1] else romanClasses.last()
                return trimmed.replaceRange(group.range, nextRoman)
            }
        }
        return currentClass
    }
}
