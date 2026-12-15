package com.soumit.technovision.ui.screens.activityhistory

import android.content.res.Configuration
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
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
import com.soumit.technovision.ui.common.TabletAndTvDarkPreviews
import com.soumit.technovision.ui.common.TabletAndTvLightPreviews
import com.soumit.technovision.ui.common.adaptiveScreenPadding
import com.soumit.technovision.ui.common.tvFocusHighlight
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
        onCategorySelected = viewModel::setSelectedCategory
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
    onCategorySelected: (String) -> Unit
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
        val datePickerState = rememberDatePickerState(
            initialSelectedDateMillis = System.currentTimeMillis()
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

    val filteredLogs = remember(
        uiState.logs,
        logDates,
        uiState.showAllHistory,
        uiState.selectedCustomDate,
        uiState.selectedTimeSlot,
        uiState.selectedCategory,
        todayDateStr
    ) {
        uiState.logs.filter { log ->
            val logDate = logDates[log.id].orEmpty()

            val matchesDate = when {
                uiState.selectedCustomDate != null -> logDate == uiState.selectedCustomDate
                uiState.showAllHistory -> true
                else -> logDate == todayDateStr
            }

            val matchesSlot = uiState.selectedTimeSlot == "All Slots" ||
                log.details.contains(uiState.selectedTimeSlot, ignoreCase = true) ||
                log.action.contains(uiState.selectedTimeSlot, ignoreCase = true)

            val matchesCategory = when (uiState.selectedCategory) {
                "Attendance" -> log.action.contains("Attendance", ignoreCase = true)
                "Students" -> log.action.contains("Student", ignoreCase = true)
                "Payments" -> log.action.contains("Payment", ignoreCase = true) || log.action.contains("Fee", ignoreCase = true)
                "Staff" -> log.action.contains("Staff", ignoreCase = true)
                else -> true
            }

            matchesDate && matchesSlot && matchesCategory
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

    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()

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
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                FilterChip(
                    selected = !uiState.showAllHistory && uiState.selectedCustomDate == null,
                    onClick = {
                        onShowAllHistoryChanged(false)
                        onCustomDateSelected(null)
                    },
                    modifier = Modifier.tvFocusHighlight(),
                    label = { Text("Today ($todayLogsCount)") },
                    leadingIcon = {
                        Icon(
                            Icons.Default.Today,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                )

                FilterChip(
                    selected = uiState.showAllHistory && uiState.selectedCustomDate == null,
                    onClick = {
                        onShowAllHistoryChanged(true)
                        onCustomDateSelected(null)
                    },
                    modifier = Modifier.tvFocusHighlight(),
                    label = { Text("All History") },
                    leadingIcon = {
                        Icon(
                            Icons.Default.History,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                )

                if (uiState.selectedCustomDate != null) {
                    InputChip(
                        selected = true,
                        onClick = { showDatePicker = true },
                        modifier = Modifier.tvFocusHighlight(),
                        label = { Text(uiState.selectedCustomDate) },
                        leadingIcon = {
                            Icon(
                                Icons.Default.DateRange,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        trailingIcon = {
                            IconButton(
                                onClick = { onCustomDateSelected(null) },
                                modifier = Modifier.size(16.dp)
                            ) {
                                Icon(
                                    Icons.Default.Close,
                                    contentDescription = "Clear Custom Date",
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        }
                    )
                } else {
                    OutlinedButton(
                        onClick = { showDatePicker = true },
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        modifier = Modifier.tvFocusHighlight()
                    ) {
                        Icon(
                            Icons.Default.DateRange,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Pick Date", style = MaterialTheme.typography.labelMedium)
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "Filter by Class Slot",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.outline,
                    fontWeight = FontWeight.SemiBold
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    classTimeSlots.forEach { slot ->
                        FilterChip(
                            selected = uiState.selectedTimeSlot == slot,
                            onClick = { onTimeSlotSelected(slot) },
                            label = { Text(slot, style = MaterialTheme.typography.labelSmall) },
                            modifier = Modifier.tvFocusHighlight()
                        )
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                categories.forEach { category ->
                    FilterChip(
                        selected = uiState.selectedCategory == category,
                        onClick = { onCategorySelected(category) },
                        label = { Text(category) },
                        modifier = Modifier.tvFocusHighlight()
                    )
                }
            }

            val isFilterActive = uiState.selectedTimeSlot != "All Slots" || uiState.selectedCategory != "All" || uiState.selectedCustomDate != null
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
                    verticalArrangement = Arrangement.spacedBy(10.dp),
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
                                    color = MaterialTheme.colorScheme.surfaceVariant,
                                    shape = MaterialTheme.shapes.small,
                                    modifier = Modifier.fillMaxWidth().padding(top = 4.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = friendlyHeader,
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Text(
                                            text = "${logsForDate.size} event${if (logsForDate.size > 1) "s" else ""}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.outline
                                        )
                                    }
                                }
                            }
                            items(logsForDate, key = { it.id }, contentType = { "system_log_item" }) { log ->
                                LogCard(
                                    log = log,
                                    userMap = uiState.userMap,
                                    modifier = Modifier
                                        .animateItem()
                                        .tvFocusHighlight()
                                )
                            }
                        }
                    } else {
                        items(filteredLogs, key = { it.id }, contentType = { "system_log_item" }) { log ->
                            LogCard(
                                log = log,
                                userMap = uiState.userMap,
                                modifier = Modifier
                                    .animateItem()
                                    .tvFocusHighlight()
                            )
                        }

                        if (!uiState.showAllHistory && uiState.selectedCustomDate == null && olderLogsCount > 0) {
                            item(key = "show_all_history_bottom_btn", span = { GridItemSpan(maxLineSpan) }) {
                                OutlinedCard(
                                    onClick = { onShowAllHistoryChanged(true) },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 8.dp)
                                        .tvFocusHighlight(),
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
    modifier: Modifier = Modifier
) {
    val formattedTime = remember(log.timestamp) {
        if (log.timestamp != null) {
            val sdf = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.US)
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
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    color = actionColor.copy(alpha = 0.12f),
                    shape = MaterialTheme.shapes.small
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = actionIcon,
                            contentDescription = null,
                            modifier = Modifier.size(14.dp),
                            tint = actionColor
                        )
                        Text(
                            text = log.action,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = actionColor
                        )
                    }
                }

                Text(
                    text = formattedTime,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.outline
                )
            }

            if (matchedSlot != null) {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
                    shape = MaterialTheme.shapes.extraSmall
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Schedule,
                            contentDescription = null,
                            modifier = Modifier.size(12.dp),
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = matchedSlot,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }
            }

            Text(
                text = log.details,
                style = MaterialTheme.typography.bodyMedium
            )

            if (log.performedBy.isNotBlank()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.AccountCircle,
                        contentDescription = null,
                        modifier = Modifier.size(14.dp),
                        tint = MaterialTheme.colorScheme.outline
                    )
                    Text(
                        text = "By: $displayName",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.outline
                    )
                }
            }
        }
    }
}

@Preview(name = "Light Mode", showBackground = true)
@TabletAndTvLightPreviews
@Composable
fun ActivityHistoryScreenPreviewLight() {
    TechnoVisionTheme(darkTheme = false) {
        PreviewAdaptiveNavScaffold {
            ActivityHistoryContent(
                uiState = ActivityHistoryUiState(
                    logs = com.soumit.technovision.ui.common.PreviewData.systemLogs,
                    userMap = com.soumit.technovision.ui.common.PreviewData.userMap,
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

@Preview(name = "Dark Mode", showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@TabletAndTvDarkPreviews
@Composable
fun ActivityHistoryScreenPreviewDark() {
    TechnoVisionTheme(darkTheme = true) {
        PreviewAdaptiveNavScaffold {
            ActivityHistoryContent(
                uiState = ActivityHistoryUiState(
                    logs = com.soumit.technovision.ui.common.PreviewData.systemLogs,
                    userMap = com.soumit.technovision.ui.common.PreviewData.userMap,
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
