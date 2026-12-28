package com.soumit.technovision.ui.screens.calls

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.soumit.technovision.data.model.EnquiryModel
import com.soumit.technovision.data.repository.EnquiryRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class BulkImportUiState(
    val enquiries: List<EnquiryModel> = emptyList(),
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
    val successMessage: String? = null
) {
    val folderNames: List<String>
        get() = enquiries
            .filter { !it.isDeleted }
            .map { it.resolvedFolderName }
            .distinct()
            .sorted()
}

@HiltViewModel
class BulkImportViewModel @Inject constructor(
    private val enquiryRepository: EnquiryRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(BulkImportUiState())
    val uiState: StateFlow<BulkImportUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            enquiryRepository.getEnquiriesStream()
                .catch { e ->
                    _uiState.update { it.copy(errorMessage = e.localizedMessage ?: "Failed to load enquiries") }
                }
                .collect { list ->
                    _uiState.update { it.copy(enquiries = list) }
                }
        }
    }

    companion object {
        fun extractTokens(rawText: String): List<String> {
            val byDelimiter = rawText
                .split("\n", ",", ";", "\t", "|")
                .flatMap { segment ->
                    val trimmed = segment.trim()
                    if (trimmed.isEmpty()) emptyList()
                    else {
                        val onlyDigitsAndPlus = trimmed.filter { it.isDigit() }
                        // Keep spaced single numbers like "+91 98300 12345" intact,
                        // only split on spaces if multiple phone numbers appear on one line.
                        if (onlyDigitsAndPlus.length in 1..13) listOf(trimmed)
                        else trimmed.split(Regex("\\s+")).filter { it.isNotBlank() }
                    }
                }
            return byDelimiter.filter { it.isNotEmpty() }
        }
    }

    fun previewBulkNumbers(rawText: String): BulkImportPreview {
        val tokens = extractTokens(rawText)
        if (tokens.isEmpty()) return BulkImportPreview(0, 0, 0)

        val existingPhoneToFolder = _uiState.value.enquiries
            .filter { !it.isDeleted }
            .associate {
                it.phone.filter { ch -> ch.isDigit() }.takeLast(10) to it.resolvedFolderName
            }

        var valid = 0
        var duplicate = 0
        var invalid = 0
        val seenInBatch = mutableSetOf<String>()
        val duplicateFolders = mutableMapOf<String, Int>()

        for (token in tokens) {
            val digits = token.filter { it.isDigit() }
            if (digits.length < 10) {
                invalid++
            } else {
                val normalized = digits.takeLast(10)
                if (normalized.first() !in '6'..'9') {
                    invalid++
                } else {
                    val existingFolder = existingPhoneToFolder[normalized]
                    if (existingFolder != null) {
                        duplicate++
                        duplicateFolders[existingFolder] = (duplicateFolders[existingFolder] ?: 0) + 1
                    } else if (!seenInBatch.add(normalized)) {
                        duplicate++
                    } else {
                        valid++
                    }
                }
            }
        }
        return BulkImportPreview(valid, duplicate, invalid, duplicateFolders)
    }

    fun importBulkPhoneNumbers(
        rawText: String,
        leadSource: String,
        defaultFollowUpDate: String = "",
        folderName: String = ""
    ) {
        if (_uiState.value.isLoading) return
        val cleanFolder = folderName.trim()
        if (cleanFolder.isBlank()) {
            _uiState.update {
                it.copy(errorMessage = "Please enter a folder / school name before importing")
            }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }

            val tokens = extractTokens(rawText)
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

            val existingPhoneToFolder = _uiState.value.enquiries
                .filter { !it.isDeleted }
                .associate {
                    it.phone.filter { ch -> ch.isDigit() }.takeLast(10) to it.resolvedFolderName
                }

            val newNumbers = mutableListOf<String>()
            val duplicateByFolder = mutableMapOf<String, Int>()
            for (phone in candidateNumbers) {
                val existingFolder = existingPhoneToFolder[phone]
                if (existingFolder != null) {
                    duplicateByFolder[existingFolder] = (duplicateByFolder[existingFolder] ?: 0) + 1
                } else {
                    newNumbers.add(phone)
                }
            }
            val duplicateCount = duplicateByFolder.values.sum()
            val duplicateSummary = duplicateByFolder.entries
                .sortedByDescending { it.value }
                .joinToString(", ") { "${it.key}: ${it.value}" }

            if (newNumbers.isEmpty()) {
                val msg = if (duplicateSummary.isNotBlank()) {
                    "All numbers already exist ($duplicateSummary)"
                } else {
                    "All numbers are already saved in enquiries"
                }
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        errorMessage = msg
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
                    notes = "Imported from phone list",
                    folderName = cleanFolder
                )
            }

            val result = enquiryRepository.saveBulkEnquiries(newEnquiries)
            if (result.isSuccess) {
                val addedCount = result.getOrNull() ?: newEnquiries.size
                val msg = if (duplicateCount > 0) {
                    "$addedCount imported to \"$cleanFolder\" ($duplicateCount skipped — already in $duplicateSummary)"
                } else {
                    "$addedCount numbers imported to \"$cleanFolder\""
                }
                _uiState.update {
                    it.copy(
                        isLoading = false,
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

    fun clearMessages() {
        _uiState.update { it.copy(errorMessage = null, successMessage = null) }
    }
}
