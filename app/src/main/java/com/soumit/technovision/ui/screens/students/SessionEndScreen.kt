package com.soumit.technovision.ui.screens.students

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.soumit.technovision.data.model.SessionCycle
import com.soumit.technovision.data.repository.SessionEndOutcome
import com.soumit.technovision.util.BillingUtils

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SessionEndScreen(
    onBack: () -> Unit,
    viewModel: SessionEndViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var showConfirmDialog by remember { mutableStateOf(false) }

    uiState.resultMessage?.let { msg ->
        AlertDialog(
            onDismissRequest = { viewModel.clearResultMessage() },
            title = { Text("Session End") },
            text = { Text(msg) },
            confirmButton = {
                TextButton(onClick = { viewModel.clearResultMessage() }) {
                    Text("OK")
                }
            }
        )
    }

    if (showConfirmDialog) {
        val count = uiState.items.count { it.selectedOutcome != null }
        AlertDialog(
            onDismissRequest = { showConfirmDialog = false },
            title = { Text("Confirm Session End") },
            text = {
                Text("Process $count students in ${uiState.selectedCycle.label}? Unpaid dues will be carried forward automatically.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        showConfirmDialog = false
                        viewModel.executeSessionEnd()
                    }
                ) {
                    Text("Confirm")
                }
            },
            dismissButton = {
                TextButton(onClick = { showConfirmDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Session End & Promotion") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        },
        bottomBar = {
            if (uiState.items.isNotEmpty()) {
                Surface(tonalElevation = 3.dp) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val selectedCount = uiState.items.count { it.selectedOutcome != null }
                        Text(
                            text = "$selectedCount of ${uiState.items.size} selected",
                            style = MaterialTheme.typography.titleSmall
                        )
                        Button(
                            onClick = { showConfirmDialog = true },
                            enabled = selectedCount > 0 && !uiState.isProcessing
                        ) {
                            if (uiState.isProcessing) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp
                                )
                            } else {
                                Text("Run Session End")
                            }
                        }
                    }
                }
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                SessionCycle.entries.forEach { cycle ->
                    FilterChip(
                        selected = uiState.selectedCycle == cycle,
                        onClick = { viewModel.selectCycle(cycle) },
                        label = { Text(cycle.label) }
                    )
                }
            }

            OutlinedTextField(
                value = uiState.nextSessionYear,
                onValueChange = { viewModel.updateNextSessionYear(it) },
                label = { Text("Next Session Year (for Promoted)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                OutlinedButton(onClick = { viewModel.setBulkOutcome(SessionEndOutcome.PROMOTE) }) {
                    Text("Promote All")
                }
                OutlinedButton(onClick = { viewModel.setBulkOutcome(SessionEndOutcome.COMPLETE) }) {
                    Text("Complete All")
                }
                OutlinedButton(onClick = { viewModel.setBulkOutcome(null) }) {
                    Text("Skip All")
                }
            }

            if (uiState.isLoading) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            } else if (uiState.items.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        text = "No active students in ${uiState.selectedCycle.label}",
                        style = MaterialTheme.typography.bodyLarge
                    )
                }
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(bottom = 16.dp)
                ) {
                    items(uiState.items, key = { it.student.id }) { item ->
                        SessionEndStudentCard(
                            item = item,
                            onSelectOutcome = { outcome ->
                                viewModel.setOutcomeForStudent(item.student.id, outcome)
                            },
                            onNextClassChange = { nextClass ->
                                viewModel.setNextClassForStudent(item.student.id, nextClass)
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SessionEndStudentCard(
    item: SessionEndStudentItem,
    onSelectOutcome: (SessionEndOutcome?) -> Unit,
    onNextClassChange: (String) -> Unit
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = item.student.fullName,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "Class ${item.student.studentClass} • ${item.dues.billableMonths}/${BillingUtils.MAX_SESSION_BILLABLE_MONTHS} billable mos",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Text(
                    text = if (item.dues.totalDue > 0L) "Due: ₹${item.dues.totalDue}" else "Settled",
                    style = MaterialTheme.typography.labelLarge,
                    color = if (item.dues.totalDue > 0L) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = item.selectedOutcome == SessionEndOutcome.PROMOTE,
                    onClick = { onSelectOutcome(SessionEndOutcome.PROMOTE) },
                    label = { Text("Promote") }
                )
                FilterChip(
                    selected = item.selectedOutcome == SessionEndOutcome.COMPLETE,
                    onClick = { onSelectOutcome(SessionEndOutcome.COMPLETE) },
                    label = { Text("Complete") }
                )
                FilterChip(
                    selected = item.selectedOutcome == null,
                    onClick = { onSelectOutcome(null) },
                    label = { Text("Skip") }
                )
            }

            if (item.selectedOutcome == SessionEndOutcome.PROMOTE) {
                OutlinedTextField(
                    value = item.nextClass,
                    onValueChange = onNextClassChange,
                    label = { Text("Next Class") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}
