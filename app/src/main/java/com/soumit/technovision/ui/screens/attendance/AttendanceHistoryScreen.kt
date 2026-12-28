@file:Suppress("UNCHECKED_CAST")

package com.soumit.technovision.ui.screens.attendance

import android.content.res.Configuration
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.soumit.technovision.data.model.AttendanceRecordModel
import com.soumit.technovision.ui.common.AdaptiveTwoPaneLayout
import com.soumit.technovision.ui.common.LocalDeviceUiConfig
import com.soumit.technovision.ui.common.PreviewAdaptiveNavScaffold
import com.soumit.technovision.ui.common.PreviewNavTab
import com.soumit.technovision.ui.common.adaptiveScreenPadding
import com.soumit.technovision.ui.theme.TechnoVisionTheme
import com.soumit.technovision.util.AttendanceUtils
import java.time.LocalDate

private fun parseDateForSorting(dateStr: String): LocalDate = AttendanceUtils.parseDateForSorting(dateStr)
private fun formatDateHeading(dateStr: String): String = AttendanceUtils.formatDateHeading(dateStr)
internal fun resolveTeacherName(
    record: AttendanceRecordModel,
    userMap: Map<String, String>,
    teacherAttendanceMap: Map<String, String> = emptyMap(),
    fallbackTeacherMap: Map<String, String> = emptyMap()
): String = AttendanceUtils.resolveTeacherName(record, userMap, teacherAttendanceMap, fallbackTeacherMap)

@Composable
fun AttendanceHistoryScreen(
    onBack: () -> Unit,
    viewModel: AttendanceHistoryViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    AttendanceHistoryContent(
        uiState = uiState,
        onSearchQueryChange = viewModel::onSearchQueryChanged,
        onBack = onBack,
        onOpenDetail = viewModel::openDetail,
        onCloseDetail = viewModel::closeDetail
    )
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun AttendanceHistoryContent(
    uiState: AttendanceHistoryUiState,
    onSearchQueryChange: (String) -> Unit = {},
    onBack: () -> Unit,
    onOpenDetail: (AttendanceRecordModel) -> Unit,
    onCloseDetail: () -> Unit
) {
    val groupedRecordsByDate = remember(uiState.filteredGroupedRecords, uiState.attendanceRecords, uiState.searchQuery) {
        if (uiState.filteredGroupedRecords.isNotEmpty() || uiState.searchQuery.isNotBlank()) {
            uiState.filteredGroupedRecords
        } else {
            uiState.attendanceRecords.groupBy { it.date }
                .toList()
                .sortedByDescending { parseDateForSorting(it.first) }
        }
    }
    val totalFilteredCount = remember(groupedRecordsByDate) {
        groupedRecordsByDate.sumOf { it.second.size }
    }
    val uiConfig = LocalDeviceUiConfig.current
    val gridState = rememberLazyGridState()
    val scrollBehavior = TopAppBarDefaults.enterAlwaysScrollBehavior()
    var isSearchActive by androidx.compose.runtime.saveable.rememberSaveable {
        mutableStateOf(uiState.searchQuery.isNotBlank())
    }

    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            TopAppBar(
                title = {
                    com.soumit.technovision.ui.common.TopBarSearchTitle(
                        title = "Attendance History",
                        isSearchActive = isSearchActive,
                        query = uiState.searchQuery,
                        onQueryChange = onSearchQueryChange,
                        placeholder = "Search by date, slot, faculty, or student..."
                    )
                },
                navigationIcon = {
                    IconButton(onClick = {
                        if (isSearchActive) {
                            onSearchQueryChange("")
                            isSearchActive = false
                        } else {
                            onBack()
                        }
                    }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    com.soumit.technovision.ui.common.TopBarSearchAction(
                        isSearchActive = isSearchActive,
                        query = uiState.searchQuery,
                        onQueryChange = onSearchQueryChange,
                        onSearchActiveChange = { isSearchActive = it }
                    )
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
                .adaptiveScreenPadding(compactHorizontal = 16.dp, compactVertical = 12.dp)
        ) {

            /*Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Past Session Records",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )

                /*if (totalFilteredCount > 0) {
                    Text(
                        text = "$totalFilteredCount Sessions Logged",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.outline
                    )
                }*/
            }*/

            if (uiState.isLoading && uiState.attendanceRecords.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    LoadingIndicator()
                }
            } else if (totalFilteredCount == 0) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        text = if (uiState.searchQuery.isNotBlank()) "No matching session logs found." else "No attendance history logged yet.",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.outline
                    )
                }
            } else {
                val activePaneRecord = uiState.selectedRecord
                    ?: groupedRecordsByDate.firstOrNull()?.second?.firstOrNull()

                AdaptiveTwoPaneLayout(
                    primaryWeight = 0.52f,
                    secondaryWeight = 0.48f,
                    primaryPane = {
                        LazyVerticalGrid(
                            columns = if (uiConfig.isMediumOrWider && !uiConfig.isExpanded) {
                                GridCells.Adaptive(uiConfig.gridMinCellWidth)
                            } else {
                                GridCells.Fixed(1)
                            },
                            state = gridState,
                            verticalArrangement = Arrangement.spacedBy(16.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            items(
                                groupedRecordsByDate,
                                key = { (date, _) -> date },
                                contentType = { "attendance_group" }
                            ) { (dateStr, dateRecords) ->
                                DateAttendanceGroupCard(
                                    dateStr = dateStr,
                                    records = dateRecords,
                                    userMap = uiState.userMap,
                                    teacherAttendanceMap = uiState.teacherAttendanceMap,
                                    fallbackTeacherMap = uiState.fallbackTeacherMap,
                                    onRecordClick = onOpenDetail,
                                    modifier = Modifier.animateItem()
                                )
                            }

                            item(span = { GridItemSpan(maxLineSpan) }) {
                                Spacer(modifier = Modifier.height(16.dp))
                            }
                        }
                    },
                    secondaryPane = {
                        if (activePaneRecord != null) {
                            AttendanceDetailInlineCard(
                                record = activePaneRecord,
                                uiState = uiState,
                                onClearSelection = if (uiState.selectedRecord != null) onCloseDetail else null
                            )
                        } else {
                            Card(
                                modifier = Modifier.fillMaxSize(),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
                            ) {
                                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                    Text(
                                        text = "Select a session to view attendance details.",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.outline
                                    )
                                }
                            }
                        }
                    }
                )
            }
        }
    }

    // Detail Dialog on Compact/Medium screens
    if (!uiConfig.isExpanded && uiState.selectedRecord != null) {
        androidx.compose.ui.window.Dialog(
            onDismissRequest = onCloseDetail
        ) {
            AttendanceDetailDialogContent(
                record = uiState.selectedRecord,
                uiState = uiState,
                onClose = onCloseDetail
            )
        }
    }
}

