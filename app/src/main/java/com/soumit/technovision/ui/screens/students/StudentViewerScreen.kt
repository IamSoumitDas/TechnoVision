package com.soumit.technovision.ui.screens.students

import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.google.firebase.Timestamp
import com.soumit.technovision.data.model.FeePaymentModel
import com.soumit.technovision.data.repository.SessionHistoryEntry
import com.soumit.technovision.ui.common.LocalDeviceUiConfig
import com.soumit.technovision.ui.common.PreviewAdaptiveNavScaffold
import com.soumit.technovision.ui.common.PreviewNavTab
import com.soumit.technovision.ui.common.adaptiveScreenPadding
import com.soumit.technovision.ui.common.safeDialPhone
import com.soumit.technovision.ui.common.safeOpenWhatsApp
import com.soumit.technovision.ui.theme.TechnoVisionTheme
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun StudentViewerScreen(
    @Suppress("UNUSED_PARAMETER") studentId: String,
    onBack: () -> Unit,
    onNavigateToEdit: (String) -> Unit = {},
    onNavigateToFeeCollection: (String) -> Unit = {},
    viewModel: StudentViewerViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current

    LaunchedEffect(uiState.statusMessage) {
        uiState.statusMessage?.let { msg ->
            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
            viewModel.clearStatusMessage()
        }
    }

    StudentViewerContent(
        uiState = uiState,
        onBack = onBack,
        onNavigateToEdit = { uiState.student?.let { onNavigateToEdit(it.id) } },
        onNavigateToFeeCollection = { uiState.student?.let { onNavigateToFeeCollection(it.id) } },
        onDial = { phoneNumber ->
            safeDialPhone(context, phoneNumber)
        },
        onWhatsApp = { phoneNumber, studentName ->
            openWhatsAppChat(context, phoneNumber, studentName)
        },
        onMarkDroppedOut = { date, reason ->
            viewModel.markDroppedOut(date, reason)
        },
        onReactivate = {
            viewModel.reactivateStudent()
        }
    )
}

