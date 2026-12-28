package com.soumit.technovision.ui.screens.calls

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import android.content.res.Configuration
import androidx.compose.ui.tooling.preview.Preview
import com.soumit.technovision.data.model.EnquiryModel
import com.soumit.technovision.ui.common.AdaptiveCenteredContainer
import com.soumit.technovision.ui.common.adaptiveScreenPadding
import com.soumit.technovision.ui.theme.TechnoVisionTheme
import java.time.LocalDate

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BulkImportScreen(
    onBack: () -> Unit,
    viewModel: BulkImportViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    var clearInputToken by rememberSaveable { mutableIntStateOf(0) }

    LaunchedEffect(uiState.errorMessage, uiState.successMessage) {
        uiState.errorMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.clearMessages()
        }
        uiState.successMessage?.let { msg ->
            clearInputToken++
            snackbarHostState.showSnackbar(msg)
            viewModel.clearMessages()
        }
    }

    BulkImportScreenContent(
        existingFolders = uiState.folderNames,
        enquiriesKey = uiState.enquiries,
        isLoading = uiState.isLoading,
        clearInputToken = clearInputToken,
        snackbarHostState = snackbarHostState,
        onPreviewNumbers = viewModel::previewBulkNumbers,
        onBack = onBack,
        onImport = { rawText, source, date, folderName ->
            viewModel.importBulkPhoneNumbers(rawText, source, date, folderName)
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BulkImportScreenContent(
    existingFolders: List<String> = emptyList(),
    enquiriesKey: Any? = null,
    isLoading: Boolean = false,
    clearInputToken: Int = 0,
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() },
    onPreviewNumbers: (String) -> BulkImportPreview = { BulkImportPreview(0, 0, 0) },
    onBack: () -> Unit,
    onImport: (rawText: String, source: String, date: String, folderName: String) -> Unit
) {
    val scrollBehavior = TopAppBarDefaults.enterAlwaysScrollBehavior()
    var rawText by rememberSaveable { mutableStateOf("") }
    var source by rememberSaveable { mutableStateOf("Management") }
    var followUpDate by rememberSaveable { mutableStateOf(LocalDate.now().toString()) }
    var folderName by rememberSaveable { mutableStateOf("") }

    var lastConsumedClearToken by rememberSaveable { mutableIntStateOf(0) }
    LaunchedEffect(clearInputToken) {
        if (clearInputToken > lastConsumedClearToken) {
            rawText = ""
            lastConsumedClearToken = clearInputToken
        }
    }

    val parsedCount by remember(rawText) {
        derivedStateOf {
            val tokens = BulkImportViewModel.extractTokens(rawText)
            val set = mutableSetOf<String>()
            for (token in tokens) {
                val digits = token.filter { it.isDigit() }
                if (digits.length >= 10) {
                    val ten = digits.takeLast(10)
                    if (ten.length == 10 && ten.first() in '6'..'9') {
                        set.add(ten)
                    }
                }
            }
            set.size
        }
    }

    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = { Text("Bulk Import") },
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
        AdaptiveCenteredContainer(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            maxWidth = 720.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .adaptiveScreenPadding(compactHorizontal = 16.dp, compactVertical = 12.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.ContentPaste,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "Import Phone Numbers",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                }

                // Paste Input Field
                OutlinedTextField(
                    value = rawText,
                    onValueChange = { rawText = it },
                    label = { Text("Phone Numbers") },
                    placeholder = {
                        Text("9830012345\n9876543210\n9123456789")
                    },
                    minLines = 6,
                    maxLines = 12,
                    modifier = Modifier.fillMaxWidth()
                )

                // Detected count & duplicate/invalid preview
                val preview = remember(rawText, enquiriesKey) { onPreviewNumbers(rawText) }
                if (parsedCount > 0 || preview.duplicateCount > 0 || preview.invalidCount > 0) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.CheckCircle,
                                contentDescription = null,
                                tint = if (preview.validCount > 0) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.error
                                },
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = buildString {
                                    append("${preview.validCount} valid")
                                    if (preview.duplicateCount > 0) append(" • ${preview.duplicateCount} duplicate")
                                    if (preview.invalidCount > 0) append(" • ${preview.invalidCount} invalid")
                                },
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold,
                                color = if (preview.validCount > 0) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.error
                                }
                            )
                        }
                        if (preview.duplicateFolders.isNotEmpty()) {
                            val folderSummary = preview.duplicateFolders.entries
                                .sortedByDescending { it.value }
                                .joinToString(", ") { "${it.key} (${it.value})" }
                            Text(
                                text = "Already saved in: $folderSummary",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                // Lead Source
                Column {
                    Text("Source", style = MaterialTheme.typography.labelMedium)
                    Spacer(modifier = Modifier.height(6.dp))
                    com.soumit.technovision.ui.common.AppFilterChipRow(
                        items = EnquiryModel.SOURCE_OPTIONS,
                        selectedItem = source,
                        onItemSelected = { source = it },
                        label = { it },
                        horizontalSpacing = 6.dp
                    )
                }

                // Initial Callback / Follow-up Schedule
                Column {
                    Text("Follow-up Date", style = MaterialTheme.typography.labelMedium)
                    Spacer(modifier = Modifier.height(6.dp))

                    val today = LocalDate.now().toString()
                    val tomorrow = LocalDate.now().plusDays(1).toString()
                    val in3Days = LocalDate.now().plusDays(3).toString()

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        SuggestionChip(
                            onClick = { followUpDate = today },
                            label = { Text("Today") },
                            colors = if (followUpDate == today) SuggestionChipDefaults.suggestionChipColors(containerColor = MaterialTheme.colorScheme.primaryContainer) else SuggestionChipDefaults.suggestionChipColors()
                        )
                        SuggestionChip(
                            onClick = { followUpDate = tomorrow },
                            label = { Text("Tomorrow") },
                            colors = if (followUpDate == tomorrow) SuggestionChipDefaults.suggestionChipColors(containerColor = MaterialTheme.colorScheme.primaryContainer) else SuggestionChipDefaults.suggestionChipColors()
                        )
                        SuggestionChip(
                            onClick = { followUpDate = in3Days },
                            label = { Text("In 3 Days") },
                            colors = if (followUpDate == in3Days) SuggestionChipDefaults.suggestionChipColors(containerColor = MaterialTheme.colorScheme.primaryContainer) else SuggestionChipDefaults.suggestionChipColors()
                        )
                        SuggestionChip(
                            onClick = { followUpDate = "" },
                            label = { Text("No Date") },
                            colors = if (followUpDate.isBlank()) SuggestionChipDefaults.suggestionChipColors(containerColor = MaterialTheme.colorScheme.primaryContainer) else SuggestionChipDefaults.suggestionChipColors()
                        )
                    }
                }

                // Folder / School Name (Required)
                Column {
                    Text("Folder / School Name *", style = MaterialTheme.typography.labelMedium)
                    Spacer(modifier = Modifier.height(6.dp))
                    OutlinedTextField(
                        value = folderName,
                        onValueChange = { folderName = it },
                        label = { Text("Folder Name *") },
                        placeholder = { Text("e.g. St. Xavier's High School") },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Default.Folder,
                                contentDescription = null
                            )
                        },
                        supportingText = if (folderName.isBlank()) {
                            { Text("Required — every contact must belong to a folder") }
                        } else null,
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (existingFolders.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(6.dp))
                        com.soumit.technovision.ui.common.AppFilterChipRow(
                            items = existingFolders,
                            selectedItem = existingFolders.firstOrNull { folderName.trim().equals(it, ignoreCase = true) } ?: "",
                            onItemSelected = { folderName = it },
                            label = { it },
                            horizontalSpacing = 6.dp
                        )
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))

                // Import Button
                val hasFolder = folderName.isNotBlank()
                val canImport = !isLoading && preview.validCount > 0 && hasFolder
                Button(
                    onClick = {
                        onImport(rawText, source, followUpDate, folderName.trim())
                    },
                    enabled = canImport,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                ) {
                    Text(
                        when {
                            isLoading -> "Importing..."
                            parsedCount == 0 -> "Paste Numbers to Import"
                            preview.validCount == 0 -> "All Numbers Already Exist"
                            !hasFolder -> "Enter Folder Name to Import"
                            else -> "Import ${preview.validCount} Numbers"
                        }
                    )
                }
            }
        }
    }
}

@Preview(name = "Bulk Import - Light Mode", showBackground = true)
@Composable
fun BulkImportScreenPreviewLight() {
    TechnoVisionTheme(darkTheme = false) {
        BulkImportScreenContent(
            existingFolders = listOf("St. Xavier's", "DPS", "Loreto House"),
            onPreviewNumbers = { BulkImportPreview(validCount = 3, duplicateCount = 1, invalidCount = 0) },
            onBack = {},
            onImport = { _, _, _, _ -> }
        )
    }
}

@Preview(name = "Bulk Import - Dark Mode", showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
fun BulkImportScreenPreviewDark() {
    TechnoVisionTheme(darkTheme = true) {
        BulkImportScreenContent(
            existingFolders = listOf("St. Xavier's", "DPS", "Loreto House"),
            onPreviewNumbers = { BulkImportPreview(validCount = 3, duplicateCount = 1, invalidCount = 0) },
            onBack = {},
            onImport = { _, _, _, _ -> }
        )
    }
}

