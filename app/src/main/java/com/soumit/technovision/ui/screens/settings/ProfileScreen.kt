package com.soumit.technovision.ui.screens.settings

import android.content.res.Configuration
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.LockReset
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.soumit.technovision.R
import com.soumit.technovision.ui.common.AdaptiveCenteredContainer
import com.soumit.technovision.ui.common.OfflineWarningBanner
import com.soumit.technovision.ui.common.adaptiveScreenPadding
import com.soumit.technovision.ui.theme.TechnoVisionTheme
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun ProfileScreen(
    onBack: () -> Unit,
    onSignedOut: () -> Unit,
    viewModel: SettingsViewModel = hiltViewModel()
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

    ProfileContent(
        uiState = uiState,
        onBack = onBack,
        onSendEmailVerification = viewModel::sendEmailVerification,
        onSendPasswordReset = viewModel::sendPasswordReset,
        onSignOut = { viewModel.signOut(onSignedOut) }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileContent(
    uiState: SettingsUiState,
    onBack: () -> Unit,
    onSendEmailVerification: () -> Unit = {},
    onSendPasswordReset: () -> Unit = {},
    onSignOut: () -> Unit
) {
    var showSignOutDialog by rememberSaveable { mutableStateOf(false) }
    var showResetPasswordDialog by rememberSaveable { mutableStateOf(false) }
    val scrollBehavior = TopAppBarDefaults.enterAlwaysScrollBehavior()
    val context = LocalContext.current

    val memberSinceText = remember(uiState.accountCreatedMillis) {
        formatDate(uiState.accountCreatedMillis, "dd MMM yyyy")?.let { "Joined $it" }
    }
    val lastSignInText = remember(uiState.lastSignInMillis) {
        formatDate(uiState.lastSignInMillis, "dd MMM yyyy, hh:mm a")
    }
    val lastSyncedText = remember(uiState.lastSyncedMillis) {
        formatDate(uiState.lastSyncedMillis, "dd MMM, hh:mm a")
    }
    val roleDescription = remember(uiState.userRole) {
        getRoleDescription(uiState.userRole)
    }

    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            TopAppBar(
                title = { Text("Profile") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.common_back)
                        )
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
    ) { innerPadding ->
        AdaptiveCenteredContainer(
            maxWidth = 840.dp,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .adaptiveScreenPadding(compactHorizontal = 16.dp, compactVertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                if (!uiState.isOnline) {
                    OfflineWarningBanner(
                        message = "You're in read-only mode. Syncing requires an internet connection."
                    )
                }

                // Header Card
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.large,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(64.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primaryContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = getProfileInitials(uiState.userName),
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }

                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = uiState.userName,
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )

                            if (uiState.userEmail.isNotBlank()) {
                                Text(
                                    text = uiState.userEmail,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }

                // Account Details Card
                Text(
                    text = "Account Details",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp)
                )
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.large,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        ProfileInfoRow(
                            icon = Icons.Default.Person,
                            label = "Name",
                            value = uiState.userName
                        )
                        if (uiState.userEmail.isNotBlank()) {
                            ProfileDivider()
                            ProfileInfoRow(
                                icon = Icons.Default.Email,
                                label = "Email",
                                value = uiState.userEmail
                            )
                            ProfileDivider()
                            ProfileInfoRow(
                                icon = Icons.Default.Verified,
                                label = "Email Verification",
                                value = if (uiState.isEmailVerified) "Verified" else "Unverified",
                                iconContainerColor = if (uiState.isEmailVerified) {
                                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)
                                } else {
                                    MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.7f)
                                },
                                iconTint = if (uiState.isEmailVerified) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.error
                                },
                                trailing = if (!uiState.isEmailVerified) {
                                    {
                                        TextButton(
                                            onClick = onSendEmailVerification,
                                            enabled = uiState.isOnline && !uiState.isSendingEmailVerification
                                        ) {
                                            if (uiState.isSendingEmailVerification) {
                                                CircularProgressIndicator(
                                                    modifier = Modifier.size(16.dp),
                                                    strokeWidth = 2.dp
                                                )
                                            } else {
                                                Text("Verify")
                                            }
                                        }
                                    }
                                } else null
                            )
                        }
                        if (uiState.userRole.isNotBlank()) {
                            ProfileDivider()
                            ProfileInfoRow(
                                icon = Icons.Default.Badge,
                                label = "Role",
                                value = uiState.userRole.replaceFirstChar {
                                    if (it.isLowerCase()) it.titlecase(Locale.ROOT) else it.toString()
                                }
                            )
                        }
                        if (uiState.userId.isNotBlank()) {
                            ProfileDivider()
                            ProfileInfoRow(
                                icon = Icons.Default.Fingerprint,
                                label = "User ID",
                                value = shortenUserId(uiState.userId)
                            )
                        }
                        if (memberSinceText != null) {
                            ProfileDivider()
                            ProfileInfoRow(
                                icon = Icons.Default.CalendarToday,
                                label = "Member Since",
                                value = memberSinceText
                            )
                        }
                        if (lastSignInText != null) {
                            ProfileDivider()
                            ProfileInfoRow(
                                icon = Icons.Default.Schedule,
                                label = "Last Sign-In",
                                value = lastSignInText
                            )
                        }
                        ProfileDivider()
                        ProfileInfoRow(
                            icon = Icons.Default.Sync,
                            label = "Last Synced",
                            value = lastSyncedText ?: "Not synced yet"
                        )
                        ProfileDivider()
                        ProfileInfoRow(
                            icon = if (uiState.isOnline) Icons.Default.CloudDone else Icons.Default.CloudOff,
                            label = "Connection",
                            value = buildString {
                                append(if (uiState.isOnline) "Online" else "Offline")
                                if (uiState.pendingSyncCount > 0) {
                                    append(" • ${uiState.pendingSyncCount} pending upload${if (uiState.pendingSyncCount > 1) "s" else ""}")
                                }
                            },
                            iconContainerColor = if (uiState.isOnline) {
                                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)
                            } else {
                                MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.7f)
                            },
                            iconTint = if (uiState.isOnline) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.error
                            }
                        )
                    }
                }

                // Account Actions
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    val resetEnabled = uiState.isOnline && uiState.userEmail.isNotBlank() && !uiState.isSendingPasswordReset
                    FilledTonalButton(
                        onClick = { showResetPasswordDialog = true },
                        enabled = resetEnabled,
                        modifier = Modifier.weight(1f),
                        shape = MaterialTheme.shapes.medium,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 14.dp)
                    ) {
                        if (uiState.isSendingPasswordReset) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Default.LockReset,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Reset Password",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Button(
                        onClick = { showSignOutDialog = true },
                        modifier = Modifier.weight(1f),
                        shape = MaterialTheme.shapes.medium,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.error,
                            contentColor = MaterialTheme.colorScheme.onError
                        ),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 14.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Logout,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Sign Out",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))
            }
        }
    }

    if (showResetPasswordDialog) {
        AlertDialog(
            onDismissRequest = { showResetPasswordDialog = false },
            icon = {
                Icon(
                    imageVector = Icons.Default.LockReset,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
            },
            title = { Text("Reset Password?") },
            text = {
                Text("We'll send a password reset link to ${uiState.userEmail}.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        showResetPasswordDialog = false
                        onSendPasswordReset()
                    }
                ) {
                    Text("Send Link")
                }
            },
            dismissButton = {
                TextButton(onClick = { showResetPasswordDialog = false }) {
                    Text(stringResource(R.string.common_cancel))
                }
            }
        )
    }

    if (showSignOutDialog) {
        AlertDialog(
            onDismissRequest = { showSignOutDialog = false },
            icon = {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.Logout,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error
                )
            },
            title = { Text("Sign Out?") },
            text = {
                Text(
                    if (uiState.pendingSyncCount > 0) {
                        "You have ${uiState.pendingSyncCount} pending offline change(s) waiting to sync. Are you sure you want to sign out?"
                    } else {
                        "You'll need to sign in again to access Techno Vision Portal."
                    }
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showSignOutDialog = false
                        onSignOut()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error
                    )
                ) {
                    Text("Sign Out")
                }
            },
            dismissButton = {
                TextButton(onClick = { showSignOutDialog = false }) {
                    Text(stringResource(R.string.common_cancel))
                }
            }
        )
    }
}

