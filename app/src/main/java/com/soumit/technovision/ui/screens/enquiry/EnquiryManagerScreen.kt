package com.soumit.technovision.ui.screens.enquiry

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.PhoneCallback
import androidx.compose.material.icons.automirrored.filled.PhoneMissed
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import android.content.res.Configuration
import androidx.compose.ui.tooling.preview.Preview
import com.soumit.technovision.data.model.CallLogModel
import com.soumit.technovision.data.model.EnquiryModel
import com.soumit.technovision.ui.screens.enquiry.components.AddEditEnquiryBottomSheet
import com.soumit.technovision.ui.screens.enquiry.components.CallLogCard
import com.soumit.technovision.ui.screens.enquiry.components.CallLoggerBottomSheet
import com.soumit.technovision.ui.screens.enquiry.components.EnquiryCard
import com.soumit.technovision.ui.theme.TechnoVisionTheme
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EnquiryManagerScreen(
    onBack: () -> Unit,
    onEnrollStudent: (name: String, phone: String, course: String, enquiryId: String?) -> Unit,
    viewModel: EnquiryManagerViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current

    LaunchedEffect(uiState.errorMessage, uiState.successMessage) {
        uiState.errorMessage?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearMessages()
        }
        uiState.successMessage?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearMessages()
        }
    }

    EnquiryManagerContent(
        uiState = uiState,
        snackbarHostState = snackbarHostState,
        onBack = onBack,
        onSelectTab = viewModel::selectTab,
        onSearchChange = viewModel::setSearchQuery,
        onStatusFilterSelect = viewModel::setStatusFilter,
        onOpenNewEnquiry = viewModel::openNewEnquirySheet,
        onOpenEditEnquiry = viewModel::openEditEnquirySheet,
        onCloseAddEditSheet = viewModel::closeAddEditSheet,
        onPhoneChange = viewModel::checkDuplicatePhone,
        onSaveEnquiry = viewModel::saveEnquiry,
        onDeleteEnquiry = viewModel::deleteEnquiry,
        onOpenCallLogger = viewModel::openCallLogger,
        onCloseCallLogger = viewModel::closeCallLogger,
        onSaveCallRecord = viewModel::saveCallRecord,
        onDialPhone = { phone ->
            try {
                val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:$phone"))
                context.startActivity(intent)
            } catch (e: Exception) {
                android.util.Log.e("EnquiryManager", "Error launching phone dialer", e)
                viewModel.reportError("Could not launch phone dialer")
            }
        },
        onWhatsAppPhone = { phone ->
            try {
                val digits = phone.filter { it.isDigit() }
                val formatted = if (digits.length == 10) "91$digits" else digits
                val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/$formatted"))
                context.startActivity(intent)
            } catch (e: Exception) {
                android.util.Log.e("EnquiryManager", "Error launching WhatsApp intent", e)
                viewModel.reportError("WhatsApp or browser is not available on this device")
            }
        },
        onEnrollStudent = onEnrollStudent
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EnquiryManagerContent(
    uiState: EnquiryUiState,
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() },
    onBack: () -> Unit,
    onSelectTab: (Int) -> Unit,
    onSearchChange: (String) -> Unit,
    onStatusFilterSelect: (String) -> Unit,
    onOpenNewEnquiry: () -> Unit,
    onOpenEditEnquiry: (EnquiryModel) -> Unit,
    onCloseAddEditSheet: () -> Unit,
    onPhoneChange: (String) -> Unit,
    onSaveEnquiry: (name: String, phone: String, course: String, status: String, source: String, date: String, notes: String) -> Unit,
    onDeleteEnquiry: (EnquiryModel) -> Unit,
    onOpenCallLogger: (EnquiryModel?) -> Unit,
    onCloseCallLogger: () -> Unit,
    onSaveCallRecord: (lead: EnquiryModel?, callType: String, outcome: String, notes: String, status: String?, callbackDate: String?) -> Unit,
    onDialPhone: (String) -> Unit,
    onWhatsAppPhone: (String) -> Unit,
    onEnrollStudent: (name: String, phone: String, course: String, enquiryId: String?) -> Unit
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "Enquiries & Call Manager",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Front Desk Admissions & Leads",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back"
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                    titleContentColor = MaterialTheme.colorScheme.onSurface
                )
            )
        },
        floatingActionButton = {
            if (uiState.selectedTab != 2) {
                FloatingActionButton(
                    onClick = onOpenNewEnquiry,
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ) {
                    Icon(imageVector = Icons.Default.Add, contentDescription = "Add Enquiry")
                }
            } else {
                FloatingActionButton(
                    onClick = { onOpenCallLogger(null) },
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ) {
                    Icon(imageVector = Icons.Default.AddIcCall, contentDescription = "Log Call")
                }
            }
        },
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            // Top Overview Metrics
            MetricsOverviewRow(
                totalEnquiries = uiState.enquiries.count { !it.isDeleted },
                callsToday = uiState.callsTodayCount,
                dueFollowUps = uiState.dueTodayOrOverdueCount
            )

            // Primary Navigation Tabs
            PrimaryTabRow(
                selectedTabIndex = uiState.selectedTab,
                containerColor = MaterialTheme.colorScheme.surface
            ) {
                Tab(
                    selected = uiState.selectedTab == 0,
                    onClick = { onSelectTab(0) },
                    text = { Text("Enquiries") },
                    icon = { Icon(Icons.Default.People, contentDescription = null) }
                )
                Tab(
                    selected = uiState.selectedTab == 1,
                    onClick = { onSelectTab(1) },
                    text = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("Follow-ups")
                            if (uiState.dueTodayOrOverdueCount > 0) {
                                Spacer(modifier = Modifier.width(6.dp))
                                Badge(containerColor = MaterialTheme.colorScheme.error) {
                                    Text(uiState.dueTodayOrOverdueCount.toString())
                                }
                            }
                        }
                    },
                    icon = { Icon(Icons.Default.Event, contentDescription = null) }
                )
                Tab(
                    selected = uiState.selectedTab == 2,
                    onClick = { onSelectTab(2) },
                    text = { Text("Call Log") },
                    icon = { Icon(Icons.AutoMirrored.Filled.PhoneCallback, contentDescription = null) }
                )
            }

            // Tab Content
            when (uiState.selectedTab) {
                0 -> {
                    EnquiriesTabContent(
                        uiState = uiState,
                        onSearchChange = onSearchChange,
                        onStatusFilterSelect = onStatusFilterSelect,
                        onCallClick = onDialPhone,
                        onWhatsAppClick = onWhatsAppPhone,
                        onLogCallClick = onOpenCallLogger,
                        onEditClick = onOpenEditEnquiry,
                        onDeleteClick = onDeleteEnquiry,
                        onEnrollClick = { enquiry ->
                            onEnrollStudent(enquiry.name, enquiry.phone, enquiry.courseOrClass, enquiry.id)
                        }
                    )
                }
                1 -> {
                    FollowUpsTabContent(
                        uiState = uiState,
                        onCallClick = onDialPhone,
                        onWhatsAppClick = onWhatsAppPhone,
                        onLogCallClick = onOpenCallLogger,
                        onEditClick = onOpenEditEnquiry,
                        onEnrollClick = { enquiry ->
                            onEnrollStudent(enquiry.name, enquiry.phone, enquiry.courseOrClass, enquiry.id)
                        }
                    )
                }
                2 -> {
                    CallLogsTabContent(
                        callLogs = uiState.callLogs.filter { !it.isDeleted },
                        onLogNewCallClick = { onOpenCallLogger(null) }
                    )
                }
            }
        }
    }

    // Add / Edit Enquiry Modal Sheet
    if (uiState.isAddEditSheetOpen) {
        AddEditEnquiryBottomSheet(
            editingEnquiry = uiState.editingEnquiry,
            duplicateWarning = uiState.duplicatePhoneWarning,
            onPhoneChange = onPhoneChange,
            onDismiss = onCloseAddEditSheet,
            onSave = onSaveEnquiry
        )
    }

    // Quick Call Logger Modal Sheet
    if (uiState.isCallLoggerOpen) {
        CallLoggerBottomSheet(
            targetLead = uiState.activeCallLead,
            allLeads = uiState.enquiries.filter { !it.isDeleted },
            onDismiss = onCloseCallLogger,
            onSave = onSaveCallRecord
        )
    }
}