private fun openWhatsAppChat(context: Context, phone: String, studentName: String) {
    safeOpenWhatsApp(
        context = context,
        rawPhone = phone,
        message = "Hello, regarding student $studentName at Techno Vision:"
    )
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun StudentViewerContent(
    uiState: StudentViewerUiState,
    onBack: () -> Unit,
    onNavigateToEdit: () -> Unit = {},
    onNavigateToFeeCollection: () -> Unit = {},
    onDial: (String) -> Unit,
    onWhatsApp: (String, String) -> Unit = { _, _ -> },
    onMarkDroppedOut: (String, String) -> Unit = { _, _ -> },
    onReactivate: () -> Unit = {}
) {
    var showDropoutDialog by remember { mutableStateOf(false) }
    val student = uiState.student
    val isLoading = uiState.isLoading
    val expectedTotalFees = uiState.expectedTotalFees
    val totalPaid = uiState.totalPaid
    val calculatedMonthsDue = uiState.calculatedMonthsDue
    val weeklySchedule = uiState.weeklySchedule
    val uiConfig = LocalDeviceUiConfig.current
    val scrollBehavior = TopAppBarDefaults.enterAlwaysScrollBehavior()

    if (showDropoutDialog && student != null) {
        val today = remember {
            val cal = java.util.Calendar.getInstance()
            String.format(
                java.util.Locale.US,
                "%04d-%02d-%02d",
                cal.get(java.util.Calendar.YEAR),
                cal.get(java.util.Calendar.MONTH) + 1,
                cal.get(java.util.Calendar.DAY_OF_MONTH)
            )
        }
        var dropoutDate by remember { mutableStateOf(today) }
        var selectedReason by remember { mutableStateOf("Relocated") }
        var customNote by remember { mutableStateOf("") }
        val reasons = listOf("Relocated", "Financial", "Academic", "Other")

        AlertDialog(
            onDismissRequest = { showDropoutDialog = false },
            title = { Text("Mark Student as Dropped Out") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "${student.fullName} will be excluded from active attendance and future billing.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    if (uiState.outstandingDue > 0L) {
                        Text(
                            text = "Pending dues up to today: ₹${uiState.outstandingDue}",
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                    val isDropoutDateValid = com.soumit.technovision.util.BillingUtils.parseYearMonth(dropoutDate) != null
                    OutlinedTextField(
                        value = dropoutDate,
                        onValueChange = { dropoutDate = it },
                        label = { Text("Effective Date (YYYY-MM-DD)") },
                        isError = !isDropoutDateValid,
                        supportingText = if (!isDropoutDateValid) {
                            { Text("Enter a valid date (e.g. $today)") }
                        } else null,
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text("Reason", style = MaterialTheme.typography.labelMedium)
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        reasons.forEach { reason ->
                            FilterChip(
                                selected = selectedReason == reason,
                                onClick = { selectedReason = reason },
                                label = { Text(reason, maxLines = 1) }
                            )
                        }
                    }
                    if (selectedReason == "Other") {
                        OutlinedTextField(
                            value = customNote,
                            onValueChange = { customNote = it },
                            label = { Text("Specify reason") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            },
            confirmButton = {
                val isDropoutDateValid = com.soumit.technovision.util.BillingUtils.parseYearMonth(dropoutDate) != null
                Button(
                    onClick = {
                        val finalReason = if (selectedReason == "Other" && customNote.isNotBlank()) {
                            customNote.trim()
                        } else {
                            selectedReason
                        }
                        onMarkDroppedOut(dropoutDate.trim(), finalReason)
                        showDropoutDialog = false
                    },
                    enabled = isDropoutDateValid,
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("Confirm Dropout")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDropoutDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            TopAppBar(
                title = { Text("Student Profile & Payments") },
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
        },
        floatingActionButton = {
            if (!isLoading && student != null && (student.phone.isNotBlank() || student.altPhone.isNotBlank() || uiState.canEditStudent)) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (uiState.canEditStudent) {
                        SmallFloatingActionButton(
                            onClick = onNavigateToEdit,
                            shape = FloatingActionButtonDefaults.smallShape,
                            containerColor = MaterialTheme.colorScheme.secondaryContainer,
                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier
                        ) {
                            Icon(Icons.Default.Edit, contentDescription = "Edit Student")
                        }

                        if (student.status == com.soumit.technovision.data.model.StudentStatus.ACTIVE.name) {
                            SmallFloatingActionButton(
                                onClick = { if (!uiState.isUpdatingStatus) showDropoutDialog = true },
                                shape = FloatingActionButtonDefaults.smallShape,
                                containerColor = if (uiState.isUpdatingStatus) MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.5f) else MaterialTheme.colorScheme.errorContainer,
                                contentColor = if (uiState.isUpdatingStatus) MaterialTheme.colorScheme.onErrorContainer.copy(alpha = 0.5f) else MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier
                            ) {
                                Icon(Icons.Default.PersonOff, contentDescription = "Mark Dropped Out")
                            }
                        } else {
                            SmallFloatingActionButton(
                                onClick = { if (!uiState.isUpdatingStatus) onReactivate() },
                                shape = FloatingActionButtonDefaults.smallShape,
                                containerColor = if (uiState.isUpdatingStatus) MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.5f) else MaterialTheme.colorScheme.tertiaryContainer,
                                contentColor = if (uiState.isUpdatingStatus) MaterialTheme.colorScheme.onTertiaryContainer.copy(alpha = 0.5f) else MaterialTheme.colorScheme.onTertiaryContainer,
                                modifier = Modifier
                            ) {
                                Icon(Icons.Default.Refresh, contentDescription = "Reactivate Student")
                            }
                        }
                    }

                    if (student.phone.isNotBlank()) {
                        SmallFloatingActionButton(
                            onClick = { onWhatsApp(student.phone, student.fullName) },
                            shape = FloatingActionButtonDefaults.smallShape,
                            containerColor = MaterialTheme.colorScheme.secondaryContainer,
                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier
                        ) {
                            Icon(Icons.AutoMirrored.Filled.Chat, contentDescription = "WhatsApp")
                        }
                    }

                    if (student.altPhone.isNotBlank()) {
                        SmallFloatingActionButton(
                            onClick = { onDial(student.altPhone) },
                            shape = FloatingActionButtonDefaults.smallShape,
                            containerColor = MaterialTheme.colorScheme.secondaryContainer,
                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier
                        ) {
                            Icon(Icons.Default.PhoneAndroid, contentDescription = "Call Alt Phone")
                        }
                    }

                    if (student.phone.isNotBlank()) {
                        FloatingActionButton(
                            onClick = { onDial(student.phone) },
                            shape = FloatingActionButtonDefaults.shape,
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier
                        ) {
                            Icon(
                                Icons.Default.Call,
                                contentDescription = if (student.altPhone.isNotBlank()) {
                                    "Call Primary Phone"
                                } else {
                                    "Call"
                                }
                            )
                        }
                    }
                }
            }
        }
    ) { padding ->
        if (isLoading) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentAlignment = Alignment.Center
            ) {
                LoadingIndicator()
            }
        } else if (student == null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentAlignment = Alignment.Center
            ) {
                Text(uiState.errorMessage ?: "Student record not found")
            }
        } else {
            val balanceDue = uiState.outstandingDue
            val activeSchedule = weeklySchedule.filter { it.value.isNotBlank() && it.value != "Off" }
            val initials = student.fullName.split(" ")
                .mapNotNull { it.firstOrNull()?.toString() }
                .take(2)
                .joinToString("")
                .uppercase()

            val identityCard: @Composable () -> Unit = {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            Surface(
                                shape = MaterialTheme.shapes.medium,
                                color = MaterialTheme.colorScheme.primaryContainer,
                                modifier = Modifier.size(56.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = initials.ifEmpty { "ST" },
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                }
                            }

                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    text = student.fullName,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        Icons.Default.Phone,
                                        contentDescription = null,
                                        modifier = Modifier.size(14.dp),
                                        tint = MaterialTheme.colorScheme.outline
                                    )
                                    Text(
                                        text = student.phone,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (student.altPhone.isNotBlank()) {
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            Icons.Default.PhoneAndroid,
                                            contentDescription = null,
                                            modifier = Modifier.size(14.dp),
                                            tint = MaterialTheme.colorScheme.outline
                                        )
                                        Text(
                                            text = student.altPhone,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                if (student.email.isNotBlank()) {
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            Icons.Default.Email,
                                            contentDescription = null,
                                            modifier = Modifier.size(14.dp),
                                            tint = MaterialTheme.colorScheme.outline
                                        )
                                        Text(
                                            text = student.email,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            val paymentStatusCard: @Composable () -> Unit = {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(
                        containerColor = when {
                            balanceDue > 0 -> MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.3f)
                            balanceDue < 0 -> MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.3f)
                            else -> MaterialTheme.colorScheme.surface
                        }
                    ),
                    elevation = CardDefaults.cardElevation(
                        defaultElevation = if (balanceDue != 0L) 0.dp else 1.dp
                    )
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                Icons.Default.CurrencyRupee,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = "Payment Status",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }

                        HorizontalDivider(modifier = Modifier.padding(vertical = 2.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Monthly Payment:",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(text = "₹${student.monthlyInstallment}", fontWeight = FontWeight.Medium)
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Admission Date:",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(text = student.admissionDate, fontWeight = FontWeight.Medium)
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Billable Months:",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(text = "$calculatedMonthsDue months", fontWeight = FontWeight.Medium)
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Total Expected:",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(text = "₹$expectedTotalFees", fontWeight = FontWeight.Medium)
                        }
                        val prevDue = student?.previousSessionDue ?: 0L
                        val hasSessionSplit = prevDue > 0L || uiState.paidInSession != totalPaid
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = if (hasSessionSplit) "Paid This Session:" else "Total Paid:",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "₹${if (hasSessionSplit) uiState.paidInSession else totalPaid}",
                                fontWeight = FontWeight.Medium
                            )
                        }
                        if (prevDue > 0L) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "Previous Session Due:",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.error
                                )
                                Text(
                                    text = "₹$prevDue",
                                    fontWeight = FontWeight.Medium,
                                    color = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                        if (hasSessionSplit && totalPaid > 0L) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "All-Time Paid:",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.outline
                                )
                                Text(
                                    text = "₹$totalPaid",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.outline
                                )
                            }
                        }

                        HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Due Balance:",
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = if (balanceDue > 0) "₹$balanceDue (Due)" else "₹0 (Paid)",
                                fontWeight = FontWeight.Bold,
                                color = if (balanceDue > 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                            )
                        }

                        if (balanceDue > 0) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Button(
                                onClick = onNavigateToFeeCollection,
                                modifier = Modifier
                                    .fillMaxWidth(),
                                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
                            ) {
                                Icon(Icons.Default.Payment, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Collect Payment (₹$balanceDue Due)")
                            }
                        }
                    }
                }
            }

            val personalFamilyCard: @Composable () -> Unit = {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "Personal & Family Information",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.Wc, contentDescription = null, modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.outline)
                            Text(text = "Gender: ${student.gender}")
                        }
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.Cake, contentDescription = null, modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.outline)
                            Text(text = "Date of Birth: ${student.dob}")
                        }
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.Man, contentDescription = null, modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.outline)
                            Text(text = "Father's Name: ${student.fatherName}")
                        }
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.Woman, contentDescription = null, modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.outline)
                            Text(text = "Mother's Name: ${student.motherName}")
                        }
                    }
                }
            }

            val academicDetailsCard: @Composable () -> Unit = {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "Academic & School Details",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.School, contentDescription = null, modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.outline)
                            Text(text = "School: ${student.school}")
                        }
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.Class, contentDescription = null, modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.outline)
                            Text(text = "Class: ${student.studentClass}")
                        }
                    }
                }
            }

            val scheduleCard: @Composable () -> Unit = {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "Weekly Batch Schedule",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )

                        if (activeSchedule.isEmpty()) {
                            Text(
                                text = "No active batch schedules assigned.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.outline
                            )
                        } else {
                            activeSchedule.forEach { (day, slot) ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(text = day, fontWeight = FontWeight.Medium)
                                    Text(text = slot, color = MaterialTheme.colorScheme.secondary, fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }
                    }
                }
            }

            if (uiConfig.isExpanded) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding)
                        .adaptiveScreenPadding(compactHorizontal = 16.dp, compactVertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .weight(0.5f)
                            .fillMaxHeight()
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        identityCard()
                        personalFamilyCard()
                        academicDetailsCard()
                        scheduleCard()
                        Spacer(modifier = Modifier.height(72.dp))
                    }
                    Column(
                        modifier = Modifier
                            .weight(0.5f)
                            .fillMaxHeight()
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        paymentStatusCard()
                        StudentPaymentHistoryCard(payments = uiState.paymentHistory)
                        if (uiState.sessionHistory.isNotEmpty()) {
                            StudentSessionHistoryCard(history = uiState.sessionHistory)
                        }
                        Spacer(modifier = Modifier.height(72.dp))
                    }
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding)
                        .verticalScroll(rememberScrollState())
                        .adaptiveScreenPadding(compactHorizontal = 16.dp, compactVertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    identityCard()
                    paymentStatusCard()
                    StudentPaymentHistoryCard(payments = uiState.paymentHistory)
                    if (uiState.sessionHistory.isNotEmpty()) {
                        StudentSessionHistoryCard(history = uiState.sessionHistory)
                    }
                    personalFamilyCard()
                    academicDetailsCard()
                    scheduleCard()
                    Spacer(modifier = Modifier.height(72.dp))
                }
            }
        }
    }
}

