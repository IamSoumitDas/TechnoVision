package com.soumit.technovision.ui.screens.payments

import android.content.Context
import android.content.res.Configuration
import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.soumit.technovision.data.model.FeePaymentModel
import com.soumit.technovision.data.model.StudentModel
import com.soumit.technovision.ui.common.AdaptiveCenteredContainer
import com.soumit.technovision.ui.common.AdaptiveTwoPaneLayout
import com.soumit.technovision.ui.common.LocalDeviceUiConfig
import com.soumit.technovision.ui.common.PreviewAdaptiveNavScaffold
import com.soumit.technovision.ui.common.PreviewNavTab
import com.soumit.technovision.ui.common.adaptiveScreenPadding
import com.soumit.technovision.ui.common.safeOpenWhatsApp
import com.soumit.technovision.ui.common.tvFocusHighlight
import com.soumit.technovision.ui.common.tvTextFieldKeyHandling
import com.soumit.technovision.ui.theme.TechnoVisionTheme
import java.text.SimpleDateFormat
import java.util.*

@Composable
fun PaymentsScreen(
    onBack: () -> Unit,
    onNavigateToGlobalHistory: () -> Unit = {},
    viewModel: PaymentsViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current

    LaunchedEffect(uiState.userMessage) {
        uiState.userMessage?.let { msg ->
            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
            viewModel.clearUserMessage()
        }
    }

    PaymentsContent(
        uiState = uiState,
        onBack = onBack,
        onNavigateToGlobalHistory = onNavigateToGlobalHistory,
        onSelectStudent = viewModel::onSelectStudent,
        onChangeStudent = viewModel::clearSelectedStudent,
        onSearchQueryChange = viewModel::onSearchQueryChanged,
        onAmountChange = viewModel::onAmountChanged,
        onMethodChange = viewModel::onMethodChanged,
        onRemarksChange = viewModel::onRemarksChanged,
        onPaymentDateChange = viewModel::onPaymentDateChanged,
        onSetDatePickerVisible = viewModel::setDatePickerVisible,
        onSetMethodExpanded = viewModel::setMethodDropdownExpanded,
        onSetPaymentToDelete = viewModel::setPaymentToDelete,
        onSubmitPayment = { viewModel.submitPayment {} },
        onConfirmDeletePayment = { viewModel.deletePayment {} },
        onDismissReceiptDialog = viewModel::dismissReceiptDialog,
        onShareReceiptWhatsApp = { payment, student ->
            shareReceiptOnWhatsApp(context, payment, student)
        }
    )
}

