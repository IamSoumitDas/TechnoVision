package com.soumit.technovision.ui.screens.students

import android.content.res.Configuration
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.School
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.soumit.technovision.data.model.DEFAULT_SCHOOLS
import com.soumit.technovision.data.model.SchoolModel
import com.soumit.technovision.data.repository.SessionEndOutcome
import com.soumit.technovision.ui.common.PreviewAdaptiveNavScaffold
import com.soumit.technovision.ui.common.PreviewData
import com.soumit.technovision.ui.common.PreviewNavTab
import com.soumit.technovision.ui.theme.TechnoVisionTheme
import com.soumit.technovision.util.SessionDuesSummary
import java.util.Calendar

@Composable
fun SessionEndScreen(
    onBack: () -> Unit,
    viewModel: SessionEndViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    SessionEndContent(
        uiState = uiState,
        onBack = onBack,
        onSelectSchool = viewModel::selectSchool,
        onNextSessionYearChange = viewModel::updateNextSessionYear,
        onSetBulkOutcome = viewModel::setBulkOutcome,
        onSetOutcomeForStudent = viewModel::setOutcomeForStudent,
        onSetNextClassForStudent = viewModel::setNextClassForStudent,
        onExecuteSessionEnd = viewModel::executeSessionEnd,
        onClearResultMessage = viewModel::clearResultMessage
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SessionEndContent(
    uiState: SessionEndUiState,
    onBack: () -> Unit,
    onSelectSchool: (SchoolModel) -> Unit,
    onNextSessionYearChange: (String) -> Unit,
    onSetBulkOutcome: (SessionEndOutcome?) -> Unit,
    onSetOutcomeForStudent: (String, SessionEndOutcome?) -> Unit,
    onSetNextClassForStudent: (String, String) -> Unit,
    onExecuteSessionEnd: () -> Unit,
    onClearResultMessage: () -> Unit
) {
    var showConfirmDialog by remember { mutableStateOf(false) }
    var schoolExpanded by remember { mutableStateOf(false) }

    uiState.resultMessage?.let { msg ->
        AlertDialog(
            onDismissRequest = onClearResultMessage,
            title = { Text("Session End") },
            text = { Text(msg) },
            confirmButton = {
                TextButton(onClick = onClearResultMessage) {
                    Text("OK")
                }
            }
        )
    }

    if (showConfirmDialog) {
        val continuingCount = uiState.items.count { it.selectedOutcome == SessionEndOutcome.PROMOTE_CONTINUING }
        val breakCount = uiState.items.count { it.selectedOutcome == SessionEndOutcome.PROMOTE_WITH_BREAK }
        val completeCount = uiState.items.count { it.selectedOutcome == SessionEndOutcome.COMPLETE }
        val dropoutCount = uiState.items.count { it.selectedOutcome == SessionEndOutcome.DROP_OUT }
        val skipCount = uiState.items.count { it.selectedOutcome == null }
        val totalCarryForwardDue = uiState.items
            .filter { it.selectedOutcome != null }
            .sumOf { it.dues.totalDue }
        AlertDialog(
            onDismissRequest = { showConfirmDialog = false },
            title = { Text("Wrap up ${uiState.selectedSchool.name}?") },
            text = {
                val warningLine = if (uiState.alreadyEndedCount > 0) {
                    "\n\nHeads up: ${uiState.alreadyEndedCount} student(s) are already in ${uiState.nextSessionYear}. Double-check so they aren't promoted twice."
                } else {
                    ""
                }
                Text(
                    "Here's what will happen for ${uiState.selectedSchool.cycleEnum.label}:\n" +
                        "• Continuing (12 mos): $continuingCount\n" +
                        "• Exam break (11 mos): $breakCount\n" +
                        "• Completing: $completeCount\n" +
                        "• Dropping out: $dropoutCount\n" +
                        "• Skipping for now: $skipCount\n\n" +
                        "Unpaid dues carried forward: ₹$totalCarryForwardDue\n" +
                        "Past session records will be saved automatically.$warningLine"
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showConfirmDialog = false
                        onExecuteSessionEnd()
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
                title = { Text("Session End") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        },
        bottomBar = {
            if (uiState.items.isNotEmpty()) {
                val selectedItems = uiState.items.filter { it.selectedOutcome != null }
                val selectedCount = selectedItems.size
                val totalCarryForwardDue = selectedItems.sumOf { it.dues.totalDue }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                ) {
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        shape = MaterialTheme.shapes.extraLarge,
                        shadowElevation = 6.dp,
                        border = androidx.compose.foundation.BorderStroke(
                            width = 1.dp,
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 18.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = "$selectedCount of ${uiState.items.size} selected",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = if (totalCarryForwardDue > 0L) {
                                        "₹$totalCarryForwardDue carry forward"
                                    } else {
                                        "No dues to carry forward"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (totalCarryForwardDue > 0L) {
                                        MaterialTheme.colorScheme.error
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    }
                                )
                            }
                            Button(
                                onClick = { showConfirmDialog = true },
                                enabled = selectedCount > 0 && !uiState.isProcessing,
                                shape = MaterialTheme.shapes.large,
                                contentPadding = PaddingValues(horizontal = 18.dp, vertical = 10.dp)
                            ) {
                                if (uiState.isProcessing) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        strokeWidth = 2.dp,
                                        color = MaterialTheme.colorScheme.onPrimary
                                    )
                                } else {
                                    Text("Run Session End")
                                }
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
            ExposedDropdownMenuBox(
                expanded = schoolExpanded,
                onExpandedChange = { schoolExpanded = !schoolExpanded },
                modifier = Modifier.fillMaxWidth()
            ) {
                val selectedCount = uiState.schoolActiveCounts[uiState.selectedSchool.id] ?: 0
                OutlinedTextField(
                    value = "${uiState.selectedSchool.name} ($selectedCount active)",
                    onValueChange = {},
                    readOnly = true,
                    label = { Text("School (${uiState.selectedSchool.cycleEnum.label})") },
                    leadingIcon = { Icon(Icons.Default.School, contentDescription = null) },
                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = schoolExpanded) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable, true)
                )
                ExposedDropdownMenu(
                    expanded = schoolExpanded,
                    onDismissRequest = { schoolExpanded = false }
                ) {
                    val currentMonth = Calendar.getInstance().get(Calendar.MONTH) + 1
                    uiState.schools.forEach { school ->
                        val activeCount = uiState.schoolActiveCounts[school.id] ?: 0
                        val endingTag = if (school.isEndingSoon(currentMonth)) " • Ending soon" else ""
                        DropdownMenuItem(
                            text = {
                                Column {
                                    Text(school.name)
                                    Text(
                                        text = "${school.cycleEnum.label} • $activeCount active$endingTag",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (school.isEndingSoon(currentMonth)) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        }
                                    )
                                }
                            },
                            onClick = {
                                onSelectSchool(school)
                                schoolExpanded = false
                            }
                        )
                    }
                }
            }

            if (uiState.alreadyEndedCount > 0) {
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer,
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "${uiState.alreadyEndedCount} student(s) in this school are already in ${uiState.nextSessionYear}. Double-check before running session end again.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            OutlinedTextField(
                value = uiState.nextSessionYear,
                onValueChange = onNextSessionYearChange,
                label = { Text("Next Session Year (for Promoted)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                OutlinedButton(onClick = { onSetBulkOutcome(SessionEndOutcome.PROMOTE_CONTINUING) }) {
                    Text("All 12m")
                }
                OutlinedButton(onClick = { onSetBulkOutcome(SessionEndOutcome.PROMOTE_WITH_BREAK) }) {
                    Text("All 11m")
                }
                OutlinedButton(onClick = { onSetBulkOutcome(null) }) {
                    Text("Clear")
                }
            }

            if (uiState.isLoading) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            } else if (uiState.items.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        text = "No active students in ${uiState.selectedSchool.name}",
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
                                onSetOutcomeForStudent(item.student.id, outcome)
                            },
                            onNextClassChange = { nextClass ->
                                onSetNextClassForStudent(item.student.id, nextClass)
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
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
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
                    val isPromoting = item.selectedOutcome == SessionEndOutcome.PROMOTE_CONTINUING ||
                        item.selectedOutcome == SessionEndOutcome.PROMOTE_WITH_BREAK
                    val classText = if (isPromoting && item.nextClass.isNotBlank()) {
                        "Class ${item.student.studentClass} → ${item.nextClass}"
                    } else {
                        "Class ${item.student.studentClass}"
                    }
                    Text(
                        text = "$classText • ${item.dues.billableMonths}/${item.maxBillableMonths} billable months",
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

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                FilterChip(
                    selected = item.selectedOutcome == SessionEndOutcome.PROMOTE_CONTINUING,
                    onClick = { onSelectOutcome(SessionEndOutcome.PROMOTE_CONTINUING) },
                    label = { Text("Continuing (12m)") }
                )
                FilterChip(
                    selected = item.selectedOutcome == SessionEndOutcome.PROMOTE_WITH_BREAK,
                    onClick = { onSelectOutcome(SessionEndOutcome.PROMOTE_WITH_BREAK) },
                    label = { Text("Exam Break (11m)") }
                )
                FilterChip(
                    selected = item.selectedOutcome == SessionEndOutcome.COMPLETE,
                    onClick = { onSelectOutcome(SessionEndOutcome.COMPLETE) },
                    label = { Text("Complete") }
                )
                FilterChip(
                    selected = item.selectedOutcome == SessionEndOutcome.DROP_OUT,
                    onClick = { onSelectOutcome(SessionEndOutcome.DROP_OUT) },
                    label = { Text("Dropout") }
                )
                FilterChip(
                    selected = item.selectedOutcome == null,
                    onClick = { onSelectOutcome(null) },
                    label = { Text("Skip") }
                )
            }
        }
    }
}

private fun sampleSessionEndPreviewState(): SessionEndUiState {
    val school = DEFAULT_SCHOOLS.first()
    val students = PreviewData.students.take(4)
    val items = listOf(
        SessionEndStudentItem(
            student = students[0],
            dues = SessionDuesSummary(
                billableMonths = 11,
                expectedSessionFee = 5500L,
                paidInSession = 4500L,
                currentSessionDue = 1000L,
                previousSessionDue = 0L,
                totalDue = 1000L
            ),
            selectedOutcome = SessionEndOutcome.PROMOTE_CONTINUING,
            nextClass = "X"
        ),
        SessionEndStudentItem(
            student = students[1],
            dues = SessionDuesSummary(
                billableMonths = 11,
                expectedSessionFee = 5500L,
                paidInSession = 5500L,
                currentSessionDue = 0L,
                previousSessionDue = 0L,
                totalDue = 0L
            ),
            selectedOutcome = SessionEndOutcome.COMPLETE,
            nextClass = students[1].studentClass
        ),
        SessionEndStudentItem(
            student = students[2],
            dues = SessionDuesSummary(
                billableMonths = 8,
                expectedSessionFee = 4000L,
                paidInSession = 3000L,
                currentSessionDue = 1000L,
                previousSessionDue = 500L,
                totalDue = 1500L
            ),
            selectedOutcome = null,
            nextClass = students[2].studentClass
        ),
        SessionEndStudentItem(
            student = students[3],
            dues = SessionDuesSummary(
                billableMonths = 11,
                expectedSessionFee = 5500L,
                paidInSession = 5500L,
                currentSessionDue = 0L,
                previousSessionDue = 0L,
                totalDue = 0L
            ),
            selectedOutcome = SessionEndOutcome.PROMOTE_WITH_BREAK,
            nextClass = "VIII"
        )
    )
    return SessionEndUiState(
        schools = DEFAULT_SCHOOLS,
        schoolActiveCounts = DEFAULT_SCHOOLS.associate { it.id to if (it.id == school.id) items.size else 2 },
        selectedSchool = school,
        nextSessionYear = "2027-28",
        alreadyEndedCount = 1,
        items = items,
        isLoading = false
    )
}

@Preview(name = "Light Mode", showBackground = true)
@Composable
fun SessionEndScreenPreviewLight() {
    TechnoVisionTheme(darkTheme = false) {
        PreviewAdaptiveNavScaffold(selectedTab = PreviewNavTab.STUDENTS) {
            SessionEndContent(
                uiState = sampleSessionEndPreviewState(),
                onBack = {},
                onSelectSchool = {},
                onNextSessionYearChange = {},
                onSetBulkOutcome = {},
                onSetOutcomeForStudent = { _, _ -> },
                onSetNextClassForStudent = { _, _ -> },
                onExecuteSessionEnd = {},
                onClearResultMessage = {}
            )
        }
    }
}

@Preview(name = "Dark Mode", showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
fun SessionEndScreenPreviewDark() {
    TechnoVisionTheme(darkTheme = true) {
        PreviewAdaptiveNavScaffold(selectedTab = PreviewNavTab.STUDENTS) {
            SessionEndContent(
                uiState = sampleSessionEndPreviewState(),
                onBack = {},
                onSelectSchool = {},
                onNextSessionYearChange = {},
                onSetBulkOutcome = {},
                onSetOutcomeForStudent = { _, _ -> },
                onSetNextClassForStudent = { _, _ -> },
                onExecuteSessionEnd = {},
                onClearResultMessage = {}
            )
        }
    }
}
