package com.soumit.technovision.ui.screens.classtimings

import android.content.res.Configuration
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Schedule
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
import com.soumit.technovision.data.model.StudentModel
import com.soumit.technovision.ui.common.ConnectedButtonOption
import com.soumit.technovision.ui.common.ExpressiveConnectedButtonGroup
import com.soumit.technovision.ui.common.LocalDeviceUiConfig
import com.soumit.technovision.ui.common.PreviewAdaptiveNavScaffold
import com.soumit.technovision.ui.common.PreviewNavTab
import com.soumit.technovision.ui.common.adaptiveScreenPadding
import com.soumit.technovision.ui.theme.TechnoVisionTheme
import com.soumit.technovision.util.AttendanceUtils

@Composable
fun ClassTimingsScreen(
    onBack: () -> Unit,
    viewModel: ClassTimingsViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    ClassTimingsContent(
        uiState = uiState,
        onBack = onBack,
        onViewSelected = viewModel::onViewSelected
    )
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ClassTimingsContent(
    uiState: ClassTimingsUiState,
    onBack: () -> Unit,
    onViewSelected: (String) -> Unit
) {
    val todayName = AttendanceUtils.getTodayDayName()
    val timeSlots = AttendanceUtils.BATCH_TIME_SLOTS

    val weekDays = listOf("Sunday", "Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday")

    val scrollBehavior = TopAppBarDefaults.enterAlwaysScrollBehavior()
    val uiConfig = LocalDeviceUiConfig.current
    val todayGridState = rememberLazyGridState()
    val weekGridState = rememberLazyGridState()
    var selectedSlotForSheet by remember { mutableStateOf<String?>(null) }

    selectedSlotForSheet?.let { slotLabel ->
        val normSlot = AttendanceUtils.normalizeTimeSlot(slotLabel)
        val batchStudents = uiState.studentList.filter { student ->
            student.weeklySchedule[todayName]?.let { AttendanceUtils.normalizeTimeSlot(it) == normSlot } == true
        }
        ModalBottomSheet(
            onDismissRequest = { selectedSlotForSheet = null },
            shape = androidx.compose.foundation.shape.RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = slotLabel,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = "${batchStudents.size} student${if (batchStudents.size == 1) "" else "s"} scheduled",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                batchStudents.forEach { s ->
                    val initials = remember(s.fullName) {
                        s.fullName.trim().split(" ")
                            .mapNotNull { it.firstOrNull()?.uppercaseChar()?.toString() }
                            .take(2).joinToString("").ifEmpty { "ST" }
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Surface(
                            shape = androidx.compose.foundation.shape.CircleShape,
                            color = MaterialTheme.colorScheme.primaryContainer,
                            modifier = Modifier.size(38.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = initials,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = s.fullName,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = listOfNotNull(
                                    s.studentClass.takeIf { it.isNotBlank() }?.let { "Class $it" },
                                    s.school.takeIf { it.isNotBlank() }
                                ).joinToString(" · "),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }

    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            TopAppBar(
                title = { Text("Class Timings") },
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
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            val viewOptions = listOf("Today", "This Week")
            ExpressiveConnectedButtonGroup(
                options = listOf(
                    ConnectedButtonOption("Today ($todayName)"),
                    ConnectedButtonOption("This Week"),
                ),
                selectedIndex = viewOptions.indexOf(uiState.selectedView).coerceAtLeast(0),
                onSelectedIndexChange = { index -> onViewSelected(viewOptions[index]) },
            )

            if (uiState.errorMessage != null) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        text = uiState.errorMessage,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            } else if (uiState.isLoading) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    LoadingIndicator()
                }
            } else {
                if (uiState.selectedView == "Today") {
                    val activeTimeSlots = remember(uiState.studentList, todayName) {
                        timeSlots.map { slot ->
                            val normSlot = AttendanceUtils.normalizeTimeSlot(slot)
                            slot to uiState.studentList.filter { student ->
                                student.weeklySchedule[todayName]?.let { AttendanceUtils.normalizeTimeSlot(it) == normSlot } == true
                            }
                        }.filter { (_, students) -> students.isNotEmpty() }
                    }

                    if (activeTimeSlots.isEmpty()) {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Text(
                                text = "No classes scheduled today",
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.outline
                            )
                        }
                    } else {
                        LazyVerticalGrid(
                            columns = if (uiConfig.isMediumOrWider) {
                                GridCells.Adaptive(uiConfig.gridMinCellWidth)
                            } else {
                                GridCells.Fixed(1)
                            },
                            state = todayGridState,
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            items(
                                items = activeTimeSlots,
                                key = { (slot, _) -> slot },
                                contentType = { "time_slot_batch" }
                            ) { (slot, students) ->
                                TimeSlotBatchCard(
                                    timeSlot = slot,
                                    students = students,
                                    onClick = { selectedSlotForSheet = slot },
                                    modifier = Modifier
                                        .animateItem()
                                )
                            }
                        }
                    }
                } else {
                    val activeDays = remember(uiState.studentList) {
                        weekDays.map { day ->
                            day to timeSlots.map { slot ->
                                val normSlot = AttendanceUtils.normalizeTimeSlot(slot)
                                slot to uiState.studentList.filter { student ->
                                    student.weeklySchedule[day]?.let { AttendanceUtils.normalizeTimeSlot(it) == normSlot } == true
                                }
                            }.filter { (_, students) -> students.isNotEmpty() }
                        }.filter { (_, slotList) -> slotList.isNotEmpty() }
                    }

                    if (activeDays.isEmpty()) {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Text(
                                text = "No weekly schedules",
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.outline
                            )
                        }
                    } else {
                        LazyVerticalGrid(
                            columns = if (uiConfig.isMediumOrWider) {
                                GridCells.Adaptive(uiConfig.gridMinCellWidth)
                            } else {
                                GridCells.Fixed(1)
                            },
                            state = weekGridState,
                            verticalArrangement = Arrangement.spacedBy(16.dp),
                            horizontalArrangement = Arrangement.spacedBy(16.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            items(
                                items = activeDays,
                                key = { (day, _) -> day },
                                contentType = { "day_batch" }
                            ) { (day, slotList) ->
                                DayScheduleCard(
                                    dayName = day,
                                    slotsWithStudents = slotList,
                                    modifier = Modifier
                                        .animateItem()
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun TimeSlotBatchCard(
    timeSlot: String,
    students: List<StudentModel>,
    onClick: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        modifier = modifier.fillMaxWidth(),
        shape = androidx.compose.foundation.shape.RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Default.Schedule,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = timeSlot,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            Surface(
                shape = androidx.compose.foundation.shape.CircleShape,
                color = MaterialTheme.colorScheme.primaryContainer
            ) {
                Text(
                    text = "${students.size} student${if (students.size == 1) "" else "s"}",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }
        }
    }
}

@Composable
fun DayScheduleCard(
    dayName: String,
    slotsWithStudents: List<Pair<String, List<StudentModel>>>,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = androidx.compose.foundation.shape.RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Default.CalendarToday,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = dayName,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.secondary
                )
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

            slotsWithStudents.forEach { (slot, students) ->
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = slot,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )

                    students.forEach { student ->
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f),
                            shape = MaterialTheme.shapes.small,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 6.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(text = student.fullName, style = MaterialTheme.typography.bodyMedium)
                                Surface(
                                    color = MaterialTheme.colorScheme.secondaryContainer,
                                    shape = MaterialTheme.shapes.extraSmall
                                ) {
                                    Text(
                                        text = "Class ${student.studentClass}",
                                        style = MaterialTheme.typography.labelSmall,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                        color = MaterialTheme.colorScheme.onSecondaryContainer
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

private fun richClassTimingsPreviewStudents(): List<StudentModel> {
    val base = com.soumit.technovision.ui.common.PreviewData.students
    val today = AttendanceUtils.getTodayDayName()
    val slots = AttendanceUtils.BATCH_TIME_SLOTS
    val days = listOf("Sunday", "Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday")
    return base.mapIndexed { idx, s ->
        val slot1 = slots[idx % slots.size]
        val slot2 = slots[(idx + 2) % slots.size]
        val otherDay = days[(idx + 1) % days.size]
        s.copy(
            weeklySchedule = mapOf(
                today to slot1,
                otherDay to slot2
            )
        )
    }
}

@Preview(name = "Today (Light)", showBackground = true)
@Composable
fun ClassTimingsScreenPreviewLight() {
    TechnoVisionTheme(darkTheme = false) {
        PreviewAdaptiveNavScaffold(selectedTab = PreviewNavTab.TIMINGS) {
            ClassTimingsContent(
                uiState = ClassTimingsUiState(
                    studentList = richClassTimingsPreviewStudents(),
                    selectedView = "Today",
                    isLoading = false
                ),
                onBack = {},
                onViewSelected = {}
            )
        }
    }
}

@Preview(name = "Today (Dark)", showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
fun ClassTimingsScreenPreviewDark() {
    TechnoVisionTheme(darkTheme = true) {
        PreviewAdaptiveNavScaffold(selectedTab = PreviewNavTab.TIMINGS) {
            ClassTimingsContent(
                uiState = ClassTimingsUiState(
                    studentList = richClassTimingsPreviewStudents(),
                    selectedView = "Today",
                    isLoading = false
                ),
                onBack = {},
                onViewSelected = {}
            )
        }
    }
}

@Preview(name = "This Week (Light)", showBackground = true)
@Composable
fun ClassTimingsWeekPreviewLight() {
    TechnoVisionTheme(darkTheme = false) {
        PreviewAdaptiveNavScaffold(selectedTab = PreviewNavTab.TIMINGS) {
            ClassTimingsContent(
                uiState = ClassTimingsUiState(
                    studentList = richClassTimingsPreviewStudents(),
                    selectedView = "This Week",
                    isLoading = false
                ),
                onBack = {},
                onViewSelected = {}
            )
        }
    }
}