private fun shareReceiptOnWhatsApp(context: Context, payment: FeePaymentModel, student: StudentModel?) {
    val phone = student?.phone?.ifBlank { student.altPhone } ?: ""
    val studentName = student?.fullName ?: payment.studentName
    val receiptDate = if (payment.timestamp != null) {
        SimpleDateFormat("dd/MM/yyyy", Locale.US).format(payment.timestamp.toDate())
    } else "Today"

    val message = """
        *Techno Vision - Fee Payment Receipt*
        ------------------------------------
        Student Name: $studentName
        Amount Paid: ₹${payment.amountPaid}
        Payment Mode: ${payment.paymentMethod}
        Date: $receiptDate
        Received By: ${payment.receivedBy.ifBlank { "Administration" }}
        ${if (payment.remarks.isNotBlank()) "Remarks: ${payment.remarks}\n" else ""}
        Thank you! For any queries, contact Techno Vision administration.
    """.trimIndent()

    safeOpenWhatsApp(context = context, rawPhone = phone, message = message)
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun PaymentsContent(
    uiState: PaymentsUiState,
    onBack: () -> Unit,
    onNavigateToGlobalHistory: () -> Unit,
    onSelectStudent: (StudentModel) -> Unit,
    onChangeStudent: () -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onAmountChange: (String) -> Unit,
    onMethodChange: (String) -> Unit,
    onRemarksChange: (String) -> Unit,
    onPaymentDateChange: (String) -> Unit,
    onSetDatePickerVisible: (Boolean) -> Unit,
    onSetMethodExpanded: (Boolean) -> Unit,
    onSetPaymentToDelete: (FeePaymentModel?) -> Unit,
    onSubmitPayment: () -> Unit,
    onConfirmDeletePayment: () -> Unit,
    onDismissReceiptDialog: () -> Unit = {},
    onShareReceiptWhatsApp: (FeePaymentModel, StudentModel?) -> Unit = { _, _ -> }
) {
    val paymentMethods = listOf("Cash", "UPI", "Bank Transfer", "Other")

    // Date Picker Dialog
    if (uiState.showDatePicker) {
        val datePickerState = rememberDatePickerState(
            initialSelectedDateMillis = System.currentTimeMillis()
        )
        DatePickerDialog(
            onDismissRequest = { onSetDatePickerVisible(false) },
            confirmButton = {
                TextButton(
                    onClick = {
                        datePickerState.selectedDateMillis?.let { millis ->
                            val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
                                timeInMillis = millis
                            }
                            val formatted = String.format(
                                Locale.US,
                                "%02d/%02d/%04d",
                                cal.get(Calendar.DAY_OF_MONTH),
                                cal.get(Calendar.MONTH) + 1,
                                cal.get(Calendar.YEAR)
                            )
                            onPaymentDateChange(formatted)
                        }
                        onSetDatePickerVisible(false)
                    }
                ) {
                    Text("Select")
                }
            },
            dismissButton = {
                TextButton(onClick = { onSetDatePickerVisible(false) }) {
                    Text("Cancel")
                }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }

    // Delete Payment Confirmation Dialog (Owner Only)
    if (uiState.paymentToDelete != null) {
        val target = uiState.paymentToDelete
        val paymentFormattedDate = remember(target.timestamp) {
            if (target.timestamp != null) {
                SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault()).format(target.timestamp.toDate())
            } else "Recent"
        }

        AlertDialog(
            onDismissRequest = { if (!uiState.isDeletingPayment) onSetPaymentToDelete(null) },
            icon = { Icon(Icons.Default.Warning, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
            title = { Text("Delete Payment Receipt?") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Delete this payment receipt permanently?")
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text("Student: ${target.studentName.ifBlank { uiState.selectedStudent?.fullName ?: "Student" }}", fontWeight = FontWeight.Bold)
                            Text("Amount: ₹${target.amountPaid} via ${target.paymentMethod}")
                            Text("Date: $paymentFormattedDate", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.outline)
                        }
                    }
                    Text(
                        "This permanently removes the receipt and adds ₹${target.amountPaid} back to the student's due balance.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = onConfirmDeletePayment,
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    enabled = !uiState.isDeletingPayment
                ) {
                    if (uiState.isDeletingPayment) {
                        CircularWavyProgressIndicator(modifier = Modifier.size(18.dp), color = MaterialTheme.colorScheme.onError)
                    } else {
                        Text("Delete Receipt")
                    }
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { onSetPaymentToDelete(null) },
                    enabled = !uiState.isDeletingPayment
                ) {
                    Text("Cancel")
                }
            }
        )
    }

    // Payment Success Receipt Modal Dialog
    if (uiState.lastRecordedPayment != null) {
        val receipt = uiState.lastRecordedPayment
        val student = uiState.selectedStudent
        val receiptDate = remember(receipt.timestamp) {
            if (receipt.timestamp != null) {
                SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault()).format(receipt.timestamp.toDate())
            } else "Today"
        }

        AlertDialog(
            onDismissRequest = onDismissReceiptDialog,
            icon = {
                Icon(
                    Icons.Default.CheckCircle,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(36.dp)
                )
            },
            title = {
                Text(
                    text = "Payment Receipt",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f),
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = "₹${receipt.amountPaid}",
                                style = MaterialTheme.typography.headlineMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = "Paid via ${receipt.paymentMethod}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    }

                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("Student:", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.outline)
                                Text(receipt.studentName, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("Date & Time:", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.outline)
                                Text(receiptDate, style = MaterialTheme.typography.bodySmall)
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("Received By:", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.outline)
                                Text(receipt.receivedBy.ifBlank { "Administration" }, style = MaterialTheme.typography.bodySmall)
                            }
                            if (receipt.remarks.isNotBlank()) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text("Remarks:", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.outline)
                                    Text(receipt.remarks, style = MaterialTheme.typography.bodySmall)
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onShareReceiptWhatsApp(receipt, student)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF25D366))
                ) {
                    Icon(
                        Icons.AutoMirrored.Filled.Chat,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                        tint = Color.White
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Share on WhatsApp", color = Color.White)
                }
            },
            dismissButton = {
                TextButton(onClick = onDismissReceiptDialog) {
                    Text("Done")
                }
            }
        )
    }

    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()
    val uiConfig = LocalDeviceUiConfig.current

    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            TopAppBar(
                title = { Text("Payments") },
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
        if (uiState.isLoadingStudents) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentAlignment = Alignment.Center
            ) {
                LoadingIndicator()
            }
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .adaptiveScreenPadding(compactHorizontal = 16.dp, compactVertical = 12.dp)
            ) {
                if (uiState.selectedStudent == null || uiState.selectedStudent.id.isBlank()) {
                    AdaptiveCenteredContainer(maxWidth = 880.dp) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            if (!uiState.isOnline) {
                                com.soumit.technovision.ui.common.OfflineWarningBanner(
                                    message = "Connect to the internet to record payments."
                                )
                            }

                            Text(
                                text = "Record Payment",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold
                            )

                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(
                                    value = uiState.searchQuery,
                                    onValueChange = onSearchQueryChange,
                                    label = { Text("Search Student") },
                                    placeholder = { Text("Search by name, class, or phone...") },
                                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                                    trailingIcon = {
                                        if (uiState.searchQuery.isNotBlank()) {
                                            IconButton(onClick = { onSearchQueryChange("") }) {
                                                Icon(Icons.Default.Close, contentDescription = "Clear search")
                                            }
                                        }
                                    },
                                    singleLine = true,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .tvTextFieldKeyHandling(moveFocusNextOnEnter = false)
                                )

                                if (uiState.filteredStudents.isEmpty()) {
                                    Card(
                                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Box(modifier = Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                                            Text(
                                                text = if (uiState.searchQuery.isBlank()) "No students registered yet"
                                                else "No students match \"${uiState.searchQuery}\"",
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = MaterialTheme.colorScheme.outline
                                            )
                                        }
                                    }
                                } else {
                                    Text(
                                        text = "Students (${uiState.filteredStudents.size}) • Tap to select",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.outline,
                                        fontWeight = FontWeight.SemiBold
                                    )

                                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        uiState.filteredStudents.take(15).forEach { student ->
                                            Card(
                                                onClick = { onSelectStudent(student) },
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .tvFocusHighlight(),
                                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
                                            ) {
                                                Row(
                                                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Column(verticalArrangement = Arrangement.spacedBy(2.dp), modifier = Modifier.weight(1f)) {
                                                        Text(
                                                            text = student.fullName,
                                                            style = MaterialTheme.typography.titleSmall,
                                                            fontWeight = FontWeight.Bold
                                                        )
                                                        Text(
                                                            text = "Class: ${student.studentClass} • ${student.school.ifBlank { "No School" }}",
                                                            style = MaterialTheme.typography.bodySmall,
                                                            color = MaterialTheme.colorScheme.outline
                                                        )
                                                        if (student.phone.isNotBlank()) {
                                                            Text(
                                                                text = "Phone: ${student.phone}",
                                                                style = MaterialTheme.typography.labelSmall,
                                                                color = MaterialTheme.colorScheme.outline
                                                            )
                                                        }
                                                    }
                                                    val due = com.soumit.technovision.util.BillingUtils.calculateSessionDues(student).totalDue
                                                    Surface(
                                                        color = if (due > 0L) {
                                                            MaterialTheme.colorScheme.errorContainer
                                                        } else {
                                                            MaterialTheme.colorScheme.primaryContainer
                                                        },
                                                        shape = MaterialTheme.shapes.small
                                                    ) {
                                                        Text(
                                                            text = if (due > 0L) "Due: ₹$due" else "Settled",
                                                            style = MaterialTheme.typography.labelSmall,
                                                            fontWeight = FontWeight.Bold,
                                                            color = if (due > 0L) {
                                                                MaterialTheme.colorScheme.onErrorContainer
                                                            } else {
                                                                MaterialTheme.colorScheme.onPrimaryContainer
                                                            },
                                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                                        )
                                                    }
                                                }
                                            }
                                        }

                                        if (uiState.filteredStudents.size > 15) {
                                            Text(
                                                text = "Showing first 15 of ${uiState.filteredStudents.size} students. Type above to refine search.",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.outline
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                } else {
                    val student = uiState.selectedStudent
                    val balanceDue = uiState.balanceDue

                    val studentSummarySection: @Composable () -> Unit = {
                        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                            if (!uiState.isOnline) {
                                com.soumit.technovision.ui.common.OfflineWarningBanner(
                                    message = "Connect to the internet to record payments."
                                )
                            }

                            Text(
                                text = "Record Payment",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold
                            )

                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                colors = CardDefaults.cardColors(
                                    containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f)
                                )
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(verticalArrangement = Arrangement.spacedBy(2.dp), modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = student.fullName,
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = "Class: ${student.studentClass} • ${student.school.ifBlank { "No School" }}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.outline
                                        )
                                        if (student.phone.isNotBlank()) {
                                            Text(
                                                text = "Phone: ${student.phone}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.outline
                                            )
                                        }
                                    }
                                    OutlinedButton(
                                        onClick = onChangeStudent,
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                                        modifier = Modifier.tvFocusHighlight()
                                    ) {
                                        Text("Change")
                                    }
                                }
                            }

                            Card(
                                colors = CardDefaults.cardColors(
                                    containerColor = when {
                                        balanceDue > 0 -> MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.35f)
                                        balanceDue < 0 -> MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.35f)
                                        else -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f)
                                    }
                                ),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "Monthly Payment",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.outline
                                        )
                                        Text(
                                            text = "₹${student.monthlyInstallment}",
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                    HorizontalDivider(
                                        modifier = Modifier.padding(vertical = 4.dp),
                                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                                    )
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(text = "Total Expected: ₹${uiState.expectedTotalFees}", style = MaterialTheme.typography.bodySmall)
                                        Text(text = "Total Paid: ₹${uiState.totalPaid}", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                                    }
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = when {
                                            balanceDue > 0 -> "Due Balance: ₹$balanceDue"
                                            balanceDue < 0 -> "Advance: ₹${-balanceDue}"
                                            else -> "Balance: Paid"
                                        },
                                        fontWeight = FontWeight.Bold,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = when {
                                            balanceDue > 0 -> MaterialTheme.colorScheme.error
                                            balanceDue < 0 -> MaterialTheme.colorScheme.tertiary
                                            else -> MaterialTheme.colorScheme.primary
                                        }
                                    )
                                }
                            }
                        }
                    }

                    val paymentFormSection: @Composable () -> Unit = {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                OutlinedTextField(
                                    value = uiState.amountPaid,
                                    onValueChange = onAmountChange,
                                    label = { Text("Payment Amount (₹)") },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .tvTextFieldKeyHandling()
                                )

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    if (balanceDue > 0) {
                                        SuggestionChip(
                                            onClick = { onAmountChange(balanceDue.toString()) },
                                            label = { Text("Full Due (₹$balanceDue)", style = MaterialTheme.typography.labelSmall) }
                                        )
                                    }
                                    SuggestionChip(
                                        onClick = { onAmountChange(student.monthlyInstallment.toString()) },
                                        label = { Text("1 Month (₹${student.monthlyInstallment})", style = MaterialTheme.typography.labelSmall) }
                                    )
                                    if (uiState.amountPaid.isNotBlank()) {
                                        SuggestionChip(
                                            onClick = { onAmountChange("") },
                                            label = { Text("Clear", style = MaterialTheme.typography.labelSmall) }
                                        )
                                    }
                                }
                            }

                            OutlinedTextField(
                                value = uiState.paymentDateStr,
                                onValueChange = {},
                                readOnly = true,
                                label = { Text("Payment Date") },
                                trailingIcon = {
                                    IconButton(onClick = { onSetDatePickerVisible(true) }) {
                                        Icon(Icons.Default.DateRange, contentDescription = "Pick Date")
                                    }
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .tvFocusHighlight()
                                    .clickable { onSetDatePickerVisible(true) }
                            )

                            ExposedDropdownMenuBox(
                                expanded = uiState.methodExpanded,
                                onExpandedChange = onSetMethodExpanded,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                OutlinedTextField(
                                    value = uiState.selectedMethod,
                                    onValueChange = {},
                                    readOnly = true,
                                    label = { Text("Payment Method") },
                                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = uiState.methodExpanded) },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .tvFocusHighlight()
                                        .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable, true)
                                )
                                ExposedDropdownMenu(
                                    expanded = uiState.methodExpanded,
                                    onDismissRequest = { onSetMethodExpanded(false) }
                                ) {
                                    paymentMethods.forEach { method ->
                                        DropdownMenuItem(
                                            text = { Text(method) },
                                            onClick = { onMethodChange(method) }
                                        )
                                    }
                                }
                            }

                            OutlinedTextField(
                                value = uiState.remarks,
                                onValueChange = onRemarksChange,
                                label = { Text("Remarks / Receipt Notes (Optional)") },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .tvTextFieldKeyHandling(moveFocusNextOnEnter = false)
                            )

                            Spacer(modifier = Modifier.height(4.dp))

                            if (uiState.isSaving) {
                                Box(
                                    modifier = Modifier.fillMaxWidth(),
                                    contentAlignment = Alignment.Center
                                ) {
                                    LoadingIndicator()
                                }
                            } else {
                                Button(
                                    onClick = onSubmitPayment,
                                    enabled = uiState.isOnline && uiState.amountPaid.isNotBlank(),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .tvFocusHighlight()
                                ) {
                                    if (!uiState.isOnline) {
                                        Icon(Icons.Default.WifiOff, contentDescription = null, modifier = Modifier.padding(end = 8.dp))
                                        Text("Connect to Internet")
                                    } else {
                                        Icon(Icons.Default.Payment, contentDescription = null, modifier = Modifier.padding(end = 8.dp))
                                        Text("Record Payment")
                                    }
                                }
                            }
                        }
                    }

                    val paymentHistorySection: @Composable () -> Unit = {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = "Payment History for ${student.fullName} (${uiState.paymentHistory.size})",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.secondary
                            )

                            if (uiState.paymentHistory.isEmpty()) {
                                Text(
                                    text = "No payment records yet",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.outline
                                )
                            } else {
                                val canDelete = uiState.currentUserRole.equals("owner", ignoreCase = true) && uiState.isOnline
                                uiState.paymentHistory.forEach { payment ->
                                    PaymentHistoryCard(
                                        payment = payment,
                                        showStudentName = false,
                                        canDelete = canDelete,
                                        onDeleteClick = { onSetPaymentToDelete(payment) },
                                        modifier = Modifier.tvFocusHighlight()
                                    )
                                }
                            }
                        }
                    }

                    if (uiConfig.isExpanded) {
                        AdaptiveTwoPaneLayout(
                            primaryWeight = 0.45f,
                            secondaryWeight = 0.55f,
                            primaryPane = {
                                Column(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .verticalScroll(rememberScrollState()),
                                    verticalArrangement = Arrangement.spacedBy(16.dp)
                                ) {
                                    studentSummarySection()
                                    paymentFormSection()
                                }
                            },
                            secondaryPane = {
                                Column(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .verticalScroll(rememberScrollState()),
                                    verticalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    paymentHistorySection()
                                }
                            }
                        )
                    } else {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            studentSummarySection()
                            paymentFormSection()
                            HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
                            paymentHistorySection()
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun PaymentHistoryCard(
    payment: FeePaymentModel,
    showStudentName: Boolean = true,
    studentSubtitle: String? = null,
    canDelete: Boolean = false,
    onDeleteClick: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val formattedDate = remember(payment.timestamp) {
        if (payment.timestamp != null) {
            SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault()).format(payment.timestamp.toDate())
        } else {
            "Just now"
        }
    }

    Card(
        modifier = modifier.fillMaxWidth(),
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
                verticalAlignment = Alignment.Top
            ) {
                if (showStudentName) {
                    Row(
                        modifier = Modifier.weight(1f),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primaryContainer,
                            modifier = Modifier.size(38.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Default.Person,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                        Column(modifier = Modifier.padding(end = 8.dp)) {
                            Text(
                                text = payment.studentName.ifBlank { "Unknown Student" },
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            if (!studentSubtitle.isNullOrBlank()) {
                                Text(
                                    text = studentSubtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.outline
                                )
                            }
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Payment,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Payment Received",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "₹${payment.amountPaid}",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.primary
                    )

                    if (canDelete) {
                        IconButton(
                            onClick = onDeleteClick,
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.DeleteOutline,
                                contentDescription = "Delete payment",
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }

            HorizontalDivider(
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f),
                thickness = 0.5.dp
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        color = when (payment.paymentMethod) {
                            "UPI" -> MaterialTheme.colorScheme.tertiaryContainer
                            "Cash" -> MaterialTheme.colorScheme.secondaryContainer
                            else -> MaterialTheme.colorScheme.surfaceVariant
                        },
                        shape = MaterialTheme.shapes.extraSmall
                    ) {
                        Text(
                            text = payment.paymentMethod,
                            style = MaterialTheme.typography.labelSmall,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            color = when (payment.paymentMethod) {
                                "UPI" -> MaterialTheme.colorScheme.onTertiaryContainer
                                "Cash" -> MaterialTheme.colorScheme.onSecondaryContainer
                                else -> MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            fontWeight = FontWeight.Bold
                        )
                    }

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
                            text = "Received by: ${payment.receivedBy.ifBlank { "Staff" }}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.outline
                        )
                    }
                }

                Text(
                    text = formattedDate,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.outline
                )
            }

            if (payment.remarks.isNotBlank()) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                    shape = MaterialTheme.shapes.extraSmall,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Note: ${payment.remarks}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }
        }
    }
}