@Composable
private fun MetricsOverviewRow(
    totalEnquiries: Int,
    callsToday: Int,
    dueFollowUps: Int
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        MetricCard(
            title = "Enquiries",
            value = totalEnquiries.toString(),
            icon = Icons.Default.PeopleOutline,
            containerColor = MaterialTheme.colorScheme.surfaceVariant,
            modifier = Modifier.weight(1f)
        )
        MetricCard(
            title = "Calls Today",
            value = callsToday.toString(),
            icon = Icons.Default.PhoneInTalk,
            containerColor = MaterialTheme.colorScheme.surfaceVariant,
            modifier = Modifier.weight(1f)
        )
        MetricCard(
            title = "Due Calls",
            value = dueFollowUps.toString(),
            icon = Icons.Default.NotificationImportant,
            containerColor = if (dueFollowUps > 0) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.surfaceVariant,
            contentColor = if (dueFollowUps > 0) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun MetricCard(
    title: String,
    value: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    containerColor: androidx.compose.ui.graphics.Color,
    contentColor: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.onSurface,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = containerColor)
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.Center
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelSmall,
                    color = contentColor.copy(alpha = 0.8f)
                )
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                    tint = contentColor.copy(alpha = 0.7f)
                )
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = contentColor
            )
        }
    }
}

