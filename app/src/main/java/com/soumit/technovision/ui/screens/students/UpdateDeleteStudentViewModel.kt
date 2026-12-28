package com.soumit.technovision.ui.screens.students

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import com.soumit.technovision.data.model.SessionCycle
import com.soumit.technovision.data.model.StudentModel
import com.soumit.technovision.data.repository.AuditLogRepository
import com.soumit.technovision.data.repository.SchoolRepository
import com.soumit.technovision.data.repository.StudentRepository
import com.soumit.technovision.navigation.Screen
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class UpdateDeleteStudentUiState(
    val studentId: String = "",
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
    val email: String = "",
    val batchTimeSlot: String = "",
    val daySchedules: Map<String, String> = mapOf(
        "Sunday" to "Off",
        "Monday" to "Off",
        "Tuesday" to "Off",
        "Wednesday" to "Off",
        "Thursday" to "Off",
        "Friday" to "Off",
        "Saturday" to "Off"
    ),
    val isLoading: Boolean = true,
    val isUpdating: Boolean = false,
    val isDeleting: Boolean = false,
    val totalPaid: Long = 0L,
    val errorMessage: String? = null,
    val userMessage: String? = null,
    val isOnline: Boolean = true
) {
    val activeDaysCount: Int
        get() = daySchedules.values.count { it != "Off" }
}