@Preview(name = "Light Mode", showBackground = true)
@Composable
fun PaymentsScreenPreviewLight() {
    TechnoVisionTheme(darkTheme = false) {
        PreviewAdaptiveNavScaffold(selectedTab = PreviewNavTab.PAYMENTS) {
            PaymentsContent(
                uiState = PaymentsUiState(
                    studentList = com.soumit.technovision.ui.common.PreviewData.students,
                    selectedStudent = com.soumit.technovision.ui.common.PreviewData.students[0],
                    expectedTotalFees = 4000L,
                    totalPaid = 3500L,
                    amountPaid = "500",
                    paymentHistory = com.soumit.technovision.ui.common.PreviewData.feePayments,
                    isLoadingStudents = false,
                    currentUserRole = "owner"
                ),
                onBack = {},
                onNavigateToGlobalHistory = {},
                onSelectStudent = {},
                onChangeStudent = {},
                onSearchQueryChange = {},
                onAmountChange = {},
                onMethodChange = {},
                onRemarksChange = {},
                onPaymentDateChange = {},
                onSetDatePickerVisible = {},
                onSetMethodExpanded = {},
                onSetPaymentToDelete = {},
                onSubmitPayment = {},
                onConfirmDeletePayment = {}
            )
        }
    }
}

@Preview(name = "Dark Mode", showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
fun PaymentsScreenPreviewDark() {
    TechnoVisionTheme(darkTheme = true) {
        PreviewAdaptiveNavScaffold(selectedTab = PreviewNavTab.PAYMENTS) {
            PaymentsContent(
                uiState = PaymentsUiState(
                    studentList = com.soumit.technovision.ui.common.PreviewData.students,
                    selectedStudent = com.soumit.technovision.ui.common.PreviewData.students[0],
                    expectedTotalFees = 4000L,
                    totalPaid = 3500L,
                    amountPaid = "500",
                    paymentHistory = com.soumit.technovision.ui.common.PreviewData.feePayments,
                    isLoadingStudents = false,
                    currentUserRole = "owner"
                ),
                onBack = {},
                onNavigateToGlobalHistory = {},
                onSelectStudent = {},
                onChangeStudent = {},
                onSearchQueryChange = {},
                onAmountChange = {},
                onMethodChange = {},
                onRemarksChange = {},
                onPaymentDateChange = {},
                onSetDatePickerVisible = {},
                onSetMethodExpanded = {},
                onSetPaymentToDelete = {},
                onSubmitPayment = {},
                onConfirmDeletePayment = {}
            )
        }
    }
}

@Preview(name = "Student Picker - Light", showBackground = true)
@Composable
fun PaymentsStudentPickerPreviewLight() {
    TechnoVisionTheme(darkTheme = false) {
        PreviewAdaptiveNavScaffold(selectedTab = PreviewNavTab.PAYMENTS) {
            PaymentsContent(
                uiState = PaymentsUiState(
                    studentList = com.soumit.technovision.ui.common.PreviewData.students,
                    filteredStudents = com.soumit.technovision.ui.common.PreviewData.students,
                    selectedStudent = null,
                    isLoadingStudents = false,
                    currentUserRole = "owner"
                ),
                onBack = {},
                onNavigateToGlobalHistory = {},
                onSelectStudent = {},
                onChangeStudent = {},
                onSearchQueryChange = {},
                onAmountChange = {},
                onMethodChange = {},
                onRemarksChange = {},
                onPaymentDateChange = {},
                onSetDatePickerVisible = {},
                onSetMethodExpanded = {},
                onSetPaymentToDelete = {},
                onSubmitPayment = {},
                onConfirmDeletePayment = {}
            )
        }
    }
}

@Preview(name = "Student Picker - Dark", showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
fun PaymentsStudentPickerPreviewDark() {
    TechnoVisionTheme(darkTheme = true) {
        PreviewAdaptiveNavScaffold(selectedTab = PreviewNavTab.PAYMENTS) {
            PaymentsContent(
                uiState = PaymentsUiState(
                    studentList = com.soumit.technovision.ui.common.PreviewData.students,
                    filteredStudents = com.soumit.technovision.ui.common.PreviewData.students,
                    selectedStudent = null,
                    isLoadingStudents = false,
                    currentUserRole = "owner"
                ),
                onBack = {},
                onNavigateToGlobalHistory = {},
                onSelectStudent = {},
                onChangeStudent = {},
                onSearchQueryChange = {},
                onAmountChange = {},
                onMethodChange = {},
                onRemarksChange = {},
                onPaymentDateChange = {},
                onSetDatePickerVisible = {},
                onSetMethodExpanded = {},
                onSetPaymentToDelete = {},
                onSubmitPayment = {},
                onConfirmDeletePayment = {}
            )
        }
    }
}
