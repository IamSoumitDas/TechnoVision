package com.soumit.technovision.ui.screens.update

import android.app.Activity
import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.soumit.technovision.data.model.AppUpdateInfo
import com.soumit.technovision.data.model.DownloadStatus
import com.soumit.technovision.ui.common.AdaptiveCenteredContainer
import com.soumit.technovision.ui.common.PreviewAdaptiveNavScaffold
import com.soumit.technovision.ui.common.TabletAndTvDarkPreviews
import com.soumit.technovision.ui.common.TabletAndTvLightPreviews
import com.soumit.technovision.ui.common.TechnoVisionLogo
import com.soumit.technovision.ui.common.adaptiveScreenPadding
import com.soumit.technovision.ui.common.tvFocusHighlight
import com.soumit.technovision.ui.theme.TechnoVisionTheme
import com.soumit.technovision.util.ApkInstaller
import java.io.File
import java.util.Locale

@Composable
fun UpdateScreen(
    onBack: () -> Unit,
    isForced: Boolean = false,
    viewModel: UpdateViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    if (isForced) {
        BackHandler(enabled = true) {}
    }

    LaunchedEffect(viewModel, context) {
        viewModel.events.collect { event ->
            when (event) {
                is UpdateEvent.LaunchConfirmation -> {
                    val launchIntent = Intent(event.intent).apply {
                        if (context !is Activity) {
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        }
                    }
                    runCatching {
                        context.startActivity(launchIntent)
                    }.onFailure { error ->
                        viewModel.onInstallLaunchFailed(
                            error.localizedMessage ?: "Unable to open the package installer."
                        )
                    }
                }
                UpdateEvent.OpenInstallPermissionSettings -> {
                    ApkInstaller.openInstallPermissionSettings(context)
                }
            }
        }
    }

    DisposableEffect(lifecycleOwner, viewModel) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.onResume()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    UpdateContent(
        uiState = uiState,
        isForced = isForced,
        onBack = onBack,
        onCheckForUpdates = { viewModel.checkForUpdates(silent = false) },
        onStartDownload = viewModel::startDownload,
        onCancelDownload = viewModel::cancelDownload,
        onInstallClick = viewModel::onInstallClicked
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UpdateContent(
    uiState: UpdateUiState,
    onBack: () -> Unit,
    onCheckForUpdates: () -> Unit,
    onStartDownload: () -> Unit,
    isForced: Boolean = false,
    onCancelDownload: () -> Unit = {},
    onInstallClick: () -> Unit = {}
) {
    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()

    Scaffold(
        modifier = if (!isForced) {
            Modifier.nestedScroll(scrollBehavior.nestedScrollConnection)
        } else {
            Modifier
        },
        topBar = {
            if (!isForced) {
                TopAppBar(
                    title = { Text("Update") },
                    navigationIcon = {
                        IconButton(onClick = onBack) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Back"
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
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.Center
        ) {
            AdaptiveCenteredContainer(maxWidth = 720.dp) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .adaptiveScreenPadding(compactHorizontal = 24.dp, compactVertical = 16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(20.dp)
                ) {
            // App Identity Hero
            TechnoVisionLogo(
                modifier = Modifier.size(68.dp),
                badgeShape = CircleShape,
                isAnimating = uiState.isChecking || uiState.downloadStatus is DownloadStatus.Progress,
                contentDescription = "Techno Vision"
            )

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = "Techno Vision",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Text(
                        text = "Version ${uiState.currentVersionName}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                    )
                }
            }

            // Main Status Content
            when {
                uiState.isChecking -> {
                    ElevatedCard(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.elevatedCardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                        )
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(24.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(24.dp),
                                strokeWidth = 2.5.dp
                            )
                            Text(
                                text = "Checking for updates...",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                uiState.errorMessage != null -> {
                    ElevatedCard(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.elevatedCardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                        )
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(20.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.ErrorOutline,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(22.dp)
                                )
                                Text(
                                    text = "Unable to check for updates",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            Text(
                                text = uiState.errorMessage,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End
                            ) {
                                OutlinedButton(
                                    onClick = onCheckForUpdates,
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.tvFocusHighlight(shape = RoundedCornerShape(10.dp))
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Refresh,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Retry")
                                }
                            }
                        }
                    }
                }

                uiState.updateInfo != null -> {
                    val update = uiState.updateInfo

                    ElevatedCard(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.elevatedCardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                        )
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(20.dp),
                            verticalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .padding(end = 12.dp),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(
                                        text = if (isForced) "Update Required" else "Update Available",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Text(
                                            text = "v${update.versionName}",
                                            style = MaterialTheme.typography.headlineSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        if (update.sizeBytes > 0) {
                                            Surface(
                                                color = MaterialTheme.colorScheme.secondaryContainer,
                                                shape = RoundedCornerShape(8.dp)
                                            ) {
                                                Text(
                                                    text = formatSizeMb(update.sizeBytes),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.Medium,
                                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                                )
                                            }
                                        }
                                    }
                                }

                                when (uiState.downloadStatus) {
                                    DownloadStatus.Idle -> {
                                        Button(
                                            onClick = onStartDownload,
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier.tvFocusHighlight(shape = RoundedCornerShape(12.dp))
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Download,
                                                contentDescription = null,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text("Update")
                                        }
                                    }

                                    is DownloadStatus.Progress -> {
                                        OutlinedButton(
                                            onClick = onCancelDownload,
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier.tvFocusHighlight(shape = RoundedCornerShape(12.dp))
                                        ) {
                                            Text("Cancel")
                                        }
                                    }

                                    is DownloadStatus.Completed -> {
                                        Button(
                                            onClick = onInstallClick,
                                            enabled = !uiState.isInstalling,
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier.tvFocusHighlight(shape = RoundedCornerShape(12.dp))
                                        ) {
                                            if (uiState.isInstalling) {
                                                CircularProgressIndicator(
                                                    modifier = Modifier.size(16.dp),
                                                    strokeWidth = 2.dp,
                                                    color = MaterialTheme.colorScheme.onPrimary
                                                )
                                                Spacer(modifier = Modifier.width(8.dp))
                                                Text("Installing...")
                                            } else {
                                                Text("Install")
                                            }
                                        }
                                    }

                                    is DownloadStatus.Failed -> {
                                        Button(
                                            onClick = onStartDownload,
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier.tvFocusHighlight(shape = RoundedCornerShape(12.dp))
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Refresh,
                                                contentDescription = null,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text("Retry")
                                        }
                                    }
                                }
                            }

                            if (isForced) {
                                Text(
                                    text = "Please update Techno Vision to the latest version to continue.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            // Download / Installation Status Details
                            when (val status = uiState.downloadStatus) {
                                DownloadStatus.Idle -> Unit

                                is DownloadStatus.Progress -> {
                                    val animatedProgress by animateFloatAsState(
                                        targetValue = if (status.totalBytes > 0) status.progress else 0f,
                                        animationSpec = WavyProgressIndicatorDefaults.ProgressAnimationSpec,
                                        label = "updateDownloadProgress"
                                    )

                                    Column(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text(
                                                text = "Downloading...",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            if (status.totalBytes > 0) {
                                                Text(
                                                    text = "${(status.progress * 100).toInt()}%",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    fontWeight = FontWeight.Bold,
                                                    color = MaterialTheme.colorScheme.primary
                                                )
                                            }
                                        }

                                        if (status.totalBytes > 0) {
                                            LinearWavyProgressIndicator(
                                                progress = { animatedProgress },
                                                modifier = Modifier.fillMaxWidth()
                                            )
                                            Text(
                                                text = "${formatSizeMb(status.downloadedBytes)} of ${formatSizeMb(status.totalBytes)}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.outline
                                            )
                                        } else {
                                            LinearWavyProgressIndicator(
                                                modifier = Modifier.fillMaxWidth()
                                            )
                                        }
                                    }
                                }

                                is DownloadStatus.Completed -> {
                                    Column(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            if (uiState.isInstalling) {
                                                CircularProgressIndicator(
                                                    modifier = Modifier.size(18.dp),
                                                    strokeWidth = 2.dp
                                                )
                                                Text(
                                                    text = "Installing update...",
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = MaterialTheme.colorScheme.onSurface
                                                )
                                            } else {
                                                Icon(
                                                    imageVector = Icons.Default.CheckCircle,
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.size(20.dp)
                                                )
                                                Text(
                                                    text = "Ready to install",
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = MaterialTheme.colorScheme.onSurface
                                                )
                                            }
                                        }

                                        AnimatedVisibility(visible = uiState.showPermissionGuidance) {
                                            Surface(
                                                color = MaterialTheme.colorScheme.errorContainer,
                                                shape = RoundedCornerShape(10.dp)
                                            ) {
                                                Text(
                                                    text = "Permission needed: Tap Install, turn on \"Allow from this source\" in Settings, then press Back to start installing.",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                                    modifier = Modifier.padding(12.dp)
                                                )
                                            }
                                        }

                                        AnimatedVisibility(visible = uiState.installError != null) {
                                            Surface(
                                                color = MaterialTheme.colorScheme.errorContainer,
                                                shape = RoundedCornerShape(10.dp)
                                            ) {
                                                Text(
                                                    text = uiState.installError.orEmpty(),
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                                    modifier = Modifier.padding(12.dp)
                                                )
                                            }
                                        }
                                    }
                                }

                                is DownloadStatus.Failed -> {
                                    Text(
                                        text = "Download error: ${status.error}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.error
                                    )
                                }
                            }

                            if (update.changelog.isNotBlank()) {
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(
                                        text = "What's new",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = update.changelog,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }

                uiState.isUpToDate -> {
                    ElevatedCard(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.elevatedCardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                        )
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.CheckCircle,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(44.dp)
                            )
                            Text(
                                text = "Your app is up to date",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            OutlinedButton(
                                onClick = onCheckForUpdates,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.tvFocusHighlight(shape = RoundedCornerShape(12.dp))
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Refresh,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Check for update")
                            }
                        }
                    }
                }
            }
            }
            }
        }
    }
}

private fun formatSizeMb(bytes: Long): String {
    val mb = bytes / (1024f * 1024f)
    return String.format(Locale.US, "%.1f MB", mb)
}

private val previewUpdateInfo = AppUpdateInfo(
    versionName = "2.2.0",
    changelog = "• Modernized UI and Material 3 design enhancements\n• Improved attendance synchronization\n• Performance optimizations and bug fixes",
    downloadUrl = "",
    apkName = "TechnoVision.apk",
    sizeBytes = 15_800_000L
)

@Preview(name = "1. Checking", showBackground = true)
@Composable
private fun UpdateCheckingPreview() {
    TechnoVisionTheme {
        PreviewAdaptiveNavScaffold {
            UpdateContent(
                uiState = UpdateUiState(
                    currentVersionName = "2.1.0",
                    currentVersionCode = 21,
                    isChecking = true
                ),
                onBack = {},
                onCheckForUpdates = {},
                onStartDownload = {}
            )
        }
    }
}

@Preview(name = "2. Check Error", showBackground = true)
@Composable
private fun UpdateErrorPreview() {
    TechnoVisionTheme {
        PreviewAdaptiveNavScaffold {
            UpdateContent(
                uiState = UpdateUiState(
                    currentVersionName = "2.1.0",
                    currentVersionCode = 21,
                    errorMessage = "Unable to connect to the update server. Check your internet connection."
                ),
                onBack = {},
                onCheckForUpdates = {},
                onStartDownload = {}
            )
        }
    }
}

@Preview(name = "3. Up To Date", showBackground = true)
@TabletAndTvLightPreviews
@TabletAndTvDarkPreviews
@Composable
private fun UpdateUpToDatePreview() {
    TechnoVisionTheme {
        PreviewAdaptiveNavScaffold {
            UpdateContent(
                uiState = UpdateUiState(
                    currentVersionName = "2.1.0",
                    currentVersionCode = 21,
                    isUpToDate = true
                ),
                onBack = {},
                onCheckForUpdates = {},
                onStartDownload = {}
            )
        }
    }
}

@Preview(name = "4. Update Available", showBackground = true)
@TabletAndTvLightPreviews
@TabletAndTvDarkPreviews
@Composable
private fun UpdateAvailablePreview() {
    TechnoVisionTheme {
        PreviewAdaptiveNavScaffold {
            UpdateContent(
                uiState = UpdateUiState(
                    currentVersionName = "2.1.0",
                    currentVersionCode = 21,
                    updateInfo = previewUpdateInfo
                ),
                onBack = {},
                onCheckForUpdates = {},
                onStartDownload = {}
            )
        }
    }
}

@Preview(name = "5. Downloading", showBackground = true)
@TabletAndTvLightPreviews
@TabletAndTvDarkPreviews
@Composable
private fun UpdateDownloadingPreview() {
    TechnoVisionTheme {
        PreviewAdaptiveNavScaffold {
            UpdateContent(
                uiState = UpdateUiState(
                    currentVersionName = "2.1.0",
                    currentVersionCode = 21,
                    updateInfo = previewUpdateInfo,
                    downloadStatus = DownloadStatus.Progress(
                        downloadedBytes = 7_110_000L,
                        totalBytes = 15_800_000L,
                        progress = 0.45f
                    )
                ),
                onBack = {},
                onCheckForUpdates = {},
                onStartDownload = {}
            )
        }
    }
}

@Preview(name = "6. Ready To Install", showBackground = true)
@Composable
private fun UpdateReadyToInstallPreview() {
    TechnoVisionTheme {
        PreviewAdaptiveNavScaffold {
            UpdateContent(
                uiState = UpdateUiState(
                    currentVersionName = "2.1.0",
                    currentVersionCode = 21,
                    updateInfo = previewUpdateInfo,
                    downloadStatus = DownloadStatus.Completed(File("TechnoVision.apk"))
                ),
                onBack = {},
                onCheckForUpdates = {},
                onStartDownload = {}
            )
        }
    }
}

@Preview(name = "7. Install Permission Needed", showBackground = true)
@Composable
private fun UpdatePermissionNeededPreview() {
    TechnoVisionTheme {
        Surface(modifier = Modifier.fillMaxSize()) {
            UpdateContent(
                uiState = UpdateUiState(
                    currentVersionName = "2.1.0",
                    currentVersionCode = 21,
                    updateInfo = previewUpdateInfo,
                    downloadStatus = DownloadStatus.Completed(File("TechnoVision.apk")),
                    showPermissionGuidance = true
                ),
                isForced = true,
                onBack = {},
                onCheckForUpdates = {},
                onStartDownload = {}
            )
        }
    }
}

@Preview(name = "8. Download Failed", showBackground = true)
@Composable
private fun UpdateDownloadFailedPreview() {
    TechnoVisionTheme {
        PreviewAdaptiveNavScaffold {
            UpdateContent(
                uiState = UpdateUiState(
                    currentVersionName = "2.1.0",
                    currentVersionCode = 21,
                    updateInfo = previewUpdateInfo,
                    downloadStatus = DownloadStatus.Failed("Connection lost during download")
                ),
                onBack = {},
                onCheckForUpdates = {},
                onStartDownload = {}
            )
        }
    }
}

@Preview(name = "9. Startup Update Required (Forced)", showBackground = true)
@TabletAndTvLightPreviews
@TabletAndTvDarkPreviews
@Composable
private fun StartupUpdateRequiredPreview() {
    TechnoVisionTheme {
        Surface(modifier = Modifier.fillMaxSize()) {
            UpdateContent(
                uiState = UpdateUiState(
                    currentVersionName = "2.1.0",
                    currentVersionCode = 21,
                    updateInfo = previewUpdateInfo
                ),
                isForced = true,
                onBack = {},
                onCheckForUpdates = {},
                onStartDownload = {}
            )
        }
    }
}

