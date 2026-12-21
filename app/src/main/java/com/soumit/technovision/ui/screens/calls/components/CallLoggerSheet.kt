package com.soumit.technovision.ui.screens.calls.components

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import android.content.res.Configuration
import androidx.compose.ui.tooling.preview.Preview
import com.soumit.technovision.data.model.CallLogModel
import com.soumit.technovision.data.model.EnquiryModel
import com.soumit.technovision.ui.theme.TechnoVisionTheme
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CallLoggerBottomSheet(
    targetLead: EnquiryModel?,
    allLeads: List<EnquiryModel>,
    onDismiss: () -> Unit,
    onSave: (
        lead: EnquiryModel?,
        callType: String,
        outcome: String,
        notes: String,
        status: String?,
        callbackDate: String?,
        updatedName: String?,
        updatedClass: String?
    ) -> Unit
) {
    var selectedLead by remember(targetLead?.id) { mutableStateOf(targetLead) }
    var callType by rememberSaveable { mutableStateOf("Outgoing") }
    var outcome by rememberSaveable { mutableStateOf("Answered") }
    var notes by rememberSaveable { mutableStateOf("") }
    var updatedStatus by rememberSaveable(targetLead?.id) { mutableStateOf(targetLead?.status) }
    var nextFollowUpDate by rememberSaveable(targetLead?.id) { mutableStateOf(targetLead?.nextFollowUpDate ?: "") }
    var showDatePicker by rememberSaveable { mutableStateOf(false) }
    var isLeadDropdownExpanded by rememberSaveable { mutableStateOf(false) }

    var studentName by rememberSaveable(selectedLead?.id) {
        mutableStateOf(if (selectedLead?.isNamePending == true) "" else selectedLead?.name ?: "")
    }
    var studentClass by rememberSaveable(selectedLead?.id) {
        mutableStateOf(selectedLead?.courseOrClass ?: "")
    }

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
                text = "Log Call",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )

            // Contact Selector
            Column {
                Text("Contact", style = MaterialTheme.typography.labelMedium)
                Spacer(modifier = Modifier.height(6.dp))

                ExposedDropdownMenuBox(
                    expanded = isLeadDropdownExpanded,
                    onExpandedChange = { isLeadDropdownExpanded = it }
                ) {
                    OutlinedTextField(
                        value = selectedLead?.let { "${it.displayName} (${it.phone})" } ?: "General Call",
                        onValueChange = {},
                        readOnly = true,
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = isLeadDropdownExpanded) },
                        modifier = Modifier
                            .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable, true)
                            .fillMaxWidth()
                    )

                    ExposedDropdownMenu(
                        expanded = isLeadDropdownExpanded,
                        onDismissRequest = { isLeadDropdownExpanded = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text("General Call") },
                            onClick = {
                                selectedLead = null
                                updatedStatus = null
                                nextFollowUpDate = ""
                                isLeadDropdownExpanded = false
                            }
                        )
                        allLeads.forEach { lead ->
                            DropdownMenuItem(
                                text = {
                                    Column {
                                        Text(lead.name, fontWeight = FontWeight.SemiBold)
                                        Text(
                                            "${lead.phone} · ${lead.courseOrClass.ifBlank { "General" }}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                },
                                onClick = {
                                    selectedLead = lead
                                    updatedStatus = lead.status
                                    nextFollowUpDate = lead.nextFollowUpDate
                                    isLeadDropdownExpanded = false
                                }
                            )
                        }
                    }
                }
            }

            if (selectedLead != null) {
                // In-Call Student Info Enrichment
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = studentName,
                        onValueChange = { studentName = it },
                        label = { Text("Student Name") },
                        placeholder = { Text("e.g. Rahul Sharma") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                    )

                    Column {
                        OutlinedTextField(
                            value = studentClass,
                            onValueChange = { studentClass = it },
                            label = { Text("Class") },
                            placeholder = { Text("e.g. Class 10") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            EnquiryModel.SCHOOL_CLASSES.forEach { cls ->
                                SuggestionChip(
                                    onClick = { studentClass = cls },
                                    label = { Text(cls) },
                                    colors = if (studentClass.startsWith(cls)) SuggestionChipDefaults.suggestionChipColors(containerColor = MaterialTheme.colorScheme.primaryContainer) else SuggestionChipDefaults.suggestionChipColors()
                                )
                            }
                        }
                    }
                }
            }

            // Call Type Selection
            Column {
                Text("Call Type", style = MaterialTheme.typography.labelMedium)
                Spacer(modifier = Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CallLogModel.CALL_TYPES.forEach { ct ->
                        FilterChip(
                            selected = callType == ct,
                            onClick = { callType = ct },
                            label = { Text(ct) }
                        )
                    }
                }
            }

            // Outcome Selection
            Column {
                Text("Call Outcome", style = MaterialTheme.typography.labelMedium)
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    CallLogModel.OUTCOMES.forEach { oc ->
                        FilterChip(
                            selected = outcome == oc,
                            onClick = { outcome = oc },
                            label = { Text(oc) }
                        )
                    }
                }
            }

            // Optional Status Update
            if (selectedLead != null) {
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
                                selected = updatedStatus == st,
                                onClick = { updatedStatus = st },
                                label = { Text(st) }
                            )
                        }
                    }
                }

                // Next Follow-up Date with Quick Chips
                Column {
                    Text("Next Follow-up", style = MaterialTheme.typography.labelMedium)
                    Spacer(modifier = Modifier.height(6.dp))

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        val tomorrow = LocalDate.now().plusDays(1).toString()
                        val in3Days = LocalDate.now().plusDays(3).toString()
                        val nextWeek = LocalDate.now().plusWeeks(1).toString()

                        SuggestionChip(
                            onClick = { nextFollowUpDate = tomorrow },
                            label = { Text("Tomorrow") },
                            colors = if (nextFollowUpDate == tomorrow) SuggestionChipDefaults.suggestionChipColors(containerColor = MaterialTheme.colorScheme.primaryContainer) else SuggestionChipDefaults.suggestionChipColors()
                        )
                        SuggestionChip(
                            onClick = { nextFollowUpDate = in3Days },
                            label = { Text("In 3 Days") },
                            colors = if (nextFollowUpDate == in3Days) SuggestionChipDefaults.suggestionChipColors(containerColor = MaterialTheme.colorScheme.primaryContainer) else SuggestionChipDefaults.suggestionChipColors()
                        )
                        SuggestionChip(
                            onClick = { nextFollowUpDate = nextWeek },
                            label = { Text("Next Week") },
                            colors = if (nextFollowUpDate == nextWeek) SuggestionChipDefaults.suggestionChipColors(containerColor = MaterialTheme.colorScheme.primaryContainer) else SuggestionChipDefaults.suggestionChipColors()
                        )
                        SuggestionChip(
                            onClick = { nextFollowUpDate = "" },
                            label = { Text("No Follow-up") }
                        )
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    OutlinedTextField(
                        value = nextFollowUpDate,
                        onValueChange = { nextFollowUpDate = it },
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
            }

            // Call Notes
            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it },
                label = { Text("Remarks") },
                placeholder = { Text("Notes on call, callback request, queries...") },
                minLines = 3,
                modifier = Modifier
                    .fillMaxWidth()
            )

            // Submit Button
            Button(
                onClick = {
                    onSave(selectedLead, callType, outcome, notes, updatedStatus, nextFollowUpDate, studentName, studentClass)
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
            ) {
                Text("Save Call")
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
                            nextFollowUpDate = pickedDate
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

// -------------------------------------------------------------
// Previews
// -------------------------------------------------------------

@Preview(name = "Call Logger Sheet - Light", showBackground = true)
@Composable
fun CallLoggerBottomSheetPreviewLight() {
    val sampleLead = EnquiryModel(
        id = "1",
        name = "Rahul Sharma",
        phone = "9876543210",
        courseOrClass = "Class 9 ICSE",
        status = "New"
    )
    TechnoVisionTheme(darkTheme = false) {
        CallLoggerBottomSheet(
            targetLead = sampleLead,
            allLeads = listOf(
                sampleLead,
                EnquiryModel(
                    id = "2",
                    name = "Ananya Das",
                    phone = "9830012345",
                    courseOrClass = "Class 10 CBSE",
                    status = "Follow-up"
                )
            ),
            onDismiss = {},
            onSave = { _, _, _, _, _, _, _, _ -> }
        )
    }
}

@Preview(name = "Call Logger Sheet - Dark", showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
fun CallLoggerBottomSheetPreviewDark() {
    TechnoVisionTheme(darkTheme = true) {
        CallLoggerBottomSheet(
            targetLead = null,
            allLeads = listOf(
                EnquiryModel(
                    id = "1",
                    name = "Rahul Sharma",
                    phone = "9876543210",
                    courseOrClass = "Class 9 ICSE",
                    status = "New"
                )
            ),
            onDismiss = {},
            onSave = { _, _, _, _, _, _, _, _ -> }
        )
    }
}
