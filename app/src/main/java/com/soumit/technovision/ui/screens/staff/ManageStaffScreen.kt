package com.soumit.technovision.ui.screens.staff

import android.content.res.Configuration
import android.widget.Toast
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.soumit.technovision.data.model.StaffModel
import com.soumit.technovision.ui.common.LocalDeviceUiConfig
import com.soumit.technovision.ui.common.PreviewAdaptiveNavScaffold
import com.soumit.technovision.ui.common.adaptiveScreenPadding
import com.soumit.technovision.ui.theme.TechnoVisionTheme

@Composable
fun ManageStaffScreen(
    onBack: () -> Unit,
    viewModel: ManageStaffViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current

    LaunchedEffect(uiState.userMessage) {
        uiState.userMessage?.let { msg ->
            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
            viewModel.clearMessages()
        }
    }

    LaunchedEffect(uiState.errorMessage) {
        uiState.errorMessage?.let { msg ->
            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
            viewModel.clearMessages()
        }
    }

    ManageStaffContent(
        uiState = uiState,
        onBack = onBack,
        onCreateStaff = viewModel::createStaff,
        onUpdateStaff = viewModel::updateStaff,
        onDeleteStaff = viewModel::deleteStaff
    )
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ManageStaffContent(
    uiState: ManageStaffUiState,
    onBack: () -> Unit,
    onCreateStaff: (fullName: String, email: String, password: String, role: String, onSuccess: () -> Unit) -> Unit,
    onUpdateStaff: (id: String, fullName: String, role: String, onSuccess: () -> Unit) -> Unit,
    onDeleteStaff: (staff: StaffModel, onSuccess: () -> Unit) -> Unit
) {
    var showAddDialog by rememberSaveable { mutableStateOf(false) }
    var staffToDeleteId by rememberSaveable { mutableStateOf<String?>(null) }
    val staffToDelete = remember(uiState.staffList, staffToDeleteId) {
        staffToDeleteId?.let { id -> uiState.staffList.firstOrNull { it.id == id } }
    }

    var fullName by rememberSaveable { mutableStateOf("") }
    var email by rememberSaveable { mutableStateOf("") }
    var password by rememberSaveable { mutableStateOf("") }
    var selectedRole by rememberSaveable { mutableStateOf("faculty") }
    val roleOptions = listOf("faculty", "receptionist", "owner")

    var passwordVisible by rememberSaveable { mutableStateOf(false) }
    val scrollBehavior = TopAppBarDefaults.enterAlwaysScrollBehavior()
    val uiConfig = LocalDeviceUiConfig.current
    val gridState = rememberLazyGridState()

    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            TopAppBar(
                title = { Text("Manage Staff") },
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
            if (uiState.isOnline) {
                val isFabExpanded by remember {
                    derivedStateOf {
                        gridState.firstVisibleItemIndex == 0 && gridState.firstVisibleItemScrollOffset < 80
                    }
                }
                ExtendedFloatingActionButton(
                    onClick = { showAddDialog = true },
                    expanded = isFabExpanded,
                    icon = { Icon(Icons.Default.PersonAdd, contentDescription = null) },
                    text = { Text("Add Staff") }
                )
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .adaptiveScreenPadding(compactHorizontal = 16.dp, compactVertical = 16.dp)
        ) {
            Text(
                text = "Staff Directory",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(bottom = 12.dp)
            )

            if (uiState.isLoading) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    LoadingIndicator()
                }
            } else if (uiState.staffList.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        text = "No staff accounts yet",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.outline
                    )
                }
            } else {
                val groupedStaff = remember(uiState.staffList) {
                    val order = listOf("owner", "faculty", "receptionist")
                    uiState.staffList
                        .groupBy { it.role.trim().lowercase() }
                        .entries
                        .sortedBy { (role, _) ->
                            val idx = order.indexOf(role)
                            if (idx == -1) Int.MAX_VALUE else idx
                        }
                }
                LazyVerticalGrid(
                    columns = if (uiConfig.isMediumOrWider) {
                        GridCells.Adaptive(uiConfig.gridMinCellWidth)
                    } else {
                        GridCells.Fixed(1)
                    },
                    state = gridState,
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    contentPadding = PaddingValues(bottom = 88.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    groupedStaff.forEach { (role, members) ->
                        val sectionTitle = when (role) {
                            "owner" -> "Owners"
                            "faculty" -> "Faculty"
                            "receptionist" -> "Receptionists"
                            else -> role.replaceFirstChar { it.uppercase() }
                        }
                        item(
                            key = "header_$role",
                            span = { GridItemSpan(maxLineSpan) },
                            contentType = "section_header"
                        ) {
                            Text(
                                text = "$sectionTitle (${members.size})",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(top = 12.dp, bottom = 6.dp, start = 4.dp)
                            )
                        }
                        itemsIndexed(
                            items = members,
                            key = { _, it -> it.id },
                            contentType = { _, _ -> "staff_item" }
                        ) { index, staff ->
                            val isFirst = index == 0
                            val isLast = index == members.lastIndex
                            val cardShape = if (uiConfig.isMediumOrWider) {
                                RoundedCornerShape(20.dp)
                            } else {
                                RoundedCornerShape(
                                    topStart = if (isFirst) 24.dp else 6.dp,
                                    topEnd = if (isFirst) 24.dp else 6.dp,
                                    bottomStart = if (isLast) 24.dp else 6.dp,
                                    bottomEnd = if (isLast) 24.dp else 6.dp
                                )
                            }
                            StaffCard(
                                staff = staff,
                                isOnline = uiState.isOnline,
                                shape = cardShape,
                                roleOptions = roleOptions,
                                onRoleSelected = { newRole ->
                                    if (!newRole.equals(staff.role, ignoreCase = true)) {
                                        onUpdateStaff(staff.id, staff.fullName, newRole) {}
                                    }
                                },
                                onDeleteClick = {
                                    staffToDeleteId = staff.id
                                },
                                modifier = Modifier.animateItem()
                            )
                        }
                    }
                }
            }
        }
    }

    staffToDelete?.let { target ->
        AlertDialog(
            onDismissRequest = { staffToDeleteId = null },
            icon = { Icon(Icons.Default.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
            title = { Text("Terminate Staff Member?") },
            text = { Text("Terminate access for \"${target.fullName}\" (${target.email})? Their data will be kept in Firestore.") },
            confirmButton = {
                Button(
                    onClick = {
                        val currentStaff = target
                        staffToDeleteId = null
                        onDeleteStaff(currentStaff) {}
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("Terminate")
                }
            },
            dismissButton = {
                TextButton(onClick = { staffToDeleteId = null }) {
                    Text("Cancel")
                }
            }
        )
    }

    if (showAddDialog) {
        val dismissAddDialog = {
            if (!uiState.isSaving) {
                showAddDialog = false
                fullName = ""
                email = ""
                password = ""
                selectedRole = "faculty"
                passwordVisible = false
            }
        }
        AlertDialog(
            onDismissRequest = dismissAddDialog,
            title = { Text("Add Staff") },
            text = {
                AddStaffDialogFields(
                    fullName = fullName,
                    onFullNameChange = { fullName = it },
                    email = email,
                    onEmailChange = { email = it },
                    password = password,
                    onPasswordChange = { password = it },
                    passwordVisible = passwordVisible,
                    onTogglePasswordVisibility = { passwordVisible = !passwordVisible },
                    selectedRole = selectedRole,
                    onRoleChange = { selectedRole = it },
                    roleOptions = roleOptions
                )
            },
            confirmButton = {
                if (uiState.isSaving) {
                    CircularWavyProgressIndicator(modifier = Modifier.size(24.dp))
                } else {
                    TextButton(
                        onClick = {
                            onCreateStaff(fullName, email, password, selectedRole) {
                                showAddDialog = false
                                fullName = ""
                                email = ""
                                password = ""
                                selectedRole = "faculty"
                                passwordVisible = false
                            }
                        }
                    ) {
                        Text("Add")
                    }
                }
            },
            dismissButton = {
                TextButton(
                    onClick = dismissAddDialog,
                    enabled = !uiState.isSaving
                ) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun EditStaffDialog(
    fullName: String,
    onFullNameChange: (String) -> Unit,
    email: String,
    role: String,
    onRoleChange: (String) -> Unit,
    roleOptions: List<String>,
    isUpdating: Boolean,
    onSave: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Edit Staff") },
        text = {
            EditStaffDialogFields(
                fullName = fullName,
                onFullNameChange = onFullNameChange,
                email = email,
                role = role,
                onRoleChange = onRoleChange,
                roleOptions = roleOptions
            )
        },
        confirmButton = {
            if (isUpdating) {
                CircularWavyProgressIndicator(modifier = Modifier.size(24.dp))
            } else {
                TextButton(onClick = onSave) {
                    Text("Save")
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EditStaffDialogFields(
    fullName: String,
    onFullNameChange: (String) -> Unit,
    email: String,
    role: String,
    onRoleChange: (String) -> Unit,
    roleOptions: List<String>
) {
    var editRoleExpanded by rememberSaveable { mutableStateOf(false) }
    Column(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
    ) {
        OutlinedTextField(
            value = fullName,
            onValueChange = onFullNameChange,
            enabled = false,
            label = { Text("Full Name") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        OutlinedTextField(
            value = email,
            onValueChange = {},
            enabled = false,
            label = { Text("Email") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        ExposedDropdownMenuBox(
            expanded = editRoleExpanded,
            onExpandedChange = { editRoleExpanded = !editRoleExpanded },
            modifier = Modifier.fillMaxWidth()
        ) {
            OutlinedTextField(
                value = role,
                onValueChange = {},
                readOnly = true,
                label = { Text("Role") },
                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = editRoleExpanded) },
                modifier = Modifier
                    .fillMaxWidth()
                    .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable, true)
            )
            ExposedDropdownMenu(
                expanded = editRoleExpanded,
                onDismissRequest = { editRoleExpanded = false }
            ) {
                roleOptions.forEach { option ->
                    DropdownMenuItem(
                        text = { Text(option.replaceFirstChar { it.uppercase() }) },
                        onClick = {
                            onRoleChange(option)
                            editRoleExpanded = false
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun EditStaffDialogPreviewCard(darkTheme: Boolean) {
    val sample = com.soumit.technovision.ui.common.PreviewData.allStaff.first()
    TechnoVisionTheme(darkTheme = darkTheme) {
        Surface(
            shape = AlertDialogDefaults.shape,
            color = AlertDialogDefaults.containerColor,
            tonalElevation = AlertDialogDefaults.TonalElevation,
            modifier = Modifier.padding(16.dp)
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Text(
                    text = "Edit Staff",
                    style = MaterialTheme.typography.headlineSmall,
                    color = AlertDialogDefaults.titleContentColor
                )
                EditStaffDialogFields(
                    fullName = sample.fullName,
                    onFullNameChange = {},
                    email = sample.email,
                    role = sample.role,
                    onRoleChange = {},
                    roleOptions = listOf("faculty", "receptionist", "owner")
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = {}) { Text("Cancel") }
                    TextButton(onClick = {}) { Text("Save") }
                }
            }
        }
    }
}

@Composable
fun StaffCard(
    staff: StaffModel,
    isOnline: Boolean = true,
    shape: androidx.compose.ui.graphics.Shape = RoundedCornerShape(20.dp),
    roleOptions: List<String> = listOf("faculty", "receptionist", "owner"),
    onRoleSelected: (String) -> Unit = {},
    onDeleteClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val normalizedRole = staff.role.trim().lowercase()
    val (roleContainerColor, roleContentColor) = when (normalizedRole) {
        "owner" -> MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.onPrimaryContainer
        "receptionist" -> MaterialTheme.colorScheme.tertiaryContainer to MaterialTheme.colorScheme.onTertiaryContainer
        else -> MaterialTheme.colorScheme.secondaryContainer to MaterialTheme.colorScheme.onSecondaryContainer
    }
    val initials = remember(staff.fullName) {
        staff.fullName
            .trim()
            .split(" ")
            .mapNotNull { it.firstOrNull()?.uppercaseChar()?.toString() }
            .take(2)
            .joinToString("")
            .ifEmpty { "ST" }
    }
    var menuExpanded by remember { mutableStateOf(false) }

    Card(
        modifier = modifier.fillMaxWidth(),
        shape = shape,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(
                shape = CircleShape,
                color = roleContainerColor,
                modifier = Modifier.size(44.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = initials,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = roleContentColor
                    )
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = staff.fullName,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = staff.email,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Box {
                Surface(
                    onClick = { menuExpanded = true },
                    enabled = isOnline,
                    color = roleContainerColor,
                    shape = CircleShape
                ) {
                    Row(
                        modifier = Modifier.padding(start = 12.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = normalizedRole.uppercase(),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = roleContentColor
                        )
                        Icon(
                            imageVector = Icons.Default.ArrowDropDown,
                            contentDescription = "Change role or terminate",
                            tint = roleContentColor,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
                DropdownMenu(
                    expanded = menuExpanded,
                    onDismissRequest = { menuExpanded = false }
                ) {
                    roleOptions.forEach { option ->
                        val isSelected = option.equals(normalizedRole, ignoreCase = true)
                        DropdownMenuItem(
                            text = { Text(option.replaceFirstChar { it.uppercase() }) },
                            trailingIcon = if (isSelected) {
                                { Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(18.dp)) }
                            } else {
                                null
                            },
                            onClick = {
                                menuExpanded = false
                                onRoleSelected(option)
                            }
                        )
                    }
                    HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = "Terminate",
                                color = MaterialTheme.colorScheme.error
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Default.Delete,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(18.dp)
                            )
                        },
                        onClick = {
                            menuExpanded = false
                            onDeleteClick()
                        }
                    )
                }
            }
        }
    }
}

@Preview(name = "Light Mode", showBackground = true)
@Composable
fun ManageStaffScreenPreviewLight() {
    TechnoVisionTheme(darkTheme = false) {
        PreviewAdaptiveNavScaffold {
            ManageStaffContent(
                uiState = ManageStaffUiState(
                    staffList = com.soumit.technovision.ui.common.PreviewData.allStaff,
                    isLoading = false
                ),
                onBack = {},
                onCreateStaff = { _, _, _, _, _ -> },
                onUpdateStaff = { _, _, _, _ -> },
                onDeleteStaff = { _, _ -> }
            )
        }
    }
}

@Preview(name = "Dark Mode", showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
fun ManageStaffScreenPreviewDark() {
    TechnoVisionTheme(darkTheme = true) {
        PreviewAdaptiveNavScaffold {
            ManageStaffContent(
                uiState = ManageStaffUiState(
                    staffList = com.soumit.technovision.ui.common.PreviewData.allStaff,
                    isLoading = false
                ),
                onBack = {},
                onCreateStaff = { _, _, _, _, _ -> },
                onUpdateStaff = { _, _, _, _ -> },
                onDeleteStaff = { _, _ -> }
            )
        }
    }
}

@Preview(name = "Edit Dialog (Light)", showBackground = true)
@Composable
fun EditStaffDialogPreviewLight() {
    EditStaffDialogPreviewCard(darkTheme = false)
}

@Preview(name = "Edit Dialog (Dark)", showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
fun EditStaffDialogPreviewDark() {
    EditStaffDialogPreviewCard(darkTheme = true)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AddStaffDialogFields(
    fullName: String,
    onFullNameChange: (String) -> Unit,
    email: String,
    onEmailChange: (String) -> Unit,
    password: String,
    onPasswordChange: (String) -> Unit,
    passwordVisible: Boolean,
    onTogglePasswordVisibility: () -> Unit,
    selectedRole: String,
    onRoleChange: (String) -> Unit,
    roleOptions: List<String>
) {
    var roleExpanded by rememberSaveable { mutableStateOf(false) }
    Column(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
    ) {
        OutlinedTextField(
            value = fullName,
            onValueChange = onFullNameChange,
            label = { Text("Full Name") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = email,
            onValueChange = onEmailChange,
            label = { Text("Email") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = password,
            onValueChange = onPasswordChange,
            label = { Text("Password") },
            singleLine = true,
            visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
            trailingIcon = {
                val image = if (passwordVisible) Icons.Filled.Visibility else Icons.Filled.VisibilityOff
                IconButton(onClick = onTogglePasswordVisibility) {
                    Icon(imageVector = image, contentDescription = "Toggle password")
                }
            },
            modifier = Modifier.fillMaxWidth()
        )
        ExposedDropdownMenuBox(
            expanded = roleExpanded,
            onExpandedChange = { roleExpanded = !roleExpanded },
            modifier = Modifier.fillMaxWidth()
        ) {
            OutlinedTextField(
                value = selectedRole,
                onValueChange = {},
                readOnly = true,
                label = { Text("Role") },
                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = roleExpanded) },
                modifier = Modifier
                    .fillMaxWidth()
                    .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable, true)
            )
            ExposedDropdownMenu(
                expanded = roleExpanded,
                onDismissRequest = { roleExpanded = false }
            ) {
                roleOptions.forEach { role ->
                    DropdownMenuItem(
                        text = { Text(role.replaceFirstChar { it.uppercase() }) },
                        onClick = {
                            onRoleChange(role)
                            roleExpanded = false
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun AddStaffDialogPreviewCard(darkTheme: Boolean) {
    TechnoVisionTheme(darkTheme = darkTheme) {
        Surface(
            shape = AlertDialogDefaults.shape,
            color = AlertDialogDefaults.containerColor,
            tonalElevation = AlertDialogDefaults.TonalElevation,
            modifier = Modifier.padding(16.dp)
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Text(
                    text = "Add Staff",
                    style = MaterialTheme.typography.headlineSmall,
                    color = AlertDialogDefaults.titleContentColor
                )
                AddStaffDialogFields(
                    fullName = "Aarav Sen",
                    onFullNameChange = {},
                    email = "aarav.sen@technovision.com",
                    onEmailChange = {},
                    password = "password123",
                    onPasswordChange = {},
                    passwordVisible = false,
                    onTogglePasswordVisibility = {},
                    selectedRole = "faculty",
                    onRoleChange = {},
                    roleOptions = listOf("faculty", "receptionist", "owner")
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = {}) { Text("Cancel") }
                    TextButton(onClick = {}) { Text("Add") }
                }
            }
        }
    }
}

@Preview(name = "Add Dialog (Light)", showBackground = true)
@Composable
fun AddStaffDialogPreviewLight() {
    AddStaffDialogPreviewCard(darkTheme = false)
}

@Preview(name = "Add Dialog (Dark)", showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
fun AddStaffDialogPreviewDark() {
    AddStaffDialogPreviewCard(darkTheme = true)
}

@Preview(name = "Option 1 - Role Pill Dropdown", showBackground = true)
@Composable
fun StaffCardOption1Preview() {
    val sample = com.soumit.technovision.ui.common.PreviewData.allStaff.last()
    val roleContainerColor = MaterialTheme.colorScheme.secondaryContainer
    val roleContentColor = MaterialTheme.colorScheme.onSecondaryContainer
    TechnoVisionTheme(darkTheme = false) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
            elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    shape = CircleShape,
                    color = roleContainerColor,
                    modifier = Modifier.size(44.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = sample.fullName.split(" ").mapNotNull { it.firstOrNull()?.uppercaseChar() }.take(2).joinToString(""),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = roleContentColor
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(text = sample.fullName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Text(text = sample.email, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Surface(
                    onClick = {},
                    color = roleContainerColor,
                    shape = CircleShape
                ) {
                    Row(
                        modifier = Modifier.padding(start = 12.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = sample.role.uppercase(),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = roleContentColor
                        )
                        Icon(
                            imageVector = Icons.Default.ArrowDropDown,
                            contentDescription = "Change role",
                            tint = roleContentColor,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(end = 12.dp, bottom = 8.dp),
                horizontalArrangement = Arrangement.End
            ) {
                TextButton(
                    onClick = {},
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                ) {
                    Icon(Icons.Default.Delete, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Terminate")
                }
            }
        }
    }
}

@Preview(name = "Option 2 - Inline Segmented Picker", showBackground = true)
@Composable
fun StaffCardOption2Preview() {
    val sample = com.soumit.technovision.ui.common.PreviewData.allStaff.last()
    val roleOptions = listOf("faculty", "receptionist", "owner")
    val roleContainerColor = MaterialTheme.colorScheme.secondaryContainer
    val roleContentColor = MaterialTheme.colorScheme.onSecondaryContainer
    TechnoVisionTheme(darkTheme = false) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
            elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = roleContainerColor,
                        modifier = Modifier.size(44.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = sample.fullName.split(" ").mapNotNull { it.firstOrNull()?.uppercaseChar() }.take(2).joinToString(""),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = roleContentColor
                            )
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(text = sample.fullName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        Text(text = sample.email, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    roleOptions.forEachIndexed { index, option ->
                        SegmentedButton(
                            shape = SegmentedButtonDefaults.itemShape(index = index, count = roleOptions.size),
                            onClick = {},
                            selected = option.equals(sample.role, ignoreCase = true)
                        ) {
                            Text(
                                text = option.replaceFirstChar { it.uppercase() },
                                style = MaterialTheme.typography.labelMedium,
                                maxLines = 1
                            )
                        }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(
                        onClick = {},
                        colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                    ) {
                        Icon(Icons.Default.Delete, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Terminate")
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    FilledTonalButton(onClick = {}) {
                        Text("Save Role")
                    }
                }
            }
        }
    }
}