@Composable
private fun ProfileDivider() {
    HorizontalDivider(
        modifier = Modifier.padding(horizontal = 16.dp),
        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
    )
}

@Composable
private fun ProfileInfoRow(
    icon: ImageVector,
    label: String,
    value: String,
    subtitle: String? = null,
    iconContainerColor: Color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
    iconTint: Color = MaterialTheme.colorScheme.primary,
    trailing: (@Composable () -> Unit)? = null,
    onClick: (() -> Unit)? = null
) {
    val modifier = if (onClick != null) {
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(16.dp)
    } else {
        Modifier
            .fillMaxWidth()
            .padding(16.dp)
    }

    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(MaterialTheme.shapes.medium)
                .background(iconContainerColor),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size(22.dp)
            )
        }
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = value,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        if (trailing != null) {
            trailing()
        }
    }
}

private fun getProfileInitials(userName: String): String {
    return if (userName.isNotBlank() && userName != "User") {
        val parts = userName.trim().split("\\s+".toRegex())
        if (parts.size > 1) {
            "${parts.first().take(1)}${parts.last().take(1)}".uppercase()
        } else {
            parts.first().take(1).uppercase()
        }
    } else {
        "U"
    }
}

private fun shortenUserId(uid: String): String {
    return if (uid.length > 14) {
        "${uid.take(8)}...${uid.takeLast(4)}"
    } else {
        uid
    }
}

