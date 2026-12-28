package com.soumit.technovision.ui.screens.update

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.pm.PackageInfoCompat
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.soumit.technovision.data.model.AppUpdateInfo
import com.soumit.technovision.data.model.DownloadStatus
import com.soumit.technovision.data.repository.AppUpdateRepository
import com.soumit.technovision.util.ApkInstallEvent
import com.soumit.technovision.util.ApkInstaller
import com.soumit.technovision.util.InstallLaunchMode
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File
import javax.inject.Inject

data class UpdateUiState(
    val currentVersionName: String = "",
    val currentVersionCode: Long = 0L,
    val isChecking: Boolean = false,
    val updateInfo: AppUpdateInfo? = null,
    val isUpToDate: Boolean = false,
    val downloadStatus: DownloadStatus = DownloadStatus.Idle,
    val isInstalling: Boolean = false,
    val errorMessage: String? = null,
    val showPermissionGuidance: Boolean = false,
    val installError: String? = null
)

sealed interface UpdateEvent {
    data class LaunchConfirmation(val intent: Intent) : UpdateEvent
    data object OpenInstallPermissionSettings : UpdateEvent
}

@HiltViewModel
class UpdateViewModel @Inject constructor(
    private val appUpdateRepository: AppUpdateRepository,
    @ApplicationContext private val context: Context,
    private val savedStateHandle: SavedStateHandle = SavedStateHandle()
) : ViewModel() {

    private companion object {
        const val KEY_AWAITING_PERMISSION = "awaiting_permission_for_install"
    }

    private val _uiState = MutableStateFlow(UpdateUiState())
    val uiState: StateFlow<UpdateUiState> = _uiState.asStateFlow()

    private val _events = Channel<UpdateEvent>(Channel.BUFFERED)
    val events = _events.receiveAsFlow()

    private var autoInstallOnComplete = false
    private var awaitingPermissionForInstall: Boolean
        get() = savedStateHandle[KEY_AWAITING_PERMISSION] ?: false
        set(value) {
            savedStateHandle[KEY_AWAITING_PERMISSION] = value
        }

    init {
        loadCurrentVersion()
        observeRepository()
        observeInstallEvents()
        if (appUpdateRepository.latestUpdateInfo.value == null) {
            checkForUpdates(silent = false)
        }
    }

    private fun loadCurrentVersion() {
        val packageInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            context.packageManager.getPackageInfo(context.packageName, PackageManager.PackageInfoFlags.of(0))
        } else {
            @Suppress("DEPRECATION")
            context.packageManager.getPackageInfo(context.packageName, 0)
        }
        val versionName = packageInfo.versionName ?: "1.0.0"
        val versionCode = PackageInfoCompat.getLongVersionCode(packageInfo)
        _uiState.update {
            it.copy(
                currentVersionName = versionName,
                currentVersionCode = versionCode
            )
        }
    }

    private fun observeRepository() {
        viewModelScope.launch {
            appUpdateRepository.latestUpdateInfo.collect { info ->
                if (info != null) {
                    _uiState.update { it.copy(updateInfo = info, isUpToDate = false, isChecking = false) }
                } else {
                    _uiState.update { state ->
                        if (!state.isChecking && state.updateInfo != null) {
                            state.copy(updateInfo = null, isUpToDate = true)
                        } else {
                            state
                        }
                    }
                }
            }
        }
        viewModelScope.launch {
            appUpdateRepository.downloadStatus.collect { status ->
                _uiState.update { it.copy(downloadStatus = status) }
                if (status is DownloadStatus.Completed && autoInstallOnComplete) {
                    autoInstallOnComplete = false
                    triggerInstallOrPermissionGuidance(status.apkFile, openSettingsIfDenied = false)
                }
            }
        }
    }

    private fun observeInstallEvents() {
        viewModelScope.launch {
            ApkInstaller.installEvents.collect { event ->
                when (event) {
                    is ApkInstallEvent.PendingUserAction -> {
                        _uiState.update { it.copy(isInstalling = false) }
                        _events.trySend(UpdateEvent.LaunchConfirmation(event.confirmIntent))
                    }
                    ApkInstallEvent.Success -> {
                        _uiState.update { it.copy(isInstalling = false) }
                    }
                    ApkInstallEvent.Cancelled -> {
                        _uiState.update { it.copy(isInstalling = false) }
                    }
                    is ApkInstallEvent.Error -> {
                        _uiState.update { it.copy(isInstalling = false, installError = event.message) }
                    }
                }
            }
        }
    }

    fun checkForUpdates(silent: Boolean = false) {
        if (_uiState.value.isChecking) return
        viewModelScope.launch {
            _uiState.update { it.copy(isChecking = true, errorMessage = null) }
            val result = appUpdateRepository.checkForUpdate()
            result.fold(
                onSuccess = { info ->
                    _uiState.update {
                        it.copy(
                            isChecking = false,
                            updateInfo = info,
                            isUpToDate = (info == null)
                        )
                    }
                },
                onFailure = { error ->
                    _uiState.update {
                        it.copy(
                            isChecking = false,
                            errorMessage = if (silent) null else (error.message ?: "Failed to check for updates")
                        )
                    }
                }
            )
        }
    }

    fun startDownload() {
        val info = _uiState.value.updateInfo ?: return
        val currentStatus = _uiState.value.downloadStatus
        if (currentStatus is DownloadStatus.Completed && currentStatus.apkFile.exists()) {
            autoInstallOnComplete = false
            _uiState.update { it.copy(installError = null) }
            triggerInstallOrPermissionGuidance(currentStatus.apkFile, openSettingsIfDenied = true)
            return
        }
        autoInstallOnComplete = true
        _uiState.update { it.copy(installError = null, showPermissionGuidance = false) }
        appUpdateRepository.startDownload(info)
    }

    fun cancelDownload() {
        autoInstallOnComplete = false
        appUpdateRepository.cancelDownload()
    }

    fun onInstallClicked() {
        val apkFile = (_uiState.value.downloadStatus as? DownloadStatus.Completed)?.apkFile ?: return
        _uiState.update { it.copy(installError = null) }
        triggerInstallOrPermissionGuidance(apkFile, openSettingsIfDenied = true)
    }

    fun onResume() {
        if (!awaitingPermissionForInstall) return
        if (ApkInstaller.canRequestPackageInstalls(context)) {
            awaitingPermissionForInstall = false
            _uiState.update { it.copy(showPermissionGuidance = false, installError = null) }
            val apkFile = (_uiState.value.downloadStatus as? DownloadStatus.Completed)?.apkFile
            if (apkFile != null) {
                launchInstaller(apkFile)
            }
        }
    }

    fun onInstallLaunchFailed(message: String) {
        _uiState.update { it.copy(isInstalling = false, installError = message) }
    }

    private fun triggerInstallOrPermissionGuidance(apkFile: File, openSettingsIfDenied: Boolean) {
        if (ApkInstaller.canRequestPackageInstalls(context)) {
            awaitingPermissionForInstall = false
            _uiState.update { it.copy(showPermissionGuidance = false) }
            launchInstaller(apkFile)
        } else {
            awaitingPermissionForInstall = true
            _uiState.update { it.copy(showPermissionGuidance = true) }
            if (openSettingsIfDenied) {
                _events.trySend(UpdateEvent.OpenInstallPermissionSettings)
            }
        }
    }

    private fun launchInstaller(apkFile: File) {
        if (_uiState.value.isInstalling) return
        viewModelScope.launch {
            _uiState.update { it.copy(isInstalling = true, installError = null) }
            ApkInstaller.installApk(context, apkFile)
                .onSuccess { mode ->
                    if (mode == InstallLaunchMode.LEGACY_INTENT_LAUNCHED) {
                        _uiState.update { it.copy(isInstalling = false) }
                    }
                }
                .onFailure { error ->
                    _uiState.update {
                        it.copy(
                            isInstalling = false,
                            installError = error.localizedMessage ?: "Unable to open the package installer."
                        )
                    }
                }
        }
    }
}
