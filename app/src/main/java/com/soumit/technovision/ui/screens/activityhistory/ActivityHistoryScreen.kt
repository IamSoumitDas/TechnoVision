package com.soumit.technovision.ui.screens.activityhistory

import android.content.res.Configuration
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.soumit.technovision.data.model.LogModel
import com.soumit.technovision.ui.common.LocalDeviceUiConfig
import com.soumit.technovision.ui.common.PreviewAdaptiveNavScaffold
import com.soumit.technovision.ui.common.adaptiveScreenPadding
import com.soumit.technovision.ui.theme.TechnoVisionTheme
import java.text.SimpleDateFormat
import java.util.*

@Composable
fun ActivityHistoryScreen(
    onBack: () -> Unit,
    viewModel: ActivityHistoryViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    ActivityHistoryContent(
        uiState = uiState,
        onBack = onBack,
        onShowAllHistoryChanged = viewModel::setShowAllHistory,
        onCustomDateSelected = viewModel::setSelectedCustomDate,
        onTimeSlotSelected = viewModel::setSelectedTimeSlot,
        onCategorySelected = viewModel::setSelectedCategory,
        onRetry = viewModel::retry
    )
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ActivityHistoryContent(
    uiState: ActivityHistoryUiState,
    onBack: () -> Unit,
    onShowAllHistoryChanged: (Boolean) -> Unit,
    onCustomDateSelected: (String?) -> Unit,
    onTimeSlotSelected: (String) -> Unit,
    onCategorySelected: (String) -> Unit,
    onRetry: () -> Unit = {}
) {
    val todayDateStr = remember(uiState.logs) {
        SimpleDateFormat("dd-MM-yyyy", Locale.US).format(Date())
    }
    val yesterdayDateStr = remember(uiState.logs) {
        val cal = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -1) }
        SimpleDateFormat("dd-MM-yyyy", Locale.US).format(cal.time)
    }

    var showDatePicker by rememberSaveable { mutableStateOf(false) }

    val classTimeSlots = listOf(
        "All Slots",
        "9:00 AM - 11:00 AM",
        "11:00 AM - 1:00 PM",
        "1:00 PM - 3:00 PM",
        "3:00 PM - 5:00 PM",
        "5:00 PM - 7:00 PM",
        "7:00 PM - 9:00 PM"
    )

    val categories = listOf("All", "Attendance", "Students", "Payments", "Staff")

    if (showDatePicker) {
        val initialPickerMillis = remember(uiState.selectedCustomDate) {
            uiState.selectedCustomDate?.let { dateStr ->
                runCatching {
                    SimpleDateFormat("dd-MM-yyyy", Locale.US).apply {
                        timeZone = TimeZone.getTimeZone("UTC")
                        isLenient = false
                    }.parse(dateStr)?.time
                }.getOrNull()
            } ?: System.currentTimeMillis()
        }
        val datePickerState = rememberDatePickerState(
            initialSelectedDateMillis = initialPickerMillis
        )
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        datePickerState.selectedDateMillis?.let { millis ->
                            val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
                                timeInMillis = millis
                            }
                            val localCal = Calendar.getInstance().apply {
                                set(cal.get(Calendar.YEAR), cal.get(Calendar.MONTH), cal.get(Calendar.DAY_OF_MONTH))
                            }
                            val formatted = SimpleDateFormat("dd-MM-yyyy", Locale.US).format(localCal.time)
                            onCustomDateSelected(formatted)
                        }
                        showDatePicker = false
                    }
                ) {
                    Text("Select")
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

    val logDates = remember(uiState.logs) {
        val format = SimpleDateFormat("dd-MM-yyyy", Locale.US)
        uiState.logs.associate { log ->
            val dateStr = if (log.timestamp != null) format.format(log.timestamp.toDate()) else ""
            log.id to dateStr
        }
    }

    var selectedActor by rememberSaveable { mutableStateOf("All") }
    val actorFilterOptions = remember(uiState.logs, uiState.userMap) {
        uiState.logs
            .map { log ->
                val trimmed = log.performedBy.trim()
                val name = uiState.userMap[log.performedBy]
                    ?: uiState.userMap[trimmed]
                    ?: uiState.userMap[trimmed.lowercase()]
                    ?: trimmed
                trimmed to name
            }
            .filter { it.first.isNotBlank() }
            .distinctBy { it.second.trim().lowercase() }
            .map { (_, name) -> name to name }
            .sortedBy { it.second.lowercase() }
    }

    val filteredLogs = remember(
        uiState.logs,
        logDates,
        uiState.showAllHistory,
        uiState.selectedCustomDate,
        uiState.selectedCategory,
        selectedActor,
        uiState.userMap,
        todayDateStr
    ) {
        uiState.logs.filter { log ->
            val logDate = logDates[log.id].orEmpty()

            val matchesDate = when {
                uiState.selectedCustomDate != null -> logDate == uiState.selectedCustomDate
                uiState.showAllHistory -> true
                else -> logDate == todayDateStr || logDate.isEmpty()
            }

            val matchesCategory = when (uiState.selectedCategory) {
                "Attendance" -> log.action.contains("Attendance", ignoreCase = true)
                "Students" -> log.action.contains("Student", ignoreCase = true)
                "Payments" -> log.action.contains("Payment", ignoreCase = true) || log.action.contains("Fee", ignoreCase = true)
                "Staff" -> log.action.contains("Staff", ignoreCase = true)
                else -> true
            }

            val trimmedBy = log.performedBy.trim()
            val resolvedActorName = uiState.userMap[log.performedBy]
                ?: uiState.userMap[trimmedBy]
                ?: uiState.userMap[trimmedBy.lowercase()]
                ?: trimmedBy
            val matchesActor = selectedActor == "All" ||
                resolvedActorName.equals(selectedActor, ignoreCase = true)

            matchesDate && matchesCategory && matchesActor
        }
    }

    val olderLogsCount = remember(uiState.logs, logDates, todayDateStr) {
        uiState.logs.count { log ->
            val logDate = logDates[log.id].orEmpty()
            logDate.isNotBlank() && logDate != todayDateStr
        }
    }

    val todayLogsCount = remember(uiState.logs, logDates, todayDateStr) {
        uiState.logs.count { log ->
            val logDate = logDates[log.id].orEmpty()
            logDate == todayDateStr
        }
    }

    val groupedLogs = remember(filteredLogs, logDates, uiState.showAllHistory, uiState.selectedCustomDate) {
        if (uiState.showAllHistory && uiState.selectedCustomDate == null) {
            filteredLogs.groupBy { log ->
                val dateStr = logDates[log.id].orEmpty()
                dateStr.ifEmpty { "Other" }
            }
        } else {
            emptyMap()
        }
    }

    val scrollBehavior = TopAppBarDefaults.enterAlwaysScrollBehavior()
    var showFilterDialog by remember { mutableStateOf(false) }

    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            TopAppBar(
                title = { Text("Activity History") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(onClick = { showFilterDialog = true }) {
                        Icon(Icons.Default.FilterList, contentDescription = "Filter")
                    }
                },
                scrollBehavior = scrollBehavior,
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                    scrolledContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                    titleContentColor = MaterialTheme.colorScheme.onSurface
                )
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .adaptiveScreenPadding(compactHorizontal = 16.dp, compactVertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (showFilterDialog) {
                androidx.compose.ui.window.Dialog(
                    onDismissRequest = { showFilterDialog = false }
                ) {
                    Surface(
                        shape = MaterialTheme.shapes.extraLarge,
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        tonalElevation = 6.dp
                    ) {
                        ActivityFilterDialogContent(
                            showAllHistory = uiState.showAllHistory,
                            selectedCustomDate = uiState.selectedCustomDate,
                            actorFilterOptions = actorFilterOptions,
                            selectedActor = selectedActor,
                            categories = categories,
                            selectedCategory = uiState.selectedCategory,
                            onShowAllHistoryChanged = onShowAllHistoryChanged,
                            onCustomDateSelected = onCustomDateSelected,
                            onOpenDatePicker = {
                                showFilterDialog = false
                                showDatePicker = true
                            },
                            onActorSelected = { selectedActor = it },
                            onCategorySelected = onCategorySelected,
                            onReset = {
                                onShowAllHistoryChanged(true)
                                onCustomDateSelected(null)
                                selectedActor = "All"
                                onCategorySelected("All")
                            },
                            onDone = { showFilterDialog = false }
                        )
                    }
                }
            }

            val isFilterActive = uiState.selectedTimeSlot != "All Slots" ||
                uiState.selectedCategory != "All" ||
                uiState.selectedCustomDate != null ||
                selectedActor != "All"
            if (isFilterActive) {
                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.5f),
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Showing ${filteredLogs.size} filtered log${if (filteredLogs.size != 1) "s" else ""}",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                        TextButton(
                            onClick = {
                                onTimeSlotSelected("All Slots")
                                onCategorySelected("All")
                                onCustomDateSelected(null)
                                onShowAllHistoryChanged(true)
                                selectedActor = "All"
                            },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                        ) {
                            Text("Reset", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }

            if (uiState.errorMessage != null) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.ErrorOutline,
                            contentDescription = null,
                            modifier = Modifier.size(48.dp),
                            tint = MaterialTheme.colorScheme.error
                        )
                        Text(
                            text = uiState.errorMessage,
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.error
                        )
                        FilledTonalButton(onClick = onRetry) {
                            Text("Retry")
                        }
                    }
                }
            } else if (uiState.isLoading) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    LoadingIndicator()
                }
            } else if (filteredLogs.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.EventBusy,
                            contentDescription = null,
                            modifier = Modifier.size(48.dp),
                            tint = MaterialTheme.colorScheme.outline
                        )
                        Text(
                            text = when {
                                uiState.selectedCustomDate != null -> "No logs recorded for ${uiState.selectedCustomDate}."
                                !uiState.showAllHistory -> "No activity logs recorded for today."
                                else -> "No logs match the selected filters."
                            },
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.outline
                        )
                        if (!uiState.showAllHistory && olderLogsCount > 0 && uiState.selectedCustomDate == null) {
                            Button(
                                onClick = { onShowAllHistoryChanged(true) }
                            ) {
                                Icon(Icons.Default.History, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Show all History ($olderLogsCount older events)")
                            }
                        }
                    }
                }
            } else {
                val uiConfig = LocalDeviceUiConfig.current
                val gridState = rememberLazyGridState()
                LazyVerticalGrid(
                    columns = if (uiConfig.isMediumOrWider) {
                        GridCells.Adaptive(uiConfig.gridMinCellWidth)
                    } else {
                        GridCells.Fixed(1)
                    },
                    state = gridState,
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    if (uiState.showAllHistory && uiState.selectedCustomDate == null) {
                        groupedLogs.forEach { (dateStr, logsForDate) ->
                            item(key = "header_$dateStr", span = { GridItemSpan(maxLineSpan) }) {
                                val friendlyHeader = when (dateStr) {
                                    todayDateStr -> "Today ($dateStr)"
                                    yesterdayDateStr -> "Yesterday ($dateStr)"
                                    else -> dateStr
                                }
                                Surface(
                                    color = androidx.compose.ui.graphics.Color.Transparent,
                                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 2.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = friendlyHeader,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                            }
                            val groupedByPerson = logsForDate.groupBy { log ->
                                val trimmedBy = log.performedBy.trim()
                                uiState.userMap[log.performedBy]
                                    ?: uiState.userMap[trimmedBy]
                                    ?: uiState.userMap[trimmedBy.lowercase()]
                                    ?: trimmedBy.ifBlank { "System" }
                            }
                            groupedByPerson.forEach { (personName, personLogs) ->
                                itemsIndexed(personLogs, key = { _, it -> it.id }, contentType = { _, _ -> "system_log_item" }) { index, log ->
                                    val isFirst = index == 0
                                    val isLast = index == personLogs.lastIndex
                                    val cardShape = if (uiConfig.isMediumOrWider) {
                                        RoundedCornerShape(20.dp)
                                    } else {
                                        RoundedCornerShape(
                                            topStart = if (isFirst) 24.dp else 6.dp,
                                            topEnd = if (isFirst) 24.dp else 6.dp,
                                            bottomStart = if (isLast) 24.dp else 6.dp,
                                            bottomEnd = if (isLast) 24.dp else 6.dp
                                        )
                                    }
                                    LogCard(
                                        log = log,
                                        userMap = uiState.userMap,
                                        shape = cardShape,
                                        personHeader = if (isFirst) "$personName • ${personLogs.size}" else null,
                                        modifier = Modifier
                                            .animateItem()
                                            .padding(top = if (isFirst) 6.dp else 0.dp)
                                    )
                                }
                            }
                        }
                    } else {
                        items(filteredLogs, key = { it.id }, contentType = { "system_log_item" }) { log ->
                            LogCard(
                                log = log,
                                userMap = uiState.userMap,
                                modifier = Modifier
                                    .animateItem()
                            )
                        }

                        if (!uiState.showAllHistory && uiState.selectedCustomDate == null && olderLogsCount > 0) {
                            item(key = "show_all_history_bottom_btn", span = { GridItemSpan(maxLineSpan) }) {
                                OutlinedCard(
                                    onClick = { onShowAllHistoryChanged(true) },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 8.dp),
                                    colors = CardDefaults.outlinedCardColors(
                                        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
                                    )
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(14.dp),
                                        horizontalArrangement = Arrangement.Center,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.History,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp),
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = "Show all History ($olderLogsCount older events)",
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun LogCard(
    log: LogModel,
    userMap: Map<String, String>,
    shape: androidx.compose.ui.graphics.Shape = RoundedCornerShape(20.dp),
    personHeader: String? = null,
    modifier: Modifier = Modifier
) {
    val formattedTime = remember(log.timestamp) {
        if (log.timestamp != null) {
            val sdf = SimpleDateFormat("hh:mm a", Locale.US)
            sdf.format(log.timestamp.toDate())
        } else {
            "Just now"
        }
    }

    val displayName = userMap[log.performedBy]
        ?: userMap[log.performedBy.lowercase()]
        ?: userMap[log.performedBy.trim()]
        ?: log.performedBy

    val timeSlotRegex = remember {
        Regex("""(\d{1,2}:\d{2}\s*(?:AM|PM)\s*-\s*\d{1,2}:\d{2}\s*(?:AM|PM))""", RegexOption.IGNORE_CASE)
    }
    val matchedSlot = remember(log.details) {
        timeSlotRegex.find(log.details)?.value
    }

    val actionIcon = when {
        log.action.contains("Verified", ignoreCase = true) -> Icons.Default.CheckCircle
        log.action.contains("Reject", ignoreCase = true) -> Icons.Default.Cancel
        log.action.contains("Attendance", ignoreCase = true) -> Icons.Default.Schedule
        log.action.contains("Student", ignoreCase = true) -> Icons.Default.Person
        log.action.contains("Payment", ignoreCase = true) || log.action.contains("Fee", ignoreCase = true) -> Icons.Default.Payments
        log.action.contains("Staff", ignoreCase = true) -> Icons.Default.Badge
        else -> Icons.Default.Info
    }

    val actionColor = when {
        log.action.contains("Reject", ignoreCase = true) || log.action.contains("Delete", ignoreCase = true) ->
            MaterialTheme.colorScheme.error
        log.action.contains("Verified", ignoreCase = true) ->
            MaterialTheme.colorScheme.primary
        log.action.contains("Payment", ignoreCase = true) ->
            MaterialTheme.colorScheme.tertiary
        else -> MaterialTheme.colorScheme.secondary
    }

    Card(
        modifier = modifier.fillMaxWidth(),
        shape = shape,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (personHeader != null) {
                val headerColor = MaterialTheme.colorScheme.secondary
                Surface(
                    color = headerColor.copy(alpha = 0.12f),
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier.wrapContentWidth(Alignment.Start)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Person,
                            contentDescription = null,
                            modifier = Modifier.size(14.dp),
                            tint = headerColor
                        )
                        Text(
                            text = personHeader,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = headerColor
                        )
                    }
                }
            }
            Text(
                text = if (formattedTime.isNotBlank()) "${log.details} • $formattedTime" else log.details,
                style = MaterialTheme.typography.bodyMedium
            )
        }
    }
}

private fun richActivityHistoryPreviewLogs(): List<LogModel> {
    val nowSec = System.currentTimeMillis() / 1000
    val owner = com.soumit.technovision.ui.common.PreviewData.ownerStaff
    val faculty = com.soumit.technovision.ui.common.PreviewData.facultyStaff1
    return listOf(
        LogModel(id = "l1", action = "Payment Recorded", details = "${owner.fullName} recorded a ₹500 payment for Aarav Sharma", performedBy = owner.id, timestamp = com.google.firebase.Timestamp(nowSec - 600, 0)),
        LogModel(id = "l2", action = "Payment Recorded", details = "${owner.fullName} recorded a ₹1,000 payment for Diya Banerjee", performedBy = owner.id, timestamp = com.google.firebase.Timestamp(nowSec - 1800, 0)),
        LogModel(id = "l3", action = "Batch Attendance Saved", details = "${faculty.fullName} saved attendance for 3:00 PM - 5:00 PM (12 present, 2 absent)", performedBy = faculty.id, timestamp = com.google.firebase.Timestamp(nowSec - 3600, 0)),
        LogModel(id = "l4", action = "Batch Attendance Saved", details = "${faculty.fullName} saved attendance for 11:00 AM - 1:00 PM (9 present, 1 absent)", performedBy = faculty.id, timestamp = com.google.firebase.Timestamp(nowSec - 7200, 0)),
        LogModel(id = "l5", action = "Student Updated", details = "${owner.fullName} updated Rohan Das", performedBy = owner.id, timestamp = com.google.firebase.Timestamp(nowSec - 86400, 0)),
        LogModel(id = "l6", action = "Faculty Attendance Requested", details = "${faculty.fullName} requested attendance for 5:00 PM - 7:00 PM", performedBy = faculty.id, timestamp = com.google.firebase.Timestamp(nowSec - 90000, 0))
    )
}

@Preview(name = "Light Mode", showBackground = true)
@Composable
fun ActivityHistoryScreenPreviewLight() {
    TechnoVisionTheme(darkTheme = false) {
        PreviewAdaptiveNavScaffold {
            ActivityHistoryContent(
                uiState = ActivityHistoryUiState(
                    logs = richActivityHistoryPreviewLogs(),
                    userMap = com.soumit.technovision.ui.common.PreviewData.userMap,
                    showAllHistory = true,
                    isLoading = false
                ),
                onBack = {},
                onShowAllHistoryChanged = {},
                onCustomDateSelected = {},
                onTimeSlotSelected = {},
                onCategorySelected = {}
            )
        }
    }
}

@Composable
private fun ActivityFilterDialogContent(
    showAllHistory: Boolean,
    selectedCustomDate: String?,
    actorFilterOptions: List<Pair<String, String>>,
    selectedActor: String,
    categories: List<String>,
    selectedCategory: String,
    onShowAllHistoryChanged: (Boolean) -> Unit,
    onCustomDateSelected: (String?) -> Unit,
    onOpenDatePicker: () -> Unit,
    onActorSelected: (String) -> Unit,
    onCategorySelected: (String) -> Unit,
    onReset: () -> Unit,
    onDone: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Filter Activity",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
            TextButton(onClick = onReset) {
                Text("Reset")
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Date", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                FilterChip(
                    selected = showAllHistory && selectedCustomDate == null,
                    onClick = {
                        onShowAllHistoryChanged(true)
                        onCustomDateSelected(null)
                    },
                    label = { Text("All History") },
                    leadingIcon = {
                        Icon(Icons.Default.History, contentDescription = null, modifier = Modifier.size(16.dp))
                    }
                )
                if (selectedCustomDate != null) {
                    InputChip(
                        selected = true,
                        onClick = onOpenDatePicker,
                        label = { Text(selectedCustomDate) },
                        leadingIcon = {
                            Icon(Icons.Default.DateRange, contentDescription = null, modifier = Modifier.size(16.dp))
                        },
                        trailingIcon = {
                            IconButton(
                                onClick = { onCustomDateSelected(null) }
                            ) {
                                Icon(Icons.Default.Close, contentDescription = "Clear Custom Date", modifier = Modifier.size(14.dp))
                            }
                        }
                    )
                } else {
                    OutlinedButton(
                        onClick = onOpenDatePicker,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Icon(Icons.Default.DateRange, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Pick Date", style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        }

        if (actorFilterOptions.isNotEmpty()) {
            val actorItems = listOf("All" to "All Users") + actorFilterOptions
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("User", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                com.soumit.technovision.ui.common.AppFilterChipRow(
                    items = actorItems,
                    selectedItem = actorItems.firstOrNull { it.first == selectedActor } ?: actorItems.first(),
                    onItemSelected = { onActorSelected(it.first) },
                    label = { it.second },
                    horizontalSpacing = 6.dp
                )
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Category", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
            com.soumit.technovision.ui.common.AppFilterChipRow(
                items = categories,
                selectedItem = selectedCategory,
                onItemSelected = onCategorySelected,
                label = { it },
                horizontalSpacing = 6.dp
            )
        }

        Button(
            onClick = onDone,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Done")
        }
    }
}



@Preview(name = "Dark Mode", showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
fun ActivityHistoryScreenPreviewDark() {
    TechnoVisionTheme(darkTheme = true) {
        PreviewAdaptiveNavScaffold {
            ActivityHistoryContent(
                uiState = ActivityHistoryUiState(
                    logs = richActivityHistoryPreviewLogs(),
                    userMap = com.soumit.technovision.ui.common.PreviewData.userMap,
                    showAllHistory = true,
                    isLoading = false
                ),
                onBack = {},
                onShowAllHistoryChanged = {},
                onCustomDateSelected = {},
                onTimeSlotSelected = {},
                onCategorySelected = {}
            )
        }
    }
}


@Preview(name = "Filter Dialog - Light", showBackground = true)
@Composable
fun ActivityFilterDialogPreviewLight() {
    TechnoVisionTheme(darkTheme = false) {
        Surface(
            shape = MaterialTheme.shapes.extraLarge,
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            tonalElevation = 6.dp
        ) {
            ActivityFilterDialogContent(
                showAllHistory = true,
                selectedCustomDate = null,
                actorFilterOptions = listOf("u1" to "Soumit", "u2" to "Ananya"),
                selectedActor = "All",
                categories = listOf("All", "Payments", "Attendance", "Students"),
                selectedCategory = "All",
                onShowAllHistoryChanged = {},
                onCustomDateSelected = {},
                onOpenDatePicker = {},
                onActorSelected = {},
                onCategorySelected = {},
                onReset = {},
                onDone = {}
            )
        }
    }
}

@Preview(name = "Filter Dialog - Dark", showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
fun ActivityFilterDialogPreviewDark() {
    TechnoVisionTheme(darkTheme = true) {
        Surface(
            shape = MaterialTheme.shapes.extraLarge,
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            tonalElevation = 6.dp
        ) {
            ActivityFilterDialogContent(
                showAllHistory = true,
                selectedCustomDate = null,
                actorFilterOptions = listOf("u1" to "Soumit", "u2" to "Ananya"),
                selectedActor = "All",
                categories = listOf("All", "Payments", "Attendance", "Students"),
                selectedCategory = "All",
                onShowAllHistoryChanged = {},
                onCustomDateSelected = {},
                onOpenDatePicker = {},
                onActorSelected = {},
                onCategorySelected = {},
                onReset = {},
                onDone = {}
            )
        }
    }
}