@Composable
private fun EnquiriesTabContent(
    uiState: EnquiryUiState,
    onSearchChange: (String) -> Unit,
    onStatusFilterSelect: (String) -> Unit,
    onCallClick: (String) -> Unit,
    onWhatsAppClick: (String) -> Unit,
    onLogCallClick: (EnquiryModel) -> Unit,
    onEditClick: (EnquiryModel) -> Unit,
    onDeleteClick: (EnquiryModel) -> Unit,
    onEnrollClick: (EnquiryModel) -> Unit
) {
    Column(modifier = Modifier.fillMaxSize()) {
        // Search bar
        OutlinedTextField(
            value = uiState.searchQuery,
            onValueChange = onSearchChange,
            placeholder = { Text("Search by name, phone, course...") },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
            trailingIcon = {
                if (uiState.searchQuery.isNotBlank()) {
                    IconButton(onClick = { onSearchChange("") }) {
                        Icon(Icons.Default.Close, contentDescription = "Clear")
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp)
        )

        // Status Filter Chips
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            val filters = listOf("All") + EnquiryModel.STATUS_OPTIONS
            filters.forEach { status ->
                FilterChip(
                    selected = uiState.selectedStatusFilter == status,
                    onClick = { onStatusFilterSelect(status) },
                    label = { Text(status) }
                )
            }
        }

        val enquiries = uiState.filteredEnquiries
        if (enquiries.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(32.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        imageVector = Icons.Default.Inbox,
                        contentDescription = null,
                        modifier = Modifier.size(54.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = if (uiState.searchQuery.isNotBlank()) "No enquiries match your search" else "No enquiries found",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 80.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(enquiries, key = { it.id }) { enquiry ->
                    EnquiryCard(
                        enquiry = enquiry,
                        todayDate = uiState.todayDateString,
                        onCallClick = { onCallClick(enquiry.phone) },
                        onWhatsAppClick = { onWhatsAppClick(enquiry.phone) },
                        onLogCallClick = { onLogCallClick(enquiry) },
                        onEditClick = { onEditClick(enquiry) },
                        onDeleteClick = { onDeleteClick(enquiry) },
                        onEnrollClick = { onEnrollClick(enquiry) }
                    )
                }
            }
        }
    }
}

@Composable
private fun FollowUpsTabContent(
    uiState: EnquiryUiState,
    onCallClick: (String) -> Unit,
    onWhatsAppClick: (String) -> Unit,
    onLogCallClick: (EnquiryModel) -> Unit,
    onEditClick: (EnquiryModel) -> Unit,
    onEnrollClick: (EnquiryModel) -> Unit
) {
    val followUps = uiState.followUpsDueList
    if (followUps.isEmpty()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(32.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(
                    imageVector = Icons.Default.CheckCircleOutline,
                    contentDescription = null,
                    modifier = Modifier.size(54.dp),
                    tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.7f)
                )
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = "All caught up! No pending follow-ups scheduled.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    } else {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 80.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(followUps, key = { it.id }) { enquiry ->
                EnquiryCard(
                    enquiry = enquiry,
                    todayDate = uiState.todayDateString,
                    onCallClick = { onCallClick(enquiry.phone) },
                    onWhatsAppClick = { onWhatsAppClick(enquiry.phone) },
                    onLogCallClick = { onLogCallClick(enquiry) },
                    onEditClick = { onEditClick(enquiry) },
                    onDeleteClick = {},
                    onEnrollClick = { onEnrollClick(enquiry) }
                )
            }
        }
    }
}

