package com.soumit.technovision.ui.screens.attendance

import android.content.res.Configuration
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.google.firebase.Timestamp
import com.soumit.technovision.data.model.TeacherAttendanceRequestModel
import com.soumit.technovision.ui.common.AdaptiveTwoPaneLayout
import com.soumit.technovision.ui.common.LocalDeviceUiConfig
import com.soumit.technovision.ui.common.PreviewAdaptiveNavScaffold
import com.soumit.technovision.ui.common.PreviewData
import com.soumit.technovision.ui.common.PreviewNavTab
import com.soumit.technovision.ui.common.TabletAndTvDarkPreviews
import com.soumit.technovision.ui.common.TabletAndTvLightPreviews
import com.soumit.technovision.ui.common.adaptiveScreenPadding
import com.soumit.technovision.ui.common.tvFocusHighlight
import com.soumit.technovision.ui.theme.TechnoVisionTheme
import com.soumit.technovision.util.AttendanceUtils
import java.text.SimpleDateFormat
import java.util.*

@Composable
fun AttendanceRecordScreen(
    onBack: () -> Unit,
    onNavigateToVerify: (() -> Unit)? = null,
    viewModel: AttendanceRecordViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current

    LaunchedEffect(uiState.userMessage) {
        uiState.userMessage?.let { msg ->
            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
            viewModel.clearUserMessage()
        }
    }

    AttendanceRecordContent(
        uiState = uiState,
        onBack = onBack,
        onNavigateToVerify = onNavigateToVerify,
        onMonthChanged = viewModel::onMonthChanged
    )
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun AttendanceRecordContent(
    uiState: AttendanceRecordUiState,
    onBack: () -> Unit,
    onNavigateToVerify: (() -> Unit)? = null,
    onMonthChanged: (Int, Int) -> Unit,
    initialSelectedDayInMonth: Int? = null,
    initialSelectedTeacherFilter: String? = null,
    initialSelectedStatusFilter: String = "All"
) {
    val todayCal = remember { Calendar.getInstance() }
    val todayYear = remember { todayCal.get(Calendar.YEAR) }
    val todayMonth = remember { todayCal.get(Calendar.MONTH) }

    var selectedDayInMonth by rememberSaveable { mutableStateOf(initialSelectedDayInMonth) }
    var selectedTeacherFilter by rememberSaveable { mutableStateOf(initialSelectedTeacherFilter) }
    var selectedStatusFilter by rememberSaveable { mutableStateOf(initialSelectedStatusFilter) }
    val uiConfig = LocalDeviceUiConfig.current
    val gridState = rememberLazyGridState()

    val monthRecords = remember(uiState.requests, uiState.selectedYear, uiState.selectedMonth) {
        uiState.requests.filter { record ->
            val parsed = AttendanceUtils.parseRecordDate(record.date)
            if (parsed != null) {
                parsed.first == uiState.selectedYear && parsed.second == uiState.selectedMonth
            } else if (record.timestamp != null) {
                val c = Calendar.getInstance().apply { time = record.timestamp.toDate() }
                c.get(Calendar.YEAR) == uiState.selectedYear && c.get(Calendar.MONTH) == uiState.selectedMonth
            } else {
                false
            }
        }
    }

    val totalMonthClasses = remember(monthRecords) {
        monthRecords.count { it.status.equals("Verified", ignoreCase = true) }
    }

    val filteredLogRecords = remember(
        monthRecords,
        selectedDayInMonth,
        selectedTeacherFilter,
        selectedStatusFilter,
        uiState.selectedYear,
        uiState.selectedMonth
    ) {
        monthRecords.filter { record ->
            val matchesDay = selectedDayInMonth?.let { day ->
                val parsed = AttendanceUtils.parseRecordDate(record.date)
                if (parsed != null) {
                    parsed.first == uiState.selectedYear &&
                            parsed.second == uiState.selectedMonth &&
                            parsed.third == day
                } else if (record.timestamp != null) {
                    val c = Calendar.getInstance().apply { time = record.timestamp.toDate() }
                    c.get(Calendar.YEAR) == uiState.selectedYear &&
                            c.get(Calendar.MONTH) == uiState.selectedMonth &&
                            c.get(Calendar.DAY_OF_MONTH) == day
                } else false
            } ?: true

            val resolvedTeacher = uiState.userMap[record.teacherId]
                ?: uiState.userMap[record.teacherName]
                ?: record.teacherName.ifBlank { "Faculty Member" }

            val matchesTeacher = selectedTeacherFilter == null ||
                    resolvedTeacher.equals(selectedTeacherFilter, ignoreCase = true) ||
                    record.teacherName.equals(selectedTeacherFilter, ignoreCase = true)

            val matchesStatus = when (selectedStatusFilter) {
                "Verified" -> record.status.equals("Verified", ignoreCase = true)
                "Pending" -> record.status.equals("Pending", ignoreCase = true)
                "Rejected" -> record.status.equals("Rejected", ignoreCase = true)
                else -> true
            }

            matchesDay && matchesTeacher && matchesStatus
        }
    }

    val groupedLogRecords = remember(filteredLogRecords, uiState.selectedYear, uiState.selectedMonth) {
        val dateFormat = SimpleDateFormat("dd MMM yyyy • EEE", Locale.getDefault())
        filteredLogRecords
            .groupBy { record ->
                val parsed = AttendanceUtils.parseRecordDate(record.date)
                when {
                    parsed != null -> Triple(parsed.first, parsed.second, parsed.third)
                    record.timestamp != null -> {
                        val c = Calendar.getInstance().apply { time = record.timestamp.toDate() }
                        Triple(c.get(Calendar.YEAR), c.get(Calendar.MONTH), c.get(Calendar.DAY_OF_MONTH))
                    }
                    else -> null
                }
            }
            .entries
            .sortedByDescending { (ymd, _) ->
                if (ymd != null) ymd.first * 10000 + ymd.second * 100 + ymd.third else Int.MIN_VALUE
            }
            .map { (ymd, records) ->
                val label = if (ymd != null) {
                    val cal = Calendar.getInstance().apply {
                        set(Calendar.YEAR, ymd.first)
                        set(Calendar.MONTH, ymd.second)
                        set(Calendar.DAY_OF_MONTH, ymd.third)
                    }
                    dateFormat.format(cal.time)
                } else {
                    records.firstOrNull()?.date?.ifBlank { "Unknown Date" } ?: "Unknown Date"
                }
                val key = ymd?.let { "${it.first}-${it.second}-${it.third}" } ?: "unknown-$label"
                AttendanceDateGroup(
                    key = key,
                    dateLabel = label,
                    dayInMonth = if (ymd != null && ymd.first == uiState.selectedYear && ymd.second == uiState.selectedMonth) ymd.third else null,
                    records = records
                )
            }
    }

    val selectedMonthDisplayName = remember(uiState.selectedYear, uiState.selectedMonth) {
        val cal = Calendar.getInstance().apply {
            set(Calendar.YEAR, uiState.selectedYear)
            set(Calendar.MONTH, uiState.selectedMonth)
            set(Calendar.DAY_OF_MONTH, 1)
        }
        SimpleDateFormat("MMMM yyyy", Locale.getDefault()).format(cal.time)
    }

    val isCurrentRealMonth = (uiState.selectedYear == todayYear && uiState.selectedMonth == todayMonth)

    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()

    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "Attendance Record",
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.titleLarge
                    )
                },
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
    ) { innerPadding ->
        val monthNavigatorBlock: @Composable () -> Unit = {
            MonthNavigatorCard(
                monthTitle = selectedMonthDisplayName,
                isCurrentMonth = isCurrentRealMonth,
                onPreviousMonth = {
                    selectedDayInMonth = null
                    if (uiState.selectedMonth == 0) {
                        onMonthChanged(uiState.selectedYear - 1, 11)
                    } else {
                        onMonthChanged(uiState.selectedYear, uiState.selectedMonth - 1)
                    }
                },
                onNextMonth = {
                    selectedDayInMonth = null
                    if (uiState.selectedMonth == 11) {
                        onMonthChanged(uiState.selectedYear + 1, 0)
                    } else {
                        onMonthChanged(uiState.selectedYear, uiState.selectedMonth + 1)
                    }
                },
                onResetToCurrentMonth = {
                    selectedDayInMonth = null
                    onMonthChanged(todayYear, todayMonth)
                }
            )
        }

        val distributionCardBlock: @Composable () -> Unit = {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                ),
                shape = RoundedCornerShape(20.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Faculty Class Distribution",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )

                        if (selectedTeacherFilter != null) {
                            TextButton(
                                onClick = { selectedTeacherFilter = null },
                                contentPadding = PaddingValues(horizontal = 8.dp)
                            ) {
                                Icon(Icons.Default.Clear, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Show All")
                            }
                        }
                    }

                    if (uiState.teacherSummaries.isEmpty()) {
                        Text(
                            text = "No faculty data logged yet.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.outline,
                            modifier = Modifier.padding(vertical = 8.dp)
                        )
                    } else {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            for (summary in uiState.teacherSummaries) {
                                val isSelected = selectedTeacherFilter.equals(summary.teacherName, ignoreCase = true)
                                val progress = if (totalMonthClasses > 0) {
                                    summary.monthClassesCount.toFloat() / totalMonthClasses.toFloat()
                                } else 0f

                                Surface(
                                    onClick = {
                                        selectedTeacherFilter = if (isSelected) null else summary.teacherName
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (isSelected) {
                                        MaterialTheme.colorScheme.secondaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.surface
                                    },
                                    border = BorderStroke(
                                        1.dp,
                                        if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .tvFocusHighlight(shape = RoundedCornerShape(12.dp))
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 14.dp, vertical = 10.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                modifier = Modifier.weight(1f)
                                            ) {
                                                if (isSelected) {
                                                    Icon(
                                                        imageVector = Icons.Default.Check,
                                                        contentDescription = null,
                                                        modifier = Modifier.size(16.dp),
                                                        tint = MaterialTheme.colorScheme.primary
                                                    )
                                                }
                                                Text(
                                                    text = summary.teacherName,
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold,
                                                    color = if (isSelected) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurface
                                                )
                                            }

                                            Text(
                                                text = "${summary.monthClassesCount} ${if (summary.monthClassesCount == 1) "class" else "classes"}",
                                                style = MaterialTheme.typography.bodyMedium,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                        }

                                        if (totalMonthClasses > 0) {
                                            LinearProgressIndicator(
                                                progress = { progress },
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .height(4.dp)
                                                    .clip(RoundedCornerShape(2.dp)),
                                                color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.primary.copy(alpha = 0.7f),
                                                trackColor = MaterialTheme.colorScheme.surfaceVariant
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

        val logHeaderBlock: @Composable () -> Unit = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Attendance Log (${filteredLogRecords.size})",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )

                    if (selectedDayInMonth != null || selectedTeacherFilter != null || selectedStatusFilter != "All") {
                        TextButton(
                            onClick = {
                                selectedDayInMonth = null
                                selectedTeacherFilter = null
                                selectedStatusFilter = "All"
                            }
                        ) {
                            Text("Reset Filters")
                        }
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val statuses = listOf("All", "Verified", "Pending", "Rejected")
                    statuses.forEach { status ->
                        val isSelected = selectedStatusFilter == status
                        val chipColor = attendanceStatusColor(status)
                        val isStatusChip = status != "All"
                        FilterChip(
                            selected = isSelected,
                            onClick = { selectedStatusFilter = status },
                            modifier = Modifier.tvFocusHighlight(),
                            label = {
                                Text(
                                    text = status,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = if (isStatusChip) chipColor.copy(alpha = 0.06f) else Color.Transparent,
                                labelColor = if (isStatusChip) chipColor else MaterialTheme.colorScheme.onSurfaceVariant,
                                selectedContainerColor = chipColor.copy(alpha = 0.14f),
                                selectedLabelColor = chipColor
                            ),
                            border = FilterChipDefaults.filterChipBorder(
                                enabled = true,
                                selected = isSelected,
                                borderColor = if (isStatusChip) chipColor.copy(alpha = 0.35f) else MaterialTheme.colorScheme.outlineVariant,
                                selectedBorderColor = chipColor.copy(alpha = 0.55f),
                                borderWidth = 1.dp,
                                selectedBorderWidth = 1.dp
                            )
                        )
                    }

                    if (selectedDayInMonth != null) {
                        SuggestionChip(
                            onClick = { selectedDayInMonth = null },
                            label = {
                                Text("Day: $selectedDayInMonth $selectedMonthDisplayName ✕")
                            }
                        )
                    }

                    if (selectedTeacherFilter != null) {
                        SuggestionChip(
                            onClick = { selectedTeacherFilter = null },
                            label = {
                                Text("Faculty: $selectedTeacherFilter ✕")
                            }
                        )
                    }
                }
            }
        }

        if (uiConfig.isExpanded) {
            AdaptiveTwoPaneLayout(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .adaptiveScreenPadding(compactHorizontal = 16.dp, compactVertical = 16.dp),
                primaryWeight = 0.42f,
                secondaryWeight = 0.58f,
                primaryPane = {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        monthNavigatorBlock()
                        distributionCardBlock()
                    }
                },
                secondaryPane = {
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        logHeaderBlock()
                        LazyVerticalGrid(
                            columns = GridCells.Adaptive(300.dp),
                            state = gridState,
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            if (uiState.isLoading) {
                                item(span = { GridItemSpan(maxLineSpan) }) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 32.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        LoadingIndicator(modifier = Modifier.size(36.dp))
                                    }
                                }
                            } else if (filteredLogRecords.isEmpty()) {
                                item(span = { GridItemSpan(maxLineSpan) }) {
                                    Card(
                                        modifier = Modifier.fillMaxWidth(),
                                        colors = CardDefaults.cardColors(
                                            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
                                        ),
                                        shape = RoundedCornerShape(16.dp)
                                    ) {
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(28.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.EventBusy,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.outline,
                                                modifier = Modifier.size(36.dp)
                                            )
                                            Text(
                                                text = "No Attendance Records",
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.Bold
                                            )
                                            Text(
                                                text = "There are no faculty attendance sessions logged for the selected criteria.",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.outline,
                                                textAlign = TextAlign.Center
                                            )
                                        }
                                    }
                                }
                            } else {
                                items(
                                    items = groupedLogRecords,
                                    key = { it.key },
                                    span = { GridItemSpan(maxLineSpan) },
                                    contentType = { "attendance_date_group" }
                                ) { group ->
                                    DateAttendanceGroupCard(
                                        group = group,
                                        userMap = uiState.userMap,
                                        onDaySelected = { selectedDayInMonth = it },
                                        modifier = Modifier
                                            .animateItem()
                                            .tvFocusHighlight()
                                    )
                                }
                            }
                        }
                    }
                }
            )
        } else {
            LazyVerticalGrid(
                columns = if (uiConfig.isMediumOrWider) GridCells.Adaptive(uiConfig.gridMinCellWidth) else GridCells.Fixed(1),
                state = gridState,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .adaptiveScreenPadding(compactHorizontal = 16.dp, compactVertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    monthNavigatorBlock()
                }
                item(span = { GridItemSpan(maxLineSpan) }) {
                    distributionCardBlock()
                }
                item(span = { GridItemSpan(maxLineSpan) }) {
                    logHeaderBlock()
                }

                if (uiState.isLoading) {
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 32.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            LoadingIndicator(modifier = Modifier.size(36.dp))
                        }
                    }
                } else if (filteredLogRecords.isEmpty()) {
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
                            ),
                            shape = RoundedCornerShape(16.dp)
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(28.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.EventBusy,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.outline,
                                    modifier = Modifier.size(36.dp)
                                )
                                Text(
                                    text = "No Attendance Records",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "There are no faculty attendance sessions logged for the selected criteria.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.outline,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }
                } else {
                    items(
                        items = groupedLogRecords,
                        key = { it.key },
                        span = { GridItemSpan(maxLineSpan) },
                        contentType = { "attendance_date_group" }
                    ) { group ->
                        DateAttendanceGroupCard(
                            group = group,
                            userMap = uiState.userMap,
                            onDaySelected = { selectedDayInMonth = it },
                            modifier = Modifier
                                .animateItem()
                                .tvFocusHighlight()
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun MonthNavigatorCard(
    monthTitle: String,
    isCurrentMonth: Boolean,
    onPreviousMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onResetToCurrentMonth: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            IconButton(onClick = onPreviousMonth) {
                Icon(Icons.Default.ChevronLeft, contentDescription = "Previous Month")
            }

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Text(
                    text = monthTitle,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )

                if (!isCurrentMonth) {
                    Text(
                        text = "Jump to Today",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .clickable(onClick = onResetToCurrentMonth)
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                } else {
                    Text(
                        text = "Current Month",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.outline
                    )
                }
            }

            IconButton(onClick = onNextMonth) {
                Icon(Icons.Default.ChevronRight, contentDescription = "Next Month")
            }
        }
    }
}

@Composable
internal fun attendanceStatusColor(status: String): Color {
    val isDark = isSystemInDarkTheme()
    return when {
        status.equals("Verified", ignoreCase = true) -> if (isDark) Color(0xFF66BB6A) else Color(0xFF2E7D32)
        status.equals("Rejected", ignoreCase = true) -> MaterialTheme.colorScheme.error
        status.equals("Pending", ignoreCase = true) -> if (isDark) Color(0xFFFFB74D) else Color(0xFFEF6C00)
        else -> MaterialTheme.colorScheme.primary
    }
}

@Composable
fun AttendanceLogCard(
    record: TeacherAttendanceRequestModel,
    resolvedTeacherName: String = record.teacherName.ifBlank { "Faculty Member" },
    userMap: Map<String, String> = emptyMap(),
    onDaySelected: ((Int) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val isVerified = record.status.equals("Verified", ignoreCase = true)
    val isRejected = record.status.equals("Rejected", ignoreCase = true)

    val statusColor = attendanceStatusColor(
        when {
            isVerified -> "Verified"
            isRejected -> "Rejected"
            else -> "Pending"
        }
    )

    val metadataText = remember(record.status, record.verifiedBy, record.rejectedBy, record.timestamp, userMap) {
        val loggedTime = record.timestamp?.let {
            SimpleDateFormat("h:mm a", Locale.getDefault()).format(it.toDate())
        }
        when {
            isVerified && record.verifiedBy.isNotBlank() -> {
                val admin = AttendanceUtils.resolveAdminName(record.verifiedBy, userMap)
                "Verified by $admin"
            }
            isRejected && record.rejectedBy.isNotBlank() -> {
                val admin = AttendanceUtils.resolveAdminName(record.rejectedBy, userMap)
                "Rejected by $admin"
            }
            !isVerified && !isRejected -> {
                if (loggedTime != null) "Logged $loggedTime" else "Awaiting verification"
            }
            else -> loggedTime?.let { "Logged $it" }
        }
    }

    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        border = BorderStroke(
            1.dp,
            when {
                isVerified -> statusColor.copy(alpha = 0.28f)
                isRejected -> statusColor.copy(alpha = 0.25f)
                else -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
            }
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(1.dp)
                ) {
                    Text(
                        text = resolvedTeacherName,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (metadataText != null) {
                        Text(
                            text = metadataText,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.outline,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Spacer(modifier = Modifier.width(8.dp))

                Surface(
                    color = statusColor.copy(alpha = 0.12f),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, statusColor.copy(alpha = 0.35f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = when {
                                isVerified -> Icons.Default.CheckCircle
                                isRejected -> Icons.Default.Cancel
                                else -> Icons.Default.HourglassTop
                            },
                            contentDescription = null,
                            tint = statusColor,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = record.status,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = statusColor
                        )
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Default.Schedule,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = record.timeSlot,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                val parsedCalendar = remember(record.date, record.timestamp) {
                    AttendanceUtils.parseRecordDate(record.date)?.let { (y, m, d) ->
                        Calendar.getInstance().apply {
                            set(y, m, d, 0, 0, 0)
                            set(Calendar.MILLISECOND, 0)
                        }
                    } ?: record.timestamp?.let {
                        Calendar.getInstance().apply { time = it.toDate() }
                    }
                }
                val dayNumber = parsedCalendar?.get(Calendar.DAY_OF_MONTH)
                val dateDisplayText = remember(parsedCalendar, record.date) {
                    parsedCalendar?.let {
                        SimpleDateFormat("EEEE, d MMM", Locale.getDefault()).format(it.time)
                    } ?: record.date
                }

                if (dayNumber != null && onDaySelected != null) {
                    Surface(
                        shape = RoundedCornerShape(7.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
                        modifier = Modifier
                            .clip(RoundedCornerShape(7.dp))
                            .clickable { onDaySelected(dayNumber) }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.CalendarToday,
                                contentDescription = "Filter by date",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(12.dp)
                            )
                            Text(
                                text = dateDisplayText,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                } else {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.CalendarToday,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.outline,
                            modifier = Modifier.size(12.dp)
                        )
                        Text(
                            text = dateDisplayText,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.outline,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Preview(name = "Populated - Light Mode", showBackground = true)
@Preview(name = "Populated - Dark Mode", uiMode = Configuration.UI_MODE_NIGHT_YES, showBackground = true)
@TabletAndTvLightPreviews
@TabletAndTvDarkPreviews
@Composable
fun AttendanceRecordScreenPreview() {
    TechnoVisionTheme {
        PreviewAdaptiveNavScaffold(selectedTab = PreviewNavTab.ATTENDANCE) {
            AttendanceRecordContent(
                uiState = AttendanceRecordUiState(
                    requests = PreviewData.teacherAttendanceRequests,
                    userMap = PreviewData.userMap,
                    selectedYear = 2026,
                    selectedMonth = Calendar.NOVEMBER,
                    isLoading = false
                ),
                onBack = {},
                onMonthChanged = { _, _ -> }
            )
        }
    }
}

@Preview(name = "18 Nov 2026 - Light", showBackground = true)
@Preview(name = "18 Nov 2026 - Dark", uiMode = Configuration.UI_MODE_NIGHT_YES, showBackground = true)
@Composable
fun AttendanceRecordNov18Preview() {
    val now = Timestamp(Date())
    val nov18Requests = PreviewData.teacherAttendanceRequests + listOf(
        TeacherAttendanceRequestModel(
            id = "nov18_1",
            teacherId = "staff_faculty_01",
            teacherName = "Soumit Das",
            date = "18-11-2026",
            timeSlot = "9:00 AM - 11:00 AM",
            status = "Verified",
            verifiedBy = "Bishal Sha",
            timestamp = now
        ),
        TeacherAttendanceRequestModel(
            id = "nov18_2",
            teacherId = "staff_faculty_01",
            teacherName = "Soumit Das",
            date = "18-11-2026",
            timeSlot = "4:00 PM - 6:00 PM",
            status = "Verified",
            verifiedBy = "Bishal Sha",
            timestamp = now
        ),
        TeacherAttendanceRequestModel(
            id = "nov18_3",
            teacherId = "staff_faculty_02",
            teacherName = "Rinki Das",
            date = "18-11-2026",
            timeSlot = "11:00 AM - 1:00 PM",
            status = "Pending",
            timestamp = now
        ),
        TeacherAttendanceRequestModel(
            id = "nov18_4",
            teacherId = "staff_faculty_03",
            teacherName = "Dr. Subhashis Chatterjee",
            date = "18-11-2026",
            timeSlot = "2:00 PM - 4:00 PM",
            status = "Rejected",
            rejectedBy = "Bishal Sha",
            timestamp = now
        )
    )
    TechnoVisionTheme {
        PreviewAdaptiveNavScaffold(selectedTab = PreviewNavTab.ATTENDANCE) {
            AttendanceRecordContent(
                uiState = AttendanceRecordUiState(
                    requests = nov18Requests,
                    userMap = PreviewData.userMap,
                    selectedYear = 2026,
                    selectedMonth = Calendar.NOVEMBER,
                    isLoading = false
                ),
                onBack = {},
                onMonthChanged = { _, _ -> },
                initialSelectedDayInMonth = 18
            )
        }
    }
}

@Preview(name = "Filtered State - Light", showBackground = true)
@Preview(name = "Filtered State - Dark", uiMode = Configuration.UI_MODE_NIGHT_YES, showBackground = true)
@Composable
fun AttendanceRecordFilteredPreview() {
    TechnoVisionTheme {
        PreviewAdaptiveNavScaffold(selectedTab = PreviewNavTab.ATTENDANCE) {
            AttendanceRecordContent(
                uiState = AttendanceRecordUiState(
                    requests = PreviewData.teacherAttendanceRequests,
                    userMap = PreviewData.userMap,
                    selectedYear = 2026,
                    selectedMonth = Calendar.NOVEMBER,
                    isLoading = false
                ),
                onBack = {},
                onMonthChanged = { _, _ -> },
                initialSelectedDayInMonth = 18,
                initialSelectedTeacherFilter = PreviewData.facultyStaff1.fullName,
                initialSelectedStatusFilter = "Verified"
            )
        }
    }
}

@Preview(name = "Past Month & Empty - Light", showBackground = true)
@Preview(name = "Past Month & Empty - Dark", uiMode = Configuration.UI_MODE_NIGHT_YES, showBackground = true)
@Composable
fun AttendanceRecordEmptyPreview() {
    TechnoVisionTheme {
        PreviewAdaptiveNavScaffold(selectedTab = PreviewNavTab.ATTENDANCE) {
            AttendanceRecordContent(
                uiState = AttendanceRecordUiState(
                    requests = emptyList(),
                    userMap = PreviewData.userMap,
                    selectedYear = 2026,
                    selectedMonth = Calendar.AUGUST,
                    isLoading = false
                ),
                onBack = {},
                onMonthChanged = { _, _ -> }
            )
        }
    }
}

@Preview(name = "Loading State", showBackground = true)
@Composable
fun AttendanceRecordLoadingPreview() {
    TechnoVisionTheme {
        PreviewAdaptiveNavScaffold(selectedTab = PreviewNavTab.ATTENDANCE) {
            AttendanceRecordContent(
                uiState = AttendanceRecordUiState(
                    requests = emptyList(),
                    userMap = PreviewData.userMap,
                    selectedYear = 2026,
                    selectedMonth = Calendar.NOVEMBER,
                    isLoading = true
                ),
                onBack = {},
                onMonthChanged = { _, _ -> }
            )
        }
    }
}

@Preview(name = "Month Navigator Card - Light", showBackground = true)
@Preview(name = "Month Navigator Card - Dark", uiMode = Configuration.UI_MODE_NIGHT_YES, showBackground = true)
@Composable
fun MonthNavigatorCardPreview() {
    TechnoVisionTheme {
        Surface(color = MaterialTheme.colorScheme.background) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                MonthNavigatorCard(
                    monthTitle = "December 2026",
                    isCurrentMonth = true,
                    onPreviousMonth = {},
                    onNextMonth = {},
                    onResetToCurrentMonth = {}
                )
                MonthNavigatorCard(
                    monthTitle = "November 2026",
                    isCurrentMonth = false,
                    onPreviousMonth = {},
                    onNextMonth = {},
                    onResetToCurrentMonth = {}
                )
            }
        }
    }
}

@Preview(name = "Log Card Variants - Light", showBackground = true)
@Preview(name = "Log Card Variants - Dark", uiMode = Configuration.UI_MODE_NIGHT_YES, showBackground = true)
@Composable
fun AttendanceLogCardVariantsPreview() {
    TechnoVisionTheme {
        Surface(color = MaterialTheme.colorScheme.background) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                AttendanceLogCard(
                    record = PreviewData.teacherAttendanceRequests[0],
                    resolvedTeacherName = "Soumit Das",
                    userMap = PreviewData.userMap,
                    onDaySelected = {}
                )
                AttendanceLogCard(
                    record = TeacherAttendanceRequestModel(
                        id = "preview_pending",
                        teacherId = "staff_faculty_02",
                        teacherName = "Rinki Das",
                        date = "18-11-2026",
                        timeSlot = "11:00 AM - 1:00 PM",
                        status = "Pending",
                        timestamp = Timestamp(Date())
                    ),
                    resolvedTeacherName = "Rinki Das",
                    userMap = PreviewData.userMap,
                    onDaySelected = {}
                )
                AttendanceLogCard(
                    record = TeacherAttendanceRequestModel(
                        id = "preview_rejected",
                        teacherId = "staff_faculty_03",
                        teacherName = "Dr. Subhashis Chatterjee Roy Choudhury",
                        date = "10-11-2026",
                        timeSlot = "5:00 PM - 7:00 PM",
                        status = "Rejected",
                        rejectedBy = "Bishal Sha"
                    ),
                    resolvedTeacherName = "Dr. Subhashis Chatterjee Roy Choudhury",
                    userMap = PreviewData.userMap,
                    onDaySelected = null
                )
            }
        }
    }
}

private data class AttendanceDateGroup(
    val key: String,
    val dateLabel: String,
    val dayInMonth: Int?,
    val records: List<TeacherAttendanceRequestModel>
)

internal fun parseTimeSlotStartMinutes(timeSlot: String): Int {
    val startPart = timeSlot.substringBefore("-").trim()
    val match = Regex("""^(\d{1,2}):(\d{2})\s*(AM|PM)$""", RegexOption.IGNORE_CASE).find(startPart)
        ?: return Int.MAX_VALUE
    var hour = match.groupValues[1].toIntOrNull() ?: return Int.MAX_VALUE
    val minute = match.groupValues[2].toIntOrNull() ?: return Int.MAX_VALUE
    val isPm = match.groupValues[3].equals("PM", ignoreCase = true)
    if (isPm && hour < 12) hour += 12
    if (!isPm && hour == 12) hour = 0
    return hour * 60 + minute
}

@Composable
private fun DateAttendanceGroupCard(
    group: AttendanceDateGroup,
    userMap: Map<String, String>,
    onDaySelected: ((Int) -> Unit)?,
    modifier: Modifier = Modifier
) {
    val verifiedCount = group.records.count { it.status.equals("Verified", ignoreCase = true) }
    val pendingCount = group.records.count { it.status.equals("Pending", ignoreCase = true) }
    val rejectedCount = group.records.count { it.status.equals("Rejected", ignoreCase = true) }

    val teacherGroups = remember(group.records, userMap) {
        group.records
            .groupBy { record ->
                userMap[record.teacherId]
                    ?: userMap[record.teacherName]
                    ?: record.teacherName.ifBlank { "Faculty Member" }
            }
            .entries
            .sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.key })
            .map { (teacherName, sessions) ->
                teacherName to sessions.sortedWith(
                    compareBy<TeacherAttendanceRequestModel> { parseTimeSlotStartMinutes(it.timeSlot) }
                        .thenBy { it.timestamp?.seconds ?: Long.MAX_VALUE }
                        .thenBy { it.timeSlot }
                )
            }
    }

    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .then(
                        if (onDaySelected != null && group.dayInMonth != null) {
                            Modifier.clickable { onDaySelected(group.dayInMonth) }
                        } else {
                            Modifier
                        }
                    )
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = group.dateLabel,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = buildString {
                            append("${group.records.size} ${if (group.records.size == 1) "session" else "sessions"}")
                            if (verifiedCount > 0) append(" • $verifiedCount Verified")
                            if (pendingCount > 0) append(" • $pendingCount Pending")
                            if (rejectedCount > 0) append(" • $rejectedCount Rejected")
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

            teacherGroups.forEachIndexed { index, (teacherName, sessions) ->
                TeacherDayGroupSection(
                    teacherName = teacherName,
                    sessions = sessions,
                    userMap = userMap
                )
                if (index < teacherGroups.lastIndex) {
                    HorizontalDivider(
                        modifier = Modifier.padding(horizontal = 14.dp),
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
                    )
                }
            }
        }
    }
}

@Composable
private fun TeacherDayGroupSection(
    teacherName: String,
    sessions: List<TeacherAttendanceRequestModel>,
    userMap: Map<String, String>
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = teacherName,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false)
            )
            if (sessions.size > 1) {
                Text(
                    text = "• ${sessions.size} sessions",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        sessions.forEach { record ->
            AttendanceSessionInlineRow(
                record = record,
                userMap = userMap
            )
        }
    }
}

@Composable
private fun AttendanceSessionInlineRow(
    record: TeacherAttendanceRequestModel,
    userMap: Map<String, String>
) {
    val isVerified = record.status.equals("Verified", ignoreCase = true)
    val isRejected = record.status.equals("Rejected", ignoreCase = true)
    val statusColor = attendanceStatusColor(record.status)

    val metadataText = remember(record.status, record.verifiedBy, record.rejectedBy, record.timestamp, userMap) {
        val loggedTime = if (isVerified) {
            null
        } else {
            record.timestamp?.let {
                SimpleDateFormat("h:mm a", Locale.getDefault()).format(it.toDate())
            }
        }
        val actionText = when {
            isVerified && record.verifiedBy.isNotBlank() -> {
                val admin = AttendanceUtils.resolveAdminName(record.verifiedBy, userMap)
                "Verified by $admin"
            }
            isRejected && record.rejectedBy.isNotBlank() -> {
                val admin = AttendanceUtils.resolveAdminName(record.rejectedBy, userMap)
                "Rejected by $admin"
            }
            else -> null
        }
        when {
            actionText != null && loggedTime != null -> "$actionText • Logged $loggedTime"
            actionText != null -> actionText
            loggedTime != null -> "Logged $loggedTime"
            !isVerified && !isRejected -> "Awaiting verification"
            else -> null
        }
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = record.timeSlot,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            softWrap = false
        )
        if (metadataText != null) {
            Text(
                text = metadataText,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.outline,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.End,
                modifier = Modifier.weight(1f)
            )
        } else {
            Spacer(modifier = Modifier.weight(1f))
        }
        Surface(
            color = statusColor.copy(alpha = 0.14f),
            shape = RoundedCornerShape(999.dp)
        ) {
            Text(
                text = record.status,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = statusColor,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
            )
        }
    }
}

@Preview(name = "Date Group Card - Light", showBackground = true)
@Preview(name = "Date Group Card - Dark", uiMode = Configuration.UI_MODE_NIGHT_YES, showBackground = true)
@Composable
fun DateAttendanceGroupCardPreview() {
    val sampleGroup = AttendanceDateGroup(
        key = "2026-10-18",
        dateLabel = "18 Nov 2026 • Wed",
        dayInMonth = 18,
        records = listOf(
            TeacherAttendanceRequestModel(
                id = "opt_1",
                teacherId = "staff_faculty_01",
                teacherName = "Soumit Das",
                date = "18-11-2026",
                timeSlot = "9:00 AM - 11:00 AM",
                status = "Verified",
                verifiedBy = "Bishal Sha",
                timestamp = Timestamp(Date())
            ),
            TeacherAttendanceRequestModel(
                id = "opt_1b",
                teacherId = "staff_faculty_01",
                teacherName = "Soumit Das",
                date = "18-11-2026",
                timeSlot = "4:00 PM - 6:00 PM",
                status = "Verified",
                verifiedBy = "Bishal Sha",
                timestamp = Timestamp(Date())
            ),
            TeacherAttendanceRequestModel(
                id = "opt_2",
                teacherId = "staff_faculty_02",
                teacherName = "Rinki Das",
                date = "18-11-2026",
                timeSlot = "11:00 AM - 1:00 PM",
                status = "Pending",
                timestamp = Timestamp(Date())
            ),
            TeacherAttendanceRequestModel(
                id = "opt_3",
                teacherId = "staff_faculty_03",
                teacherName = "Dr. Subhashis Chatterjee",
                date = "18-11-2026",
                timeSlot = "2:00 PM - 4:00 PM",
                status = "Rejected",
                rejectedBy = "Bishal Sha",
                timestamp = Timestamp(Date())
            )
        )
    )
    val sampleGroupPrev = AttendanceDateGroup(
        key = "2026-10-17",
        dateLabel = "17 Nov 2026 • Tue",
        dayInMonth = 17,
        records = listOf(
            TeacherAttendanceRequestModel(
                id = "opt_4",
                teacherId = "staff_faculty_02",
                teacherName = "Rinki Das",
                date = "17-11-2026",
                timeSlot = "10:00 AM - 12:00 PM",
                status = "Verified",
                verifiedBy = "Bishal Sha",
                timestamp = Timestamp(Date())
            ),
            TeacherAttendanceRequestModel(
                id = "opt_5",
                teacherId = "staff_faculty_02",
                teacherName = "Rinki Das",
                date = "17-11-2026",
                timeSlot = "2:00 PM - 4:00 PM",
                status = "Pending",
                timestamp = Timestamp(Date())
            ),
            TeacherAttendanceRequestModel(
                id = "opt_6",
                teacherId = "staff_faculty_01",
                teacherName = "Soumit Das",
                date = "17-11-2026",
                timeSlot = "4:00 PM - 6:00 PM",
                status = "Verified",
                verifiedBy = "Bishal Sha",
                timestamp = Timestamp(Date())
            )
        )
    )
    TechnoVisionTheme {
        Surface(color = MaterialTheme.colorScheme.background) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                DateAttendanceGroupCard(
                    group = sampleGroup,
                    userMap = PreviewData.userMap,
                    onDaySelected = {}
                )
                DateAttendanceGroupCard(
                    group = sampleGroupPrev,
                    userMap = PreviewData.userMap,
                    onDaySelected = {}
                )
            }
        }
    }
}
