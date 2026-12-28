package com.soumit.technovision.ui.screens.attendance

import android.content.res.Configuration
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
import com.soumit.technovision.data.model.TeacherAttendanceRequestModel
import com.soumit.technovision.ui.common.LocalDeviceUiConfig
import com.soumit.technovision.ui.common.PreviewAdaptiveNavScaffold
import com.soumit.technovision.ui.common.PreviewNavTab
import com.soumit.technovision.ui.common.adaptiveScreenPadding
import com.soumit.technovision.ui.theme.TechnoVisionTheme
import com.soumit.technovision.util.AttendanceUtils
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

internal fun resolveAdminName(
    rawName: String,
    userMap: Map<String, String>
): String = AttendanceUtils.resolveAdminName(rawName, userMap)

@Composable
fun VerifyAttendanceScreen(
    onBack: () -> Unit,
    onNavigateToViewer: (() -> Unit)? = null,
    viewModel: VerifyAttendanceViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current

    LaunchedEffect(uiState.userMessage) {
        uiState.userMessage?.let { msg ->
            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
            viewModel.clearUserMessage()
        }
    }

    VerifyAttendanceContent(
        uiState = uiState,
        onBack = onBack,
        onNavigateToViewer = onNavigateToViewer,
        onVerify = viewModel::verifyRequest,
        onReject = viewModel::rejectRequest
    )
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun VerifyAttendanceContent(
    uiState: VerifyAttendanceUiState,
    onBack: () -> Unit,
    onNavigateToViewer: (() -> Unit)?,
    onVerify: (TeacherAttendanceRequestModel) -> Unit,
    onReject: (TeacherAttendanceRequestModel) -> Unit
) {
    var selectedFilter by rememberSaveable { mutableStateOf("All") }
    val filterOptions = listOf("All", "Pending", "Verified", "Rejected")
    val uiConfig = LocalDeviceUiConfig.current
    val gridState = rememberLazyGridState()

    val statusCounts = remember(uiState.requests) {
        mapOf(
            "All" to uiState.requests.size,
            "Pending" to uiState.requests.count { it.status.trim().equals("Pending", ignoreCase = true) },
            "Verified" to uiState.requests.count { it.status.trim().equals("Verified", ignoreCase = true) },
            "Rejected" to uiState.requests.count { it.status.trim().equals("Rejected", ignoreCase = true) }
        )
    }

    val filteredRequests = remember(uiState.requests, selectedFilter) {
        when (selectedFilter) {
            "Pending" -> uiState.requests.filter { it.status.trim().equals("Pending", ignoreCase = true) }
            "Verified" -> uiState.requests.filter { it.status.trim().equals("Verified", ignoreCase = true) }
            "Rejected" -> uiState.requests.filter { it.status.trim().equals("Rejected", ignoreCase = true) }
            else -> uiState.requests
        }
    }

    val groupedRequests = remember(filteredRequests) {
        val dateFormat = SimpleDateFormat("dd MMM yyyy • EEE", Locale.getDefault())
        filteredRequests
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
                VerifyDateGroup(key = key, dateLabel = label, records = records)
            }
    }

    val pendingCount = uiState.pendingRequests.size
    val scrollBehavior = TopAppBarDefaults.enterAlwaysScrollBehavior()

    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            TopAppBar(
                title = { Text("Verify Attendance") },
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
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "Pending Approvals",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Verify daily completed batch hours",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.outline
                        )
                    }

                    Surface(
                        color = if (pendingCount > 0) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.primaryContainer,
                        shape = MaterialTheme.shapes.small
                    ) {
                        Text(
                            text = "$pendingCount Pending",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = if (pendingCount > 0) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            com.soumit.technovision.ui.common.AppFilterChipRow(
                items = filterOptions,
                selectedItem = selectedFilter,
                onItemSelected = { selectedFilter = it },
                label = { filter -> attendanceStatusFilterLabel(filter, statusCounts[filter] ?: 0) },
                boldSelectedLabel = true,
                colors = { filter, _ ->
                    val chipColor = attendanceStatusColor(filter)
                    val isStatusChip = filter != "All"
                    FilterChipDefaults.filterChipColors(
                        containerColor = if (isStatusChip) chipColor.copy(alpha = 0.06f) else Color.Transparent,
                        labelColor = if (isStatusChip) chipColor else MaterialTheme.colorScheme.onSurfaceVariant,
                        selectedContainerColor = chipColor.copy(alpha = 0.14f),
                        selectedLabelColor = chipColor
                    )
                },
                border = { filter, isSelected ->
                    val chipColor = attendanceStatusColor(filter)
                    val isStatusChip = filter != "All"
                    FilterChipDefaults.filterChipBorder(
                        enabled = true,
                        selected = isSelected,
                        borderColor = if (isStatusChip) chipColor.copy(alpha = 0.35f) else MaterialTheme.colorScheme.outlineVariant,
                        selectedBorderColor = chipColor.copy(alpha = 0.55f),
                        borderWidth = 1.dp,
                        selectedBorderWidth = 1.dp
                    )
                }
            )

            if (uiState.isLoading) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    LoadingIndicator()
                }
            } else if (groupedRequests.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        text = if (selectedFilter == "All") "No attendance requests logged" else "No $selectedFilter requests",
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
                    state = gridState,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(
                        items = groupedRequests,
                        key = { it.key },
                        span = { GridItemSpan(maxLineSpan) },
                        contentType = { "verification_date_group" }
                    ) { group ->
                        VerifyDateGroupCard(
                            group = group,
                            userMap = uiState.userMap,
                            isOnline = uiState.isOnline,
                            processingRequestId = uiState.processingRequestId,
                            onVerify = onVerify,
                            onReject = onReject,
                            modifier = Modifier
                                .animateItem()
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun AdminVerifyRequestCard(
    request: TeacherAttendanceRequestModel,
    userMap: Map<String, String>,
    isOnline: Boolean = true,
    onVerify: () -> Unit,
    onReject: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isVerified = request.status.trim().equals("Verified", ignoreCase = true)
    val isRejected = request.status.trim().equals("Rejected", ignoreCase = true)
    val isPending = request.status.trim().equals("Pending", ignoreCase = true) || (!isVerified && !isRejected)
    var showRejectDialog by rememberSaveable { mutableStateOf(false) }

    if (showRejectDialog) {
        AlertDialog(
            onDismissRequest = { showRejectDialog = false },
            icon = { Icon(Icons.Default.Warning, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
            title = { Text("Reject Attendance Request?") },
            text = {
                Text(
                    "Reject attendance request for " +
                            "this faculty member for slot " +
                            "${request.timeSlot} on ${request.date}?\n\n" +
                            "This releases the time slot so it can be requested again."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showRejectDialog = false
                        onReject()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("Reject Request")
                }
            },
            dismissButton = {
                TextButton(onClick = { showRejectDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = when {
                isVerified -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f)
                isRejected -> MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.2f)
                else -> MaterialTheme.colorScheme.surfaceContainerLow
            }
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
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
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "Faculty Member",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Slot: ${request.timeSlot}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "Date: ${request.date}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.outline
                    )
                }

                Surface(
                    color = when {
                        isVerified -> MaterialTheme.colorScheme.primaryContainer
                        isRejected -> MaterialTheme.colorScheme.errorContainer
                        else -> MaterialTheme.colorScheme.secondaryContainer
                    },
                    shape = MaterialTheme.shapes.small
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

            when {
                isPending -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        FilledTonalButton(
                            onClick = { showRejectDialog = true },
                            enabled = isOnline,
                            shape = androidx.compose.foundation.shape.CircleShape,
                            colors = ButtonDefaults.filledTonalButtonColors(
                                containerColor = MaterialTheme.colorScheme.errorContainer,
                                contentColor = MaterialTheme.colorScheme.onErrorContainer
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .height(46.dp)
                        ) {
                            Icon(Icons.Default.Close, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Reject", fontWeight = FontWeight.SemiBold)
                        }

                        Button(
                            onClick = onVerify,
                            enabled = isOnline,
                            shape = androidx.compose.foundation.shape.CircleShape,
                            modifier = Modifier
                                .weight(1f)
                                .height(46.dp)
                        ) {
                            if (!isOnline) {
                                Icon(Icons.Default.WifiOff, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Offline", fontWeight = FontWeight.SemiBold)
                            } else {
                                Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Verify", fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
                isVerified -> {
                    val verifier = remember(request.verifiedBy, userMap) {
                        resolveAdminName(request.verifiedBy, userMap)
                    }
                    Text(
                        text = "Verified by $verifier",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                else -> {
                    val rejector = remember(request.rejectedBy, userMap) {
                        resolveAdminName(request.rejectedBy, userMap)
                    }
                    Text(
                        text = "Rejected by $rejector",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        }
    }
}

private data class VerifyDateGroup(
    val key: String,
    val dateLabel: String,
    val records: List<TeacherAttendanceRequestModel>
)

@Composable
private fun VerifyDateGroupCard(
    group: VerifyDateGroup,
    userMap: Map<String, String>,
    isOnline: Boolean,
    processingRequestId: String? = null,
    onVerify: (TeacherAttendanceRequestModel) -> Unit,
    onReject: (TeacherAttendanceRequestModel) -> Unit,
    modifier: Modifier = Modifier
) {
    val verifiedCount = group.records.count { it.status.trim().equals("Verified", ignoreCase = true) }
    val pendingCount = group.records.count { it.status.trim().equals("Pending", ignoreCase = true) }
    val rejectedCount = group.records.count { it.status.trim().equals("Rejected", ignoreCase = true) }
    val isAnyProcessing = processingRequestId != null

    val teacherGroups = remember(group.records, userMap) {
        group.records
            .groupBy { record -> record.teacherId }
            .entries
            .map { (teacherId, sessions) ->
                val resolvedName = userMap[teacherId]
                    ?: userMap[teacherId.lowercase()]
                    ?: "Faculty Member"
                Triple(teacherId, resolvedName, sessions)
            }
            .sortedWith(
                compareBy<Triple<String, String, List<TeacherAttendanceRequestModel>>, String>(String.CASE_INSENSITIVE_ORDER) { it.second }
                    .thenBy { it.first }
            )
            .map { (_, teacherName, sessions) ->
                teacherName to sessions.sortedWith(
                    compareBy<TeacherAttendanceRequestModel> { parseTimeSlotStartMinutes(it.timeSlot) }
                        .thenBy { it.timestamp?.seconds ?: Long.MAX_VALUE }
                        .thenBy { it.timeSlot }
                )
            }
    }

    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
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
                VerifyTeacherGroupSection(
                    teacherName = teacherName,
                    sessions = sessions,
                    userMap = userMap,
                    isOnline = isOnline,
                    isProcessing = isAnyProcessing,
                    onVerify = onVerify,
                    onReject = onReject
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
private fun VerifyTeacherGroupSection(
    teacherName: String,
    sessions: List<TeacherAttendanceRequestModel>,
    userMap: Map<String, String>,
    isOnline: Boolean,
    isProcessing: Boolean = false,
    onVerify: (TeacherAttendanceRequestModel) -> Unit,
    onReject: (TeacherAttendanceRequestModel) -> Unit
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

        sessions.forEach { request ->
            VerifySessionInlineRow(
                request = request,
                userMap = userMap,
                isOnline = isOnline,
                isProcessing = isProcessing,
                onVerify = { onVerify(request) },
                onReject = { onReject(request) }
            )
        }
    }
}

@Composable
private fun VerifySessionInlineRow(
    request: TeacherAttendanceRequestModel,
    userMap: Map<String, String>,
    isOnline: Boolean,
    isProcessing: Boolean = false,
    onVerify: () -> Unit,
    onReject: () -> Unit
) {
    val isVerified = request.status.trim().equals("Verified", ignoreCase = true)
    val isRejected = request.status.trim().equals("Rejected", ignoreCase = true)
    val isPending = request.status.trim().equals("Pending", ignoreCase = true) || (!isVerified && !isRejected)
    val statusColor = attendanceStatusColor(request.status)
    var showRejectDialog by rememberSaveable { mutableStateOf(false) }

    if (showRejectDialog) {
        AlertDialog(
            onDismissRequest = { showRejectDialog = false },
            icon = { Icon(Icons.Default.Warning, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
            title = { Text("Reject Attendance Request?") },
            text = {
                Text(
                    "Reject attendance request for " +
                            "this faculty member for slot " +
                            "${request.timeSlot} on ${request.date}?\n\n" +
                            "This releases the time slot so it can be requested again."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showRejectDialog = false
                        onReject()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("Reject Request")
                }
            },
            dismissButton = {
                TextButton(onClick = { showRejectDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    val metadataText = remember(request.status, request.verifiedBy, request.rejectedBy, request.timestamp, userMap) {
        val loggedTime = if (isVerified) {
            null
        } else {
            request.timestamp?.let {
                SimpleDateFormat("h:mm a", Locale.getDefault()).format(it.toDate())
            }
        }
        val actionText = when {
            isVerified && request.verifiedBy.isNotBlank() -> {
                val admin = resolveAdminName(request.verifiedBy, userMap)
                "Verified by $admin"
            }
            isRejected && request.rejectedBy.isNotBlank() -> {
                val admin = resolveAdminName(request.rejectedBy, userMap)
                "Rejected by $admin"
            }
            else -> null
        }
        when {
            actionText != null && loggedTime != null -> "$actionText • Logged $loggedTime"
            actionText != null -> actionText
            loggedTime != null -> "Logged $loggedTime"
            isPending -> "Awaiting verification"
            else -> null
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = request.timeSlot,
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
                    text = request.status,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = statusColor,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                )
            }
        }

        if (isPending) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                FilledTonalButton(
                    onClick = { showRejectDialog = true },
                    enabled = isOnline && !isProcessing,
                    shape = androidx.compose.foundation.shape.CircleShape,
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = MaterialTheme.colorScheme.errorContainer,
                        contentColor = MaterialTheme.colorScheme.onErrorContainer
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .height(44.dp)
                ) {
                    Icon(Icons.Default.Close, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Reject", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                }
                Button(
                    onClick = onVerify,
                    enabled = isOnline && !isProcessing,
                    shape = androidx.compose.foundation.shape.CircleShape,
                    modifier = Modifier
                        .weight(1f)
                        .height(44.dp)
                ) {
                    Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Verify", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

private fun sampleVerifyPreviewRequests(): List<TeacherAttendanceRequestModel> {
    val now = com.google.firebase.Timestamp(java.util.Date())
    return com.soumit.technovision.ui.common.PreviewData.teacherAttendanceRequests + listOf(
        TeacherAttendanceRequestModel(
            id = "vp_1",
            teacherId = "staff_faculty_01",
            date = "18-11-2026",
            timeSlot = "9:00 AM - 11:00 AM",
            status = "Verified",
            verifiedBy = "Bishal Sha",
            timestamp = now
        ),
        TeacherAttendanceRequestModel(
            id = "vp_2",
            teacherId = "staff_faculty_01",
            date = "18-11-2026",
            timeSlot = "4:00 PM - 6:00 PM",
            status = "Pending",
            timestamp = now
        ),
        TeacherAttendanceRequestModel(
            id = "vp_3",
            teacherId = "staff_faculty_02",
            date = "18-11-2026",
            timeSlot = "11:00 AM - 1:00 PM",
            status = "Pending",
            timestamp = now
        ),
        TeacherAttendanceRequestModel(
            id = "vp_4",
            teacherId = "staff_faculty_03",
            date = "18-11-2026",
            timeSlot = "2:00 PM - 4:00 PM",
            status = "Rejected",
            rejectedBy = "Bishal Sha",
            timestamp = now
        ),
        TeacherAttendanceRequestModel(
            id = "vp_5",
            teacherId = "staff_faculty_02",
            date = "17-11-2026",
            timeSlot = "10:00 AM - 12:00 PM",
            status = "Verified",
            verifiedBy = "Bishal Sha",
            timestamp = now
        ),
        TeacherAttendanceRequestModel(
            id = "vp_6",
            teacherId = "staff_faculty_02",
            date = "17-11-2026",
            timeSlot = "2:00 PM - 4:00 PM",
            status = "Pending",
            timestamp = now
        )
    )
}

@Preview(name = "Light Mode", showBackground = true)
@Composable
fun VerifyAttendanceScreenPreviewLight() {
    TechnoVisionTheme(darkTheme = false) {
        PreviewAdaptiveNavScaffold(selectedTab = PreviewNavTab.ATTENDANCE) {
            VerifyAttendanceContent(
                uiState = VerifyAttendanceUiState(
                    requests = sampleVerifyPreviewRequests(),
                    userMap = com.soumit.technovision.ui.common.PreviewData.userMap,
                    currentAdminName = com.soumit.technovision.ui.common.PreviewData.ownerStaff.fullName,
                    isLoading = false
                ),
                onBack = {},
                onNavigateToViewer = null,
                onVerify = {},
                onReject = {}
            )
        }
    }
}

@Preview(name = "Dark Mode", showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
fun VerifyAttendanceScreenPreviewDark() {
    TechnoVisionTheme(darkTheme = true) {
        PreviewAdaptiveNavScaffold(selectedTab = PreviewNavTab.ATTENDANCE) {
            VerifyAttendanceContent(
                uiState = VerifyAttendanceUiState(
                    requests = sampleVerifyPreviewRequests(),
                    userMap = com.soumit.technovision.ui.common.PreviewData.userMap,
                    currentAdminName = com.soumit.technovision.ui.common.PreviewData.ownerStaff.fullName,
                    isLoading = false
                ),
                onBack = {},
                onNavigateToViewer = null,
                onVerify = {},
                onReject = {}
            )
        }
    }
}