@Composable
private fun CallLogsTabContent(
    callLogs: List<CallLogModel>,
    onLogNewCallClick: () -> Unit
) {
    if (callLogs.isEmpty()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(32.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.PhoneMissed,
                    contentDescription = null,
                    modifier = Modifier.size(54.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                )
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = "No calls recorded yet",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(16.dp))
                Button(onClick = onLogNewCallClick) {
                    Text("Log First Call")
                }
            }
        }
    } else {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 80.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(callLogs, key = { it.id }) { call ->
                CallLogCard(call = call)
            }
        }
    }
}


// -------------------------------------------------------------
// Previews for Android Studio
// -------------------------------------------------------------

private val sampleEnquiries = listOf(
    EnquiryModel(
        id = "1",
        name = "Rahul Sharma",
        phone = "9876543210",
        courseOrClass = "Python & Web Development",
        status = "Interested",
        leadSource = "Walk-in",
        nextFollowUpDate = LocalDate.now().toString(),
        notes = "Enquired about 6-month certification course and evening batch."
    ),
    EnquiryModel(
        id = "2",
        name = "Priya Roy",
        phone = "9830011223",
        courseOrClass = "Class 10 ICSE Computer",
        status = "Contacted",
        leadSource = "Student Referral",
        nextFollowUpDate = LocalDate.now().minusDays(1).toString(),
        notes = "Called mother. Requested callback on fee structure."
    ),
    EnquiryModel(
        id = "3",
        name = "Aman Das",
        phone = "9812345678",
        courseOrClass = "C++ & Data Structures",
        status = "Admitted",
        leadSource = "Banner / Poster",
        nextFollowUpDate = "",
        notes = "Joined weekend batch. Ready for enrollment."
    ),
    EnquiryModel(
        id = "4",
        name = "Sneha Mukherjee",
        phone = "9899887766",
        courseOrClass = "Basic Computer Skills",
        status = "New",
        leadSource = "Phone Call",
        nextFollowUpDate = LocalDate.now().plusDays(2).toString(),
        notes = "Interested in morning batch timings."
    )
)

private val sampleCallLogs = listOf(
    CallLogModel(
        id = "c1",
        enquiryId = "1",
        enquiryName = "Rahul Sharma",
        phone = "9876543210",
        callType = "Outgoing",
        outcome = "Answered",
        notes = "Explained fee concession and course structure. Agreed to visit center.",
        callerStaffName = "Anita (Reception)",
        timestamp = System.currentTimeMillis() - 1000 * 60 * 45
    ),
    CallLogModel(
        id = "c2",
        enquiryId = "2",
        enquiryName = "Priya Roy",
        phone = "9830011223",
        callType = "Outgoing",
        outcome = "Callback Requested",
        notes = "Father was in meeting. Asked to call back in evening.",
        callerStaffName = "Anita (Reception)",
        timestamp = System.currentTimeMillis() - 1000 * 60 * 180
    )
)

