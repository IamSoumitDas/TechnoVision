package com.soumit.technovision.ui.screens.students

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.soumit.technovision.data.model.SessionCycle
import com.soumit.technovision.data.model.StudentModel
import com.soumit.technovision.data.repository.AuditLogRepository
import com.soumit.technovision.data.repository.SchoolRepository
import com.soumit.technovision.data.repository.StudentRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class AddStudentUiState(
    val fullName: String = "",
    val selectedClass: String = "",
    val selectedSchool: String = "",
    val availableSchools: List<String> = emptyList(),
    val selectedGender: String = "",
    val dob: String = "",
    val admissionDate: String = "",
    val fatherName: String = "",
    val motherName: String = "",
    val monthlyInstallment: String = "500",
    val phone: String = "",
    val altPhone: String = "",
    val daySchedules: Map<String, String> = mapOf(
        "Sunday" to "Off",
        "Monday" to "Off",
        "Tuesday" to "Off",
        "Wednesday" to "Off",
        "Thursday" to "Off",
        "Friday" to "Off",
        "Saturday" to "Off"
    ),
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
    val attemptedSubmit: Boolean = false,
    val enrolledStudentId: String? = null,
    val isOnline: Boolean = true,
    val linkedEnquiryId: String? = null
) {
    val activeBatchDaysCount: Int
        get() = daySchedules.values.count { it != "Off" }
}

