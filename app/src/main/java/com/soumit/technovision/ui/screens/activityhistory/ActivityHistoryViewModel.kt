package com.soumit.technovision.ui.screens.activityhistory

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.soumit.technovision.data.model.LogModel
import com.soumit.technovision.data.repository.AuditLogRepository
import com.soumit.technovision.data.repository.StaffRepository
import com.soumit.technovision.data.repository.StudentRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ActivityHistoryUiState(
    val logs: List<LogModel> = emptyList(),
    val userMap: Map<String, String> = emptyMap(),
    val isLoading: Boolean = true,
    val showAllHistory: Boolean = true,
    val selectedCustomDate: String? = null,
    val selectedTimeSlot: String = "All Slots",
    val selectedCategory: String = "All",
    val errorMessage: String? = null
)

@dagger.hilt.android.lifecycle.HiltViewModel
class ActivityHistoryViewModel @javax.inject.Inject constructor(
    private val auditLogRepository: AuditLogRepository,
    private val staffRepository: StaffRepository,
    private val studentRepository: StudentRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(ActivityHistoryUiState())
    val uiState: StateFlow<ActivityHistoryUiState> = _uiState.asStateFlow()

    private var observeJob: kotlinx.coroutines.Job? = null

    init {
        observeLogs()
    }

    private fun observeLogs() {
        observeJob?.cancel()
        observeJob = viewModelScope.launch {
            combine(
                auditLogRepository.getLogsStream(),
                staffRepository.getUsersMapStream(),
                studentRepository.getStudentsStream()
            ) { logs, users, students ->
                val studentMap = students.associate { it.id to it.fullName }
                val resolvedLogs = logs.map { log ->
                    val trimmedBy = log.performedBy.trim()
                    val actor = users[log.performedBy]
                        ?: users[trimmedBy]
                        ?: users[trimmedBy.lowercase()]
                        ?: trimmedBy.ifBlank { "System" }
                    val targetName = if (log.targetId.isNotBlank()) {
                        studentMap[log.targetId]
                            ?: users[log.targetId]
                            ?: users[log.targetId.lowercase()]
                    } else null
                    val sentence = buildActivitySentence(log, actor, targetName)
                    log.copy(details = sentence)
                }
                Pair(resolvedLogs, users)
            }.catch { e ->
                _uiState.update { it.copy(isLoading = false, errorMessage = "Error: ${e.localizedMessage}") }
            }.collect { (logs, users) ->
                _uiState.update {
                    it.copy(
                        logs = logs,
                        userMap = users,
                        isLoading = false,
                        errorMessage = null
                    )
                }
            }
        }
    }

    fun retry() {
        _uiState.update { it.copy(isLoading = true, errorMessage = null) }
        observeLogs()
    }

    fun setShowAllHistory(showAll: Boolean) {
        _uiState.update {
            it.copy(
                showAllHistory = showAll,
                selectedCustomDate = if (showAll) null else it.selectedCustomDate
            )
        }
    }

    fun setSelectedCustomDate(date: String?) {
        _uiState.update {
            it.copy(
                selectedCustomDate = date,
                showAllHistory = if (date != null) false else true
            )
        }
    }

    fun setSelectedTimeSlot(slot: String) {
        _uiState.update { it.copy(selectedTimeSlot = slot) }
    }

    fun setSelectedCategory(category: String) {
        _uiState.update { it.copy(selectedCategory = category) }
    }

    fun clearErrorMessage() {
        _uiState.update { it.copy(errorMessage = null) }
    }

    private fun buildActivitySentence(
        log: LogModel,
        actor: String,
        targetName: String?
    ): String {
        val m = log.meta
        val amt = m["amt"]?.toString()?.let { "₹$it" }
        val slot = m["slot"]?.toString()
        val present = m["p"]?.toString()
        val absent = m["a"]?.toString()
        val count = m["n"]?.toString()
        val role = m["role"]?.toString()
        val who = targetName?.takeIf { it.isNotBlank() }

        return when (log.action) {
            "Payment Recorded" -> {
                val amtPart = amt?.let { "a $it payment" } ?: "a payment"
                val forPart = who?.let { " for $it" } ?: ""
                "$actor recorded $amtPart$forPart"
            }
            "Payment Deleted" -> {
                val amtPart = amt?.let { "a $it payment" } ?: "a payment"
                val forPart = who?.let { " for $it" } ?: ""
                "$actor deleted $amtPart$forPart"
            }
            "Batch Attendance Saved" -> {
                val slotPart = slot?.let { " for $it" } ?: ""
                val countsPart = if (present != null || absent != null) {
                    " (${present ?: "0"} present, ${absent ?: "0"} absent)"
                } else ""
                "$actor saved attendance$slotPart$countsPart"
            }
            "Faculty Attendance Requested" -> {
                val slotPart = slot?.let { " for $it" } ?: ""
                "$actor requested attendance$slotPart"
            }
            "Attendance Verified" -> {
                val slotPart = slot?.let { " ($it)" } ?: ""
                "$actor verified attendance$slotPart"
            }
            "Attendance Rejected" -> {
                val slotPart = slot?.let { " ($it)" } ?: ""
                "$actor rejected attendance$slotPart"
            }
            "Student Enrolled" -> "$actor enrolled ${who ?: "a student"}"
            "Student Updated" -> "$actor updated ${who ?: "a student"}"
            "Student Deleted" -> "$actor deleted ${who ?: "a student"}"
            "Session End Completed" -> {
                val countPart = count?.let { " ($it students)" } ?: ""
                "$actor completed session end$countPart"
            }
            "Staff Added" -> {
                val rolePart = role?.let { " as $it" } ?: ""
                "$actor added ${who ?: "a staff member"}$rolePart"
            }
            "Staff Updated" -> {
                val rolePart = role?.let { " ($it)" } ?: ""
                "$actor updated ${who ?: "a staff member"}$rolePart"
            }
            "Staff Deleted" -> "$actor terminated ${who ?: "a staff member"}"
            "Enquiry Created" -> "$actor created an enquiry"
            "Enquiry Updated" -> "$actor updated an enquiry"
            "Enquiry Deleted" -> "$actor deleted an enquiry"
            "Enquiry Converted" -> "$actor converted an enquiry to a student"
            "Enquiries Bulk Deleted" -> "$actor deleted ${count ?: "multiple"} enquiries"
            "Enquiries Imported" -> "$actor imported ${count ?: "multiple"} enquiries"
            "Call Logged" -> "$actor logged a call"
            "Call Logs Bulk Deleted" -> "$actor deleted ${count ?: "multiple"} call logs"
            else -> log.details.ifBlank { "$actor performed ${log.action}" }
        }
    }
}