@Preview(name = "Enquiry Manager - Light Mode", showBackground = true)
@Composable
fun EnquiryManagerScreenPreviewLight() {
    TechnoVisionTheme(darkTheme = false) {
        EnquiryManagerContent(
            uiState = EnquiryUiState(
                selectedTab = 0,
                enquiries = sampleEnquiries,
                callLogs = sampleCallLogs,
                currentStaffName = "Reception Desk"
            ),
            onBack = {},
            onSelectTab = {},
            onSearchChange = {},
            onStatusFilterSelect = {},
            onOpenNewEnquiry = {},
            onOpenEditEnquiry = {},
            onCloseAddEditSheet = {},
            onPhoneChange = {},
            onSaveEnquiry = { _, _, _, _, _, _, _ -> },
            onDeleteEnquiry = {},
            onOpenCallLogger = {},
            onCloseCallLogger = {},
            onSaveCallRecord = { _, _, _, _, _, _ -> },
            onDialPhone = {},
            onWhatsAppPhone = {},
            onEnrollStudent = { _, _, _, _ -> }
        )
    }
}

@Preview(name = "Enquiry Manager - Dark Mode", showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
fun EnquiryManagerScreenPreviewDark() {
    TechnoVisionTheme(darkTheme = true) {
        EnquiryManagerContent(
            uiState = EnquiryUiState(
                selectedTab = 0,
                enquiries = sampleEnquiries,
                callLogs = sampleCallLogs,
                currentStaffName = "Reception Desk"
            ),
            onBack = {},
            onSelectTab = {},
            onSearchChange = {},
            onStatusFilterSelect = {},
            onOpenNewEnquiry = {},
            onOpenEditEnquiry = {},
            onCloseAddEditSheet = {},
            onPhoneChange = {},
            onSaveEnquiry = { _, _, _, _, _, _, _ -> },
            onDeleteEnquiry = {},
            onOpenCallLogger = {},
            onCloseCallLogger = {},
            onSaveCallRecord = { _, _, _, _, _, _ -> },
            onDialPhone = {},
            onWhatsAppPhone = {},
            onEnrollStudent = { _, _, _, _ -> }
        )
    }
}

@Preview(name = "Follow-ups Due Tab Preview", showBackground = true)
@Composable
fun EnquiryManagerFollowUpsPreview() {
    TechnoVisionTheme(darkTheme = false) {
        EnquiryManagerContent(
            uiState = EnquiryUiState(
                selectedTab = 1,
                enquiries = sampleEnquiries,
                callLogs = sampleCallLogs,
                currentStaffName = "Reception Desk"
            ),
            onBack = {},
            onSelectTab = {},
            onSearchChange = {},
            onStatusFilterSelect = {},
            onOpenNewEnquiry = {},
            onOpenEditEnquiry = {},
            onCloseAddEditSheet = {},
            onPhoneChange = {},
            onSaveEnquiry = { _, _, _, _, _, _, _ -> },
            onDeleteEnquiry = {},
            onOpenCallLogger = {},
            onCloseCallLogger = {},
            onSaveCallRecord = { _, _, _, _, _, _ -> },
            onDialPhone = {},
            onWhatsAppPhone = {},
            onEnrollStudent = { _, _, _, _ -> }
        )
    }
}

@Preview(name = "Call Log Tab Preview", showBackground = true)
@Composable
fun EnquiryManagerCallLogPreview() {
    TechnoVisionTheme(darkTheme = false) {
        EnquiryManagerContent(
            uiState = EnquiryUiState(
                selectedTab = 2,
                enquiries = sampleEnquiries,
                callLogs = sampleCallLogs,
                currentStaffName = "Reception Desk"
            ),
            onBack = {},
            onSelectTab = {},
            onSearchChange = {},
            onStatusFilterSelect = {},
            onOpenNewEnquiry = {},
            onOpenEditEnquiry = {},
            onCloseAddEditSheet = {},
            onPhoneChange = {},
            onSaveEnquiry = { _, _, _, _, _, _, _ -> },
            onDeleteEnquiry = {},
            onOpenCallLogger = {},
            onCloseCallLogger = {},
            onSaveCallRecord = { _, _, _, _, _, _ -> },
            onDialPhone = {},
            onWhatsAppPhone = {},
            onEnrollStudent = { _, _, _, _ -> }
        )
    }
}

