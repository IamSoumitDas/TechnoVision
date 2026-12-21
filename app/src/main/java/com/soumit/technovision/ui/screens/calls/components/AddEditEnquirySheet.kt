package com.soumit.technovision.ui.screens.calls.components

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.soumit.technovision.data.model.EnquiryModel
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddEditEnquiryBottomSheet(
    editingEnquiry: EnquiryModel?,
    duplicateWarning: String?,
    existingFolders: List<String> = emptyList(),
    defaultFolder: String = EnquiryModel.DEFAULT_FOLDER_NAME,
    onPhoneChange: (String) -> Unit,
    onDismiss: () -> Unit,
    onSave: (
        name: String,
        phone: String,
        course: String,
        status: String,
        source: String,
        date: String,
        notes: String,
        folderName: String
    ) -> Unit
) {
    var name by rememberSaveable(editingEnquiry?.id) { mutableStateOf(editingEnquiry?.name ?: "") }
    var phone by rememberSaveable(editingEnquiry?.id) { mutableStateOf(editingEnquiry?.phone ?: "") }
    var course by rememberSaveable(editingEnquiry?.id) { mutableStateOf(editingEnquiry?.courseOrClass ?: "") }
    var status by rememberSaveable(editingEnquiry?.id) { mutableStateOf(editingEnquiry?.status ?: "New") }
    var source by rememberSaveable(editingEnquiry?.id) { mutableStateOf(editingEnquiry?.leadSource ?: "Walk-in") }
    var followUpDate by rememberSaveable(editingEnquiry?.id) { mutableStateOf(editingEnquiry?.nextFollowUpDate ?: "") }
    var notes by rememberSaveable(editingEnquiry?.id) { mutableStateOf(editingEnquiry?.notes ?: "") }
    var folderName by rememberSaveable(editingEnquiry?.id, defaultFolder) {
        mutableStateOf(
            editingEnquiry?.resolvedFolderName
                ?: defaultFolder.trim().ifBlank { EnquiryModel.DEFAULT_FOLDER_NAME }
        )
    }
    var showDatePicker by rememberSaveable { mutableStateOf(false) }

    val datePickerState = rememberDatePickerState(
        initialSelectedDateMillis = System.currentTimeMillis()
    )

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 32.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = if (editingEnquiry == null) "New Enquiry" else "Edit Enquiry",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )

            // Name
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("Student Name") },
                placeholder = { Text("Optional if unknown") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
            )

            // Phone
            Column {
                OutlinedTextField(
                    value = phone,
                    onValueChange = { input ->
                        val sanitized = input.filter { it.isDigit() || it == '+' }
                        phone = sanitized
                        onPhoneChange(sanitized)
                    },
                    label = { Text("Mobile Number *") },
                    placeholder = { Text("10-digit number") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                )
                if (duplicateWarning != null) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = duplicateWarning,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }

            // Target Class
            Column {
                OutlinedTextField(
                    value = course,
                    onValueChange = { course = it },
                    label = { Text("Class") },
                    placeholder = { Text("e.g. Class 10") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    EnquiryModel.SCHOOL_CLASSES.forEach { cls ->
                        SuggestionChip(
                            onClick = { course = cls },
                            label = { Text(cls) },
                            colors = if (course.startsWith(cls)) SuggestionChipDefaults.suggestionChipColors(containerColor = MaterialTheme.colorScheme.primaryContainer) else SuggestionChipDefaults.suggestionChipColors()
                        )
                    }
                }
            }

            // Source
            Column {
                Text("Source", style = MaterialTheme.typography.labelMedium)
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    EnquiryModel.SOURCE_OPTIONS.forEach { src ->
                        FilterChip(
                            selected = source == src,
                            onClick = { source = src },
                            label = { Text(src) }
                        )
                    }
                }
            }

            // Status
            Column {
                Text("Status", style = MaterialTheme.typography.labelMedium)
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    EnquiryModel.STATUS_OPTIONS.forEach { st ->
                        FilterChip(
                            selected = status == st,
                            onClick = { status = st },
                            label = { Text(st) }
                        )
                    }
                }
            }

            // Next Follow-up Date with Quick Date Chips
            Column {
                Text("Next Follow-up", style = MaterialTheme.typography.labelMedium)
                Spacer(modifier = Modifier.height(6.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    val today = LocalDate.now().toString()
                    val tomorrow = LocalDate.now().plusDays(1).toString()
                    val in3Days = LocalDate.now().plusDays(3).toString()
                    val nextWeek = LocalDate.now().plusWeeks(1).toString()

                    SuggestionChip(
                        onClick = { followUpDate = today },
                        label = { Text("Today") },
                        colors = if (followUpDate == today) SuggestionChipDefaults.suggestionChipColors(containerColor = MaterialTheme.colorScheme.primaryContainer) else SuggestionChipDefaults.suggestionChipColors()
                    )
                    SuggestionChip(
                        onClick = { followUpDate = tomorrow },
                        label = { Text("Tomorrow") },
                        colors = if (followUpDate == tomorrow) SuggestionChipDefaults.suggestionChipColors(containerColor = MaterialTheme.colorScheme.primaryContainer) else SuggestionChipDefaults.suggestionChipColors()
                    )
                    SuggestionChip(
                        onClick = { followUpDate = in3Days },
                        label = { Text("In 3 Days") },
                        colors = if (followUpDate == in3Days) SuggestionChipDefaults.suggestionChipColors(containerColor = MaterialTheme.colorScheme.primaryContainer) else SuggestionChipDefaults.suggestionChipColors()
                    )
                    SuggestionChip(
                        onClick = { followUpDate = nextWeek },
                        label = { Text("Next Week") },
                        colors = if (followUpDate == nextWeek) SuggestionChipDefaults.suggestionChipColors(containerColor = MaterialTheme.colorScheme.primaryContainer) else SuggestionChipDefaults.suggestionChipColors()
                    )
                    SuggestionChip(
                        onClick = { followUpDate = "" },
                        label = { Text("Clear") }
                    )
                }

                Spacer(modifier = Modifier.height(6.dp))

                OutlinedTextField(
                    value = followUpDate,
                    onValueChange = { followUpDate = it },
                    label = { Text("Follow-up Date (YYYY-MM-DD)") },
                    placeholder = { Text("e.g. ${LocalDate.now().plusDays(2)}") },
                    trailingIcon = {
                        IconButton(onClick = { showDatePicker = true }) {
                            Icon(Icons.Default.CalendarMonth, contentDescription = "Pick Date")
                        }
                    },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                )
            }

            // Folder / School Name (Required)
            Column {
                OutlinedTextField(
                    value = folderName,
                    onValueChange = { folderName = it },
                    label = { Text("Folder / School Name *") },
                    placeholder = { Text("e.g. St. Xavier's High School") },
                    leadingIcon = {
                        Icon(Icons.Default.Folder, contentDescription = null)
                    },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                )
                if (existingFolders.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        existingFolders.forEach { existing ->
                            FilterChip(
                                selected = folderName.trim().equals(existing, ignoreCase = true),
                                onClick = { folderName = existing },
                                label = { Text(existing) }
                            )
                        }
                    }
                }
            }

            // Notes
            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it },
                label = { Text("Remarks") },
                placeholder = { Text("Any details, timings, or remarks...") },
                minLines = 3,
                modifier = Modifier
                    .fillMaxWidth()
            )

            // Save Button
            Button(
                onClick = {
                    onSave(
                        name,
                        phone,
                        course,
                        status,
                        source,
                        followUpDate,
                        notes,
                        folderName.trim().ifBlank { EnquiryModel.DEFAULT_FOLDER_NAME }
                    )
                },
                enabled = phone.filter { it.isDigit() }.length >= 10 && folderName.isNotBlank(),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
            ) {
                Text(if (editingEnquiry == null) "Save Enquiry" else "Update Enquiry")
            }
        }
    }

    if (showDatePicker) {
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        datePickerState.selectedDateMillis?.let { millis ->
                            val pickedDate = Instant.ofEpochMilli(millis)
                                .atZone(ZoneId.of("UTC"))
                                .toLocalDate()
                                .toString()
                            followUpDate = pickedDate
                        }
                        showDatePicker = false
                    }
                ) {
                    Text("OK")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) {
                    Text("Cancel")
                }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }
}
