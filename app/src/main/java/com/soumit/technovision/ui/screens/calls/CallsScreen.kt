package com.soumit.technovision.ui.screens.calls

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.PhoneMissed
import androidx.compose.material.icons.automirrored.filled.PlaylistAdd
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import android.content.res.Configuration
import androidx.compose.ui.tooling.preview.Preview
import com.soumit.technovision.data.model.CallLogModel
import com.soumit.technovision.data.model.EnquiryModel
import com.soumit.technovision.ui.common.ConnectedButtonOption
import com.soumit.technovision.ui.common.ExpressiveConnectedButtonGroup
import com.soumit.technovision.ui.common.LocalDeviceUiConfig
import com.soumit.technovision.ui.common.PreviewAdaptiveNavScaffold
import com.soumit.technovision.ui.common.PreviewNavTab
import com.soumit.technovision.ui.common.adaptiveScreenPadding
import com.soumit.technovision.ui.common.safeDialPhone
import com.soumit.technovision.ui.common.safeOpenWhatsApp
import com.soumit.technovision.ui.screens.calls.components.AddEditEnquiryBottomSheet
import com.soumit.technovision.ui.screens.calls.components.BulkImportBottomSheet
import com.soumit.technovision.ui.screens.calls.components.CallLogCard
import com.soumit.technovision.ui.screens.calls.components.CallLoggerBottomSheet
import com.soumit.technovision.ui.screens.calls.components.EnquiryCard
import com.soumit.technovision.ui.screens.calls.components.PostCallPromptBottomSheet
import com.soumit.technovision.ui.theme.TechnoVisionTheme
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CallsScreen(
    onBack: () -> Unit,
    onEnrollStudent: (name: String, phone: String, course: String, enquiryId: String?) -> Unit,
    viewModel: CallsViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.onAppResumed()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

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

    val uiConfig = LocalDeviceUiConfig.current

    CallsContent(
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
        onOpenBulkImport = viewModel::openBulkImport,
        onCloseBulkImport = viewModel::closeBulkImport,
        onImportBulkNumbers = viewModel::importBulkPhoneNumbers,
        onDialLead = { enquiry ->
            if (uiConfig.hasTelephony) {
                viewModel.onInitiatedCall(enquiry)
            }
            safeDialPhone(context, enquiry.phone)
        },
        onWhatsAppPhone = { phone ->
            safeOpenWhatsApp(context, phone)
        },
        onDismissPostCallPrompt = viewModel::dismissPostCallPrompt,
        onQuickLogCall = { outcome ->
            val prevId = uiState.pendingPostCallLead?.id
            viewModel.quickLogCall(outcome)
            if (uiState.isQueueMode) {
                val nextLead = viewModel.getNextQueueLead(prevId)
                if (nextLead != null) {
                    if (uiConfig.hasTelephony) {
                        viewModel.onInitiatedCall(nextLead)
                    }
                    safeDialPhone(context, nextLead.phone)
                } else {
                    viewModel.stopCallingQueue()
                }
            }
        },
        onOpenCallLoggerFromPrompt = viewModel::openCallLoggerFromPrompt,
        onEnrollStudent = onEnrollStudent,
        onToggleSelectionMode = viewModel::toggleSelectionMode,
        onExitSelectionMode = viewModel::exitSelectionMode,
        onToggleItemSelection = viewModel::toggleItemSelection,
        onSelectAll = viewModel::selectAllInCurrentTab,
        onDeleteSelected = viewModel::deleteSelectedItems,
        onFolderFilterSelect = viewModel::selectFolderFilter,
        onCallStateFilterSelect = viewModel::selectCallStateFilter,
        onMoveSelectedToFolder = viewModel::moveSelectedToFolder,
        onPreviewBulkNumbers = viewModel::previewBulkNumbers,
        onStartCallingQueue = {
            viewModel.startCallingQueue()?.let { lead ->
                if (uiConfig.hasTelephony) {
                    viewModel.onInitiatedCall(lead)
                }
                safeDialPhone(context, lead.phone)
            }
        },
        onStopCallingQueue = viewModel::stopCallingQueue
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CallsContent(
    uiState: CallsUiState,
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() },
    onBack: () -> Unit,
    onSelectTab: (Int) -> Unit,
    onSearchChange: (String) -> Unit,
    onStatusFilterSelect: (String) -> Unit,
    onOpenNewEnquiry: () -> Unit,
    onOpenEditEnquiry: (EnquiryModel) -> Unit,
    onCloseAddEditSheet: () -> Unit,
    onPhoneChange: (String) -> Unit,
    onSaveEnquiry: (name: String, phone: String, course: String, status: String, source: String, date: String, notes: String, folderName: String) -> Unit,
    onDeleteEnquiry: (EnquiryModel) -> Unit,
    onOpenCallLogger: (EnquiryModel?) -> Unit,
    onCloseCallLogger: () -> Unit,
    onSaveCallRecord: (lead: EnquiryModel?, callType: String, outcome: String, notes: String, status: String?, callbackDate: String?, updatedName: String?, updatedClass: String?) -> Unit,
    onOpenBulkImport: () -> Unit,
    onCloseBulkImport: () -> Unit,
    onImportBulkNumbers: (rawText: String, source: String, date: String, folderName: String) -> Unit,
    onDialLead: (EnquiryModel) -> Unit,
    onWhatsAppPhone: (String) -> Unit,
    onDismissPostCallPrompt: () -> Unit,
    onQuickLogCall: (outcome: String) -> Unit,
    onOpenCallLoggerFromPrompt: () -> Unit,
    onEnrollStudent: (name: String, phone: String, course: String, enquiryId: String?) -> Unit,
    onToggleSelectionMode: () -> Unit = {},
    onExitSelectionMode: () -> Unit = {},
    onToggleItemSelection: (String) -> Unit = {},
    onSelectAll: () -> Unit = {},
    onDeleteSelected: () -> Unit = {},
    onFolderFilterSelect: (String) -> Unit = {},
    onCallStateFilterSelect: (CallStateFilter) -> Unit = {},
    onMoveSelectedToFolder: (String) -> Unit = {},
    onPreviewBulkNumbers: (String) -> BulkImportPreview = { BulkImportPreview(0, 0, 0) },
    onStartCallingQueue: () -> Unit = {},
    onStopCallingQueue: () -> Unit = {}
) {
    val scrollBehavior = TopAppBarDefaults.enterAlwaysScrollBehavior()
    var showBulkDeleteConfirm by remember { mutableStateOf(false) }
    var showMoveToFolderDialog by remember { mutableStateOf(false) }
    var moveFolderInput by remember { mutableStateOf("") }

    if (showBulkDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showBulkDeleteConfirm = false },
            title = { Text("Delete ${uiState.selectedIds.size} item(s)?") },
            text = {
                Text("This will permanently remove the selected items from Firestore. This action cannot be undone.")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showBulkDeleteConfirm = false
                        onDeleteSelected()
                    },
                    colors = ButtonDefaults.textButtonColors(
                        contentColor = MaterialTheme.colorScheme.error
                    )
                ) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { showBulkDeleteConfirm = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    if (showMoveToFolderDialog) {
        val existingFolders = uiState.folderNames
        AlertDialog(
            onDismissRequest = { showMoveToFolderDialog = false },
            title = { Text("Move ${uiState.selectedIds.size} contact(s) to Folder") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = moveFolderInput,
                        onValueChange = { moveFolderInput = it },
                        label = { Text("Folder / School Name") },
                        placeholder = { Text("e.g. St. Xavier's High School") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (existingFolders.isNotEmpty()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            existingFolders.forEach { folder ->
                                FilterChip(
                                    selected = moveFolderInput.trim().equals(folder, ignoreCase = true),
                                    onClick = { moveFolderInput = folder },
                                    label = { Text(folder) }
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showMoveToFolderDialog = false
                        onMoveSelectedToFolder(moveFolderInput.trim())
                    },
                    enabled = moveFolderInput.isNotBlank()
                ) {
                    Text("Move")
                }
            },
            dismissButton = {
                TextButton(onClick = { showMoveToFolderDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            TopAppBar(
                title = {
                    if (uiState.isSelectionMode) {
                        Text("${uiState.selectedIds.size} selected")
                    } else {
                        Text("Calls")
                    }
                },
                navigationIcon = {
                    if (uiState.isSelectionMode) {
                        IconButton(onClick = onExitSelectionMode) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Cancel Selection"
                            )
                        }
                    } else {
                        IconButton(onClick = onBack) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Back"
                            )
                        }
                    }
                },
                actions = {
                    if (uiState.isSelectionMode) {
                        IconButton(
                            onClick = onSelectAll,
                        ) {
                            Icon(
                                imageVector = Icons.Default.SelectAll,
                                contentDescription = "Select All"
                            )
                        }
                        if (uiState.selectedTab != 2) {
                            IconButton(
                                onClick = {
                                    moveFolderInput = ""
                                    showMoveToFolderDialog = true
                                },
                                enabled = uiState.selectedIds.isNotEmpty(),
                            ) {
                                Icon(
                                    imageVector = Icons.Default.DriveFileMove,
                                    contentDescription = "Move to Folder",
                                    tint = if (uiState.selectedIds.isNotEmpty()) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
                                    }
                                )
                            }
                        }
                        IconButton(
                            onClick = { showBulkDeleteConfirm = true },
                            enabled = uiState.selectedIds.isNotEmpty(),
                        ) {
                            Icon(
                                imageVector = Icons.Default.Delete,
                                contentDescription = "Delete Selected",
                                tint = if (uiState.selectedIds.isNotEmpty()) {
                                    MaterialTheme.colorScheme.error
                                } else {
                                    MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
                                }
                            )
                        }
                    } else {
                        if (uiState.selectedTab == 0) {
                            IconButton(
                                onClick = if (uiState.isQueueMode) onStopCallingQueue else onStartCallingQueue,
                            ) {
                                Icon(
                                    imageVector = if (uiState.isQueueMode) Icons.Default.Stop else Icons.Default.PlayArrow,
                                    contentDescription = if (uiState.isQueueMode) "Stop Calling Queue" else "Start Calling Queue"
                                )
                            }
                        }
                        IconButton(
                            onClick = onToggleSelectionMode,
                        ) {
                            Icon(
                                imageVector = Icons.Default.Checklist,
                                contentDescription = "Select Items"
                            )
                        }
                        IconButton(
                            onClick = onOpenBulkImport,
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.PlaylistAdd,
                                contentDescription = "Import Numbers"
                            )
                        }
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
            if (uiState.selectedTab != 2) {
                FloatingActionButton(
                    onClick = onOpenNewEnquiry,
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                ) {
                    Icon(imageVector = Icons.Default.Add, contentDescription = "Add Enquiry")
                }
            } else {
                FloatingActionButton(
                    onClick = { onOpenCallLogger(null) },
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                ) {
                    Icon(imageVector = Icons.Default.AddIcCall, contentDescription = "Log Call")
                }
            }
        },
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { innerPadding ->
        val uiConfig = LocalDeviceUiConfig.current
        val innerHorizontal = if (uiConfig.isMediumOrWider) 0.dp else 16.dp

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .adaptiveScreenPadding(compactHorizontal = 0.dp, compactVertical = 0.dp)
        ) {
            if (uiState.isLoading) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }
            val allCount = uiState.enquiries.count { !it.isDeleted }
            val followUpsLabel = if (uiState.dueTodayOrOverdueCount > 0) {
                "Follow-ups (${uiState.dueTodayOrOverdueCount})"
            } else {
                "Follow-ups"
            }
            val callsLabel = if (uiState.callsTodayCount > 0) {
                "Calls (${uiState.callsTodayCount})"
            } else {
                "Calls"
            }

            ExpressiveConnectedButtonGroup(
                options = listOf(
                    ConnectedButtonOption("All ($allCount)"),
                    ConnectedButtonOption(followUpsLabel),
                    ConnectedButtonOption(callsLabel),
                ),
                selectedIndex = uiState.selectedTab,
                onSelectedIndexChange = onSelectTab,
                modifier = Modifier.padding(horizontal = innerHorizontal, vertical = 8.dp),
            )

            // Tab Content
            when (uiState.selectedTab) {
                0 -> {
                    EnquiriesTabContent(
                        uiState = uiState,
                        onSearchChange = onSearchChange,
                        onStatusFilterSelect = onStatusFilterSelect,
                        onFolderFilterSelect = onFolderFilterSelect,
                        onCallStateFilterSelect = onCallStateFilterSelect,
                        onCallClick = onDialLead,
                        onWhatsAppClick = onWhatsAppPhone,
                        onLogCallClick = onOpenCallLogger,
                        onEditClick = onOpenEditEnquiry,
                        onDeleteClick = onDeleteEnquiry,
                        onEnrollClick = { enquiry ->
                            val cleanName = if (enquiry.isNamePending) "" else enquiry.name
                            onEnrollStudent(cleanName, enquiry.phone, enquiry.courseOrClass, enquiry.id)
                        },
                        onToggleSelection = onToggleItemSelection
                    )
                }
                1 -> {
                    FollowUpsTabContent(
                        uiState = uiState,
                        onSearchChange = onSearchChange,
                        onCallClick = onDialLead,
                        onWhatsAppClick = onWhatsAppPhone,
                        onLogCallClick = onOpenCallLogger,
                        onEditClick = onOpenEditEnquiry,
                        onDeleteClick = onDeleteEnquiry,
                        onEnrollClick = { enquiry ->
                            val cleanName = if (enquiry.isNamePending) "" else enquiry.name
                            onEnrollStudent(cleanName, enquiry.phone, enquiry.courseOrClass, enquiry.id)
                        },
                        onToggleSelection = onToggleItemSelection
                    )
                }
                2 -> {
                    CallLogsTabContent(
                        callLogs = uiState.filteredCallLogs,
                        searchQuery = uiState.searchQuery,
                        onSearchChange = onSearchChange,
                        isSelectionMode = uiState.isSelectionMode,
                        selectedIds = uiState.selectedIds,
                        onToggleSelection = onToggleItemSelection,
                        onLogNewCallClick = { onOpenCallLogger(null) }
                    )
                }
            }
        }
    }

    // Add / Edit Enquiry Modal Sheet
    if (uiState.isAddEditSheetOpen) {
        val defaultFolder = if (uiState.selectedFolderFilter != "All") {
            uiState.selectedFolderFilter
        } else {
            EnquiryModel.DEFAULT_FOLDER_NAME
        }
        AddEditEnquiryBottomSheet(
            editingEnquiry = uiState.editingEnquiry,
            duplicateWarning = uiState.duplicatePhoneWarning,
            existingFolders = uiState.folderNames,
            defaultFolder = defaultFolder,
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

    // Quick Import Numbers Modal Sheet
    if (uiState.isBulkImportOpen) {
        BulkImportBottomSheet(
            existingFolders = uiState.folderNames,
            onPreviewNumbers = onPreviewBulkNumbers,
            onDismiss = onCloseBulkImport,
            onImport = onImportBulkNumbers
        )
    }

    // Quick Post-Call Prompt Modal Sheet
    if (uiState.isPostCallPromptVisible && uiState.pendingPostCallLead != null) {
        PostCallPromptBottomSheet(
            lead = uiState.pendingPostCallLead,
            onQuickLog = onQuickLogCall,
            onOpenFullLogger = onOpenCallLoggerFromPrompt,
            onDismiss = onDismissPostCallPrompt
        )
    }
}

@Composable
private fun EnquiriesTabContent(
    uiState: CallsUiState,
    onSearchChange: (String) -> Unit,
    onStatusFilterSelect: (String) -> Unit,
    onFolderFilterSelect: (String) -> Unit = {},
    onCallStateFilterSelect: (CallStateFilter) -> Unit = {},
    onCallClick: (EnquiryModel) -> Unit,
    onWhatsAppClick: (String) -> Unit,
    onLogCallClick: (EnquiryModel) -> Unit,
    onEditClick: (EnquiryModel) -> Unit,
    onDeleteClick: (EnquiryModel) -> Unit,
    onEnrollClick: (EnquiryModel) -> Unit,
    onToggleSelection: (String) -> Unit = {}
) {
    val uiConfig = LocalDeviceUiConfig.current
    val gridState = rememberLazyGridState()
    val innerHorizontal = if (uiConfig.isMediumOrWider) 0.dp else 16.dp

    Column(modifier = Modifier.fillMaxSize()) {
        OutlinedTextField(
            value = uiState.searchQuery,
            onValueChange = onSearchChange,
            placeholder = { Text("Search by name, phone, class...") },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
            trailingIcon = {
                if (uiState.searchQuery.isNotBlank()) {
                    IconButton(onClick = { onSearchChange("") }) {
                        Icon(Icons.Default.Close, contentDescription = "Clear")
                    }
                }
            },
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = innerHorizontal, vertical = 8.dp)
        )

        // Folder Cards view when at top level with folders and not actively searching
        val showFolderCards = uiState.selectedFolderFilter == "All" &&
            uiState.searchQuery.isBlank() &&
            uiState.folderNames.isNotEmpty()

        if (showFolderCards) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = innerHorizontal, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                uiState.folderSummaries.forEach { folder ->
                    Card(
                        onClick = { onFolderFilterSelect(folder.name) },
                        modifier = Modifier
                            .fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                        )
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = if (folder.name.equals(EnquiryModel.DEFAULT_FOLDER_NAME, ignoreCase = true)) {
                                    MaterialTheme.colorScheme.surfaceVariant
                                } else {
                                    MaterialTheme.colorScheme.primaryContainer
                                },
                                modifier = Modifier.size(44.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = if (folder.name.equals(EnquiryModel.DEFAULT_FOLDER_NAME, ignoreCase = true)) Icons.Default.Inbox else Icons.Default.Folder,
                                        contentDescription = null,
                                        tint = if (folder.name.equals(EnquiryModel.DEFAULT_FOLDER_NAME, ignoreCase = true)) {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        } else {
                                            MaterialTheme.colorScheme.onPrimaryContainer
                                        }
                                    )
                                }
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = folder.name,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = "${folder.calledCount}/${folder.totalCount} called",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Icon(
                                imageVector = Icons.Default.ChevronRight,
                                contentDescription = "Open folder",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
            return@Column
        }

        // Back header when viewing inside a specific folder
        if (uiState.selectedFolderFilter != "All") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = innerHorizontal, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                IconButton(onClick = { onFolderFilterSelect("All") }) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back to folders"
                    )
                }
                Icon(
                    imageVector = if (uiState.selectedFolderFilter.equals(EnquiryModel.DEFAULT_FOLDER_NAME, ignoreCase = true)) Icons.Default.Inbox else Icons.Default.Folder,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = uiState.selectedFolderFilter,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = "${uiState.filteredEnquiries.size}",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(end = 8.dp)
                )
            }
        }

        // Predefined call-state chips inside a folder (or during global search)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = innerHorizontal, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            CallStateFilter.entries.forEach { stateFilter ->
                val count = uiState.callStateCounts[stateFilter] ?: 0
                FilterChip(
                    selected = uiState.selectedCallStateFilter == stateFilter,
                    onClick = { onCallStateFilterSelect(stateFilter) },
                    label = {
                        Text(if (count > 0) "${stateFilter.label} ($count)" else stateFilter.label)
                    },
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
                        text = if (uiState.searchQuery.isNotBlank()) "No matching enquiries" else "No enquiries yet",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            LazyVerticalGrid(
                columns = if (uiConfig.isMediumOrWider) {
                    GridCells.Adaptive(uiConfig.gridMinCellWidth)
                } else {
                    GridCells.Fixed(1)
                },
                state = gridState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = innerHorizontal, end = innerHorizontal, top = 8.dp, bottom = 80.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(enquiries, key = { it.id }) { enquiry ->
                    SelectableItemContainer(
                        isSelectionMode = uiState.isSelectionMode,
                        isSelected = enquiry.id in uiState.selectedIds,
                        onToggle = { onToggleSelection(enquiry.id) },
                        modifier = Modifier.animateItem()
                    ) {
                        EnquiryCard(
                            enquiry = enquiry,
                            todayDate = uiState.todayDateString,
                            onCallClick = { onCallClick(enquiry) },
                            onWhatsAppClick = { onWhatsAppClick(enquiry.phone) },
                            onLogCallClick = { onLogCallClick(enquiry) },
                            onEditClick = { onEditClick(enquiry) },
                            onDeleteClick = { onDeleteClick(enquiry) },
                            onEnrollClick = { onEnrollClick(enquiry) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FollowUpsTabContent(
    uiState: CallsUiState,
    onSearchChange: (String) -> Unit = {},
    onCallClick: (EnquiryModel) -> Unit,
    onWhatsAppClick: (String) -> Unit,
    onLogCallClick: (EnquiryModel) -> Unit,
    onEditClick: (EnquiryModel) -> Unit,
    onDeleteClick: (EnquiryModel) -> Unit,
    onEnrollClick: (EnquiryModel) -> Unit,
    onToggleSelection: (String) -> Unit = {}
) {
    val uiConfig = LocalDeviceUiConfig.current
    val innerHorizontal = if (uiConfig.isMediumOrWider) 0.dp else 16.dp
    val gridState = rememberLazyGridState()
    val followUps = uiState.filteredFollowUpsDueList

    Column(modifier = Modifier.fillMaxSize()) {
        TabSearchBar(
            query = uiState.searchQuery,
            onQueryChange = onSearchChange,
            placeholder = "Search follow-ups...",
            modifier = Modifier.padding(horizontal = innerHorizontal, vertical = 4.dp)
        )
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
                    text = "No follow-ups due right now",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    } else {
        val innerHorizontal = if (uiConfig.isMediumOrWider) 0.dp else 16.dp
        val today = uiState.todayDateString
        val grouped = remember(followUps, today) {
            listOf(
                "Overdue" to followUps.filter { it.nextFollowUpDate < today },
                "Due Today" to followUps.filter { it.nextFollowUpDate == today },
                "Upcoming" to followUps.filter { it.nextFollowUpDate > today }
            ).filter { it.second.isNotEmpty() }
        }
        LazyVerticalGrid(
            columns = if (uiConfig.isMediumOrWider) {
                GridCells.Adaptive(uiConfig.gridMinCellWidth)
            } else {
                GridCells.Fixed(1)
            },
            state = gridState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = innerHorizontal,
                end = innerHorizontal,
                top = 12.dp,
                bottom = 80.dp
            ),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            grouped.forEach { (sectionTitle, sectionItems) ->
                item(key = "header_$sectionTitle", span = { GridItemSpan(maxLineSpan) }) {
                    SectionHeader(title = "$sectionTitle (${sectionItems.size})")
                }
                items(sectionItems, key = { it.id }) { enquiry ->
                    SelectableItemContainer(
                        isSelectionMode = uiState.isSelectionMode,
                        isSelected = enquiry.id in uiState.selectedIds,
                        onToggle = { onToggleSelection(enquiry.id) },
                        modifier = Modifier.animateItem()
                    ) {
                        EnquiryCard(
                            enquiry = enquiry,
                            todayDate = uiState.todayDateString,
                            onCallClick = { onCallClick(enquiry) },
                            onWhatsAppClick = { onWhatsAppClick(enquiry.phone) },
                            onLogCallClick = { onLogCallClick(enquiry) },
                            onEditClick = { onEditClick(enquiry) },
                            onDeleteClick = { onDeleteClick(enquiry) },
                            onEnrollClick = { onEnrollClick(enquiry) },
                        )
                    }
                }
            }
        }
        }
    }
}

@Composable
private fun CallLogsTabContent(
    callLogs: List<CallLogModel>,
    searchQuery: String = "",
    onSearchChange: (String) -> Unit = {},
    isSelectionMode: Boolean = false,
    selectedIds: Set<String> = emptySet(),
    onToggleSelection: (String) -> Unit = {},
    onLogNewCallClick: () -> Unit
) {
    val uiConfig = LocalDeviceUiConfig.current
    val innerHorizontal = if (uiConfig.isMediumOrWider) 0.dp else 16.dp
    val gridState = rememberLazyGridState()
    Column(modifier = Modifier.fillMaxSize()) {
        TabSearchBar(
            query = searchQuery,
            onQueryChange = onSearchChange,
            placeholder = "Search call logs...",
            modifier = Modifier.padding(horizontal = innerHorizontal, vertical = 4.dp)
        )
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
                    text = "No calls logged yet",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(16.dp))
                Button(
                    onClick = onLogNewCallClick,
                ) {
                    Text("Log a Call")
                }
            }
        }
    } else {
        val innerHorizontal = if (uiConfig.isMediumOrWider) 0.dp else 16.dp
        val today = remember { LocalDate.now() }
        val yesterday = remember { today.minusDays(1) }
        val groupedLogs = remember(callLogs, today, yesterday) {
            val zone = ZoneId.systemDefault()
            listOf(
                "Today" to callLogs.filter {
                    Instant.ofEpochMilli(it.timestamp).atZone(zone).toLocalDate() == today
                },
                "Yesterday" to callLogs.filter {
                    Instant.ofEpochMilli(it.timestamp).atZone(zone).toLocalDate() == yesterday
                },
                "Older" to callLogs.filter {
                    Instant.ofEpochMilli(it.timestamp).atZone(zone).toLocalDate() < yesterday
                }
            ).filter { it.second.isNotEmpty() }
        }
        LazyVerticalGrid(
            columns = if (uiConfig.isMediumOrWider) {
                GridCells.Adaptive(uiConfig.gridMinCellWidth)
            } else {
                GridCells.Fixed(1)
            },
            state = gridState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = innerHorizontal,
                end = innerHorizontal,
                top = 12.dp,
                bottom = 80.dp
            ),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            groupedLogs.forEach { (sectionTitle, sectionLogs) ->
                item(key = "header_$sectionTitle", span = { GridItemSpan(maxLineSpan) }) {
                    SectionHeader(title = "$sectionTitle (${sectionLogs.size})")
                }
                items(sectionLogs, key = { it.id }) { call ->
                    SelectableItemContainer(
                        isSelectionMode = isSelectionMode,
                        isSelected = call.id in selectedIds,
                        onToggle = { onToggleSelection(call.id) },
                        modifier = Modifier.animateItem()
                    ) {
                        CallLogCard(
                            call = call,
                        )
                    }
                }
            }
        }
        }
    }
}