@HiltViewModel
class AddStudentViewModel @Inject constructor(
    private val studentRepository: StudentRepository,
    private val auditLogRepository: AuditLogRepository,
    private val networkMonitor: com.soumit.technovision.util.NetworkMonitor? = null,
    private val enquiryRepository: com.soumit.technovision.data.repository.EnquiryRepository? = null,
    private val schoolRepository: SchoolRepository? = null
) : ViewModel() {

    private val _uiState = MutableStateFlow(AddStudentUiState())
    val uiState: StateFlow<AddStudentUiState> = _uiState.asStateFlow()

    init {
        observeSchools()
        observeNetwork()
    }

    private fun observeSchools() {
        val repo = schoolRepository ?: return
        viewModelScope.launch {
            repo.schoolsFlow.collect { schools ->
                _uiState.update { it.copy(availableSchools = schools.map { s -> s.name }) }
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

    fun onFullNameChanged(value: String) = _uiState.update { it.copy(fullName = value, errorMessage = null) }
    fun onClassChanged(value: String) = _uiState.update { it.copy(selectedClass = value, errorMessage = null) }
    fun onSchoolChanged(value: String) = _uiState.update { it.copy(selectedSchool = value, errorMessage = null) }
    fun onGenderChanged(value: String) = _uiState.update { it.copy(selectedGender = value, errorMessage = null) }
    fun onDobChanged(value: String) = _uiState.update { it.copy(dob = value, errorMessage = null) }
    fun onAdmissionDateChanged(value: String) = _uiState.update { it.copy(admissionDate = value, errorMessage = null) }
    fun onFatherNameChanged(value: String) = _uiState.update { it.copy(fatherName = value, errorMessage = null) }
    fun onMotherNameChanged(value: String) = _uiState.update { it.copy(motherName = value, errorMessage = null) }
    fun onMonthlyInstallmentChanged(value: String) = _uiState.update { it.copy(monthlyInstallment = value, errorMessage = null) }
    fun onPhoneChanged(value: String) = _uiState.update { it.copy(phone = value, errorMessage = null) }
    fun onAltPhoneChanged(value: String) = _uiState.update { it.copy(altPhone = value, errorMessage = null) }

    fun onDayScheduleChanged(day: String, slot: String) {
        _uiState.update { state ->
            val updated = state.daySchedules.toMutableMap()
            updated[day] = slot
            state.copy(daySchedules = updated, errorMessage = null)
        }
    }

    fun clearErrorMessage() = _uiState.update { it.copy(errorMessage = null) }

    fun prefill(
        name: String,
        phone: String,
        course: String,
        enquiryId: String? = null,
        initialSchool: String = ""
    ) {
        val romanClasses = mapOf(
            "1" to "I", "2" to "II", "3" to "III", "4" to "IV",
            "5" to "V", "6" to "VI", "7" to "VII", "8" to "VIII",
            "9" to "IX", "10" to "X", "11" to "XI", "12" to "XII"
        )
        val trimmedCourse = course.trim()
        val mappedClass = Regex("^class\\s+(\\d{1,2})\\b.*", RegexOption.IGNORE_CASE)
            .find(trimmedCourse)
            ?.groupValues?.getOrNull(1)
            ?.let { romanClasses[it] }
            ?: romanClasses[trimmedCourse]
            ?: trimmedCourse

        val trimmedSchool = initialSchool.trim()
        val matchedSchool = if (trimmedSchool.isNotBlank() && !trimmedSchool.equals("Uncategorized", ignoreCase = true)) {
            _uiState.value.availableSchools.firstOrNull { it.equals(trimmedSchool, ignoreCase = true) }
                ?: com.soumit.technovision.data.model.resolveSchoolByName(trimmedSchool)?.name
                ?: ""
        } else ""

        _uiState.update {
            it.copy(
                fullName = if (it.fullName.isBlank()) name else it.fullName,
                phone = if (it.phone.isBlank()) phone else it.phone,
                selectedClass = if (it.selectedClass.isBlank()) mappedClass else it.selectedClass,
                selectedSchool = if (it.selectedSchool.isBlank() && matchedSchool.isNotBlank()) matchedSchool else it.selectedSchool,
                linkedEnquiryId = enquiryId ?: it.linkedEnquiryId
            )
        }
    }

    fun enrollStudent(onSuccess: (String) -> Unit) {
        val s = _uiState.value
        if (s.isLoading) return
        if (!s.isOnline) {
            _uiState.update { it.copy(errorMessage = "Connect to the internet to enroll students") }
            return
        }
        _uiState.update { it.copy(attemptedSubmit = true) }

        if (s.fullName.isBlank() || s.selectedClass.isBlank() || s.selectedSchool.isBlank() ||
            s.selectedGender.isBlank() || s.dob.isBlank() || s.admissionDate.isBlank() ||
            s.fatherName.isBlank() || s.motherName.isBlank() || s.monthlyInstallment.isBlank() || s.phone.isBlank()
        ) {
            _uiState.update { it.copy(errorMessage = "Fill in all required fields") }
            return
        }

        if (s.activeBatchDaysCount < 2) {
            _uiState.update { it.copy(errorMessage = "Assign at least 2 class days") }
            return
        }

        val installmentValue = s.monthlyInstallment.trim().toLongOrNull()
        if (installmentValue == null || installmentValue <= 0L) {
            _uiState.update { it.copy(errorMessage = "Enter a valid monthly payment") }
            return
        }

        val cleanPhone = s.phone.replace(Regex("\\s+"), "")
        val resolvedSchool = schoolRepository?.allSchoolsFlow?.value
            ?.firstOrNull { it.name.equals(s.selectedSchool.trim(), ignoreCase = true) }
            ?: com.soumit.technovision.data.model.resolveSchoolByName(s.selectedSchool.trim())
        val studentModel = StudentModel(
            fullName = s.fullName.trim(),
            studentClass = s.selectedClass.trim(),
            schoolId = resolvedSchool?.id ?: "",
            school = s.selectedSchool.trim(),
            sessionCycle = resolvedSchool?.sessionCycle ?: SessionCycle.APR_MAR.name,
            dob = s.dob.trim(),
            gender = s.selectedGender.trim(),
            admissionDate = s.admissionDate.trim(),
            fatherName = s.fatherName.trim(),
            motherName = s.motherName.trim(),
            monthlyInstallment = installmentValue,
            phone = cleanPhone,
            altPhone = s.altPhone.trim(),
            weeklySchedule = s.daySchedules
        )

        _uiState.update { it.copy(isLoading = true, errorMessage = null) }

        viewModelScope.launch {
            val result = studentRepository.enrollStudent(studentModel)
            result.fold(
                onSuccess = { newId ->
                    _uiState.update { it.copy(isLoading = false, enrolledStudentId = newId) }
                    auditLogRepository.log(
                        action = com.soumit.technovision.data.model.AuditAction.STU_ADD,
                        targetId = newId
                    )
                    // Auto-link and mark enquiry as Admitted if linked
                    val enquiryId = s.linkedEnquiryId
                    if (enquiryId != null && enquiryRepository != null) {
                        try {
                            enquiryRepository.markEnquiryAdmitted(enquiryId, newId)
                        } catch (e: kotlinx.coroutines.CancellationException) {
                            throw e
                        } catch (e: Exception) {
                            android.util.Log.w("AddStudentVM", "Failed to auto-mark enquiry $enquiryId", e)
                        }
                    }
                    onSuccess(newId)
                },
                onFailure = { error ->
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            errorMessage = "Error enrolling student: ${error.localizedMessage}"
                        )
                    }
                }
            )
        }
    }
}