@Composable
private fun AttendanceDetailInlineCard(
    record: AttendanceRecordModel,
    uiState: AttendanceHistoryUiState,
    onClearSelection: (() -> Unit)?
) {
    val detailTeacherName = remember(record, uiState.userMap, uiState.teacherAttendanceMap, uiState.fallbackTeacherMap) {
        resolveTeacherName(record, uiState.userMap, uiState.teacherAttendanceMap, uiState.fallbackTeacherMap)
    }

    Card(
        modifier = Modifier.fillMaxSize(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(20.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "Attendance Details",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "$detailTeacherName • ${record.date} • ${record.timeSlot}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (onClearSelection != null) {
                    IconButton(onClick = onClearSelection) {
                        Icon(Icons.Default.Close, contentDescription = "Reset selection")
                    }
                }
            }

            AttendanceDetailBody(
                record = record,
                uiState = uiState,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun AttendanceDetailBody(
    record: AttendanceRecordModel,
    uiState: AttendanceHistoryUiState,
    modifier: Modifier = Modifier
) {
    val additionalIdsSet = remember(record.additionalStudentIds) {
        record.additionalStudentIds.toSet()
    }
    val presentStudents = remember(record, uiState.studentsMap, additionalIdsSet) {
        record.presentStudentIds.map { id ->
            Triple(id, uiState.studentsMap[id]?.fullName ?: id, id in additionalIdsSet)
        }
    }
    val absentNames = remember(record.absentStudentIds, uiState.studentsMap) {
        record.absentStudentIds.map { id ->
            uiState.studentsMap[id]?.fullName ?: id
        }
    }

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = "Present (${presentStudents.size})",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )

            if (presentStudents.isEmpty()) {
                Text(
                    text = "No students recorded as present.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.outline
                )
            } else {
                presentStudents.forEach { (_, name, isOutOfSchedule) ->
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.CheckCircle,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = name,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            if (isOutOfSchedule) {
                                Surface(
                                    color = MaterialTheme.colorScheme.tertiaryContainer,
                                    shape = MaterialTheme.shapes.extraSmall
                                ) {
                                    Text(
                                        text = "Out of Schedule",
                                        style = MaterialTheme.typography.labelSmall,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                        color = MaterialTheme.colorScheme.onTertiaryContainer,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        if (absentNames.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Absent (${absentNames.size})",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.error
                )

                absentNames.forEach { name ->
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.25f),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Cancel,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = name,
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun DateAttendanceGroupCard(
    dateStr: String,
    records: List<AttendanceRecordModel>,
    userMap: Map<String, String>,
    teacherAttendanceMap: Map<String, String> = emptyMap(),
    fallbackTeacherMap: Map<String, String> = emptyMap(),
    onRecordClick: (AttendanceRecordModel) -> Unit,
    modifier: Modifier = Modifier
) {
    val headingText = remember(dateStr) { formatDateHeading(dateStr) }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Default.CalendarToday,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = headingText,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }

        records.forEachIndexed { index, record ->
            val isFirst = index == 0
            val isLast = index == records.lastIndex
            val itemShape = RoundedCornerShape(
                topStart = if (isFirst) 24.dp else 6.dp,
                topEnd = if (isFirst) 24.dp else 6.dp,
                bottomStart = if (isLast) 24.dp else 6.dp,
                bottomEnd = if (isLast) 24.dp else 6.dp
            )
            key(record.id.ifBlank { "${record.date}_${record.timeSlot}" }) {
                BatchAttendanceItemCard(
                    record = record,
                    userMap = userMap,
                    teacherAttendanceMap = teacherAttendanceMap,
                    fallbackTeacherMap = fallbackTeacherMap,
                    shape = itemShape,
                    onClick = { onRecordClick(record) }
                )
            }
        }
    }
}

@Composable
fun BatchAttendanceItemCard(
    record: AttendanceRecordModel,
    userMap: Map<String, String>,
    teacherAttendanceMap: Map<String, String> = emptyMap(),
    fallbackTeacherMap: Map<String, String> = emptyMap(),
    shape: androidx.compose.ui.graphics.Shape = RoundedCornerShape(20.dp),
    onClick: () -> Unit
) {
    val totalStudents = record.totalPresent + record.totalAbsent
    val ratio = if (totalStudents > 0) record.totalPresent.toFloat() / totalStudents.toFloat() else 0f
    val percent = (ratio * 100).toInt()
    val (pillBg, pillFg) = when {
        totalStudents == 0 -> MaterialTheme.colorScheme.secondaryContainer to MaterialTheme.colorScheme.onSecondaryContainer
        percent >= 80 -> MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.onPrimaryContainer
        percent >= 50 -> MaterialTheme.colorScheme.tertiaryContainer to MaterialTheme.colorScheme.onTertiaryContainer
        else -> MaterialTheme.colorScheme.errorContainer to MaterialTheme.colorScheme.onErrorContainer
    }
    val pillLabel = if (totalStudents > 0) "${record.totalPresent}/$totalStudents · $percent%" else "${record.totalPresent} Present"

    Surface(
        onClick = onClick,
        shape = shape,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        tonalElevation = 0.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.Schedule,
                        contentDescription = null,
                        tint = pillFg,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = record.timeSlot,
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Surface(
                        color = pillBg,
                        shape = androidx.compose.foundation.shape.CircleShape
                    ) {
                        Text(
                            text = pillLabel,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = pillFg,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                    Icon(
                        imageVector = Icons.Default.ChevronRight,
                        contentDescription = "View details",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            if (totalStudents > 0) {
                LinearProgressIndicator(
                    progress = { ratio.coerceIn(0f, 1f) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(4.dp),
                    color = pillFg,
                    trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                    drawStopIndicator = {},
                    gapSize = 0.dp
                )
            }
        }
    }
}

@Preview(name = "Light Mode", showBackground = true)
@Composable
fun AttendanceHistoryScreenPreviewLight() {
    TechnoVisionTheme(darkTheme = false) {
        PreviewAdaptiveNavScaffold(selectedTab = PreviewNavTab.ATTENDANCE) {
            AttendanceHistoryContent(
                uiState = AttendanceHistoryUiState(
                    attendanceRecords = com.soumit.technovision.ui.common.PreviewData.attendanceRecords,
                    studentsMap = com.soumit.technovision.ui.common.PreviewData.studentsMap,
                    userMap = com.soumit.technovision.ui.common.PreviewData.userMap,
                    isLoading = false
                ),
                onBack = {},
                onOpenDetail = {},
                onCloseDetail = {}
            )
        }
    }
}

@Preview(name = "Dark Mode", showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
fun AttendanceHistoryScreenPreviewDark() {
    TechnoVisionTheme(darkTheme = true) {
        PreviewAdaptiveNavScaffold(selectedTab = PreviewNavTab.ATTENDANCE) {
            AttendanceHistoryContent(
                uiState = AttendanceHistoryUiState(
                    attendanceRecords = com.soumit.technovision.ui.common.PreviewData.attendanceRecords,
                    studentsMap = com.soumit.technovision.ui.common.PreviewData.studentsMap,
                    userMap = com.soumit.technovision.ui.common.PreviewData.userMap,
                    isLoading = false
                ),
                onBack = {},
                onOpenDetail = {},
                onCloseDetail = {}
            )
        }
    }
}

@Composable
private fun AttendanceDetailDialogContent(
    record: AttendanceRecordModel,
    uiState: AttendanceHistoryUiState,
    onClose: () -> Unit
) {
    val detailTeacherName = remember(record, uiState.userMap, uiState.teacherAttendanceMap, uiState.fallbackTeacherMap) {
        resolveTeacherName(record, uiState.userMap, uiState.teacherAttendanceMap, uiState.fallbackTeacherMap)
    }

    Surface(
        shape = MaterialTheme.shapes.extraLarge,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        tonalElevation = 6.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                val teacherColor = MaterialTheme.colorScheme.secondary
                Surface(
                    color = teacherColor.copy(alpha = 0.12f),
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier.wrapContentWidth(Alignment.Start)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Person,
                            contentDescription = null,
                            modifier = Modifier.size(14.dp),
                            tint = teacherColor
                        )
                        Text(
                            text = detailTeacherName,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = teacherColor
                        )
                    }
                }

                IconButton(onClick = onClose, modifier = Modifier.size(32.dp)) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Close",
                        modifier = Modifier.size(18.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            AttendanceDetailBody(
                record = record,
                uiState = uiState,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 420.dp)
                    .verticalScroll(rememberScrollState())
            )
        }
    }
}

@Preview(name = "Attendance Detail (Light)", showBackground = true)
@Composable
fun AttendanceDetailPreviewLight() {
    val sample = com.soumit.technovision.ui.common.PreviewData.attendanceRecords.first()
    TechnoVisionTheme(darkTheme = false) {
        AttendanceDetailDialogContent(
            record = sample,
            uiState = AttendanceHistoryUiState(
                attendanceRecords = com.soumit.technovision.ui.common.PreviewData.attendanceRecords,
                studentsMap = com.soumit.technovision.ui.common.PreviewData.studentsMap,
                userMap = com.soumit.technovision.ui.common.PreviewData.userMap,
                isLoading = false
            ),
            onClose = {}
        )
    }
}

@Preview(name = "Attendance Detail (Dark)", showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
fun AttendanceDetailPreviewDark() {
    val sample = com.soumit.technovision.ui.common.PreviewData.attendanceRecords.first()
    TechnoVisionTheme(darkTheme = true) {
        AttendanceDetailDialogContent(
            record = sample,
            uiState = AttendanceHistoryUiState(
                attendanceRecords = com.soumit.technovision.ui.common.PreviewData.attendanceRecords,
                studentsMap = com.soumit.technovision.ui.common.PreviewData.studentsMap,
                userMap = com.soumit.technovision.ui.common.PreviewData.userMap,
                isLoading = false
            ),
            onClose = {}
        )
    }
}