@HiltViewModel
class UpdateDeleteStudentViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val studentRepository: StudentRepository,
    private val auditLogRepository: AuditLogRepository,
    private val networkMonitor: com.soumit.technovision.util.NetworkMonitor? = null,
    private val schoolRepository: SchoolRepository? = null
) : ViewModel() {

    private val studentId: String = savedStateHandle.get<String>("studentId")
        ?: runCatching { savedStateHandle.toRoute<Screen.UpdateDeleteStudent>().studentId }.getOrDefault("")
    private var loadedStudent: StudentModel? = null

    private val _uiState = MutableStateFlow(UpdateDeleteStudentUiState(studentId = studentId))
    val uiState: StateFlow<UpdateDeleteStudentUiState> = _uiState.asStateFlow()

    init {
        observeSchools()
        loadStudent()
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

    private fun loadStudent() {
        if (studentId.isBlank()) {
            _uiState.update { it.copy(isLoading = false) }
            return
        }

        viewModelScope.launch {
            val result = studentRepository.getStudent(studentId)
            result.fold(
                onSuccess = { student ->
                    loadedStudent = student
                    val defaultSchedules = mapOf(
                        "Sunday" to "Off", "Monday" to "Off", "Tuesday" to "Off",
                        "Wednesday" to "Off", "Thursday" to "Off", "Friday" to "Off", "Saturday" to "Off"
                    ).toMutableMap()
                    defaultSchedules.putAll(student.weeklySchedule)

                    _uiState.update {
                        it.copy(
                            fullName = student.fullName,
                            selectedClass = student.studentClass,
                            selectedSchool = student.school,
                            selectedGender = student.gender,
                            dob = student.dob,
                            admissionDate = student.admissionDate,
                            fatherName = student.fatherName,
                            motherName = student.motherName,
                            monthlyInstallment = student.monthlyInstallment.toString(),
                            phone = student.phone,
                            altPhone = student.altPhone,
                            email = student.email,
                            batchTimeSlot = student.batchTimeSlot,
                            daySchedules = defaultSchedules,
                            totalPaid = student.totalPaid,
                            isLoading = false
                        )
                    }
                },
                onFailure = { error ->
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            errorMessage = "Failed to load student: ${error.localizedMessage}"
                        )
                    }
                }
            )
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

    fun clearMessages() = _uiState.update { it.copy(errorMessage = null, userMessage = null) }

    fun updateStudent(onSuccess: () -> Unit) {
        val s = _uiState.value
        if (s.isLoading || s.isUpdating || s.isDeleting || studentId.isBlank()) return
        if (!s.isOnline) {
            _uiState.update { it.copy(errorMessage = "Connect to the internet to update student records") }
            return
        }

        if (s.fullName.isBlank()) {
            _uiState.update { it.copy(errorMessage = "Enter student's full name") }
            return
        }

        val installmentVal = s.monthlyInstallment.trim().toLongOrNull()
        if (installmentVal == null || installmentVal <= 0L) {
            _uiState.update { it.copy(errorMessage = "Enter a valid monthly payment") }
            return
        }

        val cleanPhone = s.phone.replace(Regex("\\s+"), "")
        val trimmedSchool = s.selectedSchool.trim()
        val resolvedSchool = schoolRepository?.allSchoolsFlow?.value
            ?.firstOrNull { it.name.equals(trimmedSchool, ignoreCase = true) }
            ?: com.soumit.technovision.data.model.resolveSchoolByName(trimmedSchool)
        val isSameSchoolName = trimmedSchool.equals(loadedStudent?.school?.trim(), ignoreCase = true)
        val resolvedSchoolId = resolvedSchool?.id
            ?: if (isSameSchoolName) loadedStudent?.schoolId.orEmpty() else ""
        if (trimmedSchool.isNotBlank() && !isSameSchoolName && resolvedSchoolId.isBlank()) {
            _uiState.update { it.copy(errorMessage = "Please select a valid school") }
            return
        }
        val studentModel = (loadedStudent ?: StudentModel(id = studentId)).copy(
            id = studentId,
            fullName = s.fullName.trim(),
            studentClass = s.selectedClass.trim(),
            schoolId = resolvedSchoolId,
            school = trimmedSchool,
            sessionCycle = resolvedSchool?.sessionCycle
                ?: if (isSameSchoolName) loadedStudent?.sessionCycle ?: SessionCycle.APR_MAR.name else SessionCycle.APR_MAR.name,
            dob = s.dob.trim(),
            gender = s.selectedGender.trim(),
            admissionDate = s.admissionDate.trim(),
            fatherName = s.fatherName.trim(),
            motherName = s.motherName.trim(),
            monthlyInstallment = installmentVal,
            weeklySchedule = s.daySchedules,
            phone = cleanPhone,
            altPhone = s.altPhone.trim(),
            email = s.email.trim(),
            batchTimeSlot = s.batchTimeSlot.trim(),
            totalPaid = s.totalPaid
        )

        _uiState.update { it.copy(isUpdating = true, errorMessage = null) }

        viewModelScope.launch {
            val result = studentRepository.updateStudent(studentModel)
            result.fold(
                onSuccess = {
                    _uiState.update { it.copy(isUpdating = false, userMessage = "Profile updated") }
                    auditLogRepository.log(
                        action = com.soumit.technovision.data.model.AuditAction.STU_EDIT,
                        targetId = studentId
                    )
                    onSuccess()
                },
                onFailure = { error ->
                    _uiState.update {
                        it.copy(isUpdating = false, errorMessage = "Couldn't update profile: ${error.localizedMessage}")
                    }
                }
            )
        }
    }

    fun deleteStudent(onSuccess: () -> Unit) {
        val s = _uiState.value
        if (s.isLoading || s.isUpdating || s.isDeleting || studentId.isBlank()) return
        if (!s.isOnline) {
            _uiState.update { it.copy(errorMessage = "Connect to the internet to delete student records") }
            return
        }
        _uiState.update { it.copy(isDeleting = true, errorMessage = null) }

        viewModelScope.launch {
            val result = studentRepository.deleteStudent(studentId, s.fullName)
            result.fold(
                onSuccess = {
                    _uiState.update { it.copy(isDeleting = false, userMessage = "Student removed") }
                    auditLogRepository.log(
                        action = com.soumit.technovision.data.model.AuditAction.STU_DEL,
                        targetId = studentId
                    )
                    onSuccess()
                },
                onFailure = { error ->
                    _uiState.update {
                        it.copy(isDeleting = false, errorMessage = "Couldn't delete student: ${error.localizedMessage}")
                    }
                }
            )
        }
    }
}