private fun formatDate(millis: Long?, pattern: String): String? {
    if (millis == null || millis <= 0L) return null
    val formatter = SimpleDateFormat(pattern, Locale.getDefault())
    return formatter.format(Date(millis))
}

private fun getRoleDescription(role: String): String? {
    return when (role.lowercase(Locale.ROOT)) {
        "owner" -> "Full access to students, staff, payments, attendance, calls, and settings."
        "faculty" -> "Access to attendance, class timings, student records, and calls."
        "receptionist" -> "Access to enquiries, calls, student admissions, payments, and attendance verification."
        else -> null
    }
}

@Preview(name = "Profile Light", showBackground = true)
@Composable
internal fun ProfileScreenPreviewLight() {
    TechnoVisionTheme(darkTheme = false, dynamicColor = false) {
        ProfileContent(
            uiState = SettingsUiState(
                userId = "a1b2c3d4e5f6g7h8i9j0",
                userName = "Soumit Das",
                userEmail = "soumit@technovision.com",
                userRole = "owner",
                isEmailVerified = true,
                accountCreatedMillis = 1735689600000L,
                lastSignInMillis = 1766590000000L,
                lastSyncedMillis = 1766595000000L,
                isOnline = true
            ),
            onBack = {},
            onSignOut = {}
        )
    }
}

@Preview(name = "Profile Dark (Offline)", showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
internal fun ProfileScreenPreviewDark() {
    TechnoVisionTheme(darkTheme = true, dynamicColor = false, isOnline = false) {
        ProfileContent(
            uiState = SettingsUiState(
                userId = "x9y8z7w6v5u4t3s2r1q0",
                userName = "Ananya Roy",
                userEmail = "ananya@technovision.com",
                userRole = "faculty",
                isEmailVerified = false,
                accountCreatedMillis = 1740787200000L,
                lastSignInMillis = 1766580000000L,
                isOnline = false,
                pendingSyncCount = 2
            ),
            onBack = {},
            onSignOut = {}
        )
    }
}
