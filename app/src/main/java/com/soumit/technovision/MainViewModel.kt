package com.soumit.technovision

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.soumit.technovision.data.local.SettingsPreferences
import com.soumit.technovision.data.local.ThemeMode
import com.soumit.technovision.data.repository.AuthRepository
import com.soumit.technovision.navigation.Screen
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class MainUiState(
    val startDestination: Any? = null,
    val isLoadingRole: Boolean = true,
    val isLoadingData: Boolean = false,
    val loadingMessage: String = "Loading...",
    val isOnline: Boolean = true,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val dynamicColor: Boolean = true,
    val oledBlack: Boolean = false,
    val updateInfo: com.soumit.technovision.data.model.AppUpdateInfo? = null,
    val downloadStatus: com.soumit.technovision.data.model.DownloadStatus = com.soumit.technovision.data.model.DownloadStatus.Idle
) {
    val isForceUpdateRequired: Boolean
        get() = updateInfo != null
}

@HiltViewModel
class MainViewModel @Inject constructor(
    private val authRepository: AuthRepository,
    private val studentRepository: com.soumit.technovision.data.repository.StudentRepository? = null,
    private val attendanceRepository: com.soumit.technovision.data.repository.AttendanceRepository? = null,
    private val feeRepository: com.soumit.technovision.data.repository.FeeRepository? = null,
    private val deltaSyncManager: com.soumit.technovision.data.local.DeltaSyncManager? = null,
    private val localDatabase: com.soumit.technovision.data.local.LocalDatabase? = null,
    private val networkMonitor: com.soumit.technovision.util.NetworkMonitor? = null,
    private val appUpdateRepository: com.soumit.technovision.data.repository.AppUpdateRepository? = null,
    private val settingsPreferences: SettingsPreferences? = null,
    private val staffRepository: com.soumit.technovision.data.repository.StaffRepository? = null,
    private val auditLogRepository: com.soumit.technovision.data.repository.AuditLogRepository? = null
) : ViewModel() {

    private val _uiState = MutableStateFlow(MainUiState())
    val uiState: StateFlow<MainUiState> = _uiState.asStateFlow()

    private val _navigationEvents = Channel<Any>(Channel.BUFFERED)
    val navigationEvents = _navigationEvents.receiveAsFlow()

    private var isCheckingUpdate = false
    private var hasSucceededUpdateCheck = false
    private var lastUpdateCheckMillis = 0L

    init {
        observeSettings()
        observeAppUpdates()
        determineStartDestination()
        observeNetwork()
        checkForAppUpdate()
    }

    private fun observeSettings() {
        val prefs = settingsPreferences ?: return
        viewModelScope.launch {
            prefs.themeMode.collect { mode ->
                _uiState.update { it.copy(themeMode = mode) }
            }
        }
        viewModelScope.launch {
            prefs.dynamicColor.collect { dynamic ->
                _uiState.update { it.copy(dynamicColor = dynamic) }
            }
        }
        viewModelScope.launch {
            prefs.oledBlack.collect { oled ->
                _uiState.update { it.copy(oledBlack = oled) }
            }
        }
    }

    private fun observeAppUpdates() {
        val repo = appUpdateRepository ?: return
        viewModelScope.launch {
            repo.latestUpdateInfo.collect { info ->
                _uiState.update { it.copy(updateInfo = info) }
            }
        }
        viewModelScope.launch {
            repo.downloadStatus.collect { status ->
                _uiState.update { it.copy(downloadStatus = status) }
            }
        }
    }

    fun onAppForegrounded() {
        checkForAppUpdate(force = false)
    }

    fun checkForAppUpdate(force: Boolean = false) {
        val repo = appUpdateRepository ?: return
        if (isCheckingUpdate) return

        val now = System.currentTimeMillis()
        if (!force && hasSucceededUpdateCheck && (now - lastUpdateCheckMillis) < UPDATE_CHECK_INTERVAL_MS) {
            return
        }

        isCheckingUpdate = true
        viewModelScope.launch {
            try {
                val result = repo.checkForUpdate()
                if (result.isSuccess) {
                    hasSucceededUpdateCheck = true
                    lastUpdateCheckMillis = System.currentTimeMillis()
                    _uiState.update { it.copy(updateInfo = result.getOrNull()) }
                }
            } finally {
                isCheckingUpdate = false
            }
        }
    }

    fun startUpdateDownload() {
        val info = _uiState.value.updateInfo ?: return
        val repo = appUpdateRepository ?: return
        repo.startDownload(info)
    }

    private fun observeNetwork() {
        if (networkMonitor == null) return
        viewModelScope.launch {
            var wasOnline = networkMonitor.isOnline.value
            networkMonitor.isOnline.collect { online ->
                _uiState.update { it.copy(isOnline = online) }
                if (online && (!wasOnline || !hasSucceededUpdateCheck)) {
                    checkForAppUpdate(force = false)
                }
                wasOnline = online
            }
        }
    }

    private companion object {
        const val UPDATE_CHECK_INTERVAL_MS = 30L * 60L * 1000L
    }

    private fun roleToDestination(role: String): Any = when (role.trim().lowercase()) {
        "owner" -> Screen.OwnerHome
        "faculty" -> Screen.FacultyHome
        "receptionist" -> Screen.ReceptionistHome
        else -> Screen.Auth
    }

    private fun determineStartDestination() {
        val currentUser = authRepository.currentUser
        if (currentUser == null) {
            _uiState.update { it.copy(startDestination = Screen.Auth, isLoadingRole = false, isLoadingData = false) }
            return
        }
        val uid = currentUser.uid

        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingData = true, loadingMessage = "Setting up your workspace...") }

            // 1. Resolve role from local cache / Firestore cache first for instant startup
            val roleResult = authRepository.getUserRole(uid)
            val destination: Any = if (roleResult.isSuccess) {
                roleToDestination(roleResult.getOrThrow())
            } else {
                Screen.Auth
            }

            // 2. Pre-warm local database records into memory
            _uiState.update { it.copy(loadingMessage = "Loading records into memory...") }
            try {
                studentRepository?.prewarm()
                attendanceRepository?.prewarm()
                feeRepository?.prewarm()
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                android.util.Log.w("MainViewModel", "Initial prewarm failed: ${e.localizedMessage}")
            }

            // 3. Only block briefly on first-ever launch with empty local sync metadata
            val hasSyncedBefore = (localDatabase?.getLastSyncTime("students") ?: 0L) > 0L
            if (!hasSyncedBefore && destination != Screen.Auth) {
                _uiState.update { it.copy(loadingMessage = "Syncing latest updates...") }
                kotlinx.coroutines.withTimeoutOrNull(2500L) {
                    try {
                        deltaSyncManager?.syncAll(force = false)
                    } catch (e: kotlinx.coroutines.CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        android.util.Log.w("MainViewModel", "Initial delta sync failed: ${e.localizedMessage}")
                    }
                }
                try {
                    studentRepository?.prewarm()
                    attendanceRepository?.prewarm()
                    feeRepository?.prewarm()
                } catch (e: kotlinx.coroutines.CancellationException) {
                    throw e
                } catch (e: Exception) {
                    android.util.Log.w("MainViewModel", "Post-sync prewarm failed: ${e.localizedMessage}")
                }
            }

            _uiState.update {
                it.copy(
                    startDestination = destination,
                    isLoadingRole = false,
                    isLoadingData = false
                )
            }

            // 4. Verify role silently against server in background so role changes/revocations still apply
            if (destination != Screen.Auth) {
                launch {
                    val freshRole = authRepository.refreshUserRole(uid)
                    if (authRepository.currentUser?.uid != uid) return@launch
                    val failure = freshRole.exceptionOrNull()
                    if (freshRole.isSuccess) {
                        val updatedDest = roleToDestination(freshRole.getOrThrow())
                        if (updatedDest != _uiState.value.startDestination) {
                            _uiState.update { it.copy(startDestination = updatedDest) }
                            _navigationEvents.send(updatedDest)
                        }
                    } else if (failure is NoSuchElementException ||
                        failure is com.soumit.technovision.data.repository.AccountTerminatedException
                    ) {
                        deltaSyncManager?.stopLiveDeltaSync()
                        staffRepository?.clearCache()
                        auditLogRepository?.clearCache()
                        authRepository.signOut()
                        _uiState.update { it.copy(startDestination = Screen.Auth) }
                        _navigationEvents.send(Screen.Auth)
                    }
                }
            }
        }
    }
}
