package com.soumit.technovision.ui.screens.attendance

import android.content.res.Configuration
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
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
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import com.soumit.technovision.data.model.TeacherAttendanceRequestModel
import com.soumit.technovision.ui.common.AdaptiveTwoPaneLayout
import com.soumit.technovision.ui.common.LocalDeviceUiConfig
import com.soumit.technovision.ui.common.PreviewAdaptiveNavScaffold
import com.soumit.technovision.ui.common.PreviewNavTab
import com.soumit.technovision.ui.common.adaptiveScreenPadding
import com.soumit.technovision.ui.theme.TechnoVisionTheme
import java.text.SimpleDateFormat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import java.util.*

@Composable
fun GiveAttendanceScreen(
    onBack: () -> Unit,
    onNavigateToViewer: (() -> Unit)? = null,
    viewModel: GiveAttendanceViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current

    LaunchedEffect(uiState.userMessage) {
        uiState.userMessage?.let { msg ->
            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
            viewModel.clearUserMessage()
        }
    }

    GiveAttendanceContent(
        uiState = uiState,
        onBack = onBack,
        onNavigateToViewer = onNavigateToViewer,
        onDateSelected = viewModel::onDateSelected,
        onTimeSlotSelected = viewModel::onTimeSlotSelected,
        onSubmitRequest = { viewModel.submitRequest {} }
    )
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun GiveAttendanceContent(
    uiState: GiveAttendanceUiState,
    onBack: () -> Unit,
    onNavigateToViewer: (() -> Unit)?,
    onDateSelected: (String) -> Unit,
    onTimeSlotSelected: (String) -> Unit,
    onSubmitRequest: () -> Unit
) {
    val timeSlots = listOf(
        "9:00 AM - 11:00 AM",
        "11:00 AM - 1:00 PM",
        "1:00 PM - 3:00 PM",
        "3:00 PM - 5:00 PM",
        "5:00 PM - 7:00 PM",
        "7:00 PM - 9:00 PM"
    )

    var showDatePicker by rememberSaveable { mutableStateOf(false) }

    val dateFormatter = remember { SimpleDateFormat("dd-MM-yyyy", Locale.US) }
    val utcDateFormatter = remember {
        SimpleDateFormat("dd-MM-yyyy", Locale.US).apply {
            timeZone = java.util.TimeZone.getTimeZone("UTC")
        }
    }
    val displayDateFormatter = remember { SimpleDateFormat("EEE, dd MMM", Locale.US) }
    val todayDateStr = remember { dateFormatter.format(Date()) }

    val displayDateLabel = remember(uiState.selectedDateStr, todayDateStr) {
        val parsed = runCatching { dateFormatter.parse(uiState.selectedDateStr) }.getOrNull()
        val shortDate = if (parsed != null) displayDateFormatter.format(parsed) else uiState.selectedDateStr
        if (uiState.selectedDateStr == todayDateStr) "Today · $shortDate" else shortDate
    }

    if (showDatePicker) {
        val initialMillis = remember(uiState.selectedDateStr) {
            runCatching { utcDateFormatter.parse(uiState.selectedDateStr)?.time }.getOrNull()
                ?: System.currentTimeMillis()
        }
        val datePickerState = rememberDatePickerState(initialSelectedDateMillis = initialMillis)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        datePickerState.selectedDateMillis?.let { millis ->
                            onDateSelected(utcDateFormatter.format(Date(millis)))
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

    val requestsForSelectedDate = remember(uiState.requests, uiState.selectedDateStr) {
        val targetDate = com.soumit.technovision.util.AttendanceUtils.normalizeDate(uiState.selectedDateStr)
        uiState.requests.filter {
            com.soumit.technovision.util.AttendanceUtils.normalizeDate(it.date) == targetDate
        }
    }
    val verifiedCount = remember(requestsForSelectedDate) {
        requestsForSelectedDate.count { it.status.equals("Verified", ignoreCase = true) }
    }
    val pendingCount = remember(requestsForSelectedDate) {
        requestsForSelectedDate.count { it.status.equals("Pending", ignoreCase = true) }
    }

    val scrollBehavior = TopAppBarDefaults.enterAlwaysScrollBehavior()

    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            TopAppBar(
                title = { Text("Give Attendance") },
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
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .adaptiveScreenPadding(compactHorizontal = 16.dp, compactVertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(bottom = 24.dp)
        ) {
            item(key = "date_and_status") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        onClick = { showDatePicker = true },
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primaryContainer
                    ) {
                        Row(
                            modifier = Modifier.padding(start = 14.dp, end = 10.dp, top = 8.dp, bottom = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.CalendarToday,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = displayDateLabel,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            Icon(
                                imageVector = Icons.Default.ArrowDropDown,
                                contentDescription = "Pick date",
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (verifiedCount > 0) {
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f)
                            ) {
                                Text(
                                    text = "$verifiedCount Verified",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }
                        if (pendingCount > 0) {
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.secondaryContainer
                            ) {
                                Text(
                                    text = "$pendingCount Pending",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }
                }
            }

            item(key = "composer_card") {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = androidx.compose.foundation.shape.RoundedCornerShape(24.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                    elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = "Pick a time slot",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )

                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            timeSlots.chunked(2).forEach { rowSlots ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    rowSlots.forEach { slot ->
                                        val isSelected = uiState.selectedTimeSlot == slot
                                        val normSlot = com.soumit.technovision.util.AttendanceUtils.normalizeTimeSlot(slot)
                                        val existingRequest = requestsForSelectedDate.firstOrNull {
                                            com.soumit.technovision.util.AttendanceUtils.normalizeTimeSlot(it.timeSlot) == normSlot &&
                                                (it.status.equals("Verified", ignoreCase = true) || it.status.equals("Pending", ignoreCase = true))
                                        }
                                        val isVerifiedSlot = existingRequest?.status.equals("Verified", ignoreCase = true)
                                        val isPendingSlot = existingRequest?.status.equals("Pending", ignoreCase = true)
                                        val isDisabled = isVerifiedSlot || isPendingSlot
                                        Surface(
                                            onClick = { if (!isDisabled) onTimeSlotSelected(slot) },
                                            enabled = !isDisabled,
                                            shape = androidx.compose.foundation.shape.RoundedCornerShape(16.dp),
                                            color = when {
                                                isVerifiedSlot -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                                                isPendingSlot -> MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.5f)
                                                isSelected -> MaterialTheme.colorScheme.primaryContainer
                                                else -> MaterialTheme.colorScheme.surfaceContainerHighest
                                            },
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(48.dp)
                                        ) {
                                            Row(
                                                horizontalArrangement = Arrangement.Center,
                                                verticalAlignment = Alignment.CenterVertically,
                                                modifier = Modifier.padding(horizontal = 6.dp)
                                            ) {
                                                if (isVerifiedSlot) {
                                                    Icon(
                                                        imageVector = Icons.Default.CheckCircle,
                                                        contentDescription = "Verified",
                                                        tint = MaterialTheme.colorScheme.primary,
                                                        modifier = Modifier.size(14.dp)
                                                    )
                                                    Spacer(modifier = Modifier.width(4.dp))
                                                } else if (isPendingSlot) {
                                                    Icon(
                                                        imageVector = Icons.Default.HourglassTop,
                                                        contentDescription = "Pending",
                                                        tint = MaterialTheme.colorScheme.secondary,
                                                        modifier = Modifier.size(14.dp)
                                                    )
                                                    Spacer(modifier = Modifier.width(4.dp))
                                                }
                                                Text(
                                                    text = slot,
                                                    style = MaterialTheme.typography.labelMedium,
                                                    fontWeight = if (isSelected && !isDisabled) FontWeight.Bold else FontWeight.Medium,
                                                    color = when {
                                                        isVerifiedSlot -> MaterialTheme.colorScheme.primary
                                                        isPendingSlot -> MaterialTheme.colorScheme.onSecondaryContainer
                                                        isSelected -> MaterialTheme.colorScheme.onPrimaryContainer
                                                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                                                    },
                                                    maxLines = 1
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        Button(
                            onClick = onSubmitRequest,
                            enabled = uiState.isOnline && !uiState.isSubmitting,
                            shape = CircleShape,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                        ) {
                            if (uiState.isSubmitting) {
                                CircularWavyProgressIndicator(
                                    modifier = Modifier.size(22.dp),
                                    color = MaterialTheme.colorScheme.onPrimary
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Default.Send,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = if (uiState.isOnline) "Request Attendance" else "Offline",
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }
            }

            item(key = "requests_header") {
                Text(
                    text = "Requests (${requestsForSelectedDate.size})",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(top = 4.dp, start = 4.dp)
                )
            }

            if (uiState.isLoading) {
                item(key = "loading") {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 32.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        LoadingIndicator()
                    }
                }
            } else if (requestsForSelectedDate.isEmpty()) {
                item(key = "empty") {
                    Surface(
                        shape = androidx.compose.foundation.shape.RoundedCornerShape(24.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "No requests for this date yet.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(24.dp)
                        )
                    }
                }
            } else {
                item(key = "requests_group") {
                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        requestsForSelectedDate.forEachIndexed { index, req ->
                            val isFirst = index == 0
                            val isLast = index == requestsForSelectedDate.lastIndex
                            val cardShape = androidx.compose.foundation.shape.RoundedCornerShape(
                                topStart = if (isFirst) 24.dp else 6.dp,
                                topEnd = if (isFirst) 24.dp else 6.dp,
                                bottomStart = if (isLast) 24.dp else 6.dp,
                                bottomEnd = if (isLast) 24.dp else 6.dp
                            )
                            key(req.id) {
                                TeacherRequestCard(
                                    request = req,
                                    userMap = uiState.userMap,
                                    shape = cardShape,
                                    modifier = Modifier.fillMaxWidth()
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
fun MonthlyCalendarWidget(
    displayedYear: Int,
    displayedMonth: Int,
    selectedDateStr: String,
    todayDateStr: String,
    allRequests: List<TeacherAttendanceRequestModel>,
    onPrevMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onDateSelected: (String) -> Unit
) {
    val monthNames = arrayOf("January", "February", "March", "April", "May", "June", "July", "August", "September", "October", "November", "December")
    val daysOfWeekHeaders = listOf("Su", "Mo", "Tu", "We", "Th", "Fr", "Sa")

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = androidx.compose.foundation.shape.RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${monthNames[displayedMonth]} $displayedYear",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
                Row {
                    IconButton(onClick = onPrevMonth) {
                        Icon(Icons.Default.ChevronLeft, contentDescription = "Previous Month")
                    }
                    IconButton(onClick = onNextMonth) {
                        Icon(Icons.Default.ChevronRight, contentDescription = "Next Month")
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceAround
            ) {
                daysOfWeekHeaders.forEach { day ->
                    Text(
                        text = day,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.outline,
                        modifier = Modifier.width(32.dp),
                        textAlign = TextAlign.Center
                    )
                }
            }

            val calendar = Calendar.getInstance().apply {
                set(displayedYear, displayedMonth, 1)
            }
            val maxDays = calendar.getActualMaximum(Calendar.DAY_OF_MONTH)
            val startDayOfWeek = calendar.get(Calendar.DAY_OF_WEEK) - 1

            val totalCells = startDayOfWeek + maxDays
            val rowCount = (totalCells + 6) / 7
            val dateFormat = remember { SimpleDateFormat("dd-MM-yyyy", Locale.US) }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                for (row in 0 until rowCount) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceAround
                    ) {
                        for (col in 0 until 7) {
                            val dayIndex = row * 7 + col
                            val dayNumber = dayIndex - startDayOfWeek + 1

                            if (dayNumber in 1..maxDays) {
                                val cellCal = Calendar.getInstance().apply {
                                    set(displayedYear, displayedMonth, dayNumber)
                                }
                                val cellDateStr = dateFormat.format(cellCal.time)
                                val normCellDate = com.soumit.technovision.util.AttendanceUtils.normalizeDate(cellDateStr)

                                val isSelected = com.soumit.technovision.util.AttendanceUtils.normalizeDate(selectedDateStr) == normCellDate
                                val isToday = com.soumit.technovision.util.AttendanceUtils.normalizeDate(todayDateStr) == normCellDate

                                val dayRequests = allRequests.filter {
                                    com.soumit.technovision.util.AttendanceUtils.normalizeDate(it.date) == normCellDate
                                }
                                val hasVerified = dayRequests.any { it.status.equals("Verified", ignoreCase = true) }

                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(CircleShape)
                                        .background(
                                            when {
                                                isSelected -> MaterialTheme.colorScheme.primary
                                                isToday -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f)
                                                else -> Color.Transparent
                                            }
                                        )
                                        .clickable { onDateSelected(cellDateStr) },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.Center
                                    ) {
                                        Text(
                                            text = dayNumber.toString(),
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = if (isSelected || isToday) FontWeight.Bold else FontWeight.Normal,
                                            color = when {
                                                isSelected -> MaterialTheme.colorScheme.onPrimary
                                                isToday -> MaterialTheme.colorScheme.onPrimaryContainer
                                                else -> MaterialTheme.colorScheme.onSurface
                                            }
                                        )
                                        if (dayRequests.isNotEmpty()) {
                                            val hasPending = dayRequests.any { it.status.equals("Pending", ignoreCase = true) }
                                            Box(
                                                modifier = Modifier
                                                    .size(5.dp)
                                                    .clip(CircleShape)
                                                    .background(
                                                        when {
                                                            hasVerified -> MaterialTheme.colorScheme.primary
                                                            hasPending -> MaterialTheme.colorScheme.tertiary
                                                            else -> MaterialTheme.colorScheme.error
                                                        }
                                                    )
                                            )
                                        } else {
                                            Spacer(modifier = Modifier.height(5.dp))
                                        }
                                    }
                                }
                            } else {
                                Spacer(modifier = Modifier.size(36.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun TeacherRequestCard(
    request: TeacherAttendanceRequestModel,
    userMap: Map<String, String> = emptyMap(),
    shape: androidx.compose.ui.graphics.Shape = androidx.compose.foundation.shape.RoundedCornerShape(20.dp),
    modifier: Modifier = Modifier
) {
    val isVerified = request.status.equals("Verified", ignoreCase = true)
    val isRejected = request.status.equals("Rejected", ignoreCase = true)

    val resolveActor: (String) -> String = { raw ->
        val trimmed = raw.trim()
        userMap[trimmed]
            ?: userMap[trimmed.lowercase()]
            ?: trimmed
    }

    Card(
        modifier = modifier.fillMaxWidth(),
        shape = shape,
        colors = CardDefaults.cardColors(
            containerColor = when {
                isVerified -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.28f)
                isRejected -> MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.22f)
                else -> MaterialTheme.colorScheme.surfaceContainerLow
            }
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = request.timeSlot,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = request.date,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (isVerified && request.verifiedBy.isNotBlank()) {
                    Text(
                        text = "Verified by ${resolveActor(request.verifiedBy)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.SemiBold
                    )
                } else if (isRejected) {
                    val rejector = if (request.rejectedBy.isNotBlank()) resolveActor(request.rejectedBy) else "Admin"
                    Text(
                        text = "Rejected by $rejector • Slot is open to re-request",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }

            Spacer(modifier = Modifier.width(8.dp))

            Surface(
                color = when {
                    isVerified -> MaterialTheme.colorScheme.primaryContainer
                    isRejected -> MaterialTheme.colorScheme.errorContainer
                    else -> MaterialTheme.colorScheme.secondaryContainer
                },
                shape = androidx.compose.foundation.shape.CircleShape
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = when {
                            isVerified -> Icons.Default.CheckCircle
                            isRejected -> Icons.Default.Cancel
                            else -> Icons.Default.HourglassTop
                        },
                        contentDescription = null,
                        modifier = Modifier.size(14.dp),
                        tint = when {
                            isVerified -> MaterialTheme.colorScheme.primary
                            isRejected -> MaterialTheme.colorScheme.error
                            else -> MaterialTheme.colorScheme.secondary
                        }
                    )
                    Text(
                        text = request.status,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = when {
                            isVerified -> MaterialTheme.colorScheme.onPrimaryContainer
                            isRejected -> MaterialTheme.colorScheme.onErrorContainer
                            else -> MaterialTheme.colorScheme.onSecondaryContainer
                        }
                    )
                }
            }
        }
    }
}

private fun richGiveAttendancePreviewState(): GiveAttendanceUiState {
    val today = SimpleDateFormat("dd-MM-yyyy", Locale.US).format(Date())
    val teacher = com.soumit.technovision.ui.common.PreviewData.facultyStaff1
    val owner = com.soumit.technovision.ui.common.PreviewData.ownerStaff
    val sampleRequests = listOf(
        TeacherAttendanceRequestModel(
            id = "req_1",
            teacherId = teacher.id,
            date = today,
            timeSlot = "9:00 AM - 11:00 AM",
            status = "Verified",
            verifiedBy = owner.id
        ),
        TeacherAttendanceRequestModel(
            id = "req_2",
            teacherId = teacher.id,
            date = today,
            timeSlot = "11:00 AM - 1:00 PM",
            status = "Pending"
        ),
        TeacherAttendanceRequestModel(
            id = "req_3",
            teacherId = teacher.id,
            date = today,
            timeSlot = "3:00 PM - 5:00 PM",
            status = "Rejected",
            rejectedBy = owner.id
        )
    )
    return GiveAttendanceUiState(
        requests = sampleRequests,
        userMap = mapOf(
            owner.id to owner.fullName,
            teacher.id to teacher.fullName
        ),
        teacherName = teacher.fullName,
        teacherId = teacher.id,
        selectedDateStr = today,
        selectedTimeSlot = "1:00 PM - 3:00 PM",
        isLoading = false
    )
}

@Preview(name = "Light Mode", showBackground = true)
@Composable
fun GiveAttendanceScreenPreviewLight() {
    TechnoVisionTheme(darkTheme = false) {
        PreviewAdaptiveNavScaffold(selectedTab = PreviewNavTab.ATTENDANCE, role = "faculty") {
            GiveAttendanceContent(
                uiState = richGiveAttendancePreviewState(),
                onBack = {},
                onNavigateToViewer = null,
                onDateSelected = {},
                onTimeSlotSelected = {},
                onSubmitRequest = {}
            )
        }
    }
}

@Preview(name = "Dark Mode", showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
fun GiveAttendanceScreenPreviewDark() {
    TechnoVisionTheme(darkTheme = true) {
        PreviewAdaptiveNavScaffold(selectedTab = PreviewNavTab.ATTENDANCE, role = "faculty") {
            GiveAttendanceContent(
                uiState = richGiveAttendancePreviewState(),
                onBack = {},
                onNavigateToViewer = null,
                onDateSelected = {},
                onTimeSlotSelected = {},
                onSubmitRequest = {}
            )
        }
    }
}