@Composable
private fun StudentSessionHistoryCard(
    history: List<SessionHistoryEntry>,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.History,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "Past Sessions",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                Text(
                    text = "${history.size} record${if (history.size == 1) "" else "s"}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

            history.forEachIndexed { index, entry ->
                if (index > 0) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f))
                }
                val outcomeLabel = when (entry.outcome) {
                    "PROMOTE_CONTINUING" -> "Continuing (12m)"
                    "PROMOTE_WITH_BREAK" -> "Exam Break (11m)"
                    "COMPLETE" -> "Completed"
                    else -> entry.outcome
                }
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "${entry.sessionYear.ifBlank { entry.sessionEndDate }} • Class ${entry.studentClass}",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = outcomeLabel,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Text(
                        text = "Paid: ₹${entry.paidInSession} • Carried due: ₹${entry.carryForwardDue}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun StudentPaymentHistoryCard(
    payments: List<FeePaymentModel>
) {
    var showAllPayments by rememberSaveable { mutableStateOf(false) }
    val visiblePayments = if (showAllPayments) payments else payments.take(5)

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ReceiptLong,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "Payment History",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                if (payments.isNotEmpty()) {
                    Text(
                        text = "${payments.size} receipt${if (payments.size == 1) "" else "s"}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (payments.isEmpty()) {
                Text(
                    text = "No payments recorded yet.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.outline
                )
            } else {
                HorizontalDivider(
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                )

                visiblePayments.forEachIndexed { index, payment ->
                    val formattedDate = remember(payment.timestamp) {
                        if (payment.timestamp != null) {
                            SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault())
                                .format(payment.timestamp.toDate())
                        } else {
                            "Just now"
                        }
                    }

                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = formattedDate,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium
                                )
                            }

                            Text(
                                text = "₹${payment.amountPaid}",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }

                        if (payment.receivedBy.isNotBlank()) {
                            Text(
                                text = "Received by ${payment.receivedBy}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        if (payment.remarks.isNotBlank()) {
                            Text(
                                text = payment.remarks,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    if (index < visiblePayments.lastIndex) {
                        HorizontalDivider(
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f),
                            thickness = 0.5.dp
                        )
                    }
                }

                if (payments.size > 5) {
                    TextButton(
                        onClick = { showAllPayments = !showAllPayments },
                        modifier = Modifier.align(Alignment.End),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                    ) {
                        Text(
                            if (showAllPayments) "Show less" else "Show all (${payments.size})"
                        )
                    }
                }
            }
        }
    }
}

@Preview(name = "Light Mode", showBackground = true)
@Composable
fun StudentViewerScreenPreview() {
    val sample = com.soumit.technovision.ui.common.PreviewData.sampleStudent
    val samplePayments = listOf(
        com.soumit.technovision.ui.common.PreviewData.feePayments.first(),
        FeePaymentModel(
            id = "pay_prev_2",
            studentId = sample.id,
            studentName = sample.fullName,
            amountPaid = 500L,
            remarks = "September fee",
            receivedBy = "Soumit Das",
            timestamp = Timestamp(Date(System.currentTimeMillis() - 2592000000L))
        )
    )
    val previewState = StudentViewerUiState(
        student = sample,
        weeklySchedule = sample.weeklySchedule,
        paymentHistory = samplePayments,
        totalPaid = sample.totalPaid,
        calculatedMonthsDue = 8,
        expectedTotalFees = 4000L,
        userRole = "owner",
        isLoading = false
    )
    TechnoVisionTheme {
        PreviewAdaptiveNavScaffold(selectedTab = PreviewNavTab.STUDENTS) {
            StudentViewerContent(uiState = previewState, onBack = {}, onDial = {})
        }
    }
}