@Composable
private fun TabSearchBar(
    query: String,
    onQueryChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier
) {
    OutlinedTextField(
        value = query,
        onValueChange = onQueryChange,
        placeholder = { Text(placeholder) },
        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
        trailingIcon = {
            if (query.isNotEmpty()) {
                IconButton(onClick = { onQueryChange("") }) {
                    Icon(Icons.Default.Close, contentDescription = "Clear")
                }
            }
        },
        singleLine = true,
        modifier = modifier
            .fillMaxWidth()
    )
}

@Composable
private fun SectionHeader(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(top = 6.dp, bottom = 2.dp)
    )
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun SelectableItemContainer(
    isSelectionMode: Boolean,
    isSelected: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    if (!isSelectionMode) {
        Box(
            modifier = modifier.combinedClickable(
                onClick = {},
                onLongClick = onToggle
            )
        ) {
            content()
        }
    } else {
        Row(
            modifier = modifier
                .fillMaxWidth()
                .clickable(onClick = onToggle),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Checkbox(
                checked = isSelected,
                onCheckedChange = { onToggle() }
            )
            Box(modifier = Modifier.weight(1f)) {
                content()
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
        name = "New Enquiry",
        phone = "9876543210",
        courseOrClass = "",
        status = "New",
        leadSource = "Management",
        nextFollowUpDate = LocalDate.now().toString(),
        notes = "Number list entry from management. Receptionist to call and verify name and school.",
        folderName = "St. Xavier's High School"
    ),
    EnquiryModel(
        id = "2",
        name = "Priya Roy",
        phone = "9830011223",
        courseOrClass = "Class 10 ICSE",
        status = "Contacted",
        leadSource = "Student Referral",
        nextFollowUpDate = LocalDate.now().minusDays(1).toString(),
        notes = "Called mother. Requested callback on school computer book syllabus.",
        folderName = "St. Xavier's High School"
    ),
    EnquiryModel(
        id = "3",
        name = "Aman Das",
        phone = "9812345678",
        courseOrClass = "Class 9 CBSE",
        status = "Admitted",
        leadSource = "Banner / Poster",
        nextFollowUpDate = "",
        notes = "Admitted for Class 9 Computer applications.",
        folderName = "DPS Ruby Park"
    ),
    EnquiryModel(
        id = "4",
        name = "Sneha Mukherjee",
        phone = "9899887766",
        courseOrClass = "Class 8 Computer",
        status = "New",
        leadSource = "Phone Call",
        nextFollowUpDate = LocalDate.now().plusDays(2).toString(),
        notes = "Interested in weekend school computer batch."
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
        notes = "Learned student is in Class 9 ICSE. Interested in weekend batch.",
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

@Preview(name = "Calls - Light Mode", showBackground = true)
@Composable
fun CallsScreenPreviewLight() {
    TechnoVisionTheme(darkTheme = false) {
        PreviewAdaptiveNavScaffold(selectedTab = PreviewNavTab.CALLS) {
            CallsContent(
                uiState = CallsUiState(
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
                onSaveEnquiry = { _, _, _, _, _, _, _, _ -> },
                onDeleteEnquiry = {},
                onOpenCallLogger = {},
                onCloseCallLogger = {},
                onSaveCallRecord = { _, _, _, _, _, _, _, _ -> },
                onOpenBulkImport = {},
                onCloseBulkImport = {},
                onImportBulkNumbers = { _, _, _, _ -> },
                onDialLead = {},
                onWhatsAppPhone = {},
                onDismissPostCallPrompt = {},
                onQuickLogCall = {},
                onOpenCallLoggerFromPrompt = {},
                onEnrollStudent = { _, _, _, _ -> }
            )
        }
    }
}

@Preview(name = "Calls - Dark Mode", showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
fun CallsScreenPreviewDark() {
    TechnoVisionTheme(darkTheme = true) {
        PreviewAdaptiveNavScaffold(selectedTab = PreviewNavTab.CALLS) {
            CallsContent(
                uiState = CallsUiState(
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
                onSaveEnquiry = { _, _, _, _, _, _, _, _ -> },
                onDeleteEnquiry = {},
                onOpenCallLogger = {},
                onCloseCallLogger = {},
                onSaveCallRecord = { _, _, _, _, _, _, _, _ -> },
                onOpenBulkImport = {},
                onCloseBulkImport = {},
                onImportBulkNumbers = { _, _, _, _ -> },
                onDialLead = {},
                onWhatsAppPhone = {},
                onDismissPostCallPrompt = {},
                onQuickLogCall = {},
                onOpenCallLoggerFromPrompt = {},
                onEnrollStudent = { _, _, _, _ -> }
            )
        }
    }
}

@Preview(name = "Follow-ups Due Tab Preview", showBackground = true)
@Composable
fun CallsFollowUpsPreview() {
    TechnoVisionTheme(darkTheme = false) {
        PreviewAdaptiveNavScaffold(selectedTab = PreviewNavTab.CALLS) {
            CallsContent(
                uiState = CallsUiState(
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
                onSaveEnquiry = { _, _, _, _, _, _, _, _ -> },
                onDeleteEnquiry = {},
                onOpenCallLogger = {},
                onCloseCallLogger = {},
                onSaveCallRecord = { _, _, _, _, _, _, _, _ -> },
                onOpenBulkImport = {},
                onCloseBulkImport = {},
                onImportBulkNumbers = { _, _, _, _ -> },
                onDialLead = {},
                onWhatsAppPhone = {},
                onDismissPostCallPrompt = {},
                onQuickLogCall = {},
                onOpenCallLoggerFromPrompt = {},
                onEnrollStudent = { _, _, _, _ -> }
            )
        }
    }
}

@Preview(name = "Call Log Tab Preview", showBackground = true)
@Composable
fun CallsCallLogPreview() {
    TechnoVisionTheme(darkTheme = false) {
        PreviewAdaptiveNavScaffold(selectedTab = PreviewNavTab.CALLS) {
            CallsContent(
                uiState = CallsUiState(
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
                onSaveEnquiry = { _, _, _, _, _, _, _, _ -> },
                onDeleteEnquiry = {},
                onOpenCallLogger = {},
                onCloseCallLogger = {},
                onSaveCallRecord = { _, _, _, _, _, _, _, _ -> },
                onOpenBulkImport = {},
                onCloseBulkImport = {},
                onImportBulkNumbers = { _, _, _, _ -> },
                onDialLead = {},
                onWhatsAppPhone = {},
                onDismissPostCallPrompt = {},
                onQuickLogCall = {},
                onOpenCallLoggerFromPrompt = {},
                onEnrollStudent = { _, _, _, _ -> }
            )
        }
    }
}

