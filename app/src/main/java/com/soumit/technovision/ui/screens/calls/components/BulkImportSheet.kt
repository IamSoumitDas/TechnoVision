package com.soumit.technovision.ui.screens.calls.components

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.soumit.technovision.data.model.EnquiryModel
import com.soumit.technovision.ui.common.tvFocusHighlight
import com.soumit.technovision.ui.common.tvTextFieldKeyHandling
import com.soumit.technovision.ui.screens.calls.BulkImportPreview
import java.time.LocalDate

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BulkImportBottomSheet(
    onPreviewNumbers: (String) -> BulkImportPreview = { BulkImportPreview(0, 0, 0) },
    onDismiss: () -> Unit,
    onImport: (rawText: String, source: String, date: String) -> Unit
) {
    var rawText by rememberSaveable { mutableStateOf("") }
    var source by rememberSaveable { mutableStateOf("Management") }
    var followUpDate by rememberSaveable { mutableStateOf(LocalDate.now().toString()) }

    // Real-time parsed phone numbers count
    val parsedCount by remember(rawText) {
        derivedStateOf {
            val tokens = rawText.split("\n", ",", ";", "\t", " ", "|")
            val set = mutableSetOf<String>()
            for (token in tokens) {
                val digits = token.filter { it.isDigit() }
                if (digits.length >= 10) {
                    val ten = digits.takeLast(10)
                    if (ten.length == 10 && ten.first() in '6'..'9') {
                        set.add(ten)
                    }
                }
            }
            set.size
        }
    }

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
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.ContentPaste,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = "Import Phone Numbers",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
            }

            // Paste Input Field
            OutlinedTextField(
                value = rawText,
                onValueChange = { rawText = it },
                label = { Text("Phone Numbers") },
                placeholder = {
                    Text(
                        "9830012345\n9876543210\n9123456789"
                    )
                },
                minLines = 5,
                maxLines = 8,
                modifier = Modifier
                    .fillMaxWidth()
                    .tvTextFieldKeyHandling(moveFocusNextOnEnter = false)
            )

            // Detected count & duplicate/invalid preview
            val preview = remember(rawText) { onPreviewNumbers(rawText) }
            if (parsedCount > 0 || preview.duplicateCount > 0 || preview.invalidCount > 0) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.CheckCircle,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = buildString {
                            append("${preview.validCount.takeIf { it > 0 } ?: parsedCount} valid")
                            if (preview.duplicateCount > 0) append(" • ${preview.duplicateCount} duplicate")
                            if (preview.invalidCount > 0) append(" • ${preview.invalidCount} invalid")
                        },
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }

            // Lead Source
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

            // Initial Callback / Follow-up Schedule
            Column {
                Text("Follow-up Date", style = MaterialTheme.typography.labelMedium)
                Spacer(modifier = Modifier.height(6.dp))

                val today = LocalDate.now().toString()
                val tomorrow = LocalDate.now().plusDays(1).toString()
                val in3Days = LocalDate.now().plusDays(3).toString()

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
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
                        onClick = { followUpDate = "" },
                        label = { Text("No Date") },
                        colors = if (followUpDate.isBlank()) SuggestionChipDefaults.suggestionChipColors(containerColor = MaterialTheme.colorScheme.primaryContainer) else SuggestionChipDefaults.suggestionChipColors()
                    )
                }
            }

            // Import Button
            Button(
                onClick = {
                    onImport(rawText, source, followUpDate)
                },
                enabled = parsedCount > 0,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .tvFocusHighlight()
            ) {
                Text(if (parsedCount > 0) "Import $parsedCount Numbers" else "Paste Numbers to Import")
            }
        }
    }
}
